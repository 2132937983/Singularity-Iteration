# SPDX-License-Identifier: Apache-2.0
"""The floor of the hall is one picture, cut into the blocks it lies on. A block model shows its own window of the picture.

The picture: 9 x 5 blocks (x -4..4, z -1..3), 144 x 80 texels, and below it one row for the sides of the slab.
"""
import math

import numpy as np
from PIL import Image

import hall
import paint

W, H, SIDE = 144, 112, 80       # sheet; the row of the sides starts at SIDE
CX, CY = 72.0, 24.0             # middle of the pad


def cells():
    return [(part, x, z) for kind, part, x, _, z, _, _ in hall.layout() if kind == 'deck']


def _segment(px, py, ax, ay, bx, by):
    """Distance to a line, and how far along it."""
    dx, dy = bx - ax, by - ay
    k = np.clip(((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy), 0, 1)
    return np.hypot(px - ax - k * dx, py - ay - k * dy)


def picture():
    y, x = np.mgrid[0:80, 0:144]
    px, py = x + 0.5, y + 0.5
    inside = np.zeros((80, 144), bool)
    for _, cx, cz in cells() + [('pad', 0, 0)]:
        inside[(cz + 1) * 16:(cz + 2) * 16, (cx + 4) * 16:(cx + 5) * 16] = True
    r = np.hypot(px - CX, py - CY)
    a = np.degrees(np.arctan2(px - CX, py - CY))        # 0 towards the back
    t = np.full((80, 144), 2.3)

    # plates: joints on every second block, turned into the grid of the hall; the outer plates are a step darker
    def groove(mask, lip):
        t[mask] = 0.6
        t[lip & ~mask] += 0.8
    joints = ((x % 32 == 8) | (y % 32 == 8)) & (r > 38)
    groove(joints, np.roll(joints, 1, 1) | np.roll(joints, 1, 0))
    t[(r > 38) & (((x // 32 + y // 32) % 2) == 0)] -= 0.25

    # the apron round the pad: two hoops with a gap, as in the ring overhead
    t[(r > 11) & (r <= 27)] = 1.5
    for r0, tone in ((12.0, 3.6), (13.2, 0.4), (24.0, 0.4), (25.2, 3.8), (26.4, 3.0), (27.6, 0.5)):
        t[(r > r0) & (r <= r0 + 1.15)] = tone
    # the pad: the lip of the hatch (the renderer draws its blades up to 5.4 px), a groove, the landing plate
    for r0, r1, tone in ((0.0, 5.6, 0.2), (5.6, 6.7, 4.6), (6.7, 7.5, 0.5), (7.5, 11.0, 2.0)):
        t[(r > r0) & (r <= r1)] = tone
    out = paint._tones('deck', t)

    # waveguides from each bay to the apron: ceramic lips, a dark groove, the conductor in it
    light = np.zeros((80, 144))
    lines = []
    for bx, bz, _, slant in hall.BAYS:
        sx, sy = (bx + 4.5) * 16, (bz + 1.5) * 16
        if bz == 0:
            end = (CX + math.copysign(26, bx), CY)
        elif slant:     # 45 degrees until it meets the apron
            end = (sx - math.copysign(20.5, bx), sy - 20.5)
        else:
            end = (sx, CY + math.sqrt(26 ** 2 - 16 ** 2))
        lines.append((sx, sy, *end))
    for ax, ay, bx, by in lines:
        d = _segment(px, py, ax, ay, bx, by) * (1.0 if ax == bx or ay == by else 1.06)
        free = r > 26
        lip, gap, core = (d <= 3.0) & free, (d <= 2.0) & (r > 25), (d <= 1.0) & (r > 25)
        out[lip] = (*paint.PALETTE['ceramic'][1], 255)
        out[gap] = (*paint.PALETTE['seam'][1], 255)
        out[core] = (*paint.PALETTE['seam'][4], 255)
    lip = (r > 5.6) & (r <= 6.7)
    out[lip] = (*paint.PALETTE['ceramic'][3], 255)
    # four notches where the ring overhead has its spacers
    for turn in (45, 135, 225, 315):
        d = (a - turn + 180) % 360 - 180
        out[(np.abs(d) * math.radians(1) * r < 2.1) & (r > 14.8) & (r <= 22.6)] = (*paint.PALETTE['deck'][0], 255)
        out[(np.abs(d) * math.radians(1) * r < 1.1) & (r > 15.6) & (r <= 21.6)] = (*paint.PALETTE['contact'][2], 255)
    # the border of the slab: one bright line where the plate ends
    pad = np.pad(inside, 1)
    rim = inside & ~(pad[:-2, 1:-1] & pad[2:, 1:-1] & pad[1:-1, :-2] & pad[1:-1, 2:])
    out[rim] = (*paint.PALETTE['deck'][5], 255)
    sheet = np.zeros((H, W, 4), np.uint8)
    sheet[...] = (*paint.PALETTE['deck'][1], 255)
    sheet[:80] = np.where(inside[..., None], out, sheet[:80])
    side = paint.graphite(16, 16, 'north', 3, dict(tone=1.7, rows=(4, 12), open='lr'))
    side[6:8] = paint.ceramic(16, 2, 'north', 4, dict(tone=2.0, open='lr'))
    for i in range(9):
        sheet[SIDE:SIDE + 16, i * 16:i * 16 + 16] = side
    under = paint.graphite(16, 16, 'down', 5, dict(tone=1.4, bolts=True))
    sheet[SIDE + 16:SIDE + 32, :16] = under
    loose = paint.deck(16, 16, 'up', 6, dict(tone=2.3, bolts=True))
    sheet[SIDE + 16:SIDE + 32, 16:32] = loose
    return Image.fromarray(sheet, 'RGBA')


def window(px, py, w=16, h=16):
    return [round(px * 16 / W, 5), round(py * 16 / H, 5), round((px + w) * 16 / W, 5), round((py + h) * 16 / H, 5)]


def model(texture, up, cull=True):
    faces = {'up': {'uv': window(*up), 'texture': '#sheet'}, 'down': {'uv': window(0, SIDE + 16), 'texture': '#sheet'}}
    for i, s in enumerate(('north', 'east', 'south', 'west')):
        faces[s] = {'uv': window(i * 16, SIDE), 'texture': '#sheet'}
    for s, f in faces.items():
        f['cullface'] = s
    return {'credit': 'Singularity Iteration, tools/hangar', 'parent': 'minecraft:block/block', 'textures': {'sheet': texture, 'particle': texture},
            'elements': [{'from': [0, 0, 0], 'to': [16, 16, 16], 'faces': faces}]}


def models(texture):
    out = {part: model(texture, ((x + 4) * 16, (z + 1) * 16)) for part, x, z in cells()}
    out['pad'] = model(texture, (64, 16))
    out['deck'] = model(texture, (16, SIDE + 16))
    return out
