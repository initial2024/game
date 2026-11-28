#!/usr/bin/env python3
"""Cross-link real ARM64 ELF fixtures. Does not execute them."""
import importlib.util
import os
from pathlib import Path
import subprocess
import tempfile

spec = importlib.util.spec_from_file_location('audit', Path(__file__).with_name('mobilemoe-elf-audit.py'))
mod = importlib.util.module_from_spec(spec)
spec.loader.exec_module(mod)
clang = os.environ.get('CLANG', 'clang')
lld = os.environ.get('LD_LLD', 'ld.lld')
with tempfile.TemporaryDirectory() as work:
    root = Path(work)
    def run(*args):
        subprocess.run(args, cwd=root, check=True)
    (root/'sample.s').write_text('.global _start\n.text\n_start:\n mov x0, #0\n mov x8, #93\n svc #0\n')
    run(clang, '--target=aarch64-linux-android26', '-c', 'sample.s', '-o', 'sample.o')
    def link(*args):
        run(lld, '-m', 'aarch64elf', *args)
    link('-static','-z','max-page-size=16384','-o','good','sample.o')
    link('-static','-z','max-page-size=4096','-o','bad4k','sample.o')
    link('-shared','-soname','libc.so','-z','max-page-size=16384','-o','libc.so','sample.o')
    link('-pie','-dynamic-linker','/system/bin/linker64','-z','max-page-size=16384','-rpath','$ORIGIN','--no-as-needed','-L.','-lc','-o','androidpie','sample.o')
    link('-pie','-dynamic-linker','/lib/ld-linux-aarch64.so.1','-z','max-page-size=16384','--no-as-needed','-L.','-lc','-o','linuxpie','sample.o')
    link('-shared','-soname','libunknown.so','-z','max-page-size=16384','-o','libunknown.so','sample.o')
    link('-pie','-dynamic-linker','/system/bin/linker64','-z','max-page-size=16384','--no-as-needed','-L.','-lunknown','-o','unknownpie','sample.o')
    link('-pie','-dynamic-linker','/system/bin/linker64','-z','max-page-size=16384','-rpath','/tmp','--no-as-needed','-L.','-lc','-o','badpath','sample.o')
    (root/'truncated').write_bytes((root/'good').read_bytes()[:100])
    cases=[('good',True),('androidpie',True),('bad4k',False),('/bin/true',False),('linuxpie',False),('unknownpie',False),('badpath',False),('truncated',False)]
    for name, expected in cases:
        try:
            mod.audit(root/name)
            actual=True
        except ValueError:
            actual=False
        assert actual == expected, name
        print('PASS',name)
    print(f'{len(cases)}/{len(cases)} PASS')
