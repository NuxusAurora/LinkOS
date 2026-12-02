"""API36 direct share over real TLS and authenticated desktop API; queue required."""
import argparse, hashlib, importlib.util, json, os, subprocess, sys, time
from pathlib import Path

ROOT=Path(__file__).resolve().parents[1]

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('--ticket',type=int,required=True);p.add_argument('--owner',required=True)
    p.add_argument('--out',type=Path,required=True);p.add_argument('--serial',default='emulator-5580',choices=['emulator-5580','emulator-5582'])
    args=p.parse_args();out=args.out.resolve();out.mkdir(parents=True,exist_ok=True)
    q=subprocess.run([sys.executable,'-B',str(ROOT/'.agents/skills/linkos-test-queue/scripts/reserve.py'),'status'],cwd=ROOT,capture_output=True,text=True,check=True)
    ticket=next(t for t in json.loads(q.stdout)['tickets'] if t['ticket']==args.ticket and t['owner']==args.owner)
    if ticket['state']!='active' or not ticket.get('ready') or Path(ticket['worktree']).resolve()!=ROOT.resolve():
        raise RuntimeError('Active ready reservation for this worktree required')
    assert ticket.get('resources')==['global-exclusive'],'This driver needs a global-exclusive reservation'
    adb=str(Path(os.environ['LOCALAPPDATA'])/'Android/Sdk/platform-tools/adb.exe')
    def call(*argv,check=True):
        r=subprocess.run([adb,'-s',args.serial,*argv],capture_output=True,check=False)
        if check and r.returncode:raise RuntimeError(r.stderr.decode(errors='replace')[-1000:])
        return r.stdout
    assert call('shell','getprop','sys.boot_completed').strip()==b'1'
    spec=importlib.util.spec_from_file_location('share_api',ROOT/'scripts/desktop-api.py');api=importlib.util.module_from_spec(spec);spec.loader.exec_module(api)
    bridge=out/'bridge';bridge.mkdir(exist_ok=True)
    for name in ['qr.json','ready.json','host-finish']:(bridge/name).unlink(missing_ok=True)
    env=os.environ.copy();env['LINKOS_BRIDGE_OUTPUT']=str(bridge)
    host=None;device=None;mapping=None
    with (out/'host.log').open('w',encoding='utf-8') as hostlog,(out/'device.log').open('w',encoding='utf-8') as devlog:
        try:
            cargo=str(Path(env['CARGO_HOME'])/'bin/cargo.exe')
            host=subprocess.Popen([cargo,'test','--manifest-path',str(ROOT/'windows/src-tauri/Cargo.toml'),'android_direct_share_host','--','--ignored','--nocapture'],cwd=ROOT,env=env,stdout=hostlog,stderr=subprocess.STDOUT,creationflags=subprocess.CREATE_NO_WINDOW)
            deadline=time.monotonic()+90
            while not (bridge/'ready.json').exists():
                assert host.poll() is None and time.monotonic()<deadline,'Direct share host failed to start';time.sleep(.2)
            qr=json.loads((bridge/'qr.json').read_text('utf-8'));port=int(qr['endpoint'].split(':')[2].split('/')[0]);candidate=f'tcp:{port}'
            call('reverse','--no-rebind',candidate,candidate);mapping=candidate
            call('push',str(bridge/'qr.json'),'/data/local/tmp/direct-share-qr.json');call('shell','run-as','dev.linkos.app','mkdir','-p','files')
            call('shell','run-as','dev.linkos.app','cp','/data/local/tmp/direct-share-qr.json','files/direct-share-qr.json');call('shell','rm','/data/local/tmp/direct-share-qr.json')
            device=subprocess.Popen([adb,'-s',args.serial,'shell','am','instrument','-w','-r','-e','class','dev.linkos.app.relay.DirectShareBridgeDeviceTest','dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner'],stdout=devlog,stderr=subprocess.STDOUT,creationflags=subprocess.CREATE_NO_WINDOW)
            deadline=time.monotonic()+70;phone=None
            while phone is None:
                assert device.poll() is None and time.monotonic()<deadline,'Phone share failed before receipt'
                rows=api.call(bridge/'state','GET','/v1/chat');phone=next((r for r in rows if not r['outgoing'] and r['text']=='https://example.com/phone-share'),None);time.sleep(.2)
            api.call(bridge/'state','POST','/v1/chat',{'device':phone['peer_id'],'text':'https://example.com/desktop-share'})
            assert device.wait(timeout=70)==0
            devlog.flush();result=(out/'device.log').read_text('utf-8');assert 'OK (1 test)' in result and 'FAILURES' not in result,result[-2500:]
            report=json.loads(call('shell','run-as','dev.linkos.app','cat','files/direct-share-report.json'))
            tasks=api.call(bridge/'state','GET','/v1/files')['tasks']
            for row in report['files']:
                task=next(t for t in tasks if t['name']==row['name'] and t['phase']=='completed')
                assert hashlib.sha256(Path(task['location']).read_bytes()).hexdigest()==row['sha256']
            (bridge/'host-finish').touch();assert host.wait(timeout=20)==0
            (out/'passed.json').write_text(json.dumps({'tls':True,'api':True,'links':'bidirectional ACK','files':report['files'],'uri':'Android MediaStore selection'}),encoding='utf-8')
            print('PASS API36 real TLS, HTTP API return link, PDF/PNG content-URI send and final SHA')
        finally:
            if device and device.poll() is None:call('shell','am','force-stop','dev.linkos.app');device.wait(timeout=15)
            if host and host.poll() is None:(bridge/'host-finish').touch();host.wait(timeout=30)
            if mapping:call('reverse','--remove',mapping,check=False)
            call('shell','rm','-f','/data/local/tmp/direct-share-qr.json',check=False)
            call('shell','run-as','dev.linkos.app','rm','-f','files/direct-share-qr.json','files/direct-share-report.json',check=False)
            (bridge/'qr.json').unlink(missing_ok=True)

if __name__=='__main__':
    sys.stdout.reconfigure(encoding='utf-8');main()
