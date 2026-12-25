# SPDX-License-Identifier: Apache-2.0
"""Materials of the resonator buildings, painted face by face at 16 texels a block.

graphite  the frame that carries load: near neutral and dark, a bright line along the edge that catches the sky
ceramic   the shells that people see from outside
liner     the matt middle tone behind a suit, so that both a black and a white suit stand out
mirror    a layered mirror: its coating turns from blue in the middle to straw at the rim, as thin films do
contact   bare metal where energy passes by touch
seam      the gap in which light lives. Without power it is only a dark groove
"""
from __future__ import annotations

import numpy as np


def _hex(*codes):
    return [tuple(int(c[i:i + 2], 16) for i in (0, 2, 4)) for c in codes]


PALETTE = {
    'graphite': _hex('191c20', '23272c', '2f343b', '3d434c', '4f5661', '6d7682'),
    'ceramic': _hex('7f858a', '9ba1a5', 'b4babd', 'c9ced0', 'dbdfe0', 'eef0f0'),
    'liner': _hex('2c3137', '383e45', '444b53', '515962', '606972', '737d86'),
    'mirror': _hex('1d2731', '2c3b49', '43586a', '64808f', '93adb6', 'c3d3d3'),
    'straw': _hex('3a3128', '5b4c39', '83704f', 'a89368', 'c9b88a', 'e3d8b4'),
    'contact': _hex('3d2614', '6b4320', '9a6630', 'c28e4c', 'e0b877', 'f3dba9'),
    'seam': _hex('07090b', '0c0f12', '12171b', '1a2127', '243038', '30404a'),
    'deck': _hex('23272c', '2e3338', '393f45', '454c53', '535b63', '66707a'),
}


def _noise(w, h, seed):
    return np.random.default_rng(seed * 7919 + w * 131 + h).random((h, w))


def _base(w, h, side, seed, d, tone=2.0):
    """One tone, a little lighter at the top. No speckle: marks on a surface are put there on purpose."""
    t = np.full((h, w), float(d.get('tone', tone)))
    if side in ('north', 'south', 'east', 'west') and h > 5 and not d.get('open'):
        t += np.linspace(0.45, -0.45, h)[:, None]
    if d.get('worn') and w > 4 and h > 4:   # bare spots along the lower edge, where boots and tools reach
        n = _noise(w, h, seed)
        t[-2:] += np.where(n[-2:] > 0.7, 1.3, 0)
        t[-3] += np.where(n[-3] > 0.88, 1.0, 0)
    return t


def _edges(t, side, d, up=1.3, down=0.9, sides=0.35):
    """The rim. open: 'u', 'd', 'l', 'r' name the edges where the surface goes on in the next block, so no rim there."""
    h, w = t.shape
    on = set(d.get('open', ''))
    if h > 2:
        if 'u' not in on:
            t[0] += up
        if 'd' not in on:
            t[-1] -= down if side != 'up' else -0.6
    if w > 3:
        i = slice(0 if 'u' in on else 1, h if 'd' in on else h - 1)
        if 'l' not in on:
            t[i, 0] += sides if side != 'up' else 0.9
        if 'r' not in on:
            t[i, -1] -= sides if side != 'up' else -0.9
    if side == 'down':
        t -= 0.7
    return t


def _tones(name, t):
    p = np.array(PALETTE[name], float)
    i = np.clip(np.round(t), 0, len(p) - 1).astype(int)
    out = np.empty((*t.shape, 4), np.uint8)
    out[..., :3] = p[i]
    out[..., 3] = 255
    return out


def _details(t, d, w, h):
    """rows, cols: grooves with a lit lip. bolts: a dot at each corner. slots: short cuts across the middle."""
    for y in d.get('rows', ()):
        y = y if y >= 0 else h + y
        if 0 < y < h - 1:
            t[y, 1:-1] -= 1.7
            t[y + 1, 1:-1] += 0.7
    for x in d.get('cols', ()):
        x = x if x >= 0 else w + x
        if 0 < x < w - 1:
            t[1:-1, x] -= 1.7
            t[1:-1, x + 1] += 0.5
    if d.get('bolts') and w >= 5 and h >= 5:
        for x in (1, w - 2):
            for y in (1, h - 2):
                t[y, x] = 5
                if y + 1 < h:
                    t[y + 1, x] = min(t[y + 1, x], 0.6)
    if d.get('slots') and h >= 5 and w >= 4:
        step = d['slots']
        for y in range(2, h - 2, step):
            t[y, 2:-2] = 0
            if y + 1 < h - 1:
                t[y + 1, 2:-2] += 0.6
    return t


