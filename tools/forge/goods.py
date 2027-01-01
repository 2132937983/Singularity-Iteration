"""The shapes in which goods lie in a machine: one for every kind of thing, for the items of all mods (common/client/machine/GoodsLooks).
Each shape is cut into five pictures, one for each tone; the game colours them with the five tones of the item's own picture."""
import zlib

import numpy as np

from kit import Box, Sheet

#: boxes in pixels; the middle of the foot is at 0, 0, 0
SHAPES = {
    'lump': [((-2.4, 0, -1.5), (1, 2, 1.2)), ((.2, 0, -1.8), (2.6, 1.3, .4)), ((-1.4, 2, -1), (.8, 3, .6))],
    'heap': [((-3, 0, -1.7), (3, .8, 1.7)), ((-2, .8, -1.2), (2, 1.6, 1.2)), ((-1, 1.6, -.7), (1, 2.4, .7))],
    'cube': [((-1.75, 0, -1.75), (1.75, 3.5, 1.75))],
    'log': [((-3.2, 0, -1.4), (3.2, 2.8, 1.4))],
    'bar': [((-2.8, 0, -1.4), (2.8, .8, 1.4)), ((-2.3, .8, -1), (2.3, 1.8, 1))],
    'slab': [((-2.6, 0, -1.5), (2.6, 1.3, 1.5)), ((-2, 1.3, -1), (1.2, 1.9, 1))],
    'sheet': [((-3, 0, -1.7), (3, .7, 1.7))],
    'rod': [((-3.2, 0, -1.3), (3.2, 1, -.3)), ((-3.2, 0, .2), (3.2, 1, 1.2)), ((-2.8, 1, -.6), (2.8, 2, .4))],
}
TONES = 5
#: light falls from above; nobody sees the back and the foot
LIFT = {'north': 0, 'up': 1, 'west': -1, 'east': -1}


def face(shape, side, w, h, seed):
    """The tone of every texel."""
    rng = np.random.default_rng(seed)
    if shape in ('bar', 'sheet', 'rod'):     # worked metal is smooth: a bright upper edge, a dark foot
        k = np.full((h, w), 3 if side == 'up' else 2)
        k[:, 0] += 1
        k[rng.random((h, w)) < .12] += 1
    elif shape == 'log' and side in ('west', 'east'):
        y, x = np.mgrid[:h, :w]
        k = np.where(np.maximum(abs(x - (w - 1) / 2), abs(y - (h - 1) / 2)).round() % 2 == 0, 4, 3)
        return k - (side == 'west')
    elif shape == 'log':                    # bark runs along
        k = rng.choice([1, 2, 2, 3], (h, max(1, w // 3 + 1))).repeat(3, 1)[:, :w]
    else:
        k = rng.choice([1, 2, 2, 3, 3, 4], (h, w))
    k = k + LIFT[side]
    k[0] += 1
    return np.clip(k, 0, TONES - 1)


def whole():
    """The boxes of all shapes, for what asks how much room goods may take."""
    return [Box(f, t, {}) for boxes in SHAPES.values() for f, t in boxes]


def parts():
    """name_tone -> boxes"""
    out = {}
    for name, boxes in SHAPES.items():
        cut = [[] for _ in range(TONES)]
        for i, (f, t) in enumerate(boxes):
            size = {a: max(1, round((t[j] - f[j]) * 2)) for j, a in enumerate('xyz')}
            tones = {s: face(name, s, size['z' if s in ('west', 'east') else 'x'], size['z' if s == 'up' else 'y'], zlib.crc32(f'{name}{i}{s}'.encode())) for s in LIFT}
            for n in range(TONES):
                tex = {}
                for side, k in tones.items():
                    if (k == n).any():
                        s = Sheet(k.shape[1], k.shape[0])
                        s.a[k == n] = 255
                        tex[side] = s
                if tex:
                    cut[n].append(Box(f, t, tex))
        for n, c in enumerate(cut):
            if c:
                out[f'{name}_{n}'] = c
    return out
