"""
PROJECT BASTION, the keel: a hall that is a gun. The ribs on both sides are its coils, the spine overhead is its bus, the track on the floor
is its bore, the door of eight leaves is its muzzle; whoever stands on the shuttle is the round. Suits do not stand in cupboards: four claws
hold each one in a ring, the way a stone is set.

Every sheet near a lamp carries the light of that lamp in its corners (kit.Mod.wash): a module is lit by itself, not by the torches of the room.
"""
import math
from foundry import Old as Mod, W, E, G, K, HUB, JOINT, dial, sheet, banded

T = 'tread'


def eight(m, r, z0, z1, mat, tone=2, look='plate', c=(0, 0), **k):
    """A disc of eight sides about z."""
    what = {'silver': (W, 5, HUB), 'copper': (K, 5, dial((0, .3, E, 6), (.3, .45, G, 1), (.45, 1.5, K, 6)))}.get(mat, (G, 3, dial((0, .5, G, 2), (.5, .62, G, 0), (.62, 1.5, G, 4))))
    return m.round('z', z0, z1, c, r, what[0], what[1], caps=what[2])


def spoke(c, a, *first):
    """What is drawn upright above c goes round c by a degrees."""
    return list(first) + ([('z', a, (c[0], c[1], 0))] if a else [])


def rib():
    """肋节: three blocks of a rib. It grows along +y; -x is the side of the hall. A bone, its winding, two shells with the channel between them,
    and at its root the knuckle with the lamp that lights the shells on both sides of it."""
    m = Mod('rib', '肋节').part('frame')
    m.box(-3, 0, -5, 5, 48, 5, 'graphite', 2, cut=(10, 16)).box(-5, 10, -7, 7, 38, 7, 'copper', 2, 'slit')
    m.box(-8, 6, -7, -3, 42, 7, 'graphite', 1)
    for s in (1, -1):
        b = lambda x0, y0, z0, x1, y1, z1, *a, **k: m.box(x0, y0, min(z0 * s, z1 * s), x1, y1, max(z0 * s, z1 * s), *a, **k)
        b(-12, 7, 2, -6, 41, 10, 'silver', 2, cut=(8, 34)).box(-9, 9, *((10, -3, 39, 12) if s > 0 else (-12, -3, 39, -10)), 'titan', 2, cut=(6, 15))
    m.round('z', -8, 8, (0, 0), 8.6, G, 4, banded(G, (.1, .85), 1, True)).round('z', 8, 10, (0, 0), 6.4, W, 5, caps=HUB).round('z', -10, -8, (0, 0), 6.4, W, 5, caps=HUB)
    m.box(-11, -2, -7, -8, 2, 7, 'lamp')
    return m.wash(.46, (-17, 0, -6, -17, 0, 6, 54, .95), (-17, 48, -6, -17, 48, 6, 54, .85))


def vein():
    """What the channel of a rib shows while it is charged: nothing else in the hall is allowed to glow like that."""
    return Mod('vein', '肋中能流').part('line').box(-9, 5, -1, -8, 43, 1, 'phase')


def ribfoot():
    """肋座: it stands on the floor, and its toe carries the field on towards the track."""
    m = Mod('ribfoot', '肋座').part('frame')
    m.box(-15, 0, -13, 13, 6, 13, 'graphite', 2, cut=(14, 13)).box(-11, 6, -10, 11, 12, 10, 'graphite', 1).two(8, 12, -8, 12, 24, 8, 'titan', 2)
    for s in (1, -1): m.box(-10, 8, min(9 * s, 12 * s), 10, 22, max(9 * s, 12 * s), 'silver', 2, cut=(20, 14))
    m.box(-26, 0, -8, -15, 5, 8, 'silver', 2, cut=(11, 16))
    return m.wash(.46, (-18, 20, -6, -18, 20, 6, 48, .9))


