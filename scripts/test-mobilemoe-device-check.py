import importlib.util
from pathlib import Path
import unittest
spec=importlib.util.spec_from_file_location('check',Path(__file__).with_name('mobilemoe-device-check.py'))
m=importlib.util.module_from_spec(spec);spec.loader.exec_module(m)
class CpuTest(unittest.TestCase):
    def test_all(self): self.assertTrue(m.inspect('Features: fp asimd asimddp i8mm\nFeatures: asimd asimddp')['arm64_dotprod'])
    def test_mixed(self): self.assertRaises(ValueError,m.inspect,'Features: asimd asimddp\nFeatures: asimd')
    def test_missing(self): self.assertRaises(ValueError,m.inspect,'processor: 0')
    def test_false_match(self): self.assertRaises(ValueError,m.inspect,'Features: asimd fakeasimddp')
    def test_i8mm(self): self.assertTrue(m.inspect('Features: asimd asimddp i8mm')['i8mm_reported_on_all'])
if __name__=='__main__':unittest.main()
