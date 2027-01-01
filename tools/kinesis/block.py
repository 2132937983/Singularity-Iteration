"""
PROJECT FORGE: the block language. Everything is a cuboid on the grid of the game, one texel is one pixel of the player, and what a bevel or a
seam would say is said by the picture. Depth comes from blocks that stand in front of each other.
"""
import numpy as np
from hard import Face

PAL = {
    'graphite': '0b0e11 151a1f 222930 313b44 495762 6f818e',
    'titan':    '1a2026 2c363d 435059 5f6f7b 82929e a9b7c0',
    'dark':     '090b0d 0f1316 171c20 20272c 2b343a 39444b',
    'weave':    '0c0f11 12171a 1a2024 22292e 2c353b 38434a',
    'void':     '020304 040607 060809 090c0e 0c1012 11161a',
    'green':    '12702a 1f9a3a 35c552 62ee74 9dffa2 dcffdc',
    'orange':   '5c2406 944010 c9641a ee8a2b ffb24e ffd68c',
    'bright':   '4b565e 75828b 9fabb2 c6cfd3 e5ebec ffffff',
    'steel':    '23292e 3c464e 5c6973 85939c b0bcc3 e0e7e9',
    'silver':   '7f8b97 b3bec8 dbe2e7 f1f4f6 fcfdfd ffffff',
    'cool':     '2f3b47 475766 627586 8196a6 a6b6c3 cedae2',
    'navy':     '070b14 0e1526 172136 222f48 334564 4d648c',
    'cyan':     '0a4f78 1287bb 27b4e6 45cdf2 9aeeff ffffff',
    'midnight': '05070f 0a0e1c 121930 1d2747 2f3d66 50639a',
    'gold':     '57350e 8e5c1a c48a2e e6b54c f8da8c fff6d2',
    'corona':   '5a68b8 8c9cec c3d0ff e6edff ffffff ffffff',
    'skin':     '5f3b29 7d5039 99674b b57f61 cc9a7b dfb598',
    'hair':     '1a120c 241910 2e2015 3a291b 473323 553e2b',
    'shirt':    '2a3036 363e46 444d57 535e69 65717d 788591',
    'jean':     '171b26 1f2533 283042 323c52 3e4a64 4b5977',
    'grass':    '35591f 436d28 528233 62953f 74a84d 88bb60',
    'dirt':     '4a3422 5a402b 6b4e35 7c5c40 8d6b4c 9d7b5b',
    'bark':     '3a2b19 47351f 544026 614b2e 6e5736 7d6541',
    'wood':     '8a6c3f 9a7a49 a98853 b8965e c6a56b d4b57c',
    'cell':     '060b16 0c1830 142a52 1d3f7a 2f5da6 7ea4da',
    'stone':    '4d4f51 5c5e60 6b6d6f 7a7c7e 898b8d 999b9d',
}
PAL = {k: np.array([[int(c[i:i + 2], 16) for i in (0, 2, 4)] for c in v.split()], np.uint8) for k, v in PAL.items()}
GLOW = {'green', 'cyan', 'corona'}
LIGHTS = []                                                                    # (lo, hi, ramp) of what gives light: it falls on what is next to it
LETTER = {**{c: ('titan', i) for i, c in enumerate('abcdef')}, **{c: ('dark', i) for i, c in enumerate('pqrstu')}, 'k': ('void', 1), 'g': ('green', 1), 'G': ('green', 3), 'n': ('navy', 1), 'h': ('hair', 2), 'w': ('bright', 5), 'c': ('cyan', 1), 'y': ('gold', 3), 'z': ('gold', 2)}


class Look:
    """What asset.py asks a material."""
    def __init__(self, glow): self.glow = glow


MATS = {k: Look(k in GLOW) for k in PAL}


def cube(x0, y0, z0, x1, y1, z1, mat, base=2, front=None, back=None, left=None, right=None, top=None, plain=False):
    """A block. front, back ...: a picture as rows of letters, as one sees that face; '.': the picture paints itself."""
    X, Y, Z = (x0, x1), (y0, y1), (z0, z1)
    c = lambda a, b, d: (X[a], Y[b], Z[d])
    sides = {
        'front': ([c(0, 0, 1), c(1, 0, 1), c(1, 1, 1), c(0, 1, 1)], front), 'back': ([c(1, 0, 0), c(0, 0, 0), c(0, 1, 0), c(1, 1, 0)], back),
        'left': ([c(1, 0, 1), c(1, 0, 0), c(1, 1, 0), c(1, 1, 1)], left), 'right': ([c(0, 0, 0), c(0, 0, 1), c(0, 1, 1), c(0, 1, 0)], right),
        'top': ([c(0, 1, 1), c(1, 1, 1), c(1, 1, 0), c(0, 1, 0)], top), 'bottom': ([c(0, 0, 0), c(1, 0, 0), c(1, 0, 1), c(0, 0, 1)], None)}
    out = []
    for v, art in sides.values():
        f = Face(v, mat)
        f.art, f.tone, f.plain = art, base, plain
        out.append(f)
    return out


