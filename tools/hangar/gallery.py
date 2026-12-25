# SPDX-License-Identifier: Apache-2.0
"""Pictures of the Armory and the display pod from the shipped models, with what their renderers add: keys, arms, iris, light and
the suit. No game. The hall at work: timeline.py.

python tools/hangar/gallery.py armory|pod [--night] [--out DIR]
"""
from __future__ import annotations
import argparse
import math
from pathlib import Path

import numpy as np

import shape
from scene import Scene, move, rot_y

PX = 1 / 16
KEY_X, KEY_STEP, KEY_Z, KEY_LONG, TOP = 3.5, 1.6, 1.35, 4.2, 14.45      # as ArmoryRenderer


def rot_x(radians):
    m = np.eye(4)
    m[:3, :3] = shape.rotation('x', math.degrees(radians))
    return m


def scale(k):
    return np.diag([k, k, k, 1.0])


def arm_pose(w, t, side):
    """ArmoryTableRules.armPose."""
    e = w * w * (3 - 2 * w)
    wob = e * math.sin(t * .45 + side * 1.7)
    return side * (.5 * e + .1 * e * math.sin(t * .27 + side)), -.25 * e + .05 * wob, -2.6 + e + .14 * wob


def ghost(s, tier, core, m, colour=(.30, .88, 1.0), alpha=.09):
    """The suit as light, as the hologram draws it."""
    held = s.batches
    s.batches = {}
    s.suit(tier, m, core)
    made, s.batches = s.batches, held
    for parts in made.values():
        for p in parts:
            p = p.copy()
            shade = .35 + .65 * np.clip(np.abs(p[:, 5:6]) * .7 + p[:, 4:5] * .5, 0, 1)
            p[:, 3:6], p[:, 8], p[:, 9] = np.array(colour) * shade, alpha, 4
            s.put('#light', p)


def iris(s, top, size=1.0):
    """The shut iris as ArmoryRenderer.irisAt draws it: six triangles round the middle."""
    r, rows = .34, []
    for i in range(6):
        for a in (None, i, i + 1):
            x, z = (0, 0) if a is None else (math.cos(a * math.pi / 3) * r, math.sin(a * math.pi / 3) * r)
            rows.append([x * size, top + .003, z * size, 0, 1, 0, .5 + x / (2 * r), .5 + z / (2 * r), 0, 0])
    s.put('src/main/resources/assets/mio_icif/textures/block/armory/hall/iris.png', rows)


def armory(s, keys, on=True, work=0.0, t=0.0, suit=None, slot=None, lift=1.0):
    s.model('block/producer/block_armory' + ('_on' if on else ''), move(-.5, 0, -.5))
    iris(s, TOP * PX, .82)
    for i, top in enumerate(keys):
        s.model('block/producer/armory/key', move((KEY_X + i * KEY_STEP + .5 - 8) * PX - .5, (top - KEY_LONG) * PX, (KEY_Z - 8) * PX - .5))
    for side in (-1, 1):
        yaw, pitch, elbow = arm_pose(work, t, side)
        m = move((2 if side < 0 else 14) * PX - .5, 17.2 * PX, 14.1 * PX - .5) @ rot_y(-math.degrees(yaw)) @ rot_x(pitch)
        s.model('block/producer/armory/arm_upper', m @ move(-.5, 0, -.5))
        m = m @ move(0, .5, 0) @ rot_x(elbow)
        s.model('block/producer/armory/arm_fore', m @ move(-.5, 0, -.5))
        s.model('block/producer/armory/arm_tool', m @ move(0, .3, 0) @ move(-.5, 0, -.5))
    if suit:
        ghost(s, *suit, move(0, TOP * PX + .01, 0) @ rot_y(20) @ scale(.42 / .9375))
    if slot:
        quad = []
        for k in range(12):
            u0, u1 = abs(k - 6) / 6, abs(k - 5) / 6
            a0, a1 = (max(0, .9 - 2.2 * abs(u - .5)) for u in (u0, u1))
            x0, x1 = (3.2 + .8 * k - 8) * PX, (4 + .8 * k - 8) * PX
            for x, z, a in ((x0, .75, a0), (x0, 1.95, a0), (x1, 1.95, a1), (x1, .75, a1)):
                quad += [x, 14.53 * PX, (z - 8) * PX, *slot, a]
        s.light(quad)