def vertebra():
    """椎: two ribs meet in it; the rail of the crane hangs under it. Two lamps look straight down."""
    m = Mod('vertebra', '椎').part('frame')
    eight(m, 15, -12, 12, 'graphite', 2)
    m.two(13, -9, -10, 27, 9, 10, 'titan', 2, cut=(14, 20)).two(18, -12, -11, 26, -9, 11, 'silver', 2)
    m.two(5, -25, -12, 12, -11, 12, 'silver', 2, cut=(12, 14)).two(12, -20, -9, 16, -9, 9, 'graphite', 2).two(13, -21, -8, 25, -19, 8, 'graphite', 2).two(14, -22, -6, 24, -21, 6, 'lamp')
    for s in (1, -1): eight(m, 9, min(12 * s, 15 * s), max(12 * s, 15 * s), 'silver', 2)
    return m.wash(.46, (19, -25, 0, 19, -25, 0, 34, .7), (-19, -25, 0, -19, -25, 0, 34, .7), (0, -6, 24, 0, -6, 24, 30, .5), (0, -6, -24, 0, -6, -24, 30, .5))


def spine(n=6):
    """脊: n blocks between two vertebrae: two bars of copper that carry the charge, and the rail."""
    L = n * 8
    m = Mod('spine', '脊').part('frame')
    m.box(-7, -7, -L, 7, 7, L, 'graphite', 1, cut=(14, 16)).two(8, -6, -L, 12, 4, L, 'copper', 2, 'quiet', cut=(16, 80)).two(7, -8, -L, 9, 6, L, 'titan', 2, cut=(20, 14))
    for z in range(-L + 20, L - 10, 20): m.two(7, -8, z - 2, 14, 6, z + 2, 'graphite', 2)
    m.box(-2, -19, -L, 2, -7, L, 'graphite', 2).box(-5, -22, -L, 5, -19, L, 'steel', 3, 'rail')
    return m.wash(.34, (0, -18, L, 0, -18, L, 40, .5), (0, -18, -L, 0, -18, -L, 40, .5))


def stringer(n=6):
    """桁: it ties rib to rib."""
    L = n * 8
    m = Mod('stringer', '桁').part('frame')
    m.box(-3, -4, -L, 3, 4, L, 'graphite', 2, cut=(8, 16)).box(-5, 1, -L, -3, 3, L, 'copper', 2, 'quiet', cut=(80, 4))
    return m.wash(.32, (-6, 0, L, -6, 0, L, 34, .5), (-6, 0, -L, -6, 0, -L, 34, .5))


def hull(n=6):
    """壳板: closes the field between two ribs, three blocks high; -x is the side of the hall."""
    L = n * 8
    m = Mod('hull', '壳板').part('frame')
    m.box(6, 0, -L, 9, 48, L, 'graphite', 1, 'ribs')
    for z0, z1 in ((-L + 9, -2), (2, L - 9)):
        m.box(3, 5, z0, 6, 43, z1, 'titan', 1, cut=(29, 19))
    return m.wash(.30, (-12, 0, L, -12, 0, L, 52, .55), (-12, 0, -L, -12, 0, -L, 52, .55), (-12, 48, L, -12, 48, L, 52, .55), (-12, 48, -L, -12, 48, -L, 52, .55))


C = (0, 34)                                                     # the middle of the setting
SPOKES = (45, 135, 225, 315)


