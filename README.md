# EMBASIC RGB Studio — TUR 001
Version 0.1.0-dev. Research and original Android project scaffold, no live LED access, no APK included. No network permissions, root, vendor calls, flashing modes or background services in this revision.

## Build (not yet validated)
JDK 17, Android SDK platform 36, build-tools 36.0.0 and Gradle 8.13. Run `gradle :core:hardware:contractTest :app:lintDebug :app:assembleDebug`. Wrapper binary not supplied; Gradle CI provisions 8.13. In Android Studio open root settings. Dependencies are pinned candidate versions; resolve and test in TUR002. Local JVM tests: `bash scripts/test-core.sh` (requires kotlinc and Java).

## State
Read PROJECT_STATE.json, docs/HARDWARE.md, docs/DEVICE_ACCEPTANCE.md, docs/RISKS.md and AGENTS.md. Never claim simulation or JVM tests as device proof. No license selected for publication. No remote repository created.
