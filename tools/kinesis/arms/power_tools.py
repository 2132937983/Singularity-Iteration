"""The tools of the orange family that came after the mining drill. Each has the same short motor, and what sits before it says what it is for."""
from hard import *
from block import cube
from _pal import done, lit

O, F, D, T, B, G, I, A, R = 'orange', 'steel', 'dark', 'titan', 'bright', 'gem', 'glass', 'amber', 'resin'
SIDE = ['55555555', '44444443', '44444433', '44444333', '33333333', '22222222']


def diamond_drill():
    """Diamond does not cut, it grinds: so the head is no screw but a crown, a thick pipe set with stones, that leaves the middle standing and breaks it with a stump of its own.
    The frame is that of the mining drill. WIDE: four arms with a stone each swing out and ream a hole of three blocks."""
    a = Asset('diamond_drill', 1, '钻石钻头')
    b = a.part('motor', pivot=(0, 0, -2))
    b.add(cube(-3.5, -2.5, -6, 3.5, 3.5, 2, O, base=3, left=SIDE, right=SIDE))
    b.add(cube(-4, -3.25, -7.25, 4, 4, -5.5, D, base=3), cube(-4, -3.25, 1.25, 4, 4, 3, F, base=2))
    b.add(cube(-3, -2.5, 3, 3, 3, 4, D, base=2), cube(-4.75, -4.5, 4, 4.75, 5, 6, T, base=3))
    b.add(cube(-2.25, -6.5, -5, 2.25, -3, 0, D, base=3), cube(-2.5, -7, -4, 2.5, -4, -1, O, base=2))
    c = a.part('tank_l', parent='motor', level=2, pivot=(4, 0, -2))                 # water cools the stones
    c.add(cube(3.5, -2, -5, 5, 1, .5, T, base=2), cube(3.75, -1.5, .5, 4.5, .5, 4.25, F, base=2))
    h = a.part('handles', parent='motor', level=2, pivot=(0, 3, 0))
    h.add(cube(-1.5, 3.5, -5, 1.5, 5, .75, D, base=3), cube(4.75, -1.25, -.25, 5.75, 1.25, 1.75, T, base=2), cube(5.75, -1, 0, 9.25, .75, 1.5, D, base=3), cube(9.25, -1.25, -.25, 10, 1, 1.75, T, base=3))
    h.add(cube(-.75, 2, -10.5, .75, 3.25, -7, T, base=2), cube(-.75, -2.5, -10.5, .75, -1.25, -7, T, base=2), cube(-1, -2.75, -11.75, 1, 3.5, -10, D, base=3))
    t = a.part('bit', pivot=(0, 0, 6), kind='bit')
    t.drive('SPIN', 'turn', (0, 0, 1), 360, 0, 1, 'line')
    t.add(cube(-3, -3, 6, 3, 3, 8, D, base=2), cube(-1.75, -1.75, 8, 1.75, 1.75, 15.5, D, base=2))
    for i in range(4):
        q = cube(-3.75, 3, 7, 3.75, 5.25, 14, F, base=2) + cube(-2.5, 3.25, 14, 2.5, 5, 15, T, base=2)
        for x in (-3.5, -.75, 2):                                                   # stones in the rim, one of them for the wall of the hole
            q += cube(x, 2.75, 14.5, x + 1.5, 5.5, 16.75, G, base=2)
        q += cube(-1, 5.25, 9, 1, 6.25, 11.5, G, base=2)
        t.add(rot(q, 'z', 90 * i))
    t.add(cube(-1.25, -1.25, 15.5, 1.25, 1.25, 17.5, G, base=2), cube(-.5, -.5, 17.5, .5, .5, 19, G, base=3))
    for i in range(4):
        at = lambda *p: tuple(turn('z', 45 + 90 * i) @ np.array(p, float))
        m = a.part('reamer_%d' % i, parent='bit', level=2, pivot=at(0, 5, 7), kind='bit')
        m.add(rot(cube(-1, 5, 6.75, 1, 6.75, 12.5, T, base=3) + cube(-1.25, 4.75, 12.5, 1.25, 7, 14.5, G, base=2), 'z', 45 + 90 * i))
        m.drive('WIDE', 'turn', at(1, 0, 0), -56.25, 0, 1, 'clack')
    a.socket('grip_r', 'handles', (0, .25, -10.75))
    a.socket('grip_l', 'handles', (7.5, 0, .75))
    a.socket('tip', 'bit', (0, 0, 19))
    return done(a)


