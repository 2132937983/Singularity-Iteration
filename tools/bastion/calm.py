"""
PROJECT BASTION, the calm look: the field does the work, matter only holds the field.

Large quiet sheets of silver, one seam, rings. Nothing is clamped, bolted or piped where one can see it. Cuboids and steps of 22.5 degrees as
everywhere; a ring has sixteen sides with mitred ends. python3 tools/bastion/calm.py [names]
"""
import sys
from foundry import *

T = 'titanium'
TAN = math.tan(math.radians(11.25))


def satin(m=W, b=6, edge=True, turn=0):
    """A quiet sheet: light from above that fades in three long steps, and an edge of one texel. No outline, no screws."""
    def f(w, h):
        s = Sheet(w, h, (m, b))
        for y in range(h):
            for x in range(w):
                t = (y + x * .35) / (h + w * .35)
                s.put(x, y, (m, b + (1 if t < .22 + turn * .1 else 0)))
        if edge and w > 3 and h > 3:
            s.rect(0, 0, w, 1, (m, min(8, b + 2))).rect(0, 1, 1, h, (m, min(8, b + 1))).rect(1, h - 1, w, h, (m, max(0, b - 2))).rect(w - 1, 1, w, h, (m, max(0, b - 1)))
        return s
    return f


def part_of(pic, W_, H_, x, y):
    """A cut from a larger picture: a long sheet stays one sheet though it is made of several pieces, for the sake of its light."""
    big = {}
    def f(w, h):
        if not big: big[0] = pic(W_, H_)
        return big[0].sub(x, y, x + w, y + h)
    return f


class Calm(Work):
    def sheet(self, v, pic, mat=W):
        """One face: its corners from the lower left, seen from outside, counter-clockwise."""
        f = kit.Plate(np.array(v, float), mat)
        f.art, f.tone, f.plain, f.look, f.cut, f.seed, f.ends = None, 2, True, pic, (16, 16), 0, None
        self.p.add([f])
        return self

    def ring(self, y0, y1, r0, r1, out=None, inn=None, top=None, under=None, mat=W, only=None, c=(0, 0, 0)):
        """Sixteen sides about y; r0, r1: where its flat sides are. A picture that is None leaves that side out."""
        for k in range(16) if only is None else only:
            a = math.radians(22.5 * k); s, q = math.sin(a), math.cos(a)
            at = lambda u, y, r: (c[0] + u * q + r * s, c[1] + y, c[2] - u * s + r * q)
            o, i = r1 * TAN, r0 * TAN
            if out: self.sheet([at(-o, y0, r1), at(o, y0, r1), at(o, y1, r1), at(-o, y1, r1)], out, mat)
            if inn: self.sheet([at(i, y0, r0), at(-i, y0, r0), at(-i, y1, r0), at(i, y1, r0)], inn, mat)
            if top: self.sheet([at(-o, y1, r1), at(o, y1, r1), at(i, y1, r0), at(-i, y1, r0)], top, mat)
            if under: self.sheet([at(o, y0, r1), at(-o, y0, r1), at(-i, y0, r0), at(i, y0, r0)], under, mat)
        return self

    def disc(self, y, r, pic, up=True, mat=W):
        o = r * TAN; R = r / math.cos(math.radians(11.25))
        v = [(R * math.sin(math.radians(22.5 * k - 11.25)), y, R * math.cos(math.radians(22.5 * k - 11.25))) for k in range(16)]
        return self.sheet(v if up else [(x, y_, -z) for x, y_, z in v], pic, mat)

    def tall(self, x0, x1, z0, z1, ys, pic, **own):
        """An upright sheet, cut at ys for its light only."""
        W_, H_ = int(round((x1 - x0) * 2)), int(round((ys[-1] - ys[0]) * 2))
        for a, b in zip(ys, ys[1:]):
            self.bar(x0, a, z0, x1, b, z1, flat(W, 4), front=part_of(pic, W_, H_, 0, int(round((ys[-1] - b) * 2))), back=None, top=own.get('top') if b == ys[-1] else None, under=own.get('under') if a == ys[0] else None, left=own.get('side', flat(W, 3)), right=own.get('side', flat(W, 3)))
        return self


# ---------------------------------------------------------------------------------------------------------------- the trap
R0, R1 = 24, 28                                                 # inside and outside of the rings, pixels


