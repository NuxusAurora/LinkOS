"""Publish only an immutable LinkOS release using Aurora's existing release lock."""
import argparse, base64, datetime, hashlib, json, os, pathlib, re, shutil, subprocess, sys, time

def sha(path):
    digest=hashlib.sha256()
    with path.open('rb') as stream:
        for block in iter(lambda:stream.read(65536),b''):digest.update(block)
    return digest.hexdigest()
def atomic(path,data):
    pending=path.with_name(path.name+'.linkos-pending');pending.write_bytes(data);pending.chmod(0o644);os.replace(pending,path)
def tool_card(version,code,name):
    return f'<article class="aurora-tool" id="linkos-download"><div class="aurora-tool-copy"><h3><a data-project-announcement href="/projects/linkos/updates/">LinkOS</a></h3><p>手机与电脑互联</p><span>{version}</span><a class="project-notice-link" data-project-announcement href="/projects/linkos/updates/">更新公告</a></div><div class="aurora-tool-action"><a class="button primary" href="/updates/linkos/windows/{version}/{name}" download>下载 Windows 版</a><a class="button subtle" href="/updates/linkos/android/{code}/LinkOS.apk" download>下载 Android 版</a><small>Windows x64 · Android 12+</small></div></article>'
def validate(root):
    hashes=json.loads((root/'package-sha256.json').read_text())
    if set(hashes)!={p.name for p in root.iterdir() if p.is_file() and p.name!='package-sha256.json'}:raise ValueError('Unexpected upload files')
    for name,digest in hashes.items():
        if pathlib.PurePath(name).name!=name or not re.fullmatch('[a-f0-9]{64}',digest) or sha(root/name)!=digest:raise ValueError('Upload checksum mismatch')
    release=json.loads((root/'release.json').read_text());version=release['version'];code=release['version_code']
    if not re.fullmatch(r'[0-9]+\.[0-9]+\.[0-9]+',version) or type(code)!=int or code<1 or not re.fullmatch('[a-f0-9]{40}',release['source_commit']):raise ValueError('Invalid release identity')
    name=f'LinkOS-{version}-setup.exe'
    expected={name,'LinkOS.apk','release.json','windows-latest.json','android-latest.json','publish-linkos.py','linkos-updates.conf'}
    previous=release.get('delta_base_version')
    if previous is not None:
        if not isinstance(previous,str) or not re.fullmatch(r'[0-9]+\.[0-9]+\.[0-9]+',previous) or tuple(map(int,previous.split('.')))>=tuple(map(int,version.split('.'))):raise ValueError('Invalid delta base')
        expected|={f'{p}-from-{previous}.ldp' for p in ['windows','android']}|{'windows-delta.json','android-delta.json'}
    if set(hashes)!=expected or release['installer']!=name:raise ValueError('Invalid release files')
    win=json.loads((root/'windows-latest.json').read_text());android=json.loads((root/'android-latest.json').read_text())
    entry=win['platforms']['windows-x86_64']
    if win['version']!=version or entry['url']!=f'https://space.nuxusaurora.com/updates/linkos/windows/{version}/{name}' or android!={'package':'dev.linkos.app','version':version,'version_code':code,'size':(root/'LinkOS.apk').stat().st_size,'sha256':sha(root/'LinkOS.apk'),'url':f'https://space.nuxusaurora.com/updates/linkos/android/{code}/LinkOS.apk'}:raise ValueError('Invalid update manifests')
    comment=base64.b64decode(entry['signature'],validate=True).decode()
    if not any(line.endswith('\tversion:'+version) for line in comment.splitlines()):raise ValueError('Signed version missing')
    if previous is not None:
        for platform,target in [('windows',root/name),('android',root/'LinkOS.apk')]:
            patch=root/f'{platform}-from-{previous}.ldp';info=root/f'{platform}-delta.json'
            if info.stat().st_size>16384:raise ValueError('Delta metadata too large')
            metadata=json.loads(info.read_text());keys={'format','base_version','target_version','base_size','base_sha256','target_size','target_sha256','patch_size','patch_sha256'}
            if set(metadata)!=keys or metadata['format']!='linkos-copy-v1' or metadata['base_version']!=previous or metadata['target_version']!=version:raise ValueError('Invalid delta identity')
            if any(type(metadata[k])!=int or not 0<metadata[k]<=350*1024*1024 for k in ['base_size','target_size','patch_size']) or any(not isinstance(metadata[k],str) or not re.fullmatch('[a-f0-9]{64}',metadata[k]) for k in ['base_sha256','target_sha256','patch_sha256']):raise ValueError('Invalid delta bounds')
            if metadata['patch_size']!=patch.stat().st_size or metadata['patch_sha256']!=sha(patch) or metadata['target_size']!=target.stat().st_size or metadata['target_sha256']!=sha(target):raise ValueError('Invalid delta payload')
    return release
