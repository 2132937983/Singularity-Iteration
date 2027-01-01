"""What measures, calls, feeds or remembers. One hand holds most of it, so they share one handle with its cell, and only what does the work in front of it is their own.
Two hands hold what is wide. What a thing knows is on the side that looks at its owner."""
from hard import *
from block import cube
from _pal import done, ring

A, D, T, F, C, B, O, P, S, L, R, N = 'plate', 'dark', 'titan', 'steel', 'copper', 'bright', 'orange', 'teal', 'silver', 'lead', 'red', 'navy'


def wand(name, title, cap=T):
    a = Asset(name, 1, title)
    b = a.part('body', pivot=(0, 0, 0))
    b.add(cube(-1.25, -1.25, -9.5, 1.25, 1.25, -2, D, base=3), cube(-1.625, -1.625, -10.5, 1.625, 1.625, -9, cap, base=3), cube(-1.625, -1.625, -2.75, 1.625, 1.625, -1, cap, base=3))
    a.socket('grip_r', 'body', (0, 0, -6))
    return a, b


def under(a, parent='body', z=-2, mat=P):
    """The grip of what two hands hold level, and where the other hand goes."""
    g = a.part('grip', parent=parent, level=2, pivot=(0, 0, z))
    g.add(rot(cube(-1, -5.5, z - 1.5, 1, .5, z + .75, D, base=3) + cube(-1.5, -7.25, z - 2, 1.5, -5.25, z + 1.5, mat, base=3), 'x', 22.5, (0, 0, z)))
    a.socket('grip_r', 'grip', (0, -2.5, z - 1.25))
    a.socket('grip_l', parent, (0, -1.25, 5))


def key(a, x, z, y, mat, w=.875, parent='body'):
    p = a.part('key_%d' % len(a.parts), parent=parent, level=2, pivot=(x, y, z))
    p.add(cube(x - w, y - .5, z - .625, x + w, y + .5, z + .625, mat))
    p.drive('SNAP', 'move', (0, -1, 0), .375, 0, .15, 'snap')
    p.drive('SNAP', 'move', (0, 1, 0), .375, .35, .7, 'glide')


def meter():
    """Two tips touch, a coil turns a needle. Everything else is the case for that needle."""
    a, b = wand('meter', '多功能仪表')
    b.add(cube(-4, -1.5, -1.5, 4, 1.5, 6.5, P, base=3), cube(-3.25, 1.5, -.75, 3.25, 1.75, 5.25, 'foam', base=4, plain=True), cube(-4.25, 1.25, 5, 4.25, 2.25, 6.75, D, base=3), cube(-4.25, 1.25, -1.75, 4.25, 2.25, -.5, D, base=3), cube(-.75, 1.75, -.5, .75, 2.5, .75, T, base=3))
    n = a.part('needle', parent='body', level=2, pivot=(0, 2, .25))
    n.add(rot(cube(-.25, 2, .25, .25, 2.375, 4.75, R, base=3, plain=True), 'y', 45, (0, 2, .25)))
    n.drive('SNAP', 'turn', (0, 1, 0), -78.75, .05, .5, 'clack')
    n.drive('SNAP', 'turn', (0, 1, 0), 78.75, .75, 1, 'glide')
    for s, m in ((1, D), (-1, R)):
        p = a.part('probe_' + 'lr'[s < 0], parent='body', level=2, pivot=(2.5 * s, 0, 6.5))
        p.add(cube(2.5 * s - .75, -.75, 4.5, 2.5 * s + .75, .75, 8.5, m, base=3), cube(2.5 * s - .25, -.25, 8.5, 2.5 * s + .25, .25, 11, B, base=4))
        p.drive('SNAP', 'move', (0, 0, 1), 2, 0, .2, 'snap')
        p.drive('SNAP', 'move', (0, 0, -1), 2, .7, 1, 'glide')
    a.socket('tip', 'body', (0, 0, 11))
    return done(a)


