"""Publish only the separately verified optional gamepad payloads; never install a driver."""
import argparse, hashlib, json, os, pathlib, re, shutil, subprocess

BASE='https://nuxusaurora.cn/updates/linkos/modules/gamepad/'
def sha(path):
    with path.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()
def validate(root):
    identity=json.loads((root/'publication.json').read_text('utf-8'))
    if set(identity)!={'app_version','source_commit','first_stage_ticket'} or not re.fullmatch(r'[0-9]+\.[0-9]+\.[0-9]+',identity['app_version']) or not re.fullmatch('[a-f0-9]{40}',identity['source_commit']) or type(identity['first_stage_ticket'])!=int or identity['first_stage_ticket']<1:raise ValueError('Invalid publication evidence')
    files={};versions={}
    supported={'android':'LinkOS-Gamepad.apk','android-embedded':'LinkOS-Gamepad.apk','windows-x86_64':'linkos-gamepad.exe'}
    platforms=[p for p in supported if (root/p/'latest.json').is_file()]
    if not platforms:raise ValueError('No component manifests')
    for platform in platforms:
        file=supported[platform]
        manifest=root/platform/'latest.json'
        if manifest.stat().st_size>8192:raise ValueError('Manifest too large')
        offer=json.loads(manifest.read_text('utf-8'));keys={'v','module','platform','version','url','size','sha256'}|({'code'} if platform in ('android','android-embedded') else set())|({'host_api'} if platform=='android-embedded' else set())
        if set(offer)!=keys or offer['v']!=1 or offer['module']!='gamepad' or offer['platform']!=platform or not re.fullmatch(r'[0-9]+\.[0-9]+\.[0-9]+',offer['version']):raise ValueError('Invalid component identity')
        if platform in ('android','android-embedded') and (type(offer['code'])!=int or offer['code']<1):raise ValueError('Invalid APK code')
        if platform=='android-embedded' and (type(offer['host_api'])!=int or offer['host_api']!=1):raise ValueError('Unsupported embedded host API')
        part=str(offer['code']) if platform in ('android','android-embedded') else offer['version'];versions[platform]=part
        payload=root/platform/part/file
        if offer['url']!=f'{BASE}{platform}/{part}/{file}' or type(offer['size'])!=int or not 0<offer['size']<=32*1024*1024 or offer['size']!=payload.stat().st_size or offer['sha256']!=sha(payload):raise ValueError('Invalid component payload')
        files[f'{platform}/{part}/{file}']=payload;files[f'{platform}/latest.json']=manifest
        if platform in ('android-embedded','windows-x86_64'):
            signature=root/platform/'latest.json.sig'
            if not 0<signature.stat().st_size<=2048 or not signature.read_bytes().startswith(b'untrusted comment:'):raise ValueError('Signed manifest required')
            files[f'{platform}/latest.json.sig']=signature
    expected=set(files)|{'publication.json','publish-gamepad.py'}
    hashes=json.loads((root/'package-sha256.json').read_text('utf-8'))
    actual={p.relative_to(root).as_posix() for p in root.rglob('*') if p.is_file()}
    if actual!=expected|{'package-sha256.json'} or set(hashes)!=expected or any(p.is_symlink() for p in root.rglob('*')):raise ValueError('Unexpected upload files')
    if any(not re.fullmatch('[a-f0-9]{64}',digest) or sha(root/name)!=digest for name,digest in hashes.items()):raise ValueError('Upload checksum mismatch')
    return identity,versions,files
def atomic(path,data):
    pending=path.with_name(path.name+'.gamepad-pending');pending.write_bytes(data);pending.chmod(0o644);os.replace(pending,path)
def publish(root):
    import fcntl
    identity,versions,files=validate(root)
    with open('/var/lock/aurora-release.lock','a') as lock:
        fcntl.flock(lock,fcntl.LOCK_EX|fcntl.LOCK_NB)
        base=pathlib.Path('/opt/linkos-updates')
        if json.loads((base/'windows/latest.json').read_text())['version']!=identity['app_version']:raise ValueError('Publish matching main release first')
        target=base/'modules/gamepad'
        for platform,version in versions.items():
            if (target/platform/version).exists():raise ValueError('Component versions are immutable')
        latest={target/name:source for name,source in files.items() if '/latest.json' in name}
        originals={p:p.read_bytes() if p.exists() else None for p in latest}
        try:
            for name,source in files.items():
                destination=target/name;destination.parent.mkdir(parents=True,exist_ok=True)
                if destination.parent.is_symlink():raise ValueError('Linked component directory')
                if destination not in latest:shutil.copyfile(source,destination);destination.chmod(0o644)
            for path,source in latest.items():atomic(path,source.read_bytes())
            for name,source in files.items():
                url=BASE+name
                reply=subprocess.run(['curl','--fail','--silent','--show-error','--max-time','15','--resolve','nuxusaurora.cn:443:127.0.0.1',url],check=True,capture_output=True)
                if hashlib.sha256(reply.stdout).hexdigest()!=sha(source):raise ValueError('Served component differs')
            print(json.dumps({'status':'published','module':'gamepad',**identity,'versions':versions}))
        except BaseException:
            for path,data in originals.items():
                if data is None:path.unlink(missing_ok=True)
                else:atomic(path,data)
            raise
if __name__=='__main__':
    parser=argparse.ArgumentParser();parser.add_argument('directory',type=pathlib.Path);args=parser.parse_args();root=args.directory.resolve(strict=True)
    if os.geteuid()!=0 or root.parent!=pathlib.Path('/home/ubuntu') or not re.fullmatch('linkos-gamepad-release-[A-Za-z0-9-]+',root.name):raise SystemExit('Unexpected component upload directory or user')
    publish(root)
