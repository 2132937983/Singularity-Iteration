"""
PROJECT BASTION, the foundry: buildings, arms and guns in the same metal as the machines (tools/forge/metal.py): 32 texels to a block, a cut edge
that shines above and left, a shadow line between two sheets, round things that are round, and openings in which one sees what works.

A side of a cuboid is a picture: a function of its width and height in texels. Nothing is left as a bare sheet wider than half a block.
"""
import importlib.util, math, os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import numpy as np
import kit
from kit import Mod, build, body


def _load(name):
    s = importlib.util.spec_from_file_location(name, os.path.join(HERE, '..', 'forge', name + '.py')); m = importlib.util.module_from_spec(s); s.loader.exec_module(m); return m


metal = _load('metal')
Sheet, MAT = metal.Sheet, metal.MAT
MAT['lamp'] = metal.ramp('B8A98E D9CCB2 EFE4CE F7EFDD FBF5E8 FDFAF2 FFFDF8 FFFFFF FFFFFF')
MAT['rubber'] = metal.ramp('08090A 0D0F10 121516 181B1D 1F2325 272C2E 31373A 3D4447 4B5356')
MAT['ion'] = metal.ramp('06182C 0B2D52 13508A 2382C4 46AEEA 7FD0F8 B4E6FD DDF5FF FFFFFF')
kit.PAL.update({k: np.array([v[1], v[2], v[3], v[5], v[6], v[8]], np.uint8) for k, v in MAT.items() if k not in kit.PAL})
kit.GLOW |= {'ion'}
kit.MATS.update({k: kit.Look(k in kit.GLOW) for k in kit.PAL})
ROUND = (4, 6, 7, 6, 4, 3, 3, 3)                                # the eight sides of something round, the first one looks up
W, E, G, K = 'alloy', 'steel', 'graphite', 'copper'


# ---------------------------------------------------------------------------------------------------------------- pictures
def flat(m, k): return lambda w, h: Sheet(w, h, (m, k))


def sheet(m=W, b=5, tilt=.25, gloss=.7):
    """A plain cut piece. Only for what is small."""
    def f(w, h):
        s = Sheet(w, h, (m, b))
        if w > 2 and h > 2: return s.plate(0, 0, w, h, m, b, tilt, gloss=gloss)
        if h > 1 and w >= h: s.rect(0, 0, w, 1, (m, min(8, b + 2)))
        elif w > 1: s.rect(0, 0, 1, h, (m, min(8, b + 2)))
        return s
    return f


def milled(m=W, b=5, rim=2, tilt=.25, bolts=True, inner=None):
    """A shell: a rim, a milled groove, a raised field inside; the corners of the field are cut off and hold the screws."""
    def f(w, h):
        s = sheet(m, b, tilt)(w, h)
        q = rim + 1
        if w < 4 * q or h < 4 * q: return s
        im, ib = inner or (m, b + 1)
        c = 3 if min(w, h) >= 20 else 2 if min(w, h) >= 13 else 1
        inside = lambda x, y, d=0: q + d <= x < w - q - d and q + d <= y < h - q - d and min(x - q - d, w - 1 - q - d - x) + min(y - q - d, h - 1 - q - d - y) >= c
        for y in range(h):
            for x in range(w):
                if not (q - 1 <= x < w - q + 1 and q - 1 <= y < h - q + 1): continue
                if inside(x, y):
                    t = (x + y * .62) / (w + h * .62)
                    k = ib + (1 if t < .28 + tilt * .2 else 0)
                    if not inside(x, y - 1): k = ib + 2
                    elif not inside(x - 1, y): k = ib + 1
                    elif not inside(x, y + 1): k = ib - 2
                    elif not inside(x + 1, y): k = ib - 1
                    s.put(x, y, (im, max(0, min(8, k))))
                elif inside(x, y, -1): s.put(x, y, (m, 2))
        if bolts and c >= 3 and min(w, h) >= 24:
            for x in (q, w - q - 2):
                for y in (q, h - q - 2): s.rivet(x, y, m, b)
        return s
    return f


