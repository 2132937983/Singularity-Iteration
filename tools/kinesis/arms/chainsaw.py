"""The chainsaw: a small motor and a long bar, two fifths to three fifths. The chain has few and coarse cutters; the front hand lies behind a guard, two spikes
hold the trunk. Shut, the bar is drawn back; open, it runs out by five pixels."""
from hard import *
from block import cube
from _pal import done

O, D, T, F, B = 'orange', 'dark', 'titan', 'steel', 'bright'
SIDE = ['5555555555', '4444444443', '4444444433', '4444444333', '3333333333', '2222222222']
P, H, Z = 3, 2.25, 15              # from cutter to cutter, half height of the bar with its groove, middle of its nose (shut)


def make():
    a = Asset('chainsaw', 1, '电动链锯')
    b = a.part('motor', pivot=(0, 0, -2))
    b.add(cube(-3.5, -2.5, -6, 3.5, 3.5, 4, O, base=3, left=SIDE, right=SIDE))
    b.add(cube(-3, -4, -7, 3, -2.5, 3.5, D, base=3), cube(-3.25, -2, -7.5, 3.25, 3, -6, D, base=3))
    b.add(cube(-2, 3.5, -5.5, 2, 5, 1, D, base=3))
    b.add(cube(-2.25, -3.25, 4, 2.25, 3.25, 6, D, base=3))                            # the chain turns round in here
    c = a.part('cover_l', parent='motor', level=2, pivot=(4, 0, 3))
    c.add(cube(3.5, -2.5, .5, 4.25, 2.5, 5.5, T, base=3))
    d = a.part('spikes_l', parent='motor', level=2, pivot=(2, 0, 6))
    for y in (-2.75, 1.5):
        d.add(cube(1.25, y, 5.5, 2.5, y + 1.25, 8, B, base=2))
    h = a.part('handles', parent='motor', level=2, pivot=(0, 3, 0))
    h.add(cube(-1, 1.25, -11.5, 1, 2.75, -7.5, D, base=3), cube(-.75, -3.5, -11.5, .75, -2.25, -7, T, base=2), cube(-1, -3.75, -13, 1, 3, -11.5, T, base=2))
    h.add(cube(3.5, 1, -4, 4.75, 7.5, -2.75, T, base=2), cube(-4.75, 1, -4, -3.5, 7.5, -2.75, T, base=2), cube(-4.75, 7.5, -4.25, 4.75, 9, -2.5, D, base=3))
    g = a.part('guard', parent='motor', level=2, pivot=(0, 4, 2))                     # in front of the hand
    g.add(rot(cube(-3, 3.5, 1.5, 3, 9, 2.75, T, base=3), 'x', 22.5, (0, 4, 2)))
    g.drive('WORK', 'turn', (1, 0, 0), -22.5, 0, 1, 'glide')
    r = a.part('bar', pivot=(0, 0, 6))
    r.drive('OPEN', 'move', (0, 0, 1), 5, 0, .8, 'glide')
    r.add(cube(-.5, -1.5, -1, .5, 1.5, Z + 1, B, base=2), cube(-1, 1.5, -1, 1, H, Z, D, base=3), cube(-1, -H, -1, 1, -1.5, Z, D, base=3))
    for k, (y, z) in enumerate(((H, 1), (1.75, 1.75), (1, H))):                       # the groove goes round the nose in three steps
        r.add(cube(-1 + k * .01, -y, Z, 1 - k * .01, y, Z + z, D, base=3))
    cut = lambda z: cube(-1.25, H, z - .9, 1.25, H + .75, z + .9, F, base=3) + cube(-1.5, H + .75, z - .75, 1.5, H + 2, z + .75, B, base=3)
    for name, at, way in (('chain_top', 1, 1), ('chain_low', 0, -1)):
        p = a.part(name, parent='bar', level=2, pivot=(0, 0, Z), kind='bit')
        for k in range(at, at + 5):
            p.add(cut(Z - k * P) if way > 0 else rot(cut(Z - k * P), 'x', 180, (0, 0, Z - k * P)))
        p.drive('SPIN', 'move', (0, 0, way), P, 0, 1, 'line')
    n = a.part('chain_nose', parent='bar', level=2, pivot=(0, 0, Z), kind='bit')
    for k in range(3):
        n.add(rot(cut(Z), 'x', 60 * k, (0, 0, Z)))
    n.drive('SPIN', 'turn', (1, 0, 0), 60, 0, 1, 'line')
    a.socket('grip_r', 'handles', (0, 1.5, -9.75))
    a.socket('grip_l', 'handles', (4.25, 4.5, -3.25))
    a.socket('tip', 'bar', (0, 0, Z + H + 2))
    return done(a)
