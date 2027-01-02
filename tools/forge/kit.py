"""The workshop: hulls, openings and mechanisms of the machines (docs/design/industry.md). Everything is drawn by code, 32 x 32 to a
side. Positions on a side are in pixels of the block (16 to a side, halves allowed), x to the right and y down as one looks at it.
"""
import math

import numpy as np

from metal import D, MAT, Sheet, ramp, rgb

FACES = ('north', 'south', 'west', 'east', 'up', 'down')
SIDES = ('north', 'south', 'west', 'east')
OTHER = {'north': 'south', 'south': 'north', 'west': 'east', 'east': 'west', 'up': 'down', 'down': 'up'}
MAT['fire'] = ramp('2A0905 5E1206 A02307 D2430D EE6E19 F9992F FFC655 FFE696 FFF8DC')
MAT['heat'] = ramp('2B1211 431513 641712 8E1D12 BC2D15 DF4D1C F47C2E FDB25A FFE0A0')      # a resistor and what stands beside it
MAT['water'] = ramp('0C2036 12325A 1B4A82 2766A8 3C86C8 5CA4DD 86C1EC B4DBF6 E4F4FD')
MAT['lava'] = MAT['fire']
MAT['uu'] = ramp('220820 3C0F3A 5A1A55 7A2872 9A3A90 B857AC D284C6 E8B4DF FAE6F6')     # UU matter
MAT['oil'] = ramp('140E05 251A08 3B2A0D 564014 73581D 92742C B09345 CDB46C EADAA6')
MAT['uranium'] = ramp('0E1A06 1A300A 2B4C10 406B17 5A8D20 7BAE33 9FCB55 C6E48B EBF7CB')
MAT['cyan'] = ramp('06262B 0B3F47 125E69 1A8390 25A9B6 43CBD4 7BE2E6 B2F1F1 E6FDFC')
MAT['violet'] = ramp('12061F 200C36 33134F 4A1D6E 662C92 8340B2 A05CCB C08AE2 EBD8FA')
MAT['green'] = ramp('08201A 0E382D 175744 217A5E 2F9C78 4DBB95 7DD4B5 B2E8D4 E6F9F1')
MAT['yellow'] = ramp('2A2204 4C3F08 77640F A38A18 CDAE22 E9CB38 F6DF66 FCEE9E FFFBDD')
MAT['blue'] = ramp('0A1026 121C42 1D2E66 2A448E 3B5FB4 5A80D0 86A6E4 B6CCF3 E8F0FC')
TILT = (.12, .5, .42, .0)


# ------------------------------------------------------------------------------------------------ hulls
def frame(m='iron', k=5):
    s = Sheet(32, 32, (m, k))
    return s.bevel(0, 0, 32, 32, m, k)


def quarters(m='iron', b=6):
    """The basic hull: four riveted plates, a cross of shadow between them. Each plate stands a little differently in the light."""
    s = frame(m)
    s.rect(2, 2, 30, 30, (m, 2))
    for i, (x, y) in enumerate(((2, 2), (17, 2), (2, 17), (17, 17))):
        s.plate(x, y, x + 13, y + 13, m, b - (0 if i in (0, 3) else 1), TILT[i], gloss=.7)
        s.rivet(x + (2 if x < 9 else 9), y + (2 if y < 9 else 9), m, b)
    return s


def lid(m='iron', b=6):
    """Top and bottom of the basic hull: the plates end under a square lid."""
    s = quarters(m, b)
    s.rect(8, 8, 24, 24, (m, 2)).plate(9, 9, 23, 23, m, b, .3, gloss=.7)
    for x in (11, 19):
        for y in (11, 19):
            s.rivet(x, y, m, b)
    return s


def front(m='iron', b=6, tilt=.2, rivets=((4, 4), (26, 4), (4, 26), (26, 26))):
    """The working side: one sheet, for the one thing the machine does."""
    s = frame(m)
    s.rect(1, 1, 31, 31, (m, 2)).plate(2, 2, 30, 30, m, b, tilt, gloss=.8)
    for x, y in rivets:
        s.rivet(x, y, m, b - 1)
    return s


