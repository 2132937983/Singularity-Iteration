"""PROJECT BASTION: the samples of the new look: what walls, floors and posts are made of, an arm and a rail gun. python3 tools/bastion/works.py [names]"""
import math
from foundry import *

Z45 = lambda c, d=45: ('z', d, c)


# ================================================================================================================ blocks
def panel(w, h, W=W, E=E, lo=0):
    """壳板 as the connected texture draws it: one plate over several blocks, its corners cut for the locks, a pressed field in the middle."""
    def f(W_, H_):
        s = Sheet(W_, H_, (W, 5 - lo)).plate(0, 0, W_, H_, W, 5 - lo, .2, gloss=.6)
        n = 7
        ins = lambda x, y, d: d <= x < W_ - d and d <= y < H_ - d and min(x - d, W_ - 1 - d - x) + min(y - d, H_ - 1 - d - y) >= n
        for y in range(H_):
            for x in range(W_):
                if ins(x, y, 3):
                    t = (x + y * .62) / (W_ + H_ * .62)
                    k = 6 - lo + (1 if t < .36 or .52 < t < .60 else 0)
                    if not ins(x, y - 1, 3) or not ins(x - 1, y, 3): k = 8 - lo
                    elif not ins(x, y + 1, 3) or not ins(x + 1, y, 3): k = 3 - lo
                    s.put(x, y, (W, k))
                elif ins(x, y, 2): s.put(x, y, (W, max(0, 1 - lo)))
        return s
    return f


def hull(w=2, h=2, name='w_hull'):
    """壳板"""
    m = Work(name, '壳板').part('b')
    return m.bar(-8 * w, 0, -8, 8 * w, 16 * h, 8, panel(w, h), top=sheet(W, 6), under=sheet(W, 3), left=sheet(W, 4), right=sheet(W, 4))


def hull1(): return hull(2, 1, 'w_hull1')


def roof():
    """壳板，深色: for ceilings and for what should stand back."""
    return Work('w_roof', '深色壳板').part('b').bar(-16, 0, -16, 16, 2, 16, sheet(G, 4), under=panel(2, 2, G, G, 2))


def service(h=3, name='w_service'):
    """管线墙: where the copper of the hall runs; it lies open between two posts, so one sees what feeds the place."""
    H = 16 * h
    m = Work(name, '管线墙').part('b')
    m.bar(-8, 0, -8, 8, H, 1, cast(2, 2)).both(5.5, 0, 1, 8, H, 8, milled(W, 5, 1, bolts=False)).bar(-5.5, H - 2.5, 1, 5.5, H, 8, sheet(W, 5)).bar(-5.5, 0, 1, 5.5, 2, 8, sheet(W, 5))
    m.both(1.7, 2, 2, 4, H - 2.5, 4.5, wind(False, K, 4) if False else sheet(K, 5, .1, .3))
    m.round('y', 2, H - 2.5, (0, 3.6), 1.5, E, 5, banded(E, (.2, .5, .8)))
    for y in range(6, H - 6, 12): m.bar(-5.5, y, 1, 5.5, y + 2.5, 6, sheet(G, 4))
    return m


def louvres(name='w_vent'):
    """百叶: one block; the air of the machines goes through."""
    m = Work(name, '百叶').part('b')
    m.bar(-8, 0, -8, 8, 16, 2, flat(G, 0)).both(6, 0, 2, 8, 16, 8, sheet(W, 5)).bar(-6, 14, 2, 6, 16, 8, sheet(W, 5)).bar(-6, 0, 2, 6, 2, 8, sheet(W, 5))
    for i in range(4): m.bar(-6, 2.6 + i * 2.9, 3, 6, 3.4 + i * 2.9, 7.2, sheet(W, 6), spin=('x', 22.5, (0, 3 + i * 2.9, 5)))
    return m