def tiller():
    """A rotor lies across under a hood, and its tines throw the crust up against it. Beside the fork that carries it two more rotors wait; WIDE lets them out for a wider field."""
    a = Asset('tiller', 1, '电动锄')
    b = a.part('motor', pivot=(0, 0, -2))
    b.add(cube(-2.5, -2, -5, 2.5, 2.5, 1, O, base=3), cube(-3, -2.5, -6, 3, 3, -4.5, D, base=3), cube(-3, -2.5, .5, 3, 3, 2, D, base=3), cube(-1, 2.5, -4, 1, 3.5, 0, D, base=3))
    h = a.part('handles', parent='motor', level=2, pivot=(0, 0, -6))
    h.add(cube(-1, -1.25, -14, 1, 1.25, -6, D, base=3), cube(-1.5, -1.75, -15, 1.5, 1.75, -13.5, T, base=3), cube(-.75, 3, -2.75, .75, 6, -1.25, T, base=2), cube(-3.5, 5.5, -3, 3.5, 7.25, -1, D, base=3))
    k = a.part('fork', parent='motor', level=2, pivot=(0, 0, 2))
    k.add(cube(-1.25, -1, 2, 1.25, 1.25, 7, T, base=2), cube(-3, -1.5, 6, 3, 2, 8, O, base=3), cube(-.5, -4.5, 8, .5, .5, 14.5, F, base=2))
    k.add(cube(-5.5, 2, 7, 5.5, 3, 15, O, base=3), cube(-5.5, .5, 6, 5.5, 3, 7.25, O, base=2), cube(-5, .25, 15, 5, 2.5, 16, D, base=3))
    at = (0, -2.5, 11.5)
    r = a.part('rotor', parent='fork', level=2, pivot=at, kind='bit')
    r.add(cube(-4.5, -3.5, 10.5, 4.5, -1.5, 12.5, D, base=2))
    def tines(x, off):
        q = []
        for i in range(4):
            q += rot(cube(x, -6.5, 10.75, x + 1.25, -3, 12.25, F, base=2) + cube(x + .125, -7.5, 11.5, x + 1.125, -5.5, 13.75, B, base=3), 'x', off + 90 * i, at)
        return q
    for x, off in ((-4.25, 0), (-2.25, 45), (1, 45), (3, 0)):
        r.add(tines(x, off))
    r.drive('SPIN', 'turn', (1, 0, 0), 360, 0, 1, 'line')
    o = a.part('outer_l', parent='rotor', level=2, pivot=at, kind='bit')
    o.add(cube(4.5, -3.25, 10.75, 6.25, -1.75, 12.25, T, base=2), tines(4.5, 22.5))
    o.drive('WIDE', 'move', (1, 0, 0), 2.75, 0, 1, 'glide')
    a.socket('grip_r', 'handles', (0, 0, -11))
    a.socket('grip_l', 'handles', (0, 6.5, -2))
    a.socket('tip', 'fork', (0, -7, 12))
    return done(a)


