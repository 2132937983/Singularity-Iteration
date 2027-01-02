"""
PROJECT BASTION II: what a base is built of. The same files as the equipment (ArmsModel), the same metal as the machines (tools/forge/metal.py),
32 texels to a block. python3 tools/lattice/parts.py [names]

Three sizes of detail everywhere: the body of a thing says what it does, its plates say how it was put together, its seams say how large a man is.
Graphite carries, silver covers, what is black is open. A lamp sits in a housing; a thing that moves shows what it runs on.
"""
import os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, '..', 'bastion'))
from foundry import *
import asset, numpy as np
OUT = os.path.join(HERE, '..', '..', 'build/lattice/assets')
DONE = {}


# ------------------------------------------------------------------------------------------------ sheets
def clad(m=W, b=5, cut=(64, 32), off=True, soft=1, lap=True):
    """A wall of plates: courses, each shifted by half a plate; an edge that catches light, a joint one can put a finger in."""
    def f(w, h):
        s = Sheet(w, h, (m, 1))
        rows = max(1, round(h / cut[1]))
        ys = [round(i * h / rows) for i in range(rows + 1)]
        for r in range(rows):
            n = max(1, round(w / cut[0]))
            xs = [round(i * w / n) for i in range(n + 1)]
            if off and r % 2 and n > 1:
                d = w // n // 2
                xs = [0] + [x + d for x in xs[:-1]] + [w]
            for c in range(len(xs) - 1):
                x0, x1, y0, y1 = xs[c], xs[c + 1], ys[r], ys[r + 1]
                k = b - (1 if (r * 5 + c * 3) % 7 == 2 and lap else 0)
                for y in range(y0, y1):
                    for x in range(x0, x1):
                        t = (y - y0) / max(1, y1 - y0)
                        s.put(x, y, (m, min(8, k + (1 if soft and t < .34 else 0))))
                if x1 - x0 > 3 and y1 - y0 > 3:
                    s.rect(x0, y0, x1, y0 + 1, (m, min(8, k + 3))).rect(x0, y0 + 1, x0 + 1, y1, (m, min(8, k + 2)))
                    s.rect(x0, y1 - 1, x1, y1, (m, max(0, k - 4))).rect(x1 - 1, y0 + 1, x1, y1 - 1, (m, max(0, k - 3)))
        return s
    return f


def field(m=W, b=5, rim=4, deep=1, inner=None):
    """A frame that stands, a field that lies back. Corners cut."""
    im, ib = inner or (m, b)
    def f(w, h):
        s = clad(m, b, (999, 999))(w, h)
        if min(w, h) < rim * 2 + 6: return s
        c = 3
        for y in range(rim, h - rim):
            for x in range(rim, w - rim):
                d = min(x - rim, w - rim - 1 - x) + min(y - rim, h - rim - 1 - y)
                if d < c: continue
                top = y == rim or d == c and y < h / 2
                low = y == h - rim - 1 or d == c and y >= h / 2
                k = ib - 2 - deep if top or x == rim else ib + 1 if low or x == w - rim - 1 else ib - (0 if y > h * .4 else -0)
                s.put(x, y, (im, max(0, min(8, k))))
        return s
    return f


def grille(m=G, b=3, pitch=6, across=True, rim=3):
    """Blades with a dark behind."""
    def f(w, h):
        s = clad(m, b, (999, 999), soft=0)(w, h)
        L = h if across else w
        for i in range(rim, L - rim):
            k = (i - rim) % pitch
            v = (G, 0) if k < pitch * .45 else (m, min(8, b + 2)) if k < pitch * .45 + 1 else (m, b)
            s.rect(rim, i, w - rim, i + 1, v) if across else s.rect(i, rim, i + 1, h - rim, v)
        return s
    return f


def mesh(w, h):
    """A grating to walk on: bars with nothing between them (dark)."""
    s = Sheet(w, h, (G, 0))
    for y in range(h):
        for x in range(w):
            if x % 16 in (0, 1) or y % 16 in (0, 1): s.put(x, y, (G, 5 if x % 16 == 0 or y % 16 == 0 else 3))
            elif y % 4 == 0: s.put(x, y, (G, 4))
    return s


DIGITS = {c: [int(r, 2) for r in v.split()] for c, v in {
    '0': '01110 10001 10011 10101 11001 10001 01110', '1': '00100 01100 00100 00100 00100 00100 01110', '2': '01110 10001 00001 00110 01000 10000 11111',
    '3': '11110 00001 00001 01110 00001 00001 11110', '4': '00010 00110 01010 10010 11111 00010 00010', '5': '11111 10000 11110 00001 00001 10001 01110',
    '6': '00110 01000 10000 11110 10001 10001 01110', '7': '11111 00001 00010 00100 01000 01000 01000', '8': '01110 10001 10001 01110 10001 10001 01110', '9': '01110 10001 10001 01111 00001 00010 01100'}.items()}


def number(t, size, base, ink=(G, 4)):
    """Figures let into the sheet: only where a place has a number."""
    def f(w, h):
        s = base(w, h)
        x0, y0 = (w - (6 * len(t) - 1) * size) // 2, (h - 7 * size) // 2
        for i, c in enumerate(t):
            for r in range(7):
                for q in range(5):
                    if DIGITS[c][r] >> (4 - q) & 1: s.rect(x0 + (i * 6 + q) * size, y0 + r * size, x0 + (i * 6 + q + 1) * size, y0 + (r + 1) * size, ink)
        return s
    return f


SIL, SIL2, STL = clad(W, 5), clad(W, 5, (32, 32)), clad(E, 4, (48, 32))
GRA, GRA2 = clad(G, 3, (64, 32), soft=0), clad(G, 2, (32, 64), soft=0)
LAMP, ICE = glow('lamp'), glow('ion')
DARK = flat(G, 0)
BACK = clad(G, 4, (64, 32), soft=0)                            # what a wall shows to the other side: plates as large as those of the hull, in graphite
M = {}


def part(f):
    M[f.__name__] = f
    return f


class P(Work):
    def __init__(self, name):
        super().__init__(name)
        self.part('body')

    def bar(self, x0, y0, z0, x1, y1, z1, pic=None, mat=W, spin=None, **own):
        if mat == W and pic is LAMP: mat = 'lamp'
        if mat == W and pic is ICE: mat = 'ion'
        return super().bar(x0, y0, z0, x1, y1, z1, pic, mat, spin, **own)


# ------------------------------------------------------------------------------------------------ what carries
@part
def col_mid(m):                                                  # 2.5 x 4 x 2.5: a graphite core, four silver corners, a channel on each side
    m.bar(-14, 0, -14, 14, 64, 14, GRA, top=None, under=None)
    for x in (-1, 1):
        for z in (-1, 1):
            a, b = sorted((x * 8, x * 20)); c, d = sorted((z * 8, z * 20))
            m.bar(a, 1, c, b, 63, d, clad(W, 5, (24, 64)))
    for s in (-1, 1):
        m.bar(-5, 4, s * 14 - (2 if s > 0 else -1), 5, 60, s * 14 + (1 if s > 0 else 2) - (0 if s > 0 else 2), GRA2)
        m.bar(s * 15 - 2, 20, -5, s * 15 + 2, 24, 5, clad(E, 4)); m.bar(s * 15 - 2, 40, -5, s * 15 + 2, 44, 5, clad(E, 4))


@part
def col_base(m):
    m.bar(-26, 0, -26, 26, 10, 26, GRA)
    m.bar(-23, 10, -23, 23, 24, 23, clad(W, 4, (46, 999)))
    m.bar(-17, 24, -17, 17, 32, 17, GRA)
    for x in (-1, 1):
        for z in (-1, 1):
            a, b = sorted((x * 9, x * 21)); c, d = sorted((z * 9, z * 21))
            m.bar(a, 24, c, b, 32, d, clad(W, 5))


@part
def col_lit(m):                                                  # the same with a lamp in the channel in front and behind
    col_mid(m)
    for s in (-1, 1): m.bar(-2, 6, *sorted((s * 14.5, s * 16)), 2, 58, s * 16 if s > 0 else -14.5, LAMP) if False else m.bar(-2, 6, 14.5 if s > 0 else -16, 2, 58, 16 if s > 0 else -14.5, LAMP)


