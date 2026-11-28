# MobileMoE research track (not an APK feature yet)

Meta's S/M/L official PTE model cards: https://huggingface.co/facebook/MobileMoE-S-PTE , https://huggingface.co/facebook/MobileMoE-M-PTE , https://huggingface.co/facebook/MobileMoE-L-PTE .
The model programs are about 0.95 / 2.12 / 4.01 GB. They are not GGUF. The upstream PTE runner requires ExecuTorch 1.6.0, torchao low-bit kernels, optimized quantized MoE kernels and tokenizer regex lookahead support. The standard Maven Android AAR lacks the needed torchao kernels.

The source-only workflow pins the upstream ExecuTorch commit, builds for ARM64, records ELF dependencies and checksums. It neither downloads nor redistributes gated model weights. A successful cross-compile is not evidence of device inference. The CLI is a research tool, not installed or invoked by the game.

## Acceptance gates
1. Source build succeeds; check ELF and all dynamic dependencies. Inspect 16 KiB segment alignment and required CPU ISA on target Android before considering app integration.
2. User independently reviews and accepts the official FAIR Noncommercial Research License and access conditions if their intended research use is permitted; do not assume noncommercial entertainment qualifies. Obtain model and tokenizer privately through official access.
3. On ARM64 device, run official PTE + tokenizer with the source-built runner. Record version, exact SHA256 of local model and tokenizer, prompt processing and decode latency, peak memory and thermal behavior. S first, then M, then L only if memory permits. Never upload weights or credentials to public artifacts.
4. Compare against Qwen3-1.7B and Qwen2.5 with identical fictional test facts, including Chinese court dialogue, chronicle and foreign-role privacy boundaries. Count generated answer only (exclude echoed prompt and timing log). Require coherent Chinese output and no claim of game-state mutations.
5. Only after native device validation: implement a process-local app backend, resource lifecycle and explicit user-selected local model import; add cancellation, isolation, memory budgeting and offline rules fallback. Do not package executable or weights as production assets before license/dependency audit.

Model center shows research candidates separately from installable GGUF. Its memory eligibility is a planning allowance of full PTE size plus 1 GiB, not measured requirements. Current llama.cpp is unchanged.

## Private device harness
After the runner passes source build and dependency audit, `scripts/test-mobilemoe-private.sh` accepts a locally obtained official PTE, matching tokenizer and a prompt already formatted according to the official model card. It checks ARM64 and full-file memory budget, records local hashes and runs the pinned CLI with a bounded 32-token request and 300-second remote timeout. The temporary device files are deleted on exit. It is intended for a personally controlled research device; adb shell storage is not app-private. Reports remain local and can contain the synthetic test prompt/answer. Do not treat exit status or nonempty logs as a quality pass. Peak memory and integrated app lifecycle still require validation.

## Response-only evidence probe
The source build applies an exact-anchor patch to the pinned upstream CLI. When both private evidence paths are supplied it sets GenerationConfig.echo=false, records response bytes from token callbacks (not terminal output) and writes upstream Stats plus callback count. Normal CLI behaviour is unchanged without those flags. The private harness now verifies device-side input hashes, uses a new report directory, retrieves separate output and statistics, and validates both with the local evidence parser. The parser rejects empty/exact prompt echo, malformed UTF-8, invalid token counts, inconsistent timing and non-success exit status. CJK presence is informational, not a language-quality gate. Upstream generated_tokens can exclude the first sampled token; callback count and upstream count are reported separately. Neither peak RSS nor app integration is certified. Existing private reports must not be reused as a new run directory.
