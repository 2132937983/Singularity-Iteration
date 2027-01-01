"""
日蚀: something very heavy, held very still. Midnight slabs that do not touch the body: threads of light hold them where they are.
On the breast a black square stands before a white one. Three directions: a corona (chosen), b obelisk, c crown.
"""
from hard import *
from block import cube
from _body import lining

M, Y, V, L = 'midnight', 'gold', 'void', 'corona'


def make(v='a'):
    a = Asset('suit_eclipse' + ('' if v == 'a' else '_' + v), 1, '日蚀')
    lining(a, V)
    helm(a, v); chest(a); arms(a, v); leg(a)
    {'a': corona, 'b': obelisk, 'c': crown}[v](a)
    return a.mirror().jets(sole=('greave', (2, 1.5, -3.25)))


def helm(a, v):
    h = a.part('helm', 'head', level=1, pivot=(0, 28, -4))                          # one closed stone: no eyes, one upright cut with a white edge
    h.add(cube(-4.75, 24, -4.75, 4.75, 33.5, 4, M, base=3), cube(-4.25, 24.5, 4, 4.25, 33, 4.5, V, plain=True))
    f = a.part('face', 'head', 'helm', level=2, pivot=(0, 28, 4), kind='face')
    f.add(cube(-.5, 24.5, 4.5, .5, 32.5, 4.75, L))
    q = cube(1, 23.5, 3.75, 5.25, 34, 5.5, M, base=3) + cube(.75, 24.5, 5, 1.25, 33, 5.75, Y, base=3)
    f.add(q, flip(q))
    b = a.part('fin_l', 'head', 'helm', level=2, pivot=(5, 29, 0))
    b.add(cube(5.25, 25, -4, 6.25, 35, 1, M, base=3), cube(5.5, 35, -3.5, 6, 37, -.5, M, base=3))
    n = a.part('nape', 'head', 'helm', level=2, pivot=(0, 28, -5))
    n.add(cube(-3.5, 23.5, -6, 3.5, 32, -4.75, M, base=3))


def chest(a):
    k = a.part('keel', 'chest', level=1, pivot=(0, 20, 2))
    k.add(cube(-4.5, 16, -2.5, 4.5, 24.25, 2.5, M, base=2))
    k.add(cube(-2.5, 17.5, 3, 2.5, 22.5, 3.5, L), cube(-2, 18, 3.75, 2, 22, 4.75, V, plain=True))                 # the eclipse
    p = a.part('pec_l', 'chest', 'keel', level=2, pivot=(5, 20, 2))
    p.add(cube(3.5, 17.5, 2.5, 5.5, 25, 5, M, base=3), cube(3, 17, 2.5, 3.5, 23, 4, Y, base=3))
    t = a.part('bar', 'chest', 'keel', level=2, pivot=(0, 24, 2))
    t.add(cube(-3, 23, 2.5, 3, 25, 4.5, M, base=3), cube(-3, 14.5, 2, 3, 16.75, 3.5, M, base=3))
    c = a.part('collar_l', 'chest', 'keel', level=2, pivot=(3, 25, 0))
    c.add(cube(2.5, 24.5, -4, 5.5, 27, 2.5, M, base=3), cube(2.5, 27, -4, 5.5, 27.5, 2.5, Y, base=2))
    w = a.part('belt', 'pelvis', level=1, pivot=(0, 12, 0))
    w.add(cube(-4.5, 11, -2.5, 4.5, 13, 2.5, M, base=3), cube(-1, 10.5, 2.5, 1, 13, 3.75, Y, base=3), cube(-2, 10.5, -4, 2, 13, -2.5, M, base=3))
    f = a.part('tabard', 'pelvis', 'belt', level=2, pivot=(0, 11, 3))               # long slabs that hang free: they make it stand still
    f.add(cube(-1.75, 6, 3.25, 1.75, 10.5, 4.25, M, base=3))
    s = a.part('tasset_l', 'hip_l', level=2, pivot=(5, 12.5, 0))
    s.add(cube(5.5, 8, -3, 6.5, 13, 3, M, base=3), cube(4.5, 10.5, -.5, 5.5, 11.5, .5, L))
    s.drive('POWER', 'move', (1, 0, 0), 1.5)