def prong():
    """爪镶位: a suit is set in it like a stone. The inner ring is a bayonet: it has to turn by an eighth before the claws can spring."""
    m = Mod('prong', '爪镶位').part('frame')
    m.box(-20, 0, -18, 20, 4, 14, 'graphite', 2, cut=(20, 16), faces={'top': ('titan', 1, 'quiet')}).box(-11, 4, -3, 11, 6, 15, 'titan', 2).box(-8, 6, 1, 8, 7, 12, 'lamp')
    m.two(12, 4, -8, 17, 24, -3, 'graphite', 2, spin=('z', -22.5, (15, 4, 0)))
    m.box(-6, 4, -24, 6, 74, -14, 'graphite', 2, cut=(12, 16)).two(6, 8, -22, 8, 70, -17, 'copper', 2, 'slit').box(-5, 67, -20, 5, 72, -2, 'titan', 2, cut=(10, 10))
    for a in SPOKES:                                            # four long plates of the ring carry the claws; between them only the bone shows
        m.box(-12.5, C[1] + 27, -9, 12.5, C[1] + 34, -2, 'silver', 2, cut=(25, 7), spin=spoke(C, a))
        m.box(-12.5, C[1] + 28.5, -7, 12.5, C[1] + 32, -4, 'graphite', 2, cut=(25, 4), spin=spoke(C, a + 45))
    for k in range(8):
        m.box(-10.6, C[1] + 25, -7, 10.6, C[1] + 26.4, -5.5, 'lamp', spin=spoke(C, 45 * k))
    m.part('lock', 'frame', (0, C[1], 0))
    for k in range(8):
        m.box(-9.9, C[1] + 21.5, -8 + (k % 2) * .06, 9.9, C[1] + 24, -4 - (k % 2) * .06, 'titan', 3, cut=(20, 6), spin=spoke(C, 45 * k))
    for a in SPOKES: m.box(-3, C[1] + 23, -6, 3, C[1] + 29, -1, 'steel', 3, spin=spoke(C, a))
    m.part('plug', 'frame', (0, C[1], 0))
    for y in (C[1] - 6, C[1] + 5): m.box(-2, y - 2, -15, 2, y + 2, 1, 'steel', 3, 'rail')
    m.box(-5, C[1] - 10, -4, 5, C[1] + 9, -1, 'titan', 2).box(-3, C[1] - 8, -1, 3, C[1] + 7, 0, 'copper', 3)
    Y = C[1] + 30
    for i, a in enumerate(SPOKES):
        r = math.radians(a)
        m.part('claw%d' % i, 'frame', (-30 * math.sin(r), C[1] + 30 * math.cos(r), 0))
        q = lambda *first: spoke(C, a, *first)
        m.box(-4, Y - 3, -2, 4, Y + 3, 9, 'silver', 2, cut=(8, 11), spin=q())                                  # out of the ring
        for k in range(4): m.box(-4.6 + k * .04, Y - 3.2, 10 - 1.35, 4.6 - k * .04, Y + 3.2, 10 + 1.35, 'graphite', 3, spin=q(('x', 45 * k, (0, Y, 10))))
        e = ('x', -22.5, (0, Y, 10))
        m.box(-3, Y - 11, 8, 3, Y - 2, 12, 'silver', 2, cut=(6, 9), spin=q(e)).box(-1, Y - 11, 6.8, 1, Y - 3, 8, 'copper', 2, 'quiet', spin=q(e))
        tip = ('x', 22.5, (0, Y - 10.5, 14))
        m.box(-2, Y - 16, 12.6, 2, Y - 10, 15.4, 'silver', 2, spin=q(tip)).box(-1.5, Y - 17.5, 13, 1.5, Y - 16, 15, 'copper', 3, spin=q(tip))
    ring = [(-26 * math.sin(math.radians(45 * k)), C[1] + 26 * math.cos(math.radians(45 * k)), 2) for k in range(8)]
    lamps = [(*p, *p, 22, .5) for p in ring]
    return m.light((0, 2, .8, 14)).wash(.50, *lamps, (-8, 10, 8, 8, 10, 8, 32, .7), (0, 70, 40, 0, 70, 40, 84, .75))


