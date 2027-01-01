"""The tools without a motor: what is swung, pushed in, pressed or turned by the hand alone. Cast bronze on ash wood, or steel with rubber round it; the heavy end is a
quarter of the whole and looks it. Nothing on them glows. They lie along z: the grip behind, the working end ahead, what cuts looks down."""
from hard import *
from block import cube
from _pal import haft, done

Z, W, H, D, T, F, B, R = 'bronze', 'haft', 'hide', 'dark', 'titan', 'steel', 'bright', 'resin'


def ends(a, part, grip, tip, left=None, most=5):
    a.socket('grip_r', part, grip)
    a.socket('grip_l', part, left or (grip[0], grip[1], grip[2] + 6))
    a.socket('tip', part, tip)
    return done(a, most)


def pickaxe():
    """Two points bring one blow together on a pixel. The head is a bow in steps, thick at the eye, and its ends come back to the hand, as the blow does."""
    a = Asset('pickaxe', 1, '青铜镐')
    h = a.part('haft', pivot=(0, 0, -8))
    h.add(haft(-13, 9, (-12, -3.5)), cube(-1.5, -1.75, -14, 1.5, 1.75, -12.75, Z, base=3))
    e = a.part('head', parent='haft', level=2, pivot=(0, 0, 6))
    e.add(cube(-2, -3, 3.5, 2, 3, 9.5, Z, base=3), cube(-2.5, -1.75, 4.5, 2.5, 1.75, 8.5, Z, base=2), cube(-.75, -1, 9, .75, 1, 10.25, W, base=4))
    for s in (1, -1):
        y = lambda a0, a1: (min(a0 * s, a1 * s), max(a0 * s, a1 * s))
        for y0, y1, z0, z1, x, t in ((3, 5.25, 3.5, 9, 1.75, 2), (5.25, 7.75, 2.25, 7.25, 1.5, 3), (7.75, 10, .5, 4.75, 1, 3), (10, 11.75, -1, 2, .5, 5)):
            lo, hi = y(y0, y1)
            e.add(cube(-x, lo, z0, x, hi, z1, Z, base=t, plain=True))
    return ends(a, 'haft', (0, 0, -5), (0, -11.75, .5), (0, 0, -11))


def axe():
    """A wedge that pushes the wood apart. It widens in steps to an edge of eleven pixels; a block at its back gives it weight."""
    a = Asset('axe', 1, '青铜斧')
    h = a.part('haft', pivot=(0, 0, -8))
    h.add(haft(-13, 10, (-12, -3.5)), cube(-1.5, -1.75, -14, 1.5, 1.75, -12.75, Z, base=3))
    e = a.part('head', parent='haft', level=2, pivot=(0, 0, 6))
    e.add(cube(-2, -2.5, 3, 2, 2.5, 9, Z, base=3), cube(-1.75, 2.5, 3.5, 1.75, 5.25, 8.5, Z, base=2), cube(-2.25, 4.25, 3, 2.25, 6, 9, Z, base=3), cube(-.75, -1, 9, .75, 1, 11, W, base=4))
    for y0, y1, z0, z1, x, m, t in ((-4.75, -2.5, 2.75, 9.5, 1.5, Z, 2), (-7, -4.75, 1.25, 11, 1.25, Z, 3), (-9.5, -7, -1, 12.25, 1, Z, 3), (-11, -9.5, -2, 13, .5, B, 4)):
        e.add(cube(-x, y0, z0, x, y1, z1, m, base=t, plain=True))
    return ends(a, 'haft', (0, 0, -5), (0, -11, 5.5), (0, 0, -11))


def shovel():
    """A thin blade goes in, and the long haft lifts it. Sides that stand up keep the earth on it; a bar across the end is for the hand that turns it over."""
    a = Asset('shovel', 1, '青铜铲')
    h = a.part('haft', pivot=(0, 0, -8))
    h.add(haft(-12, 5, (-11.5, -2.5)), cube(-.75, -1, -14, .75, 1, -12, Z, base=2), cube(-3.5, -1.25, -15.5, 3.5, 1.25, -13.5, W, base=4), cube(-4, -1.5, -15.75, -3, 1.5, -13.25, Z, base=3), cube(3, -1.5, -15.75, 4, 1.5, -13.25, Z, base=3))
    e = a.part('blade', parent='haft', level=2, pivot=(0, 0, 4))
    e.add(cube(-1.5, -1.75, 2.5, 1.5, 1.75, 6, Z, base=3), cube(-1, -1, 6, 1, .75, 8.5, Z, base=2))
    e.add(cube(-4, -1.5, 6, 4, -.75, 14, Z, base=3), cube(-3, -1.5, 14, 3, -.75, 16, Z, base=4), cube(-1.75, -1.5, 16, 1.75, -.75, 17.5, B, base=3))
    for s in (1, -1):
        e.add(cube(min(3.5 * s, 4.5 * s), -1.25, 5.5, max(3.5 * s, 4.5 * s), 1, 13, Z, base=3))
    return ends(a, 'haft', (0, 0, -4), (0, -1, 17.5), (0, 0, -10.5))


