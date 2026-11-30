# Third-party research references
No external project source copied into this scaffold. Research only: DashDazz GPL-3.0-or-later; HaloLight GPL-3.0; Aura MIT; Shizuku Apache-2.0. See pinned refs in docs/HARDWARE.md. Android/Compose/Gradle dependencies declared but not resolved; SBOM and exact transitive license audit pending. No analytics or notification data collection adopted. Distribution license not yet chosen; no permission to publish implied.

TUR002: Shizuku-API (separate from Apache-2.0 Shizuku manager) MIT, copyright (c) 2021 RikkaW; source https://github.com/RikkaApps/Shizuku-API/tree/5ab1d6f844ca6d24fff691bdaa3bc44c308ce1ca ; API/provider 13.1.5 requested, not resolved or packaged. Preserve full MIT notice and audit resolved transitive dependencies before distributing APK. No upstream GPL or Aura code copied. Distribution license pending.

TUR003: PersistentRings README (ad7dcb5097f5841b185410b3e4208f21e68af1ae) consulted only; no code/assets copied, no license claim. Original animation module has no new external runtime dependency.

## TUR014 — owner license decision
The owner selected GNU GPL version 3. Original project code is offered under GPL-3.0-only; no later-version permission inferred. Prior statements of pending license choice are historical. Upstream research references are not incorporated code according to project records; independent provenance review is limited to the available history. Declared AndroidX/Compose, Kotlin and coroutine dependencies and build tooling require resolution and exact transitive license/SBOM review before APK distribution. Shizuku API/provider 13.1.5 requested, not resolved; reference notice reproduced below, verified at the pinned upstream source (not proof of resolved artifact contents).

### Shizuku-API reference notice (MIT)
MIT License

Copyright (c) 2021 RikkaW

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.

## TUR025 — Gradle Wrapper 8.13
The four generated Wrapper files (gradlew, gradlew.bat, gradle/wrapper/gradle-wrapper.jar and gradle-wrapper.properties) are distributed as build tooling, separate from original GPL-3.0-only application code. Gradle launch scripts retain their original Apache-2.0 copyright and license headers. The exact Gradle v8.13.0 upstream LICENSE is retained in licenses/GRADLE-LICENSE.txt (source https://github.com/gradle/gradle/blob/073314332697ba45c16c0a0ce1891fa6794179ff/LICENSE). The generated files are from the verified Gradle 8.13 distribution; three separate generated sets match byte-for-byte. The Wrapper JAR SHA-256 is 81a82aaea5abcc8ff68b3dfcb58b3c3c429378efd98e7433460610fecd7ae45f. A root NOTICE file was not found at that upstream tag; this is not a conclusion that all distribution obligations are satisfied. The complete third-party APK and build-tool license/NOTICE review remains pending. Historical dependency statements above are retained as historical records, not current resolution status.
