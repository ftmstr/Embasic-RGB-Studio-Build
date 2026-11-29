# EMBASIC RGB Studio

Android RGB lighting design studio targeting POCO X8 Pro Max. Development version **0.10.0-dev**, not a released app. Physical LED transport is disabled; no verified APK or device support yet.

## Features / Özellikler
- 40 candidate effect IDs: 30 manual static palettes, 2 symbolic signals (SOS/Morse), 8 deferred. Separate Solid RGB utility.
- Independent two-ring static previews, TR/EN, AMOLED/dark/light Material 3 interface.
- Non-executable bounded `.ers` storyboard editor; four synthetic event models. No autoplay or real event listeners.
- Read-only Shizuku diagnostics with explicit authorization; no root, spoofing or permission bypass.

Fiziksel LED kontrolü henüz doğrulanmamıştır. Android derleme ve gerçek cihaz kabulü bekleniyor. Bu proje fiziksel LED'leri çalıştıran bir yayın sürümü değildir.

## Build and test
Trusted host: JDK 17, Android SDK 36 and build-tools 36.0.0, verified Gradle 8.13. See `docs/TUR012_HOST_HANDOFF.md`. From a fresh clone, run `bash scripts/diagnostic-build.sh <exact-HEAD>` according to that document. CI is diagnostic-only. JVM regression: `bash scripts/test-audit.sh`. No build or release success implied.

## License
Original project code: GNU General Public License version 3 only (SPDX: GPL-3.0-only). See `LICENSE` and `THIRD_PARTY_NOTICES.md`. Third-party works retain their respective licenses; resolved dependency and APK distribution review remains pending. No warranty. See `SECURITY.md` for restrictions and responsible reporting.

## Status
Public source transfer is pending privacy review of historical archive metadata. No release tag, signed release APK or physical acceptance. Previous development evidence remains in the canonical local Git history. Do not publish private archive identifiers or signing material.
