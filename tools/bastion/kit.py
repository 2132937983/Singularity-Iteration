"""
PROJECT BASTION: the parts that buildings are made of, in the block language of the equipment (tools/kinesis/block.py): cuboids on the
grid of the game, sixteen texels to a block, turned only about one axis and only by steps of 22.5 degrees. A sheet of metal is a few
clean steps of light; a seam is where two sheets meet; light comes out of lamps and out of gaps, never off a wall.

Space: pixels, y up, +z is the front, the middle of the lowest block is (0, 8, 0).
"""
import json, math, os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path[:0] = [HERE, os.path.join(HERE, '..', 'kinesis')]
import numpy as np
import asset, block
from block import PAL, GLOW, MATS, Look
from hard import Asset, Face

hexes = lambda s: np.array([[int(c[i:i + 2], 16) for i in (0, 2, 4)] for c in s.split()], np.uint8)
NEW = {
    'copper':  '4a2312 7a4022 a95c32 c9794a e0a070 f6cfa8',
    'lamp':    'b9a88c d8c8a8 efe2c6 fbf3e0 fffaf0 ffffff',      # the standard lamp: a warm white
    'sign':    '3a2604 6b4608 a8740c e0a21c f4c552 ffe79c',      # the one colour that says: here something moves
    'mirror':  '080b0f 0d1218 141b23 1d2731 2b3844 43545f',
    'glass':   '0e1418 151d23 1e2930 2c3a43 445661 6f848e',
    'rubber':  '0c0d0e 131516 1b1d1f 25282a 303436 3d4245',
    'phase':   '0a2540 124a78 1f7fbf 4fb4ec a5e0ff f0fbff',
}
PAL.update({k: hexes(v) for k, v in NEW.items()})
GLOW |= {'lamp', 'phase'}
MATS.update({k: Look(k in GLOW) for k in PAL})
OUT = os.path.join(asset.ROOT, 'build/bastion/assets')
METAL = {'silver', 'bright', 'steel', 'titan', 'graphite', 'dark', 'copper', 'sign'}


class Plate(Face):
    """A face that knows how its sheet is cut and worked."""
    __slots__ = ('look', 'cut', 'seed', 'ends')


def body(lo, hi, mat, tone=2, look='plate', cut=(16, 16), seed=0, faces=None, open_='', spin=None):
    """faces: {'front': (mat, tone, look[, cut])} for sides that differ; open_: letters of sides that are left out (f b l r t u)."""
    x0, y0, z0 = lo; x1, y1, z1 = hi
    X, Y, Z = (x0, x1), (y0, y1), (z0, z1)
    c = lambda a, b, d: (X[a], Y[b], Z[d])
    sides = {'front': [c(0, 0, 1), c(1, 0, 1), c(1, 1, 1), c(0, 1, 1)], 'back': [c(1, 0, 0), c(0, 0, 0), c(0, 1, 0), c(1, 1, 0)],
             'left': [c(1, 0, 1), c(1, 0, 0), c(1, 1, 0), c(1, 1, 1)], 'right': [c(0, 0, 0), c(0, 0, 1), c(0, 1, 1), c(0, 1, 0)],
             'top': [c(0, 1, 1), c(1, 1, 1), c(1, 1, 0), c(0, 1, 0)], 'under': [c(0, 0, 0), c(1, 0, 0), c(1, 0, 1), c(0, 0, 1)]}
    out = []
    for k, v in sides.items():
        m, t, l, q = mat, tone, look, cut
        for key in ((k,) if k in ('top', 'under') else (k, 'sides')):
            if faces and key in faces:
                d = faces[key]
                m, t, l = d[0], d[1] if len(d) > 1 else tone, d[2] if len(d) > 2 else look
                q = d[3] if len(d) > 3 else cut
                break
        v = np.array(v, float)
        for ax, deg, org in ([spin] if spin and isinstance(spin[0], str) else spin or []):      # one turn, or several, one after the other
            assert abs(deg / 22.5 - round(deg / 22.5)) < 1e-6, 'only steps of 22.5'
            a, org, i = math.radians(deg), np.array(org, float), 'xyz'.index(ax)
            u, w = (i + 1) % 3, (i + 2) % 3
            p = v - org
            q0, q1 = p[:, u] * math.cos(a) - p[:, w] * math.sin(a), p[:, u] * math.sin(a) + p[:, w] * math.cos(a)
            p[:, u], p[:, w] = q0, q1
            v = p + org
        f = Plate(v, m)
        f.art, f.tone, f.plain, f.look, f.cut, f.seed, f.ends = None, t, True, l, q, seed, None
        out.append(f)
    return out


