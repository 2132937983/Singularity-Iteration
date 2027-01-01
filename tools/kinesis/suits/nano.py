"""墨脉: black plates with a green current in the gaps between them. Shoulders that rise, a V behind the head, blades on the forearms."""
from hard import *
from block import cube
from _body import lining

G, T, D, E = 'graphite', 'titan', 'dark', 'green'


def make(v='a'):
    """Three directions: a the thorn (chosen), b the shroud, c the beetle."""
    a = Asset('suit_nano' + ('' if v == 'a' else '_' + v), 1, '墨脉')
    lining(a)
    {'a': helmet, 'b': hood, 'c': shell_helmet}[v](a)
    chest(a)
    {'a': back, 'b': shroud, 'c': elytra}[v](a)
    arm(a, v); leg(a)
    return a.mirror()


def hood(a):
    """No edge that catches the light: a hood that hangs over the face, and one line under it."""
    h = a.part('helm', 'head', level=1, pivot=(0, 28, -4))
    h.add(cube(-4.5, 24, -5, 4.5, 33, 4.25, G, front=['.........'] * 2 + ['kkkkkkkkk'] * 7), cube(-5.25, 23.5, -5.5, 5.25, 34, 3, G, base=3))
    b = a.part('brow', 'head', 'helm', level=2, pivot=(0, 33, 2))
    b.add(cube(-4.5, 32, 3, 4.5, 34.5, 7.5, G, base=3), cube(-1.5, 30.5, 5.5, 1.5, 32, 8, T, base=3), cube(-2.5, 34, -6.5, 2.5, 35, 4, T, base=2), cube(-3.5, 28, 4.25, 3.5, 29, 4.75, E))
    q = cube(4.25, 24, 2, 5.75, 32.75, 6, G, base=3)
    b.add(q, flip(q))
    m = a.part('mask', 'head', 'helm', level=2, pivot=(0, 25, 4), kind='face')
    m.add(cube(-3, 23.5, 3.5, 3, 27, 5.25, D, base=3))


def shroud(a):
    k = a.part('spine', 'chest', level=1, pivot=(0, 20, -3))
    k.add(cube(-6, 23, -4.5, 6, 26, -2.25, G, base=3), cube(-4, 15, -3.25, 4, 23, -2.25, D))
    for i, (x, l) in enumerate(((0, 20), (3, 18.5), (6, 15))):                     # a cloak of stiff strips, the current between them
        q = a.part('strip%d' % i if not x else 'strip%d_l' % i, 'chest', 'spine', level=2, pivot=(x, 24, -4))
        q.add(rot(cube(x - 1.25, 24 - l, -5.5, x + 1.25, 24, -4.5, G if i % 2 else T, base=3) + (cube(x + 1.25, 26 - l, -5.25, x + 1.75, 22, -4.75, E) if i < 2 else []), 'z', 0 if not x else 0, (x, 24, -4)))
        q.drive('FLIGHT', 'turn', (1, 0, 0), 45)


def shell_helmet(a):
    """Low and wide: no neck, the head sits in the shell; two horns that run forward."""
    h = a.part('helm', 'head', level=1, pivot=(0, 28, -4))
    h.add(cube(-4.75, 24, -4.5, 4.75, 32.5, 4.5, G, base=3, front=['..........'] * 3 + ['kkkkkkkkkk'] * 3 + ['..........'] * 2), cube(-3, 32.5, -5, 3, 33.5, 3, T, base=3))
    b = a.part('brow', 'head', 'helm', level=2, pivot=(0, 33, 2))
    b.add(cube(-1, 30, 4.5, 1, 33.5, 6, T, base=3))
    for i in range(3):
        e = cube(.75 + i * 1.5, 27, 4.25, 1.75 + i * 1.5, 28, 5, E)
        b.add(e, flip(e))
    q = rot(cube(3, 32, 1, 4.5, 33.5, 9, T, base=3) + cube(3, 33.5, 7, 4.5, 36, 8.5, T, base=3), 'x', -22.5, (3, 32, 2))
    b.add(q, flip(q))
    m = a.part('mask', 'head', 'helm', level=2, pivot=(0, 25, 4), kind='face')
    m.add(cube(-4, 23, 3, 4, 26, 6, G, base=2), cube(-2, 23.5, 6, 2, 25.5, 7, T, base=3))