def arms(a, v):
    s = a.part('shoulder_l', 'shoulder_l', level=1, pivot=(5, 23, 0))
    s.add(cube(4.5, 21, -2.75, 8.5, 24.5, 2.75, M, base=2), cube(8.5, 22, -.5, 10.75, 23, .5, L), cube(5.5, 24.5, -.5, 6.5, 26, .5, L))
    u = a.part('pauldron_l', 'shoulder_l', 'shoulder_l', level=2, pivot=(10, 22, 0))                              # two slabs, one above, one outside; neither touches
    u.add(cube(4.75, 26, -3.5, 10.25, 28, 3.5, M, base=3))
    u.drive('POWER', 'move', (0, 1, 0), 1.5)
    g = a.part('slab_l', 'shoulder_l', 'shoulder_l', level=2, pivot=(10, 22, 0))
    g.add(cube(10.75, 16, -3.25, 12, 28.5, 3.25, M, base=3), cube(12, 17.5, -.5, 12.5, 26.5, .5, Y, base=3))
    g.drive('POWER', 'move', (1, 0, 0), 1.75)
    f = a.part('gauntlet_l', 'forearm_l', level=1, pivot=(6, 15, 0))
    f.add(cube(3.5, 12.5, -2.75, 8.5, 17.5, 2.75, M, base=3), cube(3.25, 17.5, -3, 8.75, 18.5, 3, M, base=3), cube(8.5, 14.5, -.5, 9.5, 15.5, .5, L))
    b = a.part('blade_l', 'forearm_l', 'gauntlet_l', level=2, pivot=(9, 15, 0))
    b.add(cube(9.5, 11, -2.5, 10.5, 19, 2.5, M, base=3))
    b.drive('POWER', 'move', (1, 0, 0), 1)


def corona(a):
    """The ring: twelve slabs that stand in the air behind the back. At rest it is small and shut; under power it opens, and its gaps burn."""
    k = a.part('hub', 'chest', level=1, pivot=(0, 20, -4))
    k.add(cube(-4, 15, -4, 4, 25, -2.5, M, base=3), cube(-1.5, 18.5, -5, 1.5, 21.5, -4, V, plain=True), cube(-2, 18, -4.5, 2, 22, -4, L))
    for i in range(16):
        t = i * 22.5
        r = a.part('ring%02d' % i, 'chest', 'hub', level=2, pivot=(0, 20, -6))
        r.add(rot(cube(-1.75, 29.5, -6.5, 1.75, 32, -5, M, base=3) + cube(-1.25, 29, -6.25, 1.25, 29.5, -5.25, L) + (cube(-.75, 32, -6.25, .75, 36, -5.25, Y, base=3) if i % 4 == 0 else []), 'z', -t, (0, 20, -6)))
        d = (math.sin(math.radians(t)), math.cos(math.radians(t)), 0)
        r.drive('FOLD', 'move', (d[0] * .97, d[1] * .97, 0), -3.75)                 # shut, every second slab lies behind its neighbours
        r.drive('FOLD', 'move', (0, 0, 1), -1.6 if i % 2 else 0)
        r.drive('POWER', 'move', (d[0] * .8, d[1] * .8 + .32, 0), 6.5)              # under power it rises too: a black sun behind the head


def obelisk(a):
    for i, (x, y) in enumerate(((0, 42), (3.5, 38), (7, 34))):
        p = a.part('stele%d' % i if not x else 'stele%d_l' % i, 'chest', level=2, pivot=(x, 20, -5))
        p.add(cube(x - 1.5, 8 + i * 3, -6.5, x + 1.5, y, -5, M, base=3), cube(x - .5, 10 + i * 3, -7, x + .5, y - 2, -6.5, Y, base=3))


def crown(a):
    p = a.part('pack', 'chest', level=1, pivot=(0, 20, -4))
    p.add(cube(-4.5, 14, -6, 4.5, 26, -2.5, M, base=3))
    for i, (x, h) in enumerate(((0, 9), (2.5, 7), (5, 5))):
        q = a.part('spike%d' % i if not x else 'spike%d_l' % i, 'head', level=2, pivot=(x, 36, -2))
        q.add(cube(x - .75, 35.5, -3, x + .75, 35.5 + h, -1.5, Y, base=3))


def leg(a):
    t = a.part('cuisse_l', 'thigh_l', level=1, pivot=(2, 10, 0))
    t.add(cube(.25, 7.5, 2, 4.25, 11.5, 3, M, base=3))
    k = a.part('knee_l', 'shin_l', level=2, pivot=(2, 6, 2))                       # one slab from the instep to over the knee; it stands off the leg
    k.add(cube(.25, 1.5, 3.75, 3.75, 9, 5, M, base=3), cube(.25, 9, 3.75, 3.75, 9.5, 5, Y, base=2))
    g = a.part('greave_l', 'shin_l', level=1, pivot=(2, 4, 0))
    g.add(cube(0, 1.5, -2.5, 4.25, 6, 2.5, M, base=2), cube(1.5, 4, 2.5, 2.5, 5, 3.75, L), cube(4.25, 4, -.5, 5.5, 5, .5, L), cube(.5, 1.5, -4, 3.5, 6.5, -2.5, M, base=3))
    b = a.part('wall_l', 'shin_l', 'greave_l', level=2, pivot=(6, 4, 0))
    b.add(cube(5.25, 1.5, -2.5, 6.25, 7.5, 2.5, M, base=3))
    o = a.part('boot_l', 'foot_l', level=1, pivot=(2, 1, 0))                       # a plinth
    o.add(cube(.05, 0, -3.5, 4.75, 2, 3, M, base=3), cube(.25, 0, 3, 4.5, 1.25, 5.5, M, base=3))
