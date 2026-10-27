"""Publish only the separately verified optional sky-island payloads; never install a driver."""
import argparse, hashlib, html, json, os, pathlib, re, shutil, subprocess

BASE='https://nuxusaurora.cn/updates/linkos/games/sky-island/'
def sha(path):
    with path.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()

def notes_bundle(root,platforms):
    note=root/'release-notes.md';meta=root/'release-notes.json'
    if not note.exists() and not meta.exists():return None
    if platforms not in (['android-embedded'],['android-embedded','windows-x86_64']) or not note.is_file() or not meta.is_file() or not 0<note.stat().st_size<=8192 or not 0<meta.stat().st_size<=2048:raise ValueError('Invalid component announcement files')
    offer=json.loads((root/'android-embedded/latest.json').read_text('utf-8'))
    value=json.loads(meta.read_text('utf-8'));text=note.read_text('utf-8')
    if set(value)!={'version','platform','date','notes_sha256','page_base_sha256'} or value['version']!=offer['version'] or value['platform']!=('all' if len(platforms)==2 else 'android-embedded') or not re.fullmatch(r'\d{4}-\d{2}-\d{2}',value['date']) or any(not re.fullmatch('[a-f0-9]{64}',value[k]) for k in ['notes_sha256','page_base_sha256']) or value['notes_sha256']!=sha(note):raise ValueError('Invalid component announcement identity')
    paired=len(platforms)==2
    desktop=json.loads((root/'windows-x86_64/latest.json').read_text('utf-8')) if paired else None
    if paired and desktop['version']!=offer['version']:raise ValueError('Paired component versions differ')
    title=f"空岛枪战 {offer['version']}" if paired else f"空岛枪战 Android 控制器 {offer['version']}"
    if text.splitlines()[0]!='# '+title or any(ord(c)<32 and c not in '\n\r\t' or ord(c)==127 for c in text):raise ValueError('Component announcement version differs')
    body=[];listed=False
    for line in text.splitlines()[1:]:
        if not line.startswith('- ') and listed:body.append('</ul>');listed=False
        if line.startswith('- '):
            if not listed:body.append('<ul>');listed=True
            body.append('<li>'+html.escape(line[2:])+'</li>')
        elif line.startswith('## '):body.append('<h3>'+html.escape(line[3:])+'</h3>')
        elif line.strip():body.append('<p>'+html.escape(line)+'</p>')
    if listed:body.append('</ul>')
    marker=('release-sky-island-' if paired else 'release-sky-island-android-')+offer['version'].replace('.','-')
    row=(f'<article id="{marker}" data-module="sky-island" data-platform="android-embedded" data-module-version="{offer["version"]}"><h2>{html.escape(title)}</h2><p class="meta"><time datetime="{value["date"]}">{value["date"]}</time> · Android code{offer["code"]}</p>'+''.join(body)+f'<p><a href="{html.escape(offer["url"],quote=True)}" download>下载 Android 控制器</a></p></article>').encode()
    if paired:
        row=row.replace(b'data-platform="android-embedded"',b'data-platform="android-embedded windows-x86_64"')
        link=f'<p><a href="{html.escape(desktop["url"],quote=True)}" download>下载 Windows 游戏</a></p>'.encode()
        row=row.replace(b'</article>',link+b'</article>')
    return value['page_base_sha256'],row

def append_note(before,expected,row):
    if hashlib.sha256(before).hexdigest()!=expected:raise ValueError('Announcement page changed')
    marker=row.split(b'>',1)[0]
    if marker in before:raise ValueError('Component announcement already exists')
    at=before.find(b'<article id="release-')
    if at<0:raise ValueError('Announcement structure changed')
    after=before[:at]+row+before[at:]
    if after.replace(row,b'',1)!=before:raise ValueError('Previous announcements changed')
    return after
