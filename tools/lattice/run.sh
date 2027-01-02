#!/bin/sh
# PROJECT BASTION II: the offline studio. It never starts the game.
#   run.sh parts [names]      models of the buildings (python, one small java program)
#   run.sh pack               all models into one sheet for the studio
#   run.sh still DIR SPEC     pictures       run.sh film OUT.mp4 RATE SPEC     a film       run.sh eval CODE
set -e
cd "$(dirname "$0")/../.."
S=build/lattice/studio
[ -x $S ] && [ ! tools/lattice/studio.swift -nt $S ] || { mkdir -p build/lattice; swiftc -O -o $S tools/lattice/studio.swift; }
case "$1" in
  parts) shift; sh tools/bastion/run.sh classes; exec python3 -B -W ignore tools/lattice/parts.py "$@" ;;
  pack) exec python3 -B tools/lattice/pack.py ;;
  *) exec $S tools/lattice/web:build/lattice/web studio.html "$@" ;;
esac
