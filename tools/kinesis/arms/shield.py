"""The blast shield. A plough: one bright keel, thick as a share below, and two slabs that lean back from it, so that the blow parts there instead of pushing. The slabs
go down in steps to a point, like a kite, and there is only a slit to look through, under a brow. Two wings slide out from behind them and lean back once more; their
posts stand higher than the slabs, so that it is known by its horns when it is shut. Behind: a beam, a yoke with two grips, and the rams. It has no current."""
from hard import *
from block import cube
from _pal import lit, calm, done

A, D, T, F, B = 'plate', 'dark', 'titan', 'steel', 'bright'
AT = (0, 0, 3)


def make():
    a = Asset('shield', 1, '钢制防爆盾')
    lean = lambda q: rot(q, 'y', 22.5, AT)
    k = a.part('keel', pivot=(0, 0, 0))
    k.add(cube(-2, -15.5, 1, 2, 13.5, 5.5, F, base=2), cube(-1, -2, 5.5, 1, 12, 7.25, B, base=2), cube(-1.5, -14.5, 5.5, 1.5, -2, 9.25, B, base=2), cube(-2.75, -12.5, 4, 2.75, -4.5, 6.75, F, base=3), cube(-1.25, 13.5, 1.5, 1.25, 16, 4.5, F, base=3))
    s = a.part('slab_l', parent='keel', level=1, pivot=(0, 0, 3))
    s.add(lean(cube(0, -5, 1, 11, 6.5, 3, A, base=2) + cube(0, -10, 1, 8, -5, 3, A, base=2) + cube(0, -14, 1, 4.5, -10, 3, A, base=2) + cube(0, 8.5, 1, 11, 13, 3, A, base=2)
               + cube(9.5, 6.5, 1, 11, 8.5, 3, A, base=2) + cube(0, 6.5, 1.25, 9.5, 8.5, 2.25, 'glass', base=4)))
    s.add(lean(lit(cube(1, -3.75, 3, 10.25, 5.75, 5, F, base=3)) + cube(1, -8.75, 3, 7.25, -4.25, 4.5, F, base=2) + cube(1, -12.75, 3, 4, -9.25, 4, F, base=1) + lit(cube(.25, 8.5, 3, 11, 12.25, 5.75, F, base=3))))
    h = a.part('back', parent='keel', level=2, pivot=(0, 0, 0))
    h.add(cube(-1.5, -12.5, -5, 1.5, 11, 2, D, base=3), cube(-7.5, 4, -6, 7.5, 6.5, -4, T, base=3), cube(-7.5, -6.5, -6, 7.5, -4, -4, T, base=3))
    for i in (-1, 1):
        h.add(cube(5 * i - 1, -5, -9.5, 5 * i + 1, 5, -7.5, D, base=3), cube(5 * i - .75, 4.25, -8.5, 5 * i + .75, 6.25, -6, T), cube(5 * i - .75, -6.25, -8.5, 5 * i + .75, -4.25, -6, T))
    h.drive('KICK', 'move', (0, 0, 1), 1.5, 0, 1, 'line')                            # a blow drives the slab back onto the arms
    w = a.part('wing_l', level=2, pivot=tuple(turn('y', 22.5) @ np.array([10.5, 0, -3.25]) + np.array(AT)))
    w.add(lean(calm(cube(2, -6, -1, 11, 14, .75, A, base=2), 99) + cube(11, -7, -1.25, 13.25, 17.5, 3.5, F, base=2) + cube(4, -3, .75, 9.5, 11, 1.25, A, base=3)))
    w.add(lean(cube(1.5, 1, -2.5, 9, 2.5, -1, B, base=2) + cube(1.5, -2.5, -2.5, 9, -1, -1, B, base=2)))
    out = tuple(turn('y', 22.5) @ np.array([1., 0, 0]))
    w.drive('OPEN', 'move', out, 8, 0, .7, 'glide')
    w.drive('OPEN', 'turn', (0, 1, 0), 22.5, .5, 1, 'glide')
    p = a.part('spade', parent='keel', level=2, pivot=(0, -12, 0))
    p.add(cube(-1.5, -17, 1.75, 1.5, -8, 4.75, B, base=1))
    p.drive('OPEN', 'move', (0, -1, 0), 3.5, .3, 1, 'glide')
    a.socket('grip_r', 'back', (-5, 0, -8.5))
    a.socket('grip_l', 'back', (5, 0, -8.5))
    a.socket('tip', 'keel', (0, -3, 9))
    return done(a)
