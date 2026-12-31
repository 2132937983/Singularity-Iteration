"""Asks the game's own motion classes (common/client/machine/rig) where the parts of a machine are: see RigLab.java."""
import functools
import glob
import json
import os
import subprocess

import assets as A

HERE = os.path.dirname(os.path.abspath(__file__))
SRC = os.path.join(A.ROOT, 'src/main/java/com/miophas/singularity_iteration/common/client/machine/rig')
OUT = os.path.join(A.ROOT, 'build/forge/classes')
_lab = None


def gson():
    found = sorted(glob.glob(os.path.expanduser('~/.gradle/caches/**/gson-2.1*.jar'), recursive=True))
    assert found, 'run gradle compileJava once: the gson library is missing'
    return found[-1]


def lab():
    global _lab
    if _lab is None or _lab.poll() is not None:
        src = sorted(glob.glob(SRC + '/*.java')) + [os.path.join(HERE, 'RigLab.java')]
        mark = os.path.join(OUT, 'RigLab.class')
        if not os.path.exists(mark) or os.path.getmtime(mark) < max(map(os.path.getmtime, src)):
            os.makedirs(OUT, exist_ok=True)
            subprocess.run(['javac', '-nowarn', '-cp', gson(), '-d', OUT, *src], check=True)
        _lab = subprocess.Popen(['java', '-Xmx256m', '-XX:TieredStopAtLevel=1', '-cp', gson() + os.pathsep + OUT, 'RigLab'], stdin=subprocess.PIPE, stdout=subprocess.PIPE, text=True)
    return _lab


def ask(job):
    p = lab()
    p.stdin.write(json.dumps(job) + '\n')
    p.stdin.flush()
    line = p.stdout.readline()
    assert line, 'the motion lab ended'
    return json.loads(line)


def slim(rig):
    """The rig without its pictures: the motion does not need them."""
    return {**rig, 'parts': [{**{k: v for k, v in p.items() if k != 'elements'}, 'elements': []} for p in rig.get('parts', [])]}


@functools.lru_cache(None)
def _still(rig, running): return ask({'rig': json.loads(rig), 'still': running})[0]


def still(rig, running): return _still(json.dumps(slim(rig)), running)


def play(rig, script, times, id=1, **more):
    """script: [(seconds, {'run': True, 'load': 1, ...}), ...]"""
    return ask({'rig': slim(rig), 'id': id, 'script': [[t, s] for t, s in script], 'times': list(times), **more})
