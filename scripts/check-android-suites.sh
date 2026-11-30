#!/usr/bin/env bash
set -euo pipefail
bash -n scripts/run-android-suite.sh scripts/run-device-tests.sh
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
for suite in characters campaign-storage maps-clock; do
  bash scripts/run-android-suite.sh "$suite" unused --list
done | LC_ALL=C sort > "$tmp/actual"
cat > "$tmp/expected" <<'EXPECTED'
cn.chronicle.game.AutoLoadChatTest
cn.chronicle.game.CharacterFeatureTest
cn.chronicle.game.CharacterRestartTest
cn.chronicle.game.ChronicleClockUiTest
cn.chronicle.game.ChronicleFeatureTest
cn.chronicle.game.GlobalCampaignDeviceTest
cn.chronicle.game.GlobalLaunchDeviceTest
cn.chronicle.game.HubLiveTest
cn.chronicle.game.MapIntegrationTest
cn.chronicle.game.MapPrimaryDeviceTest
cn.chronicle.game.MapRestartTest
cn.chronicle.game.ScreenTest,cn.chronicle.game.StorageTest
EXPECTED
diff -u "$tmp/expected" "$tmp/actual"
if bash scripts/run-android-suite.sh invalid unused --list; then
  echo "Invalid suite was accepted" >&2
  exit 1
fi
echo "ANDROID_SUITE_PREFLIGHT_PASS 12 test invocations; all original scenarios preserved"