def halo():
    """约束环: one of the two coils. Its light runs along the inside; each of the sixteen pieces is by itself, for the light that is lit says how far the work is."""
    m = Calm('q_halo', '约束环').part('ring')
    def rim(w, h):                                              # a closed shell of two halves: one line between them
        s = satin(W, 6)(w, h); s.rect(0, h // 2, w, h // 2 + 1, (W, 1)); s.rect(0, h // 2 + 1, w, h // 2 + 2, (W, 8)); return s
    m.ring(-2, 2, R0, R1, rim, None, satin(W, 7, False), satin(W, 4, False))
    m.ring(.5, 2, R0, R0 + .01, None, flat(W, 6)).ring(-2, -.5, R0, R0 + .01, None, flat(W, 4))
    m.ring(-.5, .5, R0 + 1.2, R0 + 1.3, None, flat(G, 1)).ring(.49, .5, R0, R0 + 1.2, under=flat(G, 2)).ring(-.5, -.49, R0, R0 + 1.2, top=flat(G, 2))
    for k in range(16):
        m.part('l%d' % k, 'ring')
        m.ring(-.5, .5, R0 + .9, R0 + 1, None, flat('ion', 6), mat='ion', only=(k,))
    return m


def seat():
    """底座: where the suit stands when the field is off. A dark dish, and the floor round it in circles."""
    m = Calm('q_seat', '底座').part('b')
    m.disc(.3, 56, flat(G, 3)).ring(0, .3, 55.99, 56, flat(W, 5))
    for r, t in ((55.2, .8), (44, .4), (33, .4)): m.ring(.3, .36, r, r + t, flat(W, 5), flat(W, 5), flat(W, 7))
    m.disc(1, 3, flat(G, 3))
    for a, b in ((3, 6), (6, 10), (10, 15), (15, 22.5)): m.ring(.9, 1, a, b, top=flat(G, 3))      # in circles for the sake of the shadow on it
    m.ring(.3, 1, 22.4, 22.5, flat(W, 4)).ring(1, 1.06, 21.7, 22.5, None, flat(W, 5), flat(W, 7))
    for r, t in ((14, .4), (4.5, .4)): m.ring(1, 1.06, r, r + t, flat(W, 5), flat(W, 5), flat(W, 6))
    return m.wash(.40, (0, 60, 0, 0, 60, 0, 120, .9))


def eye():
    """天井: rings that hang under the ceiling; the lamps lie on their backs, so that one sees the light and not the lamp. y 0: the ceiling."""
    m = Calm('q_eye', '天井').part('b')
    for r, y in ((54, -7), (40, -11), (28, -15)):
        m.ring(y, y + 2, r - 5, r, satin(W, 6), satin(W, 5), flat(W, 5), satin(W, 6, False))
        m.ring(y + 2, y + 2.6, r - 3.2, r - 2, flat('lamp', 6), flat('lamp', 6), flat('lamp', 7), mat='lamp')
    return m.wash(.70, (0, -60, 0, 0, -60, 0, 90, .4))


def sky():
    """天光: what one sees between the rings: the ceiling, lit by the lamps on their backs."""
    return Calm('q_sky', '天光').part('b').disc(-.3, 57, glow('lamp', (W, 8)) if False else flat(W, 8), up=False).ring(-.35, -.3, 57, 62, under=flat(W, 6)).wash(1.3)


# ---------------------------------------------------------------------------------------------------------------- the room
H = 96                                                          # six blocks
SEAM = 27                                                       # where the one line of the room runs, pixels


def wall(w=3, name='q_wall'):
    """静墙: two sheets and the seam between them. What the place needs goes through the seam; it is the only line in the room."""
    L = 8 * w; x = L - .25
    m = Calm(name, '静墙').part('b')
    m.bar(-L, 0, -8, L, H - 12, 0, flat(G, 1), back=None, top=None, under=None, left=None, right=None).bar(-L, H - 12, -8, L, H, 0, flat(W, 7), back=None, top=None, under=None, left=None, right=None)
    m.tall(-x, x, 0, 8, (2, 14, SEAM - 1.5), satin(W, 6), top=satin(W, 7, False), under=flat(W, 1))
    m.tall(-x, x, 0, 6, (SEAM + 1.5, SEAM + 14, SEAM + 32, H - 10), satin(W, 6, turn=1), under=flat(W, 3), top=flat(W, 6))
    m.bar(-L, SEAM - .5, 0, L, SEAM + .5, .5, flat('lamp', 7), mat='lamp', back=None)
    m.bar(-L, H - 8, 0, L, H - 6, 2, flat('lamp', 7), mat='lamp', back=None)
    return m.wash(.66, (-90, SEAM, 9, 90, SEAM, 9, 24, .34), (-90, H - 4, 9, 90, H - 4, 9, 50, .46), (-90, 2, 14, 90, 2, 14, 16, -.16))


def floor(w=3, name='q_floor'):
    L = 8 * w
    def pic(W_, H_):
        s = Sheet(W_, H_, (G, 3))
        for y in range(H_):
            for x in range(W_):
                if (x + y * .7) / (W_ + H_ * .7) < .34: s.put(x, y, (G, 4))
        return s.rect(0, 0, W_, 1, (G, 5)).rect(0, 0, 1, H_, (G, 5)).rect(0, H_ - 1, W_, H_, (G, 1)).rect(W_ - 1, 0, W_, H_, (G, 1))
    return Calm(name, '静地').part('b').bar(-L, -2, -L, L, .1, L, flat(G, 2), top=pic).wash(.52)


def ceiling(w=3, name='q_ceiling'):
    L = 8 * w
    return Calm(name, '静顶').part('b').bar(-L, -.5, -L, L, 2, L, flat(W, 3), under=satin(W, 5)).wash(1.0)


ALL = {f.__name__: f for f in (halo, seat, eye, sky, wall, floor, ceiling)}

if __name__ == '__main__':
    import time
    os.makedirs(kit.OUT, exist_ok=True)
    for n in sys.argv[1:] or ALL:
        t = time.time(); r = build(ALL[n](), 5.0); print('%-10s %5.1f s  %d quads, %d colours' % (n, time.time() - t, r['quads'], r['colours']))
