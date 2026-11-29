#!/usr/bin/env bash
# Download only the official pinned distribution; never use an unchecked archive.
set -euo pipefail
umask 077
version=8.13
expected=20f1b1176237254a6fc204d8434196fa11a4cfb387567519c61556e8710aed78
base=$(mktemp -d "${RUNNER_TEMP:-${TMPDIR:-/tmp}}/ers-gradle.XXXXXXXX")
trap 'rm -rf -- "$base"' EXIT
archive="$base/gradle-${version}-bin.zip"
curl --fail --show-error --silent --location --proto '=https' --proto-redir '=https' --connect-timeout 15 --max-time 180 --output "$archive" "https://services.gradle.org/distributions/gradle-${version}-bin.zip"
printf '%s  %s\n' "$expected" "$archive" | sha256sum --check --strict >&2
unzip -q "$archive" -d "$base"
test -x "$base/gradle-${version}/bin/gradle"
# Caller owns the temporary directory after success.
trap - EXIT
printf '%s\n' "$base/gradle-${version}/bin"
