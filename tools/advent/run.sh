#!/bin/sh
# 0.1.11.463: builds the choreography of the mod with the lab and opens it at http://127.0.0.1:8463/ . It never starts the game.
# run.sh            the lab        run.sh classes     only compile        run.sh frames NAME "QUERY"    one call into build/advent/NAME
# run.sh bench      what one picture costs the processor
set -e
cd "$(dirname "$0")/../.."
CACHE="${GRADLE_USER_HOME:-$HOME/.gradle}/caches"
JOML=$(find "$CACHE" -name 'joml-1.*.jar' ! -name '*sources*' | head -1)
GSON=$(find "$CACHE" -name 'gson-2.1*.jar' ! -name '*sources*' | sort | tail -1)
OUT=build/advent/classes
mkdir -p "$OUT"
javac -nowarn -d "$OUT" -cp "$JOML:$GSON" src/main/java/com/miophas/singularity_iteration/common/advent/*.java src/main/java/com/miophas/singularity_iteration/common/advent/hand/*.java tools/advent/src/*.java
[ "$1" = classes ] && exit 0
if [ "$1" = bench ]; then exec java -Xmx512m -cp "$OUT:$JOML:$GSON" Bench; fi
# the light of the weapons is drawn by the classes of the mod, when they have been compiled (./gradlew compileJava)
GAME=build/moddev/artifacts/neoforge-21.1.218-merged.jar
LIBS=build/moddev/dataCheckLegacyClasspath.txt
if [ -f "$GAME" ] && [ -f "$LIBS" ] && [ -d build/classes/java/main ]; then
  FX="build/classes/java/main:build/classes/java/core:$GAME:$(tr '\n' ':' < "$LIBS")"
  mkdir -p build/advent/fx
  if javac -proc:none -nowarn -d build/advent/fx -cp "$FX$GSON" tools/advent/fx/*.java; then FX=":build/advent/fx:$FX"; else FX=; fi
fi
[ -f build/advent/data/suits.js ] || python3 -B tools/advent/export.py
if [ "$1" = frames ]; then shift; exec java -cp "$OUT:$JOML:$GSON$FX" Lab "$@"; fi
exec java -Xmx512m -cp "$OUT:$JOML:$GSON$FX" Lab
