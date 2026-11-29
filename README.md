# EMBASIC RGB Studio — TUR002
Version 0.2.0-dev; original Android project. Read-only Shizuku diagnostic source, not yet Android-compiled. No physical write transport, no flashing, no root, no internet permission, no APK.

Build in trusted environment with JDK 17, Gradle 8.13, Android SDK platform 36, build-tools 36.0.0. Run `gradle --no-daemon :core:hardware:contractTest :app:lintDebug :app:assembleDebug`. Gradle wrapper not included; CI provisions 8.13. Local JVM tests: `bash scripts/test-core.sh`. No remote CI run; no dependency resolution or Android build evidence.

Read PROJECT_STATE.json, docs/TUR002_RESEARCH.md, docs/TUR002_DEVICE_PROTOCOL.md, docs/TUR002_REPORT.md and AGENTS.md. All prior TUR001 evidence remains in Git and docs. No final distribution license or release approval.