def pod(s, suit=None, physical=True, charge=1.0, colour=(.62, .86, 1.0), yaw=0):
    s.model('block/producer/block_armor_showcase', move(-.5, 0, -.5))
    s.model('block/producer/block_armor_showcase_upper', move(-.5, 1, -.5))
    iris(s, 2.002)
    y, quads = 9 * PX, []
    if suit:
        m = move(0, y, 0) @ rot_y(yaw) @ scale(.56 / .9375)
        s.suit(suit[0], m, suit[1]) if physical else ghost(s, *suit, m, colour)
    for k in range(24):
        a, b = k * math.pi / 12, (k + 1) * math.pi / 12
        for ang, r, al in ((a, .315, .55), (b, .315, .55), (b, .335, 0), (a, .335, 0)):
            quads += [math.cos(ang) * r, y + .004, math.sin(ang) * r, *colour, al if suit else al / 2]
        if not physical:
            for ang, h, al in ((a, 0, .09), (b, 0, .09), (b, .9, 0), (a, .9, 0)):
                quads += [math.cos(ang) * .33, y + h, math.sin(ang) * .33, *colour, al]
    if suit:
        x0, x1, z = 2.05 * PX, (2.05 - 4.1 * charge) * PX, -7.33 * PX
        for x, h in ((x0, 4.05), (x1, 4.05), (x1, 4.95), (x0, 4.95)):
            quads += [x, h * PX, z, *colour, .85]
    s.light(quads)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('what', choices=('armory', 'pod'))
    ap.add_argument('--night', action='store_true')
    ap.add_argument('--out', type=Path)
    a = ap.parse_args()
    s, shots, night = Scene(), [], int(a.night)
    s.ground(0.0, size=4)

    def shot(label, eye, at, build, fov=45, **k):
        s.shot = len(shots)
        build()
        shots.append({'eye': eye, 'at': at, 'fov': fov, 'label': label, 'night': night, **k})

    if a.what == 'armory':
        ready, mixed = [17.4] * 6, [17.4, 16.6, 19.0, 14.9, 16.2, 14.9]
        shot('正面·就绪', [0, 1.5, -2.6], [0, .75, 0], lambda: armory(s, ready))
        shot('正面·混合：在位/充能中/出击/空', [.9, 1.9, -1.9], [0, .8, 0], lambda: armory(s, mixed, slot=(.8, .93, 1)))
        shot('背面', [-.8, 1.6, 2.4], [0, .7, 0], lambda: armory(s, ready))
        shot('侧面', [2.6, 1.3, 0], [0, .75, 0], lambda: armory(s, ready))
        shot('俯视', [0, 3.4, -.01], [0, .5, 0], lambda: armory(s, mixed))
        shot('断电', [-1.5, 1.8, -1.9], [0, .7, 0], lambda: armory(s, mixed, on=False))
        shot('待机投影', [1.4, 1.9, -2.1], [0, 1.1, 0], lambda: armory(s, mixed, suit=('quantum', None)))
        shot('维护中', [-1.4, 2.0, -2.1], [0, 1.1, 0], lambda: armory(s, mixed, work=1, t=6, suit=('advanced', 'propulsion'), slot=(.8, .93, 1)))
        shot('缺电', [.7, 1.7, -1.5], [0, .95, 0], lambda: armory(s, mixed, slot=(1, .36, .2)))
    else:
        eyes = ([.5, 1.9, -2.9], [2.4, 1.8, -1.9], [-.8, 1.6, 2.9])
        shot('实物·日蚀', eyes[0], [0, 1, 0], lambda: pod(s, ('advanced', 'propulsion')))
        shot('实物·白弧', eyes[1], [0, 1, 0], lambda: pod(s, ('quantum', None), charge=.4))
        shot('背面·墨脉', eyes[2], [0, 1, 0], lambda: pod(s, ('nano', None), colour=(.49, 1, .7)))
        shot('全息', eyes[0], [0, 1, 0], lambda: pod(s, ('quantum', None), physical=False))
        shot('空舱', eyes[1], [0, 1, 0], lambda: pod(s))
        shot('俯视', [0, 4.2, -.01], [0, 1, 0], lambda: pod(s, ('advanced', 'gravity')))
    s.draw(a.what + ('_night' if night else ''), shots, 3, (640, 560), a.out)


if __name__ == '__main__':
    main()