def hoe():
    """A wide edge is pulled through the ground to the one who stands there: the neck bends down and back, so that the pull goes through the middle of the blade."""
    a = Asset('hoe', 1, '青铜锄')
    h = a.part('haft', pivot=(0, 0, -8))
    h.add(haft(-13, 10, (-12, -3.5)), cube(-1.5, -1.75, -14, 1.5, 1.75, -12.75, Z, base=3))
    e = a.part('head', parent='haft', level=2, pivot=(0, 0, 7))
    e.add(cube(-1.75, -2.25, 5.5, 1.75, 2.25, 10, Z, base=3), cube(-1, 2.25, 6.25, 1, 3.5, 9.25, Z, base=2), cube(-.75, -1, 9.75, .75, 1, 11, W, base=4))
    e.add(cube(-1.25, -5, 6.5, 1.25, -2.25, 9, Z, base=2), rot(cube(-5, -7, 6.25, 5, -4.25, 7.75, Z, base=3) + cube(-5.5, -9, 6.5, 5.5, -7, 7.5, Z, base=4) + cube(-5.5, -10, 6.75, 5.5, -9, 7.25, B, base=4, plain=True), 'x', 22.5, (0, -4.5, 7)))
    return ends(a, 'haft', (0, 0, -5), (0, -9.5, 5), (0, 0, -11))


def treetap():
    """A wooden pipe with a cut mouth is knocked into the bark; the sap runs along the open half and through the cock. The cock turns a quarter."""
    a = Asset('treetap', 1, '木龙头')
    b = a.part('pipe', pivot=(0, 0, -4))
    b.add(cube(-2, -2, -9, 2, 2, 3, W, base=3), cube(-2.5, -2.5, -10.5, 2.5, 2.5, -8.5, W, base=2), cube(-2.25, -2.25, 1, 2.25, 2.25, 3.25, H, base=3))
    b.add(cube(-1.75, -1.75, 3, 1.75, -.5, 8, W, base=4), cube(-1.75, -.5, 3, -1, .75, 6.5, W, base=3), cube(1, -.5, 3, 1.75, .75, 6.5, W, base=3), cube(-1.25, -1.5, 8, 1.25, -.5, 9.75, W, base=5))
    b.add(cube(-1, -.5, 2.75, 1, -.25, 8.5, R, base=3, plain=True))
    b.add(cube(-1.25, -5, -5.5, 1.25, -2, -2.5, W, base=3), cube(-.75, -5.25, -5, .75, -4.75, -3, 'void'))
    c = a.part('cock', parent='pipe', level=2, pivot=(0, 0, -4))
    c.add(cube(-1, 2, -5, 1, 4, -3, W, base=2), cube(-3, 4, -5, 3, 6, -3, W, base=4))
    c.drive('SNAP', 'turn', (0, 1, 0), 90, 0, .45, 'glide')
    c.drive('SNAP', 'turn', (0, 1, 0), -90, .55, 1, 'glide')
    return ends(a, 'pipe', (0, 0, -7), (0, -1, 9.75))


def trowel():
    """Two tines take the root between them; the heel under the neck stands on the ground, and the hand that goes down lifts the weed out."""
    a = Asset('trowel', 1, '除草铲')
    h = a.part('haft', pivot=(0, 0, -6))
    h.add(cube(-1.25, -1.5, -10, 1.25, 1.5, -2, D, base=3), cube(-1.5, -1.75, -11, 1.5, 1.75, -9.5, T, base=3), cube(-1.5, -1.75, -6.5, 1.5, 1.75, -5.5, T, base=2), cube(-1.75, -2, -2.5, 1.75, 2, -.5, T, base=3))
    e = a.part('fork', parent='haft', level=2, pivot=(0, 0, 0))
    e.add(cube(-1, -1, -.5, 1, 1, 4.5, F, base=2), cube(-1.5, -3.25, 2, 1.5, -1, 5, F, base=2), cube(-3, -1, 4, 3, .5, 7, F, base=3))
    for s in (1, -1):
        lo, hi = sorted((3 * s, 1.25 * s))
        e.add(cube(lo, -1, 7, hi, .25, 12, F, base=3), cube(lo + .25, -1, 12, hi - .25, 0, 14.5, B, base=3))
    return ends(a, 'haft', (0, 0, -6.5), (0, -1, 14.5))


