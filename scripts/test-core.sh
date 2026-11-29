#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
out=$(mktemp -d); trap 'rm -rf "$out"' EXIT
kotlinc core/hardware/src/main/kotlin/com/embasic/rgbstudio/hardware/Hardware.kt core/hardware/src/test/kotlin/com/embasic/rgbstudio/hardware/ContractTest.kt -include-runtime -d "$out/tests.jar"
java -jar "$out/tests.jar"