def cast(b=3, pad=2):
    """Graphite: a casting with a raised rim."""
    def f(w, h):
        s = sheet(G, b, .3)(w, h)
        if w >= 9 and h >= 9:
            s.rect(pad, pad, w - pad, h - pad, (G, max(0, b - 2))).rect(pad, h - pad - 1, w - pad, h - pad, (G, b)).rect(pad + 1, pad + 1, w - pad - 1, h - pad - 1, (G, b - 1))
        return s
    return f


def wind(across=False, m=K, pitch=3):
    """A winding: wire beside wire, every one round."""
    def f(w, h):
        s = Sheet(w, h)
        step = (7, 5, 2) if pitch == 3 else (6, 3) if pitch == 2 else (5, 7, 5, 2)
        for i in range(w if across else h):
            k = step[i % len(step)]
            s.rect(i, 0, i + 1, h, (m, k)) if across else s.rect(0, i, w, i + 1, (m, k))
        return s
    return f


def louvre(m=W, b=5, dark=(G, 0), pitch=4):
    def f(w, h):
        s = sheet(m, b)(w, h)
        for y in range(3, h - 3, pitch): s.rect(3, y, w - 3, y + 2, dark).rect(3, y + 2, w - 3, y + 3, (m, min(8, b + 2)))
        return s
    return f


def tread(m=G, b=3):
    """A deck: raised bars in fields, as on a real chequer plate; the joint runs round it."""
    def f(w, h):
        s = sheet(m, b, .5, gloss=0)(w, h)
        for y in range(3, h - 3):
            for x in range(3, w - 3):
                c, r = (x - 3) // 5, (y - 3) // 5
                u, v = (x - 3) % 5, (y - 3) % 5
                if (c + r) % 2: u, v = v, u
                if 1 <= u <= 3 and v == 1: s.put(x, y, (m, b + 2))
                elif 1 <= u <= 3 and v == 2: s.put(x, y, (m, b - 1))
        return s
    return f


def glow(m='lamp', rim=(G, 2)):
    def f(w, h):
        s = Sheet(w, h, (m, 7))
        if min(w, h) >= 5: s.rect(0, 0, w, 1, (m, 4)).rect(0, h - 1, w, h, (m, 4)).rect(0, 0, 1, h, (m, 4)).rect(w - 1, 0, w, h, (m, 4))
        return s
    return f


def glass(w, h):
    s = Sheet(w, h, ('glass', 2))
    for y in range(h):
        for x in range(w):
            d = (x + y) % 41
            if d in (9, 10, 11, 12, 16): s.put(x, y, ('glass', 3))
    return s


def dial(*rings, teeth=0):
    """A round end: ((from, to, material, base), ...) in parts of its radius; lit from the upper left."""
    def f(w, h):
        s = Sheet(w, h)
        cx, cy, r = (w - 1) / 2, (h - 1) / 2, min(w, h) / 2
        for y in range(h):
            for x in range(w):
                q, a = math.hypot(x - cx, y - cy) / r, math.atan2(y - cy, x - cx)
                m, b, lo, hi = rings[-1][2], rings[-1][3], 0, 1
                for lo_, hi_, m_, b_ in rings:
                    if lo_ <= q < hi_: m, b, lo, hi = m_, b_, lo_, hi_; break
                k = -(math.cos(a) + math.sin(a)) * .7071
                e = 1 if (hi - q) * r < 1.01 and hi < 1.2 else 0
                v = b + (1 if k > .5 else -1 if k < -.6 else 0) * (1 if e else 0)
                if teeth and hi >= .99 and math.sin(a * teeth) > .2: v -= 2
                s.put(x, y, (m, max(0, min(8, v))))
        return s
    return f


HUB = dial((0, .24, K, 6), (.24, .34, G, 1), (.34, .72, W, 6), (.72, .82, W, 2), (.82, 1.5, W, 5))
JOINT = dial((0, .2, E, 7), (.2, .32, G, 0), (.32, .62, G, 4), (.62, .74, G, 1), (.74, 1.5, E, 5))
CAP = dial((0, .4, G, 2), (.4, .55, G, 5), (.55, 1.5, G, 3))


