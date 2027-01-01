"""What is carried and set down, thrown, sprayed or rolled on."""
from hard import *
from block import cube
from _pal import done, lit, ring, stock

A, D, T, F, C, B, O, L, R = 'plate', 'dark', 'titan', 'steel', 'copper', 'bright', 'orange', 'lead', 'red'


def rocket():
    """Its fuel burns from behind; the fins stand in the wind and keep the head ahead. So: a white tube, a red head, four fins at the very end."""
    a = Asset('rocket', 1, '火箭弹')
    b = a.part('body', pivot=(0, 0, 0))
    b.add(cube(-1.75, -1.75, -5, 1.75, 1.75, 5, 'silver', base=2), cube(-2, -2, -6, 2, 2, -4.5, D, base=3), cube(-1.25, -1.25, -7.5, 1.25, 1.25, -6, T, base=3), cube(-2, -2, 3.5, 2, 2, 5, D, base=3))
    b.add(cube(-1.75, -1.75, 5, 1.75, 1.75, 7.5, R, base=3), cube(-1.25, -1.25, 7.5, 1.25, 1.25, 9.5, R, base=3), cube(-.5, -.5, 9.5, .5, .5, 11, B, base=3))
    for i in range(4):
        b.add(rot(cube(-.375, 1.75, -7, .375, 4.75, -3.5, R, base=3) + cube(-.375, 1.75, -3.5, .375, 3.25, -1.5, R, base=3), 'z', 90 * i))
    a.socket('grip_r', 'body', (0, 0, -1))
    a.socket('tip', 'body', (0, 0, 11))
    a.socket('root', 'body', (0, 0, -7.5), (0, 0, -1))
    return done(a)


def sticks(a):
    b = a.part('sticks', pivot=(0, 0, 0))
    for x, y in ((-1.25, -1.25), (1.25, -1.25), (0, 1)):
        b.add(cube(x - 1.125, y - 1.125, -4.5, x + 1.125, y + 1.125, 4.5, R, base=3), cube(x - .875, y - .875, 4.5, x + .875, y + .875, 5, 'hide', base=4))
    f = a.part('fuse', parent='sticks', level=2, pivot=(0, 1, 5))
    f.add(cube(-.375, .625, 5, .375, 1.375, 7, 'foam', base=3), cube(-.375, 1.375, 6.25, .375, 3.5, 7, 'foam', base=3))
    s = a.part('spark', parent='fuse', level=2, pivot=(0, 3.5, 6.625))             # it is lit when it leaves the hand, not before
    s.add(cube(-.5, 3.5, 6.125, .5, 4.25, 7.125, 'amber'))
    s.drive('OPEN', 'grow', (1, 1, 1), -1, 1, 0, 'line')
    return b


def dynamite():
    """Three sticks, one fuse. The cord that holds them is all there is to it."""
    a = Asset('dynamite', 1, '炸药')
    b = sticks(a)
    for z in (-2.75, 1.75):
        b.add(cube(-2.625, -2.625, z, 2.625, .25, z + 1, D, base=3), cube(-1.375, .25, z, 1.375, 2.375, z + 1, D, base=3))
    a.socket('grip_r', 'sticks', (0, -.25, -.5))
    a.socket('tip', 'sticks', (0, 1, 5))
    return done(a)


def sticky_dynamite():
    """The same three sticks in a coat of rubber resin; it hangs out at the corners, and that is where it takes hold."""
    a = Asset('sticky_dynamite', 1, '粘性炸药')
    b = sticks(a)
    b.add(cube(-2.75, -2.75, -2.5, 2.75, .25, 2.5, 'foam', base=3), cube(-1.5, .25, -2.5, 1.5, 2.5, 2.5, 'foam', base=3))
    for x, y, z, h in ((-2.5, -2, -2, 1.5), (1.25, -2, 1, 2), (-.5, -2.25, -.25, 1.25), (1.375, -1.75, -2.75, 1)):
        b.add(cube(x, y - h - .75, z, x + 1.25, y, z + 1.25, 'resin', base=3))
    for z in (-1.75, .75):
        b.add(cube(-3.5, -1.75, z, -2.75, -.25, z + 1.25, 'resin', base=3), cube(2.75, -2, z + .25, 3.5, -.5, z + 1.25, 'resin', base=3))
    a.socket('grip_r', 'sticks', (0, -.25, -.5))
    a.socket('tip', 'sticks', (0, 1, 5))
    return done(a)


