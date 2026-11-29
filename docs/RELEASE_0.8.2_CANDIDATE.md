# Chronicle AI 0.8.2 stable release candidate

Status: **NOT RELEASED at this checkpoint.** The release request uses the existing
protected Android workflow, not an unsigned/debug APK or a bypass.

## Candidate

- Application ID: cn.chronicle.shanhe
- Version: 0.8.2 / versionCode 15
- Production source baseline: d8eedd04a55339ef1d7df911b9c61df556fa9eae
- Stable backend: existing bundled llama.cpp (not the experimental Qwen3 patch)
- ABI: ARM64
- Required signing certificate SHA-256:
  fd1025cdc4d99c82720d6af49812d6b0491c5be03305a086608d97f0615fa768

The release-request commit changes documentation only. The CI source SHA must
nevertheless be recorded in the published build manifest.

## Scope

Unified regional/global launch, era-specific historical atlases, Natural Earth
modern fallback, custom atlas import and mode-specific saves; local regional
treasuries and development; model source selection, strict byte-range framing,
bounded same-source segments, SHA-256 verification, recovery of interrupted model
replacement, session-scoped pause and teardown. Existing game saves remain
separate from downloaded weights.

## Evidence and release gates

- 0.8.1 stable publication: run 46227575425; prior certificate matches the
  required 0.8.2 identity. 0.7.1 has a different certificate, so direct upgrade
  from it is not promised.
- 26e461a1: run 46235644728 passed build, browser, characters (including six
  auto-load/recovery tests), campaign storage; map and release tests failed.
- ea74bbf4: run 46237293855 passed build, browser and optimized real-GGUF
  smoke/restart jobs; native device suites were still running at checkpoint.
- d8eedd04: bounded segmented HTTP transfer added; its full build was pending.
- c6279ac1: experimental Qwen3MoE tied-output compatibility patch under separate
  native verification (run 46237450269). Not a stable backend dependency.

Release requires all existing build, browser-map, android-test matrix and
release-smoke jobs to succeed on the release-request SHA, then the pinned signing
certificate, version, application ID and ABI checks must pass. No release
artifact or manifest may be represented as available before actual publication.

## Known limitations

- No full on-device ARM64 model download/inference acceptance yet; the release
  smoke test stages a verified real Qwen2.5 GGUF on an x86_64 emulator.
- Qwen3 Dense has experimental emulator inference evidence; stable engine does
  not enable it. Qwen3MoE still requires the patched-engine inference result.
- MobileMoE is a distinct ExecuTorch PTE research integration. No approved
  end-to-end app backend, gated-weight authorization or Chinese quality proof.
- Historical atlases and regional demographic estimates are simulation data,
  not complete historically exact boundaries or independently simulated census.

## Delivery verification

Inspect the completed release-request workflow and signing job raw logs.
Read the actual apk-preview build manifest and compare source SHA, certificate,
versionCode, size and APK SHA-256. Verify the published file is present before
sharing its direct URL. Do not replace the signing key or delete player saves.
