"""
白弧: a white aircraft that is worn. Large clean plates that all run backwards, a dark body in the gaps, one line of cyan where it flies from.
Three directions were built: a interceptor (chosen), b herald (crest and mantle), c hull (a pressure vessel).
"""
from hard import *
from block import cube
from _body import lining

W, C, N, L = 'silver', 'cool', 'navy', 'cyan'


def make(v='a'):
    a = Asset('suit_quantum' + ('' if v == 'a' else '_' + v), 1, '白弧')
    lining(a, N)
    {'a': helm_a, 'b': helm_b, 'c': helm_c}[v](a)
    chest(a, v)
    {'a': arms_a, 'b': arms_b, 'c': arms_c}[v](a)
    {'a': back_a, 'b': back_b, 'c': back_c}[v](a)
    leg(a, v)
    return a.mirror().jets(jet=('engine', (3.25, 14.75, -5.1)), sole=('vane', (2, 1.75, -3)))


def helm_a(a):
    h = a.part('helm', 'head', level=1, pivot=(0, 28, -4))
    h.add(cube(-4.5, 24, -4.5, 4.5, 33, 4.25, W, base=3, front=['.........'] * 3 + ['nnnnnnnnn'] * 3 + ['...nnn...'] * 3))
    h.add(cube(-3.5, 25, -5.75, 3.5, 32.5, -4.5, W, base=3))
    f = a.part('visor', 'head', 'helm', level=2, pivot=(0, 28, 4), kind='face')     # the light is a wing seen from ahead, with a keel under it
    f.add(cube(-.5, 24.5, 4.25, .5, 28, 4.75, L), cube(-4.5, 28, 4.25, 4.5, 29, 4.75, L))
    k = cube(1, 23.25, 4, 3.5, 27, 6, W, base=3) + cube(3.5, 23.75, 1, 5.25, 27, 5.25, W, base=3)
    f.add(k, flip(k))
    p = a.part('prow', 'head', 'helm', level=2, pivot=(0, 33, 2))
    p.add(cube(-1, 30, 4.25, 1, 34.5, 7, W, base=3), cube(-1, 33, -6, 1, 35, 4.25, C, base=3), cube(-.5, 34.5, -10, .5, 36.5, -3, W, base=3))
    q = cube(1, 30, 3.5, 5, 33.5, 5.75, W, base=3)
    p.add(q, flip(q))
    e = a.part('fin_l', 'head', 'helm', level=2, pivot=(5, 29, 0))
    e.add(cube(4.5, 25.5, -2, 5.5, 31, 3, C, base=3), cube(5.25, 27.5, .5, 6, 28.5, 3.25, L))
    e.add(rot(cube(5, 28.5, -12, 6, 31.5, 0, W, base=3) + cube(5, 26.5, -8, 6, 28.5, 0, C, base=3), 'x', 22.5, (5, 29, 0)))


def helm_b(a):
    h = a.part('helm', 'head', level=1, pivot=(0, 28, -4))
    h.add(cube(-4.5, 24, -4.5, 4.5, 33, 4.25, W, base=3, front=['.........'] * 3 + ['nnnnnnnnn'] * 2 + ['.nn.n.nn.'] * 4), cube(-4.25, 28, 4.25, 4.25, 29, 4.75, L))
    h.add(cube(-1.5, 29.5, 4.25, 1.5, 38, 6, W, base=3), cube(-1, 33, -6, 1, 40, 4.25, C, base=3), cube(-1, 36, -9, 1, 39, -6, W, base=3))
    e = a.part('fin_l', 'head', 'helm', level=2, pivot=(5, 29, 0))
    e.add(cube(4.5, 24, -2, 5.75, 35, 2, W, base=3))


def helm_c(a):
    h = a.part('helm', 'head', level=1, pivot=(0, 28, -4))
    h.add(cube(-5, 23.5, -5, 5, 33, 4, W, base=3), cube(-4, 25, 4, 4, 32, 5.5, N, base=3), cube(-5, 33, -3.5, 5, 34, 2, C, base=3), cube(-3, 26, 5.5, 3, 27, 6, L))
    e = a.part('fin_l', 'head', 'helm', level=2, pivot=(5, 29, 0))
    e.add(cube(5, 26, -3, 7, 31, 2, C, base=3))


