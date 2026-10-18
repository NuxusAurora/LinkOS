import base64,gzip,hashlib,importlib.util,json,pathlib,struct,tempfile,unittest
ROOT=pathlib.Path(__file__).resolve().parents[2]
spec=importlib.util.spec_from_file_location('delta',ROOT/'scripts/delta-package.py');delta=importlib.util.module_from_spec(spec);spec.loader.exec_module(delta)
class DeltaTests(unittest.TestCase):
 def setUp(self):
  self.temp=tempfile.TemporaryDirectory();self.root=pathlib.Path(self.temp.name);self.base=self.root/'base';self.patch=self.root/'patch';self.output=self.root/'output';self.base.write_bytes(bytes((i*73+19)%256 for i in range(16384)));v=json.loads((ROOT/'protocol/package-delta-v1.json').read_text('utf-8'))['vectors'][0];self.meta=v['metadata'];self.patch.write_bytes(base64.b64decode(v['patch_base64']))
 def tearDown(self):self.temp.cleanup()
 def test_independent_cross_platform_vector(self):
  delta.apply(self.base,self.patch,self.output,self.meta);self.assertEqual(self.output.read_bytes(),self.base.read_bytes()[:8000]+b'LinkOS delta'+self.base.read_bytes()[8000:])
 def test_generator_round_trip_shifted_data_and_zero_reuse(self):
  for data in [b'prefix'+self.base.read_bytes()+b'end',bytes(range(255))*40]:
   target=self.root/'target';target.write_bytes(data);m=delta.generate(self.base,target,self.patch,'0.2.0','0.2.1');delta.apply(self.base,self.patch,self.output,m);self.assertEqual(self.output.read_bytes(),data);self.output.unlink()
 def test_wrong_base_never_overwrites(self):
  self.base.write_bytes(b'wrong');self.assertRaises(ValueError,delta.apply,self.base,self.patch,self.output,self.meta);self.assertFalse(self.output.exists())
 def test_bounds_truncation_and_trailing_output(self):
  raw=gzip.decompress(self.patch.read_bytes())
  for damaged in [raw[:-1],raw+b'x',raw[:81]+struct.pack('<Q',2**63)+raw[89:]]:
   self.patch.write_bytes(gzip.compress(damaged,mtime=0));m=dict(self.meta,patch_size=self.patch.stat().st_size,patch_sha256=delta.sha(self.patch));self.assertRaises((ValueError,EOFError),delta.apply,self.base,self.patch,self.output,m);self.assertFalse(self.output.exists())
 def test_existing_output_and_oversized_target(self):
  self.output.write_bytes(b'keep');self.assertRaises(ValueError,delta.apply,self.base,self.patch,self.output,self.meta);self.assertEqual(self.output.read_bytes(),b'keep');self.output.unlink();self.assertRaises(ValueError,delta.apply,self.base,self.patch,self.output,dict(self.meta,target_size=delta.MAX+1))
if __name__=='__main__':unittest.main()
