"""Inject AVD acceleration into the actual signed controller in the production host."""
import argparse,json,os,re,subprocess,sys,time
from pathlib import Path

def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--serial',required=True);p.add_argument('--ticket',required=True);p.add_argument('--owner',required=True);p.add_argument('--output',type=Path,required=True);a=p.parse_args()
    if not re.fullmatch(r'emulator-\d+',a.serial):p.error('Explicit AVD required')
    root=Path(__file__).resolve().parents[1]
    q=subprocess.run([sys.executable,'-B',str(root/'.agents/skills/linkos-test-queue/scripts/reserve.py'),'--project',str(root),'poll','--ticket',a.ticket,'--owner',a.owner],capture_output=True,text=True,check=True)
    if not json.loads(q.stdout).get('ready'):raise RuntimeError('Active ready ticket required')
    sdk=Path(os.environ.get('ANDROID_HOME',Path(os.environ['LOCALAPPDATA'])/'Android/Sdk'))
    def call(*args):
        r=subprocess.run([str(sdk/'platform-tools/adb.exe'),'-s',a.serial,*args],capture_output=True,text=True,timeout=20,check=True)
        if 'KO:' in r.stdout:raise RuntimeError(r.stdout[-500:])
        return r.stdout
    original=call('emu','sensor','get','acceleration');match=re.search(r'acceleration\s*=\s*([\d.eE+:\-]+)',original)
    if not match:raise RuntimeError('Missing sensor state')
    a.output.parent.mkdir(parents=True,exist_ok=True);process=None;seen=set()
    try:
        call('emu','sensor','set','acceleration','0:9.81:0')
        with a.output.open('x',encoding='utf-8') as log:
            process=subprocess.Popen([str(sdk/'platform-tools/adb.exe'),'-s',a.serial,'shell','am','instrument','-w','-r','-e','class','dev.linkos.skygyro.tests.SkyGyroHostTest#native_shake_jumps_twice_with_aim_disabled_and_focus_releases','dev.linkos.skygyro.tests/androidx.test.runner.AndroidJUnitRunner'],stdout=log,stderr=subprocess.STDOUT)
            deadline=time.monotonic()+80
            while process.poll() is None:
                text=a.output.read_text(encoding='utf-8',errors='replace')
                for marker in re.findall(r'sky_shake_native=(awaiting_[a-z0-9_]+)',text):
                    if marker in seen:continue
                    seen.add(marker);call('emu','sensor','set','acceleration','30:9.81:0');time.sleep(.08);call('emu','sensor','set','acceleration','0:9.81:0')
                if time.monotonic()>deadline:raise RuntimeError('Native shake test timed out')
                time.sleep(.05)
        text=a.output.read_text(encoding='utf-8',errors='replace')
        if process.returncode or seen!={'awaiting_jump_1','awaiting_jump_2','awaiting_stopped'} or 'received_two_jumps_and_focus_release' not in text or 'OK (1 test)' not in text or 'FAILURES' in text:raise RuntimeError('Native shake failed; inspect '+str(a.output))
        print('PASS actual native acceleration -> two jump edges with aim off; settings/focus unsubscribe and no late jump')
    finally:
        if process is not None and process.poll() is None:
            call('shell','am','force-stop','dev.linkos.app');process.terminate();process.wait(timeout=10)
        call('emu','sensor','set','acceleration',match.group(1))

if __name__=='__main__':
    try:main()
    except Exception as e:print('ERROR:',e,file=sys.stderr);sys.exit(1)
