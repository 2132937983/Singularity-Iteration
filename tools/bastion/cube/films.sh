#!/bin/sh
# PROJECT BASTION IV: the scenes as films, with the solver, the shapes and the times of the mod. No game is started.
# films.sh [name ...]   FPS=24 WIDE=1280   Pictures that are there already are kept: remove build/bastion/film/<name> to draw it again.
cd "$(dirname "$0")/../../.."; export PATH=$HOME/Library/Java/JavaVirtualMachines/temurin-21.jdk/Contents/Home/bin:$PATH
[ $# -gt 0 ] || set -- doors racks vault bay hide dock lift camp
F=${FPS:-24}
for n in "$@"; do
  while [ "$(memory_pressure | sed -n 's/.*percentage: \([0-9]*\)%.*/\1/p')" -lt 40 ]; do sleep 5; done
  JAVA_TOOL_OPTIONS="-Dfps=$F -Dwide=${WIDE:-1280}" HEAP=${HEAP:-2500m} sh tools/bastion/run.sh java Yard $n 2>&1 | grep -v "faces of cubes\|^Note\|^Picked up" | tail -5
  swift tools/bastion/cube/join.swift build/bastion/film/$n.mp4 $F ${BITS:-6000000} build/bastion/film/$n 2>/dev/null
done
