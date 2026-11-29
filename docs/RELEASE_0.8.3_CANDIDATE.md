# Chronicle AI 0.8.3 candidate — publication blocked

- Application ID cn.chronicle.shanhe; versionCode 16; versionName 0.8.3.
- Preserve signing certificate fd1025cdc4d99c82720d6af49812d6b0491c5be03305a086608d97f0615fa768.
- Preserve 0.8.2 files in apk-preview. No release marker in this preparation commit.
- Candidate uses the bundled stable GGUF backend unless a separately verified engine promotion is made.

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