def _plain(name, tone, up=1.3, down=0.9, sides=0.35):
    def draw(w, h, side, seed, d):
        return _tones(name, _details(_edges(_base(w, h, side, seed, d, tone), side, d, up, down, sides), d, w, h))
    return draw


graphite = _plain('graphite', 2)
ceramic = _plain('ceramic', 3, 1.2, 1.3, 0.5)
deck = _plain('deck', 2.3, 0.9, 0.7, 0.5)


def liner(w, h, side, seed, d):
    """Matt and ribbed: every other column a little deeper, so that it swallows reflections."""
    t = _base(w, h, side, seed, d, 2.4)
    if w >= 4 and h >= 4:
        t[:, 1::2] -= 0.6
    return _tones('liner', _details(_edges(t, side, d, 0.8, 0.9, 0.0), d, w, h))


def mirror(w, h, side, seed, d):
    """The coating shows zones round the place of the chest, closer together further out, as on a lens laid on glass.

    across, height: where the left top texel lies, seen from the middle of the suit (block pixels, height over the bay floor).
    """
    if min(w, h) <= 2:   # the edge of the stack: its layers
        t = np.where((np.arange(max(w, h)) % 2 == 0), 3.4, 1.2)
        t = np.tile(t[:, None] if h >= w else t[None], (1, w) if h >= w else (h, 1))
        return _tones('mirror', t)
    y, x = np.mgrid[0:h, 0:w]
    u = d.get('across', -w / 2) + (x + 0.5) * d.get('step', 1.0)
    v = d.get('height', 27 + h / 2) - (y + 0.5) - 27
    r2 = u * u * 1.25 + v * v * 0.5
    zone = np.floor(r2 / 74.0).astype(int)
    t = 3.9 - 0.0050 * r2 + np.where(zone % 2 == 0, 0.0, -0.75)
    out = _tones('mirror', np.clip(t, 0.7, 5))
    edge = zone != np.floor(((np.abs(u) + 1) ** 2 * 1.25 + v * v * 0.5) / 74.0).astype(int)     # one texel along each zone
    line = edge & (zone % 2 == 0)
    out[line] = _tones('straw', np.clip(t + 0.2, 1, 5))[line]
    return out


def contact(w, h, side, seed, d):
    t = _base(w, h, side, seed, d, 2.6)
    if h >= 4:
        t[2::3] -= 0.9
    return _tones('contact', _edges(t, side, d, 1.5, 1.2, 0.4))


def seam(w, h, side, seed, d):
    t = np.full((h, w), 1.0)
    if w >= h:
        t[h // 2] = 3.2
        t[0] = 0
    else:
        t[:, w // 2] = 3.2
        t[:, 0] = 0
    return _tones('seam', t)


def lit(w, h, side, seed, d):
    """The seam of a machine with power: only the line in its middle shines, the lips stay dark."""
    out = seam(w, h, side, seed, d)
    line = np.zeros((h, w), bool)
    if w >= h:
        line[max(0, h // 2 - (h > 4)):h // 2 + 1] = True
    else:
        line[:, max(0, w // 2 - (w > 4)):w // 2 + 1] = True
    out[line] = (150, 226, 240, 255)
    return out


def glass(w, h, side, seed, d):
    """Clear but for a rim and two streaks. A pane that is open at its sides meets the next one edge to edge: only its corners are marked."""
    out = np.zeros((h, w, 4), np.uint8)
    on = set(d.get('open', ''))
    rim = (*PALETTE['mirror'][4], 255)
    if 'l' not in on:
        out[:, 0] = out[:, -1] = rim
    if 'u' not in on:
        out[0] = rim
        out[:2, 0] = out[:2, -1] = rim
    if 'd' not in on:
        out[-1] = rim
        out[-2:, 0] = out[-2:, -1] = rim
    y, x = np.mgrid[0:h, 0:w]
    k = (x + y + d.get('height', 0)) % 23
    out[(k == 7) & (x > 1) & (x < w - 2) & ((y + seed) % 9 < 5)] = (*PALETTE['mirror'][5], 255)
    return out


def light(w, h, side, seed, d):
    return np.full((h, w, 4), 255, np.uint8)


def face(name, w, h, side, seed, detail):
    return globals()[name](w, h, side, seed, detail)
