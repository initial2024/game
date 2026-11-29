import importlib.util, json, tempfile, unittest
from pathlib import Path
spec=importlib.util.spec_from_file_location('evidence',Path(__file__).with_name('mobilemoe-evidence.py'))
e=importlib.util.module_from_spec(spec);spec.loader.exec_module(e)
class TestEvidence(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory();self.root=Path(self.tmp.name);self.prompt=self.root/'prompt';self.prompt.write_text('测试提示')
        (self.root/'exit-status.txt').write_text('0');(self.root/'response.txt').write_text('臣谨奏。')
        self.stats={'evidence_schema':2,'peak_rss_kib':1700000,'output_callbacks':4,'runner_stats':{'generated_tokens':3,'prompt_tokens':10,'model_load_start_ms':1,'model_load_end_ms':3,'inference_start_ms':4,'first_token_ms':6,'inference_end_ms':9,'decode_token_per_sec':1.5}}
        self.save()
    def tearDown(self):self.tmp.cleanup()
    def save(self):(self.root/'probe-stats.json').write_text(json.dumps(self.stats))
    def test_good(self):
        r=e.inspect(self.root,self.prompt);self.assertTrue(r['contains_cjk']);self.assertEqual(r['first_token_ms'],2);self.assertFalse(r['quality_verified']);self.assertEqual(r['runner_peak_rss_kib'],1700000);self.assertFalse(r['app_memory_verified'])
    def test_english(self):
        (self.root/'response.txt').write_text('Hello.');self.assertFalse(e.inspect(self.root,self.prompt)['contains_cjk'])
    def test_echo(self):
        (self.root/'response.txt').write_text('测试提示');self.assertRaises(ValueError,e.inspect,self.root,self.prompt)
    def test_empty(self):
        (self.root/'response.txt').write_text(' ');self.assertRaises(ValueError,e.inspect,self.root,self.prompt)
    def test_invalid_utf8(self):
        (self.root/'response.txt').write_bytes(b'\xff');self.assertRaises(ValueError,e.inspect,self.root,self.prompt)
    def test_zero_callback(self):
        self.stats['output_callbacks']=0;self.save();self.assertRaises(ValueError,e.inspect,self.root,self.prompt)
    def test_excessive_callback(self):
        self.stats['output_callbacks']=33;self.save();self.assertRaises(ValueError,e.inspect,self.root,self.prompt)
    def test_bad_time(self):
        self.stats['runner_stats']['first_token_ms']=3;self.save();self.assertRaises(ValueError,e.inspect,self.root,self.prompt)
    def test_failed_run(self):
        (self.root/'exit-status.txt').write_text('124');self.assertRaises(ValueError,e.inspect,self.root,self.prompt)
    def test_nan(self):
        self.stats['runner_stats']['decode_token_per_sec']=float('nan');self.save();self.assertRaises(ValueError,e.inspect,self.root,self.prompt)
    def test_duplicate_key(self):
        (self.root/'probe-stats.json').write_text('{"output_callbacks":1,"output_callbacks":2}');self.assertRaises(ValueError,e.inspect,self.root,self.prompt)
    def test_one_token(self):
        self.stats['runner_stats']['generated_tokens']=0;self.stats['output_callbacks']=1;self.save();self.assertTrue(e.inspect(self.root,self.prompt)['probe_pass'])
    def test_missing_peak_rss(self):
        self.stats.pop('peak_rss_kib');self.save();self.assertRaises((ValueError,KeyError),e.inspect,self.root,self.prompt)
    def test_invalid_peak_rss(self):
        for value in (0,-1,True,1.5,129*1024*1024):
            self.stats['peak_rss_kib']=value;self.save();self.assertRaises(ValueError,e.inspect,self.root,self.prompt)
    def test_old_schema(self):
        self.stats['evidence_schema']=1;self.save();self.assertRaises(ValueError,e.inspect,self.root,self.prompt)
if __name__=='__main__':unittest.main(verbosity=2)