@part
def haunch(m):                                                   # from the head of a column out into the hall, +z: three steps of 22.5
    m.bar(-18, 0, -20, 18, 40, 20, clad(W, 5, (36, 40)), left=GRA, right=GRA)
    m.bar(-10, -2, -14, 10, 60, 14, GRA)
    for i, (z, y, a) in enumerate(((12, 18, 22.5), (40, 36, 45), (76, 50, 67.5))):
        m.bar(-12, y - 14, z - 4, 12, y + 30, z + 24, GRA, spin=('x', a, (0, y, z)))
        m.bar(-16, y - 10, z + 18, 16, y + 26, z + 26, clad(W, 5, (32, 40)), spin=('x', a, (0, y, z)))


@part
def girder(m):                                                   # 4 long (x), 2 high: a box with webs; the under side is plated
    m.bar(-32, 4, -7, 32, 28, 7, field(G, 3, 5), top=None, under=None)
    m.bar(-32, 0, -12, 32, 5, 12, clad(W, 5, (64, 99))); m.bar(-32, 27, -12, 32, 32, 12, clad(W, 5, (64, 99)))
    for x in (-30, -11, 9, 28): m.bar(x, 5, -10, x + 2, 27, 10, clad(E, 4))


@part
def girder_lit(m):                                               # the same with a line of light under it
    girder(m)
    m.bar(-30, -3, -5, 30, 0, 5, GRA2); m.bar(-29, -3.6, -2.5, 29, -3, 2.5, LAMP)


@part
def rafter(m):                                                   # 4 long (z), for spans: two chords and crossed webs in between
    for y in (0, 34): m.both(3, y, -32, 8, y + 6, 32, clad(W if y == 0 else E, 5, (99, 64)))
    for z in (-32, -2, 28): m.bar(-8, 6, z, 8, 34, z + 4, GRA2)
    for s, a in ((-15, 45), (15, -45)): m.bar(-3, 0, s - 2, 3, 38, s + 2, GRA2, spin=('x', a, (0, 20, s)))


# ------------------------------------------------------------------------------------------------ what covers
@part
def wall_a(m):                                                   # 4 x 4, 1 deep, front +z: kick plate, body, a shadow joint at the height of a hand
    m.bar(-32, 0, -8, 32, 64, 2, DARK, left=None, right=None, back=BACK)
    m.bar(-31, 0, 2, 31, 7, 7, GRA)
    m.bar(-31, 8, 2, 31, 30, 6, clad(W, 5, (62, 44)))
    m.bar(-31, 33, 2, 31, 63, 5, clad(W, 5, (41, 60)))


@part
def wall_b(m):                                                   # a service wall: blades between two covers
    m.bar(-32, 0, -8, 32, 64, 1, DARK, left=None, right=None, back=BACK)
    m.bar(-31, 0, 1, 31, 7, 7, GRA)
    m.both(13, 8, 1, 31, 63, 6, clad(W, 5, (36, 36)))
    m.bar(-12, 10, 1, 12, 61, 3, grille(G, 3, 6))


@part
def wall_c(m):                                                   # a wall with a lamp standing in a deep slot
    m.bar(-32, 0, -8, 32, 64, 0, DARK, left=None, right=None, back=BACK)
    m.bar(-31, 0, 0, 31, 7, 7, GRA)
    m.both(6, 8, 0, 31, 63, 6, clad(W, 5, (50, 55)))
    m.both(3.5, 8, 0, 5, 63, 4, GRA2); m.bar(-1.5, 11, 0, 1.5, 60, 1.5, LAMP)


@part
def wall_g(m):                                                   # graphite, deep ribs: what stands behind
    m.bar(-32, 0, -8, 32, 64, 2, clad(G, 2, (64, 64), soft=0), left=None, right=None, back=BACK)
    for x in (-32, -12, 8, 28): m.bar(x, 0, 2, x + 4, 64, 7, clad(G, 3, (99, 64)))


@part
def parapet(m):                                                  # 4 x 1: the edge of an upper floor
    m.bar(-32, 0, -6, 32, 16, 4, clad(W, 5, (64, 99))); m.bar(-32, 2, 4, 32, 5, 5, GRA2); m.bar(-32, 16, -7, 32, 18, 5, GRA)


@part
def floor_a(m):                                                  # 4 x 4, flush with the block below: large plates
    m.bar(-32, -2, -32, 32, 0, 32, clad(E, 4, (64, 64), off=False, soft=0), sides=None, under=None)


@part
def floor_d(m):                                                  # dark, fine: where machines stand
    m.bar(-32, -2, -32, 32, 0, 32, clad(G, 4, (32, 32), off=False, soft=0), sides=None, under=None)


@part
def floor_t(m):                                                  # a plate floor with a covered trench along z
    m.both(7, -2, -32, 32, 0, 32, clad(E, 4, (50, 64), off=False, soft=0), sides=None, under=None)
    m.bar(-7, -3, -32, 7, -1, 32, grille(G, 3, 8, True, 1), sides=None, under=None)


@part
def grate(m):
    m.bar(-32, -2, -32, 32, 0, 32, mesh, sides=clad(E, 4), under=mesh)


@part
def track(m):                                                    # 4 long (z): two rails in the floor
    m.bar(-16, -2, -32, 16, -1, 32, GRA2, sides=None, under=None)
    m.both(9, -1, -32, 13, 1, 32, clad(E, 6, (99, 128)), under=None); m.bar(-4, -1, -32, 4, 0, 32, grille(G, 3, 8, True, 1), under=None)


@part
def coffer(m):                                                   # 4 x 4 of a ceiling, under side at 0
    for a, b in (((-32, 0, -32, 32, 8, -26), 0), ((-32, 0, 26, 32, 8, 32), 0), ((-32, 0, -26, -26, 8, 26), 1), ((26, 0, -26, 32, 8, 26), 1)): m.bar(*a, clad(G, 3, (64, 64)))
    m.bar(-26, 8, -26, 26, 12, 26, clad(G, 2, (52, 52)))


@part
def coffer_lit(m):
    coffer(m)
    m.bar(-20, 5, -6, 20, 8, 6, GRA); m.bar(-19, 4.4, -4, 19, 5, 4, LAMP)


@part
def sky4(m):                                                     # 4 x 4 of a ceiling that is light: thin dark bars, sixteen panes
    m.bar(-32, 0, -32, 32, 1, 32, LAMP, sides=None, top=None)
    for c in (-32, -17, -1, 15, 30): m.bar(c, -2.5, -32, c + 2, 0, 32, GRA); m.bar(-32, -2.4, c, 32, 0, c + 2, GRA)


@part
def lamp4(m):                                                    # a line of light in a housing, 4 long (x), hangs: its under side shines
    m.bar(-31, 0, -4, 31, 5, 4, clad(G, 4, (62, 99))); m.bar(-30, -.6, -2.5, 30, 0, 2.5, LAMP)


@part
def flood(m):                                                    # a large lamp of a hall
    m.bar(-12, 0, -12, 12, 10, 12, GRA); m.bar(-8, 10, -8, 8, 18, 8, grille(E, 4, 5)); m.bar(-10, -.6, -10, 10, 0, 10, LAMP)


@part
def window(m):                                                   # 4 x 3: two mullions, glass that leans
    m.bar(-32, 0, -4, 32, 5, 6, clad(W, 5, (64, 99))); m.bar(-32, 43, -4, 32, 48, 6, clad(W, 5, (64, 99)))
    for x in (-32, -12, 10, 30): m.bar(x, 5, -3, x + 2, 43, 4, GRA)
    m.part('glass', 'body', kind='glass')
    m.bar(-30, 5, 0, 30, 43, 1, glass)


