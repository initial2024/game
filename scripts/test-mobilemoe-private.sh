#!/usr/bin/env bash
set -euo pipefail
umask 077
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# PRIVATE device research only. Requires explicit, permitted access to official PTE/tokenizer.
# No model downloads, network requests or artifact uploads.
if [[ $# != 5 ]]; then echo 'Usage: bash scripts/test-mobilemoe-private.sh RUNNER PTE TOKENIZER FORMATTED_PROMPT_FILE REPORT_DIR' >&2; exit 2; fi
runner="$1"; model="$2"; tokenizer="$3"; prompt="$4"; report="$5"
for f in "$runner" "$model" "$tokenizer" "$prompt"; do test -s "$f"; done
[[ "${MOBILEMOE_RESEARCH_LICENSE_ACCEPTED:-}" == yes ]] || { echo 'Confirm permitted research use and official license before running.' >&2; exit 2; }
: "${ANDROID_SERIAL:?Explicitly select a private research device using ANDROID_SERIAL}"
[[ "$(adb get-state | tr -d '\r')" == device ]] || { echo 'Selected device unavailable.' >&2; exit 2; }
[[ "$(adb shell getprop ro.product.cpu.abi | tr -d '\r')" == arm64-v8a ]] || { echo 'ARM64 device required.' >&2; exit 2; }
[[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" != 1 && "$(adb shell getprop ro.boot.qemu | tr -d '\r')" != 1 ]] || { echo 'Physical research device required.' >&2; exit 2; }
python3 "$SCRIPT_DIR/mobilemoe-elf-audit.py" "$runner" >/dev/null
[[ "$(wc -c < "$prompt")" -le 16384 ]] || { echo 'Prompt too large.' >&2; exit 2; }
mkdir "$report" # refuse existing report dirs; no stale evidence
python3 "$SCRIPT_DIR/mobilemoe-elf-audit.py" "$runner" > "$report/runner-elf-audit.json"
adb shell getconf PAGE_SIZE > "$report/device-page-size.txt"
adb shell cat /proc/meminfo > "$report/memory-before.txt"
adb shell getprop ro.build.version.release > "$report/android-version.txt"
adb shell cat /proc/cpuinfo > "$report/device-cpuinfo.txt"
# The fused MoE kernel requires NEON dot-product (asimddp). Fail closed on absent capability.
python3 "$SCRIPT_DIR/mobilemoe-device-check.py" "$report/device-cpuinfo.txt" > "$report/cpu-capability.json"
bytes=$(wc -c < "$model")
avail_kib=$(awk '/^MemAvailable:/{print $2; exit}' "$report/memory-before.txt")
[[ "$avail_kib" =~ ^[0-9]+$ ]]
(( avail_kib*1024 >= bytes+1073741824 )) || { echo 'Full PTE + 1 GiB research memory budget not met.' >&2; exit 2; }
adb shell df -k /data/local/tmp > "$report/device-storage.txt"
free_kib=$(awk 'NR>1 && $4 ~ /^[0-9]+$/ {v=$4} END {print v}' "$report/device-storage.txt")
[[ "$free_kib" =~ ^[0-9]+$ ]] || { echo 'Unable to determine device free storage.' >&2; exit 2; }
staging_bytes=$((bytes+$(wc -c < "$runner")+$(wc -c < "$tokenizer")+$(wc -c < "$prompt")+268435456))
(( free_kib*1024 >= staging_bytes )) || { echo 'Private staging space insufficient.' >&2; exit 2; }
sha256sum "$runner" "$model" "$tokenizer" "$prompt" > "$report/local-input-sha256.txt"
readelf -d "$runner" > "$report/elf-dependencies.txt"
remote="/data/local/tmp/chronicle-mobilemoe-$(date +%s)-$$"
adb shell "mkdir -m 700 '$remote'"
cleanup(){ adb shell "rm -rf '$remote'" >/dev/null 2>&1 || true; }
trap cleanup EXIT
adb push "$runner" "$remote/runner"
adb push "$model" "$remote/model.pte"
adb push "$tokenizer" "$remote/tokenizer"
adb push "$prompt" "$remote/prompt.txt"
adb shell "chmod 700 '$remote/runner'"
# The latest evidence runner performs its own HWCAP check before opening model weights.
adb shell "cd '$remote' && ./runner --chronicle_cpu_probe" > "$report/runner-cpu-probe.json"
python3 - "$report/runner-cpu-probe.json" <<'PY'
import json,sys
p=json.load(open(sys.argv[1]))
if p.get("arm64_dotprod") is not True: raise SystemExit("Native DotProd check failed")
PY
for pair in "runner" "model.pte" "tokenizer" "prompt.txt"; do
  case "$pair" in runner) local_file="$runner";; model.pte) local_file="$model";; tokenizer) local_file="$tokenizer";; prompt.txt) local_file="$prompt";; esac
  expected=$(sha256sum "$local_file" | awk '{print $1}')
  actual=$(adb shell "sha256sum '$remote/$pair'" | awk '{print $1}' | tr -d '\r')
  [[ "$expected" == "$actual" ]] || { echo "Device input hash mismatch: $pair" >&2; exit 2; }
done
# Use the pinned upstream CLI flags; caller supplies official formatted prompt.
# Android toybox timeout terminates the remote runner on overrun.
set +e
adb shell "cd '$remote' && timeout 300 ./runner --model_path=model.pte --tokenizer_path=tokenizer --prompt_file=prompt.txt --temperature=0 --cpu_threads=2 --max_new_tokens=32 --chronicle_response_file=response.txt --chronicle_stats_file=probe-stats.json" > "$report/runner-output.txt" 2>&1
status=$?
set -e
printf '%s\n' "$status" > "$report/exit-status.txt"
adb shell cat /proc/meminfo > "$report/memory-after.txt"
test "$status" -eq 0
adb pull "$remote/response.txt" "$report/response.txt"
adb pull "$remote/probe-stats.json" "$report/probe-stats.json"
python3 "$SCRIPT_DIR/mobilemoe-evidence.py" "$report" "$prompt"
# Peak RSS covers the standalone runner only, not the Android game process.
# Probe pass is not a Chinese quality or app integration pass.
