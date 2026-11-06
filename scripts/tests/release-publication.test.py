"""Offline publication contract checks; never connects to the release server."""
import base64, importlib.util, json, pathlib, re, tempfile, unittest
from unittest.mock import patch
from subprocess import CompletedProcess

ROOT=pathlib.Path(__file__).resolve().parents[2]
spec=importlib.util.spec_from_file_location('publisher',ROOT/'scripts/server/publish-linkos.py')
publisher=importlib.util.module_from_spec(spec);spec.loader.exec_module(publisher)

class PublicationTest(unittest.TestCase):
    def test_versioned_announcement_manifest_has_a_bounded_json_route(self):
        text=(ROOT/'scripts/server/linkos-updates.conf').read_text(encoding='utf-8')
        routes=re.findall(r'location ~ "([^"\n]+)"\s*\{([^}]+)\}',text)
        matches=[(pattern,body) for pattern,body in routes if re.fullmatch(pattern,'/updates/linkos/windows/0.2.19/latest.json')]
        self.assertEqual(1,len(matches));pattern,body=matches[0]
        self.assertIn('alias /opt/linkos-updates/windows/$1/$2;',body)
        self.assertIn('default_type application/json;',body)
        self.assertIn('immutable',body);self.assertIn('nosniff',body)
        for invalid in ['/updates/linkos/windows/latest.json','/updates/linkos/windows/../latest.json','/updates/linkos/windows/v0.2.19/latest.json','/updates/linkos/android/22/latest.json','/updates/linkos/windows/0.2.19/other.json','/updates/linkos/windows/0.2.19/latest.json/extra']:
            self.assertIsNone(re.fullmatch(pattern,invalid),invalid)
    def test_future_releases_keep_announcement_entry_and_versioned_downloads(self):
        for version,code in [('0.2.11',14),('0.2.12',15)]:
            card=publisher.tool_card(version,code,f'LinkOS-{version}-setup.exe')
            self.assertIn('href="/projects/linkos/updates/">LinkOS</a>',card)
            self.assertIn('href="/projects/linkos/updates/">更新公告</a>',card)
            self.assertLess(card.index('>更新公告</a>'),card.index('class="aurora-tool-action"'))
            self.assertIn(f'/windows/{version}/LinkOS-{version}-setup.exe',card)
            self.assertIn(f'/android/{code}/LinkOS.apk',card)
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory(prefix='linkos-release-contract-');self.root=pathlib.Path(self.temp.name)
        self.release={'version':'0.2.0','version_code':3,'source_commit':'a'*40,'installer':'LinkOS-0.2.0-setup.exe','first_stage_ticket':1}
        (self.root/self.release['installer']).write_bytes(b'installer contract fixture')
        (self.root/'LinkOS.apk').write_bytes(b'APK contract fixture')
        (self.root/'publish-linkos.py').write_text('fixture');(self.root/'linkos-updates.conf').write_text('fixture')
        self.win={'version':'0.2.0','platforms':{'windows-x86_64':{'url':'https://space.nuxusaurora.com/updates/linkos/windows/0.2.0/LinkOS-0.2.0-setup.exe','signature':base64.b64encode(b'trusted comment: timestamp:0\tversion:0.2.0\n').decode()}}}
        self.android={'package':'dev.linkos.app','version':'0.2.0','version_code':3,'size':(self.root/'LinkOS.apk').stat().st_size,'sha256':publisher.sha(self.root/'LinkOS.apk'),'url':'https://space.nuxusaurora.com/updates/linkos/android/3/LinkOS.apk'}
        for name,data in [('release.json',self.release),('windows-latest.json',self.win),('android-latest.json',self.android)]:self.write(name,data)
        self.hashes()
    def tearDown(self):self.temp.cleanup()
    def write(self,name,data):(self.root/name).write_text(json.dumps(data),encoding='utf-8')
    def hashes(self):self.write('package-sha256.json',{p.name:publisher.sha(p) for p in self.root.iterdir() if p.name!='package-sha256.json'})
    def test_matching_contract(self):self.assertEqual(publisher.validate(self.root),self.release)
    def test_tampered_payload_rejected(self):
        (self.root/'LinkOS.apk').write_bytes(b'tampered');self.assertRaises(ValueError,publisher.validate,self.root)
    def test_other_product_origin_rejected(self):
        self.win['platforms']['windows-x86_64']['url']='https://space.nuxusaurora.com/updates/windows/Aurora.exe';self.write('windows-latest.json',self.win);self.hashes();self.assertRaises(ValueError,publisher.validate,self.root)
    def test_signed_version_and_android_metadata_must_agree(self):
        self.android['version_code']=4;self.write('android-latest.json',self.android);self.hashes();self.assertRaises(ValueError,publisher.validate,self.root)
    def test_unexpected_upload_file_rejected(self):
        (self.root/'unexpected.exe').write_bytes(b'other');self.assertRaises(ValueError,publisher.validate,self.root)
    def delta_files(self):
        self.release['delta_base_version']='0.1.0';self.write('release.json',self.release)
        for platform,target in [('windows',self.root/self.release['installer']),('android',self.root/'LinkOS.apk')]:
            patch=self.root/f'{platform}-from-0.1.0.ldp';patch.write_bytes(b'bounded delta fixture')
            self.write(f'{platform}-delta.json',dict(format='linkos-copy-v1',base_version='0.1.0',target_version='0.2.0',base_size=100,base_sha256='a'*64,target_size=target.stat().st_size,target_sha256=publisher.sha(target),patch_size=patch.stat().st_size,patch_sha256=publisher.sha(patch)))
        self.hashes()
    def test_both_deltas_keep_legacy_manifests_unchanged(self):
        before=(self.root/'android-latest.json').read_bytes();self.delta_files();self.assertEqual(publisher.validate(self.root),self.release);self.assertEqual((self.root/'android-latest.json').read_bytes(),before)
    def test_delta_target_and_complete_file_set_are_required(self):
        self.delta_files();metadata=json.loads((self.root/'windows-delta.json').read_text());metadata['target_sha256']='b'*64;self.write('windows-delta.json',metadata);self.hashes();self.assertRaises(ValueError,publisher.validate,self.root)
        self.delta_files();(self.root/'android-from-0.1.0.ldp').unlink();self.hashes();self.assertRaises(ValueError,publisher.validate,self.root)
    def test_reload_readiness_waits_for_exact_manifest_without_redeploying(self):
        replies=[CompletedProcess([],22,b'',b'HTTP 404'),CompletedProcess([],0,b'{"version":"old"}',b''),CompletedProcess([],0,json.dumps(self.win).encode(),b'')]
        with patch.object(publisher.subprocess,'run',side_effect=replies) as run,patch.object(publisher.time,'sleep'):
            publisher.wait_manifest('https://space.nuxusaurora.com/updates/linkos/windows/latest.json',self.win)
        self.assertEqual(run.call_count,3)
        self.assertTrue(all(call.args[0][0]=='curl' for call in run.call_args_list))
    def test_readiness_failure_is_bounded_and_reports_endpoint(self):
        reply=CompletedProcess([],22,b'',b'HTTP 404')
        with patch.object(publisher.subprocess,'run',return_value=reply),patch.object(publisher.time,'sleep'),patch.object(publisher.time,'monotonic',side_effect=[0,0,1]):
            with self.assertRaisesRegex(RuntimeError,'windows/latest.json.*HTTP 404'):
                publisher.wait_manifest('https://space.nuxusaurora.com/updates/linkos/windows/latest.json',self.win,timeout=.5)
    def test_staged_recovery_requires_explicit_flag_and_identical_bytes(self):
        staged=self.root/'staged';staged.mkdir();source=self.root/'LinkOS.apk';target=staged/'LinkOS.apk';target.write_bytes(source.read_bytes());before=target.stat().st_mtime_ns
        self.assertRaises(ValueError,publisher.check_staged,staged,{'LinkOS.apk':source},False)
        self.assertTrue(publisher.check_staged(staged,{'LinkOS.apk':source},True));self.assertEqual(target.stat().st_mtime_ns,before)
        target.write_bytes(b'tampered');self.assertRaises(ValueError,publisher.check_staged,staged,{'LinkOS.apk':source},True);self.assertEqual(target.read_bytes(),b'tampered')
    def test_staged_recovery_rejects_unexpected_files(self):
        staged=self.root/'staged';staged.mkdir();(staged/'unexpected').write_bytes(b'keep')
        self.assertRaises(ValueError,publisher.check_staged,staged,{'LinkOS.apk':self.root/'LinkOS.apk'},True)

if __name__=='__main__':unittest.main()
