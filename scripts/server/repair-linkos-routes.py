"""Repair only additive LinkOS static routes for an already published exact release."""
import argparse,datetime,hashlib,json,os,pathlib,re,subprocess

def sha(path):
    with path.open('rb') as stream:return hashlib.file_digest(stream,'sha256').hexdigest()
def validate(root):
    expected={'route-repair.json','linkos-updates.conf','publish-linkos.py','repair-linkos-routes.py'}
    hashes=json.loads((root/'package-sha256.json').read_text())
    if set(hashes)!=expected or {p.name for p in root.iterdir()}!=expected|{'package-sha256.json'}:raise ValueError('Unexpected repair package')
    for name,value in hashes.items():
        if (root/name).is_symlink() or sha(root/name)!=value:raise ValueError('Repair checksum mismatch')
    spec=json.loads((root/'route-repair.json').read_text())
    if spec['version']!='0.2.1' or spec['version_code']!=4 or spec['original_upload']!='linkos-release-0-2-1-01a14e6b':raise ValueError('Only this exact published repair is allowed')
    paths={'windows/0.2.1/LinkOS-0.2.1-setup.exe','windows/0.2.1/delta.json','windows/0.2.1/from-0.2.0.ldp','android/4/LinkOS.apk','android/4/delta.json','android/4/from-0.2.0.ldp'}
    if set(spec['files'])!=paths:raise ValueError('Unexpected published file set')
    for value in spec['files'].values():
        if type(value['size'])!=int or value['size']<=0 or not re.fullmatch('[a-f0-9]{64}',value['sha256']):raise ValueError('Invalid published fingerprint')
    if not re.fullmatch('[a-f0-9]{64}',spec['old_config_sha256']):raise ValueError('Invalid configuration fingerprint')
    return spec
def repair(root):
    import fcntl,importlib.util
    spec=validate(root);lock=open('/var/lock/aurora-release.lock','a');fcntl.flock(lock,fcntl.LOCK_EX|fcntl.LOCK_NB)
    base=pathlib.Path('/opt/linkos-updates');snippet=pathlib.Path('/etc/nginx/snippets/linkos-updates.conf');old=snippet.read_bytes();new=(root/'linkos-updates.conf').read_bytes()
    if hashlib.sha256(old).hexdigest()!=spec['old_config_sha256'] or not new.startswith(old):raise ValueError('Existing routes changed; never overwrite another change')
    for name,value in spec['files'].items():
        path=base/name
        if path.is_symlink() or not path.resolve(strict=True).is_relative_to(base) or path.stat().st_size!=value['size'] or sha(path)!=value['sha256']:raise ValueError('Published package differs')
    for platform,name in [('windows','windows-latest.json'),('android','android-latest.json')]:
        if (base/platform/'latest.json').read_bytes()!=(root.parent/spec['original_upload']/name).read_bytes():raise ValueError('Current channel changed')
    module_spec=importlib.util.spec_from_file_location('publisher',root/'publish-linkos.py');publisher=importlib.util.module_from_spec(module_spec);module_spec.loader.exec_module(publisher)
    backup=pathlib.Path('/var/backups/nuxus-homepage')/('linkos-routes-0.2.1-'+datetime.datetime.now(datetime.timezone.utc).strftime('%Y%m%d%H%M%S'));backup.mkdir(mode=0o700);(backup/'linkos-updates.conf').write_bytes(old)
    try:
        publisher.atomic(snippet,new);subprocess.run(['nginx','-t'],check=True);subprocess.run(['systemctl','reload','nginx'],check=True)
        original=root.parent/spec['original_upload'];release=json.loads((original/'release.json').read_text());publisher.verify_delta_routes(original,release)
        for name,value in spec['files'].items():
            if sha(base/name)!=value['sha256']:raise ValueError('Immutable package changed')
        result={'status':'routes_repaired','version':'0.2.1','version_code':4,'backup':str(backup),'config_sha256':sha(snippet),'published_packages_unchanged':True}
        (backup/'receipt.json').write_text(json.dumps(result,indent=2));print(json.dumps(result))
    except BaseException:
        publisher.atomic(snippet,old);subprocess.run(['nginx','-t'],check=True);subprocess.run(['systemctl','reload','nginx'],check=True);raise
if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('directory',type=pathlib.Path);a=p.parse_args();root=a.directory.resolve(strict=True)
    if os.geteuid()!=0 or root.parent!=pathlib.Path('/home/ubuntu') or not root.name.startswith('linkos-route-repair-'):raise SystemExit('Unexpected repair root')
    repair(root)
