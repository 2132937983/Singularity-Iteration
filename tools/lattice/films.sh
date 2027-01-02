#!/bin/sh
# PROJECT BASTION II: all films again, one after the other.  films.sh [name ...]   RATE=30 W=1920 H=1080
# A film of a minute takes about five minutes. It waits while less than 40 % of the memory is free.
cd "$(dirname "$0")/../.."; O=build/lattice/show; mkdir -p $O
[ $# -gt 0 ] || set -- flag tour_chamber tour_deep tour_sky tour_wafer survey sight rewrite lock roll build quantum quantum_fast nano eclipse angles_quantum angles_nano angles_eclipse
for n in "$@"; do
  while [ "$(memory_pressure | sed -n 's/.*percentage: \([0-9]*\)%.*/\1/p')" -lt 40 ]; do sleep 5; done
  python3 -B - "$n" "${RATE:-30}" "${W:-1920}" "${H:-1080}" > $O/$n.json <<'P'
import json,sys
n,r,w,h=sys.argv[1],int(sys.argv[2]),int(sys.argv[3]),int(sys.argv[4])
LONG=dict(flag=54.9,tour_chamber=15,tour_deep=16,tour_sky=16,tour_wafer=15,survey=11,sight=15,rewrite=12,lock=9.5,roll=11,build=12.5,quantum=7.4,nano=6.6,eclipse=6.2)
f=n.split('_')[-1] if n.startswith('angles_') else 'quantum' if n=='quantum_fast' else n
o=dict(film=f,w=w,h=h,to=LONG[f],bits=10)
if n=='quantum_fast': o.update(fast=1,to=3.0)
if n.startswith('angles_'): o['grid']=[['front','正面'],['side','侧面'],['game','游戏视角'],['eye','第一人称']]; o['bare']=1
print(json.dumps(o))
P
  sh tools/lattice/run.sh film $O/$n.mp4 ${RATE:-30} $O/$n.json || echo "FAILED $n"
done
