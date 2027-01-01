"""The mining drill: a machine for two hands, short and thick. The head is wider than the hull: a stepped cone of steel with two flights of cutters wound round it."""
from hard import *
from block import cube

O, F, D, T, B = 'orange', 'steel', 'dark', 'titan', 'bright'

SIDE = ['55555555', '44444443', '44444433', '44444333', '33333333', '22222222']


def make():
    a = Asset('drill', 1, '采矿钻头')
    b = a.part('motor', pivot=(0, 0, -2))
    b.add(cube(-3.5, -2.5, -6, 3.5, 3.5, 2, O, base=3, left=SIDE, right=SIDE))
    b.add(cube(-4, -3.25, -7.25, 4, 4, -5.5, D, base=3), cube(-4, -3.25, 1.25, 4, 4, 2.5, D, base=3))
    b.add(cube(-3, -2.5, 2.5, 3, 3, 3.5, D, base=2), cube(-4.5, -4.25, 3.5, 4.5, 4.75, 5.25, F, base=2))
    b.add(cube(-2.25, -6.5, -5, 2.25, -3, 0, D, base=3), cube(-2.5, -7, -4, 2.5, -4, -1, O, base=2))         # the cell hangs below
    c = a.part('vent_l', parent='motor', level=2, pivot=(4, 0, -2))
    for z in (-4.5, -2.5, -.5):
        c.add(cube(3.5, -2.25, z, 4, -.75, z + 1, D, base=3))
    r = a.part('ram_l', parent='motor', level=2, pivot=(4, 0, 0))                 # two rams press the head into the rock
    r.add(cube(3.5, 1.5, -5, 5.5, 3.25, 1, T, base=2), cube(4, 1.75, 1, 5, 2.75, 3.5, B, base=2))
    h = a.part('handles', parent='motor', level=2, pivot=(0, 3, 0))
    h.add(cube(-1.5, 3.5, -5, 1.5, 5, .75, D, base=3), cube(4, -1.25, -.25, 5, 1, 1.75, T, base=2), cube(5, -1, 0, 9, .75, 1.5, D, base=3), cube(9, -1.25, -.25, 9.75, 1, 1.75, T, base=3))      # the second hand holds it at the side, below the way of the eye
    h.add(cube(-.75, 2, -10.5, .75, 3.25, -7, T, base=2), cube(-.75, -2.5, -10.5, .75, -1.25, -7, T, base=2), cube(-1, -2.75, -11.75, 1, 3.5, -10, D, base=3))
    t = a.part('bit', pivot=(0, 0, 5), kind='bit')
    z, n, l = 5.25, 6, 2.25
    for i in range(n):                                                             # a stepped cone
        q = 4 - i * .6
        t.add(cube(-q, -q, z + i * l, q, q, z + i * l + l, F, base=1))
    for i in range(8):                                                             # two flights wind round it, made of blocks: each a sixteenth of a turn further, and shorter
        R, w, at = 7.25 - i * .68, 1.9 - i * .11, z + .25 + i * 1.65
        for s in (0, 180):
            t.add(rot(cube(R * .4, -w, at, R, w, at + 2.1 - (i % 2) * .1, B, base=2), 'z', -22.5 * i + s))
    e = z + n * l
    t.add(cube(-.5, -.5, e, .5, .5, e + 1.5, B, base=3))
    t.drive('SPIN', 'turn', (0, 0, 1), 360, 0, 1, 'line')
    a.socket('grip_r', 'handles', (0, .25, -10.75))
    a.socket('grip_l', 'handles', (7, 0, .75))
    a.socket('tip', 'bit', (0, 0, e + 1.5))
    return a.mirror()