def drum():
    """转轮兵器架: eight places round a hub, like the chambers of a revolver. It turns the one you want down to your hand."""
    m = Mod('drum', '转轮兵器架').part('frame')
    m.box(-20, 0, -18, 20, 4, 10, 'graphite', 2, cut=(20, 16), faces={'top': ('titan', 1, 'quiet')}).two(12, 4, -8, 17, 24, -3, 'graphite', 2, spin=('z', -22.5, (15, 4, 0)))
    m.box(-6, 4, -24, 6, 74, -14, 'graphite', 2, cut=(12, 16)).two(6, 8, -22, 8, 70, -17, 'copper', 2, 'slit').box(-5, 67, -20, 5, 72, -2, 'titan', 2, cut=(10, 10)).box(-5, C[1] - 5, -15, 5, C[1] + 5, -6, 'graphite', 2)
    for a in SPOKES:
        m.box(-12.5, C[1] + 27, -9, 12.5, C[1] + 34, -2, 'silver', 2, cut=(25, 7), spin=spoke(C, a))
        m.box(-12.5, C[1] + 28.5, -7, 12.5, C[1] + 32, -4, 'graphite', 2, cut=(25, 4), spin=spoke(C, a + 45))
    for k in range(8):
        m.box(-10.6, C[1] + 25, -7, 10.6, C[1] + 26.4, -5.5, 'lamp', spin=spoke(C, 45 * k))
    m.part('rotor', 'frame', (0, C[1], 0))
    eight(m, 9, -6, 1, 'silver', 2, c=C)
    eight(m, 5, 1, 4, 'copper', 3, c=C)
    for k in range(8):
        q = spoke(C, 45 * k)
        m.box(-2, C[1] + 8, -5, 2, C[1] + 22, -2, 'titan', 3, spin=q).two(2.5, C[1] + 15, -3, 4, C[1] + 20, 4, 'silver', 2, spin=q).box(-4, C[1] + 15, -4, 4, C[1] + 20, -2.5, 'graphite', 3, spin=q)
    ring = [(-26 * math.sin(math.radians(45 * k)), C[1] + 26 * math.cos(math.radians(45 * k)), 2) for k in range(8)]
    return m.light((0, 2, .8, 14)).wash(.50, *[(*p, *p, 24, .5) for p in ring], (0, 70, 40, 0, 70, 40, 84, .75))


def track():
    """弹射道: one block of the bore; it lies in a trench, its top is the floor."""
    m = Mod('track', '弹射道').part('frame')
    m.box(-24, 0, -8, 24, 3, 8, 'graphite', 0, cut=(16, 16)).two(8, 3, -8, 13, 14, 8, 'graphite', 2, cut=(5, 16)).two(7, 14, -8, 14, 16, 8, 'steel', 3, 'rail')
    m.box(-4, 3, -8, 4, 9, 8, 'copper', 3, 'quiet', cut=(8, 16)).two(18, 3, -8, 24, 16, 8, 'graphite', 2, cut=(7, 16), faces={'top': ('titan', 2, 'quiet')})
    return m.wash(.62)


def pole():
    """极靴: the field of a rib runs under a low sill to the track and comes out of two horns that lean over it."""
    m = Mod('pole', '极靴').part('frame')
    m.box(-8, 0, -7, 44, 3, 7, 'graphite', 2, cut=(13, 14)).box(8, 0, -8, 32, 4, 8, 'copper', 3, 'ribs')
    lean = ('z', 22.5, (0, 0, 0))
    m.box(-4, 2, -4, 3, 13, 4, 'copper', 2, 'slit', spin=lean).box(-7, 3, -5, -4, 16, 5, 'silver', 2, cut=(10, 13), spin=lean).box(3, 2, -5, 5, 11, 5, 'silver', 2, cut=(10, 13), spin=lean).box(-4, 12, -4, 3, 14, 4, 'graphite', 2, spin=lean)
    m.box(-10, 0, -5, -8, 2, 5, 'lamp')
    return m.wash(.48, (-16, 2, -4, -16, 2, 4, 30, .8), (20, 40, 0, 20, 40, 0, 60, .5))


def deck():
    """甲板: what one walks on; plates of three and a half blocks by three."""
    return Mod('deck', '甲板').part('frame').box(-28, -2, -24, 28, .3, 24, 'graphite', 2, faces={'top': ('graphite', 2, 'quiet')}, cut=(56, 48)).wash(.66, (-28, 24, 0, -28, 24, 0, 60, .3))


def bulk():
    """隔板: three blocks by three, upright, on the wall that the muzzle sits in; -z is the side of the hall."""
    m = Mod('bulk', '隔板').part('frame').box(-24, -24, -3, 24, 24, 0, 'graphite', 1, cut=(48, 48)).box(-21, -21, -5, 21, 21, -3, 'titan', 0, cut=(42, 21))
    return m.wash(.52)