def cover(m='alloy', b=6, corners=5):
    """The advanced hull: one milled cross over four corner plates, no rivets, the screws lie under it."""
    s = frame(m)
    s.rect(2, 2, 30, 30, (m, 2))
    for i, (x, y) in enumerate(((2, 2), (22, 2), (2, 22), (22, 22))):
        s.plate(x, y, x + 8, y + 8, m, corners, TILT[i], gloss=.5)
    arm = lambda x, y: (2 <= x < 30 and 11 <= y < 21) or (11 <= x < 21 and 2 <= y < 30) or (abs(x - 15.5) + abs(y - 15.5) < 13.5 and 8 <= x < 24 and 8 <= y < 24)
    return shape(s, arm, m, b, .15)


def shape(s, inside, m, b=6, tilt=.2, gloss=.8, edge=True):
    """A sheet of any outline: light in slanted steps, its cut edge bright above and left, a shadow line round it."""
    R = MAT[m]
    pts = [(x, y) for y in range(s.h) for x in range(s.w) if inside(x, y)]
    x0, y0 = min(p[0] for p in pts), min(p[1] for p in pts)
    x1, y1 = max(p[0] for p in pts) + 1, max(p[1] for p in pts) + 1
    t = Sheet(s.w, s.h).plate(x0, y0, x1, y1, m, b, tilt, edge=0, gloss=gloss)
    have = set(pts)
    for x, y in pts:
        c = t.a[y, x, :3]
        if edge:
            up, left, down, right = (x, y - 1) not in have, (x - 1, y) not in have, (x, y + 1) not in have, (x + 1, y) not in have
            if up or left:
                c = R[min(8, b + 2 if up else b + 1)]
            elif down or right:
                c = R[max(0, b - 2 if down else b - 1)]
        s.put(x, y, tuple(int(v) for v in c))
    return s


HULLS = {
    'basic': dict(side=quarters, top=lid, bottom=lambda: lid(b=5), front=front),
    'advanced': dict(side=cover, top=cover, bottom=lambda: cover(b=5, corners=4), front=lambda: front('alloy', 6, .25, ())),
}


# ------------------------------------------------------------------------------------------------ on a side
def rim(s, x0, y0, x1, y1, m='iron', b=4, cut=2, w=2, foot=True):
    """A pressed collar round an opening (texels). Without a foot its lower corners are square."""
    X0, Y0, X1, Y1 = x0 - w, y0 - w, x1 + w, y1 + w
    for y in range(Y0, Y1):
        for x in range(X0, X1):
            dx, dy = min(x - X0, X1 - 1 - x), (min(y - Y0, Y1 - 1 - y) if foot else y - Y0)
            if dx + dy < cut:
                continue
            k = b + (2 if y == Y0 else 1 if x == X0 else -2 if y == Y1 - 1 else -1 if x == X1 - 1 else 0)
            s.put(x, y, (m, k))
    return s


def collar(s, X, Y, w, h, inside, m='iron', b=4, wide=2):
    """A pressed collar that follows the outline of an opening (texels)."""
    hole = {(x, y) for y in range(h) for x in range(w) if inside(x, y)}
    around = [(i, j) for i in range(-wide, wide + 1) for j in range(-wide, wide + 1) if i * i + j * j <= wide * wide + 1]
    for y in range(-wide, h + wide):
        for x in range(-wide, w + wide):
            if (x, y) in hole:
                continue
            near = [(i * i + j * j, i, j) for i, j in around if (x + i, y + j) in hole]
            if not near:
                continue
            q, _, _ = min(near)
            i, j = sum(n[1] for n in near), sum(n[2] for n in near)
            lit = i + j > 0     # the opening lies to the lower right: this side of the collar looks at the light
            outer = q > (wide - 1) ** 2 + 1 if wide > 1 else True
            s.put(X + x, Y + y, (m, b - 1 if outer else b + (0 if lit else 2)))
    return s


def round_(n):
    c = (n - 1) / 2
    return lambda x, y: math.hypot(x - c, y - c) <= n / 2


def ring(s, cx, cy, r0, r1, m, b):
    for y in range(s.h):
        for x in range(s.w):
            dx, dy = x + .5 - cx, y + .5 - cy
            q = math.hypot(dx, dy)
            if r0 <= q < r1:
                k = (-dx - dy) / max(q, .1)
                s.put(x, y, (m, b + (2 if k > .95 else 1 if k > .1 else 0 if k > -.8 else -1)))
    return s