def elytra(a):
    k = a.part('spine', 'chest', level=1, pivot=(0, 20, -3))
    k.add(cube(-4, 13, -4, 4, 26, -2.25, D, base=2), cube(-.5, 12, -8.5, .5, 27, -4, E))
    w = a.part('wing_l', 'chest', 'spine', level=2, pivot=(1, 26, -4))             # the two halves of the shell
    w.add(cube(.75, 11, -8, 6.5, 27, -3.5, G, base=3), cube(1, 13, -10, 5, 25.5, -8, G, base=2), cube(1.5, 15.5, -11, 3.5, 23.5, -10, T, base=3), cube(6.5, 14, -7, 7.5, 24.5, -3.5, T, base=2))
    w.drive('FLIGHT', 'turn', (0, 0, 1), 67.5)


def helmet(a):
    h = a.part('helm', 'head', level=1, pivot=(0, 28, -4))
    h.add(cube(-4.5, 24, -4.5, 4.5, 33, 4.5, G, front=['.........'] * 2 + ['kkkkkkkkk'] * 5 + ['.........'] * 2))
    h.add(cube(-3.5, 25, -5.5, 3.5, 32, -4.5, G, base=3))
    b = a.part('brow', 'head', 'helm', level=2, pivot=(0, 33, 2))      # a brow in the shape of a V: low in the middle, high outside
    b.add(cube(-1, 28, 4.5, 1, 34, 6.5, T, base=3), cube(-1, 33, -5, 1, 35, 4.5, T), cube(-.5, 35, -7, .5, 36, 0, T, base=3))
    for s in (1, -1):
        q = cube(1, 29.5, 1, 3.5, 33.5, 6, G, base=3) + cube(3.5, 30.5, 0, 5.5, 34, 5.5, G, base=3)
        e = cube(1, 27.5, 4.5, 2, 28.5, 5, E) + cube(1.5, 28.5, 4.5, 4, 29.5, 5, E) + cube(3.5, 29.5, 4.25, 5, 30.5, 4.75, E)
        b.add(q + e if s > 0 else flip(q + e))
    m = a.part('mask', 'head', 'helm', level=2, pivot=(0, 25, 4), kind='face')
    m.add(cube(-1.5, 23, 4, 1.5, 27, 7, T, base=2, front=['...', 'kkk', '...', 'kkk']))
    c = cube(1.5, 23.5, 1, 5, 27, 5.5, G) + cube(2, 24, 5.5, 4, 26, 6.5, D, base=3)
    m.add(c, flip(c))
    f = a.part('fin_l', 'head', 'helm', level=2, pivot=(5, 29, -1))     # two blades, swept back
    f.add(cube(4.5, 25, -3, 5.25, 31, 2, G, base=3))
    f.add(rot(cube(5, 28, -2, 6, 39, 0, T, base=3) + cube(5, 28, 0, 6, 35, 1, G, base=3), 'x', -45, (5, 29, -1)))
    f.drive('POWER', 'turn', (0, 0, 1), -22.5)                         # at work everything that lies flat stands up
    f.drive('FLIGHT', 'turn', (1, 0, 0), -22.5)