# ------------------------------------------------------------------------------------------------ what one walks on
@part
def catwalk(m):                                                  # 4 long (x), 2 deep, a rail in front (+z)
    m.bar(-32, -4, -16, 32, 0, 16, mesh, sides=clad(W, 4, (64, 99)))
    m.bar(-32, -8, -12, 32, -4, -8, GRA); m.bar(-32, -8, 8, 32, -4, 12, GRA)
    rail(m)


@part
def rail(m):
    for x in (-31, -10.5, 9.5, 29): m.bar(x, 0, 13, x + 2, 17, 15, GRA)
    m.bar(-32, 17, 12, 32, 19, 16, clad(W, 6, (64, 99))); m.bar(-32, 8, 13.5, 32, 9.5, 14.5, clad(E, 5))


@part
def stair(m):                                                    # 4 up over 5 along +z, 2 wide
    for i in range(8): m.bar(-14, i * 8 + 4, i * 10, 14, i * 8 + 8, i * 10 + 11, mesh, front=clad(W, 5), back=GRA, left=GRA, right=GRA)
    for s in (-1, 1):
        a, b = sorted((s * 14, s * 17))
        for i in range(8): m.bar(a, i * 8 - 2, i * 10 - 1, b, i * 8 + 10, i * 10 + 11, clad(W, 5))
        for i in range(0, 8, 3): m.bar(a + .5, i * 8 + 10, i * 10 + 3, b - .5, i * 8 + 25, i * 10 + 5, GRA)
        for i in range(8): m.bar(a, i * 8 + 22, i * 10 - 1, b, i * 8 + 26, i * 10 + 10, clad(E, 6))


# ------------------------------------------------------------------------------------------------ doors
@part
def blast(m):                                                    # one leaf, 6 wide (x 0..96, its edge at 0), 9 high, 2 deep. Three plates, each behind the other; teeth that close into the other leaf
    m.bar(4, 0, -14, 96, 144, 6, GRA)
    m.bar(10, 4, 6, 94, 46, 13, field(W, 5, 6)); m.bar(10, 50, 6, 94, 94, 15, field(W, 5, 6)); m.bar(10, 98, 6, 94, 140, 13, field(W, 5, 6))
    m.bar(10, 4, -20, 94, 140, -14, clad(W, 4, (84, 68)))
    m.bar(18, 66, 15, 86, 78, 18, GRA2)
    for y in (0, 48, 96): m.bar(-6, y, -10, 4, y + 24, 4, clad(E, 5, (99, 24)))
    m.part('bolts', 'body')
    for y in (24, 72, 120): m.round('x', 70, 112, (y, 10 if y != 72 else 20), 4, E, 6, caps=HUB)


@part
def blast_r(m):                                                  # the other leaf: mirrored, and its teeth stand in the gaps
    m.bar(-96, 0, -14, -4, 144, 6, GRA)
    m.bar(-94, 4, 6, -10, 46, 13, field(W, 5, 6)); m.bar(-94, 50, 6, -10, 94, 15, field(W, 5, 6)); m.bar(-94, 98, 6, -10, 140, 13, field(W, 5, 6))
    m.bar(-94, 4, -20, -10, 140, -14, clad(W, 4, (84, 68)))
    m.bar(-86, 66, 15, -18, 78, 18, GRA2)
    for y in (24, 72, 120): m.bar(-4, y, -10, 6, y + 24, 4, clad(E, 5, (99, 24)))
    m.part('bolts', 'body')
    for y in (24, 72, 120): m.round('x', -112, -70, (y, 10 if y != 72 else 20), 4, E, 6, caps=HUB)


@part
def frame_side(m):                                               # the frame of the large door: 2.5 wide, 9 high
    m.bar(-20, 0, -28, 20, 144, 28, clad(G, 3, (40, 72), soft=0))
    for y in (0, 50, 100): m.bar(-16, y + 2, 28, 16, y + 42, 34, field(W, 5, 5))
    for y in (24, 72, 120): m.bar(-22, y - 7, -6, 22, y + 7, 22, clad(E, 4))


@part
def frame_top(m):                                                # 4 long, over the door
    m.bar(-32, 0, -28, 32, 36, 28, clad(G, 3, (64, 36), soft=0)); m.bar(-30, 6, 28, 30, 30, 34, field(W, 5, 5))


@part
def leaf(m):                                                     # one leaf of the sky door: 4 (z) x 8 (x 0..128), 1 thick; its under side is ribbed
    m.bar(0, 4, -32, 128, 16, 32, clad(W, 5, (64, 64)))
    for z in (-32, -12, 8, 28): m.bar(0, -4, z, 128, 4, z + 4, GRA)
    for x in (0, 60, 122): m.bar(x, -6, -32, x + 6, 4, 32, clad(E, 4))


# ------------------------------------------------------------------------------------------------ where the suits live
@part
def pod(m):                                                      # a bay for one suit: 3 wide, 4 high, 2.5 deep, open to +z. What holds the suit: feet in shoes, a yoke behind the shoulders
    m.bar(-24, 0, -20, 24, 6, 20, GRA); m.bar(-20, 6, -14, 20, 7, 18, mesh, sides=None)
    m.bar(-24, 6, -20, 24, 60, -14, clad(G, 2, (48, 54), soft=0))
    m.both(20, 6, -18, 24, 60, 10, clad(W, 5, (28, 54)))
    m.bar(-24, 58, -20, 24, 66, 16, clad(W, 5, (48, 99))); m.bar(-16, 56, -8, 16, 58, 8, GRA); m.bar(-13, 55.5, -2, 13, 56, 2, LAMP)
    m.bar(-5, 6, -14, 5, 56, -11, clad(E, 4, (10, 50)))          # what the yoke runs on
    m.both(17.5, 12, -12, 19.9, 52, -10, LAMP)
    m.part('yoke', 'body', (0, 32, -11))
    m.bar(-7, 24, -11, 7, 32, -7, clad(W, 5)); m.both(7, 26, -11, 12, 30, -5, clad(E, 5)); m.both(10, 26, -7, 13, 30, 0, clad(W, 5))
    m.part('door_l', 'body', (24, 0, 12))
    m.bar(1, 7, 12, 24, 58, 15, field(W, 5, 5), front=number('', 3, field(W, 5, 5))); m.bar(4, 30, 15, 21, 33, 16, GRA)
    m.part('door_r', 'body', (-24, 0, 12))
    m.bar(-24, 7, 12, -1, 58, 15, field(W, 5, 5)); m.bar(-21, 30, 15, -4, 33, 16, GRA)
    m.part('shoe_l', 'body', (3, 7, 0)); m.both(1, 7, -4, 7, 9, 5, clad(E, 5))


@part
def cradle(m):                                                   # where a suit rests in the open: a base that floats on its own light, a spine, a lamp that reaches over it. Nothing hides the suit
    for a in range(4):
        m.bar(-9.1, 0, -22, 9.1, 3.4 + a * .01, 22, GRA, spin=('y', 45 * a, (0, 0, 0)))
        m.bar(-7.4, 3.4, -18, 7.4, 4.8 + a * .01, 18, LAMP, spin=('y', 45 * a, (0, 0, 0)), top=None, under=None)
        m.bar(-7.8, 4.8, -19, 7.8, 6.9 + a * .01, 19, clad(G, 3, (99, 99), soft=0), spin=('y', 45 * a, (0, 0, 0)))
    for a in range(8): m.bar(-8.7, 4.8, 18, 8.7, 7.3, 21, clad(W, 6, (99, 99)), spin=('y', 45 * a, (0, 0, 0)))
    m.bar(-5, 3, -23, 5, 50, -16, GRA); m.both(5, 6, -23, 8, 46, -17, clad(W, 5, (12, 40))); m.both(5, 0, -24, 11, 14, -15, clad(W, 5))
    m.bar(-2.5, 8, -16, 2.5, 48, -14.6, clad(E, 5, (10, 40)))
    m.bar(-6, 49, -24, 6, 54, -4, clad(W, 5)); m.bar(-4, 47, -18, 4, 49, -6, GRA); m.bar(-10, 50, -6, 10, 54, 10, clad(W, 5)); m.bar(-9, 49, -5, 9, 50, 9, GRA); m.bar(-8, 48.5, -4, 8, 49, 8, LAMP)
    m.both(13.2, 7, -15, 16.2, 46, -12, GRA); m.both(13.8, 11, -12, 15.6, 43, -11.4, LAMP)
    m.part('yoke', 'body', (0, 32, -11))
    m.bar(-6, 24, -14.6, 6, 32, -10, clad(W, 5)); m.both(6, 26, -13, 11, 30, -9, clad(E, 5)); m.both(10, 26, -10, 13, 29.5, -3, clad(W, 5))
    m.part('shoe_l', 'body', (3, 7, 0)); m.both(1, 7, -4, 7, 8.4, 5, clad(E, 5))


