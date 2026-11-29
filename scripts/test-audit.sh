#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
out=$(mktemp -d); trap 'rm -rf "$out"' EXIT
kotlinc core/hardware/src/main/kotlin/com/embasic/rgbstudio/hardware/*.kt core/hardware/src/test/kotlin/com/embasic/rgbstudio/hardware/*.kt core/animation/src/main/kotlin/com/embasic/rgbstudio/animation/*.kt core/animation/src/test/kotlin/com/embasic/rgbstudio/animation/*.kt -include-runtime -d "$out/tests.jar"
for t in hardware.ContractTestKt animation.EngineTestKt animation.SignalTestKt animation.CatalogTestKt animation.StudioUiTestKt animation.TimelineTestKt animation.AutomationTestKt animation.AuditTestKt; do
  java -cp "$out/tests.jar" "com.embasic.rgbstudio.$t"
done
