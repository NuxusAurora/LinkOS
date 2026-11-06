"""Append only a matching LinkOS release article, preserving previous page bytes."""
import argparse, hashlib, html, json, os, pathlib, re, subprocess

def article(version,code,notes,date):
    if not re.fullmatch(r'[0-9]+\.[0-9]+\.[0-9]+',version) or type(code)!=int or code<1 or not re.fullmatch(r'\d{4}-\d{2}-\d{2}',date) or not notes.startswith('# LinkOS '+version+'\n') or len(notes.encode())>8192:raise ValueError('Invalid canonical notes')
    body=[];listed=False
    for line in notes.splitlines()[1:]:
        if not line.startswith('- ') and listed:body.append('</ul>');listed=False
        if line.startswith('## '):body.append('<h3>'+html.escape(line[3:])+'</h3>')
        elif line.startswith('- '):
            if not listed:body.append('<ul>');listed=True
            text=html.escape(line[2:])
            text=re.sub(r'\[([^]]+)\]\((https://space\.nuxusaurora\.com/[^\s)]+)\)',r'<a href="\2">\1</a>',text)
            body.append('<li>'+text+'</li>')
        elif line.strip():body.append('<p>'+html.escape(line)+'</p>')
    if listed:body.append('</ul>')
    return f'<article id="release-{version.replace(".","-")}" data-version="{version}"><h2>{version}</h2><p class="meta"><time datetime="{date}">{date}</time> · Windows x64 / Android 12+（code{code}）</p>'+''.join(body)+'</article>'
def append(old,new,version):
    if f'data-version="{version}"' in old:raise ValueError('Announcement already published')
    marker='<article id="release-'
    if old.count(marker)<1:raise ValueError('Announcement structure changed')
    at=old.index(marker);updated=old[:at]+new+old[at:]
    if updated.replace(new,'',1)!=old:raise ValueError('Previous announcements changed')
    return updated
def publish(root,expected,date):
    import fcntl
    release=json.loads((root/'release.json').read_text());version=release['version'];code=release['version_code']
    notes=json.loads((root/'windows-latest.json').read_text())['notes'];new=article(version,code,notes,date)
    with open('/var/lock/aurora-release.lock','a') as lock:
        fcntl.flock(lock,fcntl.LOCK_EX|fcntl.LOCK_NB)
        if json.loads(pathlib.Path('/opt/linkos-updates/windows/latest.json').read_text())['version']!=version:raise ValueError('Main release mismatch')
        path=pathlib.Path('/var/www/nuxus-homepage/cn-current').resolve(strict=True)/'projects/linkos/updates/index.html';before=path.read_bytes()
        if hashlib.sha256(before).hexdigest()!=expected:raise ValueError('Announcement page changed')
        after=append(before.decode(),new,version).encode();pending=path.with_suffix('.linkos-pending');pending.write_bytes(after);pending.chmod(0o644);os.replace(pending,path)
        try:
            reply=subprocess.run(['curl','--fail','--silent','--show-error','--max-time','15','-H','Host: space.nuxusaurora.com','http://127.0.0.1:18787/projects/linkos/updates/'],check=True,capture_output=True)
            # Space nginx injects its existing routing bootstrap into HTML responses.
            served=after.replace(b'<head>',b'<head><script src="/__aurora_route.js"></script>',1)
            if reply.stdout!=served:raise ValueError('Served announcement differs')
        except BaseException:pending.write_bytes(before);pending.chmod(0o644);os.replace(pending,path);raise
        print(json.dumps({'status':'published','version':version,'page_sha256':hashlib.sha256(after).hexdigest(),'previous_sha256':expected}))
if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('directory',type=pathlib.Path);p.add_argument('--previous-sha256',required=True);p.add_argument('--date',required=True);a=p.parse_args();root=a.directory.resolve(strict=True)
    if os.geteuid()!=0 or root.parent!=pathlib.Path('/home/jacky') or not re.fullmatch('linkos-release-[A-Za-z0-9-]+',root.name) or not re.fullmatch('[a-f0-9]{64}',a.previous_sha256):raise SystemExit('Unexpected notes directory or checksum')
    publish(root,a.previous_sha256,a.date)
