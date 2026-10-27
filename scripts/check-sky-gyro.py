"""Exercise actual SensorManager yaw/pitch with ignored twist in the separately signed production-host test fixture."""
import argparse,json,os,re,subprocess,sys,time
from pathlib import Path

def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--serial',required=True);p.add_argument('--ticket',type=int,required=True);p.add_argument('--owner',required=True);p.add_argument('--output',type=Path,required=True);a=p.parse_args()
    if not re.fullmatch(r'emulator-\d+',a.serial):p.error('Explicit AVD serial required')
    root=Path(__file__).resolve().parents[1]
    q=subprocess.run([sys.executable,'-B',str(root/'.agents/skills/linkos-test-queue/scripts/reserve.py'),'--project',str(root),'poll','--ticket',str(a.ticket),'--owner',a.owner],capture_output=True,text=True)
    if q.returncode or not json.loads(q.stdout).get('ready'):raise RuntimeError('Active ready ticket for this worktree required')
    sdk=Path(os.environ.get('ANDROID_HOME',Path(os.environ['LOCALAPPDATA'])/'Android/Sdk'));adb=sdk/'platform-tools/adb.exe'
    def call(*args):
        r=subprocess.run([str(adb),'-s',a.serial,*args],capture_output=True,text=True,timeout=20)
        if r.returncode or 'KO:' in r.stdout:raise RuntimeError(r.stdout[-500:]+r.stderr[-500:])
        return r.stdout
    old={}
    for sensor in ['gyroscope']:
        value=call('emu','sensor','get',sensor);m=re.search(sensor+r'\s*=\s*([\d.eE+:\-]+)',value)
        if not m:raise RuntimeError('Missing '+sensor+' console state')
        old[sensor]=m.group(1)
    a.output.parent.mkdir(parents=True,exist_ok=True);process=None
    try:
        call('emu','sensor','set','gyroscope','0:0:0')
        with a.output.open('x',encoding='utf-8') as f:
            process=subprocess.Popen([str(adb),'-s',a.serial,'shell','am','instrument','-w','-r','-e','class','dev.linkos.skygyro.tests.SkyGyroHostTest#native_yaw_pitch_move_point_twist_ignored_and_focus_releases','dev.linkos.skygyro.tests/androidx.test.runner.AndroidJUnitRunner'],stdout=f,stderr=subprocess.STDOUT)
            deadline=time.monotonic()+100;injected=set();last=None
            while process.poll() is None:
                text=a.output.read_text(encoding='utf-8',errors='replace')
                markers=re.findall(r'sky_gyro_native=(awaiting_[a-z0-9_]+)',text)
                marker=markers[-1] if markers else None
                if marker is not None and marker!=last:
                    value='0:0:0'
                    if marker.startswith('awaiting_yaw_r'):
                        r=int(marker[-1]);value=['0:-.5:0','-.5:0:0','0:.5:0','.5:0:0'][r];injected.add('yaw')
                    elif marker.startswith('awaiting_pitch_r'):
                        r=int(marker[-1]);value=['-.5:0:0','0:.5:0','.5:0:0','0:-.5:0'][r];injected.add('pitch')
                    elif marker=='awaiting_twist':value='0:0:2';injected.add('twist')
                    call('emu','sensor','set','gyroscope',value);last=marker
                if time.monotonic()>deadline:raise RuntimeError('Native sensor test timed out')
                time.sleep(.1)
        text=a.output.read_text(encoding='utf-8',errors='replace')
        if process.returncode or injected!={'yaw','pitch','twist'} or 'sky_gyro_native=received_yaw_pitch_no_twist' not in text or 'OK (1 test)' not in text or 'FAILURES' in text:raise RuntimeError('Native yaw/pitch/no-twist/zero/inline/focus test failed; inspect '+str(a.output))
        print('Actual yaw/pitch with ignored twist reaches aim; zero, inline settings, true focus release passed')
    finally:
        try:
            if process is not None and process.poll() is None:
                call('shell','am','force-stop','dev.linkos.app');process.terminate();process.wait(timeout=10)
        finally:
            for sensor,value in old.items():call('emu','sensor','set',sensor,value)

if __name__=='__main__':
    try:main()
    except Exception as e:print('ERROR:',e,file=sys.stderr);sys.exit(1)