def ladder(s, x, y, n, w=4, m='graphite', b=4, frame_='iron'):
    """A level glass behind a cage: n lights one above the other (texels)."""
    rim(s, x, y, x + w, y + n * 3 - 1, frame_, 4, 2, 1)
    for i in range(n):
        s.rect(x, y + i * 3, x + w, y + i * 3 + 2, (m, b)).rect(x, y + i * 3, x + w, y + i * 3 + 1, (m, b + 1))
        if i < n - 1:
            s.rect(x, y + i * 3 + 2, x + w, y + i * 3 + 3, (frame_, 3))
    return s


def guard(s, x0, y0, nx, ny, m='graphite', b=2, plate='iron', cell=2):
    """A punched guard: every other field is open."""
    x1, y1 = x0 + nx * cell, y0 + ny * cell
    s.rect(x0 - 1, y0 - 1, x1 + 1, y1 + 1, (plate, 3)).rect(x0 - 1, y1, x1 + 1, y1 + 1, (plate, 7))
    s.rect(x0, y0, x1, y1, (plate, 5))
    for j in range(ny):
        for i in range(nx):
            if (i + j) % 2 == 0:
                s.rect(x0 + i * cell, y0 + j * cell, x0 + (i + 1) * cell, y0 + (j + 1) * cell, (m, b))
    return s


def slits(s, x0, x1, ys, m='iron', b=5):
    """Louvres: a dark gap, its lower lip in the light."""
    for y in ys:
        s.rect(x0, y, x1, y + 1, (m, 0)).rect(x0, y + 1, x1, y + 2, (m, min(8, b + 2)))
    return s


def drawer(s, x0, y0, x1, y1, m='iron', b=5):
    """A drawer or door with a hand hold."""
    s.rect(x0 - 1, y0 - 1, x1 + 1, y1 + 1, (m, 1)).plate(x0, y0, x1, y1, m, b, .35, gloss=.7)
    c = (x0 + x1) // 2
    s.rect(c - 4, y0 + 2, c + 4, y0 + 3, (m, 1)).rect(c - 4, y0 + 3, c + 4, y0 + 5, ('graphite', 2)).rect(c - 4, y0 + 5, c + 4, y0 + 6, (m, 8))
    return s


# ------------------------------------------------------------------------------------------------ solids
class Box:
    """from, to in pixels of the block; a picture for each side that is seen; r = (axis, angle, origin); turn: degrees about the upright
    line through the middle of the block, after r."""

    def __init__(self, f, t, tex, r=None, turn=0):
        self.f, self.t, self.tex, self.r, self.turn = tuple(f), tuple(t), tex, r, turn


def extent(f, t, d):
    x, y, z = (t[i] - f[i] for i in range(3))
    return {'north': (x, y), 'south': (x, y), 'west': (z, y), 'east': (z, y), 'up': (x, z), 'down': (x, z)}[d]


def bar(f, t, m='iron', b=5, sides=FACES, r=None, tilt=.3, gloss=0, **own):
    """A solid piece of one material; every side is drawn at its own size. own: a picture for a side, or None to leave it open."""
    tex = {}
    for d in sides:
        if d in own:
            if own[d] is not None:
                tex[d] = own[d]
            continue
        w, h = (max(1, int(round(v * D))) for v in extent(f, t, d))
        k = b + (1 if d == 'up' else -1 if d == 'down' else 0)
        s = Sheet(w, h)
        if w > 2 and h > 2:
            s.plate(0, 0, w, h, m, k, tilt, gloss=gloss)
        else:
            s.rect(0, 0, w, h, (m, k))
            if h > 1: s.rect(0, 0, w, 1, (m, k + 1))
            elif w > 1: s.rect(0, 0, 1, h, (m, k + 1))
        tex[d] = s
    return Box(f, t, tex, r)


def nbar(u0, v0, u1, v1, z0, z1, m='iron', b=5, **k):
    """A bar placed as one looks at the front: u, v from its upper left corner, z into the block."""
    return bar((16 - u1, 16 - v1, z0), (16 - u0, 16 - v0, z1), m, b, **k)


def nbox(u0, v0, u1, v1, z0, z1, tex, r=None):
    return Box((16 - u1, 16 - v1, z0), (16 - u0, 16 - v0, z1), tex if isinstance(tex, dict) else {'north': tex}, r)


