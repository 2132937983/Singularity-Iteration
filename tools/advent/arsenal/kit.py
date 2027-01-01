# SPDX-License-Identifier: Apache-2.0
"""The workshop of the things in the hand (docs/design/advent.md). A thing is a few groups of plain solids that move against each other;
its picture is painted here, two texels to a unit, with the metals of tools/forge. Units are sixteenths of a block: the grip at the
origin, the working end towards -z, y up, x to the right of the one who holds it. Output: assets/mio_icif/handheld/<name>.json and
textures/item/handheld/<name>.png, read by common.advent.hand.Rig.
"""
import io, json, math, pathlib, sys

import numpy as np
from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parents[3]
sys.path.insert(0, str(ROOT / 'tools/forge'))
from metal import MAT, ramp                                                # noqa: E402
import importlib.util                                                      # noqa: E402

_spec = importlib.util.spec_from_file_location('forge_kit', ROOT / 'tools/forge/kit.py')
_spec.loader.exec_module(importlib.util.module_from_spec(_spec))           # its colours join MAT

OUT = ROOT / 'src/main/resources/assets/mio_icif'
D = 2
MAT.update({
    'shell': ramp('3A1503 662A06 97430A BF5A0E DB7418 EE8C2C F7A74E FCC788 FFE9CB'),        # the orange housing of the electric tools
    'rubber': ramp('08090A 121416 1B1E21 24282C 2E3338 3A4046 4A5158 5E666E 7C858D'),
    'leather': ramp('1E0F07 341B0C 4B2913 60371B 754625 8A5733 A06C45 B8855E D3A883'),
    'carbon': ramp('07090A 0E1214 161B1E 1E2529 272F34 313B41 3E4A51 505E66 6D7C85'),       # nano: graphite plates
    'white': ramp('6C7478 98A1A5 BBC3C6 D2D8DA E2E6E8 EEF1F2 F6F8F8 FBFCFC FFFFFF'),        # quantum: ceramic
    'dark': ramp('0A0C10 12151B 1A1E26 232832 2D3440 394250 485364 5E6B7E 8492A6'),
    'diamond': ramp('0B3A3E 12595C 1C7C7E 2BA3A2 45C6C0 72DFD6 A2EFE6 CDF9F3 F4FFFE'),
    'iridium': ramp('4C5160 6E7486 9198AA ADB4C4 C3C9D6 D6DBE5 E6E9F0 F3F5F9 FFFFFF'),
    'crimson': ramp('1E0406 380709 560B0F 741218 921B20 AE2A2C C8463F DE7466 F4B5A6'),
    'navy': ramp('0A1026 121C42 1D2E66 2A448E 3B5FB4 5A80D0 86A6E4 B6CCF3 E8F0FC'),
    'paper': ramp('7A715F A0967F BFB59C D4CBB4 E4DCC8 EFE9D9 F7F3E8 FCFAF3 FFFFFF'),
    'tape': ramp('3B3A12 5E5C1C 86822A AAA43A C6BF4E DAD46C E9E492 F4F0BC FFFDE6'),
})
UP, FRONT = np.array([0., 1, 0]), np.array([0., 0, -1])


def T(by, do, k, lo=None, hi=None, e=None, w=None):
    """A track: the channel `by` moves along x y z or turns round a (x) b (y) c (z), by k units or degrees. w: a second channel weakens it."""
    o = {'by': by, 'do': do, 'k': k}
    if lo is not None:
        o.update(lo=lo, hi=hi)
    if e:
        o['e'] = e
    if w:
        o['with'] = w
    return o


def turn(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz))
    X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]])
    Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]])
    Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X


