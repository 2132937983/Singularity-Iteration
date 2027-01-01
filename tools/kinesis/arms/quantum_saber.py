"""The quantum blade. It stands along y, two edges look to +z and -z. Nothing holds the blade but the field: a crescent at the hilt focuses it, and three heads of
silver stand in it one behind the other. Shut, the horns of the crescent are folded round the blade and the heads lock into each other; open, the horns spread, the
heads rise and part, and the field shows between them."""
from hard import *
from block import cube
from _pal import lit, done

S, K, N, E = 'silver', 'cool', 'navy', 'cyan'


def make():
    a = Asset('quantum_saber', 1, '量子剑')
    b = a.part('hilt', pivot=(0, 0, 0))
    b.add(cube(-1.25, -8, -1.5, 1.25, -1, 1.5, N, base=3), cube(-1.5, -5, -1.75, 1.5, -4, 1.75, K, base=2))
    b.add(lit(cube(-1.75, -10, -2, 1.75, -8, 2, S, base=2)), cube(-1, -12, -1, 1, -10, 1, K, base=2))
    b.add(lit(cube(-2.5, -1, -3, 2.5, 2, 3, S, base=2)), cube(-1.5, 2, -2, 1.5, 3, 2, N, base=3))
    C = np.array([0, 8.5, 0])
    for s, n in ((1, 'horn_front'), (-1, 'horn_back')):                            # a quarter of a ring each
        h = a.part(n, parent='hilt', level=2, pivot=(0, 0, 2.5 * s))
        q = []
        for i, (w, t) in enumerate(((2.25, 3.25), (2, 3), (1.75, 2.75), (1.25, 2.25), (.75, 1.5))):
            k = lit(cube(-w, -1.75, -2, w, -1.75 + t, 2, S, base=2)) + cube(-w + .375, -1.75 + t, -1.75, w - .375, -.75 + t, 1.5, N, base=3)
            if i == 4:
                k += lit(cube(-.5, -1.75, -5 if s > 0 else 2, .5, -1, -2 if s > 0 else 5, S, base=3))
            q += rot(k, 'x', -22.5 * (i + 1) * s, tuple(C))
        h.add(rot(q, 'x', -45 * s, (0, 0, 2.5 * s)))
        h.drive('OPEN', 'turn', (1, 0, 0), 45 * s, 0, .6, 'glide')
    y = 4
    for i, (l, w) in enumerate(((6, 4.5), (5, 4.25), (7, 4))):          # each head is a chevron, three steps deep: below the notch, above the point
        p = a.part('head_%d' % i, level=2, pivot=(0, y, 0), kind='blade')
        last = i == 2
        x = 1.6 - .125 * i
        p.add(cube(-x, y + 4, -1, x, y + l + (6 if last else 4), 1, N, base=3), cube(-x - .25, y + 5, -.5, x + .25, y + l + (5 if last else 3), .5, K, base=2))
        p.add(cube(-.5, y - 2, -.5, .5, y + 4, .5, E), cube(-.25, y - 2.5, -2.25, .25, y + 2, 2.25, E))    # the field, drawn out of the head below
        for s in (1, -1):
            e = lit(cube(-x + .25, y + 2, 1, x - .25, y + l + (4 if last else 2), 2.75, S, base=2)) + lit(cube(-.5, y, 2.75, .5, y + l, w, K, base=4))
            p.add(e if s > 0 else rot(e, 'y', 180))
        if last:
            p.add(lit(cube(-1, y + l + 6, -.75, 1, y + l + 8, .75, S, base=2)), lit(cube(-.5, y + l + 8, -.5, .5, y + l + 11, .5, S, base=2)))
        p.drive('OPEN', 'move', (0, 1, 0), 3 + 2.5 * i, .2, 1, 'glide')
        p.drive('SWING', 'move', (0, 1, 0), 1 + i, 0, .5, 'snap')                     # a blow draws the heads apart, then the field pulls them back
        p.drive('SWING', 'move', (0, -1, 0), 1 + i, .5, 1, 'glide')
        y += l
    a.socket('grip_r', 'hilt', (0, -4.5, 0))
    a.socket('grip_l', 'hilt', (0, -7.5, 0))
    a.socket('tip', 'head_2', (0, y + 11, 0), fwd=(0, 1, 0), up=(0, 0, -1))
    return done(a)