def plinth(w=1, name='w_plinth'):
    """基座: the lowest course of a wall: a casting that takes the kicks, and a strip that closes it."""
    L = 8 * w
    m = Work(name, '基座').part('b')
    m.bar(-L, 0, -8, L, 10, 6, cast(3, 2)).bar(-L, 10, -8, L, 16, 9, sheet(W, 5), under=sheet(W, 2)).bar(-L + .5, 9.2, 6, L - .5, 10, 8, glow(), mat='lamp')
    for x in range(-L + 4, L, 8): m.bar(x - 2.5, 2, 6, x + 2.5, 7, 6.6, louvre(G, 3, (G, 0), 3))
    return m.light(*[(x + .5 - w / 2, .4, .6, 15) for x in range(w)])


def cornice(w=1, name='w_cornice'):
    """檐口: it takes the corner away between wall and ceiling; the lamp lies in the gap under it and looks down the wall."""
    L = 8 * w
    m = Work(name, '檐口').part('b')
    m.bar(-L, 0, -8, L, 16, -2, sheet(W, 4)).bar(-L, 12, -2, L, 16, 12, cast(2, 2))
    m.bar(-L, 3, -3.2, L, 17, 0, milled(W, 5, 1, bolts=False), spin=('x', 45, (0, 6, 0)))
    m.bar(-L, 2.2, -2, L, 3.4, 1.4, sheet(G, 3)).bar(-L, 0, -2, L, 2.2, .8, glow(), mat='lamp')
    return m.light(*[(x + .5 - w / 2, .2, .6, 15) for x in range(w)])


def post(h=5, name='w_post'):
    """立柱: four silver corners, and between them the winding that it carries: a post is a coil."""
    H = 16 * h
    m = Work(name, '立柱').part('b')
    m.bar(-8, 0, -8, 8, 5, 8, cast(3, 1)).bar(-8, H - 5, -8, 8, H, 8, cast(3, 1)).bar(-4.6, 5, -4.6, 4.6, H - 5, 4.6, flat(G, 1))
    for y in range(5, H - 10, 17):
        t = min(y + 14, H - 7)
        m.round('y', y + 1.5, t, (0, 0), 6.1, K, 5, turns(K, 3), flat(K, 3))
        if t + 3 <= H - 5: m.bar(-7, t, -7, 7, t + 3, 7, sheet(G, 4))
    for sx in (1, -1):
        for sz in (1, -1):
            x0, x1, z0, z1 = sorted((4.6 * sx, 7.6 * sx)) + sorted((4.6 * sz, 7.6 * sz))
            m.bar(x0, 5, z0, x1, H - 5, z1, milled(W, 5, 0, bolts=False))
    return m


def deck(w=2, name='w_deck'):
    """甲板"""
    L = 8 * w
    def pic(W_, H_):
        s = Sheet(W_, H_, (G, 4)).plate(0, 0, W_, H_, G, 4, .3, gloss=.5)
        s.rect(4, 4, W_ - 4, H_ - 4, (G, 1)).paste(tread(G, 4)(W_ - 10, H_ - 10), 5, 5)
        return s
    return Work(name, '甲板').part('b').bar(-L, -4, -L, L, .2, L, sheet(G, 4), top=pic)


def grating(name='w_grate'):
    """格栅: the gangway; under it the pipes run, and a lamp."""
    m = Work(name, '格栅').part('b').bar(-8, -14, -8, 8, -13, 8, flat(G, 1)).both(6.5, -6, -8, 8, .6, 8, sheet(W, 5)).round('z', -8, 8, (-2.5, -9), 2, K, 5, banded(K, (.1, .9), 3, True)).round('z', -8, 8, (2.8, -9.5), 1.5, E, 5, banded(E, (.5,), 2, True))
    for i in range(6): m.bar(-6.5, -1.6, -7.6 + i * 2.67, 6.5, .2, -6.4 + i * 2.67, sheet(E, 4))
    for x in (-3, 2): m.bar(x, -1.2, -8, x + 1, -.2, 8, sheet(E, 3))
    return m