# ------------------------------------------------------------------------------------------------ painting one face
class Face:
    """One face: a[row][col]; rows run from the first end of the solid to the second. lit: which edge is the upper one."""

    def __init__(self, w, h, normal, du, dv):
        self.w, self.h, self.n, self.du, self.dv = max(1, w), max(1, h), normal, du, dv
        self.a = np.zeros((self.h, self.w, 3), np.uint8)
        up = FRONT if abs(normal[1]) > .8 else UP
        s, t = float(np.dot(du, up)), float(np.dot(dv, up))
        self.lit = ('right' if s > 0 else 'left') if abs(s) > abs(t) else ('bottom' if t > 0 else 'top')

    def put(self, x, y, m, k):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.a[y, x] = MAT[m][max(0, min(8, int(k)))]

    def base(self, m, b, edge, seed):
        b += 1 if self.n[1] > .7 else -1 if self.n[1] < -.7 else 0
        self.b, self.m = b, m
        w, h = self.w, self.h
        for y in range(h):
            for x in range(w):
                t = (x / max(1, w) + y / max(1, h) * .62) / 1.62
                self.put(x, y, m, b + (1 if t < .28 + seed * .2 else 0))
        if edge and min(w, h) >= 3:
            far = {'left': 'right', 'right': 'left', 'top': 'bottom', 'bottom': 'top'}[self.lit]
            for side, k in ((self.lit, 2), (far, -2)) + tuple((s, 0) for s in ()):
                self.line(side, b + k)
            for side in {'left', 'right', 'top', 'bottom'} - {self.lit, far}:
                self.line(side, b + (1 if side in ('left', 'top') else -1), 1)
        elif edge and max(w, h) >= 2 and min(w, h) == 2:
            self.line(self.lit, b + 1)
        return self

    def line(self, side, k, skip=0):
        w, h = self.w, self.h
        if side in ('left', 'right'):
            for y in range(skip, h - skip):
                self.put(0 if side == 'left' else w - 1, y, self.m, k)
        else:
            for x in range(skip, w - skip):
                self.put(x, 0 if side == 'top' else h - 1, self.m, k)

    def side(self):
        n = self.n
        i = int(np.argmax(np.abs(n)))
        return ('r' if n[0] > 0 else 'l') if i == 0 else ('u' if n[1] > 0 else 'd') if i == 1 else ('b' if n[2] > 0 else 'f')


def _rows(f, p0, p1):
    return range(int(round(p0 * f.h)), max(int(round(p0 * f.h)) + 1, int(round(p1 * f.h))))


