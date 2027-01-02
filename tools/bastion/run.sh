#!/bin/sh
# PROJECT BASTION: the offline workshop for buildings. It never starts the game.
# run.sh java CLASS args...   one of the small programs in tools/bastion/src, with the pure classes of the mod
set -e
cd "$(dirname "$0")/../.."
CACHE="${GRADLE_USER_HOME:-$HOME/.gradle}/caches"
JOML=$(find "$CACHE/modules-2/files-2.1/org.joml" -name 'joml-1.*.jar' ! -name '*sources*' | head -1)
GSON=$(find "$CACHE/modules-2/files-2.1/com.google.code.gson" -name 'gson-2.1*.jar' ! -name '*sources*' | sort | tail -1)
# what the classes of the energy engine name (GridShow); the game is not among it
MORE=$(for a in org.jetbrains/annotations com.mojang/logging org.slf4j/slf4j-api; do find "$CACHE/modules-2/files-2.1/$a" -name '*.jar' ! -name '*sources*' | sort | tail -1; done | tr '\n' ':')
MC=build/moddev/artifacts/neoforge-21.1.218-client-extra-aka-minecraft-resources.jar
OUT=build/bastion/classes
M=src/main/java/com/miophas/singularity_iteration/common
SRC="$M/armament $M/kinesis $M/advent tools/bastion/src"
[ -d "$M/bastion" ] && SRC="$SRC $M/bastion/plan $M/bastion/build $M/bastion/view $M/bastion/cube"      # not block/: that needs the game
mkdir -p "$OUT"
if [ ! -f "$OUT/.stamp" ] || [ -n "$(find $SRC -name '*.java' -newer "$OUT/.stamp" | head -1)" ]; then
  javac -nowarn -implicit:class -sourcepath src/main/java -d "$OUT" -cp "$JOML:$GSON:$MORE" $(find $SRC -name '*.java')
  touch "$OUT/.stamp"
fi
case "$1" in
  java) shift; exec java -Xmx${HEAP:-3g} -XX:+UseParallelGC -Djava.util.concurrent.ForkJoinPool.common.parallelism=${PAR:-7} -Dmc="$MC" -cp "$OUT:$JOML:$GSON:$MORE" "$@" ;;
  classes) ;;
esac
