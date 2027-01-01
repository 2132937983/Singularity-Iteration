"""What is worn without a suit: bronze plates over leather, a coat against radiation, what hangs on the back, what sits on the head.
It hangs on the same bones as the suits, so it bends where the body does, and nothing of it is thicker than it has to be: one pixel of bronze, a seam that is shut, a strap that carries."""
import os, sys
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'arms'))
from hard import *
from block import cube
from _pal import ring

A, D, T, F, C, B, O, S, Z, H, R, L = 'plate', 'dark', 'titan', 'steel', 'copper', 'bright', 'orange', 'silver', 'bronze', 'hide', 'rubber', 'lapis'
FACET = ['454', '354', '345', '234', '233', '323', '232', '122']
LONG = ['3454', '4543', '3544', '3454', '2345', '3234', '2323', '3232', '2332', '2223', '1232', '1221']
FLIPPED = lambda q: q + flip(q)


def bronze():
    """Cast, so every plate is one piece; soft, so it has a rib where it must not bend. Two halves close over the chest, and everything that moves hangs on leather."""
    a = Asset('suit_bronze', 1, '青铜甲')
    h = a.part('helm', 'head', level=1, pivot=(0, 28, 0))
    h.add(cube(-4.75, 28.5, -4.75, 4.75, 33, 4.75, Z, base=3), cube(-4.5, 27, 4, 4.5, 28.5, 5, Z, base=4), cube(-4.75, 23.5, -5, 4.75, 28.5, -3.5, Z, base=3), cube(-.75, 24.5, 4.75, .75, 29.5, 5.5, Z, base=4), cube(-.5, 33, -5.5, .5, 34.75, 4, Z, base=4))
    c = a.part('cheek_l', 'head', 'helm', level=2, pivot=(4.5, 28.5, 1))
    c.add(cube(4, 23.25, -1.5, 5, 28.5, 4.75, Z, base=3), cube(2.75, 23.25, 4.25, 4, 26.5, 5.25, Z, base=3))
    f = a.part('front', 'chest', level=1, pivot=(0, 18, 2.5))
    f.add(cube(-4.5, 12.25, 1.75, 4.5, 24.25, 2.75, Z, base=3), FLIPPED(cube(.25, 18.75, 2.75, 4.25, 23.25, 3.75, Z, base=4)), cube(-.5, 12.75, 2.75, .5, 18.5, 3.25, Z, base=2), FLIPPED(cube(1, 13.25, 2.75, 3.75, 15.25, 3.125, Z, base=3) + cube(1, 15.75, 2.75, 3.75, 17.75, 3.125, Z, base=3)))
    k = a.part('rear', 'chest', level=1, pivot=(0, 18, -2.5))
    k.add(cube(-4.5, 12.25, -2.75, 4.5, 24.25, -1.75, Z, base=3), cube(-.75, 13, -3.5, .75, 23, -2.75, Z, base=2), FLIPPED(cube(4, 13.5, -1.75, 4.5, 14.75, 1.75, H) + cube(4, 16.5, -1.75, 4.5, 17.75, 1.75, H)))
    p = a.part('pauldron_l', 'upperarm_l', level=1, pivot=(6, 23, 0))
    p.add(cube(3.75, 22, -2.75, 8.75, 25, 2.75, Z, base=3), cube(8.75, 21.5, -1.5, 9.5, 24, 1.5, Z, base=4))
    q = a.part('lame_l', 'upperarm_l', 'pauldron_l', level=2, pivot=(6, 22, 0))
    q.add(cube(4.25, 20, -2.5, 8.5, 22, 2.5, Z, base=2), cube(4, 18.75, -2.25, 8.25, 20, 2.25, H))
    g = a.part('bracer_l', 'forearm_l', level=1, pivot=(6, 15, 0))
    g.add(cube(3.75, 13, -2.25, 8.25, 17, 2.25, Z, base=3), cube(8.25, 13.5, -1, 9, 16.5, 1, Z, base=4), cube(3.875, 17, -2.125, 8.125, 17.75, 2.125, H))
    b = a.part('belt', 'pelvis', level=1, pivot=(0, 12, 0))
    b.add(cube(-4.5, 10.75, -2.5, 4.5, 12.75, 2.5, H, base=3), cube(-1.25, 10.5, 2.5, 1.25, 13, 3.125, Z, base=4))
    for i, x in enumerate((-4.25, -2, .5, 2.75)):                                   # leather strips, each with its own end
        b.add(cube(x, 8 if i in (1, 2) else 8.75, 2.25, x + 1.5, 10.75, 3, H, base=2 + i % 2), cube(x, 8.5, -3, x + 1.5, 10.75, -2.25, H, base=2 + i % 2))
    t = a.part('cuisse_l', 'thigh_l', level=1, pivot=(2, 9, 0))
    t.add(cube(.375, 6.5, 1.75, 4.25, 10.5, 2.625, Z, base=3), cube(4, 6.5, -1.75, 4.75, 11, 1.75, Z, base=3))
    n = a.part('knee_l', 'shin_l', level=1, pivot=(2, 6, 2))
    n.add(cube(.25, 4.75, 1.875, 4, 7.5, 3.125, Z, base=4))
    s = a.part('greave_l', 'shin_l', level=1, pivot=(2, 3, 0))
    s.add(cube(.125, 1.5, 1.75, 4.125, 5.25, 2.625, Z, base=3), cube(4, 1.5, -2, 4.625, 5, 1.75, Z, base=3), cube(.125, 2.5, -2.5, 4.125, 3.75, -1.875, H))
    o = a.part('sabaton_l', 'foot_l', level=1, pivot=(2, 1, 0))
    o.add(cube(0, 0, -2.5, 4.375, 1.5, 2.5, Z, base=2), cube(.25, 0, 2.5, 4, 1.25, 4, Z, base=3))
    return a.mirror()