def paint(tile, mats, ao, row, seed):
    f, W, H = tile.f, tile.W, tile.H
    n, mat, look = tile.n, f.mat, f.look
    if callable(look):                                           # a picture of its own (foundry.py)
        pic = look(W, H).a[..., :3][::-1].astype(float)
        if mat not in GLOW and not getattr(look, 'clean', False): pic *= np.where(ao < .34, .70, np.where(ao < .55, .85, 1))[..., None]
        return pic.astype(np.uint8)
    i, j = tile.grid()
    col, line = (i - .5).astype(int), H - 1 - (j - .5).astype(int)
    t = np.full((H, W), f.tone)
    flat = abs(n[1]) > .5
    if mat in GLOW:
        t[:] = 4
        if min(W, H) >= 3:
            t[(line == 0) | (line == H - 1) | (col == 0) | (col == W - 1)] = 3
        return PAL[mat][np.clip(t, 0, 5)][::-1]
    t += 1 if n[1] > .5 else -1 if n[1] < -.5 else 0
    cw, ch = f.cut
    if look in ('plate', 'quiet') and min(W, H) >= 3:
        nx, ny = max(1, int(round(W / cw))), max(1, int(round(H / ch)))
        bx, by = [round(k * W / nx) for k in range(nx + 1)], [round(k * H / ny) for k in range(ny + 1)]
        for a in range(nx):
            for b in range(ny):
                m = (col >= bx[a]) & (col < bx[a + 1]) & (line >= by[b]) & (line < by[b + 1])
                x, y, w, h = col - bx[a], line - by[b], bx[a + 1] - bx[a], by[b + 1] - by[b]
                tilt = ((a * 7 + b * 13 + f.seed * 5) % 4) * .07
                if look == 'plate' and w >= 5 and h >= 5:      # one slanting step: the upper part mirrors the sky
                    t[m & (x / w * .55 + y / h < .5 + tilt)] += 1
                if not flat:
                    t[m & (y == 0)] += 1
                    t[m & (y == h - 1)] -= 1
                    if w >= 4:
                        t[m & (x == 0) & (y > 0)] += 1 if look == 'quiet' else 0
                        t[m & (x == w - 1)] -= 1
                elif w >= 4 and h >= 4:
                    t[m & ((x == 0) | (y == 0))] += 1
                    t[m & ((x == w - 1) | (y == h - 1))] -= 1
                if nx > 1 and a < nx - 1:
                    t[m & (x == w - 1)] -= 1
                if ny > 1 and b < ny - 1:
                    t[m & (y == h - 1)] -= 1
    elif look == 'ribs':                                         # pressed sheet: a rib every four pixels across its longer side
        q = col if W >= H else line
        t += np.array([1, 0, -1, -2])[q % 4]
    elif look == 'grate':
        hole = (col % 4 < 3) & (line % 4 < 3) & (col > 0) & (line > 0) & (col < W - 1) & (line < H - 1)
        t[hole] -= 2
        t[hole & (line % 4 == 0)] -= 1
    elif look == 'tread':                                        # a deck that one walks on: bars at right angles, in fields of eight
        q = np.where(((col // 8) + (line // 8)) % 2 == 0, line % 4, col % 4)
        t[q == 1] += 1
        t[q == 2] -= 1
        edge = (col % cw == 0) | (line % ch == 0)
        t[edge] = f.tone - 1
    elif look == 'slit':
        t[line % 3 == 1] -= 2
        t[line % 3 == 2] += 1
    elif look == 'rail':                                         # worn bright where wheels run
        t[(line > 0) & (line < H - 1)] += 1
    elif look == 'pane':                                         # dark glass: two slanting streaks
        d = (col + line) % 23
        t[(d == 3) | (d == 4) | (d == 8)] += 1
    elif look == 'warn':                                         # stripes: only where something heavy moves
        pic = np.where((((col + line) // 4) % 2 == 0)[..., None], PAL['sign'][3], PAL['graphite'][1])
        pic = (pic * np.where(ao < .5, .75, 1)[..., None]).astype(np.uint8)
        return pic[::-1]
    t -= (ao < .40).astype(int) if mat in ('silver', 'bright') else (ao < .60).astype(int) + (ao < .34)
    return PAL[mat][np.clip(t, 0, 5)][::-1]


class Mod:
    """A module: components, each of cuboids."""

    def __init__(self, name, title=''):
        self.a = Asset(name, 1, title)
        self.a.painter, self.a.shut = paint, True
        self.p, self.n = None, 0

    def part(self, name, parent=None, pivot=(0, 0, 0), kind='plate'):
        self.p = self.a.part(name, 'root', parent, pivot, 1, kind)
        return self

    def on(self, name):
        self.p = self.a[name]
        return self

    def box(self, x0, y0, z0, x1, y1, z1, mat, tone=2, look='plate', **k):
        self.n += 1
        k.setdefault('seed', self.n)
        self.p.add(body((x0, y0, z0), (x1, y1, z1), mat, tone, look, **k))
        return self

    def two(self, x0, y0, z0, x1, y1, z1, mat, tone=2, look='plate', **k):
        """The same on both sides of the middle."""
        self.box(x0, y0, z0, x1, y1, z1, mat, tone, look, **k)
        s = k.pop('spin', None)
        if s:
            k['spin'] = [(q[0], q[1] if q[0] == 'x' else -q[1], (-q[2][0], q[2][1], q[2][2])) for q in ([s] if isinstance(s[0], str) else s)]
        return self.box(-x1, y0, z0, -x0, y1, z1, mat, tone, look, **k)

    def light(self, *at):
        """Lamps of the module: blocks from its foot, and how bright."""
        self.a.data.setdefault('light', []).extend(float(c) for p in at for c in p)
        return self

    def wash(self, base, *lamps):
        """Its own lamps on its own sheets, baked into the corners: how bright it is without them, then (x0 y0 z0 x1 y1 z1 reach strength)."""
        self.a.data.setdefault('wash', [float(base)]).extend(float(c) for p in lamps for c in p)
        return self

    def solid(self, *at):
        """Cells it fills: no light goes through."""
        self.a.data.setdefault('solid', []).extend(float(c) for p in at for c in p)
        return self


def build(m, reach=7.0, check=False):
    a = m.a if isinstance(m, Mod) else m
    for p in a.parts:
        for f in p.faces:
            f.hair, f.out = 0, f.v
    if check:
        block.clash(a)
    r = asset.build(a, out=OUT, painter=paint, mats=MATS, reach=reach, verbose=False)
    json.dump(a.data, open(os.path.join(OUT, a.name + '.json'), 'w'))
    return r
