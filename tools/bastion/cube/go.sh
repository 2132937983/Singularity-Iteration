#!/bin/sh
# go.sh SCENE PICTURE...   draws a scene of Scenes.java and puts its pictures into the scratch folder $T
export PATH=$HOME/Library/Java/JavaVirtualMachines/temurin-21.jdk/Contents/Home/bin:$PATH
n=$1; shift
HEAP=${HEAP:-1500m} sh tools/bastion/run.sh java Yard $n 2>&1 | grep -v 'faces of cubes\|^Note' | tail -20
for p in "$@"; do sh tools/bastion/cube/look.sh $T/$p.png $p; done