def area_scanner():
    """A pulse goes round, and what comes back is drawn. The mast lies over the screen; to read the one, the other has to stand."""
    a = Asset('area_scanner', 1, '范围扫描仪')
    b = a.part('body', pivot=(0, 0, 0))
    b.add(cube(-4, -1, -5, 4, 2, 5, P, base=3), cube(-4.5, -1.5, 4, 4.5, 2.5, 6.5, D, base=3), cube(-4.5, -1.25, -6, 4.5, 2.5, -4.5, D, base=3), cube(-3.25, 2, -4, 3.25, 2.25, 3.5, 'amber', top=['jjjjjj', 'jJjjjj', 'jJJjjJ', 'jjJjJJ', 'jjjjJj', 'jJjjjj', 'jjjjjj', 'jjjjjj']))
    under(a)
    m = a.part('mast', parent='body', level=2, pivot=(0, 3, 5.25))
    m.add(cube(-1, 2.25, 4.25, 1, 3.75, 6.25, T, base=3), cube(-.5, 2.75, -5, .5, 3.5, 4.5, B, base=2), *[cube(-w, 3.5, z, w, 4.25, z + .75, C, base=3) for w, z in ((3.5, 2), (2.875, -.5), (2.25, -2.75), (1.625, -4.75))])
    m.drive('OPEN', 'turn', (1, 0, 0), 90, 0, 1, 'clack')
    a.socket('tip', 'body', (0, 1, 6.5))
    return done(a)


def od_scanner():
    """The small one: one rod that listens, one picture. It slides out for as far as it can hear."""
    a = Asset('od_scanner', 1, 'OD扫描器')
    b = a.part('body', pivot=(0, 0, 0))
    b.add(cube(-2.5, -1, -6, 2.5, 3, 3, P, base=3), cube(-3, -1.5, 2, 3, 3.5, 5, D, base=3), cube(-3, -1.25, -7, 3, 3.5, -5, D, base=3), cube(-1.5, 0, 5, 1.5, 2.5, 6, T, base=3))
    under(a)
    r = a.part('rod', parent='body', level=2, pivot=(0, 1.25, 5))
    r.add(cube(-.5, .75, 0, .5, 1.75, 11, B, base=2), cube(-1, .25, 11, 1, 2.25, 13, R, base=3), *[cube(-1, .25, z, 1, 2.25, z + .75, C, base=3) for z in (6.75, 8.75)])
    r.drive('OPEN', 'move', (0, 0, 1), 3.5, 0, 1, 'glide')
    s = a.part('display', parent='body', level=2, pivot=(0, 3.5, .5))
    s.add(rot(cube(-3, 3.5, .5, 3, 8, 1.25, D, base=3) + cube(-2.25, 4, .25, 2.25, 7.5, .5, 'amber', back=['jjjj', 'jjJj', 'JjJJ', 'JJJJ']), 'x', -90, (0, 3.5, .5)))
    s.drive('OPEN', 'turn', (1, 0, 0), 67.5, .2, 1, 'glide')
    a.socket('tip', 'rod', (0, 1.25, 13))
    return done(a)


def windmeter():
    """Four cups: the wind pushes the hollow side harder than the round one, so the cross turns, and how fast is how strong."""
    a, b = wand('windmeter', '风力计')
    b.add(cube(-2, -1.5, -1.5, 2, 1.5, 3, P, base=3), cube(-1.25, 1.5, -1, 1.25, 1.75, 1, 'amber'), cube(-1, -1, 3, 1, 1, 5, D, base=3), cube(-.5, 1, 3.5, .5, 7.5, 4.5, B, base=2), cube(-1, 1, 3, 1, 2, 5, T, base=3))
    c = a.part('cross', parent='body', level=2, pivot=(0, 8, 4), kind='bit')
    c.add(cube(-.875, 7.25, 3.125, .875, 8.75, 4.875, T, base=3))
    for i in range(4):
        c.add(rot(cube(-.25, 7.75, 4.875, .25, 8.25, 8, B, base=3) + cube(-.25, 6.75, 8, .25, 9.25, 10.5, O, base=3) + cube(.25, 6.75, 8, 1.75, 7.25, 10.5, O, base=3) + cube(.25, 8.75, 8, 1.75, 9.25, 10.5, O, base=3) + cube(.25, 7.25, 8, 1.75, 8.75, 8.5, O, base=3) + cube(.25, 7.25, 10, 1.75, 8.75, 10.5, O, base=3), 'y', 90 * i, (0, 8, 4)))
    c.drive('SPIN', 'turn', (0, 1, 0), 360, 0, 1, 'line')
    a.socket('tip', 'body', (0, 1, 6))
    return done(a)


