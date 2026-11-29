#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
out=$(mktemp -d); trap 'rm -rf "$out"' EXIT
kotlinc core/hardware/src/main/kotlin/com/embasic/rgbstudio/hardware/*.kt core/animation/src/main/kotlin/com/embasic/rgbstudio/animation/*.kt core/animation/src/test/kotlin/com/embasic/rgbstudio/animation/CatalogTest.kt -include-runtime -d "$out/tests.jar"
java -jar "$out/tests.jar"
