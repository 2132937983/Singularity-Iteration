"""What sends something out. Three rifles push a packet of energy along an open rail, with one coil, with two, with three; two guns squeeze a gas until it glows; one
lets two rings answer a crystal and sends nothing at all; one blows; one is a pipe open at both ends. Each shows what it does it with, and nothing else."""
from hard import *
from block import cube
from _pal import done, lit, ring, stock

A, D, T, F, C, B, O = 'plate', 'dark', 'titan', 'steel', 'copper', 'bright', 'orange'


def coil(z0, z1, r=3, y=1.25):
    """Copper between two cheeks, open in the middle."""
    return ring(0, y, z0 + .75, z1 - .75, r, r - 1.5, C) + ring(0, y, z0, z0 + .75, r + .5, r - 1, D) + ring(0, y, z1 - .75, z1, r + .5, r - 1, D)


def rails(z0, z1, longer=2):
    return cube(-1, -1.25, z0, 1, .25, z1, D, base=3) + cube(-1, 2.25, z0, 1, 3.75, z1 - longer, D, base=3)


def packet(a, parent, mat, z, n=3):
    """What lies ready in the breech; after a shot the gap is empty for a moment."""
    p = a.part('packet', parent=parent, level=2, pivot=(0, 1.25, z))
    p.add(cube(-.75, .5, z, .75, 2, z + n, mat))
    p.drive('KICK', 'grow', (1, 1, 1), -1, .1, .5, 'line')


def electric_rifle():
    """One coil. So it is short, and the coil is the largest thing on it."""
    a = Asset('electric_rifle', 1, '电力激光步枪')
    b = a.part('body', pivot=(0, 0, 0))
    b.add(cube(-2.25, -2, -9, 2.25, 3.25, 1, F, base=3), cube(-1.75, -3, -12.5, 1.75, 2.5, -9, D, base=3), cube(-2.25, -3.75, -13.75, 2.25, 3, -12.5, T, base=3), rails(1, 17))
    b.add(coil(6, 11.5), cube(-1.5, -1.75, 15.5, 1.5, .5, 18, F, base=3))
    s = a.part('slide', parent='body', level=2, pivot=(0, 4, -3))
    s.add(cube(-1.75, 3.25, -8, 1.75, 4.75, 1.5, A, base=3), cube(-.75, 4.75, -7.25, .75, 5.5, -5.25, D, base=3), cube(-.75, 4.75, -.5, .75, 5.5, .75, D, base=3))
    s.drive('KICK', 'move', (0, 0, -1), 3.25, 0, 1, 'line')
    c = a.part('battery', parent='body', level=2, pivot=(0, -2, -1))
    c.add(cube(-1.75, -6.75, -2.5, 1.75, -2, 2, A, base=3), cube(-2, -7.5, -2.75, 2, -6.5, 2.25, T, base=3), cube(-1.875, -5.5, -1, 1.875, -3, .5, 'green'))
    packet(a, 'body', 'green', 2)
    stock(a, 'body', -7.5)
    a.socket('grip_l', 'battery', (0, -4.5, -.25))
    a.socket('tip', 'body', (0, 1.25, 18))
    return done(a)


def advanced_rifle():
    """Two coils hand it on; the second is smaller and quicker. What they need in one moment waits in three capacitors on its back."""
    a = Asset('advanced_rifle', 1, '进阶电力激光步枪')
    b = a.part('body', pivot=(0, 0, 0))
    b.add(cube(-2.25, -2, -10, 2.25, 3.25, 2, F, base=3), cube(-1.25, 1, -15, 1.25, 3, -10, D, base=3), cube(-1.25, -3.25, -13.5, 1.25, -1.5, -10, D, base=3), cube(-1.75, -4, -15.5, 1.75, 3.5, -13.5, T, base=3), rails(2, 20.5, 1.5))
    b.add(coil(3.5, 8.5, 3.25), coil(11.5, 15.5, 2.75), cube(-1.5, -1.75, 19, 1.5, .5, 21.5, F, base=3))
    b.add(cube(-2, 3.25, -9.5, 2, 4.25, 1, D, base=3))
    for z in (-8.5, -5.25, -2):
        b.add(cube(-1.25, 4.25, z, 1.25, 7.25, z + 2.25, 'silver', base=2), cube(-1.375, 4.75, z + .75, 1.375, 6.5, z + 1.5, 'ice'), cube(-.5, 7.25, z + .625, .5, 7.75, z + 1.625, C, base=3))
    s = a.part('slide', parent='body', level=2, pivot=(0, 1, -3))
    for x in (1, -1):
        s.add(cube(min(2.25 * x, 3.25 * x), .5, -8, max(2.25 * x, 3.25 * x), 2.5, 2.5, A, base=3))
    s.drive('KICK', 'move', (0, 0, -1), 3, 0, 1, 'line')
    g = a.part('foregrip', parent='body', level=2, pivot=(0, -2, 0))
    g.add(cube(-1, -6.5, -1, 1, -2, 1.25, D, base=3), cube(-1.25, -7.25, -1.25, 1.25, -6, 1.5, T, base=2))
    packet(a, 'body', 'ice', 3)
    stock(a, 'body', -8.5)
    a.socket('grip_l', 'foregrip', (0, -4.25, .25))
    a.socket('tip', 'body', (0, 1.25, 21.5))
    return done(a)


