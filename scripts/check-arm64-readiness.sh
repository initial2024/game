#!/usr/bin/env bash
# Read-only physical device preflight. No installation, settings changes or cleanup.
set -euo pipefail
: "${ANDROID_SERIAL:?Set ANDROID_SERIAL to the explicitly selected device}"
variant="${1:?Usage: check-arm64-readiness.sh baseline|dense|moe}"
case "$variant" in
  baseline) bytes=491400032 ;;
  dense) bytes=1282439264 ;;
  moe) bytes=717028512 ;;
  *) echo 'Unknown variant' >&2; exit 2 ;;
esac
prop(){ adb shell getprop "$1" | tr -d '\r'; }
[[ "$(adb get-state | tr -d '\r')" == device ]]
[[ "$(prop ro.kernel.qemu)" != 1 && "$(prop ro.boot.qemu)" != 1 ]] || { echo 'BLOCKED_EMULATOR'; exit 2; }
[[ "$(prop ro.product.cpu.abi)" == arm64-v8a ]] || { echo 'BLOCKED_ABI'; exit 2; }
api=$(prop ro.build.version.sdk)
page=$(adb shell getconf PAGE_SIZE | tr -d '\r')
available=$(adb shell cat /proc/meminfo | awk '/^MemAvailable:/{print $2; exit}')
free=$(adb shell df -k /data | awk 'NR>1 && $4 ~ /^[0-9]+$/ {v=$4} END {print v}')
for n in "$api" "$page" "$available" "$free"; do [[ "$n" =~ ^[0-9]+$ ]] || { echo 'BLOCKED_DEVICE_METRIC'; exit 2; }; done
(( api >= 30 )) || { echo 'BLOCKED_TEST_API'; exit 2; }
[[ "$page" == 4096 || "$page" == 16384 ]] || { echo 'BLOCKED_PAGE_SIZE'; exit 2; }
echo "variant=$variant api=$api abi=arm64-v8a page_size=$page available_kib=$available free_kib=$free"
packages=$(adb shell pm list packages -u cn.chronicle.shanhe | tr -d '\r')
if grep -Eq '^package:cn\.chronicle\.shanhe(\.test)?$' <<< "$packages"; then
  echo 'EXISTING_GAME_OR_TEST_PACKAGE=true (do not run destructive CI on this device)'
else
  echo 'EXISTING_GAME_OR_TEST_PACKAGE=false (current user only)'
fi
# Planning allowances only: GGUF full size + 1 GiB memory, two full copies + 512 MiB disk.
(( available*1024 >= bytes+1073741824 )) || { echo 'BLOCKED_MEMORY_ESTIMATE'; exit 2; }
(( free*1024 >= bytes*2+536870912 )) || { echo 'BLOCKED_STORAGE_ESTIMATE'; exit 2; }
echo 'ARM64_READINESS_PASS=true NATIVE_EXECUTION_VERIFIED=false'