def hazmat():
    """One skin from head to foot, and where it has to open it is clamped. The air comes in through one can, in front of the mouth. It is wide, because nothing may pull."""
    a = Asset('suit_hazmat', 1, '防化服')
    h = a.part('hood', 'head', level=1, pivot=(0, 28, 0))
    h.add(cube(-5, 23.75, -5, 5, 33.25, 4.5, R, base=3), cube(-4.75, 25.75, 4.5, 4.75, 32.5, 5.25, D, base=3), cube(-4, 26.5, 5.25, 4, 31.75, 5.5, 'glass', base=3), cube(-5.25, 23, -5.25, 5.25, 24, 5, D, base=3))
    m = a.part('filter', 'head', 'hood', level=2, pivot=(0, 25, 5))
    m.add(cube(-1.5, 23.25, 5, 1.5, 25.75, 6.5, D, base=3), cube(-2, 22.75, 6.5, 2, 26.25, 8.5, F, base=3), cube(-1.25, 23.5, 8.5, 1.25, 25.5, 8.75, D, base=2))
    c = a.part('coat', 'chest', level=1, pivot=(0, 18, 0))
    c.add(cube(-4.875, 12, -2.875, 4.875, 24.25, 2.875, R, base=3), cube(-.75, 12.25, 2.875, .75, 23, 3.5, D, base=3), cube(1.5, 18, 2.875, 4, 21, 3.5, R, base=2))
    u = a.part('sleeve_l', 'upperarm_l', level=1, pivot=(6, 21, 0))
    u.add(cube(3.75, 17.75, -2.625, 8.75, 24.625, 2.625, R, base=3))
    f = a.part('cuff_l', 'forearm_l', level=1, pivot=(6, 15, 0))
    f.add(cube(3.625, 13.5, -2.5, 8.5, 18.5, 2.5, R, base=3), cube(3.375, 13.25, -2.75, 8.75, 14.5, 2.75, D, base=3))
    g = a.part('glove_l', 'hand_l', level=1, pivot=(6, 12.75, 0))
    g.add(cube(3.75, 11.5, -2.25, 8.25, 13.25, 2.25, D, base=2))
    p = a.part('seat', 'pelvis', level=1, pivot=(0, 12, 0))
    p.add(cube(-4.75, 10, -2.75, 4.75, 12.5, 2.75, R, base=3), cube(-5, 11.5, -3, 5, 12.75, 3, D, base=3), cube(-1, 11.25, 3, 1, 13, 3.5, F, base=3))
    t = a.part('leg_l', 'thigh_l', level=1, pivot=(2, 9, 0))
    t.add(cube(.02, 5.75, -2.5, 4.625, 11, 2.5, R, base=3))
    k = a.part('knee_l', 'shin_l', level=1, pivot=(2, 6, 0))
    k.add(cube(.04, 4.25, -2.375, 4.5, 7, 2.375, R, base=3), cube(.5, 4.75, 2.375, 4, 7.25, 3, D, base=3))
    s = a.part('boot_l', 'shin_l', level=1, pivot=(2, 3, 0))
    s.add(cube(.01, 1.25, -2.75, 4.75, 4.5, 2.75, D, base=3), cube(-.01 + .02, 3.75, -3, 5, 4.75, 3, D, base=4))
    o = a.part('foot_l', 'foot_l', level=1, pivot=(2, 1, 0))
    o.add(cube(.03, 0, -2.75, 4.75, 1.75, 3.25, D, base=3), cube(.05, 0, 3.25, 4.5, 1.25, 4.5, D, base=2))
    return a.mirror()


