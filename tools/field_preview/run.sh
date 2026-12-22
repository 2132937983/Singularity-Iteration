#!/bin/sh
# Compiles the field classes of the mod (no Minecraft class among them) and serves the preview on 127.0.0.1:8975.
# Usage: tools/field_preview/run.sh [folder for pictures]
cd "$(dirname "$0")/../.." || exit 1
OUT="${TMPDIR:-/tmp}/field_preview_classes"
JOML=$(find "$HOME/.gradle/caches" -name 'joml-1.10.5.jar' | head -1)
GSON=$(find "$HOME/.gradle/caches" -name 'gson-2.10.1.jar' | head -1)
mkdir -p "$OUT"
javac -nowarn -proc:none -implicit:class -d "$OUT" -cp "$JOML:$GSON" -sourcepath src/main/java:tools/field_preview/src tools/field_preview/src/fieldpreview/*.java || exit 1
exec java -Xmx512m -cp "$OUT:$JOML:$GSON" fieldpreview.Preview . "${1:-${TMPDIR:-/tmp}/field_preview}"
