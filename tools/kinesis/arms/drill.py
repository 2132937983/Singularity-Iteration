"""The mining drill: a machine for two hands. The head is as wide as the block that it eats: a stepped cone of steel with two flights of cutters wound round it."""
from hard import *
from block import cube

O, F, D, T, B = 'orange', 'steel', 'dark', 'titan', 'bright'

SIDE = ['55555555555', '44444444443', '44444444433', '44444444333', '44444443333', '44444433333', '33333333333', '22222222222']


def make():
    a = Asset('drill', 1, '采矿钻头')
    b = a.part('motor', pivot=(0, 0, -2))
    b.add(cube(-4.5, -3.5, -9, 4.5, 4.5, 2, O, base=3, left=SIDE, right=SIDE))
    b.add(cube(-5, -4.5, -10.5, 5, 5, -8, D, base=3), cube(-5.25, -4.75, 1, 5.25, 5.25, 3, D, base=3))
    b.add(cube(-4, -4, 3, 4, 4.5, 5, D, base=2), cube(-5.75, -5.5, 5, 5.75, 6, 7.5, F, base=2))
    b.add(cube(-3, -9, -7.5, 3, -4, -.5, D, base=3), cube(-3.5, -9.5, -6, 3.5, -5, -2, O, base=2))       # the cell hangs below
    c = a.part('vent_l', parent='motor', level=2, pivot=(5, 0, -3))
    for z in (-7, -5, -3, -1):
        c.add(cube(4.5, -3.25, z, 5, -1.25, z + 1, D, base=3))
    r = a.part('ram_l', parent='motor', level=2, pivot=(6, 0, 0))                 # two rams press the head into the rock
    r.add(cube(4.5, 2, -7.5, 7, 4.25, 1.5, T, base=2), cube(5.25, 2.5, 1.5, 6.5, 3.75, 5, B, base=2))
    h = a.part('handles', parent='motor', level=2, pivot=(0, 4, 0))
    h.add(cube(0, 4.5, -7, 2, 7, -5.5, T, base=2), cube(0, 4.5, -1.5, 2, 7, 0, T, base=2), cube(-.25, 7, -7.5, 2.25, 8.75, .5, D, base=3))
    h.add(cube(-1, 3, -14.5, 1, 4.5, -10.5, T, base=2), cube(-1, -3, -14.5, 1, -1.5, -10.5, T, base=2), cube(-1.25, -1.5, -15, 1.25, 3, -13, D, base=3))
    t = a.part('bit', pivot=(0, 0, 7), kind='bit')
    z, n, l = 7.5, 8, 2.75
    for i in range(n):                                                             # a stepped cone
        q = 5.25 - i * .6
        t.add(cube(-q, -q, z + i * l, q, q, z + i * l + l, F, base=1))
    for i in range(12):                                                            # two flights wind round it, made of blocks: each a sixteenth of a turn further, and shorter
        R, w, at = 9 - i * .55, 2.1 - i * .09, z + .25 + i * 1.8
        for s in (0, 180):
            t.add(rot(cube(R * .4, -w, at, R, w, at + 2.3 - (i % 2) * .1, B, base=2), 'z', -22.5 * i + s))
    e = z + n * l
    t.add(cube(-.75, -.75, e, .75, .75, e + 2, B, base=3))
    t.drive('SPIN', 'turn', (0, 0, 1), 360, 0, 1, 'line')
    a.socket('grip_r', 'handles', (0, .75, -14))
    a.socket('grip_l', 'handles', (1, 7.75, -3.5))
    a.socket('tip', 'bit', (0, 0, e + 2))
    return a.mirror()