def harness(name, title, wide=3.5, lo=13):
    """Two straps over the shoulders, one round the waist, a plate on the back. What it carries hangs on the plate."""
    a = Asset(name, 1, title)
    k = a.part('frame', 'chest', level=1, pivot=(0, 18, -2))
    k.add(cube(-wide, lo, -3.25, wide, 24, -2, T, base=3))
    k.add(FLIPPED(cube(1.75, 23.875, -3, 3.25, 24.625, 2.625, D, base=3) + cube(1.75, 15.25, 2, 3.25, 23.875, 2.625, D, base=3) + cube(4, 13.75, -2.75, 4.625, 15.125, 2, D, base=3)))
    k.add(cube(-4.625, 13.75, 2, 4.625, 15.125, 2.5, D, base=3), cube(-1, 13.5, 2.5, 1, 15.375, 3, F, base=4))
    return a, k


def battery():
    """Two cells in a row: the bar between them is what makes the voltage."""
    a, k = harness('pack_battery', '充电背包')
    for s in (1, -1):
        c = a.part('cell_' + 'lr'[s < 0], 'chest', 'frame', level=2, pivot=(2.5 * s, 18, -4.5))
        q = cube(.375, 13.5, -6.75, 4.5, 23, -3.25, 'haft', base=3) + cube(.125, 12.75, -7, 4.75, 14.25, -3.25, D, base=3) + cube(.125, 22, -7, 4.75, 23.5, -3.25, D, base=3) + cube(1.5, 23.5, -5.75, 3.25, 24.5, -4.25, C, base=3) + cube(1.25, 15.5, -7.125, 3.5, 20.75, -6.75, D, base=2)
        c.add(q if s > 0 else flip(q))
    k.add(cube(-3, 24.5, -5.5, 3, 25.125, -4.5, C, base=4))
    return a


def battery_x():
    """Four, and they get warm: ribs on the outside, the bars go to and fro."""
    a, k = harness('pack_battery_x', '高级充电背包', 4, 12)
    for s in (1, -1):
        for j, (y0, y1) in enumerate(((11.75, 17.75), (18.25, 24.25))):
            c = a.part('cell%d_%s' % (j, 'lr'[s < 0]), 'chest', 'frame', level=2, pivot=(2.75 * s, (y0 + y1) / 2, -5))
            q = cube(.5, y0, -7.75, 5, y1, -3.25, O, base=3) + cube(.25, y0 - .125, -8, 1.5, y1 + .125, -3.25, D, base=3) + cube(5, y0 + .75, -7.25, 5.75, y1 - .75, -6.5, A, base=3) + cube(5, y0 + .75, -5.75, 5.75, y1 - .75, -5, A, base=3) + cube(5, y0 + .75, -4.25, 5.75, y1 - .75, -3.5, A, base=3) + cube(2.25, y0 + 1, -8, 4.5, y1 - 1, -7.75, D, base=2)
            c.add(q if s > 0 else flip(q))
    k.add(cube(-2.75, 24.25, -6, 2.75, 25, -4.75, C, base=4), FLIPPED(cube(2.25, 17.5, -8.5, 3.5, 18.5, -7.5, C, base=4)))
    return a


def crystal():
    """Charge in a lattice: nothing moves, so nothing is around it but what holds it at both ends."""
    a, k = harness('pack_crystal', '能量背包')
    for s in (1, -1):
        c = a.part('crystal_' + 'lr'[s < 0], 'chest', 'frame', level=2, pivot=(2.75 * s, 18, -5))
        q = rot(cube(1.25, 14.25, -6.5, 4.25, 22.25, -3.5, 'ruby', front=FACET, back=FACET, left=FACET, right=FACET), 'y', 45, (2.75, 18, -5)) + cube(.5, 12.25, -7.25, 5, 14.5, -3.25, S, base=3) + cube(.5, 21.75, -7.25, 5, 24, -3.25, S, base=3) + cube(1.75, 24, -6, 3.75, 24.75, -4, C, base=3) + cube(4.5, 14.5, -4.25, 5.25, 21.75, -3.25, S, base=3)
        c.add(q if s > 0 else flip(q))
    k.add(cube(-.5, 13, -5.5, .5, 23.5, -3.25, D, base=3))
    return a