def sprayer():
    """Foam is thick: it needs pressure and a wide mouth. The bottle hangs under the gun, the plunger valve sits on the line between the two, and the mouth opens in two steps."""
    a = Asset('sprayer', 1, 'CF喷枪')
    b = a.part('body', pivot=(0, 0, 0))
    b.add(cube(-1.75, -1.5, -8, 1.75, 2.25, 4, F, base=3), cube(-2.25, -2, -9.5, 2.25, 2.75, -7.5, D, base=3), cube(-2.25, -2, 1.5, 2.25, 2.75, 3.5, D, base=3), cube(-1.25, -1, 4, 1.25, 1.75, 8, T, base=3))
    b.add(ring(0, .375, 7.5, 10.5, 2.5, 1, O), ring(0, .375, 10.5, 13.5, 3.75, 1, O), cube(-1.5, -1.125, 9.75, 1.5, 1.875, 10, 'foam', base=3))
    c = a.part('bottle', parent='body', level=2, pivot=(0, -2, 0))
    c.add(cube(-1, -3, -2, 1, -1.5, .5, T, base=3), cube(-2.75, -9.5, -3.5, 2.75, -3, 2, 'foam', base=3), cube(-3, -10.5, -3.75, 3, -9, 2.25, O, base=3), cube(-3, -4, -3.75, 3, -2.75, 2.25, O, base=3))
    v = a.part('valve', parent='body', level=2, pivot=(0, 3, -1))
    v.add(cube(-.75, 2, -3, .75, 4, -1.5, B, base=3), cube(-1.25, 3.75, -3.5, 1.25, 4.75, 3, D, base=3))
    v.drive('USE', 'move', (0, -1, 0), 1, 0, 1, 'snap')
    stock(a, 'body', -7)
    a.socket('grip_l', 'body', (0, 1, 5.5))
    a.socket('tip', 'body', (0, .375, 13.5))
    return done(a)


def painter():
    """A drum that takes up paint and gives it off where it turns. It is held at one end only, so the wire goes round it."""
    a = Asset('painter', 1, '刷子')
    b = a.part('handle', pivot=(0, 0, 0))
    b.add(cube(-1.25, -1.25, -10, 1.25, 1.25, -2.5, D, base=3), cube(-1.5, -1.5, -11, 1.5, 1.5, -9.5, O, base=3), cube(-1.5, -1.5, -3.5, 1.5, 1.5, -2, O, base=3))
    b.add(cube(-.5, -.5, -2, .5, .5, 2, B, base=2), cube(-.5, -.5, 2, 6, .5, 3, B, base=2), cube(5, -.5, 3, 6, .5, 8, B, base=2), cube(4, -.5, 7, 5, .5, 8, B, base=2))
    r = a.part('roller', parent='handle', level=2, pivot=(0, 0, 7.5), kind='bit')
    for h, d in ((2.25, 1.25), (1.25, 2.25), (1.75, 1.75)):                         # as round as a block gets
        r.add(cube(-4.5, -h, 7.5 - d, 3.75, h, 7.5 + d, 'dye', base=3, plain=True))
    r.add(cube(-5, -.75, 6.75, 4.25, .75, 8.25, T, base=3))
    r.drive('SNAP', 'turn', (1, 0, 0), -450, .1, .95, 'glide')
    a.socket('grip_r', 'handle', (0, 0, -6.5))
    a.socket('tip', 'handle', (0, 0, 10))
    return done(a)


def lighter():
    """A spark between two poles sets a gas alight, and the light stays where it is put. So the lamp is the muzzle: two poles in a bottle of glass."""
    a = Asset('lighter', 1, '电力光源产生器')
    b = a.part('body', pivot=(0, 0, 0))
    b.add(cube(-1.75, -1, -7, 1.75, 2.5, 1, O, base=3), cube(-2.25, -1.5, -8, 2.25, 3, -6, D, base=3), cube(-2.25, -1.5, .5, 2.25, 3, 2.5, D, base=3), cube(-.75, 2.5, -5, .75, 3.5, -.5, D, base=3))
    b.add(cube(-.5, 1.5, 2.5, .5, 2.25, 5, B, base=3), cube(-.5, -.75, 2.5, .5, 0, 5, B, base=3), ring(0, .75, 8, 9.25, 2.5, 1, T))
    for x in (-2, 1.5):
        b.add(cube(x, -1.25, 2.5, x + .5, -.75, 8, T, base=3), cube(x, 2.25, 2.5, x + .5, 2.75, 8, T, base=3))
    e = a.part('light', parent='body', level=2, pivot=(0, .75, 6))
    e.add(cube(-.75, 0, 4.5, .75, 1.5, 7.5, 'amber'))
    e.drive('SNAP', 'grow', (1, 1, 1), .8, 0, .12, 'snap')
    e.drive('SNAP', 'grow', (1, 1, 1), -.8, .3, 1, 'glide')
    stock(a, 'body', -5.5, -1, -7)
    a.socket('tip', 'body', (0, .75, 9.25))
    return done(a)