@part
def vitrine(m):                                                  # the same for the fab: behind glass, in a frame as thin as can be
    m.bar(-24, 0, -20, 24, 6, 20, GRA); m.bar(-21, 6, -16, 21, 7, 17, clad(G, 2, (99, 99), soft=0), sides=None)
    m.bar(-24, 6, -20, 24, 60, -16, clad(G, 2, (24, 54), soft=0)); m.bar(-4, 7, -16, 4, 58, -14, clad(E, 5, (10, 50)))
    m.both(21, 6, -20, 24, 60, -15, clad(W, 6, (99, 54))); m.both(22, 6, 17, 24, 60, 20, clad(W, 6, (99, 54)))
    m.bar(-24, 58, -20, 24, 64, 20, clad(W, 5, (48, 99))); m.bar(-18, 57.4, -10, 18, 58, 10, LAMP); m.both(17, 10, -16, 18.6, 54, -15, LAMP)
    m.part('yoke', 'body', (0, 32, -11))
    m.bar(-6, 24, -14, 6, 32, -10, clad(W, 5)); m.both(6, 26, -13, 11, 30, -9, clad(E, 5)); m.both(10, 26, -10, 13, 29.5, -3, clad(W, 5))
    m.part('door_l', 'body', (22, 0, 18)); m.bar(.5, 7, 17.5, 22, 57.5, 19, GRA, front=None, back=None)
    m.part('door_r', 'body', (-22, 0, 18)); m.bar(-22, 7, 17.5, -.5, 57.5, 19, GRA, front=None, back=None)
    m.part('glass_l', 'door_l', kind='glass'); m.bar(1, 7.5, 18, 21.5, 57, 18.6, glass)
    m.part('glass_r', 'door_r', kind='glass'); m.bar(-21.5, 7.5, 18, -1, 57, 18.6, glass)
    m.part('glass', 'body', kind='glass'); m.both(23, 6, -15, 23.6, 58, 17, glass)


@part
def groove(m):                                                   # one step of the rifling: a short line of light let into a bar
    m.bar(-11.2, 0, -2, 11.2, 7, 3, clad(G, 4, (99, 99), soft=0)); m.bar(-10.4, 2.2, 3, 10.4, 4.8, 3.5, LAMP)


@part
def knee(m):                                                     # where two girders of an arch meet
    for a in (0, 45): m.bar(-17, -17, -13 - a * .02, 17, 17, 13 + a * .02, GRA, spin=('z', a, (0, 0, 0)))
    for s in (-1, 1): m.round('z', *sorted((s * 13, s * 16)), (0, 0), 11, W, 5, caps=HUB)


@part
def drum(m):                                                     # one eighth of the turning magazine: the floor of a bay and the rail under it, seen from above its middle; the bay stands at z = 7.5 blocks
    for z0, z1, w0, pic in ((96, 148, 52, clad(G, 3, (52, 52), soft=0)),):
        m.bar(-w0, -12, z0, w0, 0, z1, pic, top=clad(E, 4, (104, 52), off=False, soft=0))
    m.bar(-62, -18, 128, 62, -4, 150, clad(W, 5, (62, 99)))      # the ring that turns
    for x in range(-56, 60, 16): m.bar(x, -16, 150, x + 8, -6, 153, clad(E, 5))      # teeth
    m.bar(-44, -10, 90, 44, -2, 96, clad(W, 5, (44, 99)))


@part
def rack(m):                                                     # three weapons in a wall: 3 wide, 4 high; two shutters, a carrier that comes out
    m.bar(-24, 0, -14, 24, 64, -10, clad(G, 2, (48, 64), soft=0))
    m.both(22, 0, -14, 24, 64, 4, clad(W, 5, (18, 64))); m.bar(-24, 60, -14, 24, 64, 5, clad(W, 5, (48, 99))); m.bar(-24, 0, -14, 24, 6, 5, GRA)
    m.both(18.5, 8, -9, 20, 58, -7, LAMP)
    m.part('up', 'body'); m.bar(-22, 34, 1, 22, 60, 4, field(W, 5, 4))
    m.part('low', 'body'); m.bar(-22, 6, 1, 22, 33, 4, field(W, 5, 4))
    for i, y in enumerate((13, 31, 49)):
        m.part('shelf%d' % i, 'body', (0, y, -8))
        m.bar(-20, y - 3, -10, 20, y - 1, -4, clad(E, 4)); m.both(8, y - 1, -9, 11, y + 2, -4, GRA)


@part
def gear_wall(m):                                                # a wall with three weapons in it, 4 x 4, 1 deep: what is named move_ goes by itself. Each place has a shutter of three blades that
    m.bar(-32, 0, -8, 32, 64, -6, clad(G, 2, (64, 38), soft=0), left=None, right=None, back=BACK)     # draw up behind the rail over it, and a carrier that comes out. In the kick plate lie the units, in two rows
    inner = clad(W, 4, (999, 999)); m.both(26, 0, -6, 31, 63, 7.4, clad(W, 5, (18, 62)), left=inner, right=inner)
    m.bar(-26, 0, -6, 26, 7, 3, GRA); m.bar(-26, 0, 3, 26, 1.8, 7, GRA); m.bar(-26, 5, 3, 26, 7, 7, GRA); m.both(22.6, 1.8, 3, 26, 5, 7, GRA)
    for r in range(3):
        y = 7 + 19 * r
        m.bar(-26, y + 14, -6, 26, y + 19, 1.5, GRA); m.bar(-26, y + 18, 1.5, 26, y + 19, 6.4, GRA)
        m.bar(-26, y + 14, 6.4, 26, y + 19, 7.4, clad(W, 5, (99, 99))); m.bar(-24, y + 13.4, -5, 24, y + 14, -3.4, LAMP)
    for r in range(3):
        y = 7 + 19 * r
        for k in range(3):
            m.part('move_s%d%d' % (r, k), 'body'); z = 5.2 - 1.2 * k
            m.bar(-26, y + 14 - (k + 1) * 14 / 3, z, 26, y + 14 - k * 14 / 3 + (.4 if k else 0), z + 1, clad(W, 5, (999, 999)))
        m.part('move_c%d' % r, 'body', (0, y, -3)); m.bar(-23, y + .2, -5.5, 23, y + 1.6, 2.2, clad(E, 4, (99, 99))); m.both(9, y + 1.6, -5, 11, y + 2.6, 1.5, GRA)


def leaves(m, half, n, high, panels, teeth, lock):
    """Two leaves that close a way through a wall: n plates each, one behind the other, the leading one farthest back. What is named move_ goes by itself: r and l, 0 the leading one; k locks them."""
    w = half / n
    for s, side in ((1, 'r'), (-1, 'l')):
        for k in range(n):
            z = -4.4 + 2.9 * k; a, b = k * w + (1.1 if k == 0 else -.5), (k + 1) * w - .1
            m.part('move_%s%d' % (side, k), 'body')
            x0, x1 = (a, b) if s > 0 else (-b, -a)
            m.bar(x0, 0, z, x1, high, z + 2.4, field(W, 5, 3, 1) if panels else clad(W, 5, (999, 99)), left=clad(E, 4), right=clad(E, 4))
            e0, e1 = (a, a + 1.6) if s > 0 else (-a - 1.6, -a)
            m.bar(e0, 0, z + 2.4, e1, high, z + 2.7, clad(E, 5, (999, 24)))      # the edge that leads
            for y in panels: m.bar(x0 + .4, y - 1.5, z + .3, x1 - .4, y + 1.5, z + 2.7, GRA)
            if k == 0:
                for i, y in enumerate(teeth):
                    if i % 2 == (s > 0): m.bar(-1.1, y, -4.2, 1.1, teeth[i + 1] if i + 1 < len(teeth) else high, -2.2, clad(E, 6))
    m.part('move_k', 'body'); m.bar(-lock, high - lock * 3.2, -1.7, lock, high + 1, -.4, clad(E, 5)); m.bar(-lock * .5, high - lock * 2.6, -.4, lock * .5, high - lock * .6, .1, GRA2)