def compass():
    """A needle on a point, in a ring that keeps the hand away from it. It is pulled aside, comes back too far, and settles."""
    a, b = wand('compass', '地磁探测器')
    for x0, x1, z0, z1 in ((-5, 5, -1, .75), (-5, 5, 7.25, 9), (-5, -3.25, .75, 7.25), (3.25, 5, .75, 7.25)):
        b.add(cube(x0, -1.25, z0, x1, 1.25, z1, P, base=3))
    b.add(cube(-3.25, -1, .75, 3.25, -.5, 7.25, 'void', plain=True), cube(-.5, -.5, 3.5, .5, .375, 4.5, B, base=3))
    n = a.part('needle', parent='body', level=2, pivot=(0, .5, 4))
    n.add(rot(cube(-.625, .375, 4, .625, .875, 7, R, base=4, plain=True) + cube(-.625, .375, 1, .625, .875, 4, B, base=3, plain=True), 'y', 22.5, (0, .5, 4)))
    n.drive('SNAP', 'turn', (0, 1, 0), 67.5, 0, .25, 'snap')
    n.drive('SNAP', 'turn', (0, 1, 0), -67.5, .25, 1, 'clack')
    a.socket('tip', 'body', (0, 0, 9))
    return done(a)


def crop_analyzer():
    """Two jaws take hold of a leaf and light goes through it: what does not come out again is what it is made of."""
    a, b = wand('crop_analyzer', '次世代作物扫描仪')
    b.add(cube(-3, -1.5, -1.5, 3, 1.5, 5, A, base=3), cube(-2.25, 1.5, -1, 2.25, 1.75, 4, 'green', top=['gggg', 'gGgg', 'gGGg', 'GGGG', 'gggg']), cube(-3.25, -1.75, 4.5, 3.25, 1.75, 6, D, base=3))
    for n, s in (('upper', 1), ('lower', -1)):
        lo, hi = sorted((.125 * s, 1.375 * s)); p = a.part(n, parent='body', level=2, pivot=(0, .75 * s, 6))
        p.add(cube(-2, lo, 6, 2, hi, 12.5, B, base=2), cube(-1.25, min(.0, .125 * s), 9.5, 1.25, max(.0, .125 * s), 12, 'green'), cube(-1, min(1.375 * s, 2.125 * s), 6.5, 1, max(1.375 * s, 2.125 * s), 10, D, base=3))
        p.drive('SNAP', 'turn', (1, 0, 0), -22.5 * s, 0, .3, 'glide')
        p.drive('SNAP', 'turn', (1, 0, 0), 22.5 * s, .45, .9, 'clack')
    a.socket('tip', 'body', (0, 0, 12.5))
    return done(a)


def wireless():
    """It asks for leave and gets yes or no. So: an antenna, and two lamps."""
    a, b = wand('wireless', '无线管理器')
    b.add(cube(-2.5, -1.25, -1.5, 2.5, 1.25, 6, A, base=3), cube(-2.75, -1.5, 5, 2.75, 1.5, 6.5, D, base=3), cube(-.5, -.5, 6.5, .5, .5, 10.5, B, base=2), cube(-1, -1, 10, 1, 1, 12, C, base=3), cube(-1, -1, 7.5, 1, 1, 8.25, C, base=3))
    key(a, 1.125, 3, 1.375, 'green'); key(a, -1.125, 3, 1.375, 'ruby')
    b.add(cube(-1.75, 1.25, -.75, 1.75, 1.5, 1, 'void', plain=True))
    a.socket('tip', 'body', (0, 0, 12))
    return done(a)