def solid(c, w=1, h=1):
    return Sheet(w, h, c)


def on_side(d, what):
    """Turns boxes (or a point) made for the front to another side. On the top the picture's upper edge is north."""
    ring_ = ['north', 'east', 'south', 'west']
    if d in ('up', 'down'):
        up = d == 'up'

        def pt(p): return (16 - p[0], 16 - p[2], 16 - p[1]) if up else (16 - p[0], p[2], p[1])
        name = {'north': d, 'south': OTHER[d], 'up': 'north' if up else 'south', 'down': 'south' if up else 'north', 'west': 'east', 'east': 'west'}
        axis = {'x': ('x', -1), 'y': ('z', -1 if up else 1), 'z': ('y', -1 if up else 1)}
    else:
        k = ring_.index(d)

        def pt(p):
            x, y, z = p
            for _ in range(k):
                x, z = 16 - z, x
            return x, y, z
        name = {q: ring_[(ring_.index(q) + k) % 4] if q in ring_ else q for q in FACES}
        axis = {'x': (('x', 1), ('z', 1), ('x', -1), ('z', -1))[k], 'y': ('y', 1), 'z': (('z', 1), ('x', -1), ('z', -1), ('x', 1))[k]}
    if not isinstance(what, list):
        return pt(what)
    out = []
    for b in what:
        p, q = pt(b.f), pt(b.t)
        n = Box([min(i, j) for i, j in zip(p, q)], [max(i, j) for i, j in zip(p, q)], {name[t]: f for t, f in b.tex.items()})
        if b.r:
            n.r = (axis[b.r[0]][0], b.r[1] * axis[b.r[0]][1], pt(b.r[2]))
        out.append(n)
    return out


def disc(size, paint):
    """A round picture of size texels: paint(radius 0..1, angle in turns, x, y) gives a colour or None."""
    f = Sheet(size, size)
    c = (size - 1) / 2
    for y in range(size):
        for x in range(size):
            k = paint(math.hypot(x - c, y - c) / (size / 2), math.atan2(y - c, x - c) / math.tau % 1, x, y)
            if k is not None:
                f.put(x, y, k)
    return f


def smear(f, behind=('graphite', 1)):
    """What the eye sees of a wheel at speed: the mean of each ring and of what lies behind its gaps. It does not turn: a picture of
    square pixels that is round must not show its corners."""
    out = Sheet(f.w, f.h)
    c = (f.w - 1) / 2
    rings = {}
    for y in range(f.h):
        for x in range(f.w):
            rings.setdefault(round(math.hypot(x - c, y - c)), []).append((x, y))
    for q, spots in rings.items():
        spots = [(x, y) for x, y in spots if math.hypot(x - c, y - c) <= f.w / 2]
        if not spots:
            continue
        px = np.array([f.a[y, x] for x, y in spots], float)
        px[px[:, 3] == 0, :3] = Sheet.col(behind)
        col = px[:, :3].mean(0)
        for x, y in spots:
            out.a[y, x] = (*np.round(col).astype(int), 255)
    return out


def drum(a0, a1, p, r, strips, axis='z', ends=None):
    """An eight-sided roller along an axis from a0 to a1 about p (the two other coordinates in the order x y z); strips: one picture for
    each of its sides, or one for all."""
    h = r * math.tan(math.pi / 8)
    get = lambda i: strips[i % len(strips)] if isinstance(strips, list) else strips
    out = []
    i = 'xyz'.index(axis)
    o = [j for j in range(3) if j != i]
    names = {0: ('west', 'east'), 1: ('down', 'up'), 2: ('north', 'south')}
    c = [0, 0, 0]
    c[i], c[o[0]], c[o[1]] = (a0 + a1) / 2, p[0], p[1]
    n = 0
    for ang in (0, 45):
        for j in (0, 1):
            f, t = [0, 0, 0], [0, 0, 0]
            f[i], t[i] = a0, a1
            f[o[j]], t[o[j]] = p[j] - r, p[j] + r
            f[o[1 - j]], t[o[1 - j]] = p[1 - j] - h, p[1 - j] + h
            s = names[o[j]]
            tex = {s[0]: get(n), s[1]: get(n + 4)}
            if ends is not None and ang == 0:
                for e in names[i]:
                    if ends.get(e): tex[e] = ends[e]
            out.append(Box(f, t, tex, (axis, 45, tuple(c)) if ang else None))
            n += 1
    return out