def lapotron():
    """One crystal as long as the back is, so dense that it needs a coil to get the charge in and out."""
    a, k = harness('pack_lapotron', '蓝波顿背包', 4, 12)
    c = a.part('crystal', 'chest', 'frame', level=2, pivot=(0, 18, -6.5))
    c.add(rot(cube(-2, 12.5, -8.5, 2, 24.5, -4.5, L, front=LONG, back=LONG, left=LONG, right=LONG), 'y', 45, (0, 18, -6.5)), cube(-1.25, 24.5, -7.75, 1.25, 26.25, -5.25, L), cube(-1.25, 10.5, -7.75, 1.25, 12.5, -5.25, L))
    for j, y in enumerate((13.5, 17.25, 21)):
        g = a.part('coil%d' % j, 'chest', 'frame', level=2, pivot=(0, y + 1, -6.5))
        g.add(cube(-4, y, -10.25, 4, y + 2, -9, 'gold', base=3), FLIPPED(cube(3.25, y, -9, 4.5, y + 2, -3.375, 'gold', base=3)), FLIPPED(cube(4.5, y + .25, -8.5, 5, y + 1.75, -5, D, base=3)))
    k.add(FLIPPED(cube(3.5, 11.5, -5, 5, 25, -3.25, S, base=3)))
    return a


def charge(a, y0, y1, z, w):
    """How much is left, as a column that gets shorter: seen by whoever flies behind."""
    c = a.part('charge', 'chest', 'frame', level=2, pivot=(0, y0, z))
    c.add(cube(-w, y0, z - .25, w, y1, z, 'green'))
    c.drive('ENERGY', 'grow', (0, 1, 0), -1, 1, 0, 'line')


def duct(a, x, y0, y1, r, parent='frame', name='duct_l', tilt=45, z=-6, lift=None):
    """Air in at the top, air out at the bottom, a fan between: it pushes straight up, and leans when its wearer does."""
    p = a.part(name, 'chest', parent, level=2, pivot=(x, (y0 + y1) / 2, z))
    w = 1
    for lo, hi, g, m in ((y0, y1, 0, S), (y1 - .25, y1 + 1.25, .5, D), (y0 - 1.5, y0 + .25, .375, D)):
        p.add(cube(x - r - g, lo, z - r - g, x + r + g, hi, z - r - g + w, m, base=3), cube(x - r - g, lo, z + r + g - w, x + r + g, hi, z + r + g, m, base=3), cube(x - r - g, lo, z - r - g + w, x - r - g + w, hi, z + r + g - w, m, base=3), cube(x + r + g - w, lo, z - r - g + w, x + r + g, hi, z + r + g - w, m, base=3))
    p.add(cube(x - .75, y0 - .5, z - .75, x + .75, y1 + .25, z + .75, T, base=3), cube(x - r + w, y0 + .5, z - .25, x + r - w, y0 + 1.25, z + .25, T, base=3))
    p.drive('FLIGHT', 'turn', (1, 0, 0), tilt, 0, 1, 'glide')
    f = a.part(name.replace('duct', 'fan'), 'chest', name, level=2, pivot=(x, y1, z), kind='bit')
    f.add(*[rot(cube(x - .5, y1 - .75, z + .5, x + .5, y1 - .375, z + r - w + .125, B, base=3), 'y', 45 * i, (x, y1, z)) for i in range(8)])
    f.drive('SPIN', 'turn', (0, 1, 0), 360, 0, 1, 'line')
    a.jets(**{name.replace('duct', 'jet')[:-2]: (name[:-2], (x, y0 - 1.5, z))})
    return p


def jet():
    """Two fans. The battery sits between them, where the weight is."""
    a, k = harness('pack_jet', '电力喷气背包', 3)
    k.add(cube(-1.75, 12.5, -6, 1.75, 22.5, -3.25, D, base=3), cube(-1.25, 22.5, -5.25, 1.25, 23.5, -3.25, C, base=3), cube(-5, 18, -3.75, 5, 20, -2.75, T, base=2))
    charge(a, 13.75, 21.25, -6, .75)
    duct(a, 4.75, 14, 21, 2.5)
    return a.mirror()