def deco(f, d, cap):
    kind, a = d[0], d[1:]
    sides = a[-1] if a and isinstance(a[-1], str) and set(a[-1]) <= set('udlrfb') and a[-1] else None
    if sides:
        a = a[:-1]
        if f.side() not in sides:
            return
    elif cap:
        return
    m, b, w, h = f.m, f.b, f.w, f.h
    if kind == 'ribs':                                   # a grip: grooves across
        step = a[0] if a else 3
        for y in range(1, h - 1):
            if y % step == step - 1:
                for x in range(w):
                    f.put(x, y, m, b - 2)
            elif y % step == 0:
                for x in range(w):
                    f.put(x, y, m, b + 1)
    elif kind == 'flutes':                               # grooves along
        for x in range(w):
            if x % 2:
                for y in range(h):
                    f.put(x, y, m, b - 2)
    elif kind == 'seam':
        y = min(h - 2, int(round(a[0] * h)))
        for x in range(w):
            f.put(x, y, m, b - 3); f.put(x, y + 1, m, b + 2)
    elif kind == 'rivets':
        for x, y in ((1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2)):
            if w >= 4 and h >= 4:
                f.put(x, y, m, b - 3)
    elif kind == 'band':                                 # another metal, from p0 to p1
        for y in _rows(f, a[0], a[1]):
            for x in range(w):
                f.put(x, y, a[2], a[3] + (1 if y == _rows(f, a[0], a[1])[0] else 0) + (1 if f.n[1] > .7 else 0))
    elif kind == 'vent':                                 # slots across
        for y in _rows(f, a[0], a[1]):
            if (y - int(round(a[0] * h))) % 2 == 0:
                for x in range(1, w - 1):
                    f.put(x, y, 'graphite', 1)
            else:
                for x in range(1, w - 1):
                    f.put(x, y, m, b + 1)
    elif kind == 'slot':                                 # one long opening along
        for y in _rows(f, a[0], a[1]):
            f.put(w // 2, y, 'graphite', 0)
            if w % 2 == 0:
                f.put(w // 2 - 1, y, 'graphite', 1)
    elif kind == 'hex':                                  # the lattice of the nano lattice work
        for y in range(h):
            for x in range(w):
                if (x + (y // 2) * 2) % 4 == 0 and y % 2 == 0 or (x + (y // 2) * 2) % 4 == 2 and y % 2:
                    f.put(x, y, m, b - 2)
    elif kind == 'wrap':                                 # leather, wound at a slant
        for y in range(h):
            for x in range(w):
                k = (x + y) % 4
                f.put(x, y, m, b + (1 if k == 0 else -2 if k == 3 else 0))
    elif kind == 'grain':                                # wood, along
        rng = np.random.default_rng(a[0] if a else 3)
        for x in range(w):
            k = int(rng.integers(-1, 2))
            for y in range(h):
                if rng.random() < .12:
                    k = int(rng.integers(-1, 2))
                f.put(x, y, m, b + k)
    elif kind == 'coil':                                 # wire, turn by turn
        for y in range(h):
            for x in range(w):
                f.put(x, y, m, b + (2 if y % 2 == 0 else -2))
    elif kind == 'dish':                                 # a hollow end
        for y in range(1, h - 1):
            for x in range(1, w - 1):
                f.put(x, y, a[0] if a else 'graphite', 1)
    elif kind == 'panel':                                # a sunk plate, p0..p1 along, inset across
        R = _rows(f, a[0], a[1])
        q = a[2] if len(a) > 2 else 1
        for y in R:
            for x in range(q, w - q):
                e = y == R[0] or x == q
                f.put(x, y, m, b - 2 if e else b + 2 if y == R[-1] or x == w - q - 1 else b - 1)
    elif kind == 'stripes':                              # a warning
        for y in _rows(f, a[0], a[1]):
            for x in range(w):
                f.put(x, y, 'yellow' if (x + y) % 4 < 2 else 'graphite', 5 if (x + y) % 4 < 2 else 1)
    elif kind == 'keys':
        for y in range(1, h - 1, 2):
            for x in range(1, w - 1, 2):
                f.put(x, y, a[0] if a else 'graphite', a[1] if len(a) > 1 else 3)
    elif kind == 'tag':                                  # one small patch: u, v (0..1), width, height, metal, level
        x0, y0 = int(round(a[0] * (w - a[2]))), int(round(a[1] * (h - a[3])))
        for y in range(y0, y0 + a[3]):
            for x in range(x0, x0 + a[2]):
                f.put(x, y, a[4], a[5])
    elif kind == 'edge':                                 # a ground edge: the last texels towards one end shine
        for y in _rows(f, a[0], a[1]):
            for x in range(w):
                f.put(x, y, m, 8 if y % 3 else 7)
    elif kind == 'fade':                                 # darker towards the second end: soot, oil
        for y in range(h):
            k = int(y / h * (a[0] + .99))
            for x in range(w):
                if k:
                    f.put(x, y, m, b - k)
    else:
        raise KeyError(kind)


# ------------------------------------------------------------------------------------------------ a thing
class Thing:
    def __init__(self, name, hold, **motor):
        self.name, self.hold, self.motor = name, hold, motor
        self.groups, self.order, self.sockets = {}, [], {}
        self.images, self.seed = {}, sum(map(ord, name))
        self.g('body')

    def g(self, name, at=(0, 0, 0), move=(), of='body', show=None, belt=None, hot=False):
        o = {'name': name}
        if name != 'body':
            o['in'] = of
        if any(at):
            o['at'] = [round(v, 3) for v in at]
        if move:
            o['move'] = list(move)
        if show:
            o['show'] = {'by': show[0], 'lo': show[1], 'hi': show[2]}
        if belt:
            o['belt'] = belt
        if hot:
            o['hot'] = True
        o['solids'] = []
        self.groups[name] = o
        self.order.append(name)
        return self

    def cord(self, a, b, r, by, on, off=None, e=None):
        """A line of light between two points of the thing (.at), wherever they are."""
        g = f'cord{len(self.order)}'
        self.g(g)
        self.groups[g].update({'from': a, 'to': b})
        return self.lamp(-r, -r, -1, r, r, 0, by, on, off, g, e=e, axis='z')

    def at(self, name, x, y, z, g='body'):
        self.sockets[name] = [g, x, y, z]
        return self

    # ---- solids
    def loft(self, A, B, m, g='body', lv=5, d=(), edge=True, hide='', lamp=None):
        """Two rings of corners; hide: letters of the sides nobody sees (by where they look: u d l r f b)."""
        A, B = np.array(A, float), np.array(B, float)
        n = len(A)
        mid = (A.mean(0) + B.mean(0)) / 2
        axis = B.mean(0) - A.mean(0)
        L = float(np.linalg.norm(axis)) or 1
        faces, mask = [], 0
        tall = max(1, int(math.ceil(max(np.linalg.norm((B[i] + B[(i + 1) % n] - A[i] - A[(i + 1) % n]) / 2) for i in range(n)) * D - .01)))
        for i in range(n):
            j = (i + 1) % n
            wide = max(1, int(math.ceil(max(np.linalg.norm(A[j] - A[i]), np.linalg.norm(B[j] - B[i])) * D - .01)))
            nrm = np.cross(B[j] - A[i], B[i] - A[j])
            nrm = nrm / (np.linalg.norm(nrm) or 1)
            du = A[j] - A[i] + B[j] - B[i]
            f = Face(wide, tall, nrm, du / (np.linalg.norm(du) or 1), axis / L)
            if f.side() in hide and abs(nrm).max() > .9:
                mask |= 1 << i
            self._paint(f, m, lv, edge, d, False, lamp)
            faces.append(f.a)
        nums = [v for ring in (A, B) for p in ring for v in (round(float(x) * 100) for x in p)]
        uv = [self._image(np.concatenate(faces, 1)), tall] + [f.shape[1] for f in faces]
        caps = []
        for r, ring in enumerate((A, B)):
            ex, other = ring[1] - ring[0], ring[2] - ring[1]
            if np.linalg.norm(ex) < .02 or np.linalg.norm(other) < .02:
                caps.append(None); mask |= 1 << n + r
                continue
            ex = ex / np.linalg.norm(ex)
            ey = other - ex * np.dot(other, ex)
            ey /= np.linalg.norm(ey)
            px, py = (ring - ring[0]) @ ex, (ring - ring[0]) @ ey
            f = Face(int(math.ceil((px.max() - px.min()) * D - .01)), int(math.ceil((py.max() - py.min()) * D - .01)), (-1 if r == 0 else 1) * axis / L, ex, ey)
            if f.side() in hide and abs(f.n).max() > .9:
                mask |= 1 << n + r
                caps.append(None)
                continue
            self._paint(f, m, lv, edge, d, True, lamp)
            caps.append(self._image(f.a))
        solid = [n, mask, *nums, uv, caps]
        grp = self.groups[g]
        if lamp is None:
            grp['solids'].append(solid)
        else:
            key = {'by': lamp[0], 'on': lamp[1]} if lamp[0] else {'on': lamp[1]}
            if len(lamp) > 2:
                key['off'] = lamp[2]
            if len(lamp) > 3:
                key.update(lamp[3])
            for have in grp.setdefault('lamps', []):
                if {k: v for k, v in have.items() if k != 'solids'} == key:
                    have['solids'].append(solid)
                    break
            else:
                grp['lamps'].append({**key, 'solids': [solid]})
        return self

    def _paint(self, f, m, b, edge, d, cap, lamp):
        if lamp is not None:
            f.a[:] = 255
            if m != 'flat' and min(f.w, f.h) >= 3:
                f.m = 'clear'
                f.line({'left': 'right', 'right': 'left', 'top': 'bottom', 'bottom': 'top'}[f.lit], 5)
            f.m, f.b = 'clear', 7
        else:
            f.base(m, b, edge, (self.seed * 7 % 11) / 11)
        for x in d:
            deco(f, x, cap)

    def _image(self, a):
        key = (a.shape, a.tobytes())
        if key not in self.images:
            self.images[key] = a
        return key

    def box(self, x0, y0, z0, x1, y1, z1, m, g='body', axis=None, taper=None, rot=None, about=None, shift=(0, 0), **kw):
        """taper: the cross-section of the far end (front, top, right) against the near one, (w, h). shift: that end stands aside by this much."""
        lo, hi = np.array([x0, y0, z0], float), np.array([x1, y1, z1], float)
        size = hi - lo
        axis = axis or 'zyx'[int(np.argmax([size[2], size[1] - .01, size[0] - .02]))]
        d, u = {'z': (FRONT, UP), 'y': (UP, FRONT), 'x': (np.array([1., 0, 0]), UP)}[axis]
        r = np.cross(d, u)
        c = (lo + hi) / 2
        half = lambda v: float(np.dot(np.abs(v), size)) / 2
        ring = lambda s, tx=1., ty=1., sx=0., sy=0.: [c + d * half(d) * s + r * (half(r) * a * tx + sx) + u * (half(u) * e * ty + sy) for a, e in ((-1, 1), (1, 1), (1, -1), (-1, -1))]
        A, B = ring(-1), ring(1, *(taper or (1, 1)), *shift)
        return self._turned(A, B, rot, about if about is not None else c, m, g, kw)

    def slab(self, x0, y0, z0, x1, y1, z1, m, cut=1., g='body', axis=None, taper=(1, 1), rot=None, about=None, shift=(0, 0), **kw):
        """A box with its four long edges cut off: the shape of a pressed or moulded housing."""
        lo, hi = np.array([x0, y0, z0], float), np.array([x1, y1, z1], float)
        size = hi - lo
        axis = axis or 'zyx'[int(np.argmax([size[2], size[1] - .01, size[0] - .02]))]
        d, u = {'z': (FRONT, UP), 'y': (UP, FRONT), 'x': (np.array([1., 0, 0]), UP)}[axis]
        r, c = np.cross(d, u), (lo + hi) / 2
        half = lambda v: float(np.dot(np.abs(v), size)) / 2
        hr, hu, hd = half(r), half(u), half(d)
        q = lambda s, tx, ty, sx, sy: [c + d * hd * s + r * (a * tx + sx) + u * (e * ty + sy) for a, e in (
            (-hr + cut, hu), (hr - cut, hu), (hr, hu - cut), (hr, -hu + cut), (hr - cut, -hu), (-hr + cut, -hu), (-hr, -hu + cut), (-hr, hu - cut))]
        return self._turned(q(-1, 1, 1, 0, 0), q(1, *taper, *shift), rot, about if about is not None else c, m, g, kw)

    def rod(self, a, b, r0, m, r1=None, n=8, g='body', rot=None, about=None, phase=0., **kw):
        """A round bar between two points (n flat sides); r1: the radius of its second end."""
        a, b = np.array(a, float), np.array(b, float)
        d = (b - a) / np.linalg.norm(b - a)
        u = FRONT if abs(d[1]) > .9 else UP
        r = np.cross(d, u)
        r /= np.linalg.norm(r)
        u = np.cross(r, d)
        ring = lambda p, q: [p + q * (u * math.cos(t) + r * math.sin(t)) for t in ((i - .5 + phase) * 2 * math.pi / n for i in range(n))]
        return self._turned(ring(a, r0), ring(b, r0 if r1 is None else r1), rot, about if about is not None else (a + b) / 2, m, g, kw)

    def _turned(self, A, B, rot, about, m, g, kw):
        A, B = np.array(A, float), np.array(B, float)
        if rot:
            R, o = turn(*rot), np.array(about, float)
            A, B = (A - o) @ R.T + o, (B - o) @ R.T + o
        return self.loft(A, B, m, g, **kw)

    def lamp(self, x0, y0, z0, x1, y1, z1, by, on, off=None, g='body', e=None, shape='box', **kw):
        """A light: by which channel, its colour on and off (hex). e: dict(lo, hi) or dict(e='pulse', hi=turns a second)."""
        how = (by, on) + ((off,) if off or e else ()) + ((e,) if e else ())
        if off is None and e:
            how = (by, on, on, e)
        return self.box(x0, y0, z0, x1, y1, z1, kw.pop('m', 'clear'), g, lamp=how, **kw)

    def lamprod(self, a, b, r0, by, on, off=None, g='body', e=None, **kw):
        how = (by, on, off or on) + ((e,) if e else ())
        return self.rod(a, b, r0, kw.pop('m', 'clear'), g=g, lamp=how, **kw)

    # ---- output
    def pack(self):
        """Every picture once, the tall ones first, on shelves of the smallest sheet that holds them."""
        todo = sorted(self.images.items(), key=lambda e: (-e[1].shape[0], -e[1].shape[1]))
        for w, h in ((32, 32), (64, 32), (64, 64), (128, 64), (128, 128), (256, 128), (256, 256)):
            at, shelves, y, ok = {}, [], 0, True
            for key, a in todo:
                H, W = a.shape[:2]
                if W > w:
                    ok = False; break
                for s in shelves:
                    if s[1] >= H and s[2] + W <= w:
                        at[key] = (s[2], s[0]); s[2] += W
                        break
                else:
                    if y + H > h:
                        ok = False; break
                    shelves.append([y, H, W]); at[key] = (0, y); y += H
            if ok:
                sheet = np.zeros((h, w, 4), np.uint8)
                for key, a in todo:
                    x, yy = at[key]
                    sheet[yy:yy + a.shape[0], x:x + a.shape[1], :3] = a
                    sheet[yy:yy + a.shape[0], x:x + a.shape[1], 3] = 255
                return w, h, at, sheet
        raise SystemExit(f'{self.name}: the picture is too big')

    def write(self):
        w, h, at, sheet = self.pack()

        def fix(solid):
            (key, *wide), caps = solid[-2], solid[-1]
            return [int(v) for v in (*solid[:-2], *at[key], *wide, *(x for c in caps for x in (at[c] if c else (0, 0))))]
        groups = []
        for name in self.order:
            o = dict(self.groups[name])
            o['solids'] = [fix(s) for s in o['solids']]
            if 'lamps' in o:
                o['lamps'] = [{**l, 'solids': [fix(s) for s in l['solids']]} for l in o['lamps']]
            groups.append(o)
        doc = {'size': [w, h], 'hold': self.hold, 'groups': groups}
        if self.motor:
            doc['motor'] = self.motor
        if self.sockets:
            doc['sockets'] = self.sockets
        buf = io.BytesIO()
        Image.fromarray(sheet).save(buf, 'PNG', optimize=True)
        return json.dumps(doc, separators=(',', ':')) + '\n', buf.getvalue(), sum(len(o['solids']) + sum(len(l['solids']) for l in o.get('lamps', ())) for o in groups)