@part
def door(m):                                                     # a way through a wall, 4 x 4, 1 deep: two leaves of three plates that run into the jambs
    inner = clad(G, 1, (999, 999))
    m.both(22.5, 0, 4.2, 32, 64, 7.4, clad(W, 5, (20, 62)), left=clad(E, 4), right=clad(E, 4)); m.both(22.5, 0, -8, 32, 64, -5, clad(W, 5, (20, 62)), left=clad(E, 4), right=clad(E, 4))
    m.both(30.4, 0, -5, 32, 64, 4.2, inner); m.bar(-22.5, 54, 4.2, 22.5, 64, 7.4, clad(W, 5, (46, 99)), under=clad(E, 4)); m.bar(-22.5, 54, -8, 22.5, 64, -5, clad(W, 5, (46, 99)), under=clad(E, 4))
    m.bar(-30.4, 60, -5, 30.4, 64, 4.2, inner); m.bar(-22.5, 0, -5, 22.5, .5, 4.2, clad(E, 3, (46, 99)))
    m.both(23.6, 5, 7.4, 26.2, 53, 7.9, GRA); m.both(24.3, 6, 7.9, 25.5, 52, 8.3, LAMP)
    leaves(m, 22.5, 3, 54.4, (), (0, 11, 22, 33, 44), 3)


@part
def gate(m):                                                     # the large way through: 8 x 8, for machines and for who flies
    inner = clad(G, 1, (999, 999))
    for z0, z1 in ((4.2, 8), (-8, -5)):
        m.both(45, 0, z0, 64, 128, z1, clad(W, 5, (40, 62)), left=clad(E, 4), right=clad(E, 4)); m.bar(-45, 112, z0, 45, 128, z1, clad(W, 5, (46, 99)), under=clad(E, 4))
    m.both(61, 0, -5, 64, 128, 4.2, inner); m.bar(-61, 122, -5, 61, 128, 4.2, inner); m.bar(-45, 0, -5, 45, .5, 4.2, clad(E, 3, (46, 99)))
    for y in (0, 42, 84): m.both(53, y + 2, 8, 62, y + 40, 10.5, field(G, 3, 3))      # what holds the jambs
    m.bar(-62, 115, 8, 62, 126, 10.5, field(G, 3, 3)); m.both(48.2, 6, 8, 52.4, 110, 8.6, GRA); m.both(49.4, 8, 8.6, 51.2, 108, 9, LAMP)
    m.bar(-42, 111, 4.6, 42, 112, 7.6, GRA); m.bar(-40, 110.5, 5.2, 40, 111, 7, LAMP)
    leaves(m, 45, 3, 112.4, (28, 56, 84), tuple(range(0, 112, 14)), 5)


@part
def sky(m):                                                      # a strip of a roof that opens: 4 wide (x), 12 long (z), 1 high; strips side by side open as one
    for s in (1, -1):
        z = lambda a, b: (min(s * a, s * b), max(s * a, s * b))
        a, b = z(64, 96)
        m.bar(-32, 0, a, 32, 2.6, b, clad(W, 5, (64, 32)), left=None, right=None); m.bar(-32, 12.8, a, 32, 16, b, clad(W, 5, (64, 32)), left=None, right=None)
        a, b = z(94.6, 96); m.bar(-32, 2.6, a, 32, 12.8, b, clad(G, 2, (64, 99)), left=None, right=None)
        a, b = z(66, 71); m.bar(-31, -.6, a, 31, 0, b, GRA); a, b = z(67.2, 69.8); m.bar(-29, -1, a, 29, -.6, b, LAMP)
        for x in (-32, 30.5): a, b = z(72, 94); m.bar(x, -1.2, a, x + 1.5, 0, b, clad(E, 4))
    for s in (1, -1):
        z = lambda a, b: (min(s * a, s * b), max(s * a, s * b))
        for k in range(2):
            m.part('move_%s%d' % ('r' if s > 0 else 'l', k), 'body'); y = 4.2 + 4.2 * k
            a, b = z(k * 32 + (.5 if k == 0 else -.6), (k + 1) * 32 - 1.5)
            m.bar(-32, y, a, 32, y + 3.6, b, clad(W, 5, (64, 32)), left=None, right=None, under=field(W, 4, 4, 1))
            a, b = z(k * 32 + (.5 if k == 0 else -.6), k * 32 + 3.5); m.bar(-32, y - 1.3, a, 32, y, b, GRA, left=None, right=None)


@part
def landing(m):                                                  # where a lift stops: 6 x 6, 1 high, a way of 4.5 x 4 in it. Four rails go up from here to the next one
    m.both(36, 9, -48, 48, 16, 48, clad(E, 5, (64, 48)), under=GRA); m.both(36, 0, -48, 48, 1.6, 48, clad(G, 2, (64, 99))); m.both(46.4, 1.6, -48, 48, 9, 48, clad(G, 2, (64, 99)))
    for s in (1, -1):
        z0, z1 = sorted((s * 32, s * 48)); m.bar(-36, 0, z0, 36, 16, z1, clad(G, 2, (72, 99)), top=clad(E, 5, (72, 48)))
        z0, z1 = sorted((s * 38.5, s * 42.5)); m.bar(-26, 16, z0, 26, 16.3, z1, GRA)
        z0, z1 = sorted((s * 39.7, s * 41.3)); m.bar(-24, 16.3, z0, 24, 16.6, z1, LAMP)
    m.both(44, 16, -44, 45.2, 16.3, 44, clad(E, 7))
    rails(m, 0, 16)
    for s, side in ((1, 'r'), (-1, 'l')):
        for k in range(3):
            m.part('move_%s%d' % (side, k), 'body'); y = 2.2 + 2 * k
            x0, x1 = sorted((s * (k * 12 + (.1 if k == 0 else -1)), s * ((k + 1) * 12 - .2))); m.bar(x0, y, -31.6, x1, y + 1.8, 31.6, clad(W, 5, (999, 32)), under=clad(G, 2, (99, 99)))
            x0, x1 = sorted((s * (k * 12 + (.1 if k == 0 else -1)), s * (k * 12 + 1.6))); m.bar(x0, y + 1.8, -31.6, x1, y + 2, 31.6, clad(E, 7), under=None)
    m.part('move_t', 'body'); rails(m, 0, 16)                    # one block of the rails
    m.part('move_p', 'body')                                     # what goes: a deck on a frame, a shoe on each rail
    m.bar(-35.4, 13, -30.7, 35.4, 16, 30.7, clad(W, 5, (72, 64), soft=0), sides=clad(E, 5), under=GRA)
    for s in (1, -1):
        z0, z1 = sorted((s * 24, s * 27)); m.bar(-29, 16, z0, 29, 16.25, z1, clad(E, 7), under=None)
        z0, z1 = sorted((s * 26.6, s * 30.4)); m.bar(-34, 8.4, z0, 34, 13, z1, clad(G, 3, (72, 99)))
        for x in (-22, 22): z0, z1 = sorted((s * 27, s * 31)); m.bar(x - 5, 6.5, z0, x + 5, 13, z1, clad(E, 4))
        z0, z1 = sorted((s * 10, s * 13)); m.bar(-30, 12, z0, 30, 13, z1, LAMP)
    m.both(26, 16, -24, 29, 16.25, 24, clad(E, 7), under=None); m.both(30, 8.4, -26.6, 34, 13, 26.6, clad(G, 3, (72, 99)))