def tesu_link():
    """It ties two stores together. Two horns, and what is the same in both stands between them."""
    a, b = wand('tesu_link', 'TESU 无线连接器')
    b.add(cube(-2.5, -1.25, -1.5, 2.5, 1.25, 5, N, base=3), cube(-3, -1.5, 4, 3, 1.5, 6.5, D, base=3), cube(-1.75, 1.25, -.75, 1.75, 1.5, 1.5, 'void', plain=True))
    for s in (1, -1):
        lo, hi = sorted((1.75 * s, 3 * s)); tl, th = sorted((1.25 * s, 3 * s))
        b.add(cube(lo, -.625, 6.5, hi, .625, 12, B, base=2), cube(tl + .125 * (s < 0) * -1, -.875, 11, th + .125 * (s > 0), .875, 13, 'iridium', base=3))
    p = a.part('pair', parent='body', level=2, pivot=(0, 0, 9))
    p.add(cube(-.625, -.625, 7.5, .625, .625, 10.5, 'violet'))
    p.drive('SNAP', 'move', (0, 0, 1), 1.75, 0, .3, 'snap')
    p.drive('SNAP', 'move', (0, 0, -1), 1.75, .5, 1, 'glide')
    key(a, 0, 3, 1.375, 'violet', 1.25)
    a.socket('tip', 'body', (0, 0, 13))
    return done(a)


def feeder():
    """Food goes in, a broth comes out, and two outlets give it. What matters is how much is left, so the tank is glass."""
    a, b = wand('feeder', '电力营养供应器')
    b.add(cube(-3, -2.25, -1.5, 3, 2.25, .5, D, base=3), cube(-3, -2.25, 6, 3, 2.25, 8, D, base=3), cube(-2, -1.25, .5, 2, 1.25, 6, 'green'))
    for x in (-3, 2):
        for y in (-2.25, 1.25):
            b.add(cube(x, y, .5, x + 1, y + 1, 6, S, base=3))
    for x in (-1.5, 1.5):
        b.add(cube(x - .75, -.75, 8, x + .75, .75, 9.5, B, base=2), cube(x - .375, -.375, 9.5, x + .375, .375, 11, 'hide', base=3))
    a.socket('tip', 'body', (0, 0, 11))
    return done(a)


def medic():
    """It waits, and when something is wrong it gives the shot. A white case, one needle behind a guard that slides back."""
    a, b = wand('medic', '电力生命维护仪', S)
    b.add(cube(-3, -1.75, -1.5, 3, 1.75, 6, S, base=2), cube(-3.25, -2, 5, 3.25, 2, 7, D, base=3), cube(-.75, 1.75, -.25, .75, 2, 4.25, R, base=4, plain=True), cube(-2.25, 1.75, 1.25, -.75, 2, 2.75, R, base=4, plain=True), cube(.75, 1.75, 1.25, 2.25, 2, 2.75, R, base=4, plain=True), cube(-.25, -.25, 7, .25, .25, 11.5, B, base=5))
    g = a.part('guard', parent='body', level=2, pivot=(0, 0, 7))
    g.add(ring(0, 0, 7, 11, 1.25, .625, T))
    g.drive('SNAP', 'move', (0, 0, -1), 2.5, 0, .2, 'snap')
    g.drive('SNAP', 'move', (0, 0, 1), 2.5, .6, 1, 'glide')
    a.socket('tip', 'body', (0, 0, 11.5))
    return done(a)


def field_unit():
    """Two rings turn against each other, and between them a sheet stands that takes the blow."""
    a, b = wand('field_unit', '电力伤害吸收仪')
    b.add(cube(-2, -2, -1.5, 2, 2, 3, A, base=3), cube(-.75, -.75, 3, .75, .75, 5, T, base=3), cube(-1.25, -1.25, 5, 1.25, 1.25, 7.5, 'amber'))
    for n, r, w, d in (('outer', 5, 1, 360), ('inner', 3.5, .875, -360)):
        p = a.part(n, parent='body', level=2, pivot=(0, 0, 6.25), kind='bit')
        p.add(ring(0, 0, 5.25, 7.25, r, w, T if n == 'outer' else C), *[rot(cube(-.75, r, 5.5, .75, r + .5, 7, D, base=3), 'z', 90 * i) for i in range(4) if n == 'outer'])
        p.drive('SPIN', 'turn', (0, 0, 1), d, 0, 1, 'line')
    a.socket('tip', 'body', (0, 0, 7.5))
    return done(a)


