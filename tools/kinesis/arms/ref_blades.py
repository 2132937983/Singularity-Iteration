"""Not equipment yet: three directions each for the two blades. None of them is a sword: no cross guard, no point. nano: a solid edge that is swung; quantum: there is no
edge until the field stands. All of them lie along y with the edge to +z; in the hand y looks ahead and +z looks down."""
from hard import *
from block import cube
from _pal import lit, done

G, T, D, E, B = 'graphite', 'titan', 'dark', 'green', 'bright'
S, K, N, C = 'silver', 'cool', 'navy', 'cyan'


def grip(a, p, top=-1, foot=-10, m=D, r=T, w=1, d=1.5):
    p.add(cube(-w, foot, -d, w, top, d, m, base=3), cube(-w - .25, -5, -d - .25, w + .25, -4, d + .25, r, base=2), cube(-w - .25, foot - 1.5, -d - .5, w + .25, foot, d + .5, r, base=3))


def ends(a, tip):
    """tip: where it is when the blade is open. What is folded back still has to be held the right way round."""
    a.socket('grip_r', 'hilt', (0, -5.5, 0))
    a.socket('tip', 'hilt', tip)
    return done(a)


def cleaver():
    """A slab that is carried folded back over the forearm. It swings out over the fist and locks: broad, square at the end, a window where there is no need for steel."""
    a = Asset('nano_a', 1, '折叠斩刀')
    b = a.part('hilt', pivot=(0, 0, 0))
    grip(a, b)
    b.add(cube(-1.75, -1, -6, 1.75, 2, 2, T, base=2), cube(-2.25, -.5, -6.5, 2.25, 2.5, -3, G, base=3))
    at = (0, 1, -4.75)
    q = cube(-1.25, 2.5, -6, 1.25, 20, -3.5, G, base=3) + cube(-1, 2, -3.5, 1, 7, .5, G, base=3) + cube(-1, 11, -3.5, 1, 13, .5, G, base=3) + cube(-1, 17, -3.5, 1, 21, .5, G, base=3)
    q += cube(-.5, 2.25, .5, .5, 21.75, 1.25, E) + lit(cube(-1, 2, 1.25, 1, 22.5, 3, T, base=3)) + lit(cube(-.5, 1.5, 3, .5, 23.5, 4.5, B, base=3)) + cube(-1.5, 2, -6.5, 1.5, 5, -3, T, base=2)
    s = a.part('slab', parent='hilt', level=2, pivot=at, kind='blade')
    s.add(rot(q, 'x', 180, at))
    s.drive('OPEN', 'turn', (1, 0, 0), 180, 0, 1, 'glide')
    return ends(a, (0, 23.5, 3.5))


def mantis():
    """It is not held, it is worn: a rail on the forearm, a long blade in it that shoots out over the fist and hooks down, and a short one below the knuckles."""
    a = Asset('nano_b', 1, '腕刃')
    b = a.part('hilt', pivot=(0, 0, 0))
    b.add(cube(-.75, -7.5, -1.25, .75, -3.5, 1.25, D, base=3), cube(-2.5, -3.5, -5, 2.5, -1, 4, G, base=3), cube(-2, -1, -3.5, 2, 0, 3, T, base=2))
    b.add(cube(-2, -17, -7.25, 2, -1, -4.5, G, base=3), cube(-1.5, -14, -8.5, 1.5, -3, -7.25, T, base=2), cube(-2.25, -12, -6.5, 2.25, -5, -6, E))
    f = -15                                                                          # shut it lies back to the elbow
    q = cube(-.75, -4, -7, .75, 15, -5, G, base=4) + lit(cube(-.5, -1.75, -5, .5, 15, -3.75, B, base=3)) + cube(-1, -3.75, -6.25, 1, 12, -5.75, E)
    end = rot(cube(-.75, 14, -7, .75, 22, -5, G, base=4) + lit(cube(-.5, 14.5, -5, .5, 21, -3.75, B, base=3)) + cube(-.5, 22, -6.25, .5, 24.5, -4.25, B, base=3), 'x', 22.5, (0, 15, -7))
    s = a.part('blade', parent='hilt', level=2, pivot=(0, 0, -6), kind='blade')
    s.add(move(q + end, 0, f, 0))
    s.drive('OPEN', 'move', (0, 1, 0), -f, 0, .8, 'clack')
    t = a.part('claw', parent='hilt', level=2, pivot=(0, -2, 3), kind='blade')
    t.add(move(cube(-.75, -3, 2.25, .75, 6.75, 4, G, base=4) + lit(cube(-.5, -2, 4, .5, 9, 5, B, base=3)), 0, -7, 0))
    t.drive('OPEN', 'move', (0, 1, 0), 7, .3, 1, 'clack')
    return ends(a, tuple(turn('x', 22.5) @ np.array([0, 9.5, 1.75]) + np.array([0, 15, -7])))