# ------------------------------------------------------------------------------------------------ things that play by themselves
class Anim:
    """A texture the game itself plays: it costs nothing for each machine."""
    all = {}

    def __init__(self, name, frames, ticks=2, blend=False):
        self.name, self.frames, self.ticks, self.blend = name, frames, ticks, blend
        self.w, self.h = frames[0].w, frames[0].h
        Anim.all[name] = self

    def cut(self, w, h, x=0, y=None):
        """A piece of it, in texels; without y from its foot."""
        y = self.h - h if y is None else y
        return Cut(self, [round(v, 4) for v in (x * 16 / self.w, y * 16 / self.h, (x + w) * 16 / self.w, (y + h) * 16 / self.h)])


class Cut:
    def __init__(self, anim, uv):
        self.anim, self.uv = anim, uv


def flames(w=32, h=16, n=16, seed=3, m='fire', power=1.0):
    """A coal fire: tongues that rise, split and go out over a bed of embers. The last frame runs into the first."""
    rng = np.random.default_rng(seed)
    k = 4
    base = rng.random((n, w // k + 1))
    out = []
    phase = rng.random(w // k + 1)
    for i in range(n):
        f = Sheet(w, h)
        top = np.array([.5 + .5 * math.sin(math.tau * (i / n * (1 + j % 2) + phase[j])) for j in range(w // k + 1)])
        for x in range(w):
            u = x / k
            j = int(u)
            a = u - j
            a = a * a * (3 - 2 * a)
            t = top[j] * (1 - a) + top[(j + 1) % len(top)] * a
            t2 = .5 + .5 * math.sin(math.tau * (x / w * 5 - i / n * 2 + phase[j % 3]))
            high = h * (.42 + .4 * t + .16 * t2) * power
            for y in range(h):
                v = h - 1 - y
                if v >= high:
                    continue
                q = 1 - v / high
                f.put(x, y, (m, int(2.2 + q * 6.4)))
        out.append(f)
    return out


def liquid(m, w=16, h=16, n=16, seed=1, bubbles=6, slow=1):
    """A liquid behind glass: lit from the left, bubbles on their way up."""
    rng = np.random.default_rng(seed)
    b = [(int(rng.integers(1, w - 1)), rng.random(), int(rng.integers(1, 3))) for _ in range(bubbles)]
    out = []
    for i in range(n):
        f = Sheet(w, h)
        for y in range(h):
            for x in range(w):
                k = 4 + (1 if (x + y * 2 + int(2 * math.sin(math.tau * (i / n + y / h)))) % 11 < 3 else 0) - (1 if y > h * .7 else 0)
                f.put(x, y, (m, k))
        for x, p, s in b:
            y = int((1 - (p + s * i / n) % 1) * (h + 2)) - 1
            f.put(x, y, (m, 7))
            f.put(x, y + 1, (m, 6))
        out.append(f)
    return out


# ------------------------------------------------------------------------------------------------ devices
class Part:
    """goods: it takes the look of what the machine works on (rig/Goods.java). {'of': work | piece | product | fluid, 'way': hot | cold | melt | grow}
    colours its white boxes; with 'at' and 'size' it has no boxes and shows one of the shapes of goods.py."""

    def __init__(self, name, boxes, pivot=(8, 8, 8), moves=(), light=None, show=None, detail=False, still=True, side='north', goods=None):
        self.name, self.boxes, self.pivot, self.moves = name, boxes, pivot, list(moves)
        self.light, self.show, self.detail, self.still, self.side, self.goods = light, show, detail, still, side, goods


class Device:
    all = {}

    def __init__(self, id, hull='basic', on='_on', states=None):
        self.id, self.hull, self.on_suffix, self.states = id, hull, on, states
        h = HULLS[hull]
        side = h['side']()
        self.faces = {'north': h['front'](), 'south': side, 'west': side, 'east': side, 'up': h['top'](), 'down': h['bottom']()}
        self.on, self.recesses, self.parts, self.air, self.extra = {}, {}, [], [], []
        self.spin, self.joint = None, None
        self.free = False       # it turns by itself: its pace does not follow the load (a flywheel)
        self.bare = False       # no casing of its own: it is made of its fixed boxes
        self.modes, self.of = None, None        # (property, {value: id of the device that shows it}); of: the block whose mode this is
        Device.all[id] = self

    def face(self, d, f, on=None):
        for k in (SIDES if d == 'sides' else d.split()):
            self.faces[k] = f
            if on is not None:
                self.on[k] = on
        return self

    def draw(self, d='north'):
        """The picture of a side, to draw on."""
        for k in d.split():
            self.faces[k] = f = self.faces[k].copy()
        return f

    def recess(self, d, x0, y0, x1, y1, depth, through=False):
        """An opening; its floor is what the picture of the side shows there. through: it has no floor, one looks into a room of the block."""
        self.recesses.setdefault(d, []).append((x0, y0, x1, y1, depth, through))
        return self

    def inset(self, d, x0, y0, x1, y1):
        """A piece of its own picture on the shared casing of a bank."""
        return self.recess(d, x0, y0, x1, y1, 0)

    def part(self, *a, **k):
        self.parts.append(Part(*a, **k))
        return self

    def fix(self, *boxes, side='north'):
        self.extra += [(b, side) for b in boxes]
        return self

    def window(self, d, x0, y0, x1, y1, depth, floor, open_=None, rim=('iron', 4, 2), on=None):
        """An opening (pixels) with its floor and its collar; open_(x, y) in texels of the opening says where one looks through when it
        is not square."""
        X, Y, w, h = int(x0 * D), int(y0 * D), int((x1 - x0) * D), int((y1 - y0) * D)
        f = self.draw(d)
        if rim:
            collar(f, X, Y, w, h, open_ or (lambda x, y: True), *rim)
        if open_:
            m = Sheet(w, h)
            for y in range(h):
                for x in range(w):
                    if open_(x, y):
                        continue
                    m.a[y, x] = f.a[Y + y, X + x]
            self.fix(*on_side(d, [nbox(x0, y0, x1, y1, .004, .03, m)]), side=d)
        f.paste(floor, X, Y)
        if on is not None:
            self.on[d] = self.on.get(d, f).copy().paste(on, X, Y)
        return self.recess(d, x0, y0, x1, y1, depth)

    def turn(self, name, boxes, pivot, axis, rate, same=1, blur=None, side='north', flat=False, **k):
        """A part that turns; blur are the boxes that take its place at speed (flat: a disc seen from the front, it stands still)."""
        mv = [{'do': 'spin', 'axis': axis, 'rate': rate, **({'same': same} if same > 1 else {})}] + k.pop('moves', [])
        self.part(name, boxes, pivot=pivot, moves=mv, side=side, **({'show': 'slow'} if blur else {}), **k)
        if blur:
            self.part(name + '_fast', blur, pivot=pivot, moves=([] if flat else [{**mv[0], 'rate': rate / 8}]) + mv[1:], side=side, show='fast', **{**k, 'still': False})
        return self

    def puff(self, kind, a, b=None, way=(0, 1, 0), rate=3, by='load', beat=0, at=0):
        self.air.append({'kind': kind, 'from': list(a), 'to': list(b or a), 'way': list(way), 'rate': rate, 'by': by, **({'beat': beat, 'at': at} if beat else {})})
        return self

    def mode(self, name, *devices):
        """The block shows another device for each value of one of its properties: its own look comes first. devices: value, device."""
        values = dict(zip(devices[::2], devices[1::2]))
        self.modes = (name, {v: d.id for v, d in values.items()})
        for d in values.values():
            if d is not self: d.of = self.id
        return self

    def body(self, up=1.2, down=2.4, warm=6, cool=14):
        """Seconds to full speed, to rest, to working heat, back to cold."""
        self.spin = (up, down, warm, cool)
        return self


#: casings that the blocks of a bank share: name -> picture(top, open edges)
JOINTS = {}
#: pictures for models that keep their own shape: path below textures/ -> picture
SKINS = {}


def arch(w, h, r):
    """Open below an arch of radius r at the corners (texels)."""
    def inside(x, y):
        dx, dy = max(r - x - .5, x + .5 - (w - r), 0), max(r - y - .5, 0)
        return dx * dx + dy * dy <= r * r + .5
    return inside


def heated(w, h, shades='a'):
    """White with a little shape: a light ramp gives it its colour."""
    return Sheet(w, h, 'ffffff')
