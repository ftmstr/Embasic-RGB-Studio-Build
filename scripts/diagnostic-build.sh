#!/usr/bin/env bash
# Explicit, owner-operated diagnostic build. No publishing, signing keys or hardware.
set -euo pipefail
umask 077
cd "$(dirname "$0")/.."
usage() { echo 'Usage: bash scripts/diagnostic-build.sh --check|--build EXACT_HEAD' >&2; exit 64; }
[[ $# == 2 ]] || usage
mode=$1; expected=$2
[[ "$mode" == --check || "$mode" == --build ]] || usage
[[ "$expected" =~ ^[0-9a-f]{40}$ ]] || usage
actual=$(git rev-parse HEAD)
[[ "$actual" == "$expected" ]] || { echo 'BLOCKED: exact HEAD mismatch' >&2; exit 65; }
[[ -z "$(git status --porcelain --untracked-files=all)" ]] || { echo 'BLOCKED: checkout is not clean' >&2; exit 66; }
evidence=$(mktemp -d "${TMPDIR:-/tmp}/ers-diagnostic.XXXXXXXX")
printf 'Evidence directory: %s\n' "$evidence"
printf '%s\n' "$actual" > "$evidence/HEAD.txt"
blocked=0
check() { if "$@"; then return 0; else blocked=1; return 0; fi; }
java17() {
  [[ -n "${JAVA_HOME:-}" && -x "$JAVA_HOME/bin/java" && -x "$JAVA_HOME/bin/javac" ]] || { echo 'BLOCKED: set JAVA_HOME to an installed JDK17'; return 1; }
  local version
  version=$("$JAVA_HOME/bin/java" -version 2>&1) || return 1
  grep -Eq 'version "17([.\"]|$)' <<< "$version" || { echo 'BLOCKED: JAVA_HOME is not JDK17'; return 1; }
  echo 'PASS: JDK17 version check'; printf '%s\n' "$version"
}
sdk_check() {
  [[ -n "${ANDROID_HOME:-}" ]] || { echo 'BLOCKED: ANDROID_HOME unset'; return 1; }
  [[ -f "$ANDROID_HOME/platforms/android-36/android.jar" && -x "$ANDROID_HOME/build-tools/36.0.0/apksigner" && -x "$ANDROID_HOME/build-tools/36.0.0/aapt2" ]] || { echo 'BLOCKED: SDK36/Build Tools 36.0.0 incomplete'; return 1; }
  echo 'PASS: SDK required paths exist (not authenticity proof)'
}
{ check java17; check sdk_check; for command in curl sha256sum unzip; do if command -v "$command" >/dev/null; then echo "PASS: $command present"; else echo "BLOCKED: $command missing"; blocked=1; fi; done; } > "$evidence/toolchain.txt"
cat "$evidence/toolchain.txt"
if (( blocked )); then echo 'BLOCKED: toolchain prerequisites'; exit 67; fi
if [[ "$mode" == --check ]]; then echo 'CHECK_ONLY: no build or APK acceptance'; exit 0; fi
# New empty Gradle user home reduces accidental use of stale or unreviewed user caches/init scripts.
export GRADLE_USER_HOME="$evidence/gradle-user-home"
export PATH="$JAVA_HOME/bin:$PATH"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
mkdir -p "$GRADLE_USER_HOME"
if gradle_bin=$(bash scripts/prepare-gradle.sh 2> "$evidence/bootstrap.log"); then :; else code=$?; printf '%s\n' "$code" > "$evidence/bootstrap.exit"; exit "$code"; fi
printf '0\n' > "$evidence/bootstrap.exit"
gradle="$gradle_bin/gradle"
"$gradle" --version > "$evidence/gradle-version.txt" 2>&1
grep -Eq '^Gradle 8\.13$' "$evidence/gradle-version.txt" || { echo 'BLOCKED: unexpected Gradle version' >&2; exit 68; }
# Build clean to avoid stale APK output; never request release or publication tasks.
if "$gradle" --no-daemon --console=plain :app:clean :core:hardware:contractTest :core:animation:engineTest :core:animation:signalTest :core:animation:catalogTest :core:animation:studioUiTest :core:animation:timelineTest :core:animation:automationTest :core:animation:auditTest :app:lintDebug :app:assembleDebug > "$evidence/build.log" 2>&1; then :; else code=$?; printf '%s\n' "$code" > "$evidence/build.exit"; exit "$code"; fi
printf '0\n' > "$evidence/build.exit"
[[ "$(git rev-parse HEAD)" == "$expected" && -z "$(git status --porcelain --untracked-files=all)" ]] || { echo 'BLOCKED: source changed during build'; exit 69; }
shopt -s nullglob
apks=(app/build/outputs/apk/debug/*.apk)
[[ ${#apks[@]} == 1 ]] || { echo 'BLOCKED: expected one diagnostic APK'; exit 70; }
"$ANDROID_HOME/build-tools/36.0.0/apksigner" verify --verbose --print-certs "${apks[0]}" > "$evidence/signature.txt" 2>&1
mkdir "$evidence/diagnostic-not-release"
cp -- "${apks[0]}" "$evidence/diagnostic-not-release/"
(cd "$evidence/diagnostic-not-release"; sha256sum -- *.apk > SHA256SUMS.txt)
printf 'DIAGNOSTIC_ONLY\n' > "$evidence/status.txt"
echo 'DIAGNOSTIC_ONLY: no device acceptance, distribution or physical control authorized'