def obscurator():
    """A camera that wears what it has seen. Four plates shut before the lens; a click draws them apart, and behind them it is black."""
    a = Asset('obscurator', 1, '遮蔽器')
    b = a.part('box', pivot=(0, 0, 0))
    b.add(cube(-4.5, -3.5, -3, 4.5, 3.5, 1.5, 'teal', base=3), cube(-4, -3, -3.75, 4, 3, -3, D, base=3), cube(-3, -2, -4, 3, 2, -3.75, 'glass', base=3), cube(-2.5, 3.5, -2, 2.5, 4.75, .5, D, base=3))
    b.add(ring(0, 0, 1.5, 2.5, 3.25, .875, T), ring(0, 0, 3.25, 4.25, 3.5, 1.25, D), cube(-2.375, -2.375, 1.5, 2.375, 2.375, 1.75, 'void', plain=True), cube(-1.375, -1.375, 1.75, 1.375, 1.375, 2.25, 'glass', base=4), cube(-.625, -.625, 2.25, .625, .625, 2.375, 'night'))
    for s in (1, -1):
        lo, hi = sorted((4.5 * s, 6.5 * s))
        b.add(cube(lo, -3.25, -2.5, hi, 2.25, .75, D, base=3), cube(lo, 2.25, -2, hi, 3, .25, O, base=3))
    for i in range(4):
        at = lambda *p: tuple(turn('z', 90 * i) @ np.array(p, float))
        p = a.part('shutter_%d' % i, parent='box', level=2, pivot=at(0, 2, 3))
        p.add(rot(cube(-.125 - i * .0625, 0, 2.5 + .25 * (i % 2), 2.5 - i * .0625, 2.5 - i * .03125, 2.875 + .25 * (i % 2), A, base=2 + 2 * (i % 2)), 'z', 90 * i))
        d = at(1, 1, 0)
        p.drive('SNAP', 'move', d, 1.5, .1, .35, 'snap')
        p.drive('SNAP', 'move', d, -1.5, .65, .95, 'glide')
    a.socket('grip_r', 'box', (-5.5, -.5, -1))
    a.socket('grip_l', 'box', (5.5, -.5, -1))
    a.socket('tip', 'box', (0, 0, 4.25))
    return done(a)


def unit(name, title, r, z0, z1, fins):
    """The motor by itself, with a bare shaft: whatever is put on that is a tool."""
    a = Asset(name, 1, title)
    b = a.part('motor', pivot=(0, 0, 0))
    b.add(cube(-r, -r, z0, r, r, z1, O, base=3), cube(-r - .5, -r - .5, z0 - 1.25, r + .5, r + .5, z0 + .25, D, base=3), cube(-r - .5, -r - .5, z1 - .25, r + .5, r + .5, z1 + 1.5, F, base=3), cube(-r + .75, -r + .75, z1 + 1.5, r - .75, r - .75, z1 + 2.5, D, base=3))
    for i in range(fins):
        b.add(cube(-r + .5, r, z0 + 1 + 2 * i, r - .5, r + .75, z0 + 2 + 2 * i, D, base=3))
    s = a.part('shaft', parent='motor', level=2, pivot=(0, 0, z1 + 2), kind='bit')
    s.add(cube(-.75, -.75, z1 + 2.5, .75, .75, z1 + 6, B, base=3), rot(cube(-.75, -.75, z1 + 3.25, .75, .75, z1 + 5, B, base=2), 'z', 45))
    s.drive('SPIN', 'turn', (0, 0, 1), 360, 0, 1, 'line')
    g = a.part('grip', parent='motor', level=2, pivot=(0, -r, z0 + 2))
    g.add(rot(cube(-1, -r - 5, z0 + .75, 1, -r, z0 + 3, D, base=3) + cube(-1.25, -r - 5.75, z0 + .5, 1.25, -r - 4.75, z0 + 3.25, T, base=2), 'x', 22.5, (0, -r, z0 + 2)))
    a.socket('grip_r', 'grip', (0, -r - 2.5, z0 + 1))
    a.socket('tip', 'shaft', (0, 0, z1 + 6))
    return done(a)


