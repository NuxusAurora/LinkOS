"""First-stage native desktop/API36 bridge, gated by this worktree's active FIFO ticket."""
import argparse
import hashlib
import importlib.util
import json
import os
from pathlib import Path
import subprocess
import sys
import time

ROOT=Path(__file__).resolve().parents[1]
SDK=Path(os.environ.get('LOCALAPPDATA',''))/'Android/Sdk'
SERIAL='emulator-5580'

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--ticket',type=int,required=True)
    parser.add_argument('--owner',required=True)
    parser.add_argument('--output',type=Path,required=True)
    parser.add_argument('--host-binary',type=Path,required=True)
    a=parser.parse_args()
    output=a.output.resolve()
    if not output.is_relative_to(ROOT/'.builds') or not a.host_binary.resolve().is_relative_to(ROOT/'.builds'):
        raise ValueError('Use this worktree .builds for native binary and output')
    poll=subprocess.run([sys.executable,'-B',str(ROOT/'.agents/skills/linkos-test-queue/scripts/reserve.py'),'--project',str(ROOT),'poll','--ticket',str(a.ticket),'--owner',a.owner],capture_output=True,text=True,check=False)
    status=json.loads(poll.stdout)
    if poll.returncode or not status.get('ready') or status.get('state')!='active':
        raise ValueError('This worktree does not own a ready active reservation')
    resources=status.get('resources',[])
    if status.get('schema_version',1)!=1 and resources and 'global-exclusive' not in resources and not {'desktop-ui','device:emulator-5580'}.issubset(resources):
        raise ValueError('Require global-exclusive or full desktop/AVD resources')
    output.mkdir(parents=True,exist_ok=False)
    adb=SDK/'platform-tools/adb.exe'
    def run(args,**kw):
        result=subprocess.run([str(x) for x in args],capture_output=True,timeout=kw.pop('timeout',30),**kw)
        if result.returncode:raise RuntimeError(f'{args[0:4]} failed: {(result.stdout+result.stderr).decode("utf-8",errors="replace")[-3000:]}')
        return result.stdout
    def device(*args,**kw):return run([adb,'-s',SERIAL,*args],**kw)
    def until(check,seconds):
        end=time.monotonic()+seconds
        while time.monotonic()<end:
            value=check()
            if value:return value
            time.sleep(.25)
        raise TimeoutError('Test resource did not become ready')
    def rectangle():
        try:return json.loads((output/'fixture-rect.json').read_text('utf-8-sig'))
        except (FileNotFoundError,json.JSONDecodeError):return None
    emulator=None;host=None;fixture=None;previous_ime=None;logs=[];remote='/data/local/tmp/linkos-reverse-'+hashlib.sha256(a.owner.encode()).hexdigest()[:12]+'.json'
    try:
        ready=subprocess.run([str(adb),'-s',SERIAL,'get-state'],capture_output=True,timeout=10)
        if ready.returncode or ready.stdout.strip()!=b'device':
            log=(output/'emulator.log').open('wb');logs.append(log)
            emulator=subprocess.Popen([str(SDK/'emulator/emulator.exe'),'-avd','LinkOS_API36','-port','5580','-no-window','-no-snapshot-save','-no-boot-anim','-no-audio'],stdout=log,stderr=log,creationflags=subprocess.CREATE_NO_WINDOW)
            def booted():
                r=subprocess.run([str(adb),'-s',SERIAL,'shell','getprop','sys.boot_completed'],capture_output=True,timeout=10)
                return r.returncode==0 and r.stdout.strip()==b'1'
            until(booted,150)
        device('install','-r','-t',ROOT/'android/app/build/outputs/apk/debug/app-debug.apk',timeout=60)
        device('install','-r','-t',ROOT/'android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk',timeout=60)
        previous_ime=device('shell','settings','get','secure','show_ime_with_hard_keyboard').decode().strip()
        device('shell','settings','put','secure','show_ime_with_hard_keyboard','1')
        log=(output/'fixture.log').open('wb');logs.append(log)
        fixture=subprocess.Popen(['powershell','-NoProfile','-File',str(ROOT/'scripts/reverse-desktop-fixture.ps1'),'-Output',str(output)],stdout=log,stderr=log,creationflags=subprocess.CREATE_NO_WINDOW)
        until(lambda:(output/'fixture-ready').exists(),15)
        before=until(rectangle,5)
        log=(output/'host.log').open('wb');logs.append(log)
        env=os.environ.copy();env['LINKOS_BRIDGE_OUTPUT']=str(output)
        host=subprocess.Popen([str(a.host_binary.resolve()),'session::tests::reverse_desktop_bridge_tests::android_reverse_desktop_host','--exact','--ignored','--nocapture','--test-threads=1'],stdout=log,stderr=log,env=env,creationflags=subprocess.CREATE_NO_WINDOW)
        until(lambda:(output/'qr.json').exists(),30)
        device('push',output/'qr.json',remote)
        device('shell','run-as','dev.linkos.app','mkdir','-p','files')
        device('shell','run-as','dev.linkos.app','cp',remote,'files/reverse-desktop-qr.json')
        device('shell','rm',remote)
        result=device('shell','am','instrument','-w','-r','-e','class','dev.linkos.app.desktop.ReverseDesktopDeviceTest','dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner',timeout=155)
        (output/'instrument.txt').write_bytes(result)
        text=result.decode('utf-8',errors='replace')
        if 'OK (2 tests)' not in text or 'FAILURES' in text or 'INSTRUMENTATION_FAILED' in text:
            failure=subprocess.run([str(adb),'-s',SERIAL,'exec-out','run-as','dev.linkos.app','cat','files/reverse-desktop-failure.json'],capture_output=True,timeout=10)
            (output/'failure.json').write_bytes(failure.stdout)
            for name in ('reverse-desktop-failure.png','reverse-desktop-tree.txt','reverse-desktop-performance.json'):
                diagnostic=subprocess.run([str(adb),'-s',SERIAL,'exec-out','run-as','dev.linkos.app','cat','files/'+name],capture_output=True,timeout=10)
                if diagnostic.returncode==0:(output/name).write_bytes(diagnostic.stdout)
            raise RuntimeError(text[-6000:]+'\nState: '+failure.stdout.decode('utf-8',errors='replace'))
        (output/'phone.png').write_bytes(device('exec-out','run-as','dev.linkos.app','cat','files/reverse-desktop-phone.png'))
        for name in ('reverse-desktop-source.jpg','reverse-desktop-source.json','reverse-desktop-collapsed.png','reverse-desktop-compact.png','reverse-desktop-system.png'):
            (output/name).write_bytes(device('exec-out','run-as','dev.linkos.app','cat','files/'+name))
        (output/'performance.json').write_bytes(device('exec-out','run-as','dev.linkos.app','cat','files/reverse-desktop-performance.json'))
        report=json.loads(device('exec-out','run-as','dev.linkos.app','cat','files/reverse-desktop-passed.json'))
        native=json.loads((output/'toolbar-native.json').read_text(encoding='utf-8-sig'))
        assert all(native[k] for k in ('traditional_collapsed_touch','native_ctrl_c','native_ctrl_v','windows_task_view','desktop_minimized_fixture'))
        if native['clipboard_initially_empty']:
            assert native['actual_clipboard_copy'] and native['actual_clipboard_paste']
        report['mesh_audio_pcm_bytes']=int((output/'mesh-audio-bytes.txt').read_text())
        assert report['mesh_audio_pcm_bytes']>4*7680
        report.update(native)
        # Same native Hub is visible/stoppable through the actual authenticated HTTP service.
        spec=importlib.util.spec_from_file_location('reverse_desktop_api',ROOT/'scripts/desktop-api.py');api=importlib.util.module_from_spec(spec);spec.loader.exec_module(api)
        status=api.call(output/'state','GET','/v1/reverse-desktop')
        until(lambda:not api.call(output/'state','GET','/v1/reverse-desktop')['active'],5)
        assert api.call(output/'state','POST','/v1/reverse-desktop/stop',{'id':'a'*32})=={'accepted':True}
        until(lambda:rectangle()==before,5)
        report['native_window_restored']=True;report['real_http_status_stale_stop']=True
        (output/'done').write_text('done')
        host.wait(timeout=10)
        if host.returncode or not (output/'host-passed.json').exists():raise RuntimeError('Native host validation failed; see host.log')
        (output/'result.json').write_text(json.dumps(report,indent=2),encoding='utf-8')
        print(json.dumps(report))
    finally:
        # This package was launched by this run on the dedicated emulator only.
        subprocess.run([str(adb),'-s',SERIAL,'shell','am','force-stop','dev.linkos.app'],capture_output=True,timeout=10)
        subprocess.run([str(adb),'-s',SERIAL,'shell','run-as','dev.linkos.app','rm','-f','files/reverse-desktop-qr.json','files/reverse-desktop-phone.png','files/reverse-desktop-passed.json','files/reverse-desktop-failure.json','files/reverse-desktop-failure.png','files/reverse-desktop-tree.txt','files/reverse-desktop-source.jpg','files/reverse-desktop-source.json','files/reverse-desktop-performance.json','files/reverse-desktop-collapsed.png','files/reverse-desktop-compact.png','files/reverse-desktop-system.png'],capture_output=True,timeout=10)
        if host and host.poll() is None:
            (output/'done').write_text('interrupted')
            try:host.wait(timeout=8)
            except subprocess.TimeoutExpired:host.terminate();host.wait(timeout=5)
        if fixture and fixture.poll() is None:
            (output/'stop-fixture').write_text('stop')
            try:fixture.wait(timeout=5)
            except subprocess.TimeoutExpired:fixture.terminate();fixture.wait(timeout=5)
        if previous_ime is not None:
            args=['delete','secure','show_ime_with_hard_keyboard'] if previous_ime=='null' else ['put','secure','show_ime_with_hard_keyboard',previous_ime]
            subprocess.run([str(adb),'-s',SERIAL,'shell','settings',*args],capture_output=True,timeout=10)
        if emulator and emulator.poll() is None:
            subprocess.run([str(adb),'-s',SERIAL,'emu','kill'],capture_output=True,timeout=10)
            try:emulator.wait(timeout=10)
            except subprocess.TimeoutExpired:emulator.terminate();emulator.wait(timeout=5)
        for log in logs:log.close()

if __name__=='__main__':main()
