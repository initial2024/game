#!/usr/bin/env python3
"""Verify the standalone ARM64 Android research runner, not model compatibility."""
import json
import re
import struct
import subprocess
import sys
from pathlib import Path

SYSTEM_LIBS = {'libc.so', 'libm.so', 'libdl.so', 'liblog.so', 'libandroid.so', 'libz.so'}
PAGE = 16384


def audit(path):
    size = path.stat().st_size
    with path.open('rb') as f:
        head = f.read(64)
        if len(head) != 64 or head[:7] != b'\x7fELF\x02\x01\x01':
            raise ValueError('expected little-endian ELF64')
        typ, machine, version, _, phoff, _, _, ehsize, phsize, count, *_ = struct.unpack_from('<HHIQQQIHHHHHH', head, 16)
        if typ not in (2, 3) or machine != 183 or version != 1 or ehsize != 64:
            raise ValueError('expected AArch64 executable')
        if phsize != 56 or not 1 <= count <= 1024 or phoff < 64 or phoff + count * phsize > size:
            raise ValueError('invalid program header table')
        f.seek(phoff)
        segments = [struct.unpack('<IIQQQQQQ', f.read(56)) for _ in range(count)]
        loads = []
        interpreter = None
        for kind, flags, offset, address, _, filesz, memsz, align in segments:
            if kind == 1:
                if filesz > memsz or offset + filesz > size or align < PAGE or align & (align - 1) or offset % align != address % align:
                    raise ValueError('invalid or non-16KiB-aligned LOAD segment')
                if flags & 3 == 3:
                    raise ValueError('writable executable LOAD segment')
                loads.append(align)
            elif kind == 3:
                if interpreter is not None or not 1 <= filesz <= 256 or offset + filesz > size:
                    raise ValueError('invalid interpreter segment')
                f.seek(offset)
                interpreter = f.read(filesz)
                if interpreter != b'/system/bin/linker64\0':
                    raise ValueError('non-Android interpreter')
        if not loads or not any(p[0] == 1 and p[1] & 1 for p in segments):
            raise ValueError('missing executable LOAD segment')
    dynamic = subprocess.run(['readelf', '-W', '-d', str(path)], capture_output=True, text=True, check=True).stdout
    needed = re.findall(r'\(NEEDED\).*?\[([^\]]+)\]', dynamic)
    search_paths = re.findall(r'\((?:RPATH|RUNPATH)\).*?\[([^\]]*)\]', dynamic)
    if any(p != '$ORIGIN' for p in search_paths):
        raise ValueError('unexpected runtime library search path')
    unknown = sorted(set(needed) - SYSTEM_LIBS)
    if unknown:
        raise ValueError('unbundled native dependencies: ' + ', '.join(unknown))
    if needed and interpreter is None:
        raise ValueError('dynamic dependencies without Android interpreter')
    return {'machine': 'AArch64', 'bytes': size, 'load_segments': len(loads), 'min_load_alignment': min(loads), 'interpreter': interpreter[:-1].decode() if interpreter else None, 'needed': needed, 'runtime_search_paths': search_paths, 'structural_pass': True, 'device_execution_verified': False}


if __name__ == '__main__':
    if len(sys.argv) != 2:
        raise SystemExit('Usage: mobilemoe-elf-audit.py RUNNER')
    print(json.dumps(audit(Path(sys.argv[1])), indent=2))
