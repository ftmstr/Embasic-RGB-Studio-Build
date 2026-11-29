# TUR006 Android UI acceptance — NOT_RUN
Target: APK debug build, Android 16/API 36 emulator then real POCO X8 Pro Max; no physical LED commands.
1. Install on emulator, navigate Home, Effects, Studio, Automation, Settings; check no crashes or obscured content.
2. Select category + status and compare counts against 40/30/2/8. Select Fire, manually advance and go back; select SOS/Morse and deferred entries, ensure no animation or physical action.
3. Enter independent HEX values; invalid HEX cannot apply. Set 0–20% using explicit Apply, check separate colors, clear preview and solid utility. Test rotation and process restart: manual state may reset by design.
4. Change TR/EN, all 3 themes, terminate/relaunch; language/theme persist. Technical diagnostic enum tokens intentionally remain unchanged. Inspect contrast, 200% font scale, small display, landscape, TalkBack order and semantics, touch targets, nav label clipping; adjust before claiming accessibility acceptance.
5. Physical test button always disabled on every tab. Diagnostic status remains unverified even if service is present. Actual permission request only on target candidate + denied. On device, test revocation, Binder death, refresh and lifecycle without sending lighting writes.
6. Record device, firmware, build SHA, APK SHA, test logs and screenshots; PASS only after observed behavior. Physical write, timing, restore and independent ring tests remain blocked/not run. No fast flash, no system settings changes.