def window(w=2, h=2, name='w_window'):
    """观察窗"""
    L, H = 8 * w, 16 * h
    m = Work(name, '观察窗').part('b')
    m.both(L - 3, 0, -4, L, H, 6, milled(W, 5, 0, bolts=False)).bar(-L + 3, H - 3, -4, L - 3, H, 6, sheet(W, 5)).bar(-L + 3, 0, -4, L - 3, 3, 6, sheet(W, 5)).bar(-L + 3, 3, -1, L - 3, H - 3, 1, glass)
    for sx in (1, -1):
        for y0, c in ((3, 1), (H - 3, -1)): m.bar(*sorted((sx * (L - 3.5), sx * (L - 7)))[:1], min(y0, y0 + 3.5 * c), 1, sorted((sx * (L - 3.5), sx * (L - 7)))[1], max(y0, y0 + 3.5 * c), 3, sheet(E, 5))
    return m


def girder(w=4, name='w_girder'):
    """天花梁: an I-beam with round holes; lamps between its flanges."""
    L = 8 * w
    def web(W_, H_):
        s = Sheet(W_, H_, (G, 3))
        for c in range(8, W_, 16):
            for y in range(H_):
                for x in range(c - 6, c + 6):
                    q = math.hypot(x + .5 - c, y + .5 - H_ / 2)
                    if q < 4: s.put(x, y, (G, 0))
                    elif q < 5.4: s.put(x, y, (G, 6 if x + y < c + H_ / 2 else 4))
        return s
    return Work(name, '天花梁').part('b').bar(-L, 12, -6, L, 16, 6, sheet(G, 4)).bar(-L, 0, -6, L, 3, 6, milled(W, 5, 0, bolts=False)).bar(-L, 3, -2, L, 12, 2, web)


def bench():
    """工作台: a low cast block with a silver top and two forks of rubber."""
    m = Work('w_bench', '工作台').part('b').bar(-6, 0, -7, 6, 10, 7, cast(3, 1)).bar(-8, 10, -8, 8, 13, 8, sheet(W, 5), top=milled(W, 5, 1, bolts=False))
    for z in (-5, 5): m.bar(-2.4, 13, z - 1, 2.4, 14.2, z + 1, sheet('rubber', 4)).both(1.5, 14.2, z - 1, 2.4, 16, z + 1, sheet('rubber', 4))
    return m


# ================================================================================================================ the arm
LINKS = dict(A=30 / 16, B=26 / 16, HAND=12 / 16, SHOULDER=16 / 16)