def check_staged(directory,expected,resume):
    if not directory.exists():return False
    if not resume:raise ValueError('Published versions are immutable; explicit staged recovery required')
    if directory.is_symlink() or {p.name for p in directory.iterdir()}!=set(expected):raise ValueError('Staged release contains unexpected files')
    for name,source in expected.items():
        target=directory/name
        if target.is_symlink() or not target.is_file() or sha(target)!=sha(source):raise ValueError('Staged release differs; never overwrite it')
    return True
def wait_manifest(url,expected,timeout=20):
    # Reload signals are asynchronous. This retries reads only, never deployment.
    deadline=time.monotonic()+timeout;detail=''
    while True:
        result=subprocess.run(['curl','--fail','--silent','--show-error','--max-time','5','-H','Host: space.nuxusaurora.com','http://127.0.0.1:18787'+url.removeprefix('https://space.nuxusaurora.com')],capture_output=True)
        if result.returncode==0:
            try:
                if json.loads(result.stdout)==expected:return
            except (ValueError,UnicodeError):pass
        detail=result.stderr.decode('utf-8',errors='replace')[-512:]
        if time.monotonic()>=deadline:raise RuntimeError('Published manifest not ready: '+url+' '+detail)
        time.sleep(.25)

def wait_size(url,size,timeout=20):
    deadline=time.monotonic()+timeout
    while True:
        result=subprocess.run(['curl','--head','--fail','--silent','--show-error','--max-time','5','-H','Host: space.nuxusaurora.com','http://127.0.0.1:18787'+url.removeprefix('https://space.nuxusaurora.com')],capture_output=True)
        headers=result.stdout.decode('ascii',errors='replace')
        lengths=re.findall(r'^Content-Length:\s*([0-9]+)\s*$',headers,flags=re.I|re.M)
        if result.returncode==0 and re.search(r'^HTTP/\S+ 200\b',headers,flags=re.M) and lengths and int(lengths[-1])==size:return
        if time.monotonic()>=deadline:raise RuntimeError('Published download not ready: '+url)
        time.sleep(.25)

def verify_delta_routes(root,release):
    previous=release.get('delta_base_version')
    if previous is None:return
    for platform,part in [('windows',release['version']),('android',str(release['version_code']))]:
        base=f'https://space.nuxusaurora.com/updates/linkos/{platform}/{part}'
        wait_manifest(base+'/delta.json',json.loads((root/f'{platform}-delta.json').read_text()))
        wait_size(base+f'/from-{previous}.ldp',(root/f'{platform}-from-{previous}.ldp').stat().st_size)
