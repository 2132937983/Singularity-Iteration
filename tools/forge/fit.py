"""Do the moving parts stay in their machine? Every rig is played at full load through its whole period with the game's own motion
classes, and the corners of every part are looked at. usage: fit.py [name...]   exit code 1 when something sticks out"""
import sys

import numpy as np

import build
import goods
import motion

#: how far (pixels) a part may stand before its own face: taps, needles, plates. Nothing else may pass a face of the block.
PROUD = 0.9
SAMPLES = 60


def corners(b):
    p = np.array([[x, y, z] for x in (b.f[0], b.t[0]) for y in (b.f[1], b.t[1]) for z in (b.f[2], b.t[2])], float)
    if b.r:
        axis, angle, origin = b.r
        c, s, k = np.cos(np.radians(angle)), np.sin(np.radians(angle)), 'xyz'.index(axis)
        i, j = (k + 1) % 3, (k + 2) % 3
        q = p - origin
        p = q.copy()
        p[:, i], p[:, j] = c * q[:, i] - s * q[:, j], s * q[:, i] + c * q[:, j]
        p += origin
    if b.turn:
        c, s = np.cos(np.radians(b.turn)), np.sin(np.radians(b.turn))
        x, z = p[:, 0] - 8, p[:, 2] - 8
        p[:, 0], p[:, 2] = 8 + c * x + s * z, 8 - s * x + c * z
    return p


def beyond(p, side):
    """The farthest that the points stand out, each face with its own limit."""
    lim = {s: 0.011 for s in ('west', 'east', 'down', 'up', 'north', 'south')}
    if side == 'none':      # lights that lie on the faces
        lim = dict.fromkeys(lim, 0.1)
    lim[side] = PROUD
    lo, hi = p.min(0), p.max(0)
    out = {'west': -lo[0], 'east': hi[0] - 16, 'down': -lo[1], 'up': hi[1] - 16, 'north': -lo[2], 'south': hi[2] - 16}
    return [(s, round(float(v), 2)) for s, v in out.items() if v > lim[s]]


def main():
    want = sys.argv[1:]
    bad = n = 0
    for d in build.designs().values():
        if want and not any(w in d.id for w in want):
            continue
        found = {}
        for b, side in d.extra:
            for s, v in beyond(corners(b), side or 'north'):
                found[('fixed', s)] = max(v, found.get(('fixed', s), 0))
        rig = rig_of(d)
        if rig:
            whole = max(rig.get('period', 1), 1)
            start = 3 * max(rig['spin']['up'], 1)
            state = {'run': True, 'load': 1, 'level': 1, 'heat': 1, 'flow': 1, 'speed': 1, 'piece': {'form': 'lump', 'pixels': [0xFFFFFF]}, 'cells': [{'form': 'lump', 'pixels': [0xFFFFFF]}] * 9}
            for frame in motion.play(rig, [(0, {'run': False}), (.01, state)], [start + whole * i / SAMPLES for i in range(SAMPLES)]):
                for part, at in zip(d.parts, frame['parts']):
                    if at is None: continue
                    m = np.array(at[:12], float).reshape(3, 4)
                    for b in goods.whole() if part.goods and 'at' in part.goods else part.boxes:     # whatever shape the goods have
                        p = corners(b) / 16
                        for s, v in beyond((p @ m[:, :3].T + m[:, 3]) * 16, part.side):
                            found[(part.name, s)] = max(v, found.get((part.name, s), 0))
        n += 1
        for (name, s), v in found.items():
            bad += 1
            print(f'{d.id}: {name} stands {v} px out of {s}')
    print(f'{n} machines looked at, {bad} faults')
    return 1 if bad else 0


def rig_of(d):
    """The rig without pictures."""
    was = build.part_elements
    build.part_elements = lambda *a, **k: []
    try:
        return build.make_rig(d, None, set())
    finally:
        build.part_elements = was


if __name__ == '__main__':
    sys.exit(main())