def shuttle():
    """滑梭: what throws you. Two shoes close on the boots; two vanes behind them push against the field."""
    m = Mod('shuttle', '滑梭').part('car')
    m.box(-13, 0, -14, 13, 3, 14, 'graphite', 2).box(-9, 3, -11, 9, 5, 11, 'silver', 2, cut=(18, 22), faces={'top': ('titan', 2, T)}).two(4, 0, 14, 10, 4, 26, 'silver', 2).box(-4, 0, 14, 4, 3, 32, 'titan', 2)
    m.two(10, 3, -12, 14, 7, 12, 'silver', 2, cut=(5, 24))
    for s, k in ((1, 'l'), (-1, 'r')):
        m.part('shoe_' + k, 'car', (9 * s, 5, 0)).box(min(7 * s, 10 * s), 5, -5, max(7 * s, 10 * s), 9, 6, 'titan', 3)
        m.part('vane_' + k, 'car', (12 * s, 5, -11))
        l = ('z', -22.5 * s, (12 * s, 5, 0))
        b = lambda x0, *a, **q: m.box(min(x0 * s, a[2] * s), a[0], a[1], max(x0 * s, a[2] * s), *a[3:], spin=l, **q)
        b(10, 4, -15, 14, 24, -8, 'silver', 2, cut=(8, 20)); b(11, 24, -14, 13, 31, -9, 'titan', 3); b(9, 7, -13, 10, 22, -10, 'copper', 3, 'slit')
    return m.wash(.60, (0, 60, 10, 0, 60, 10, 90, .6))


R = 72                                                          # the bore of the muzzle


def iris():
    """八瓣炮口: its middle is the origin. A ring turns and lets go of the leaves; then each leaf runs outwards on its own rail."""
    m = Mod('iris', '八瓣炮口').part('frame')
    m.a.density = 1                                             # fourteen blocks wide: at 2 it does not fit one texture
    for k in range(8):
        a = spoke((0, 0), 45 * k)
        m.box(-41, 80, -14 + (k % 2) * .06, 41, 104, 12 - (k % 2) * .06, 'graphite', 2, cut=(41, 24), spin=a)
        m.box(-31, 86, 12, 31, 101, 17, 'silver', 2, cut=(31, 15), spin=a)
        h = spoke((0, 0), 45 * k + 22.5)
        m.box(-8, 84, 12, 8, 110, 21, 'titan', 2, cut=(16, 13), spin=h).box(-5, 80, 13, 5, 84, 16, 'lamp', spin=h)
    m.part('ring', 'frame')
    for k in range(8):
        a = spoke((0, 0), 45 * k)
        m.box(-31, 73, 8 + (k % 2) * .06, 31, 79, 13 - (k % 2) * .06, 'titan', 2, cut=(31, 6), spin=a).box(-6, 68, 9, 6, 74, 15, 'silver', 2, spin=a)
    for k in range(8):
        a = spoke((0, 0), 45 * k)
        m.part('leaf%d' % k, 'frame')
        z, mat = (1, 'silver') if k % 2 == 0 else (-6, 'titan')
        for y0, y1, t in ((3, 14, 0), (14, 27, 1), (27, 41, 2), (41, 57, 3), (57, 79, 4)):
            m.box(-y1 * .4142, y0, z - t * .5, y1 * .4142, y1, z + 4 + t * .5 - .02, mat, 2, cut=(99, 99), spin=a)
        m.box(-2.5, 8, z + 4, 2.5, 74, z + 7, 'graphite' if k % 2 == 0 else 'silver', 2, cut=(5, 22), spin=a)
        if k % 2 == 0: m.box(-5, 2, z + 4, 5, 12, z + 9, 'silver', 2, spin=a)
    lamps = []
    for k in range(8):
        r = math.radians(45 * k + 22.5); p = (-76 * math.sin(r), 76 * math.cos(r), 26)
        lamps.append((*p, *p, 74, .7))
    return m.wash(.50, *lamps)


ALL = [rib, vein, ribfoot, vertebra, spine, stringer, hull, prong, drum, track, pole, deck, bulk, shuttle, iris]

if __name__ == '__main__':
    import os, sys, time
    import kit
    os.makedirs(kit.OUT, exist_ok=True)
    for f in ALL:
        if sys.argv[1:] and f.__name__ not in sys.argv[1:]: continue
        t = time.time(); r = kit.build(f()); print('%-10s %4.1f s %s' % (f.__name__, time.time() - t, {k: v for k, v in r.items() if isinstance(v, (int, float))} if isinstance(r, dict) else ''))
