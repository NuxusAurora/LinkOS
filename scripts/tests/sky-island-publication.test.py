"""Offline checks for fixed optional delivery paths and lossless announcement insertion."""
import hashlib, importlib.util, json, pathlib, tempfile, unittest
ROOT=pathlib.Path(__file__).resolve().parents[2]
def load(name):
    spec=importlib.util.spec_from_file_location(name,ROOT/'scripts/server'/f'{name}.py');module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module);return module
component=load('publish-sky-island');notes=load('publish-linkos-notes')
class Publication(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory();self.root=pathlib.Path(self.temp.name)
        for platform,name in [('android-embedded','LinkOS-SkyIsland.apk'),('windows-x86_64','linkos-sky-island.exe')]:
            part='1' if platform=='android-embedded' else '1.0.0';folder=self.root/platform/part;folder.mkdir(parents=True)
            payload=folder/name;payload.write_bytes(b'non-installable unit fixture')
            offer=dict(v=1,module='sky-island',platform=platform,version='1.0.0',url=f'{component.BASE}{platform}/{part}/{name}',size=payload.stat().st_size,sha256=component.sha(payload))
            if platform=='android-embedded':offer['code']=1;offer['host_api']=1
            (folder.parent/'latest.json').write_text(json.dumps(offer))
        (self.root/'android-embedded/latest.json.sig').write_text('untrusted comment: fixture');(self.root/'windows-x86_64/latest.json.sig').write_text('untrusted comment: fixture')
        (self.root/'publication.json').write_text(json.dumps(dict(app_version='0.2.25',source_commit='a'*40,first_stage_ticket=1)))
        (self.root/'publish-sky-island.py').write_text('fixture');self.hashes()
    def tearDown(self):self.temp.cleanup()
    def hashes(self):
        hashes={p.relative_to(self.root).as_posix():component.sha(p) for p in self.root.rglob('*') if p.is_file() and p.name!='package-sha256.json'}
        (self.root/'package-sha256.json').write_text(json.dumps(hashes))
    def test_exact_payloads_are_independent(self):
        identity,versions,files=component.validate(self.root)
        self.assertEqual(versions,{'android-embedded':'1','windows-x86_64':'1.0.0'});self.assertEqual(len(files),6)
    def test_tampered_payload_fails_even_with_new_upload_checksum(self):
        (self.root/'android-embedded/1/LinkOS-SkyIsland.apk').write_bytes(b'changed');self.hashes()
        with self.assertRaises(ValueError):component.validate(self.root)
    def test_unknown_files_and_caller_urls_rejected(self):
        extra=self.root/'other.exe';extra.write_bytes(b'other');self.hashes()
        with self.assertRaises(ValueError):component.validate(self.root)
        extra.unlink();p=self.root/'android-embedded/latest.json';o=json.loads(p.read_text());o['url']='https://other.invalid/file';p.write_text(json.dumps(o));self.hashes()
        with self.assertRaises(ValueError):component.validate(self.root)
    def test_embedded_only_delivery_does_not_republish_legacy_or_windows(self):
        import shutil
        shutil.rmtree(self.root/'android-embedded');shutil.rmtree(self.root/'windows-x86_64')
        folder=self.root/'android-embedded/2';folder.mkdir(parents=True)
        payload=folder/'LinkOS-SkyIsland.apk';payload.write_bytes(b'code payload without launcher')
        offer=dict(v=1,module='sky-island',platform='android-embedded',host_api=1,version='1.1.0',code=2,url=f'{component.BASE}android-embedded/2/LinkOS-SkyIsland.apk',size=payload.stat().st_size,sha256=component.sha(payload))
        manifest=folder.parent/'latest.json';manifest.write_text(json.dumps(offer))
        (folder.parent/'latest.json.sig').write_text('untrusted comment: fixture');self.hashes()
        _,versions,files=component.validate(self.root)
        self.assertEqual(versions,{'android-embedded':'2'});self.assertEqual(len(files),3)
        offer['host_api']=2;manifest.write_text(json.dumps(offer));self.hashes()
        with self.assertRaises(ValueError):component.validate(self.root)
    def test_embedded_manifest_requires_detached_signature(self):
        import shutil
        shutil.rmtree(self.root/'android-embedded');shutil.rmtree(self.root/'windows-x86_64')
        folder=self.root/'android-embedded/2';folder.mkdir(parents=True)
        payload=folder/'LinkOS-SkyIsland.apk';payload.write_bytes(b'code')
        offer=dict(v=1,module='sky-island',platform='android-embedded',host_api=1,version='1.1.0',code=2,url=f'{component.BASE}android-embedded/2/LinkOS-SkyIsland.apk',size=4,sha256=component.sha(payload))
        (folder.parent/'latest.json').write_text(json.dumps(offer));self.hashes()
        with self.assertRaises(FileNotFoundError):component.validate(self.root)
    def test_notes_escape_content_and_preserve_old_bytes(self):
        text='# LinkOS 0.2.25\n\n## Windows\n- <script>bad</script>\n## Android\n- 独立组件\n'
        row=notes.article('0.2.25',28,text,'2026-10-26');old='<main><article id="release-old">OLD &amp; bytes</article></main>'
        result=notes.append(old,row,'0.2.25');self.assertEqual(result.replace(row,'',1),old)
        self.assertNotIn('<script>',row);self.assertIn('&lt;script&gt;',row)
        with self.assertRaises(ValueError):notes.append(result,row,'0.2.25')
    def test_notes_require_matching_version_and_existing_structure(self):
        with self.assertRaises(ValueError):notes.article('0.2.25',28,'# LinkOS 0.2.24\n','2026-10-26')
        with self.assertRaises(ValueError):notes.append('<main></main>','article','0.2.25')
if __name__=='__main__':unittest.main()