def publish(root,resume_staged=False):
    import fcntl
    release=validate(root);version=release['version'];code=release['version_code'];name=release['installer']
    lock=open('/var/lock/aurora-release.lock','a');fcntl.flock(lock,fcntl.LOCK_EX|fcntl.LOCK_NB)
    base=pathlib.Path('/opt/linkos-updates');win=base/'windows'/version;android=base/'android'/str(code)
    current=base/'windows/latest.json'
    if current.exists() and tuple(map(int,json.loads(current.read_text())['version'].split('.')))>=tuple(map(int,version.split('.'))):raise ValueError('Version must increase')
    old_android=base/'android/latest.json'
    if old_android.exists() and json.loads(old_android.read_text())['version_code']>=code:raise ValueError('Android version code must increase')
    win_files={name:root/name,'latest.json':root/'windows-latest.json'}
    android_files={'LinkOS.apk':root/'LinkOS.apk','latest.json':root/'android-latest.json'}
    previous=release.get('delta_base_version')
    if previous is not None:
        for platform,files in [('windows',win_files),('android',android_files)]:
            files['delta.json']=root/f'{platform}-delta.json';files[f'from-{previous}.ldp']=root/f'{platform}-from-{previous}.ldp'
    win_staged=check_staged(win,win_files,resume_staged);android_staged=check_staged(android,android_files,resume_staged)
    web=pathlib.Path('/var/www/nuxus-homepage/cn-current').resolve(strict=True)
    shared=pathlib.Path('/etc/aurora-space/nginx/aurora-public-updates.conf');snippet=pathlib.Path('/etc/aurora-space/nginx/linkos-updates.conf')
    targets=[shared,snippet,base/'windows/latest.json',base/'android/latest.json',web/'portal/tools-view.js',web/'portal/app.js',web/'index.html']
    backup=pathlib.Path('/var/backups/nuxus-homepage')/('linkos-'+version+'-'+datetime.datetime.now(datetime.timezone.utc).strftime('%Y%m%d%H%M%S'));backup.mkdir(mode=0o700,parents=True)
    originals={p:p.read_bytes() if p.exists() else None for p in targets}
    for index,(path,data) in enumerate(originals.items()):
        if data is not None:(backup/f'{index}-{path.name}').write_bytes(data)
    (backup/'paths.json').write_text(json.dumps([str(p) for p in targets]))
    try:
        for directory,files,staged in [(win,win_files,win_staged),(android,android_files,android_staged)]:
            if not staged:
                directory.mkdir(parents=True)
                for filename,source in files.items():
                    target=directory/filename;shutil.copyfile(source,target);target.chmod(0o644)
        atomic(snippet,(root/'linkos-updates.conf').read_bytes())
        include=b'include /etc/aurora-space/nginx/linkos-updates.conf;\n'
        if include not in shared.read_bytes():atomic(shared,include+shared.read_bytes())
        subprocess.run(['/opt/aurora-space-nginx/nginx','-t','-c','/etc/aurora-space/nginx/nginx.conf'],check=True)
        atomic(base/'windows/latest.json',(root/'windows-latest.json').read_bytes());atomic(base/'android/latest.json',(root/'android-latest.json').read_bytes())
        tools=(web/'portal/tools-view.js').read_text()
        row=tool_card(version,code,name)
        if 'id="linkos-download"' in tools:tools,count=re.subn(r'<article class="aurora-tool" id="linkos-download">.*?</article>',lambda _:row,tools,count=1,flags=re.S);assert count==1
        else:
            if tools.count('</section>`;')!=1:raise ValueError('Homepage structure changed')
            tools=tools.replace('</section>`;',row+'</section>`;',1)
        atomic(web/'portal/tools-view.js',tools.encode())
        app=(web/'portal/app.js').read_text();app,count=re.subn(r"(['\"])\./tools-view\.js(?:\?[^'\"]*)?\1",lambda m:m.group(1)+'./tools-view.js?v=linkos-'+version+m.group(1),app,count=1)
        if count!=1:raise ValueError('Homepage tools import changed')
        atomic(web/'portal/app.js',app.encode())
        index=(web/'index.html').read_text();index,count=re.subn(r'portal/app\.js(?:\?[^"\s]*)?',lambda _:f'portal/app.js?v=linkos-{version}',index,count=1)
        if count!=1:raise ValueError('Homepage entry changed')
        atomic(web/'index.html',index.encode())
        subprocess.run(['systemctl','reload','aurora-space-nginx'],check=True)
        for platform in ['windows','android']:
            wait_manifest(f'https://space.nuxusaurora.com/updates/linkos/{platform}/latest.json',json.loads((root/f'{platform}-latest.json').read_text()))
        verify_delta_routes(root,release)
        receipt={'status':'published',**release,'backup':str(backup),'windows':f'https://space.nuxusaurora.com/updates/linkos/windows/{version}/{name}','android':f'https://space.nuxusaurora.com/updates/linkos/android/{code}/LinkOS.apk','page':'https://space.nuxusaurora.com/#tools'}
        (backup/'receipt.json').write_text(json.dumps(receipt,ensure_ascii=False,indent=2));print(json.dumps(receipt,ensure_ascii=False))
    except BaseException:
        for path,data in originals.items():
            if data is None:path.unlink(missing_ok=True)
            else:atomic(path,data)
        subprocess.run(['/opt/aurora-space-nginx/nginx','-t','-c','/etc/aurora-space/nginx/nginx.conf'],check=True);subprocess.run(['systemctl','reload','aurora-space-nginx'],check=True)
        raise
if __name__=='__main__':
    parser=argparse.ArgumentParser();parser.add_argument('directory',type=pathlib.Path);parser.add_argument('--resume-staged',action='store_true',help='Explicit operator-authorized recovery; accepts only identical staged bytes')
    args=parser.parse_args()
    if os.geteuid()!=0:raise SystemExit('Requires sudo')
    source=args.directory.resolve(strict=True)
    if source.parent!=pathlib.Path('/home/jacky') or not re.fullmatch(r'linkos-release-[A-Za-z0-9-]+',source.name):raise SystemExit('Unexpected upload directory')
    publish(source,args.resume_staged)
