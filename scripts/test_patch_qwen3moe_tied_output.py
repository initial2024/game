#!/usr/bin/env python3
import unittest
from patch_qwen3moe_tied_output import OLD, NEW, transform

class TiedOutputPatchTest(unittest.TestCase):
    def test_exact_scope(self):
        dense = OLD.replace("LLM_ARCH_QWEN3MOE", "LLM_ARCH_QWEN3")
        other = OLD.replace("LLM_ARCH_QWEN3MOE", "LLM_ARCH_QWEN2MOE")
        self.assertEqual(transform(dense + OLD + other), dense + NEW + other)

    def test_reject_unexpected_or_duplicate(self):
        for source in ("", OLD + OLD, NEW, OLD + NEW, OLD.replace("n_vocab", "n_wrong")):
            with self.subTest(source=source[:40]):
                with self.assertRaises(ValueError):
                    transform(source)

if __name__ == "__main__":
    unittest.main()
