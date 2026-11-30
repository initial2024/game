#!/usr/bin/env bash
set -euo pipefail
: "${RUNNER_TEMP:?RUNNER_TEMP required}"
script_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
mode="${1:?Required isolated test variant}"
[[ "${CI:-}" == true && "$(adb shell getprop ro.product.cpu.abi | tr -d '\r')" == x86_64 ]]
[[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')$(adb shell getprop ro.boot.qemu | tr -d '\r')" == *1* ]]
target=/sdcard/Android/data/cn.chronicle.shanhe/files
case "$mode" in
  dense)
    adb push "$RUNNER_TEMP/baseline.gguf" "$target/baseline.gguf"
    adb push "$RUNNER_TEMP/candidate.gguf" "$target/candidate.gguf"
    class=cn.chronicle.game.ExperimentalModelTest ;;
  moe-native|moe-manager)
    adb push "$RUNNER_TEMP/moe.gguf" "$target/moe.gguf"
    adb push "$RUNNER_TEMP/moe-manifest.json" "$target/moe-manifest.json"
    if [[ "$mode" == moe-native ]]; then
      class=cn.chronicle.game.ExperimentalMoeTest#actualMoeInference
    else
      class=cn.chronicle.game.ExperimentalMoeTest#actualMoeThroughInstalledModelManager
    fi ;;
  *) exit 2 ;;
esac
status=0
bash "$script_dir/run-device-tests.sh" "$class" "$RUNNER_TEMP/experimental-model-report" || status=$?
printf 'gate=%s\nstatus=%s\n' "$mode" "$status" | tee "$RUNNER_TEMP/model-gate.txt"
(( status == 0 ))
