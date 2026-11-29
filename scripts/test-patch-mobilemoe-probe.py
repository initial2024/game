import ast
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

PATCH = Path(__file__).with_name("patch-mobilemoe-probe.py")

class PatchTests(unittest.TestCase):
    def fixture(self):
        source = ast.parse(PATCH.read_text())
        loops = [n for n in source.body if isinstance(n, ast.For)]
        anchors = ast.literal_eval(loops[0].iter)
        return "\n".join(old for old, _ in anchors)

    def test_patch_and_refuse_reapply(self):
        with tempfile.TemporaryDirectory() as tmp:
            target = Path(tmp)/"main.cpp"
            target.write_text(self.fixture())
            subprocess.run([sys.executable, str(PATCH), str(target)], check=True)
            result = target.read_text()
            for marker in ("getrusage(RUSAGE_SELF", "ru_maxrss", "peak_rss_kib", "captured_stats", "config.echo = false", "chronicle_dotprod"):
                self.assertIn(marker, result)
            self.assertEqual(result.count("stats_file <<"), 1)
            self.assertNotEqual(subprocess.run([sys.executable, str(PATCH), str(target)], capture_output=True).returncode, 0)
            self.assertEqual(target.read_text(), result)

    def test_missing_anchor_no_write(self):
        with tempfile.TemporaryDirectory() as tmp:
            target = Path(tmp)/"main.cpp"
            original = self.fixture().replace("DEFINE_double(", "DEFINE_int32(")
            target.write_text(original)
            self.assertNotEqual(subprocess.run([sys.executable, str(PATCH), str(target)], capture_output=True).returncode, 0)
            self.assertEqual(target.read_text(), original)

if __name__ == "__main__":
    unittest.main(verbosity=2)