def tactical_rifle():
    """Three coils get hot. The iridium under the barrel leads the heat to the front and is ground to a blade there; the plates along the sides turn out when that is not enough."""
    a = Asset('tactical_rifle', 1, '铱制刺刀战术激光步枪')
    b = a.part('body', pivot=(0, 0, 0))
    b.add(cube(-2.25, -2.25, -10, 2.25, 3.5, 3, A, base=3), cube(-1.5, -2.5, -14, 1.5, 2.75, -10, D, base=3), cube(-2, -3.75, -15.25, 2, 3.25, -14, T, base=3), rails(3, 22.5, 1))
    b.add(coil(4, 7.5, 3.25), coil(9.5, 12.75, 3), coil(14.75, 17.75, 2.75))
    b.add(cube(-1, 3.5, -8, 1, 4.75, 1.5, D, base=3), cube(-1.5, 4.75, -6, 1.5, 7, -1.5, A, base=3), cube(-1, 5.25, -1.5, 1, 6.5, -1.25, 'ice'))
    k = a.part('blade', parent='body', level=2, pivot=(0, -3, 5))
    k.add(cube(-.75, -4.25, 2, .75, -2, 19, 'iridium', base=2), cube(-.5, -5.25, 9, .5, -4.25, 20, 'iridium', base=4), cube(-.5, -4.25, 19, .5, -2, 23.5, 'iridium', base=3), cube(-.5, -3.5, 23.5, .5, -2, 26.5, 'iridium', base=4), cube(-1.25, -3.5, 1, 1.25, -1.75, 4, D, base=3))
    f = a.part('fin_l', parent='body', level=2, pivot=(2.25, 3, 0))
    f.add(lit(cube(2.25, -1.75, -8.5, 3, 3.25, 2, A, base=3)), *[cube(3, -1.25, z, 3.5, 2.75, z + 1, C, base=3) for z in (-7.75, -5.75, -3.75, -1.75, .25)])
    f.drive('HEAT', 'turn', (0, 0, 1), 67.5, .15, .8, 'glide')
    g = a.part('foregrip', parent='body', level=2, pivot=(0, -2, -2))
    g.add(cube(-1, -6.75, -2.5, 1, -2.25, -.25, D, base=3), cube(-1.25, -7.5, -2.75, 1.25, -6.25, 0, T, base=2))
    packet(a, 'body', 'ice', 4)
    stock(a, 'body', -8.5)
    a.socket('grip_l', 'foregrip', (0, -4.5, -1.5))
    a.socket('tip', 'body', (0, 1.25, 22.5))
    return done(a)


