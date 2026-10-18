"""Package an already validated, signed LinkOS release without touching production."""
import argparse, base64, hashlib, json, pathlib, re, shutil, subprocess
from datetime import datetime, timezone

def sha(path):
    with path.open('rb') as stream:
        return hashlib.file_digest(stream,'sha256').hexdigest()

def package(candidate,output,commit,verification):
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
    output.mkdir(parents=True,exist_ok=False)
    name=f'LinkOS-{version}-setup.exe';shutil.copyfile(installer,output/name);shutil.copyfile(candidate/'phone-package/LinkOS.apk',output/'LinkOS.apk')
    win={'version':version,'notes':'共享耳机、通知同步、可信连接与自动更新','pub_date':datetime.now(timezone.utc).isoformat(),'platforms':{'windows-x86_64':{'signature':signature,'url':f'https://nuxusaurora.cn/updates/linkos/windows/{version}/{name}'}}}
    android={'package':'dev.linkos.app','version':version,'version_code':code,'size':(output/'LinkOS.apk').stat().st_size,'sha256':sha(output/'LinkOS.apk'),'url':f'https://nuxusaurora.cn/updates/linkos/android/{code}/LinkOS.apk'}
    release={'version':version,'version_code':code,'source_commit':commit,'installer':name,'first_stage_ticket':receipt['ticket']}
    for filename,value in [('windows-latest.json',win),('android-latest.json',android),('release.json',release)]:
        (output/filename).write_text(json.dumps(value,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
    for filename in ['publish-linkos.py','linkos-updates.conf']:
        shutil.copyfile(root/'scripts/server'/filename,output/filename)
    hashes={p.name:sha(p) for p in output.iterdir() if p.is_file()}
    (output/'package-sha256.json').write_text(json.dumps(hashes,indent=2)+'\n',encoding='utf-8')
    return release

if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--candidate',type=pathlib.Path,required=True);p.add_argument('--output',type=pathlib.Path,required=True);p.add_argument('--commit',required=True);p.add_argument('--verification',type=pathlib.Path,required=True)
    a=p.parse_args();print(json.dumps(package(a.candidate,a.output,a.commit,a.verification),ensure_ascii=False))