def chest(a, v):
    k = a.part('keel', 'chest', level=1, pivot=(0, 20, 2))
    k.add(cube(-4.25, 17, -2.25, 4.25, 24.25, 2.25, N, base=3))
    k.add(cube(-1.25, 16, 2.25, 1.25, 24.5, 4.5, C, base=3), cube(-.75, 15, 4.5, .75, 24, 5.75, W, base=3), cube(-.5, 17.5, 5.75, .5, 22.5, 6.25, L))
    p = a.part('pec_l', 'chest', 'keel', level=2, pivot=(5, 20, 2))
    p.add(cube(1.25, 20, 2.25, 5.5, 24.75, 4.75, W, base=3), cube(1.25, 17.5, 2.25, 4.5, 20, 3.75, W, base=2), cube(2.25, 20.5, 4.75, 5, 21.5, 5, N, plain=True))
    p.drive('POWER', 'move', (1, 0, .6), 1.25)
    c = a.part('collar_l', 'chest', 'keel', level=2, pivot=(3, 25, 0))
    c.add(cube(2, 24.25, -3.5, 5.25, 26, 3, C, base=3))
    b = a.part('belly', 'chest', level=2, pivot=(0, 15, 2), kind='belly')
    b.add(cube(-2, 14.5, 2, 2, 15.5, 3, C, base=3), cube(-1.75, 13, 2, 1.75, 14, 3, C, base=3))
    w = a.part('belt', 'pelvis', level=1, pivot=(0, 12, 0))
    w.add(cube(-4.5, 11, -2.5, 4.5, 13, 2.5, N, base=3), cube(-1.5, 9.5, 2.5, 1.5, 13, 4, W, base=3), cube(-1, 7.5, 2.25, 1, 9.5, 3.25, C, base=3), cube(-2, 10.5, -4, 2, 13, -2.5, C, base=3))
    s = a.part('tasset_l', 'hip_l', level=2, pivot=(4.5, 12.5, 0))                  # the skirts sweep back
    s.add(rot(cube(4.5, 9, -4, 5.5, 13, 1.5, W, base=3) + cube(4.75, 7.5, -5.5, 5.25, 11, -2, C, base=3), 'z', 22.5, (4.5, 12.5, 0)))


def gauntlet(a, blade=True):
    f = a.part('gauntlet_l', 'forearm_l', level=1, pivot=(6, 15, 0))
    f.add(cube(3.5, 12.5, -2.75, 8.5, 18, 2.75, W, base=3), cube(4.5, 12.25, 2.75, 7.5, 17.5, 3.75, C, base=3))
    b = a.part('blade_l', 'forearm_l', 'gauntlet_l', level=2, pivot=(9, 15, 0))
    b.add(cube(8.5, 11.75, -1.5, 9.75, 18, 2, W, base=3), cube(8.5, 14, 2, 9, 17, 2.5, L))
    if blade:
        b.add(cube(8.75, 14, -4.5, 9.5, 20, -1.5, W, base=3), cube(8.75, 17, -6.5, 9.5, 22.5, -4.5, C, base=3))


def arms_a(a):
    s = a.part('shoulder_l', 'shoulder_l', level=1, pivot=(5, 23, 0))               # a wing root: it falls outwards and runs back
    s.add(cube(4.25, 21.5, -3, 8.5, 24.5, 3, N, base=3))
    u = a.part('pauldron_l', 'shoulder_l', 'shoulder_l', level=2, pivot=(4, 26, 0))
    u.add(rot(cube(4, 24.5, -5, 12, 27, 3.5, W, base=3) + cube(6, 27, -6.5, 12, 28, 1, C, base=3) + cube(5, 24, 2.5, 12, 24.5, 3.5, L), 'z', -22.5, (4, 27, 0)))
    u.drive('POWER', 'move', (1, .6, 0), 1.75)                                      # under power the plates stand off the body, and nothing holds them
    g = a.part('guard_l', 'upperarm_l', level=1, pivot=(9, 20, 0))
    g.add(cube(8, 16.5, -2.5, 9, 21.5, 2, C, base=3))
    gauntlet(a)


def arms_b(a):
    s = a.part('shoulder_l', 'shoulder_l', level=1, pivot=(5, 23, 0))
    for i in range(3):
        s.add(cube(4.25, 24 - i * 2.5, -3.5 + i * .25, 10.5 - i * .5, 26 - i * 2.5, 3.5 - i * .25, W if i != 1 else C, base=3))
    s.add(cube(4.5, 20.5, -2.5, 9, 24, 2.5, N))
    gauntlet(a, False)


def arms_c(a):
    s = a.part('shoulder_l', 'shoulder_l', level=1, pivot=(5, 23, 0))
    s.add(cube(4.25, 19.5, -3.75, 10.5, 26, 3.75, W, base=3), cube(10.5, 21, -2.5, 11.5, 25, 2.5, C, base=3))
    gauntlet(a, False)


