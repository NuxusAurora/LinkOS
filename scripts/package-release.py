"""Package an already validated, signed LinkOS release without touching production."""
import argparse, base64, hashlib, importlib.util, json, pathlib, re, shutil, subprocess
from datetime import datetime, timezone

def sha(path):
    with path.open('rb') as stream:
        return hashlib.file_digest(stream,'sha256').hexdigest()

def announcement(root,version):
    if not re.fullmatch(r'[0-9]+\.[0-9]+\.[0-9]+',version):raise ValueError('Invalid announcement version')
    text=(root/'docs/releases'/f'{version}.md').read_text(encoding='utf-8-sig').strip()
    title=text.splitlines()[0] if text else ''
    if title!=f'# LinkOS {version}' and not title.startswith(f'# LinkOS {version} · '):raise ValueError('Announcement version differs')
    if len(text.encode('utf-8'))>8192 or any(ord(c)<32 and c not in '\n\r\t' or ord(c)==127 for c in text):raise ValueError('Announcement too large or invalid')
    return text

def package(candidate,output,commit,verification,base_candidate=None):
    if not re.fullmatch(r'[0-9a-f]{40}',commit):raise ValueError('Exact source commit required')
    receipt=json.loads(verification.read_text('utf-8'))
    if receipt.get('first_stage')!='passed' or receipt.get('implementation_commit')!=commit:raise ValueError('Passing evidence for this implementation is required')
    root=pathlib.Path(__file__).resolve().parents[1]
    config=json.loads((root/'windows/src-tauri/tauri.conf.json').read_text('utf-8'))
    version=config['version'];phone=json.loads((candidate/'phone-package/manifest.json').read_text('utf-8'));code=phone['version_code']
    if phone['version_name']!=version:raise ValueError('Platform versions differ')
    installer=candidate/f'LinkOS_{version}_x64-setup.exe'
    signature=(installer.with_suffix('.exe.sig')).read_text('utf-8').strip()
    trusted=base64.b64decode(signature,validate=True).decode('utf-8')
    if not any(line.endswith('\tversion:'+version) for line in trusted.splitlines()):raise ValueError('Signature has no matching signed version')
    for path in [installer,candidate/'phone-package/LinkOS.apk']:
        if receipt.get('artifacts',{}).get(path.name)!=sha(path):raise ValueError('Validated artifact differs: '+path.name)
    notes=announcement(root,version)
    output.mkdir(parents=True,exist_ok=False)
    name=f'LinkOS-{version}-setup.exe';shutil.copyfile(installer,output/name);shutil.copyfile(candidate/'phone-package/LinkOS.apk',output/'LinkOS.apk')
    win={'version':version,'notes':notes,'pub_date':datetime.now(timezone.utc).isoformat(),'platforms':{'windows-x86_64':{'signature':signature,'url':f'https://space.nuxusaurora.com/updates/linkos/windows/{version}/{name}'}}}
    android={'package':'dev.linkos.app','version':version,'version_code':code,'size':(output/'LinkOS.apk').stat().st_size,'sha256':sha(output/'LinkOS.apk'),'url':f'https://space.nuxusaurora.com/updates/linkos/android/{code}/LinkOS.apk'}
    release={'version':version,'version_code':code,'source_commit':commit,'installer':name,'first_stage_ticket':receipt['ticket']}
    if base_candidate is not None:
        base=json.loads((base_candidate/'phone-package/manifest.json').read_text('utf-8'));previous=base['version_name']
        if not re.fullmatch(r'[0-9]+\.[0-9]+\.[0-9]+',previous) or tuple(map(int,previous.split('.')))>=tuple(map(int,version.split('.'))) or base['version_code']>=code:raise ValueError('Delta base must be older')
        spec=importlib.util.spec_from_file_location('delta_package',root/'scripts/delta-package.py');delta=importlib.util.module_from_spec(spec);spec.loader.exec_module(delta)
        for platform,source,target in [('windows',base_candidate/f'LinkOS_{previous}_x64-setup.exe',installer),('android',base_candidate/'phone-package/LinkOS.apk',candidate/'phone-package/LinkOS.apk')]:
            patch=output/f'{platform}-from-{previous}.ldp';metadata=delta.generate(source,target,patch,previous,version)
            if receipt.get('artifacts',{}).get(patch.name)!=sha(patch):raise ValueError('Validated delta differs: '+patch.name)
            rebuilt=output/f'{platform}-rebuild-check';delta.apply(source,patch,rebuilt,metadata)
            if sha(rebuilt)!=sha(target):raise ValueError('Delta reconstruction differs')
            rebuilt.unlink();(output/f'{platform}-delta.json').write_text(json.dumps(metadata,indent=2)+'\n','utf-8')
        release['delta_base_version']=previous
    for filename,value in [('windows-latest.json',win),('android-latest.json',android),('release.json',release)]:
        (output/filename).write_text(json.dumps(value,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
    for filename in ['publish-linkos.py','linkos-updates.conf']:
        shutil.copyfile(root/'scripts/server'/filename,output/filename)
    hashes={p.name:sha(p) for p in output.iterdir() if p.is_file()}
    (output/'package-sha256.json').write_text(json.dumps(hashes,indent=2)+'\n',encoding='utf-8')
    return release

if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--candidate',type=pathlib.Path,required=True);p.add_argument('--output',type=pathlib.Path,required=True);p.add_argument('--commit',required=True);p.add_argument('--verification',type=pathlib.Path,required=True);p.add_argument('--base-candidate',type=pathlib.Path)
    a=p.parse_args();print(json.dumps(package(a.candidate,a.output,a.commit,a.verification,a.base_candidate),ensure_ascii=False))
