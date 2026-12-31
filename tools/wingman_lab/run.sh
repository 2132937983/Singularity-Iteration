#!/bin/sh
# Compiles the mind of the Wingmen (no Minecraft class among it) with the laboratory and runs it.
# Usage: tools/wingman_lab/run.sh [run [scene ...] [--seeds n] | squads n | trace scene new|base|old seed file | export file.html | serve]
cd "$(dirname "$0")/../.." || exit 1
OUT="${TMPDIR:-/tmp}/wingman_lab_classes"
mkdir -p "$OUT"
javac -encoding UTF-8 -nowarn -proc:none -d "$OUT" src/main/java/com/miophas/singularity_iteration/common/armory/mind/*.java tools/wingman_lab/java/lab/*.java || exit 1
exec java -Xmx512m -cp "$OUT" lab.Lab "$@"
