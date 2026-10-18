"""FIFO-only API36 notification adapter + authenticated TLS bridge regression.
Requires built debug APKs, cargo on PATH and an already running dedicated AVD.
Never accepts a physical serial or changes the production desktop instance.
"""
import argparse,json,os,subprocess,sys,time
from pathlib import Path

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--ticket',required=True,type=int);parser.add_argument('--owner',required=True)
    parser.add_argument('--serial',choices=['emulator-5580','emulator-5582'],required=True)
    parser.add_argument('--out',type=Path,required=True)
    args=parser.parse_args();root=Path(__file__).resolve().parent.parent;out=args.out.resolve();out.mkdir(parents=True,exist_ok=True)
    poll=subprocess.run([sys.executable,'-B',str(root/'.agents/skills/linkos-test-queue/scripts/reserve.py'),'poll','--ticket',str(args.ticket),'--owner',args.owner],cwd=root,capture_output=True,text=True)
    info=json.loads(poll.stdout);assert poll.returncode==0 and info.get('ready') and info.get('state')=='active', 'Active FIFO ticket required'
    adb=str(Path(os.environ['ANDROID_HOME'])/'platform-tools/adb.exe');serial=args.serial
    def call(*cmd,check=True):
        p=subprocess.run([adb,'-s',serial,*cmd],stdout=subprocess.PIPE,stderr=subprocess.STDOUT)
        text=p.stdout.decode('utf-8',errors='replace')
        if check and p.returncode:raise RuntimeError('ADB command failed: '+str(cmd[:3])+text[-500:])
        return text
    assert call('get-state').strip()=='device'
    assert call('shell','getprop','sys.boot_completed').strip()=='1', 'Wait for the dedicated AVD to finish booting before installation'
    component='dev.linkos.app/dev.linkos.app.notifications.PhoneNotificationListener'
    original_listeners=call('shell','settings','get','secure','enabled_notification_listeners').strip()
    backups={}
    for package in ['dev.linkos.app','dev.linkos.app.test','dev.linkos.notificationfixture']:
        value=call('shell','pm','path',package,check=False).strip()
        if value.startswith('package:'):
            path=out/(package+'.original.apk');call('pull',value.splitlines()[0][8:],str(path));backups[package]=path
    host=None;log=None;bridge=out/'bridge';bridge.mkdir(exist_ok=True)
    try:
        for path in [root/'android/app/build/outputs/apk/debug/app-debug.apk',root/'android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk',root/'android/notificationFixture/build/outputs/apk/debug/notificationFixture-debug.apk']:
            assert 'Success' in call('install','-r','-t',str(path))
        call('shell','pm','grant','dev.linkos.notificationfixture','android.permission.POST_NOTIFICATIONS')
        call('shell','cmd','notification','allow_listener',component)
        call('shell','am','start','-W','-n','dev.linkos.app/.MainActivity')
        time.sleep(2)
        for cls,name,count in [('dev.linkos.app.notifications.NotificationDeviceTest','adapter',1),('dev.linkos.app.notifications.AutomaticDefaultsDeviceTest','automatic-defaults',2),('dev.linkos.app.update.UpdateSettingsDeviceTest','automatic-settings',1)]:
            result=call('shell','am','instrument','-w','-r','-e','class',cls,'dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner')
            (out/(name+'.txt')).write_text(result,encoding='utf-8');assert f'OK ({count} test' in result and 'FAILURES' not in result,result[:2500]
            if name=='automatic-settings':
                for image in ['automatic-update-settings.png','automatic-audio-settings.png']:
                    png=subprocess.run([adb,'-s',serial,'exec-out','run-as','dev.linkos.app','cat','files/'+image],capture_output=True,check=True).stdout
                    (out/image).write_bytes(png);call('shell','run-as','dev.linkos.app','rm','-f','files/'+image)
        for name in ['qr.json','passed.json']:(bridge/name).unlink(missing_ok=True)
        env=os.environ.copy();env['LINKOS_BRIDGE_OUTPUT']=str(bridge)
        log=(out/'tls-host.log').open('w',encoding='utf-8')
        host=subprocess.Popen(['cargo','test','--manifest-path',str(root/'windows/src-tauri/Cargo.toml'),'android_notification_host','--','--ignored','--nocapture'],cwd=root,env=env,stdout=log,stderr=subprocess.STDOUT,creationflags=subprocess.CREATE_NO_WINDOW)
        deadline=time.monotonic()+120
        while not (bridge/'qr.json').exists():
            assert host.poll() is None and time.monotonic()<deadline,'TLS host not ready';time.sleep(.25)
        call('push',str(bridge/'qr.json'),'/data/local/tmp/notification-bridge.json')
        call('shell','run-as','dev.linkos.app','cp','/data/local/tmp/notification-bridge.json','files/notification-bridge.json')
        result=call('shell','am','instrument','-w','-r','-e','class','dev.linkos.app.notifications.NotificationBridgeDeviceTest','dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner')
        (out/'tls-device.txt').write_text(result,encoding='utf-8');assert 'OK (1 test)' in result,result[:2500]
        assert host.wait(timeout=20)==0 and (bridge/'passed.json').exists(),'TLS host failed'
        print('Android native adapter and authenticated TLS notification actions: passed')
        # Real native settings page preview, no synthetic online device.
        result=call('shell','am','instrument','-w','-r','-e','class','dev.linkos.app.notifications.NotificationSettingsDeviceTest','dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner')
        (out/'settings.txt').write_text(result,encoding='utf-8');assert 'OK (1 test)' in result,result
        png=subprocess.run([adb,'-s',serial,'exec-out','run-as','dev.linkos.app','cat','files/notification-settings.png'],capture_output=True,check=True).stdout
        (out/'android-settings.png').write_bytes(png)
    finally:
        if host and host.poll() is None:host.terminate();host.wait(timeout=20)
        if log:log.close()
        call('shell','am','force-stop','dev.linkos.app',check=False)
        call('shell','rm','-f','/data/local/tmp/notification-bridge.json',check=False)
        call('shell','run-as','dev.linkos.app','rm','-f','files/notification-bridge.json',check=False)
        call('shell','run-as','dev.linkos.app','rm','-f','files/notification-settings.png',check=False)
        (bridge/'qr.json').unlink(missing_ok=True)
        if component not in original_listeners:call('shell','cmd','notification','disallow_listener',component,check=False)
        for package in ['dev.linkos.notificationfixture','dev.linkos.app.test','dev.linkos.app']:
            # This script accepts only dedicated AVDs. Restore its verified pre-test
            # debug APK across version bumps, preserving data; never use -d on phones.
            if package in backups:call('install','-r','-d','-t',str(backups[package]))
            else:call('uninstall',package,check=False)
        (out/'cleanup.json').write_text(json.dumps({'host_stopped':host is None or host.poll() is not None,'restored_packages':list(backups),'listener_restored':True}),encoding='utf-8')
if __name__=='__main__':
    sys.stdout.reconfigure(encoding='utf-8');main()