def toolbox(name, title, w, h, l, big):
    """The handle sits on the wall between the two halves, so the weight hangs from it also when it is open. The lids are the two sides of the roof: they go over and lie beside it, and the trays come out with them."""
    a = Asset(name, 1, title)
    top = -3.5
    b = a.part('box', pivot=(0, 0, 0))
    lo = top - h
    b.add(cube(-w, lo, -l, w, lo + 1, l, D, base=3), cube(-w, lo + 1, -l, -w + 1, top, l, O, base=3), cube(w - 1, lo + 1, -l, w, top, l, O, base=3), cube(-w + 1, lo + 1, -l, w - 1, top, -l + 1, O, base=3), cube(-w + 1, lo + 1, l - 1, w - 1, top, l, O, base=3))
    b.add(cube(-.5, lo + 1, -l + 1, .5, top, l - 1, T, base=3), cube(-w + 1, lo + 1, -l + 1, w - 1, lo + 1.25, l - 1, 'void', plain=True))
    b.add(cube(-.75, -.75, -3.5, .75, .75, 3.5, D, base=3), cube(-.5, top, -4.5, .5, .5, -3.5, T, base=3), cube(-.5, top, 3.5, .5, .5, 4.5, T, base=3))
    for i, (x, z, k, m) in enumerate(((1, -l + 2, l - 1.5, F), (-2.25, -l + 2, 2 * l - 4, B), (1.125, 1, l - 3, C), (w - 2.125, -2, 4, B))):      # what lies in it
        b.add(cube(x, top - 2.5 - .25 * i, z, x + .875, top - 1 - .25 * i, z + k, m, base=3))
    if big:
        for x in (-w - .25, w - .75):
            for z in (-l - .25, l - 1.25):
                b.add(cube(x, lo - .25, z, x + 1, top, z + 1.5, F, base=3))
    p = a.part('lid_l', parent='box', level=2, pivot=(w, top, 0))
    p.add(cube(.5, top, -l, w, top + 1, l, O, base=3), cube(.75, top + 1, -l + 1, w - 1, top + 1.75, l - 1, O if not big else A, base=3), cube(w - 1.5, top + .25, -1.5, w + .25, top + 1.25, 1.5, F, base=3))
    p.drive('OPEN', 'turn', (0, 0, 1), -157.5, 0, 1, 'clack')
    if big:
        q = a.part('tray_l', parent='box', level=2, pivot=(w / 2, top, 0))
        q.add(cube(.75, top - 1.5, -l + 1.25, w - 1.25, top - .75, l - 1.25, T, base=3), cube(1.25, top - .75, -l + 2, 2, top - .25, l - 2, B, base=3))
        q.drive('OPEN', 'move', (1, 1, 0), 4, .3, 1, 'glide')
    a.socket('grip_r', 'box', (0, 0, 0))
    a.socket('tip', 'box', (0, top, l))
    return done(a)


def containment():
    """Lead stops what comes out of it, and lead is soft: so it is thick. The lid is a plug that sits in the wall and is pulled up along the two bars that carry everything."""
    a = Asset('containment', 1, '防辐射容纳盒')
    b = a.part('box', pivot=(0, 0, 0))
    b.add(cube(-4.5, -12.5, -4.5, 4.5, -5.5, -2.5, L, base=3), cube(-4.5, -12.5, 2.5, 4.5, -5.5, 4.5, L, base=3), cube(-4.5, -12.5, -2.5, -2.5, -5.5, 2.5, L, base=3), cube(2.5, -12.5, -2.5, 4.5, -5.5, 2.5, L, base=3), cube(-2.5, -12.5, -2.5, 2.5, -11, 2.5, L, base=2))
    b.add(cube(-5, -13.25, -5, 5, -12, 5, T, base=3), cube(-5, -7.25, -5, 5, -6, 5, T, base=3), cube(-2, -11, -2, 2, -7.25, 2, 'green'))
    for z in (-4, 3):
        b.add(cube(-.5, -5.5, z, .5, .5, z + 1, F, base=3))
    b.add(cube(-.75, -.75, -3, .75, .75, 3, D, base=3))
    p = a.part('lid', parent='box', level=2, pivot=(0, -5.5, 0))
    p.add(cube(-4.25, -5.5, -2.75, 4.25, -3.75, 2.75, L, base=4), cube(-2.25, -7, -2.25, 2.25, -5.5, 2.25, L, base=2), cube(-1.5, -3.75, -1.5, 1.5, -3, 1.5, D, base=3))
    p.drive('OPEN', 'move', (0, 1, 0), 2.25, 0, 1, 'glide')
    a.socket('grip_r', 'box', (0, 0, 0))
    a.socket('tip', 'box', (0, -5, 5))
    return done(a)


def make():
    return [rocket(), dynamite(), sticky_dynamite(), sprayer(), painter(), lighter(), obscurator(), unit('power_unit', '驱动把手', 3, -5, 2, 3), unit('power_unit_small', '小型驱动把手', 2, -4, .5, 2),
            toolbox('toolbox', '工具箱', 4, 6, 6, False), toolbox('toolbox_x', '高级工具箱', 5, 7, 7.5, True), containment()]
