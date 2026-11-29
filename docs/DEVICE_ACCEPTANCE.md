# Physical acceptance — NOT_RUN
1. Record model, device codename, Android/HyperOS build, region and Shizuku version/ADB identity (no serial, IMEI, screenshots of private data).
2. Verify stock light behavior before test. No bootloader unlock, root, security bypass or permanent settings changes. Install only trusted, hash-verified future debug APK. User grants permission; denial leaves hardware disabled.
3. Read-only probe: allowlisted device/firmware profile, service availability, interface descriptor, permission, cleanup semantics. Do not brute force transactions. Unknown profile -> disabled.
4. Only once bounded timeout, allowed caller identity and safe cleanup are established, test one dim static common color in a private controlled setting, no people facing light. Proposed initial envelope <=20% and <=1000ms, not a certified safety limit. If no safe timeout, skip physical write. Log observed output separately from IPC acknowledgement.
5. Verify stop and stock behavior, screen lock, permission denial/revoke, service death, process termination and restart. If cleanup cannot be confirmed stop experiments. No automatic reactivation.
6. Independent control: first static A and B, no strobing. No root. If no lawful authorized per-ring API, mark BLOCKED. Record per-ring observations, not visual simulation.
7. Timing, thermal, battery, safety and sustained animation acceptance are later gates. No rapid emergency-style road use. SOS is not a substitute for calling emergency services.