def freq():
    """A short wave set to one channel: a long rod, the number of the channel, a key."""
    a = Asset('freq', 1, '遥控器')
    b = a.part('body', pivot=(0, 0, 0))
    b.add(cube(-2.5, -1.25, -8, 2.5, 1.25, 5, A, base=3), cube(-2.75, -1.5, 4, 2.75, 1.5, 6, D, base=3), cube(-2.75, -1.5, -9, 2.75, 1.5, -7.5, D, base=3), cube(-1.75, 1.25, 0, 1.75, 1.5, 3.25, 'green', top=['GgGG', 'gGgG', 'GGgg']), cube(1.25, -.5, 6, 2.25, .5, 13, B, base=2), cube(1, -.75, 13, 2.5, .75, 14, D, base=3))
    for z in (-2, -4, -6):
        for x in (-1.25, 1.25):
            b.add(cube(x - .75, 1.25, z - .5, x + .75, 1.75, z + .5, T, base=4))
    a.socket('grip_r', 'body', (0, -.25, -4))
    a.socket('tip', 'body', (1.75, 0, 14))
    return done(a)


def armory_remote():
    """A call for the armory: two wings fold back and the antenna between them is free. Six bars for its six bays."""
    a, b = wand('armory_remote', '武装库遥控器', S)
    b.add(cube(-2.5, -1.25, -1.5, 2.5, 1.25, 5.5, S, base=2), cube(-1, -.75, 5.5, 1, .75, 8, D, base=3), cube(-.5, -.5, 8, .5, .5, 13, 'cyan'))
    for z in (-.25, 1.75, 3.75):
        for x in (-1.25, 1.25):
            b.add(cube(x - .875, 1.25, z - .375, x + .875, 1.5, z + .375, 'cyan'))
    p = a.part('wing_l', parent='body', level=2, pivot=(2.5, 0, 5.5))
    p.add(cube(.625, -1, 5.5, 2.75, 1, 12, S, base=3), cube(2.75, -.625, 5, 3.5, .625, 10, N, base=3))
    p.drive('SNAP', 'turn', (0, 1, 0), 45, 0, .25, 'clack')
    p.drive('SNAP', 'turn', (0, 1, 0), -45, .7, 1, 'glide')
    a.socket('tip', 'body', (0, 0, 13))
    return done(a)


def plunger():
    """The bar drives a rack, the rack a small generator: push it down hard and the current goes out along the wire. Two hands: one holds the box, the other pushes."""
    a = Asset('plunger', 1, '炸药引爆器')
    b = a.part('box', pivot=(0, 0, 0))
    b.add(cube(-4, -4.5, -4, 4, 3.5, 4, R, base=3), cube(-4.5, -5, -4.5, 4.5, -3.5, 4.5, D, base=3), cube(-4.5, 2.5, -4.5, 4.5, 4, 4.5, D, base=3), cube(-1.25, 4, -1.25, 1.25, 5, 1.25, T, base=3))
    b.add(cube(-6, -2.5, -1, -5, 1.5, 1, D, base=3), cube(-5, -2.5, -.75, -4, -1.75, .75, T, base=3), cube(-5, .75, -.75, -4, 1.5, .75, T, base=3))
    for x in (-2, 2):
        b.add(cube(x - .75, -1, 4, x + .75, .5, 5.5, C, base=3), cube(x - .25, -3.5, 5, x + .25, -1, 5.5, D, base=3))
    h = a.part('bar', parent='box', level=2, pivot=(0, 5, 0))
    h.add(cube(-.5, 0, -.5, .5, 10, .5, B, base=2), cube(-3.5, 9.5, -.875, 3.5, 11.25, .875, D, base=3), cube(-1, 9, -1, 1, 11.5, 1, T, base=3))
    h.drive('SNAP', 'move', (0, -1, 0), 4.5, .05, .35, 'slam')
    h.drive('SNAP', 'move', (0, 1, 0), 4.5, .6, 1, 'glide')
    a.socket('grip_r', 'box', (-5.5, -.5, 0))
    a.socket('grip_l', 'bar', (1.5, 10.25, 0))
    a.socket('tip', 'box', (0, 0, 5.5))
    return done(a)


def slab(name, title, mat):
    """Held up before the chest by both hands; its picture looks back."""
    a = Asset(name, 1, title)
    b = a.part('body', pivot=(0, 0, 0))
    for s in (1, -1):
        lo, hi = sorted((5 * s, 6.5 * s))
        b.add(cube(lo, -3, -1.25, hi, 2, 1.25, D, base=3))
    a.socket('grip_r', 'body', (-5.75, -.5, 0))
    a.socket('grip_l', 'body', (5.75, -.5, 0))
    return a, b


