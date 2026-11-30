#!/usr/bin/env bash
set -euo pipefail
suite="${1:?Missing suite name}"
report_dir="${2:?Missing report directory}"
mode="${3:-run}"
[[ "$mode" == run || "$mode" == --list ]] || { echo "Invalid mode" >&2; exit 2; }
run_test() {
  local classes="$1" destination="$2" online="${3:-false}"
  if [[ "$mode" == --list ]]; then
    printf '%s\n' "$classes"
    return
  fi
  CHRONICLE_ONLINE_TEST="$online" bash scripts/run-device-tests.sh "$classes" "$report_dir/$destination"
}
reset_save() {
  if [[ "$mode" == run ]]; then
    [[ "${CI:-}" == true && "$(adb shell getprop ro.kernel.qemu | tr -d '\r')$(adb shell getprop ro.boot.qemu | tr -d '\r')" == *1* ]] || { echo 'Refuse reset on non-CI physical device' >&2; exit 2; }
    adb shell am force-stop cn.chronicle.shanhe
    adb shell pm clear cn.chronicle.shanhe
  fi
}
case "$suite" in
  characters)
    run_test cn.chronicle.game.HubLiveTest huggingface true
    run_test cn.chronicle.game.AutoLoadChatTest auto-load
    run_test cn.chronicle.game.CharacterFeatureTest characters
    run_test cn.chronicle.game.CharacterRestartTest characters-restart
    ;;
  campaign-storage)
    run_test cn.chronicle.game.GlobalCampaignDeviceTest global-campaign
    run_test cn.chronicle.game.GlobalLaunchDeviceTest global-launch
    run_test cn.chronicle.game.ScreenTest,cn.chronicle.game.StorageTest screen-storage
    ;;
  maps-clock)
    if [[ "$mode" == --list ]]; then
      run_test cn.chronicle.game.MapPrimaryDeviceTest primary-map
    else
      primary_status=0
      run_test cn.chronicle.game.MapPrimaryDeviceTest primary-map || primary_status=$?
      adb pull /sdcard/Android/data/cn.chronicle.shanhe/files/map-primary-report "$report_dir/primary-map/viewport" || true
      if (( primary_status != 0 )); then exit "$primary_status"; fi
      for evidence in initial-native.json initial-dom-raw.txt initial.png returned-native.json returned-dom-raw.txt returned.png; do
        test -s "$report_dir/primary-map/viewport/$evidence" || { echo "Missing map viewport evidence: $evidence" >&2; exit 1; }
      done
    fi
    run_test cn.chronicle.game.MapIntegrationTest map
    run_test cn.chronicle.game.MapRestartTest restart
    reset_save
    run_test cn.chronicle.game.ChronicleFeatureTest chronicle
    reset_save
    run_test cn.chronicle.game.ChronicleClockUiTest clock
    ;;
  *)
    echo "Unknown Android test suite: $suite" >&2
    exit 2
    ;;
esac