def arm():
    """机械臂: a round table, a yoke with two bearings, a beam of two plates with its actuator between them, a round fore-arm with its motor, three joints one can see."""
    m = Work('w_arm', '机械臂').part('foot')
    m.round('y', 0, 3, (0, 0), 13, G, 3, caps=dial((0, .8, G, 2), (.8, 1.5, G, 5)))
    m.round('y', 3, 6, (0, 0), 11.5, W, 5, banded(W, (.4,)), dial((0, .84, G, 2), (.84, 1.5, W, 6)))
    for k in range(8):
        a = math.radians(45 * k + 22.5); m.bar(11.2 * math.sin(a) - 1, 3, 11.2 * math.cos(a) - 1, 11.2 * math.sin(a) + 1, 4.2, 11.2 * math.cos(a) + 1, sheet(E, 5))
    m.round('y', 6, 7.6, (0, 0), 8.6, K, 5, turns(K, 2))
    m.part('turret', 'foot', (0, 7.6, 0))
    m.round('y', 7.6, 10, (0, 0), 10, W, 5, banded(W, (.5,)), dial((0, .6, G, 3), (.6, .7, G, 0), (.7, 1.5, W, 6)))
    m.both(5.6, 10, -5, 8.6, 17, 5, milled(W, 5, 1, bolts=False)).both(5.6, 17, -3.6, 8.6, 20.5, 3.6, sheet(W, 5))
    m.round('x', 8.6, 10, (16, 0), 4.6, W, 5, caps=HUB).round('x', -10, -8.6, (16, 0), 4.6, W, 5, caps=HUB)
    m.bar(-5, 10, -10, 5, 17.5, -5, louvre(G, 4, (G, 0), 4), top=milled(G, 4, 1, bolts=False)).bar(-3.4, 11, -11, 3.4, 16.5, -10, sheet(K, 5))
    m.part('upper', 'turret', (0, 16, 0))
    m.round('x', -5.5, 5.5, (16, 0), 4.4, G, 4, banded(G, (.15, .8), 1, True), JOINT)
    for s in (1, -1):
        x0, x1 = sorted((2.8 * s, 5.2 * s))
        m.bar(x0, 19, -3.8, x1, 42.5, 3.8, milled(W, 5, 1, bolts=False))
        x0, x1 = sorted((5.2 * s, 6 * s)); m.bar(x0, 23, -2, x1, 38, 2, sheet(W, 7))
    m.bar(-2.8, 22, -2.6, 2.8, 25, 2.6, cast(4, 1)).bar(-2.8, 37, 0, 2.8, 40, 3.6, cast(4, 1))
    m.bar(-3.4, 20.5, 2.6, 3.4, 29, 5.2, milled(W, 6, 1, bolts=False)).bar(-2.2, 29, 2.6, 2.2, 31.5, 4.2, sheet(W, 5)).bar(-2.8, 31.5, -1, 2.8, 33.5, 1, sheet(G, 4))
    m.round('x', -6.4, 6.4, (46, 0), 4.2, G, 4, banded(G, (.12, .85), 1, True), HUB)
    m.part('cyl', 'upper', (0, 24, -4)).round('y', 23, 36, (0, -4), 1.9, K, 5, banded(K, (.12, .5, .88), 2), flat(K, 3))
    m.part('rod', 'cyl', (0, 24, -4)).round('y', 30, 48, (0, -4), 1, E, 6, caps=flat(E, 6))
    m.part('fore', 'upper', (0, 46, 0))
    m.bar(-2.4, 43, -5.4, 2.4, 50, -3, sheet(G, 4)).bar(-4.2, 48, -3.6, 4.2, 56, 3.6, milled(W, 5, 1, bolts=False))
    m.round('z', -10, -3.6, (0, 52.4), 2.9, G, 4, lambda k: banded(G, (.15, .3, .45, .6, .75), 1)(k), dial((0, .3, K, 6), (.3, .5, G, 1), (.5, 1.5, G, 4)))
    m.round('x', 4.2, 5.2, (52, 0), 2.5, K, 5, caps=JOINT).round('x', -5.2, -4.2, (52, 0), 2.5, K, 5, caps=JOINT)
    m.round('y', 56, 66, (0, 0), 3.5, W, 5, banded(W, (.08, .9)), flat(W, 4)).round('y', 58.5, 62.5, (0, 0), 4, K, 5, turns(K, 2), flat(K, 3)).round('y', 66, 69.4, (0, 0), 2.7, G, 4, caps=flat(G, 3))
    m.part('wrist', 'fore', (0, 72, 0))
    m.round('x', -3.6, 3.6, (72, 0), 3, W, 5, banded(W, (.3, .65), 2, True), HUB).round('y', 74, 76, (0, 0), 2.4, G, 4)
    m.part('tool', 'wrist', (0, 76, 0)).round('y', 76, 78.4, (0, 0), 4, W, 5, banded(W, (.5,)), dial((0, .5, G, 2), (.5, 1.5, W, 6)))
    for s, k in ((1, 'l'), (-1, 'r')):
        b = lambda x0, y0, z0, x1, y1, z1, *a: m.bar(min(x0 * s, x1 * s), y0, z0, max(x0 * s, x1 * s), y1, z1, *a)
        m.part('jaw_' + k, 'tool', (3 * s, 79, 0))
        b(2, 78.4, -1.6, 5, 80.6, 1.6, sheet(G, 4)); b(3.4, 80.6, -1.4, 5.4, 84, 1.4, sheet(W, 6)); b(2.2, 84, -1.2, 4.6, 87, 1.2, sheet(W, 5)); b(1.4, 83, -1, 2.2, 87, 1, sheet('rubber', 4))
    return m


