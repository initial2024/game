#!/usr/bin/env python3
"""Conservative ARM64 /proc/cpuinfo preflight; native HWCAP is checked separately."""
import json
import sys
from pathlib import Path

def inspect(text):
    features = [set(line.partition(':')[2].split()) for line in text.splitlines()
                if line.partition(':')[0].strip().lower() == 'features']
    if not features or not all({'asimd','asimddp'} <= f for f in features):
        raise ValueError('ARM64 NEON DotProd not established on all reported feature sets')
    return {'feature_sets': len(features), 'arm64_dotprod': True,
            'i8mm_reported_on_all': all('i8mm' in f for f in features),
            'native_probe_verified': False}

if __name__ == '__main__':
    print(json.dumps(inspect(Path(sys.argv[1]).read_text()), indent=2))