def trader():
    """The exchange comes in over the air and is drawn in bars: up is green, down is red."""
    a, b = slab('trader', '便携期货交易终端', N)
    b.add(cube(-5, -4, -1, 5, 4, 1, N, base=3), cube(-4.25, -2.5, -1.25, 4.25, 3.25, -1, 'void', plain=True), cube(-5.25, 3.75, -1.25, 5.25, 4.5, 1.25, T, base=3), cube(3, 4.5, -.5, 4, 8, .5, B, base=2))
    for i, (lo, hi, m) in enumerate(((-2, -.5, 'green'), (-1, .75, 'green'), (-.25, .5, 'ruby'), (-1.25, .25, 'ruby'), (-.5, 1.5, 'green'), (.75, 2.75, 'green'))):
        x = 3.5 - 1.4 * i                                                          # from his left to his right
        b.add(cube(x - .4375, lo, -1.5, x + .4375, hi, -1.25, m))
    for x in (-3, -1, 1, 3):
        b.add(cube(x - .625, -3.625, -1.375, x + .625, -2.875, -1, 'gold', base=3))
    a.socket('tip', 'body', (0, 0, 1))
    return done(a)


def core():
    """Eight cores that talk to each other, so nothing may stand between them: the light is the talk."""
    a, b = slab('core', '智能核心', A)
    b.add(cube(-2.5, -2.5, -2.5, 2.5, 2.5, 2.5, 'ruby'))
    for s in (1, -1):
        for y in (-4.5, 3.75):
            b.add(cube(min(3.5 * s, 5 * s), y, -4, max(3.5 * s, 5 * s), y + .75, 4, D, base=3))
        b.add(cube(min(4.25 * s, 5 * s), -3.75, -2.5, max(4.25 * s, 5 * s), 3.75, 2.5, D, base=3))
    for i, (x, y, z) in enumerate([(x, y, z) for x in (1, -1) for y in (1, -1) for z in (1, -1)]):
        p = a.part('core_%d' % i, parent='body', level=2, pivot=(2 * x, 2 * y, 2 * z), kind='bit')
        box = [sorted((.375 * s, 3.75 * s)) for s in (x, y, z)]
        p.add(cube(box[0][0], box[1][0], box[2][0], box[0][1], box[1][1], box[2][1], A, base=2 + i % 3))
        p.drive('SPIN', 'move', (x * .577, y * .577, z * .577), .3 if x * y * z > 0 else -.3, 0, 0, 'wave')
    a.socket('tip', 'body', (0, 0, 4))
    return done(a)


def card(name, title, mat, base=3):
    a = Asset(name, 1, title)
    b = a.part('card', pivot=(0, 0, 0))
    b.add(cube(-3, -.25, -4, 3, .25, 5, mat, base=base), cube(-3.125, -.375, -4.5, 3.125, .375, -3.5, D, base=3))
    a.socket('grip_r', 'card', (0, 0, -3.5))
    a.socket('tip', 'card', (0, 0, 5.5))
    return a, b


def settings_card():
    """A chip and the contacts that reach it."""
    a, b = card('settings_card', '机器设置卡', N)
    b.add(cube(-1.5, .25, -1.5, 1.5, .5, 1.5, D, base=3), *[cube(x - .3125, .25, 2.5, x + .3125, .4375, 5.25, 'cyan') for x in (-2.1, -.7, .7, 2.1)], *[cube(x - .1875, .25, 1.5, x + .1875, .375, 2.5, C, base=3) for x in (-.7, .7)])
    return done(a)


def reactor_card():
    """It holds a plan of the chamber, so the plan is on it: nine columns are too fine for a hand, four are not."""
    a, b = card('reactor_card', '反应堆配置卡', D)
    for i, row in enumerate(('G.G.', '.GG.', '.GG.', 'G.G.')):
        for k, c in enumerate(row):
            b.add(cube(-2.5 + 1.3125 * k, .25, -2.5 + 1.75 * i, -1.4375 + 1.3125 * k, .5, -1.125 + 1.75 * i, 'green' if c == 'G' else T, base=4) if c == 'G' else cube(-2.5 + 1.3125 * k, .25, -2.5 + 1.75 * i, -1.4375 + 1.3125 * k, .4375, -1.125 + 1.75 * i, T, base=3))
    return done(a)


