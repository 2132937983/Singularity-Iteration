# SPDX-License-Identifier: Apache-2.0
"""Checks the hangar without the game: room between every suit and the machine, bounds of the models, faces that fight.

python tools/hangar/audit.py [--tree DIR]
"""
import argparse
import json
from pathlib import Path

import numpy as np

import hall
import scene
import shape

SUITS = [('nano', None), ('nano', 'solar1'), ('quantum', None), ('quantum', 'solar'), ('advanced', 'propulsion'), ('advanced', 'gravity'), ('advanced', 'solar'),
         ('nano', 'units'), ('quantum', 'units'), ('advanced', 'units')]


def suit_points(tier, core):
    """Points on every face of a standing suit, block pixels of its bay (origin: lowest cell, corner)."""
    import preview
    quads = np.concatenate([v.reshape(-1, 4, 8)[:, :, :3] for _, _, v in preview.suit(tier, 'idle', core)])
    k = [(a, b) for a in (0, .5, 1) for b in (0, .5, 1)]
    p = np.concatenate([quads[:, 0] * (1 - a) * (1 - b) + quads[:, 1] * (1 - a) * b + quads[:, 2] * a * b + quads[:, 3] * a * (1 - b) for a, b in k])
    p = (p * [-1, -1, 1] + [0, 24, 0]) * 0.9375
    return p + [8, hall.SUIT_Y, hall.SUIT_Z]


def solid(parts):
    for cell, part in enumerate(parts):
        for box in part.boxes:
            yield part.name, box, np.array([0, cell * 16, 0])


def gap(points, box, at):
    """Distance from the nearest point to a box; negative inside."""
    m, t = box.matrix()
    q = (points - at - t) @ m
    a, b = np.array(box.a), np.array(box.b)
    d = np.maximum(a - q, q - b)
    out = np.linalg.norm(np.maximum(d, 0), axis=1)
    inside = d.max(axis=1)
    return np.where(inside < 0, inside, out).min()


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--tree', type=Path, default=scene.ROOT)
    a = ap.parse_args()
    bad = 0
    sheet = hall.bay()
    parts = {p.name: p for p in sheet.parts}
    head = parts['phase_head']
    for tier, core in SUITS:
        p = suit_points(tier, core)
        near = min((gap(p, b, at), n, b.name) for n, b, at in solid([parts['bay_low'], parts['bay_middle'], parts['bay_high']]) if b.name not in ('foot_plate', 'heel_contact'))
        # the heads at every height of their travel, plates turned in
        shift = np.array([8 - hall.HEAD_X - 8, 0, hall.SUIT_Z - 8])
        left = min(gap(p, b, shift + [0, h - 8, 0]) for b in head.boxes for h in np.arange(hall.HEAD_LOW, hall.HEAD_HIGH + .1, 2.0))
        mirrored = p * [-1, 1, 1] + [16, 0, 0]
        right = min(gap(mirrored, b, shift + [0, h - 8, 0]) for b in head.boxes for h in np.arange(hall.HEAD_LOW, hall.HEAD_HIGH + .1, 2.0))
        ok = near[0] > 0.2 and min(left, right) > 0.2
        bad += not ok
        print(f'{tier:9}{core or "-":11} top {p[:, 1].max():5.1f}  wall {near[0]:5.2f} ({near[1]}/{near[2]})  heads {left:5.2f} {right:5.2f}', '' if ok else '  TOO CLOSE')
    # the heads against the ribs and the crown
    for h in (hall.HEAD_LOW, hall.HEAD_HIGH):
        lo, hi = min(b.a[1] for b in head.boxes) + h - 8, max(b.b[1] for b in head.boxes) + h - 8
        print(f'head at {h}: {lo:.1f}..{hi:.1f} over the floor of the bay')
    # faces of one part in one plane that overlap flicker
    for s in (hall.frame(), sheet):
        for part in s.parts:
            faces = {}
            for box, side in part.visible():
                c = np.array(box.corners(side))
                n = box.normal(side)
                key = (*np.round(n, 3) + 0.0, round(float(n @ c[0]), 2))
                faces.setdefault(key, []).append((box.name, c, n))
            for key, group in faces.items():
                for i in range(len(group)):
                    for j in range(i):
                        (na, ca, n), (nb, cb, _) = group[i], group[j]
                        u = (ca[1] - ca[0]) / np.linalg.norm(ca[1] - ca[0])
                        v = np.cross(n, u)
                        amount = 1.0
                        for axis in (u, v):
                            x, y = ca @ axis, cb @ axis
                            amount *= max(0, min(x.max(), y.max()) - max(x.min(), y.min()))
                        if amount > 0.3:
                            bad += 1
                            print('same plane:', part.name, na, nb, round(amount, 1), key)
    print('clean' if not bad else f'{bad} problems')


if __name__ == '__main__':
    main()
