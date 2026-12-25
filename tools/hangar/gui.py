# SPDX-License-Identifier: Apache-2.0
"""The picture sheet of the Armory's window (textures/gui/armory/window.png, written by build.py): the same bay as in the hall,
seen from the pad, in the same materials. Where the parts lie on the sheet is known to ArmoryPanel.java.
"""
from __future__ import annotations

import numpy as np
from PIL import Image

from paint import _tones, ceramic, contact, graphite

sheet = np.zeros((256, 256, 4), np.uint8)


def put(x, y, part):
    h, w = part.shape[:2]
    mask = part[..., 3] > 0
    sheet[y:y + h, x:x + w][mask] = part[mask]


def flat(w, h, name, tone):
    return _tones(name, np.full((h, w), float(tone)))


def mirror(w, h):
    """The coating behind a suit: the zones of the hall's mirror, fewer and darker, so that they stay behind the figure."""
    y, x = np.mgrid[0:h, 0:w]
    u, v = (x + 0.5 - w / 2) / (w / 2), (y + 0.5 - h * 0.34) / (h * 0.66)
    r = np.sqrt(u * u * 0.80 + v * v * 0.72)
    out = _tones('mirror', np.clip(2.45 - 1.65 * r, 0.6, 5))
    for i, at in enumerate((0.36, 0.62, 0.84)):
        zone = r < at
        inner = zone.copy()
        inner[1:-1, 1:-1] = zone[:-2, 1:-1] & zone[2:, 1:-1] & zone[1:-1, :-2] & zone[1:-1, 2:] & zone[1:-1, 1:-1]
        line = zone & ~inner
        line[0] = line[-1] = line[:, 0] = line[:, -1] = False
        out[line] = _tones('straw' if i else 'mirror', np.full((h, w), (3.0, 1.75, 1.15)[i]))[line]
    out[0] = _tones('mirror', np.full((1, w), 0.3))[0]
    return out


def rail(h):
    """A groove two texels wide with a bright inner edge."""
    p = flat(4, h, 'seam', 0.6)
    p[:, 0] = flat(1, 1, 'graphite', 3.4)[0, 0]
    p[:, 3] = flat(1, 1, 'graphite', 4.2)[0, 0]
    return p


def rib(w, h, seed):
    p = graphite(w, h, 'north', seed, dict(tone=2.2, open='ud'))
    p[:, w // 2] = flat(1, 1, 'seam', 1.0)[0, 0]
    return p


def bay(x, y, w, h, half, brow, foot, side, name):
    """half: width of the half rib at either edge; side: free space between the rib and the mirror, with the rail in it."""
    put(x, y, flat(w, h, 'seam', 0.8))
    m0, m1, top, floor = half + side, w - half - side, brow + 1, h - foot - name
    put(x + m0, y + top, mirror(m1 - m0, floor - top))
    for r in (half + (side - 4) // 2, w - half - (side - 4) // 2 - 4):
        put(x + r, y + top, rail(floor - top))
    for r in (0, w - half):
        put(x + r, y, graphite(half, h, 'north', 5 + r, dict(tone=2.3, open='ud')))
    put(x + half, y, graphite(w - 2 * half, brow, 'north', 8, dict(tone=2.0, open='lr')))
    plate = w // 4 if brow > 8 else 0      # the small bays have no room for one round their number
    if plate:
        put(x + (w - plate) // 2, y + 1, ceramic(plate, brow - 2, 'north', 9, dict(tone=3.0)))
    put(x + half, y + floor, graphite(w - 2 * half, foot, 'up', 11, dict(tone=2.7, open='lr')))
    if name:      # a small bay: the marks of its six pieces are there
        return
    pad = max(5, w // 9)
    for px in (w // 2 - pad - w // 25, w // 2 + w // 25):
        put(x + px, y + floor, ceramic(pad, max(1, foot - 2), 'up', 12, dict(tone=3.2)))


def head(x, y, w, h):
    """One phase head, open to the right: a graphite block, a copper cheek, the gap. Its light is a second picture beside it."""
    p = graphite(w, h, 'north', 21, dict(tone=2.9))
    p[1:h - 1, 1:max(2, w // 3)] = ceramic(max(2, w // 3) - 1, h - 2, 'north', 22, dict(tone=3.1))
    p[1:h - 1, w - max(1, w // 5):] = contact(max(1, w // 5), h - 2, 'north', 23, dict(tone=2.8))
    put(x, y, p)
    put(x, y + h + 1, p[:, ::-1])
    glow = np.zeros((h, w, 4), np.uint8)
    glow[1:h - 1, w - max(1, w // 5):] = 255
    put(x + w + 1, y, glow)
    put(x + w + 1, y + h + 1, glow[:, ::-1])


def picture():
    sheet[:] = 0
    bay(0, 0, 50, 64, 3, 7, 4, 5, 6)
    bay(56, 0, 134, 124, 7, 11, 8, 12, 0)
    head(192, 0, 6, 5)
    head(192, 16, 13, 9)
    return Image.fromarray(sheet.copy(), 'RGBA')