# ---------------------------------------------------------------------------------------------------------------- bodies
class Work(Mod):
    """A module at the fineness of the machines."""

    def __init__(self, name, title=''):
        super().__init__(name, title)
        self.a.density = 2

    def bar(self, x0, y0, z0, x1, y1, z1, pic=None, mat=W, spin=None, **own):
        """own: front back left right top under, or sides: another picture (None: left out). mat only says whether it shines by itself."""
        pic = pic or sheet()
        f = {k: (mat, 2, v or pic) for k, v in own.items()}
        faces = body((x0, y0, z0), (x1, y1, z1), mat, 2, pic, faces=f, spin=spin)
        names = ('front', 'back', 'left', 'right', 'top', 'under')
        self.p.add([q for n, q in zip(names, faces) if not (n in own and own[n] is None)])
        return self

    def both(self, x0, y0, z0, x1, y1, z1, pic=None, mat=W, spin=None, **own):
        self.bar(x0, y0, z0, x1, y1, z1, pic, mat, spin, **own)
        if spin: spin = [(q[0], q[1] if q[0] == 'x' else -q[1], (-q[2][0], q[2][1], q[2][2])) for q in ([spin] if isinstance(spin[0], str) else spin)]
        if 'left' in own or 'right' in own: own = {**own, 'left': own.get('right', pic), 'right': own.get('left', pic)}
        return self.bar(-x1, y0, z0, -x0, y1, z1, pic, mat, spin, **own)

    def round(self, axis, a0, a1, c, r, m=W, b=5, pic=None, caps=None, cap0=None, cap1=None, spin=None, glow_=False):
        """Eight sides about an axis from a0 to a1; c: the two other places in the order x y z. Its roundness is drawn, its ends are one round picture."""
        i = 'xyz'.index(axis); o = [j for j in range(3) if j != i]
        h = r * math.tan(math.pi / 8)
        mid = [0, 0, 0]; mid[o[0]], mid[o[1]] = c
        side = {0: ('right', 'left'), 1: ('under', 'top'), 2: ('back', 'front')}
        more = ([spin] if spin and isinstance(spin[0], str) else list(spin or []))
        for n in range(4):
            lo, hi = [0, 0, 0], [0, 0, 0]
            lo[i], hi[i] = a0, a1
            lo[o[0]], hi[o[0]] = c[0] - h, c[0] + h
            lo[o[1]], hi[o[1]] = c[1] - r, c[1] + r
            own = {s: None for s in ('front', 'back', 'left', 'right', 'top', 'under')}
            deg = 45 * n
            for s, sg in ((side[o[1]][1], 1), (side[o[1]][0], -1)):
                v = [0, 0, 0]; v[o[1]] = sg                      # where this side looks, after the turn
                u, w = (i + 1) % 3, (i + 2) % 3
                a = math.radians(deg); p, q = v[u], v[w]
                v[u], v[w] = p * math.cos(a) - q * math.sin(a), p * math.sin(a) + q * math.cos(a)
                k = b + (1 if v[1] > .5 else 0 if v[1] > -.2 else -1 if v[1] > -.8 else -2)
                own[s] = (lambda k: pic(k) if pic else (lambda w_, h_: Sheet(w_, h_, (m, max(0, min(8, k))))))(k)
            self.p.add(self._sides(lo, hi, own, m, ([(axis, deg, tuple(mid))] if deg else []) + more))
        for at, sg, pc in ((a1, 1, cap1 or caps), (a0, -1, cap0 or caps)):
            pc = pc or flat(m, b)
            self._cap(axis, i, o, at, sg, c, r, h, pc, m, more)
        return self

    def _sides(self, lo, hi, own, m, spin):
        faces = body(tuple(lo), tuple(hi), m, 2, 'x', faces={k: (m, 2, v) for k, v in own.items() if v}, spin=spin or None)
        return [q for n, q in zip(('front', 'back', 'left', 'right', 'top', 'under'), faces) if own[n]]

    def _cap(self, axis, i, o, at, sg, c, r, h, pc, m, spin):
        """The end: one plate of eight sides with one round picture."""
        I = np.eye(3)
        R, U = ((-sg * I[2], I[1]) if i == 0 else (-I[0], sg * I[2]) if i == 1 else (sg * I[0], I[1]))      # right and up, as one looks at it (paint.frame)
        mid = at * I[i] + c[0] * I[o[0]] + c[1] * I[o[1]]
        w = h + .004                                            # a hair longer: the picture lies along this edge
        v = np.array([mid + R * a + U * b for a, b in ((-w, -r), (w, -r), (r, -h), (r, h), (w, r), (-w, r), (-r, h), (-r, -h))], float)
        for ax, deg, org in spin:
            a, org, k = math.radians(deg), np.array(org, float), 'xyz'.index(ax)
            p, q, z = (k + 1) % 3, (k + 2) % 3, v - np.array(org, float)
            z[:, p], z[:, q] = z[:, p] * math.cos(a) - z[:, q] * math.sin(a), z[:, p] * math.sin(a) + z[:, q] * math.cos(a)
            v = z + org
        f = kit.Plate(v, m)
        f.art, f.tone, f.plain, f.look, f.cut, f.seed, f.ends = None, 2, True, pc, (16, 16), 0, None
        self.p.add([f])