def id_card():
    """Who it is, and the same for a machine to read."""
    a, b = card('id_card', 'ID 卡', S, 2)
    b.add(cube(.25, .25, 1, 2.5, .4375, 4.5, N, base=4, plain=True), cube(.75, .4375, 1.5, 2, .5625, 2.5, D, base=3, plain=True), cube(.9375, .4375, 2.5, 1.8125, .5625, 3.75, 'hide', base=4, plain=True), cube(-2.5, .25, 3.5, -.25, .375, 4.25, D, base=3, plain=True), cube(-2.5, .25, 2, -.75, .375, 2.75, T, base=3, plain=True))
    b.add(*[cube(x, .25, -2.75, x + w, .375, -.5, D, base=2, plain=True) for x, w in ((-2.5, .5), (-1.625, .25), (-1, .75), (.125, .25), (.75, .5), (1.625, .875))])
    return done(a)


def blackbox():
    """Nothing in it moves, and the case is thicker than what it keeps. Orange, so that it is found; the cylinder in front calls until it is."""
    a = Asset('blackbox', 1, '反应堆黑匣子')
    b = a.part('box', pivot=(0, 0, 0))
    b.add(cube(-3.5, -10, -5, 3.5, -3, 5, O, base=3), cube(-4, -10.5, -5.5, 4, -8.75, 5.5, O, base=2), cube(-4, -4.25, -5.5, 4, -2.5, 5.5, O, base=4), *[cube(-4, -8.75, z, 4, -4.25, z + 1.25, D, base=3) for z in (-4, 2.75)])
    b.add(cube(-.75, -.75, -3, .75, .75, 3, D, base=3), cube(-.5, -2.5, -4, .5, .5, -3, T, base=3), cube(-.5, -2.5, 3, .5, .5, 4, T, base=3))
    b.add(cube(-2, -8, 5, 2, -7, 6.5, T, base=3), cube(-3, -7, 5.5, 3, -5, 7.5, B, base=2), cube(-3.5, -7.25, 5.25, -3, -4.75, 7.75, D, base=3), cube(3, -7.25, 5.25, 3.5, -4.75, 7.75, D, base=3))
    a.socket('grip_r', 'box', (0, 0, 0))
    a.socket('tip', 'box', (0, -6, 7.5))
    return done(a)


def pollen_loop():
    """A loop takes up pollen of one plant and leaves it on the next. Thin, because a flower is."""
    a = Asset('pollen_loop', 1, '修改器')
    b = a.part('body', pivot=(0, 0, 0))
    b.add(cube(-1, -1, -9, 1, 1, -1, D, base=3), cube(-1.25, -1.25, -10, 1.25, 1.25, -8.5, 'gold', base=3), cube(-1.25, -1.25, -2, 1.25, 1.25, -.5, 'gold', base=3), cube(-.375, -.375, -.5, .375, .375, 7, B, base=2))
    for x0, x1, z0, z1 in ((-2.25, 2.25, 7, 7.75), (-2.25, 2.25, 11, 11.75), (-2.25, -1.5, 7.75, 11), (1.5, 2.25, 7.75, 11)):
        b.add(cube(x0, -.375, z0, x1, .375, z1, B, base=3))
    for x, z, m in ((-1.375, 8, 'gold'), (.125, 8.5, R), (-.875, 9.875, 'foam')):
        b.add(cube(x, -.25, z, x + 1.25, .5, z + 1.25, m, base=4))
    a.socket('grip_r', 'body', (0, 0, -5))
    a.socket('tip', 'body', (0, 0, 11.75))
    return done(a)


def make():
    return [meter(), area_scanner(), od_scanner(), windmeter(), compass(), crop_analyzer(), wireless(), tesu_link(), feeder(), medic(), field_unit(), freq(), armory_remote(), plunger(), trader(), core(), settings_card(), reactor_card(), id_card(), blackbox(), pollen_loop()]