def rails(m, y0, y1):
    """The standing half of a linear motor: two on each side, teeth between the coils."""
    for s in (1, -1):
        for x in (-22, 22):
            z0, z1 = sorted((s * 31.2, s * 35)); m.bar(x - 3, y0, z0, x + 3, y1, z1, clad(E, 4, (99, 8), soft=0), top=None, under=None)
            z0, z1 = sorted((s * 30.6, s * 31.2)); m.bar(x - 1.2, y0, z0, x + 1.2, y1, z1, clad(G, 2, (99, 4), soft=0), top=None, under=None)


@part
def magazine(m):                                                 # six suits about one axis, 5 x 5: a base, a drum that turns on it, a head that stays and lights the place in front
    def eight(y0, y1, r, pic, **own):
        for a in range(4): m.bar(-r * .4142, y0, -r, r * .4142, y1 + a * .01, r, pic, spin=('y', 45 * a, (0, 0, 0)), **own)
    eight(0, 2.2, 39, GRA); eight(2.2, 3.1, 35.5, LAMP, top=None, under=None)
    for a in range(8):
        m.bar(-16, 3, 35.6, 16, 6.9, 39, clad(W, 5, (99, 99)), spin=('y', 45 * a, (0, 0, 0)))
        m.bar(-5, 6.9, 36.2, 5, 7.3, 38.2, clad(E, 7), spin=('y', 45 * a, (0, 0, 0)))
    eight(51, 57, 13, clad(W, 5, (99, 99))); eight(57, 58.4, 9, GRA); eight(49.6, 51, 10, GRA)
    m.bar(-5, 52, 11, 5, 56.6, 34, clad(W, 5, (40, 99))); m.both(5, 52.6, 14, 8, 56, 32, clad(E, 4)); m.bar(-7.4, 51.2, 14, 7.4, 52, 34, GRA); m.bar(-6.4, 50.8, 15, 6.4, 51.2, 33, LAMP)
    m.part('move_d', 'body')                                     # the drum: a floor with teeth, a mast
    eight(3.6, 6.2, 34.8, clad(E, 4, (48, 48), soft=0)); eight(6.2, 7, 12, GRA)
    for a in range(16): m.bar(-1.9, 4, 33.6, 1.9, 6, 35.4, clad(G, 3), spin=('y', 22.5 * a, (0, 0, 0)))
    eight(7, 49.6, 5.4, clad(G, 2, (99, 12), soft=0))
    m.part('move_s', 'body')                                     # one place of six: the same thing, drawn at every 60 degrees
    m.bar(-3, 7, 5, 3, 47, 8.6, clad(W, 5, (40, 40))); m.bar(-1.6, 9, 8.6, 1.6, 45, 9.2, clad(E, 4, (40, 8)))
    m.bar(-5.5, 25, 8.6, 5.5, 31, 13, clad(W, 5)); m.both(5.5, 26.5, 10, 9, 29.5, 13.6, clad(E, 5))
    m.bar(-8, 6.2, 17.5, 8, 7.1, 29, clad(W, 6, (40, 40))); m.both(8.4, 6.2, 14, 9.4, 6.8, 31, GRA)


@part
def dock(m):                                                     # where a Wingman rests: 3 x 4 x 3, hung on a wall behind it (-z). A spine, and a step for his feet; what is named move_ goes by itself
    m.bar(-7, 8, -38, 7, 50, -23, clad(G, 2, (99, 99), soft=0))      # what carries it; in a straight wall it is out of sight, before a slanted one it bridges the gap
    m.bar(-11, 2, -24, 11, 58, -16, clad(G, 3, (22, 28), soft=0)); m.both(11, 0, -25, 15, 60, -12, clad(W, 5, (99, 30)))
    m.bar(-11, 58, -24, 11, 62, -10, clad(W, 5, (99, 99))); m.bar(-9, 57.4, -15, 9, 58, -11, LAMP)
    m.bar(-2.5, 8, -16, 2.5, 56, -14.4, clad(E, 5, (10, 8), soft=0))
    m.both(11.9, 8, -12, 14.1, 52, -11.4, LAMP)
    m.bar(-11, 0, -18, 11, 3, 6, GRA); m.bar(-12, 3, -16, 12, 7, 9, clad(W, 5, (99, 99)), top=clad(E, 4, (24, 6), soft=0)); m.bar(-9, 7, 7, 9, 7.3, 8, LAMP)
    m.part('move_y', 'body')                                     # what holds him by the back: it slides out of the spine. And what holds his boots: two jaws on the step. As they are here they are shut
    m.bar(-6, 25, -18, 6, 34, -8.4, clad(W, 5, (99, 99))); m.both(6, 27, -16, 10, 32, -8, clad(E, 5, (99, 99))); m.bar(-4.4, 26.6, -8.4, 4.4, 32.4, -7.4, GRA)
    for s, side in ((1, 'l'), (-1, 'r')):
        m.part('move_' + side, 'body'); z = lambda a, b: tuple(sorted((s * a, s * b)))
        a, b = z(6.2, 10.6); m.bar(a, 7, -5, b, 9.6, 5.4, clad(E, 5, (99, 99))); a, b = z(7.2, 10.2); m.bar(a, 9.6, -4, b, 11.6, 4.4, clad(W, 5, (99, 99)))


@part
def dais(m):                                                     # the place in the middle of a hall: 8 x 8, in the floor. A ring of silver in a dark field, a line of light inside it, four marks that say where one stands
    dark = clad(G, 4, (32, 32), off=False, soft=0)
    m.bar(-64, 0, -64, 64, 15.9, 64, GRA, top=dark)
    for a in range(4):
        m.bar(-25.2, 15, -61, 25.2, 15.95 + a * .01, 61, GRA, spin=('y', 45 * a, (0, 0, 0)), sides=None, under=None, top=clad(E, 3, (32, 32), off=False, soft=0))
    for a in range(8):
        m.bar(-25.2, 15, 53, 25.2, 16.8, 61, clad(W, 6, (26, 99)), spin=('y', 45 * a, (0, 0, 0)), under=None); m.bar(-21, 15, 49.6, 21, 16.15, 51.4, LAMP, spin=('y', 45 * a, (0, 0, 0)), sides=None, under=None)
    for a in range(4): m.bar(-1.6, 15, 18, 1.6, 16.15, 36, LAMP, spin=('y', 90 * a, (0, 0, 0)), sides=None, under=None)


@part
def lift(m):                                                     # the platform in the middle: eight sides, 6 across
    for a in range(4):
        m.bar(-19.9, -10, -48, 19.9, -2 + a * .01, 48, GRA, spin=('y', 45 * a, (0, 0, 0)), top=clad(E, 4, (40, 32), off=False, soft=0))
    m.part('ring', 'body')
    for a in range(8): m.bar(-20, -12, 46, 20, 1, 52, clad(W, 5, (40, 99)), spin=('y', 45 * a, (0, 0, 0)))
    m.part('mark', 'body')
    for a in range(4): m.bar(-1.5, -2, 20 - 48, 1.5, 0, -44 + 24, LAMP, spin=('y', 90 * a, (0, 0, 0)))


@part
def ram(m):                                                      # what lifts it
    m.round('y', -96, -10, (0, 0), 12, E, 5, caps=HUB); m.round('y', -200, -60, (0, 0), 20, G, 4, caps=CAP)


# ------------------------------------------------------------------------------------------------ the instruments
@part
def anchor(m):                                                   # an anchor of the lattice: it stands on what does not move, and measures from there
    m.bar(-9, -9, 0, 9, 9, 4, GRA); m.bar(-6, -6, 4, 6, 6, 8, clad(W, 5))
    m.bar(-3, -3, 8, 3, 3, 16, GRA, spin=('z', 45, (0, 0, 0))); m.bar(-4.5, -4.5, 12, 4.5, 4.5, 14, clad(W, 6), spin=('z', 45, (0, 0, 0)))
    m.bar(-1.5, -1.5, 16, 1.5, 1.5, 17, ICE)