def actuator(fore):
    """The rod between beam and fore-arm follows the elbow (degrees): how the cylinder leans, how far the rod is out."""
    t = math.radians(fore); y, z = 2.5, -4.2                     # the heel of the fore-arm, from the elbow
    y, z = y * math.cos(t) - z * math.sin(t), y * math.sin(t) + z * math.cos(t)
    dy, dz = 46 + y - 24, z + 4
    return {'cyl': [0, 0, 0, math.degrees(math.atan2(dz, dy)), 0, 0], 'rod': [0, math.hypot(dy, dz) - 24, 0]}


# ================================================================================================================ the gun
def gun():
    """轨道炮: the winding of its store stands open between four corners; two rails as long as three blocks. A current pushes them apart, thus
    the jacket and the clamps: the thick end is where the push is strongest."""
    m = Work('w_gun', '轨道炮').part('foot')
    m.bar(-8, 0, -8, 8, 2.5, 8, cast(3, 1)).round('y', 2.5, 9.5, (0, 0), 6, K, 5, turns(K, 3))
    for sx in (1, -1):
        for sz in (1, -1):
            x0, x1 = sorted((4.4 * sx, 7.6 * sx)); z0, z1 = sorted((4.4 * sz, 7.6 * sz))
            m.bar(x0, 2.5, z0, x1, 9, z1, milled(W, 5, 0, bolts=False))
    m.bar(-7.8, 9, -7.8, 7.8, 11, 7.8, sheet(W, 6), top=milled(W, 5, 1)).round('y', 11, 12.6, (0, 0), 7.4, G, 3, turns(G, 2, True), dial((0, 1.5, G, 3)))
    m.part('turret', 'foot', (0, 12.6, 0))
    m.round('y', 12.6, 14.6, (0, 0), 6.8, W, 5, banded(W, (.5,)), caps=dial((0, .7, G, 2), (.7, 1.5, W, 6)))
    for s in (1, -1):
        b = lambda x0, *a, **k: m.bar(min(x0 * s, a[2] * s), a[0], a[1], max(x0 * s, a[2] * s), *a[3:], **k)
        b(6, 14, -6.5, 9.4, 20, 5, milled(W, 5, 1, bolts=False)); b(6, 20, -4.6, 9.4, 27, 3.6, milled(W, 5, 1, bolts=False))
        b(6.4, 13, 4, 9, 23.5, 7, milled(W, 6, 0, bolts=False), spin=('x', -22.5, (0, 14, 5)))
        b(7, 14.5, -9, 9, 18.5, -6.5, louvre(G, 4, (G, 0), 3))
        m.round('x', *sorted((9.4 * s, 10.8 * s)), (23.4, -.5), 3.6, W, 5, caps=HUB)
    m.part('gun', 'turret', (0, 23.4, -.5))
    Y = 23.4
    m.round('x', -6, 6, (Y, -.5), 2.8, G, 4)
    # breech: roof and floor, between them four drums that hold the shot; behind them the cooler
    m.bar(-5.4, Y + 4, -14, 5.4, Y + 6.6, 5, milled(W, 6, 1, bolts=False)).bar(-3.6, Y + 6.6, -11, 3.6, Y + 7.8, 1, louvre(W, 5, (G, 0), 4), top=louvre(W, 5, (G, 0), 4)).bar(-5.4, Y - 6, -14, 5.4, Y - 3.6, 5, milled(W, 4, 1, bolts=False)).bar(-3.6, Y - 3.6, -14, 3.6, Y + 4, 5, flat(G, 1))
    for i in range(2): m.round('x', -5.2, 5.2, (Y + .2, -10.4 + i * 6.1), 2.9, K, 5, turns(K, 2, True), dial((0, .22, E, 7), (.22, .36, G, 0), (.36, .78, K, 6), (.78, 1.5, W, 5)))
    m.both(3.6, Y - 3.6, 2, 5.4, Y + 4, 5, milled(W, 5, 0, bolts=False))
    m.bar(-4.8, Y - 5, -16.4, 4.8, Y + 5.6, -14, louvre(G, 4, (G, 0), 3)).round('z', -18, -16.4, (0, Y), 3, W, 5, caps=HUB)
    m.part('barrel', 'gun', (0, Y, 5))
    for top in (1, -1):
        y = lambda a, b: sorted((Y + a * top, Y + b * top))
        a, b = y(1.5, 4.8); m.bar(-2.8, a, 3, 2.8, b, 43, milled(W, 6, 0, bolts=False) if top > 0 else milled(E, 4, 0, bolts=False))
        a, b = y(.8, 1.5); m.bar(-2.2, a, 3, 2.2, b, 46.4, sheet(K, 6, .1, .2))
        # the jacket: over the thick end only, with the slot open at the side
        a, b = y(1.9, 6.4); m.bar(-4.6, a, 5, 4.6, b, 21, milled(W, 6, 1, bolts=False) if top > 0 else milled(E, 4, 1, bolts=False))
        a, b = y(4.8, 6); m.bar(-2, a, 21, 2, b, 34, sheet(E, 5))
    for i, z in enumerate((9, 15)): m.both(4.6, Y - 5, z, 5.6, Y + 5, z + 3, cast(4, 1))
    for i, z in enumerate((23.5, 29.5, 35.5)):
        w, h = 4.4 - i * .2, 6.6 - i * .3
        m.both(2.8, Y - h, z, w, Y + h, z + 3, cast(4, 1)).bar(-w, Y + h - 1.6, z, w, Y + h, z + 3, sheet(G, 5)).bar(-w, Y - h, z, w, Y - h + 1.6, z + 3, sheet(G, 3))
        m.round('x', w, w + .8, (Y, z + 1.5), 1.5, K, 5, caps=dial((0, .4, E, 7), (.4, 1.5, K, 6))).round('x', -w - .8, -w, (Y, z + 1.5), 1.5, K, 5, caps=dial((0, .4, E, 7), (.4, 1.5, K, 6)))
    # past the last clamp the rails are free: two prongs
    for top in (1, -1):
        y = lambda a, b: sorted((Y + a * top, Y + b * top))
        a, b = y(1.5, 6.2); m.bar(-3.6, a, 42.5, 3.6, b, 51, milled(W, 6, 1, bolts=False) if top > 0 else milled(E, 4, 1, bolts=False))
        a, b = y(1.5, 4.6); m.bar(-2.6, a, 51, 2.6, b, 57, milled(W, 6, 0, bolts=False) if top > 0 else milled(E, 4, 0, bolts=False))
        a, b = y(.8, 1.5); m.bar(-2.1, a, 46.4, 2.1, b, 57.4, sheet(K, 6, .1, .2))
        a, b = y(1.5, 3.2); m.bar(-1.8, a, 57, 1.8, b, 60, sheet(E, 6))
    m.part('arc', 'barrel').bar(-.5, Y - .5, 5, .5, Y + .5, 57, flat('ion', 6), mat='ion')
    return m


ALL = {f.__name__: f for f in (hull, hull1, roof, service, louvres, plinth, cornice, post, deck, grating, window, girder, bench, arm, gun)}

if __name__ == '__main__':
    import time
    os.makedirs(kit.OUT, exist_ok=True)
    for n in sys.argv[1:] or ALL:
        t = time.time(); m = ALL[n](); r = build(m, 5.0); print('%-10s %5.1f s  %d quads, %d colours' % (n, time.time() - t, r['quads'], r['colours']))