def jet_x():
    """Four. The outer pair lies against the inner one until it is asked for more than that can give."""
    a, k = harness('pack_jet_x', '进阶电力超频喷气背包', 4, 12)
    k.add(cube(-2, 11.5, -6.5, 2, 24, -3.25, D, base=3), cube(-1.5, 24, -5.75, 1.5, 25, -3.25, C, base=3), cube(-6, 19, -3.875, 6, 21.5, -2.625, T, base=2), FLIPPED(cube(2, 13.5, -5, 2.625, 22, -3.25, C, base=3)))
    charge(a, 12.75, 22.75, -6.5, .75)
    duct(a, 5.25, 14.5, 23.5, 2.75)
    b = a.part('boom_l', 'chest', 'frame', level=2, pivot=(4, 20, -3.25))
    b.add(cube(4, 15.5, -3.75, 9.5, 17, -2.5, T, base=3), cube(6.5, 15.25, -4, 8, 17.25, -2.25, C, base=3))
    b.drive('POWER', 'turn', (0, 0, 1), 22.5, 0, 1, 'glide')
    duct(a, 10.25, 12, 17.5, 2, 'boom_l', 'duct2_l', 67.5, -5.25)
    return a.mirror()




def strap(a, y0=27.5, y1=29.5):
    b = a.part('strap', 'head', level=1, pivot=(0, 28, 0))
    b.add(cube(-4.5, y0, -4.5, 4.5, y1, 4.25, D, base=3))
    return b


def goggles():
    """A tube in front of each eye makes more light of what there is; the cell sits behind, so that the head does not hang."""
    a = Asset('gear_goggles', 1, '夜视镜')
    b = strap(a)
    b.add(cube(-2, 26.75, -6.25, 2, 30.25, -4.5, A, base=3), cube(-1.25, 30.25, -5.875, 1.25, 30.75, -4.75, D, base=3))
    f = a.part('tubes', 'head', 'strap', level=2, pivot=(0, 30, 4.25))
    f.add(cube(-4, 26.5, 4.25, 4, 30.5, 5.5, D, base=3), cube(-1, 30, 4, 1, 31.75, 6.25, T, base=3))
    f.add(FLIPPED(cube(.5, 26.75, 5.5, 3.5, 30, 8, A, base=3) + cube(.25, 26.5, 7.5, 3.75, 30.25, 8.5, D, base=3) + cube(1, 27.25, 8.5, 3, 29.5, 8.75, 'green')))
    return a


def mask():
    """One pane, so that both eyes see the same; a valve for the breath, and a small bottle on each side."""
    a = Asset('gear_mask', 1, '潜水面具')
    b = strap(a, 27.75, 29.25)
    f = a.part('pane', 'head', 'strap', level=2, pivot=(0, 28, 4.25))
    f.add(cube(-4.5, 26, 4.25, 4.5, 31, 5.25, D, base=3), cube(-3.75, 26.75, 5.25, 3.75, 30.25, 5.75, 'glass', base=4), cube(-1, 25, 4.375, 1, 27.5, 6.25, D, base=4))
    v = a.part('valve', 'head', 'pane', level=2, pivot=(0, 24.5, 5))
    v.add(cube(-1.75, 23.25, 4.25, 1.75, 25.5, 6.75, T, base=3), cube(-1, 23.75, 6.75, 1, 25, 7.5, O, base=3), FLIPPED(cube(1.75, 23.75, 4.5, 4, 25, 5.75, D, base=3) + cube(4, 22.75, -1, 6, 26.5, 5.5, O, base=3) + cube(4.375, 23.125, 5.5, 5.625, 26.125, 6.25, B, base=3) + cube(4.25, 23, -1.75, 5.75, 26.25, -1, D, base=3)))
    return a


def earmuffs():
    """Foam stops the high notes, mass the low ones. So the cups are thick, and the band presses."""
    a = Asset('gear_earmuffs', 1, '隔音耳罩')
    b = a.part('band', 'head', level=1, pivot=(0, 32, 0))
    b.add(cube(-5, 32.25, -1, 5, 33.25, 1, D, base=3), cube(-3, 33.25, -1.25, 3, 33.75, 1.25, A, base=3), FLIPPED(cube(4.25, 30, -.75, 5.25, 32.25, .75, D, base=3)))
    c = a.part('cup_l', 'head', 'band', level=2, pivot=(5, 28, 0))
    c.add(cube(4.125, 25.5, -2.25, 5, 30.25, 2.25, D, base=2), cube(5, 25.25, -2.5, 6.75, 30.5, 2.5, O, base=3), cube(6.75, 26.25, -1.5, 7.25, 29.5, 1.5, A, base=3))
    return a.mirror()


def make():
    return [bronze(), hazmat(), battery(), battery_x(), crystal(), lapotron(), jet(), jet_x(), goggles(), mask(), earmuffs()]