def sickle():
    """A black claw on a short haft. It hooks: the edge is on the inside. Folded, the claw lies along the haft."""
    a = Asset('nano_c', 1, '折镰')
    b = a.part('hilt', pivot=(0, 0, 0))
    grip(a, b, top=10, foot=-13)
    b.add(cube(-1.25, 1, -2, 1.25, 9, 2, G, base=3), cube(-1.5, 2, -2.25, 1.5, 7, -1.5, E), cube(-1.75, 9, -3, 1.75, 14, 2.5, T, base=3), cube(-1.25, 9.75, -6.5, 1.25, 13, -3, G, base=3), cube(-.75, 10.5, -9, .75, 12.25, -6.5, B, base=2))
    at, p, q = np.array([0, 11.5, 2.5]), np.array([0, 11.5, 2.5]), []
    for i, (l, h) in enumerate(((6, 4.5), (5.5, 4), (5, 3.25), (4.5, 2.25))):
        t = -11.25 + 22.5 * i + 11.25
        seg = cube(-1, -h / 2, -.5, 1, h / 2, l, G, base=4) + cube(-.5, -h / 2 - .5, -.25, .5, -h / 2, l, E) + lit(cube(-.45, -h / 2 - 2, 0, .45, -h / 2 - .5, l - .5, B, base=3)) + cube(-1.2, h / 2 - .75, 0, 1.2, h / 2 + .25, l - .75, T, base=3)
        q += rot(move(seg, *p), 'x', t, tuple(p))
        p = p + turn('x', t) @ np.array([0, 0, l])
    s = a.part('claw', parent='hilt', level=2, pivot=tuple(at), kind='blade')
    s.add(rot(q, 'x', 45, tuple(at)))
    s.drive('OPEN', 'turn', (1, 0, 0), -45, 0, 1, 'glide')
    return ends(a, (0, 14, 0))                                                      # the haft leads; the claw hangs from it


def fork():
    """Two silver rails and nothing between them. Shut they touch; open they part, and the field stands between them and over their ends, square."""
    a = Asset('quantum_a', 1, '音叉刃')
    b = a.part('hilt', pivot=(0, 0, 0))
    grip(a, b, m=N, r=K)
    b.add(cube(-1.25, -1, -2, 1.25, 3, 2, N, base=3), cube(-1.75, 0, -1, 1.75, 2, 1, K, base=2))
    for s, n in ((1, 'front'), (-1, 'back')):
        r = a.part('rail_' + n, parent='hilt', level=2, pivot=(0, 3, s))
        c = lambda x, y0, y1, lo, hi, m, base: cube(-x, y0, lo if s > 0 else -hi, x, y1, hi if s > 0 else -lo, m, base=base)
        r.add(lit(c(1.5, 3.5, 23, .5, 3, S, 2)), lit(c(1.5, -3, 3.5, 2.25, 3.75, S, 2)), c(1.75, -1, 9, 2.75, 4.5, K, 2), c(1, 4, 22, 0, .5, N, 3), c(1.25, 23, 24, 1, 2.75, K, 3))
        r.drive('OPEN', 'move', (0, 0, s), 2, 0, .5, 'glide')
    f = a.part('field', level=2, pivot=(0, 3.5, 0), kind='glow')
    f.add(cube(-.5, 3.5, -.25, .5, 4.5, .25, C))
    f.drive('OPEN', 'grow', (0, 1, 0), 21.5, .45, 1, 'glide')
    f.drive('OPEN', 'grow', (0, 0, 1), 8, .3, .6, 'line')
    return ends(a, (0, 25, 0))


