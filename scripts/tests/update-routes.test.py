"""Actual nginx allowlist contract and publication postconditions; no server writes."""
import importlib.util,json,pathlib,re,tempfile,unittest
from unittest.mock import patch
from subprocess import CompletedProcess
ROOT=pathlib.Path(__file__).resolve().parents[2]
spec=importlib.util.spec_from_file_location('publisher',ROOT/'scripts/server/publish-linkos.py');publisher=importlib.util.module_from_spec(spec);spec.loader.exec_module(publisher)
class RouteTests(unittest.TestCase):
 def resolve(self,url):
  text=(ROOT/'scripts/server/linkos-updates.conf').read_text('utf-8')
  for row in re.finditer(r'location ~ (?:(?:"([^"]+)")|([^\s]+)) \{(.*?)\}',text,re.S):
   match=re.fullmatch(row[1] or row[2],url)
   if match:
    alias=re.search(r'alias ([^;]+);',row[3])[1]
    for i,value in enumerate(match.groups(),1):alias=alias.replace('$'+str(i),value)
    return alias
 def test_both_full_metadata_and_patch_routes(self):
  for platform,version,full in [('windows','0.2.1','LinkOS-0.2.1-setup.exe'),('android','4','LinkOS.apk')]:
   for name in [full,'delta.json','from-0.2.0.ldp']:
    self.assertEqual(self.resolve(f'/updates/linkos/{platform}/{version}/{name}'),f'/opt/linkos-updates/{platform}/{version}/{name}')
 def test_other_products_paths_and_names_are_rejected(self):
  for url in ['/updates/windows/0.2.1/delta.json','/updates/linkos/android/0/delta.json','/updates/linkos/windows/0.2.1/secret.key','/updates/linkos/windows/../delta.json','/updates/linkos/android/4/from-../../passwd.ldp']:
   self.assertIsNone(self.resolve(url),url)
 def test_success_requires_both_delta_descriptors_and_payload_heads(self):
  with tempfile.TemporaryDirectory() as directory:
   root=pathlib.Path(directory)
   for platform in ['windows','android']:(root/f'{platform}-delta.json').write_text('{}');(root/f'{platform}-from-0.2.0.ldp').write_bytes(b'patch')
   with patch.object(publisher,'wait_manifest') as metadata,patch.object(publisher,'wait_size') as payload:
    publisher.verify_delta_routes(root,dict(version='0.2.1',version_code=4,delta_base_version='0.2.0'))
   self.assertEqual(metadata.call_count,2);self.assertEqual(payload.call_count,2)
   self.assertEqual(payload.call_args_list[0].args,('https://space.nuxusaurora.com/updates/linkos/windows/0.2.1/from-0.2.0.ldp',5))
 def test_head_rejects_wrong_status_or_size_and_waits_reads_only(self):
  replies=[CompletedProcess([],0,b'HTTP/2 200\r\nContent-Length: 2\r\n',b''),CompletedProcess([],0,b'HTTP/2 200\r\nContent-Length: 5\r\n',b'')]
  with patch.object(publisher.subprocess,'run',side_effect=replies) as run,patch.object(publisher.time,'sleep'):
   publisher.wait_size('https://space.nuxusaurora.com/updates/linkos/windows/0.2.1/from-0.2.0.ldp',5)
  self.assertEqual(run.call_count,2);self.assertTrue(all('--head' in row.args[0] for row in run.call_args_list))
 def test_missing_patch_is_a_bounded_failure(self):
  with patch.object(publisher.subprocess,'run',return_value=CompletedProcess([],22,b'HTTP/2 404\r\n',b'')),patch.object(publisher.time,'monotonic',side_effect=[0,1]):
   self.assertRaisesRegex(RuntimeError,'download not ready',publisher.wait_size,'https://space.nuxusaurora.com/updates/linkos/windows/0.2.1/from-0.2.0.ldp',5,.5)
if __name__=='__main__':unittest.main()