def hammer():
    """All its weight is in one block, and it is given off in one moment. One face is flat and spreads the metal, the other is a wedge and drives it to one side."""
    a = Asset('hammer', 1, '锻造锤')
    h = a.part('haft', pivot=(0, 0, -8))
    h.add(haft(-12, 7, (-11, -3)), cube(-1.5, -1.75, -13, 1.5, 1.75, -11.75, F, base=3))
    e = a.part('head', parent='haft', level=2, pivot=(0, 0, 6))
    e.add(cube(-2.75, -3, 3, 2.75, 3, 9, T, base=3), cube(-3.25, -7.5, 2.5, 3.25, -3, 9.5, F, base=2), cube(-2.75, -8.25, 3, 2.75, -7.5, 9, B, base=3))
    e.add(cube(-3, 3, 2.75, 3, 5.25, 9.25, F, base=2), cube(-3, 5.25, 4, 3, 7, 8, F, base=3), cube(-3, 7, 5.25, 3, 8.5, 6.75, B, base=3), cube(-.75, -1, 9, .75, 1, 10.25, W, base=4))
    return ends(a, 'haft', (0, 0, -4.5), (0, -8.25, 6), (0, 0, -10.5), most=8)


def cutter():
    """Long arms, short jaws: the hand is eight times as strong at the pin. The two halves cross there; they stand open, and shut with a click."""
    a = Asset('cutter', 1, '板材剪')
    p = a.part('pin', pivot=(0, 0, 3))
    p.add(cube(-2, -1.25, 1.75, 2, 1.25, 4.25, B, base=2), cube(-1.5, -1.75, 1.25, 1.5, 1.75, 4.75, T, base=2))
    for n, s, x in (('up', 1, .25), ('low', -1, -1.25)):
        q = a.part('half_' + n, parent='pin', level=2, pivot=(0, 0, 3))
        y = lambda a0, a1: (min(a0 * s, a1 * s), max(a0 * s, a1 * s))
        def bar(x0, x1, y0, y1, z0, z1, m, t): lo, hi = y(y0, y1); return cube(x0, lo, z0, x1, hi, z1, m, base=t)
        # the arm of the upper hand goes over to the lower jaw
        g = .01 * s
        body = bar(x, x + 1, -2, 2, 0, 6, F, 2) + bar(-1 + g, 1 + g, .75, 2.75, -4.75, 1, T, 2) + bar(-1.25 + g, 1.25 + g, 1, 3.75, -13.5, -4.75, D, 3) + bar(-1.5 + g, 1.5 + g, .5, 4.25, -15, -13.25, T, 3) + bar(-1.5 + g, 1.5 + g, .5, 4.25, -5.5, -4.25, T, 2)
        jaw = bar(x - .25, x + 1.25, -4, 0, 5.5, 9.5, F, 3) + bar(x - .25, x + 1.25, -2.75, 0, 9.5, 12.5, F, 3) + bar(x - .25, x + 1.25, -1.5, 0, 12.5, 14.5, F, 4) + bar(x + .25, x + .75, 0, 1, 5.5, 14, B, 4)
        q.add(rot(body + jaw, 'x', -22.5 * s, (0, 0, 3)))
        q.drive('SNAP', 'turn', (1, 0, 0), 20 * s, 0, .35, 'slam')
        q.drive('SNAP', 'turn', (1, 0, 0), -20 * s, .5, 1, 'glide')
    a.socket('grip_r', 'half_low', tuple(turn('x', 22.5) @ np.array([0, -2.25, -13]) + np.array([0, 0, 3])))
    a.socket('grip_l', 'half_up', tuple(turn('x', -22.5) @ np.array([0, 2.25, -13]) + np.array([0, 0, 3])))
    a.socket('tip', 'pin', (0, 0, 14))
    return done(a)


