# Chronicle AI 0.8.3 candidate — publication blocked

- Application ID cn.chronicle.shanhe; versionCode 16; versionName 0.8.3.
- Preserve signing certificate fd1025cdc4d99c82720d6af49812d6b0491c5be03305a086608d97f0615fa768.
- Preserve 0.8.2 files in apk-preview. No release marker in this preparation commit.
- Since 6002d9c4, regular CI, optimized CI and the blocked signing path prepare the same pinned patched Qwen3/MoE candidate. This is not yet production promotion.

## Evidence as of baseline 666b407a

- 8312861a / 46246079407: build, browser-map, all three Android suites and optimized real-model/restart smoke passed.
- 666b407a / 46247355825: experimental dense and MoE groups 2/2 each, including installed manager two-turn chat. Earlier manager chat timed out on 8312861a. Not an ARM64 device result.
- 666b407a / 46247355840: build, browser and three Android suites passed; release-smoke failed in Quickstep recovery because UiObject2 became stale. Fix re-queries only the verified launcher dialog and does not bypass required app controls.
- The current commit must pass full same-SHA acceptance before signing. No signing request has been made.

## Scope

Era-preserving A+ import, fictional era identities and institutional reform, synthetic settlements, demographic partitions and local economic trends, autonomous NPCs, military supply and postwar governance, persistent local dialogue. Preserve original geometry and IDs; generated demographics and politics are simulation, not historical census.

## Remaining gates

The experimental engine must be tested in the actual optimized release configuration and the target ARM64 hardware before promotion. MobileMoE PTE is distinct, gated by its official license/access and a compatible backend; no weights are bundled or downloaded without authorization. The final intended model scope is not yet satisfied.

Do not publish or claim an APK is available until the same-source required jobs and signature checks have passed and the actual manifest and file have been verified.

## Optimized model verification

The separate optimized model workflow verifies the pinned patched candidate with baseline Qwen2.5, Qwen3 Dense, and Huihui MoE in independent minified APK emulator runs. Each requires pinned SHA-256 and byte count, actual in-game local response saved in the database, and map recovery after process restart. It uses development signing, publishes reports only, and does not promote or distribute an engine. The current stable signing job remains unchanged.

## 4b259e85 optimized acceptance checkpoint

Run 46261133163 completed successfully for all three independent variants (baseline, dense, moe). Each raw log contains the fixed digest, first-send real local-model response/database marker and process-restart map persistence marker. This is minified x86_64 emulator evidence for that SHA only, not proof of ARM64 execution, actual in-app network transfer, or production signing. c0173ba8 adds a real foreground-download test. The ec874fa4 campaign-storage failure compared independently generated ZIPs with implicit timestamps; deterministic fixture timestamps and a repeat-import campaign persistence assertion address the test defect without weakening raw-byte map identity.

## ARM64 readiness (read-only)

Use `ANDROID_SERIAL=<dedicated-device-serial> bash scripts/check-arm64-readiness.sh baseline|dense|moe` with an explicitly selected device. It checks physical-device indicators, ABI, Android API, page size, free memory and storage against a conservative estimate; it never installs, clears, uninstalls, or changes settings. The presence of the game is reported, not altered. A readiness pass is not native execution, final APK acceptance or authorization to replace player data. Use a separately authorized clean device for actual release instrumentation; do not run the destructive emulator suites on a player phone.

Static APK auditor tests exercise synthetic ELF and ZIP cases and are not physical execution evidence. All release gates remain blocked.

## Private physical candidate test

A successful release-smoke build now emits a development-signed `arm64-private-test-pair` artifact with exact source/engine and SHA-256 manifest. On an explicitly authorized empty physical owner-only ARM64 device, `scripts/test-arm64-private.sh` validates this pair and a pinned GGUF, runs actual game conversation and map persistence after process restart, and captures nonce-bound instrumentation results. It refuses any existing game/test package, never clears or uninstalls data, and leaves its own packages on the dedicated device. One model per clean test device/session. Do not use a player's normal phone or distribute the private candidate as a release. The source SHA must be independently checked against the trusted CI run. This is a candidate test, not production signing evidence.

## 09dffa59 checkpoint

6002d9c4 online transfer run 46287279282 passed baseline/dense/moe with nonzero verified HTTP resume offsets 3264755/4571658/4182263, exact lengths and auto-load. 46287279312 and 46287935654 optimized groups passed. 09dffa59 run 46288338379 passed build, browser, all three Android suites and release smoke; ARM64 unsigned and development-signed APK static checks passed, not device execution. Run 46287279280 failed installed MoE manager chat on native timeout; retain both full-length turns and original deadline, isolate native and manager in separate emulator jobs. A prior map-primary failure traced to Compose test frame scheduling, so the primary viewport test now uses real Android input and frames. No signing approval. MobileMoE runner build 46288338446 passed source compilation and parser/patch checks, not PTE inference.

## c9dc0fe4 checkpoint

Run 46377187275 passed all three isolated groups: dense 2/2, native MoE 1/1 and installed MoE manager two full chat turns 1/1, with unchanged native deadline. Run 46377187205 passed build, browser, optimized release, characters and campaign-storage. Maps-clock failed at MapPrimaryDeviceTest line 50, the UiAutomator resource-ID lookup, after the native map dimensions assertion had passed; remaining maps-clock tests did not run on that SHA. The next patch uses actual attached native WebView visibility/clipped bounds, current trusted URL, DOM scene ID and nonzero visible map geometry instead of requiring an accessibility tag from AndroidView. Initial and returned screenshots and native/DOM evidence are mandatory. This is not a production map defect diagnosis or an ARM64 result. The release remains blocked.
