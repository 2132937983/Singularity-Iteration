#!/bin/sh
# PROJECT FORGE / KINESIS: the offline workshop. It never starts the game.
# run.sh java CLASS args...   one of the small programs in tools/kinesis/src, with the pure classes of the mod
set -e
cd "$(dirname "$0")/../.."
CACHE="${GRADLE_USER_HOME:-$HOME/.gradle}/caches"
JOML=$(find "$CACHE/modules-2/files-2.1/org.joml" -name 'joml-1.*.jar' ! -name '*sources*' | head -1)
GSON=$(find "$CACHE/modules-2/files-2.1/com.google.code.gson" -name 'gson-2.1*.jar' ! -name '*sources*' | sort | tail -1)
OUT=build/kinesis/classes
M=src/main/java/com/miophas/singularity_iteration/common
SRC="$M/armament $M/kinesis $M/advent tools/kinesis/src"
mkdir -p "$OUT"
if [ ! -f "$OUT/.stamp" ] || [ -n "$(find $SRC -name '*.java' -newer "$OUT/.stamp" | head -1)" ]; then
  javac -nowarn -d "$OUT" -cp "$JOML:$GSON" $(find $SRC -name '*.java' ! -path '*/web/*')
  touch "$OUT/.stamp"
fi
case "$1" in
  java) shift; exec java -Xmx2g -cp "$OUT:$JOML:$GSON" "$@" ;;
  classes) ;;
  web)                                                                             # the same classes for a browser: build/kinesis/lab.html
    T="$HOME/.cache/si-armament"; G="$T/teavm-cli-0.14.1-all.jar"; W=build/kinesis/web
    [ -f "$G" ] || { echo "missing $G (TeaVM 0.14.1, org.teavm:teavm-cli, all)"; exit 1; }
    mkdir -p "$W/joml" "$W/cls"
    [ -f "$W/joml/.done" ] || { java -cp "$G" tools/kinesis/web/Patch.java "$JOML" "$W/joml"; touch "$W/joml/.done"; }
    javac -nowarn -d "$W/cls" -cp "$G:$JOML" $(find $M/armament $M/kinesis -name '*.java') tools/kinesis/src/Act.java tools/kinesis/src/Roam.java tools/kinesis/web/Lab.java
    java -Xmx1g -cp "tools/kinesis/web/sup:$G:$T/commons-cli-1.9.0.jar" org.teavm.cli.TeaVMRunner -p "$W/cls" -p "$W/joml" -p "$JOML" -p "$G" -t js -d "$W/out" -O2 -m Lab
    python3 -B tools/kinesis/web/page.py ;;
esac