def plasma_gun():
    """A gas in a cage of three rings. They close one after the other, and what is between them has to get hotter; the first one that opens lets it out."""
    a = Asset('plasma_gun', 1, '电力等离子枪')
    b = a.part('body', pivot=(0, 0, 0))
    b.add(cube(-2.5, -2, -9, 2.5, 3, 2, A, base=3), cube(-3, -2.5, 1.5, 3, 4.5, 3.5, T, base=3), cube(-2, -3, -12, 2, 1.5, -9, D, base=3))
    b.add(cube(-2, 3, -12, 2, 7, -1, 'teal', base=3), cube(-2.25, 2.75, -10.5, 2.25, 7.25, -9.25, D, base=3), cube(-2.25, 2.75, -4, 2.25, 7.25, -2.75, D, base=3), cube(-1, 4, -1, 1, 6, 1.5, T, base=3), cube(-.75, 3.5, 1, .75, 5.5, 2.5, T, base=3))
    for x in (-1, 1):                                                              # four rods carry the cage and the pole at its end
        for y in (-2, 4.25):
            b.add(cube(x * 3.25 - .375, y - .375, 3, x * 3.25 + .375, y + .375, 15, D, base=3))
    b.add(ring(0, 1.125, 14, 16.5, 4.25, 1.75, T))
    p = a.part('plasma', parent='body', level=2, pivot=(0, 1.125, 8.75))
    p.add(cube(-1.25, -.125, 5, 1.25, 2.375, 12.5, 'green'), cube(-1.75, -.625, 7, 1.75, 2.875, 10.5, 'green'))
    p.drive('KICK', 'grow', (1, 1, 1), -.9, .1, .9, 'line')
    for i, z in enumerate((4.5, 7.75, 11)):
        r = a.part('ring_%d' % i, parent='body', level=2, pivot=(0, 1.125, z + .875))
        r.add(ring(0, 1.125, z, z + 1.75, 5, 1.25, C), ring(0, 1.125, z + .375, z + 1.375, 5.375, .75, D))
        r.drive('DRAW', 'grow', (1, 1, 0), -.28, .1 + .28 * i, .42 + .28 * i, 'glide')
    g = a.part('foregrip', parent='body', level=2, pivot=(0, -2, -1))
    g.add(cube(-1, -6.5, -2, 1, -2, .25, D, base=3), cube(-1.25, -7.25, -2.25, 1.25, -6, .5, T, base=2))
    stock(a, 'body', -7.75)
    a.socket('grip_l', 'foregrip', (0, -4.25, -1))
    a.socket('tip', 'body', (0, 1.125, 16.5))
    return done(a)


def plasma_launcher():
    """Four rings as heavy as anvils sit on a silver barrel. They draw back and push the charge together before them, and they go with it when it leaves."""
    a = Asset('plasma_launcher', 1, '等离子发射器')
    b = a.part('body', pivot=(0, 0, 0))
    b.add(ring(0, 1, -5, 19, 2.75, 1, B, base=2), cube(-1.75, -.75, -5, 1.75, 2.75, -4, D, base=3), cube(-4, -3, -11, 4, 5, -5, A, base=3), cube(-4.5, -3.5, -12.25, 4.5, 5.5, -11, D, base=3), cube(-4.5, -3.5, -6, 4.5, 5.5, -4.5, T, base=3))
    b.add(ring(0, 1, 18, 21, 3.75, 1.25, T))
    b.add(cube(-1.5, 5.5, -10, 1.5, 7, -8.5, D, base=3), cube(-1.5, 5.5, -2, 1.5, 7, -.5, D, base=3), cube(-1, 7, -10, 1, 8.5, -.5, D, base=3), cube(-1.25, 3.5, -2.5, 1.25, 6, 0, T, base=3))
    for s in (-1, 1):
        lo, hi = sorted((4 * s, 6.25 * s))
        b.add(cube(lo, -1.5, -11.5, hi, 2.75, -4, 'teal', base=3), cube(lo + .25 * (s < 0), -1.75, -9.5, hi + .25 * (s > 0), 3, -8.5, D, base=3))
    p = a.part('charge', parent='body', level=2, pivot=(0, 1, 4))
    p.add(cube(-1.5, -.5, -3.5, 1.5, 2.5, 17, 'green'))
    p.drive('KICK', 'grow', (1, 1, 1), -.85, .1, .9, 'line')
    for i in range(4):
        z = 1.5 + 4 * i
        r = a.part('ring_%d' % i, parent='body', level=2, pivot=(0, 1, z + 1))
        r.add(ring(0, 1, z, z + 2.5, 4.5, 1.75, F), ring(0, 1, z + .625, z + 1.875, 5, .625, C))
        r.drive('DRAW', 'move', (0, 0, -1), .25 + 1.25 * i, .1, .9, 'glide')
        r.drive('KICK', 'move', (0, 0, 1), 1.5 + .5 * i, 0, 1, 'line')
    g = a.part('foregrip', parent='body', level=2, pivot=(0, -3, -2))
    g.add(cube(-.75, -3, -3.25, .75, -1.5, -.75, T, base=2), cube(-1, -7, -3, 1, -2.75, -1, D, base=3), cube(-1.25, -7.75, -3.25, 1.25, -6.5, -.5, T, base=2))
    stock(a, 'body', -8, -3, -8.5)
    a.socket('grip_l', 'foregrip', (0, -5, -2))
    a.socket('tip', 'body', (0, 1, 21))
    return done(a)