def paint(tile, mats, ao, row, seed):
    f, W, H = tile.f, tile.W, tile.H
    n, mat = tile.n, f.mat
    i, j = tile.grid()
    col, line = (i - .5).astype(int), H - 1 - (j - .5).astype(int)      # line 0 is the top row
    P = tile.points()
    t = np.full((H, W), f.tone)
    if mat in GLOW:
        t[:] = 3
        if W > 2 and H > 1:
            t[(col > 0) & (col < W - 1) & (line < H / 2)] = 4
    elif mat in ('grass', 'dirt', 'stone', 'bark', 'wood'):
        g = np.sin(np.floor(P @ np.array([1, 0, 0])) * 127.1 + np.floor(P @ np.array([0, 1, 0])) * 311.7 + np.floor(P @ np.array([0, 0, 1])) * 74.7) * 43758.5
        t = 1 + ((g - np.floor(g)) * 4).astype(int)
    else:
        t += 1 if n[1] > .5 else -1 if n[1] < -.5 else 0
        if not f.plain and min(W, H) >= 3:
            if abs(n[1]) < .5:                                             # a bevel, said in pixels: light above, a lit flank, a dark foot
                if W >= 4:
                    t[(col == 0) | (col == W - 1)] += 1
                t[line == 0] = f.tone + 2
                t[line == H - 1] = f.tone - 1
                if W >= 4:
                    t[(line == 0) & ((col == 0) | (col == W - 1))] -= 1
            elif min(W, H) >= 4:
                t[(col > 0) & (col < W - 1) & (line > 0) & (line < H - 1)] -= 1
            if min(W, H) >= 4 and abs(n[1]) < .5:                          # polished plate: one slanting edge parts the sky it mirrors from the ground
                d = col + line - (W + H) // 2 + 1
                mid = (line > 0) & (line < H - 1) & (col > 0) & (col < W - 1)
                t[mid & (d == 0)] += 1
                t[mid & (d > 0)] -= 1
        elif not f.plain and W >= 3 and abs(n[1]) < .5 and H == 2:
            t[line == 0] += 1
        t -= (ao < .36).astype(int) if mat in ('silver', 'bright') else (ao < .62).astype(int) + (ao < .36)
    pic = PAL[mat][np.clip(t, 0, 5)]
    if mat not in GLOW:
        for lo, hi, ramp, own in LIGHTS:
            if own is not None and own is not tile.f.part:
                continue
            gap = np.linalg.norm(np.maximum(0, np.maximum(lo - P, P - hi)), axis=2)
            toward = ((lo + hi) / 2 - f.v.mean(0)) @ n > -0.3
            m = (gap < .9) & toward & (gap > .01)
            pic[m] = (PAL[mat][np.clip(t[m], 0, 2)] * .62 + np.array(PAL[ramp][3], float) * .26).astype(np.uint8)
    if f.art:
        assert len(f.art) == H and all(len(r) == W for r in f.art), 'a picture of %dx%d on a face of %dx%d: %s' % (len(f.art[0]), len(f.art), W, H, f.art)
        for y in range(H):
            for x in range(W):
                c = f.art[y][x]
                if c == '.':
                    continue
                m, k = (mat, int(c)) if c.isdigit() else LETTER[c]
                pic[line[:, 0].tolist().index(y), x] = PAL[m][k]
    return pic[::-1]


BONES = ['foot', 'shin', 'thigh', 'hip', 'pelvis', 'forearm', 'upperarm', 'chest', 'shoulder', 'head']


def build(a, out=None, reach=3.0):
    import asset
    LIGHTS[:] = [(f.v.min(0), f.v.max(0), f.mat, p if getattr(a, 'shy', False) else None) for p in a.parts for f in p.faces if f.mat in GLOW and not getattr(a, 'shut', False)]      # shut: its light stays in the gaps
    for p in a.parts:                                                             # plates of two bones may lie in one plane while the body stands still: the blocks of each bone are larger by a hair of its own
        b = p.bone.rstrip('lr').rstrip('_')
        grow = .012 * (BONES.index(b) + 1) if b in BONES else 0
        for k in range(0, len(p.faces) - 5, 6):
            six = p.faces[k:k + 6]
            mid = np.mean([f.v.mean(0) for f in six], 0)
            ax = [f.normal for f in six]
            for f in six:
                f.hair, f.out = grow, np.array([v + grow * sum(n for n in ax if (v - mid) @ n > 0) for v in f.v])
    clash(a)
    return asset.build(a, out=out, painter=getattr(a, 'painter', paint), mats=MATS, reach=reach)


def clash(a):
    """Two faces in one plane that look the same way flicker in the game: says where."""
    F = [(p, f, f.normal) for p in a.parts for f in p.faces]
    seen = set()
    for i, (p, f, n) in enumerate(F):
        e1 = f.v[1] - f.v[0]; e1 /= np.linalg.norm(e1); e2 = np.cross(n, e1)
        for q, g, m in F[i + 1:]:
            if n @ m < .999 or abs((g.v[0] - f.v[0]) @ n) > .02:
                continue
            A, B = [np.stack([h.v @ e1, h.v @ e2], 1) for h in (f, g)]
            o = np.minimum(A.max(0), B.max(0)) - np.maximum(A.min(0), B.min(0))
            if o.min() > .05 and f.mat != g.mat or o.min() > .05 and p is not q:
                c = (np.minimum(A.max(0), B.max(0)) + np.maximum(A.min(0), B.min(0))) / 2
                at = e1 * c[0] + e2 * c[1] + n * (f.v[0] @ n) + n * .03
                if not buried(a, at) and (p.name, q.name, f.mat, g.mat) not in seen:
                    seen.add((p.name, q.name, f.mat, g.mat))
                    if abs(getattr(f, 'hair', 0) - getattr(g, 'hair', 0)) > .005:
                        continue
                    print('  same plane:' if p.bone == q.bone else '  same plane at rest:', p.name, f.mat, '/', q.name, g.mat, np.round(at, 1), 'looks', np.round(n, 1))


def buried(a, at):
    """Is the point inside some block?"""
    for p in a.parts:
        for k in range(0, len(p.faces) - 5, 6):
            six = p.faces[k:k + 6]
            if all((at - f.v[0]) @ f.normal < -1e-4 for f in six):
                return True
    return False
