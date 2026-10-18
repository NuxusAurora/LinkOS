"""Offline publication contract checks; never connects to the release server."""
import base64, importlib.util, json, pathlib, tempfile, unittest

ROOT=pathlib.Path(__file__).resolve().parents[2]
spec=importlib.util.spec_from_file_location('publisher',ROOT/'scripts/server/publish-linkos.py')
publisher=importlib.util.module_from_spec(spec);spec.loader.exec_module(publisher)

class PublicationTest(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory(prefix='linkos-release-contract-');self.root=pathlib.Path(self.temp.name)
        self.release={'version':'0.2.0','version_code':3,'source_commit':'a'*40,'installer':'LinkOS-0.2.0-setup.exe','first_stage_ticket':1}
        (self.root/self.release['installer']).write_bytes(b'installer contract fixture')
        (self.root/'LinkOS.apk').write_bytes(b'APK contract fixture')
        (self.root/'publish-linkos.py').write_text('fixture');(self.root/'linkos-updates.conf').write_text('fixture')
        self.win={'version':'0.2.0','platforms':{'windows-x86_64':{'url':'https://nuxusaurora.cn/updates/linkos/windows/0.2.0/LinkOS-0.2.0-setup.exe','signature':base64.b64encode(b'trusted comment: timestamp:0\tversion:0.2.0\n').decode()}}}
        self.android={'package':'dev.linkos.app','version':'0.2.0','version_code':3,'size':(self.root/'LinkOS.apk').stat().st_size,'sha256':publisher.sha(self.root/'LinkOS.apk'),'url':'https://nuxusaurora.cn/updates/linkos/android/3/LinkOS.apk'}
        for name,data in [('release.json',self.release),('windows-latest.json',self.win),('android-latest.json',self.android)]:self.write(name,data)
        self.hashes()
    def tearDown(self):self.temp.cleanup()
    def write(self,name,data):(self.root/name).write_text(json.dumps(data),encoding='utf-8')
    def hashes(self):self.write('package-sha256.json',{p.name:publisher.sha(p) for p in self.root.iterdir() if p.name!='package-sha256.json'})
    def test_matching_contract(self):self.assertEqual(publisher.validate(self.root),self.release)
    def test_tampered_payload_rejected(self):
        (self.root/'LinkOS.apk').write_bytes(b'tampered');self.assertRaises(ValueError,publisher.validate,self.root)
    def test_other_product_origin_rejected(self):
        self.win['platforms']['windows-x86_64']['url']='https://nuxusaurora.cn/updates/windows/Aurora.exe';self.write('windows-latest.json',self.win);self.hashes();self.assertRaises(ValueError,publisher.validate,self.root)
    def test_signed_version_and_android_metadata_must_agree(self):
        self.android['version_code']=4;self.write('android-latest.json',self.android);self.hashes();self.assertRaises(ValueError,publisher.validate,self.root)
    def test_unexpected_upload_file_rejected(self):
        (self.root/'unexpected.exe').write_bytes(b'other');self.assertRaises(ValueError,publisher.validate,self.root)

if __name__=='__main__':unittest.main()
