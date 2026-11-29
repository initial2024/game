#!/usr/bin/env python3
"""Synthetic fixtures exercise the APK gate, never count as device evidence."""
import contextlib
import importlib.util
import io
import struct
import tempfile
import unittest
import warnings
import zipfile
from pathlib import Path

spec = importlib.util.spec_from_file_location('audit', Path(__file__).with_name('audit-arm64-apk.py'))
audit = importlib.util.module_from_spec(spec)
spec.loader.exec_module(audit)


def elf(machine=183, kind=3, ptype=1, flags=5, offset=0, address=0,
        filesz=120, memsz=120, alignment=16384, phoff=64, phnum=1):
    ident = b'\x7fELF\x02\x01\x01' + bytes(9)
    header = struct.pack('<HHIQQQIHHHHHH', kind, machine, 1, 0, phoff, 0, 0, 64, 56, phnum, 0, 0, 0)
    program = struct.pack('<IIQQQQQQ', ptype, flags, offset, address, 0, filesz, memsz, alignment)
    return ident + header + program


class AuditTests(unittest.TestCase):
    def test_valid(self):
        with contextlib.redirect_stdout(io.StringIO()):
            audit.audit_elf('libchronicle.so', elf())

    def test_bad_headers_and_segments(self):
        for kwargs, message in [
            ({'machine': 62}, 'AArch64'), ({'kind': 2}, 'AArch64'),
            ({'phoff': 4096}, 'program headers'), ({'phnum': 0}, 'program headers'),
            ({'ptype': 2}, 'no LOAD'), ({'flags': 7}, 'writable executable'),
            ({'alignment': 4096}, '16 KiB'), ({'alignment': 24576}, '16 KiB'),
            ({'address': 4096}, '16 KiB'), ({'filesz': 121}, 'LOAD bounds'),
            ({'memsz': 119}, 'LOAD bounds'),
        ]:
            with self.subTest(kwargs=kwargs), self.assertRaisesRegex(ValueError, message):
                audit.audit_elf('fixture.so', elf(**kwargs))

    def test_truncated_and_wrong_class(self):
        for data in (elf()[:63], b'\x7fELF\x01\x01' + elf()[6:]):
            with self.assertRaisesRegex(ValueError, 'ELF64'):
                audit.audit_elf('fixture.so', data)

    def test_apk_contents(self):
        arm = 'lib/arm64-v8a/libchronicle.so'
        cases = [([(arm, elf())], None),
                 ([('lib/arm64-v8a/libother.so', elf())], 'missing game'),
                 ([(arm, elf()), ('lib/x86_64/libother.so', elf())], 'unexpected ABI'),
                 ([(arm, elf()), (arm, elf())], 'duplicate APK'),
                 ([(arm, elf()), ('lib/arm64-v8a/libother.so', elf(machine=62))], 'AArch64')]
        with tempfile.TemporaryDirectory() as tmp:
            apk = Path(tmp)/'fixture.apk'
            for entries, error in cases:
                with self.subTest(error=error), warnings.catch_warnings():
                    warnings.simplefilter('ignore', UserWarning)
                    with zipfile.ZipFile(apk, 'w') as z:
                        for name, data in entries:
                            z.writestr(name, data)
                    with contextlib.redirect_stdout(io.StringIO()):
                        if error:
                            with self.assertRaisesRegex(ValueError, error):
                                audit.main(apk)
                        else:
                            audit.main(apk)


if __name__ == '__main__':
    unittest.main(verbosity=2)