def validate(root):
    identity=json.loads((root/'publication.json').read_text('utf-8'))
    if set(identity)!={'app_version','source_commit','first_stage_ticket'} or not re.fullmatch(r'[0-9]+\.[0-9]+\.[0-9]+',identity['app_version']) or not re.fullmatch('[a-f0-9]{40}',identity['source_commit']) or type(identity['first_stage_ticket'])!=int or identity['first_stage_ticket']<1:raise ValueError('Invalid publication evidence')
    files={};versions={}
    supported={'android-embedded':'LinkOS-SkyIsland.apk','windows-x86_64':'linkos-sky-island.exe'}
    platforms=[p for p in supported if (root/p/'latest.json').is_file()]
    if not platforms:raise ValueError('No component manifests')
    for platform in platforms:
        file=supported[platform]
        manifest=root/platform/'latest.json'
        if manifest.stat().st_size>8192:raise ValueError('Manifest too large')
        offer=json.loads(manifest.read_text('utf-8'));keys={'v','module','platform','version','url','size','sha256'}|({'code'} if platform in ('android','android-embedded') else set())|({'host_api'} if platform=='android-embedded' else set())
        if set(offer)!=keys or offer['v']!=1 or offer['module']!='sky-island' or offer['platform']!=platform or not re.fullmatch(r'[0-9]+\.[0-9]+\.[0-9]+',offer['version']):raise ValueError('Invalid component identity')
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
    expected=set(files)|{'publication.json','publish-sky-island.py'}
    if notes_bundle(root,platforms) is not None:expected|={'release-notes.md','release-notes.json'}
    hashes=json.loads((root/'package-sha256.json').read_text('utf-8'))
    actual={p.relative_to(root).as_posix() for p in root.rglob('*') if p.is_file()}
    if actual!=expected|{'package-sha256.json'} or set(hashes)!=expected or any(p.is_symlink() for p in root.rglob('*')):raise ValueError('Unexpected upload files')
    if any(not re.fullmatch('[a-f0-9]{64}',digest) or sha(root/name)!=digest for name,digest in hashes.items()):raise ValueError('Upload checksum mismatch')
    return identity,versions,files
def atomic(path,data):
    pending=path.with_name(path.name+'.sky-island-pending');pending.write_bytes(data);pending.chmod(0o644);os.replace(pending,path)
def publish(root):
    import fcntl
    identity,versions,files=validate(root)
    with open('/var/lock/aurora-release.lock','a') as lock:
        fcntl.flock(lock,fcntl.LOCK_EX|fcntl.LOCK_NB)
        base=pathlib.Path('/opt/linkos-updates')
        if json.loads((base/'windows/latest.json').read_text())['version']!=identity['app_version']:raise ValueError('Publish matching main release first')
        target=base/'games/sky-island'
        for platform,version in versions.items():
            if (target/platform/version).exists():raise ValueError('Component versions are immutable')
        latest={target/name:source for name,source in files.items() if '/latest.json' in name}
        originals={p:p.read_bytes() if p.exists() else None for p in latest}
        notes=notes_bundle(root,list(versions));page=None;after=None
        if notes is not None:
            page=pathlib.Path('/var/www/nuxus-homepage/cn-current').resolve(strict=True)/'projects/linkos/updates/index.html'
            if page.is_symlink() or not 0<page.stat().st_size<=2*1024*1024:raise ValueError('Invalid announcement page')
            originals[page]=page.read_bytes();after=append_note(originals[page],*notes)
        try:
            for name,source in files.items():
                destination=target/name;destination.parent.mkdir(parents=True,exist_ok=True)
                if destination.parent.is_symlink():raise ValueError('Linked component directory')
                if destination not in latest:shutil.copyfile(source,destination);destination.chmod(0o644)
            for path,source in latest.items():atomic(path,source.read_bytes())
            if page is not None:atomic(page,after)
            for name,source in files.items():
                url=BASE+name
                reply=subprocess.run(['curl','--fail','--silent','--show-error','--max-time','15','--resolve','nuxusaurora.cn:443:127.0.0.1',url],check=True,capture_output=True)
                if hashlib.sha256(reply.stdout).hexdigest()!=sha(source):raise ValueError('Served component differs')
            if page is not None:
                reply=subprocess.run(['curl','--fail','--silent','--show-error','--max-time','15','--resolve','nuxusaurora.cn:443:127.0.0.1','https://nuxusaurora.cn/projects/linkos/updates/'],check=True,capture_output=True)
                if reply.stdout!=after:raise ValueError('Served component announcement differs')
            receipt={'status':'published','module':'sky-island',**identity,'versions':versions}
            if after is not None:receipt['announcement_sha256']=hashlib.sha256(after).hexdigest()
            print(json.dumps(receipt))
        except BaseException:
            for path,data in originals.items():
                if data is None:path.unlink(missing_ok=True)
                else:atomic(path,data)
            raise
if __name__=='__main__':
    parser=argparse.ArgumentParser();parser.add_argument('directory',type=pathlib.Path);args=parser.parse_args();root=args.directory.resolve(strict=True)
    if os.geteuid()!=0 or root.parent!=pathlib.Path('/home/ubuntu') or not re.fullmatch('linkos-sky-island-release-[A-Za-z0-9-]+',root.name):raise SystemExit('Unexpected component upload directory or user')
    publish(root)
