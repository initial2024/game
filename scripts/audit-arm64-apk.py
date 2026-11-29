#!/usr/bin/env python3
"""Static APK gate, not ARM64 execution evidence."""
import hashlib
import struct
import sys
import zipfile
from pathlib import Path

def require(ok, message):
    if not ok:
        raise ValueError(message)

def audit_elf(name, data):
    require(len(data) >= 64 and data[:6] == b'\x7fELF\x02\x01', f"{name}: expected little-endian ELF64")
    header = struct.unpack_from("<HHIQQQIHHHHHH", data, 16)
    kind, machine, _, _, phoff, _, _, _, phentsize, phnum, *_ = header
    require(kind == 3 and machine == 183, f"{name}: not AArch64 shared object")
    require(phentsize == 56 and phnum > 0 and phoff + phnum*phentsize <= len(data), f"{name}: invalid program headers")
    count = 0
    for i in range(phnum):
        ptype, flags, off, addr, _, filesz, memsz, align = struct.unpack_from("<IIQQQQQQ", data, phoff+i*phentsize)
        if ptype != 1:
            continue
        count += 1
        require(filesz <= memsz and off+filesz <= len(data), f"{name}: invalid LOAD bounds")
        require(align >= 16384 and align & (align-1) == 0 and off % 16384 == addr % 16384, f"{name}: LOAD is not 16 KiB compatible")
        require(flags & 3 != 3, f"{name}: writable executable LOAD")
    require(count > 0, f"{name}: no LOAD segments")
    print(f"ARM64_ELF_PASS {name} segments={count} sha256={hashlib.sha256(data).hexdigest()}")

def main(apk):
    with zipfile.ZipFile(apk) as z:
        names = z.namelist()
        require(len(names) == len(set(names)), "duplicate APK entries")
        libs = [n for n in names if n.startswith("lib/") and n.endswith(".so")]
        require("lib/arm64-v8a/libchronicle.so" in libs, "missing game native library")
        require(all(n.startswith("lib/arm64-v8a/") for n in libs), "unexpected ABI")
        for name in libs:
            audit_elf(name, z.read(name))
    print(f"ARM64_APK_STATIC_PASS sha256={hashlib.sha256(Path(apk).read_bytes()).hexdigest()} libs={len(libs)}")

if __name__ == "__main__":
    main(sys.argv[1])
