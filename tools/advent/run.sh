#!/bin/sh
# 0.1.11.463: builds the choreography of the mod with the lab and opens it at http://127.0.0.1:8463/ . It never starts the game.
# run.sh            the lab        run.sh classes     only compile        run.sh frames NAME "QUERY"    one call into build/advent/NAME
set -e
cd "$(dirname "$0")/../.."
CACHE="${GRADLE_USER_HOME:-$HOME/.gradle}/caches"
JOML=$(find "$CACHE" -name 'joml-1.*.jar' ! -name '*sources*' | head -1)
GSON=$(find "$CACHE" -name 'gson-2.1*.jar' ! -name '*sources*' | sort | tail -1)
OUT=build/advent/classes
mkdir -p "$OUT"
javac -nowarn -d "$OUT" -cp "$JOML:$GSON" src/main/java/com/miophas/singularity_iteration/common/advent/*.java src/main/java/com/miophas/singularity_iteration/common/advent/hand/*.java tools/advent/src/*.java
[ "$1" = classes ] && exit 0
[ -f build/advent/data/suits.js ] || python3 -B tools/advent/export.py
if [ "$1" = frames ]; then shift; exec java -cp "$OUT:$JOML:$GSON" Lab "$@"; fi
exec java -Xmx512m -cp "$OUT:$JOML:$GSON" Lab