@part
def cells(m):                                                    # 4 x 4: the wall in which the units rest: eight to a block, each a cube of its own (the picture; those that leave are drawn one by one)
    def pic(w, h):
        s = Sheet(w, h, (G, 0))
        for y in range(0, h, 4):
            for x in range(0, w, 4):
                k = 3 + ((x // 4 * 7 + y // 4 * 13) % 5 == 0)
                s.rect(x, y, x + 3, y + 3, (G, k)).rect(x, y, x + 3, y + 1, (G, k + 2)).rect(x, y + 1, x + 1, y + 3, (G, k + 1))
        return s
    m.bar(-32, 0, -8, 32, 64, 0, pic, sides=None, front=pic, top=None, under=None)
    m.both(30, 0, 0, 32, 64, 3, clad(W, 5)); m.bar(-30, 62, 0, 30, 64, 3, clad(W, 5)); m.bar(-30, 0, 0, 30, 2, 3, clad(W, 5))


@part
def table(m):                                                    # the table of the commander: eight sides, a dark top in which the map stands
    for a in range(4): m.bar(-11.5, 0, -28, 11.5, 11 + a * .01, 28, GRA, spin=('y', 45 * a, (0, 0, 0)))
    for a in range(8):
        m.bar(-14, 8, 30, 14, 15, 34, clad(W, 5, (28, 99)), spin=('y', 45 * a, (0, 0, 0)))
        m.bar(-13, 14, 26, 13, 16, 31, clad(W, 6, (28, 99)), spin=('y', 45 * a, (0, 0, 0)))
    for a in range(4): m.bar(-12.4, 11, -28, 12.4, 12 + a * .01, 28, clad(G, 1, (99, 99), soft=0), spin=('y', 45 * a, (0, 0, 0)))


@part
def console(m):                                                  # a desk, 3 wide, one stands behind it (-z)
    m.bar(-22, 0, -4, 22, 12, 6, GRA); m.bar(-24, 11, -8, 24, 14, 9, clad(W, 5, (48, 99)))
    m.bar(-22, 14, -6, 22, 15, 4, flat(G, 1), spin=('x', 22.5, (0, 14, -6))); m.bar(-20, 14.7, -4, 20, 15.3, 2, glass, spin=('x', 22.5, (0, 14, -6)))


@part
def case(m):                                                     # a chest for what is needed at hand
    m.bar(-14, 0, -9, 14, 16, 9, field(W, 5, 4)); m.bar(-15, 6, -10, 15, 9, 10, GRA); m.bar(-4, 5, 9, 4, 10, 11, clad(E, 5))


@part
def bus(m):                                                      # 4 long (x): three bars of copper in a tray
    m.bar(-32, 0, -6, 32, 1, 6, GRA); m.bar(-32, 1, -6, 32, 7, -5, GRA); m.bar(-32, 1, 5, 32, 7, 6, GRA)
    for z in (-3.5, 0, 3.5): m.bar(-32, 2, z - 1, 32, 6, z + 1, clad(K, 4, (64, 99)))


@part
def bridge(m):                                                   # a travelling hoist over a span of 16 (x)
    for z in (-14, 14): m.bar(-128, 0, z - 4, 128, 16, z + 4, clad(W, 5, (64, 99)))
    for x in (-128, 112): m.bar(x, -4, -24, x + 16, 12, 24, GRA)


@part
def hoist(m):
    m.bar(-16, 14, -20, 16, 26, 20, clad(G, 3, (32, 99))); m.both(8, 26, -12, 14, 30, 12, clad(W, 5)); m.round('x', -10, 10, (28, 0), 7, E, 5, pic=turns(E, 3, True), caps=HUB)
    m.part('hook', 'body'); m.bar(-12, -14, -4, 12, -8, 4, clad(W, 5)); m.both(9, -20, -3, 12, -14, 3, clad(E, 5)); m.both(4, -8, -1, 5, 14, 1, clad(E, 3))


@part
def oht_rail(m):                                                 # 4 long (z): the rail under a ceiling of the fab
    m.both(5, 0, -32, 8, 5, 32, clad(W, 5, (99, 64))); m.bar(-8, 5, -32, 8, 7, 32, GRA); m.bar(-1.5, 3, -32, 1.5, 5, 32, clad(K, 4, (99, 64)))


@part
def oht(m):                                                      # the carriage that runs in it, with its load
    m.bar(-7, -5, -12, 7, 2, 12, clad(W, 5)); m.bar(-4, 2, -8, 4, 4, 8, GRA)
    m.part('load', 'body'); m.bar(-9, -22, -9, 9, -6, 9, field(W, 5, 4)); m.bar(-9.5, -16, -9.5, 9.5, -13, 9.5, GRA)


@part
def stocker(m):                                                  # a store of the fab: 4 wide, 8 high, cells behind glass
    m.bar(-32, 0, -14, 32, 128, -10, clad(G, 2, (64, 64), soft=0))
    for x in (-32, -12, 8, 28): m.bar(x, 0, -10, x + 4, 128, 4, clad(W, 5, (14, 64)))
    for y in range(0, 129, 32): m.bar(-32, min(y, 124), -10, 32, min(y, 124) + 4, 5, clad(W, 5, (64, 99)))
    for i, y in enumerate(range(4, 124, 32)):
        for j, x in enumerate((-28, -8, 12)):
            if (i * 3 + j * 5) % 7 < 5: m.bar(x + 1, y + 1, -9, x + 15, y + 17, 1, field((W, G)[(i + j) % 3 == 0], 5, 3))
            m.bar(x + 1, y + 27, -9, x + 15, y + 27.6, -6, LAMP)


@part
def press(m):                                                    # the work station of the fab: a closed box with a window, 4 x 4 x 4
    m.bar(-30, 0, -28, 30, 60, 20, clad(W, 5, (60, 60))); m.bar(-31, 0, -29, 31, 6, 21, GRA); m.bar(-31, 56, -29, 31, 62, 21, GRA)
    m.bar(-20, 18, 20, 20, 48, 22, field(G, 2, 3, inner=('glass', 2))); m.bar(-16, 50, 20, 16, 52, 21, LAMP)


@part
def unit(m):                                                     # a unit: one cube with a bright end
    m.bar(-1, -1, -1, 1, 1, 1, flat(G, 4), front=flat(W, 7), top=flat(G, 6), under=flat(G, 2))


@part
def grown(m):                                                    # a pier of rock, for outside
    m.bar(-16, 0, -16, 16, 64, 16, STL)


for i in range(1, 9):
    def plate(m, i=i): m.bar(-20, -2, -14, 20, 0, 14, flat(E, 4), sides=None, under=None, top=number('0%d' % i, 3, clad(E, 4, (80, 56), soft=0), (G, 3)))
    M['no%d' % i] = plate


# ------------------------------------------------------------------------------------------------ for the grid of the game (0.1.11.470): each fills whole cells
@part
def beam(m):                                                     # 4 x 1 x 1: it ties the walls together and carries the walk above
    m.bar(-32, 3, -6, 32, 13, 5, field(G, 3, 2), top=None, under=None)
    m.bar(-32, 0, -8, 32, 3.5, 8, clad(W, 5, (64, 99))); m.bar(-32, 12.5, -8, 32, 16, 8, clad(W, 5, (64, 99)))
    for x in (-31, -11, 9, 29): m.bar(x, 3.5, -6, x + 2, 12.5, 7, clad(E, 4))


@part
def beam_lit(m):                                                 # the same, a line of light under it
    beam(m); m.bar(-29, -.5, 1, 29, 0, 5, LAMP)


def rifled(i):
    """A wall of the shaft: four short lines of light, each a quarter higher than the one before; the next wall goes on where this one ends."""
    def f(m):
        m.bar(-32, 0, -8, 32, 64, 1, clad(G, 2, (64, 64), soft=0), left=None, right=None, back=BACK)
        for x in (-32, 30): m.bar(x, 0, 1, x + 2, 64, 6, clad(G, 3, (99, 64)))
        for x in (-16, 0, 16): m.bar(x - .5, 0, 1, x + .5, 64, 3, clad(G, 1, (99, 64)))
        for k in range(4):
            y = i * 16 + k * 4 + 2
            m.bar(-31 + k * 16 + .5, y, 1, -17 + k * 16 + .5, y + 6, 5, GRA); m.bar(-30 + k * 16 + .5, y + 1.8, 5, -18 + k * 16 + .5, y + 4.2, 5.5, LAMP)
    return f


for _i in range(4): M['wall_r%d' % _i] = rifled(_i)


def cornered(name):
    """A column where a straight side meets a slanted one: behind it a dark sheet along each of the two walls closes what they leave open."""
    def f(m):
        M[name](m)
        h = 32 if name == 'col_base' else 64
        for s in (-1, 1):
            a, b = sorted((s * 6, s * 40))
            m.bar(a, 0, -7.7, b, h, 0, clad(G, 1, (64, 64), soft=0), spin=('y', -22.5 * s, (0, 0, 0)))      # not in the plane of their backs: the back of a gate is white
    return f


for _n in ('col_base', 'col_mid', 'col_lit'): M['corner_' + _n[4:]] = cornered(_n)


@part
def spot(m):                                                     # 1 x 1 x 1: a lamp of the hall, hung from above
    m.bar(-3, 11, -3, 3, 16, 3, GRA); m.bar(-7, 4, -7, 7, 11, 7, grille(E, 4, 4)); m.bar(-8, 1, -8, 8, 5, 8, GRA); m.bar(-6.5, .4, -6.5, 6.5, 1, 6.5, LAMP)


def walk(lit):
    """4 long (x), 2 deep, its floor level with the top of a block, a rail in front (+z). Lit: a line of light under its outer edge, which looks back at the wall below."""
    def f(m):
        m.bar(-32, 12, -16, 32, 16, 16, mesh, sides=clad(W, 4, (64, 99))); m.bar(-32, 8, -12, 32, 12, -8, GRA); m.bar(-32, 7, 7, 32, 12, 13, GRA)
        for x in (-31, -10.5, 9.5, 29): m.bar(x, 16, 13, x + 2, 30, 15, GRA)
        m.bar(-32, 30, 12, 32, 32, 16, clad(W, 6, (64, 99))); m.bar(-32, 22, 13.5, 32, 23.5, 14.5, clad(E, 5))
        if lit: m.bar(-29, 6.4, 8, 29, 7, 12, LAMP)
    return f


M['walk'], M['walk_lit'] = walk(False), walk(True)


@part
def walk_open(m):                                                # the same with a way through its rail, 2 wide: a lift stops before it
    m.bar(-32, 12, -16, 32, 16, 16, mesh, sides=clad(W, 4, (64, 99))); m.bar(-32, 8, -12, 32, 12, -8, GRA); m.bar(-32, 7, 7, 32, 12, 13, GRA)
    for s in (-1, 1):
        for x in (30, 17): a, b = sorted((s * x, s * (x + 2) if x == 17 else s * (x - 2))); m.bar(a, 16, 13, b, 30, 15, GRA)
        a, b = sorted((s * 16, s * 32)); m.bar(a, 30, 12, b, 32, 16, clad(W, 6, (64, 99))); m.bar(a, 22, 13.5, b, 23.5, 14.5, clad(E, 5))


@part
def walk_turn(m):                                                # what joins two of them in front of a column
    m.bar(-19, 11.8, -17, 19, 15.8, 16, mesh, sides=clad(W, 4, (64, 99))); m.bar(-19, 7, 7, 19, 11.8, 13, GRA)
    for x in (-17, 15): m.bar(x, 15.8, 13, x + 2, 30, 15, GRA)
    m.bar(-19, 29.8, 12, 19, 31.8, 16, clad(W, 6, (64, 99))); m.bar(-19, 22, 13.5, 19, 23.5, 14.5, clad(E, 5))


def tiles(out):
    """The sheets of the plain blocks: 4 x 4 blocks, 32 texels each; a block shows the piece of the place it stands in."""
    from PIL import Image
    for n, f in dict(deck_light=clad(E, 5, (64, 64), off=False, soft=0), deck_dark=clad(G, 4, (32, 32), off=False, soft=0), hull_light=clad(W, 5, (64, 32)), hull_dark=clad(G, 2, (64, 64), soft=0)).items():
        f(128, 128).image().save(os.path.join(out, n + '.png'))


# ------------------------------------------------------------------------------------------------ baking: all models in one go
STEP = .5                                                        # looks at how open a place lies, for each pixel of the model


def pack(images):
    """Shelves from the bottom of the sky, for sheets up to 1024."""
    order = sorted(range(len(images)), key=lambda k: (-images[k].shape[0], -images[k].shape[1]))
    area, wide = sum(im.shape[0] * im.shape[1] for im in images), max(im.shape[1] for im in images)
    for W, H in sorted(((w, h) for w in (32, 64, 128, 256, 512, 1024) for h in (32, 64, 128, 256, 512, 1024) if w * h >= area and w >= wide), key=lambda q: (q[0] * q[1], abs(q[0] - q[1]))):
        sky, at = np.zeros(W, int), {}
        for k in order:
            h, w = images[k].shape[:2]
            top = np.lib.stride_tricks.sliding_window_view(sky, w).max(1)
            x = int(top.argmin()); y = int(top[x])
            if y + h > H: break
            at[k] = (x, y); sky[x:x + w] = y + h
        else: return W, H, at
    raise ValueError('too much for one sheet')


def bake(names):
    import paint as PT
    look = PT.occlusion
    works = []
    for i, n in enumerate(names):
        m = P(n); M[n](m); a = m.a
        far = max(abs(f.v).max() for p in a.parts for f in p.faces)
        size = 1 if far < 127 else 2 if far < 254 else 4         # a file holds places up to 128 pixels: what is larger is written smaller, and says so
        a.data['size'] = [size]
        for p in a.parts:
            p.pivot = tuple(c / size for c in p.pivot)
            for f in p.faces: f.hair, f.out, f.part = 0, f.v / size, p
        works.append(a)
    faces, tiles, keep = [], [], []
    for i, a in enumerate(works):                                # side by side, far apart: one program looks at all of them
        for p in a.parts:
            p.group = i
            for f in p.faces:
                keep.append(f.v); f.v = f.v + [i * 1000., 0, 0]
                faces.append(f); tiles.append(PT.Tile(f, min(STEP, 40 / max(1, np.ptp(f.v, 0).max()))))
    low = {id(f): (t, o) for f, t, o in zip(faces, tiles, look(faces, tiles, 14.0))}
    for f, v in zip(faces, keep): f.v = v
    asset.unseen = lambda a, faces: {id(f): 0 for f in faces}
    PT.pack = pack
    def up(tt, *_):
        out = []
        for t in tt:
            o = low[id(t.f)][1]; h, w = o.shape
            out.append(o[np.minimum((np.arange(t.H) * h // t.H), h - 1)][:, np.minimum((np.arange(t.W) * w // t.W), w - 1)])
        return out
    PT.occlusion = lambda faces, tiles, reach: up(tiles)
    res = []
    for a in works:
        r = asset.build(a, out=OUT, painter=kit.paint, mats=kit.MATS, verbose=False)
        b = bytearray()                                          # how open each corner lies: smooth from corner to corner
        for p in a.parts:
            for f in p.faces:
                t, o = low[id(f)]; h, w = o.shape
                c = [float(o[min(h - 1, max(0, int(y / t.H * h - (y > t.H / 2) * .01))), min(w - 1, max(0, int(x / t.W * w - (x > t.W / 2) * .01)))]) for x, y in zip(t.pa, t.pb)]
                if len(c) > 4: c = [sum(c) / len(c)] * len(c)
                for q in asset.quads(f): b += bytes(int(max(0, min(1, c[i])) * 255) for i in q)
        open(os.path.join(OUT, a.name + '.open'), 'wb').write(bytes(b))
        res.append(r)
    return res


if __name__ == '__main__':
    tiles(OUT)
    r = bake(sys.argv[1:] or list(M))
    print(len(r), 'parts,', sum(x['quads'] for x in r), 'quads; largest sheet', max(r, key=lambda x: int(x['tex'].split('x')[0]) * int(x['tex'].split('x')[1]))['tex'])