def turns(m=K, pitch=3, across=False):
    """A winding on something round: the wires, each a little darker below."""
    def p(k):
        def f(w, h):
            s = Sheet(w, h); q = (1, 0, -3) if pitch == 3 else (1, -2)
            for i in range(w if across else h):
                c = (m, max(0, min(8, k + q[i % len(q)])))
                s.rect(i, 0, i + 1, h, c) if across else s.rect(0, i, w, i + 1, c)
            return s
        return f
    return p


def banded(m=W, at=(), dark=2, across=False):
    """Something round with grooves turned into it (parts of its length)."""
    def p(k):
        def f(w, h):
            s = Sheet(w, h, (m, max(0, min(8, k)))); n = w if across else h
            for a in at:
                i = int(a * n)
                for j, v in ((i, dark), (i + 1, k + 1)): s.rect(j, 0, j + 1, h, (m, v)) if across else s.rect(0, j, w, j + 1, (m, min(8, v)))
            return s
        return f
    return p


def ribbed(m=G, b=2, pitch=8):
    """A pressed sheet."""
    def f(w, h):
        s = Sheet(w, h)
        for i in range(w if w >= h else h):
            k = (b + 1, b + 1, b, b, b, b - 1, b - 2, b)[i * 8 // pitch % 8]
            s.rect(i, 0, i + 1, h, (m, max(0, k))) if w >= h else s.rect(0, i, w, i + 1, (m, max(0, k)))
        return s
    return f


def picture(mat, tone, look):
    """The words of kit.py in this metal."""
    d = tone - 2
    if mat in ('lamp', 'phase'): return glow('lamp' if mat == 'lamp' else 'ion')
    if look == 'tread': return tread(G, 4)
    if mat in ('silver', 'bright'): return milled(W, 5 + d, 1, bolts=False)
    if mat == 'titan': return sheet(E, 6) if look == 'rail' else milled(E, 4 + d, 1, bolts=False)
    if mat == 'steel': return sheet(E, 5 + d)
    if mat == 'copper': return wind() if look == 'slit' else wind(True) if look == 'ribs' else sheet(K, 5 + d, .15, .3)
    if mat == 'rubber': return sheet('rubber', 4)
    if look == 'ribs': return ribbed(G, 2 + d)
    return cast(3 + d, 1) if mat == 'graphite' else flat(G, 0)


class Old(Work):
    """Modules written for kit.Mod, cast again."""

    def box(self, x0, y0, z0, x1, y1, z1, mat, tone=2, look='plate', faces=None, spin=None, cut=None, seed=0, **k):
        shine = mat if mat in ('lamp',) else 'ion' if mat == 'phase' else W
        own = {f: picture(v[0], v[1] if len(v) > 1 else tone, v[2] if len(v) > 2 else look) for f, v in (faces or {}).items()}
        return self.bar(x0, y0, z0, x1, y1, z1, picture(mat, tone, look), shine, spin, **own)
