#!/usr/bin/env python3
"""Validate a private MobileMoE probe report; never print generated content."""
import json
import math
import sys
from pathlib import Path


def unique(pairs):
    out = {}
    for key, value in pairs:
        if key in out:
            raise ValueError('duplicate JSON key')
        out[key] = value
    return out


def inspect(root, prompt, max_tokens=32):
    if (root / 'exit-status.txt').read_text().strip() != '0':
        raise ValueError('runner did not exit successfully')
    data = (root / 'probe-stats.json').read_bytes()
    if len(data) > 16384:
        raise ValueError('stats too large')
    result = json.loads(data, object_pairs_hook=unique)
    stats = result['runner_stats']
    def integer(obj, key):
        value = obj[key]
        if type(value) is not int or value < 0:
            raise ValueError('invalid ' + key)
        return value
    if integer(result, 'evidence_schema') != 2:
        raise ValueError('unsupported evidence schema')
    peak = integer(result, 'peak_rss_kib')
    if not 0 < peak <= 128 * 1024 * 1024:
        raise ValueError('invalid peak RSS')
    callbacks = integer(result, 'output_callbacks')
    generated = integer(stats, 'generated_tokens')
    prompt_tokens = integer(stats, 'prompt_tokens')
    if not 1 <= callbacks <= max_tokens or not 0 <= generated <= max_tokens or prompt_tokens < 1:
        raise ValueError('invalid token counts')
    start, first, end = (integer(stats, k) for k in ('inference_start_ms','first_token_ms','inference_end_ms'))
    load_start, load_end = (integer(stats, k) for k in ('model_load_start_ms','model_load_end_ms'))
    if not 0 < load_start <= load_end <= start <= first <= end:
        raise ValueError('inconsistent timing')
    raw = (root / 'response.txt').read_bytes()
    if not 1 <= len(raw) <= 65536:
        raise ValueError('response size invalid')
    answer = raw.decode('utf-8', errors='strict').strip()
    if not answer or answer == prompt.read_text(encoding='utf-8').strip():
        raise ValueError('empty response or exact prompt echo')
    summary = {'probe_pass': True, 'quality_verified': False,
               'evidence_schema': 2, 'runner_peak_rss_kib': peak,
               'app_memory_verified': False,
               'output_callbacks': callbacks, 'reported_generated_tokens': generated,
               'prompt_tokens': prompt_tokens, 'load_ms': load_end-load_start,
               'first_token_ms': first-start, 'inference_ms': end-start,
               'response_bytes': len(raw), 'contains_cjk': any('\u4e00' <= c <= '\u9fff' for c in answer)}
    for name in ('prefill_token_per_sec','decode_token_per_sec'):
        if name in stats:
            value = stats[name]
            if type(value) not in (int,float) or not math.isfinite(value) or value < 0:
                raise ValueError('invalid '+name)
            summary[name] = value
    return summary


if __name__ == '__main__':
    if len(sys.argv) != 3:
        raise SystemExit('Usage: mobilemoe-evidence.py REPORT_DIR PROMPT_FILE')
    root, prompt = map(Path, sys.argv[1:])
    result = inspect(root, prompt)
    (root / 'probe-summary.json').write_text(json.dumps(result, indent=2)+'\n', encoding='utf-8')
    print(json.dumps(result))