def moon():
    """A crescent before the fist: 白弧, the white arc, as a weapon. Its horns fold back round the hand; open, they spread and the edge lights up along the whole bow."""
    a = Asset('quantum_b', 1, '弧刃')
    b = a.part('hilt', pivot=(0, 0, 0))
    grip(a, b, foot=-9.5, m=N, r=K)
    mid, R = (0, -7, 0), 12.5
    h = R * np.tan(np.radians(11.25))
    def seg(k, x, r0, r1, m, base, cutb=0):
        return rot(cube(-x - .02 * (k % 2), mid[1] + r0, -h * r1 / R, x + .02 * (k % 2), mid[1] + r1, h * r1 / R, m, base=base), 'x', 22.5 * k, mid)
    b.add(cube(-1.25, -1, -1.5, 1.25, 4.5, 1.5, K, base=2), cube(-1.75, 0, -2.5, 1.75, 2.5, 2.5, S, base=2))
    for k in (-1, 0, 1):
        b.add(lit(seg(k, 1.25, 11.5, 14.5, S, 2)), seg(k, 1, 10.75, 11.5, N, 3), seg(k, .5, 14.5, 15.75, C, 3))
    for s, n in ((1, 'low'), (-1, 'up')):
        j = tuple(turn('x', 22.5 * 1.5 * s) @ np.array([0, 12.5, 0]) + np.array(mid))
        q = []
        for k, (r0, r1, x) in ((2, (11.5, 14.25, 1.2)), (3, (11.75, 14, 1)), (4, (12, 13.5, .75))):
            q += lit(seg(k * s, x, r0, r1, S, 2)) + seg(k * s, x - .25, r0 - .5, r0, N, 3) + seg(k * s, .5, r1, r1 + 1.25 - .25 * (k - 2), C, 3)
        p = a.part('horn_' + n, parent='hilt', level=2, pivot=j, kind='blade')
        p.add(rot(q, 'x', 45 * s, j))
        p.drive('OPEN', 'turn', (1, 0, 0), -45 * s, 0, 1, 'glide')
    return ends(a, (0, 8.5, 0))


def split():
    """One broad white slab, cut lengthwise. Shut it is whole; open, its halves slip past each other, and the field stands in the cut and where a half is missing."""
    a = Asset('quantum_c', 1, '错位刃')
    b = a.part('hilt', pivot=(0, 0, 0))
    grip(a, b, m=N, r=K)
    b.add(cube(-1, -1, -2, 1, 3, 2, N, base=3))
    f = a.part('near', level=2, pivot=(0, 3, 2), kind='blade')                      # the cutting half runs ahead
    f.add(lit(cube(-1.5, 1, .75, 1.5, 15, 4, S, base=2)), lit(cube(-1, 2, 4, 1, 16.5, 5.25, S, base=3)), cube(-1.75, 2, 1.25, 1.75, 5.5, 3.25, K, base=2), cube(-1, 15, 1, 1, 16, 3.5, K, base=3))
    f.drive('OPEN', 'move', (0, 1, 0), 9, 0, .7, 'glide')
    g = a.part('far', level=2, pivot=(0, 3, -2), kind='blade')
    g.add(lit(cube(-1.5, 1, -4, 1.5, 15, -.75, S, base=2)), cube(-1.75, 8, -4.5, 1.75, 13, -2, K, base=2), cube(-1, 15, -3.5, 1, 16, -1, K, base=3))
    g.drive('OPEN', 'move', (0, 0, -1), .5, 0, .5, 'glide')
    l = a.part('line', level=2, pivot=(0, 3, 0), kind='glow')
    l.add(cube(-.75, 3, -.5, .75, 4, .5, C))
    l.drive('OPEN', 'grow', (0, 1, 0), 21.5, .2, .9, 'glide')
    m = a.part('sheet', level=2, pivot=(0, 2, .5), kind='glow')                      # under the half that has gone ahead
    m.add(cube(-.5, 2, .5, .5, 9.5, 1, C))
    m.drive('OPEN', 'grow', (0, 0, 1), 5.5, .6, 1, 'glide')
    return ends(a, (0, 25.5, 3))


def make():
    return [cleaver(), mantis(), sickle(), fork(), moon(), split()]