def disruptor():
    """Nothing leaves it, so it has no barrel: a fork holds a crystal between two rings that turn against each other. When the crystal answers, what it points at comes apart."""
    a = Asset('disruptor', 1, '先进速子裂解枪')
    y = 1
    b = a.part('body', pivot=(0, 0, 0))
    b.add(cube(-2.5, -2, -10, 2.5, 4, 3, A, base=3), cube(-3, -2.75, -13, 3, 4.75, -9, D, base=3), cube(-3, -2.75, 1, 3, 4.75, 4, D, base=3), cube(-1, y - 1, 4, 1, y + 1, 5.5, 'iridium', base=3))
    for s in (1, -1):                                                              # the fork
        f = lambda a0, a1: (y + min(a0 * s, a1 * s), y + max(a0 * s, a1 * s))
        for y0, y1, z0, z1, x, m in ((2.5, 5, 3, 6, 2, A), (4.75, 6.5, 4.5, 17, 1.5, A), (3.75, 6, 16, 18.5, 1, 'iridium'), (6.5, 7.25, 7, 14, .75, T)):
            lo, hi = f(y0, y1)
            b.add(cube(-x, lo, z0, x, hi, z1, m, base=3))
    b.add(cube(-1, 4, -8, 1, 6, -6.5, T, base=3), cube(-1, 4, -1, 1, 6, .5, T, base=3), cube(-1, 6, -8.5, 1, 7.25, 1, D, base=3))
    c = a.part('crystal', parent='body', level=2, pivot=(0, y, 11.5))
    c.add(rot(cube(-1.25, y - 1.25, 8.5, 1.25, y + 1.25, 14.5, 'violet') + cube(-.75, y - .75, 7, .75, y + .75, 16, 'violet'), 'z', 45, (0, y, 11.5)))
    c.drive('KICK', 'grow', (1, 1, 0), .5, 0, 1, 'line')
    for n, z, r, d in (('a', 8.75, 3.25, 360), ('b', 12.5, 3, -360)):
        h = a.part('ring_' + n, parent='body', level=2, pivot=(0, y, z + .75), kind='bit')
        h.add(ring(0, y, z, z + 1.5, r, .875, 'iridium'), *[rot(cube(-.5, y + r, z + .25, .5, y + r + .75, z + 1.25, 'violet'), 'z', 90 * i, (0, y, z)) for i in range(4)])
        h.drive('SPIN', 'turn', (0, 0, 1), d, 0, 1, 'line')
    g = a.part('foregrip', parent='body', level=2, pivot=(0, -2, -1))
    g.add(cube(-1, -6.5, -2, 1, -2, .25, D, base=3), cube(-1.25, -7.25, -2.25, 1.25, -6, .5, T, base=2))
    stock(a, 'body', -8)
    a.socket('grip_l', 'foregrip', (0, -4.25, -1))
    a.socket('tip', 'body', (0, y, 16))
    return done(a)


def air_cannon():
    """It draws in air behind, holds it between four plates and lets it go at once. The plates open while it fills: they are as wide as the blast will be."""
    a = Asset('air_cannon', 1, '等离子空气炮')
    y = 1
    b = a.part('drum', pivot=(0, 0, 0))
    b.add(ring(0, y, -7, 4, 5, 1.5, O), ring(0, y, -8.5, -6.5, 5.75, 1.25, D), ring(0, y, 3, 5.5, 5.5, 1.5, D), cube(-1.25, y - 1.25, -6, 1.25, y + 1.25, 5, D, base=3))
    b.add(cube(-3.5, y - .5, 1, 3.5, y + .5, 2, T, base=3), cube(-.5, y - 3.5, 1, .5, y + 3.5, 2, T, base=3))
    b.add(cube(-.75, y - .75, 5, .75, y + .75, 12, 'ice'), cube(-1, y - 1, 11.5, 1, y + 1, 13, T, base=3))
    b.add(cube(-1.25, 6.75, -5.5, 1.25, 8, -4, D, base=3), cube(-1.25, 6.75, 1.5, 1.25, 8, 3, D, base=3), cube(-1, 8, -6, 1, 9.25, 3.5, D, base=3))
    f = a.part('fan', parent='drum', level=2, pivot=(0, y, -6), kind='bit')
    f.drive('SPIN', 'turn', (0, 0, 1), 360, 0, 1, 'line')
    f.add(cube(-1.5, y - 1.5, -8, 1.5, y + 1.5, -6, T, base=3), *[rot(rot(cube(-.25, y + 1.25, -7.75, .25, y + 3.375, -5.25, B, base=3), 'y', 45, (0, y, -6.5)), 'z', 45 * i, (0, y, 0)) for i in range(8)])
    for i in range(4):
        at = lambda *p: tuple(turn('z', 90 * i) @ np.array(p, float) + np.array([0, y, 0]))
        p = a.part('plate_%d' % i, parent='drum', level=2, pivot=at(0, 5, 5))
        p.add(rot(cube(-2.5, y + 2.75, 5.25, 2.5, y + 4.25, 10, A, base=3) + cube(-2.25, y + 2.5, 10, 2.25, y + 4, 14, A, base=3) + cube(-2, y + 2.25, 5.5, 2, y + 2.75, 13, C, base=3) + cube(-1, y + 4.25, 5, 1, y + 5.25, 9, T, base=3), 'z', 90 * i, (0, y, 0)))
        p.drive('DRAW', 'turn', tuple(turn('z', 90 * i) @ np.array([1., 0, 0])), -37.5, 0, 1, 'glide')
        p.drive('KICK', 'turn', tuple(turn('z', 90 * i) @ np.array([1., 0, 0])), -22.5, 0, 1, 'line')
    g = a.part('foregrip', parent='drum', level=2, pivot=(0, -4, 2))
    g.add(cube(-1, -8.5, 2.75, 1, -4.25, 5, D, base=3), cube(-1.25, -9.25, 2.5, 1.25, -8, 5.25, T, base=2))
    stock(a, 'drum', -5.25, -4, -9.5)
    a.socket('grip_l', 'foregrip', (0, -6.5, 4))
    a.socket('tip', 'drum', (0, y, 13))
    return done(a)