def hand_wrench():
    """It has to hold what it turns: an open jaw that leans to the grip, and its lower half rides on a worm under the thumb. Cast in one piece with a haft that is hollowed out on both sides."""
    a = Asset('hand_wrench', 1, '扳手')
    at = (0, 0, 3)
    lean = lambda q: rot(q, 'x', -22.5, at)
    up = tuple(turn('x', -22.5) @ np.array([0, 1, 0]))
    h = a.part('haft', pivot=(0, 0, -6))
    h.add(cube(-1.25, -2, -9.5, 1.25, 2, 3, Z, base=3), cube(-1.75, -2.5, -11, 1.75, 2.5, -8.5, Z, base=3))
    for s in (1, -1):
        lo, hi = sorted((1.25 * s, 1.5 * s))
        h.add(cube(lo, 1.25, -8.5, hi, 2, 1, Z, base=4), cube(lo, -2, -8.5, hi, -1.25, 1, Z, base=2))
    c = a.part('crown', parent='haft', level=2, pivot=at)
    c.add(lean(cube(-2, -4.5, 1.5, 2, 5, 6.5, Z, base=3) + cube(-2, 2.5, 6.5, 2, 6.5, 12, Z, base=3) + cube(-2, 2.5, 12, 2, 5, 13.5, Z, base=4) + cube(-1.5, 2, 7, 1.5, 2.5, 13, B, base=3)))
    j = a.part('jaw', parent='crown', level=2, pivot=at)
    j.add(lean(cube(-2.25, -6, 4.5, 2.25, -2.5, 12, T, base=3) + cube(-2.25, -5, 12, 2.25, -2.5, 13.5, T, base=3) + cube(-1.5, -2.5, 7, 1.5, -2, 13, B, base=3)))
    j.drive('SNAP', 'move', up, 1.5, 0, .3, 'snap')                                 # it bites
    j.drive('SNAP', 'move', up, -1.5, .7, 1, 'glide')
    w = a.part('worm', parent='crown', level=2, pivot=tuple(turn('x', -22.5) @ np.array([0, -4, 0]) + np.array(at)))
    w.add(lean(cube(-2.5, -5.25, 1.75, 2.5, -2.75, 4.25, B, base=2)))
    w.drive('SNAP', 'turn', up, 180, 0, .3, 'glide')
    a.socket('grip_r', 'haft', (0, 0, -6))
    a.socket('grip_l', 'haft', (0, 0, -2))
    a.socket('tip', 'crown', tuple(turn('x', -22.5) @ np.array([0, 0, 8]) + np.array(at)))
    return done(a, 8)


def bronze_sword():
    """Bronze bends where steel would spring, so a long straight edge is no use. This one is short and thick, and its edge stands out in a bow: all of the blow comes down on a hand's breadth of it. The weight is out there too."""
    a = Asset('bronze_sword', 1, '青铜剑')
    h = a.part('hilt', pivot=(0, 0, 0))
    h.add(cube(-1, -9, -1.25, 1, -1, 1.25, H, base=3), cube(-1.25, -10.5, -1.75, 1.25, -9, 1.75, Z, base=3), cube(-1, -10.5, 1.75, 1, -8.25, 3, Z, base=3), cube(-1.5, -1, -2.25, 1.5, 1, 2.75, Z, base=3))
    b = a.part('blade', parent='hilt', level=2, pivot=(0, 1, 0))
    seg = lambda y0, y1, z0, z1: cube(-.75, y0, z0, .75, y1, z1, Z, base=3, plain=True) + cube(-.25, y0, z1, .25, y1, z1 + 1, Z, base=5, plain=True)
    b.add(cube(-.75, 1, -1.25, .75, 8.5, 1.75, Z, base=3, plain=True), cube(-1.25, 1, -.625, 1.25, 9, .875, Z, base=2))
    b.add(rot(seg(7.5, 18, -1.75, 2.25) + cube(-1.25, 8, -1.25, 1.25, 16, 0, Z, base=2), 'x', 22.5, (0, 8, 0)))                                                      # out to where it hits
    k = np.array([0, 8, 0]) + turn('x', 22.5) @ np.array([0., 9.5, 0])
    b.add(rot(seg(k[1] - .75, k[1] + 7.5, k[2] - 1.5, k[2] + 2) + cube(-.5, k[1] + 7.5, k[2] - 1.5, .5, k[1] + 9, k[2] + 1, Z, base=5, plain=True), 'x', -22.5, (0, k[1], k[2])))      # and back over the hand
    a.socket('grip_r', 'hilt', (0, -4.5, 0))
    a.socket('grip_l', 'hilt', (0, -8, 0))
    a.socket('tip', 'blade', (0, 25, 1))
    return done(a)


def make():
    return [bronze_sword(), pickaxe(), axe(), shovel(), hoe(), treetap(), trowel(), hammer(), cutter(), hand_wrench()]
