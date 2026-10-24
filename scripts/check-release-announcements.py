"""Canonical announcement and legacy Android manifest compatibility checks; no deployment."""
import importlib.util,json,pathlib,tempfile,unittest
ROOT=pathlib.Path(__file__).resolve().parents[1]
spec=importlib.util.spec_from_file_location('release_package',ROOT/'scripts/package-release.py')
release=importlib.util.module_from_spec(spec);spec.loader.exec_module(release)

class Announcements(unittest.TestCase):
    def test_canonical_release_text(self):
        for path in (ROOT/'docs/releases').glob('*.md'):
            self.assertEqual(release.announcement(ROOT,path.stem),path.read_text('utf-8-sig').strip())
    def test_missing_mismatched_oversized_and_path_versions_rejected(self):
        with tempfile.TemporaryDirectory() as tmp:
            root=pathlib.Path(tmp);folder=root/'docs/releases';folder.mkdir(parents=True)
            for version in ['../0.2.18','latest','0.2']:
                with self.assertRaises(ValueError):release.announcement(root,version)
            with self.assertRaises(FileNotFoundError):release.announcement(root,'1.0.0')
            for text in ['# LinkOS 2.0.0\n错误版本','# LinkOS 1.0.0\n'+'中'*3000,'# LinkOS 1.0.0\n坏\0字符']:
                (folder/'1.0.0.md').write_text(text,'utf-8')
                with self.assertRaises(ValueError):release.announcement(root,'1.0.0')
    def test_package_emits_same_notes_without_adding_legacy_android_keys(self):
        # Exercise real packaging with synthetic non-installable payloads and a matching fixture receipt.
        import base64,hashlib
        with tempfile.TemporaryDirectory() as tmp:
            root=pathlib.Path(tmp);candidate=root/'candidate';phone=candidate/'phone-package';phone.mkdir(parents=True)
            version=json.loads((ROOT/'windows/src-tauri/tauri.conf.json').read_text())['version']
            name=f'LinkOS_{version}_x64-setup.exe';installer=candidate/name;installer.write_bytes(b'fixture exe')
            (phone/'LinkOS.apk').write_bytes(b'fixture apk')
            (phone/'manifest.json').write_text(json.dumps({'version_name':version,'version_code':21}))
            installer.with_suffix('.exe.sig').write_text(base64.b64encode(f'trusted comment:\tversion:{version}\n'.encode()).decode())
            commit='a'*40;receipt=root/'receipt.json';receipt.write_text(json.dumps({'first_stage':'passed','implementation_commit':commit,'ticket':1,'artifacts':{name:release.sha(installer),'LinkOS.apk':release.sha(phone/'LinkOS.apk')}}))
            output=root/'out';release.package(candidate,output,commit,receipt)
            win=json.loads((output/'windows-latest.json').read_text('utf-8'));android=json.loads((output/'android-latest.json').read_text('utf-8'))
            self.assertEqual(win['notes'],release.announcement(ROOT,version))
            self.assertEqual(set(android),{'package','version','version_code','size','sha256','url'})
            self.assertLessEqual(len((output/'windows-latest.json').read_bytes()),16384)

if __name__=='__main__':unittest.main()