def back_a(a):
    """Two engines on a dark spine; on each a fan of three blades. Folded they hang down the back; spread they are the white arc."""
    k = a.part('spine', 'chest', level=1, pivot=(0, 20, -3))
    k.add(cube(-1, 14, -4, 1, 25, -2.25, C, base=2), cube(-4, 15, -3.25, 4, 24, -2.25, N, base=3))
    e = a.part('engine_l', 'chest', 'spine', level=2, pivot=(3, 22, -4))
    e.add(cube(1.5, 17, -7, 5, 25, -3.25, W, base=3), cube(2, 25, -6.5, 4.5, 26.5, -3.75, N, base=3), cube(2, 15, -6.5, 4.5, 17, -3.75, C, base=2), cube(2.5, 14.75, -6, 4, 15, -4.25, L))
    e.drive('FLIGHT', 'turn', (1, 0, 0), 22.5)
    for i, (l, m, t) in enumerate(((20, W, 123.75), (16, W, 90), (12, C, 56.25))):
        b = a.part('feather%d_l' % (i + 1), 'chest', 'engine_l', level=2, pivot=(4.5, 23.5 - i * .5, -7.25 - i * 1.25))
        z = -7.9 - i * 1.25
        b.add(cube(3, 24 - l, z, 6.25 - i * .25, 24.5 - i * .5, z + 1, m, base=3), cube(4, 22 - l, z, 5.75, 24 - l, z + 1, C if m == W else W, base=3))
        if i == 0:
            b.add(cube(6.25, 26 - l, z + .25, 6.5, 21, z + .75, L))
        b.drive('FLIGHT', 'turn', (0, 0, 1), t, 0, 1)
        b.drive('POWER', 'turn', (0, 0, 1), (30, 18, 6)[i])
        b.drive('SHUT', 'turn', (0, 0, 1), t * .8, 0, 1)


def back_b(a):
    k = a.part('mantle', 'chest', level=1, pivot=(0, 24, -3))
    k.add(rot(cube(-5.5, 4, -5, 5.5, 25, -4, W, base=3) + cube(-1, 6, -5.5, 1, 24, -5, C, base=3), 'x', 22.5, (0, 25, -3)))


def back_c(a):
    k = a.part('pack', 'chest', level=1, pivot=(0, 20, -3))
    k.add(cube(-5, 13, -8, 5, 26, -2.25, W, base=3), cube(-3, 15, -9, 3, 24, -8, C, base=3), cube(-4, 26, -7, 4, 27, -3, N, base=3))


def leg(a, v):
    t = a.part('cuisse_l', 'thigh_l', level=1, pivot=(2, 10, 0))
    t.add(cube(1, 7.5, 2, 4.25, 11.5, 3.25, W, base=3), cube(4, 7.5, -1.5, 4.75, 11, 2, C, base=3))
    k = a.part('knee_l', 'shin_l', level=2, pivot=(2, 6, 2))
    k.add(cube(.75, 5.75, 2, 3.25, 8, 3.75, C, base=3), cube(1.25, 5.25, 3.75, 2.75, 9, 4.5, W, base=3))
    g = a.part('greave_l', 'shin_l', level=1, pivot=(2, 4, 0))                         # one plate from the knee down, a step wider at the ground, as the mouth of a nozzle
    g.add(cube(0, 1.5, -2.5, 4.25, 5.5, 2.5, N, base=3), cube(.25, 1, 2.5, 3.75, 6, 3.5, W, base=3), cube(.05, 1, 3.5, 4.25, 2.75, 4.25, W, base=3), cube(4.25, 1, -2.5, 5, 6.75, 2.5, W, base=3), cube(5, 1, -3.25, 5.5, 3, 2.75, W, base=3))
    c = a.part('vane_l', 'shin_l', 'greave_l', level=2, pivot=(2, 6, -2.5))         # the calf is a nozzle with a flap
    c.add(cube(.5, 2, -3.75, 3.5, 6, -2.5, C, base=3), cube(1, 1.75, -3.5, 3, 2, -2.5, L))
    f = a.part('flap_l', 'shin_l', 'vane_l', level=2, pivot=(2, 7, -4))
    f.add(cube(.25, 1, -4.75, 3.75, 8, -3.75, W, base=3))
    f.drive('FLIGHT', 'turn', (1, 0, 0), 33.75)
    f.drive('SHUT', 'turn', (1, 0, 0), 45)
    o = a.part('boot_l', 'foot_l', level=1, pivot=(2, 1, 0))
    o.add(cube(.25, 0, -3, 4, 1, 3, C, base=3), cube(.75, 0, 3, 3.5, 1, 5.5, W, base=3))
