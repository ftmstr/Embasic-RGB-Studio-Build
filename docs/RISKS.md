# Risks and architecture
R1 Critical: dual ring rootsuz unproven. Gate TUR003; no root fallback enabled.
R2 High: hidden vendor API firmware drift; exact allowlist and fail closed.
R3 Critical: common-color command can persist if process dies; require proven bounded hardware timeout and restore before writes.
R4 High: photosensitivity, glare, misuse in traffic; default static preview and safety bounds, no rapid flashing in probe.
R5 High: privileged Shizuku and notifications; opt-in, least privilege, no arbitrary shell or unredacted notifications.
R6 High: HyperOS background kill and OEM lighting conflicts; stop and restore must be verified; no persistent setting edits.
R7 Medium: GPL obligations; independent original code, no imported GPL code, publication license pending approval.
R8 High: target repo 404; connector lacks create-repository operation; local Git only. User can create empty repository and grant access.
R9 High: Gradle/SDK/ADB unavailable locally; Android compilation and install pending. CI template not run; action tags to be pinned to verified SHA before production.

## Architecture
app: Compose UI skeleton; core:hardware: pure Kotlin capability contract, static simulation and conservative probe policy. Future modules core:animation/security/diagnostics, data, feature:studio/automation. Single serialized controller with cancellation, timeout and ownership; explicit unsupported/unknown state. No hardware backend implemented in TUR001. Shizuku/HyperOS backend requires separately audited protocol and user consent. Future DataStore/Room and foreground service only as needed. Proposed baseline JDK17/AGP8.13.0/Gradle8.13/SDK36/Kotlin2.1.21; Compose plugin matches Kotlin. Candidate dependencies pending resolution.
