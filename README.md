# EMBASIC RGB Studio — TUR002
Version 0.2.0-dev; original Android project. Read-only Shizuku diagnostic source, not yet Android-compiled. No physical write transport, no flashing, no root, no internet permission, no APK.

Build in trusted environment with JDK 17, Gradle 8.13, Android SDK platform 36, build-tools 36.0.0. Run `gradle --no-daemon :core:hardware:contractTest :app:lintDebug :app:assembleDebug`. Gradle wrapper not included; CI provisions 8.13. Local JVM tests: `bash scripts/test-core.sh`. No remote CI run; no dependency resolution or Android build evidence.

Read PROJECT_STATE.json, docs/TUR002_RESEARCH.md, docs/TUR002_DEVICE_PROTOCOL.md, docs/TUR002_REPORT.md and AGENTS.md. All prior TUR001 evidence remains in Git and docs. No final distribution license or release approval.

## TUR003 simulation engine
Original Kotlin `core:animation`; `bash scripts/test-core.sh` and `bash scripts/test-engine.sh` for local JVM checks. See `docs/TUR003_ENGINE.md` for limitations and `docs/TUR003_BUILD_GUIDE.md` for unexecuted Android build instructions. Physical LED writes remain locked; no APK provided.

## TUR004 symbolic signals
`SignalModels.kt` adds SOS/Morse symbolic timelines, five static storyboards, and one-frame steady simulation queues. No flashing renderer or physical transport. Run `bash scripts/test-signals.sh` or `gradle :core:animation:signalTest`. See docs/TUR004_REPORT.md. Android/CI remain BLOCKED.

## TUR005 effect catalog — historical version 0.5.0-dev
40 stable candidate IDs, 30 manual-only static palettes, 2 symbolic models and 8 deferred entries. No auto-play or hardware adapter. The earlier Solid RGB steady utility remains separate from the forty IDs. `bash scripts/test-catalog.sh` or `gradle :core:animation:catalogTest` runs catalog tests. See `docs/TUR005_CATALOG.md` and `docs/TUR005_REPORT.md`. Android UI currently remains a read-only diagnostics screen; no APK or physical verification.

## TUR006 — current version 0.6.0-dev
Compose source has five destinations (Automation is a placeholder), manual gallery and independent preview, symbolic SOS/Morse, Solid RGB, TR/EN and AMOLED/Dark/Light. Language/theme stored in private preferences. No physical writes, fast flash or auto-play. Run `bash scripts/test-studio.sh` for all JVM regressions; CI adds `:core:animation:studioUiTest`. Android rendering, accessibility and device acceptance remain NOT_RUN. See docs/TUR006_UI_ACCEPTANCE.md and docs/TUR006_REPORT.md.

## TUR007 — Animation Studio
Run `bash scripts/test-timeline.sh` (JVM only). Studio includes manual RGB and a static storyboard editor; explicit save before leaving the tab. `.ers` is version-1 restricted UTF-8 JSON; see `docs/TUR007_ERS_FORMAT.md`. It is not executable and cannot launch a queue. Android compilation and actual file-picker/persistence checks remain pending.

## TUR008 — Offline mock automation
Run `bash scripts/test-automation.sh` for all seven JVM test groups. The Automation page provides manual synthetic scenarios and static palette suggestions only; no real listener, microphone, timer, playback or physical commands. See `docs/TUR008_AUTOMATION.md`. Android build and acceptance still pending.

## TUR009 — Security/performance audit
Run `bash scripts/test-audit.sh` for eight JVM groups. See `docs/TUR009_REPORT.md`, `docs/TUR009_BENCHMARK.txt` and `docs/TUR009_TEST_REPORT.json`. Input bounds are enforced before copying; snapshots are not a concurrency contract for callers mutating inputs during a call. Host JVM figures are descriptive, not Android CPU/RAM, power or temperature measurements. No physical output, real events, playback or release approval.

TUR010: source-only preflight: `python3 scripts/release-preflight.py` (expected exit 2; not a publication tool). Development version 0.10.0-dev. No accepted APK. See docs/TUR010_REPORT.md.

## TUR011 — build recovery (product remains 0.10.0-dev)
Three retained CI actions are full-SHA pinned; `scripts/prepare-gradle.sh` verifies the official Gradle 8.13 binary ZIP before extraction. `scripts/test-build-bootstrap.py` is a host-only corrupt-archive test. Actual download and Android build are blocked; wrapper/locks/resolved SBOM not present. See `docs/TUR011_BUILD_RECOVERY.md`. No release, no feature change.

TUR012: see [authorized build host handoff](docs/TUR012_HOST_HANDOFF.md). No APK currently exists.