def chest(a):
    k = a.part('keel', 'chest', level=1, pivot=(0, 20, 2))             # the source lies open between the breasts: a bar of light in a black frame
    k.add(cube(-4.25, 17, -2.25, 4.25, 24.25, 2.25, D, base=2), cube(-1.5, 16.5, 2.25, 1.5, 24, 3.25, 'void', plain=True), cube(-.5, 17, 3.25, .5, 23.5, 4, E), cube(-1, 19, 3.25, 1, 22, 4.25, E))
    p = a.part('pec_l', 'chest', 'keel', level=2, pivot=(5, 20, 2))
    p.add(cube(1.5, 20.5, 2.25, 5.5, 24.5, 5, G, base=3), cube(1.5, 18, 2.25, 4.75, 20.5, 4.25, G, base=2), cube(1.5, 16.5, 2.25, 3.5, 18, 3.5, T, base=2))
    c = a.part('collar_l', 'chest', 'keel', level=2, pivot=(3, 25, 0))
    c.add(cube(2, 24.25, -3, 5, 26, 3.5, T, base=2))
    b = a.part('belly', 'chest', level=2, pivot=(0, 15, 2), kind='belly')
    b.add(cube(-2, 14.75, 2, 2, 15.75, 3, T, base=2), cube(-1.75, 13.25, 2, 1.75, 14.25, 3, T, base=2))
    w = a.part('belt', 'pelvis', level=1, pivot=(0, 12, 0))
    w.add(cube(-4.5, 11, -2.5, 4.5, 13, 2.5, G, base=2), cube(-1.5, 10.5, 2.5, 1.5, 13, 4, T, base=3), cube(-1, 8, 2.25, 1, 10.5, 3.5, G, base=3), cube(-2, 10.5, -4, 2, 13, -2.5, T))


def back(a):
    k = a.part('spine', 'chest', level=1, pivot=(0, 20, -3))
    k.add(cube(-1, 13.5, -4, 1, 25, -2.25, T, base=2, back=['..', 'pp'] * 6), cube(-4, 15, -3.25, 4, 24, -2.25, D))
    c = a.part('cell_l', 'chest', 'spine', level=2, pivot=(2, 16, -4))  # the two cells stand in a V behind the head
    q = cube(1, 15, -6.5, 4, 29, -3.5, G, base=3) + cube(4, 17, -6, 4.5, 27, -5, E) + cube(1.5, 29, -6, 3.5, 31, -4, T, base=3) + cube(1, 13, -6, 3.5, 15, -4, T, base=2) + cube(1.5, 17, -7.5, 3.5, 25, -6.5, T, base=2)
    c.add(rot(q, 'z', -22.5, (1.5, 15, -5)))
    c.drive('FLIGHT', 'turn', (0, 0, 1), -45)                           # the V opens into two booms
    c.drive('POWER', 'move', (0, 0, -1), 1.25)


