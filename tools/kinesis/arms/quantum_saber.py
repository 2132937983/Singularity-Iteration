"""The quantum blade. Nothing of it is metal: it is a line to which energy is held, and four pairs of silver brackets that hold it and touch nothing. OPEN: there is power.
MODE 0: the hold is loose, and what leaks is a blade of light. MODE 1: the brackets close, the light goes in, and the line is black, with a rim as thin as a hair.
Without power the brackets come down on the grip and it is a short club. It is built as it stands with power; the edge looks to +z, and there the brackets are open."""
from hard import *
from block import cube
from _pal import lit, done

S, K, N, C, W, O = 'silver', 'cool', 'navy', 'cyan', 'corona', 'night'


def make():
    a = Asset('quantum_saber', 1, '量子剑')
    h = a.part('hilt', pivot=(0, 0, 0))
    h.add(cube(-1.25, -9, -1.5, 1.25, -1.5, 1.5, N, base=3), cube(-1.5, -5.75, -1.75, 1.5, -4.75, 1.75, K, base=2), lit(cube(-1.5, -11, -1.75, 1.5, -9, 1.75, S, base=2)))
    h.add(lit(cube(-2, -1.5, -2.5, 2, 1, 2.5, S, base=2)), cube(-1.25, 1, -1.5, 1.25, 1.75, 1.5, N, base=3))
    for i, (y, l, x, z) in enumerate(((7.5, 4.5, 3.25, -5), (14, 4, 3, -4.75), (20.25, 3.5, 2.75, -4.5), (26, 3, 2.5, -4.25))):
        p = a.part('hold%d_l' % i, level=2, pivot=(x - .75, y + l / 2, 0), kind='blade')
        p.add(lit(cube(.75, y, z, x, y + l, z + 2, S, base=2)), lit(cube(x - 1.25, y + 1, z + 2, x, y + l - .75, 1.5 - .25 * i, S, base=2)))       # a tall back, a slender arm
        p.add(cube(x - 1.5, y + .5, z + 1.75, x - 1, y + l - .25, z + 3, N, base=3), cube(x - 1, y + 1.5, 1.5 - .25 * i, x - .25, y + l - 1.25, 2.25 - .25 * i, K, base=3))
        p.drive('OPEN', 'move', (0, 1, 0), 2.25 + sum((4.5, 4, 3.5, 3)[:i]) + .25 * i - y, 1 - .12 * (3 - i), .1 + .1 * i, 'glide')
        p.drive('OPEN', 'move', (1, 0, 0), -.5, .5, 0, 'glide')
        p.drive('MODE', 'move', (1, 0, 0), .75, 0, .5, 'glide')                     # it draws breath, then it shuts
        p.drive('MODE', 'move', (-1, 0, 0), 1.25, .62, .8, 'slam')
        p.drive('MODE', 'move', (0, 0, -1), 1, .62, .8, 'slam')            # they hold it by the back: the whole edge is free
        p.drive('SWING', 'move', (0, 1, 0), .5 + .5 * i, 0, 1, 'line')
        p.drive('WIDE', 'move', (0, 1, 0), .5 + .5 * i, 0, 1, 'line')
    # what leaks: a thin heart, and round it rows that come out now far, now less far; every other row beats the other way
    far = (3.5, 2.5, 4.5, 2.5, 4.5, 3.5, 3.5, 4.5, 3.5, 5.5, 4.5, 3.5)
    for name, mat, x, beat in (('leak_a', C, .25, .16), ('leak_b', C, .25, -.16), ('light', W, .5, .07)):
        p = a.part(name, level=2, pivot=(0, 1.75, .5), kind='glow')
        if mat == W:
            p.add(cube(-x, 2, -1, x, 29, 1.25, W, base=4), cube(-x, 29, -.5, x, 31.5, 1.75, W, base=4))
        else:
            for k, z in enumerate(far):
                if k % 2 == (name == 'leak_b'):
                    y, high, n = 1.75 + 5 * (k // 2) + 3 * (k % 2), 2 if k % 2 else 3, int(round(z + 2.5))
                    row = '1' + '4' * (n - 3) + '32'
                    p.add(cube(-x, y, -2.5, x, y + high, z, C, left=[row[::-1]] * high, right=[row] * high))
        p.drive('OPEN', 'grow', (0, 1, 0), -1, 1, .3, 'line')
        p.drive('TIME', 'grow', (0, 0, 1), beat, 0, 0, 'wave')
        p.drive('MODE', 'grow', (0, 0, 1), .35, .1, .5, 'glide')
        p.drive('MODE', 'grow', (0, 1, 1), -1, .64, .82, 'slam')
    for name, mat, x, y, z0, z1, top in (('rim', W, .2, 2.25, -.6, 1.85, 32.25), ('line', O, .45, 2.5, -.35, 1.6, 32)):
        p = a.part(name, level=2, pivot=(0, 1.75, .5), kind='glow')
        p.add(cube(-x, y, z0, x, top, .6, mat), cube(-x, y, .6, x, top + 2, z1, mat))      # the front runs ahead here too: a point
        p.drive('MODE', 'grow', (0, 1, 1), -1, .84, .74, 'line')
        p.drive('OPEN', 'grow', (0, 1, 0), -1, 1, .3, 'line')
    a.socket('grip_r', 'hilt', (0, -5.25, 0))
    a.socket('grip_l', 'hilt', (0, -8, 0))
    a.socket('root', 'hilt', (0, 2, .5))
    a.socket('tip', 'hilt', (0, 31, 1))
    return done(a)
