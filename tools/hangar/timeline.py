# SPDX-License-Identifier: Apache-2.0
"""Pictures of the full-size hall at work: the motion and the light come from the classes of the game (Motion.java), the shapes
from the shipped models, the suits are the real ones. No game.

python tools/hangar/timeline.py SCENE TICK... [--eye X Y Z] [--at X Y Z] [--night] [--columns N] [--out DIR]
"""
from __future__ import annotations
import argparse
import json
import subprocess
import tempfile
from pathlib import Path

import numpy as np

import hall
from scene import ROOT, Scene, move, rot_y

JAVA = 'src/main/java/com/miophas/singularity_iteration/common/'
SUITS = [('nano', None), ('quantum', None), ('advanced', 'propulsion'), ('advanced', 'gravity'), ('quantum', 'solar'), ('nano', None)]
PIECES = ['boots', 'leggings', 'chestplate', 'helmet']


def frames(scene, ticks):
    with tempfile.TemporaryDirectory() as out:
        subprocess.run(['javac', '-encoding', 'UTF-8', '-proc:none', '-d', out, *(str(ROOT / (JAVA + p)) for p in (
            'armory/HangarHall.java', 'armory/HangarMotion.java', 'armory/HangarPassage.java', 'client/armory/HangarLight.java')),
            str(ROOT / 'tools/hangar/Motion.java')], check=True)
        return json.loads(subprocess.run(['java', '-cp', out, 'Motion', scene, *map(str, ticks)], check=True, capture_output=True, text=True).stdout)


def climb():
    """WingmanBearing.CLIMB (degrees; its climb straight up): upright, the arms along the body, the legs together."""
    import preview
    turn = lambda x, y, z: tuple(np.radians((x, y, z)))
    preview.POSES['climb'] = ((0, 0, 0), turn(0, 0, 0), turn(24, 0, 8), turn(24, 0, -9), turn(14, 0, 1), turn(4, 0, -2))
    preview.BODY_DEGREES['climb'] = (-7, 0)


def fill(s, f, scene, suits=True, moving=True):
    """Puts one moment into the scene."""
    lit = [i + 1 for i, h in enumerate(f['heads']) if h['power']]
    for n in lit:
        x, z, facing, slant = hall.BAYS[n - 1]
        s.model('block/producer/armory/hall/crown_light' + ('_slant' if slant else ''), move(x, 3, z) @ rot_y(hall.TURNS[facing]) @ move(-.5, 0, -.5), light=1.0)
    for i, h in enumerate(f['heads']):
        s.heads(i + 1, h['left'], h['right'], h['glow'], colours=(h['l'], h['r']))
        if not suits:
            continue
        if scene == 'wear' and i == 2:
            for k, piece in enumerate(PIECES):
                age = f['t'] - (4 + 8 * k) - 10                      # as ArmoryPieceEntity.hatchPosition: off the suit and level out
                if age <= 0:
                    u = max(0.0, 1 + age / 10) ** 2
                    s.suit(SUITS[i][0], s.bay(3) @ move(0, (hall.SUIT_Y + h['lift']) / 16, (hall.SUIT_Z - 8) / 16 - u * (1.1 - 5 / 16)), SUITS[i][1], only=[piece])
        elif h['any']:
            s.stand(i + 1, *SUITS[i], lift=h['lift'])
    for m in f['men']:
        x, y, z = m['at']
        _, _, facing, slant = hall.BAYS[m['bay']]
        yaw = hall.TURNS[facing] + (45 if slant else 0)
        yaw = (yaw + 180) % 360 - 180
        s.suit(SUITS[m['bay']][0], move(x, y, z) @ rot_y(yaw * (1 - m['turned'])), SUITS[m['bay']][1], pose='idle' if y < 1.4 else 'climb')
    s.light(f['light'])


def lamps(f):
    """The blocks that give light: the pad (13) and the crowns (14) of a hall that has power; the bare pad 4."""
    lit = [i for i, h in enumerate(f['heads']) if h['power']]
    return [[0, .5, 0, 13 if lit else 4]] + [[hall.BAYS[i][0], 3.5, hall.BAYS[i][1], 14] for i in lit]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('scene')
    ap.add_argument('ticks', type=float, nargs='+')
    ap.add_argument('--eye', type=float, nargs=3, default=(0.4, 2.7, -3.6))
    ap.add_argument('--at', type=float, nargs=3, default=(0, 2.4, 2.5))
    ap.add_argument('--fov', type=float, default=70)
    ap.add_argument('--night', action='store_true')
    ap.add_argument('--columns', type=int, default=3)
    ap.add_argument('--cell', type=int, nargs=2, default=(640, 420))
    ap.add_argument('--name')
    ap.add_argument('--out', type=Path)
    ap.add_argument('--no-suits', action='store_true')
    a = ap.parse_args()
    s, shots = Scene(), []
    climb()
    s.ground(0.0)
    s.hall()
    for i, f in enumerate(frames(a.scene, a.ticks)):
        s.shot = i
        fill(s, f, a.scene, not a.no_suits)
        shots.append({'eye': list(a.eye), 'at': list(a.at), 'fov': a.fov, 'night': int(a.night), 'lamps': lamps(f),
                      'label': f"{a.scene}  t={f['t']:g}  " + ' '.join(h['work'] for h in f['heads'])})
    s.draw(a.name or a.scene, shots, a.columns, tuple(a.cell), a.out)


if __name__ == '__main__':
    main()