def launcher():
    """A pipe, open before and behind: what goes out behind carries the kick, so the arms have none. After a shot its rear swings aside, and the next one slides in."""
    a = Asset('launcher', 1, '电力火箭筒')
    y = 6
    t = a.part('tube', pivot=(0, 0, 0))
    t.add(ring(0, y, -9, 15, 3, 1, A), ring(0, y, 14, 17, 3.75, 1.5, D), ring(0, y, 4.5, 6.5, 3.5, .75, T), ring(0, y, -4, -2, 3.5, .75, T))
    t.add(cube(3, y + .5, 0, 5, y + 3.25, 4.5, D, base=3), cube(3.25, y + 1, 4.5, 4.75, y + 2.75, 4.75, 'amber'), cube(3.25, y + 1, -1, 4.75, y + 2.75, 0, T, base=3))
    b = a.part('breech', parent='tube', level=2, pivot=(-3.25, y, -9))             # away from the face
    b.add(ring(0, y, -15, -9, 3.25, 1.25, O), ring(0, y, -17.5, -15, 4, 1.5, D), cube(-4, y - 1.25, -10, -2.75, y + 1.25, -8, T, base=3))
    b.drive('SNAP', 'turn', (0, 1, 0), 112.5, .08, .28, 'glide')
    b.drive('SNAP', 'turn', (0, 1, 0), -112.5, .74, .92, 'clack')
    r = a.part('round', parent='tube', level=2, pivot=(0, y, 0))
    r.add(cube(-1.75, y - 1.75, -6, 1.75, y + 1.75, 14, 'silver', base=2), cube(-1.75, y - 1.75, 14, 1.75, y + 1.75, 18, 'red', base=3), cube(-1, y - 1, 18, 1, y + 1, 20, 'red', base=4))
    r.drive('SNAP', 'grow', (1, 1, 1), -1, 0, .01, 'line')
    r.drive('SNAP', 'move', (0, 0, -1), 24, .01, .05, 'line')
    r.drive('SNAP', 'grow', (1, 1, 1), 1, .30, .36, 'line')
    r.drive('SNAP', 'move', (0, 0, 1), 24, .36, .72, 'glide')
    g = a.part('handles', parent='tube', level=2, pivot=(0, 3, 0))
    g.add(cube(-1, -3, -2, 1, 2.5, .5, D, base=3), cube(-1.25, -3.75, -2.25, 1.25, -2.5, .75, T, base=2), cube(-1.5, 2, -3, 1.5, 3, 3, T, base=2), cube(-.5, 0, .5, .5, 2, 2.5, T, base=2))
    g.add(cube(-1, -2, 7, 1, 2.5, 9.25, D, base=3), cube(-1.25, -2.75, 6.75, 1.25, -1.5, 9.5, T, base=2), cube(-1.5, 2, 6, 1.5, 3, 10.5, T, base=2), cube(-2, 2, -9, 2, 3, -6, D, base=3))
    a.socket('grip_r', 'handles', (0, -.25, -.75))
    a.socket('grip_l', 'handles', (0, .25, 8.25))
    a.socket('tip', 'tube', (0, y, 17))
    a.socket('root', 'breech', (0, y, -17.5), (0, 0, -1))
    return done(a)


def make():
    return [electric_rifle(), advanced_rifle(), tactical_rifle(), plasma_gun(), plasma_launcher(), disruptor(), air_cannon(), launcher()]