def sap_pump():
    """Here the sap does not run, it is fetched: a screw opens the bark, a plunger draws, and the jar fills. So the jar is the largest thing on it, and the plunger goes up and down beside the eye."""
    a = Asset('sap_pump', 1, '电动树脂提取器')
    b = a.part('motor', pivot=(0, 0, -2))
    b.add(cube(-2, -2, -4, 2, 2, 2, O, base=3), cube(-2.5, -2.5, -5, 2.5, 2.5, -3.5, D, base=3), cube(-2.5, -2.5, 1.5, 2.5, 2.5, 3.5, D, base=3))
    b.add(cube(-1.25, -1.5, -12, 1.25, 1.5, -5, D, base=3), cube(-1.5, -1.75, -13, 1.5, 1.75, -11.5, O, base=3))
    j = a.part('jar', parent='motor', level=2, pivot=(0, -2, 0))
    j.add(cube(-2, -3.5, -2.5, 2, -2, 1.5, T, base=3), cube(-2.5, -9, -3, 2.5, -3.5, 2, I, base=3), cube(-2.75, -10, -3.25, 2.75, -9, 2.25, T, base=3))
    j.add(cube(-2.625, -8.75, -2.5, 2.625, -5.5, 1.5, R, base=3, plain=True), cube(-2, -8.75, -3.125, 2, -5.5, 2.125, R, base=3, plain=True))
    c = a.part('cylinder', parent='motor', level=2, pivot=(0, 2, 0))
    c.add(cube(-1.25, 2, -3, 1.25, 4, 2, T, base=3))
    p = a.part('plunger', parent='cylinder', level=2, pivot=(0, 3, -3))
    p.add(cube(-.5, 2.5, -6, .5, 3.5, -2, B, base=3), cube(-1.5, 2, -7, 1.5, 4, -6, D, base=3))
    p.drive('WORK', 'move', (0, 0, 1), 2.5, 0, 1, 'glide')
    p.drive('SNAP', 'move', (0, 0, -1), 2.5, 0, 1, 'wave')
    t = a.part('bit', pivot=(0, 0, 3), kind='bit')
    t.drive('SPIN', 'turn', (0, 0, 1), 360, 0, 1, 'line')
    t.add(cube(-1.25, -1.25, 3.5, 1.25, 1.25, 6, F, base=2), cube(-.75, -.75, 6, .75, .75, 13, D, base=3), cube(-.5, -.5, 13, .5, .5, 14.5, B, base=4))
    for i in range(6):
        for s in (0, 180):
            t.add(rot(cube(.5, -.625, 6 + i * 1.15, 2.25 - i * .2, .625, 7.15 + i * 1.15, F, base=3), 'z', 45 * i + s))
    a.socket('grip_r', 'motor', (0, 0, -8.5))
    a.socket('grip_l', 'motor', (0, 0, -3))
    a.socket('tip', 'bit', (0, 0, 14.5))
    return done(a)


def rod():
    """A spring that is as long as a man: four pieces, each thinner, and each bends more than the one before. The motor winds the line, so the reel is a drum across the rod, as thick as the hand."""
    a = Asset('rod', 1, '电动鱼竿')
    b = a.part('motor', pivot=(0, 0, -4))
    b.add(cube(-1.25, -1.25, -13, 1.25, 1.25, -5, D, base=3), cube(-1.5, -1.5, -14.5, 1.5, 1.5, -12.5, O, base=3), cube(-1.75, -1.75, -5, 1.75, 1.75, 1, O, base=3), cube(-1.25, -1.25, 1, 1.25, 1.25, 3, T, base=3))
    b.add(cube(-.75, -3, -3.5, .75, -1.5, -.5, T, base=2), cube(1.5, -6, -4.5, 2.5, -2, -.0, O, base=3), cube(-2.5, -6, -4.5, -1.5, -2, 0, O, base=3))
    r = a.part('reel', parent='motor', level=2, pivot=(0, -4, -2.25), kind='bit')
    r.add(cube(-1.5, -5.5, -3.75, 1.5, -2.5, -.75, B, base=2), rot(cube(-1.5, -5.25, -3.5, 1.5, -2.75, -1, F, base=3), 'x', 45, (0, -4, -2.25)))
    r.add(cube(2.5, -4.5, -2.75, 3.5, -3.5, -1.75, T, base=3), cube(3.5, -4.5, -4.25, 4.25, -3.5, -.25, D, base=3))
    r.drive('SPIN', 'turn', (1, 0, 0), 360, 0, 1, 'line')
    r.drive('SNAP', 'turn', (1, 0, 0), 720, 0, 1, 'glide')
    up, z = 'motor', 3
    for i, (l, w, bend) in enumerate(((9, 1, 3), (8, .75, 6), (7, .5, 9), (6, .25, 12))):
        q = a.part('rod_%d' % i, parent=up, level=2, pivot=(0, 0, z), kind='bit')
        q.add(cube(-w, -w, z, w, w, z + l - .25, 'plate' if i % 2 == 0 else T, base=3), cube(-w - .25, -w - 1, z + l - 1, w + .25, w + .25, z + l, B, base=2))
        q.drive('OPEN', 'turn', (1, 0, 0), bend, 0, 1, 'glide')                        # something hangs on it
        q.drive('SNAP', 'turn', (1, 0, 0), -bend * 1.5, 0, .25, 'glide')
        q.drive('SNAP', 'turn', (1, 0, 0), bend * 1.5, .3, .75, 'clack')
        up, z = 'rod_%d' % i, z + l
    a.socket('grip_r', 'motor', (0, 0, -9))
    a.socket('grip_l', 'motor', (0, 0, -3))
    a.socket('tip', 'rod_3', (0, -.5, z))
    return done(a)


def make():
    return [diamond_drill(), tiller(), sap_pump(), rod()]