def arm(a, v='a'):
    s = a.part('shoulder_l', 'shoulder_l', level=1, pivot=(5, 23, 0))  # a heavy step, and a second one that rises outwards; the current shows between them
    s.add(cube(4.25, 21, -3, 9.5, 24, 3, G, base=2), cube(4.5, 24, -2.75, 9.25, 24.5, 2.75, E), cube(4.25, 24.5, -3, 9.5, 25.5, 3, G, base=2))
    u = a.part('pauldron_l', 'shoulder_l', 'shoulder_l', level=2, pivot=(4, 25, 0))
    if v == 'b':
        u.add(rot(cube(4, 25, -4, 11, 26.5, 4, G, base=3) + cube(10, 18, -4, 11, 25, 4, G, base=3) + cube(11, 19, -2.5, 11.5, 24, 2.5, T, base=2), 'z', -22.5, (4, 25, 0)))
    elif v == 'c':
        for i in range(3):
            u.add(cube(4.25 + i * .25, 26.5 - i * 3, -4.75 + i * .5, 12 - i * .75, 29 - i * 3, 4.75 - i * .5, (G, T, G)[i], base=3))
    else:
        u.add(rot(cube(4, 25, -3.5, 11.25, 28, 3.5, G, base=3) + cube(6, 28, -2.5, 11.75, 29, 2.5, T, base=2) + cube(11.25, 23.5, -3, 12.25, 28, 3, G, base=2), 'z', 22.5, (4, 25, 0)))
        u.drive('POWER', 'turn', (0, 0, 1), 22.5)                       # the thorn rises and the current under it lies open
        u.drive('POWER', 'move', (1, .5, 0), 1.5)
    g = a.part('guard_l', 'upperarm_l', level=1, pivot=(9, 20, 0))
    g.add(cube(8, 17, -2, 9, 21, 2, G, base=3), cube(9, 17.5, -1, 9.75, 20.5, 1, T, base=2))
    f = a.part('gauntlet_l', 'forearm_l', level=1, pivot=(6, 15, 0))
    f.add(cube(3.5, 12.5, -2.75, 8.5, 18, 2.75, G, base=2), cube(4.5, 13.5, 2.75, 7.5, 17.5, 4, G, base=3), cube(8.5, 13, -1, 9, 17.5, 0, E))
    b = a.part('blade_l', 'forearm_l', 'gauntlet_l', level=2, pivot=(9, 15, 0))         # the outer bone, and the blade that runs back from it
    b.add(cube(8.5, 12, 0, 10, 19, 2.5, G, base=3), cube(8.5, 12.25, -2.5, 9.5, 18.25, -1, T, base=2), cube(8.75, 15, -5, 9.5, 20, -2.5, T, base=3), cube(8.75, 18, -7, 9.5, 22, -5, T, base=3))
    b.drive('POWER', 'move', (0, .7, -1), 3)                            # the blade runs out behind the elbow


def leg(a):
    t = a.part('cuisse_l', 'thigh_l', level=1, pivot=(2, 10, 0))
    t.add(cube(.25, 7.75, 2, 4.25, 11.5, 3.25, G, base=3), cube(1, 8.25, 3.25, 3.25, 11, 4, G, base=2), cube(.75, 7, -2.75, 3.5, 11, -2, D, base=3))
    s = a.part('tasset_l', 'hip_l', level=2, pivot=(4.5, 12.5, 0))     # short: it leaves the leg its length
    s.add(rot(cube(4.5, 9, -2.5, 5.75, 13, 2.5, G, base=3) + cube(5.75, 9.5, -1.5, 6.25, 12, 1.5, T), 'z', 22.5, (4.5, 12.5, 0)))
    k = a.part('knee_l', 'shin_l', level=2, pivot=(2, 6, 2))           # a thorn that stands before the thigh
    k.add(cube(.75, 5.5, 2, 3.25, 8, 4, T, base=3), cube(1.25, 6.5, 4, 2.75, 11, 5.25, T, base=3))
    g = a.part('greave_l', 'shin_l', level=1, pivot=(2, 4, 0))         # lean: the plates sit at the calf, the ankle stays thin
    g.add(cube(0, 3.5, -3, 4.25, 6, 2.25, G, base=2), cube(4.25, 3, -2, 5, 6.75, 1.5, G, base=3), cube(.5, 1.25, 2, 1.5, 5.5, 3.5, G, base=3), cube(2.5, 1.25, 2, 3.5, 5.5, 3.5, G, base=3), cube(1.5, 1.75, 2, 2.5, 5.25, 2.5, E))
    f = a.part('spur_l', 'shin_l', 'greave_l', level=2, pivot=(2, 4, -3))      # a claw that points at the ground behind the heel
    f.add(cube(1, 3, -4.5, 3, 6.5, -3, T, base=2), cube(1.5, 1, -6, 2.5, 5, -4.5, T, base=3))
    o = a.part('boot_l', 'foot_l', level=1, pivot=(2, 1, 0))                   # two toes
    o.add(cube(.05, 0, -2.75, 4.25, 1.5, 2.75, G, base=3), cube(.25, 0, 2.75, 1.75, 1.25, 5.25, T, base=2), cube(2.5, 0, 2.75, 4, 1.25, 5.25, T, base=2))
