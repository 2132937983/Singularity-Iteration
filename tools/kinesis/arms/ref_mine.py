"""Not equipment: a floor and a wall of plain rock, to judge the size of things."""
from hard import *
from block import cube
import random


def make():
    a = Asset('ref_mine', 1, '石壁')
    g = a.part('floor')
    for x in (-24, -8, 8):
        for z in (-24, -8, 8, 24, 40):
            g.add(cube(x, -16, z, x + 16, 0, z + 16, 'stone'))
    w = a.part('wall')
    for x in (-24, -8, 8):
        for y in (0, 16, 32):
            if (x, y) != (-8, 0):
                w.add(cube(x, y, 40, x + 16, y + 16, 56, 'stone'))
    w.add(cube(-8, 0, 52, 8, 16, 56, 'dirt'))
    c = a.part('chips')
    r = random.Random(4)
    for i in range(26):                                                            # what the bit throws out
        s = r.choice((.5, .75, 1, 1.25))
        d = r.random()
        x, y, z = -3.5 + r.uniform(-9, 9) * (.5 + d), 11 + r.uniform(-10, 10) * (.5 + d), 38 - d * 13
        if y > 1:
            c.add(rot(cube(x, y, z, x + s, y + s, z + s, 'stone', plain=True), 'x', r.choice((0, 22.5, 45)), (x, y, z)))
    return a
