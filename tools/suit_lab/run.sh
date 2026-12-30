#!/bin/sh
# Compiles the rules of the suit (no Minecraft class among them) with the laboratory and runs it.
# Usage: tools/suit_lab/run.sh [check | serve]
cd "$(dirname "$0")/../.." || exit 1
OUT="${TMPDIR:-/tmp}/suit_lab_classes"
mkdir -p "$OUT" tools/suit_lab/results
python3 tools/suit_lab/facts.py > "$OUT/facts.tsv" || exit 1
javac -encoding UTF-8 -nowarn -proc:none -d "$OUT" src/main/java/com/miophas/singularity_iteration/common/suit/rule/*.java tools/suit_lab/java/lab/*.java || exit 1
exec java -Xmx512m -cp "$OUT" lab.SuitLab "$OUT/facts.tsv" "${1:-check}" tools/suit_lab/results/check.txt
