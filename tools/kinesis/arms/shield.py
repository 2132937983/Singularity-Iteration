"""The blast shield. A plough: one bright keel, thick as a share below, and two slabs that lean back from it, so that the blow parts there instead of pushing. The slabs
go down in steps to a point, like a kite, and there is only a slit to look through, under a brow. Two wings slide out from behind them and lean back once more; their
posts stand higher than the slabs, so that it is known by its horns when it is shut. Behind: a beam, a yoke with two grips, and the rams. It has no current."""
from hard import *
from block import cube
from _pal import lit, calm, done

A, D, T, F, B = 'plate', 'dark', 'titan', 'steel', 'bright'
AT = (0, 0, 2.25)


def make():
    a = Asset('shield', 1, '钢制防爆盾')
    lean = lambda q: rot(q, 'y', 22.5, AT)
    k = a.part('keel', pivot=(0, 0, 0))
    k.add(cube(-1.5, -12, .75, 1.5, 10.5, 4.25, F, base=2), cube(-.75, -1.5, 4.25, .75, 9.25, 5.75, B, base=2), cube(-1.25, -11.25, 4.25, 1.25, -1.5, 7.25, B, base=2), cube(-2.25, -9.75, 3, 2.25, -3.5, 5.25, F, base=3), cube(-1, 10.5, 1.25, 1, 12.5, 3.5, F, base=3))
    s = a.part('slab_l', parent='keel', level=1, pivot=(0, 0, 2.25))
    s.add(lean(cube(0, -4, .75, 8.5, 5, 2.25, A, base=2) + cube(0, -7.75, .75, 6.25, -4, 2.25, A, base=2) + cube(0, -11, .75, 3.5, -7.75, 2.25, A, base=2) + cube(0, 6.75, .75, 8.5, 10.25, 2.25, A, base=2)
               + cube(7.5, 5, .75, 8.5, 6.75, 2.25, A, base=2) + cube(0, 5, 1, 7.5, 6.75, 1.75, 'glass', base=4)))
    s.add(lean(lit(cube(.75, -3, 2.25, 8, 4.5, 4, F, base=3)) + cube(.75, -6.75, 2.25, 5.75, -3.25, 3.5, F, base=2) + cube(.75, -10, 2.25, 3, -7.25, 3, F, base=1) + lit(cube(.25, 6.75, 2.25, 8.5, 9.5, 4.5, F, base=3))))
    h = a.part('back', parent='keel', level=2, pivot=(0, 0, 0))
    h.add(cube(-1.25, -9.75, -4, 1.25, 8.5, 1.5, D, base=3), cube(-5.75, 3, -4.75, 5.75, 5, -3, T, base=3), cube(-5.75, -5, -4.75, 5.75, -3, -3, T, base=3))
    for i in (-1, 1):
        h.add(cube(4 * i - .75, -4, -7.5, 4 * i + .75, 4, -6, D, base=3), cube(4 * i - .5, 3.25, -6.75, 4 * i + .5, 4.75, -4.75, T), cube(4 * i - .5, -4.75, -6.75, 4 * i + .5, -3.25, -4.75, T))
    h.drive('KICK', 'move', (0, 0, 1), 1.5, 0, 1, 'line')                            # a blow drives the slab back onto the arms
    w = a.part('wing_l', level=2, pivot=tuple(turn('y', 22.5) @ np.array([8.25, 0, -2.5]) + np.array(AT)))
    w.add(lean(calm(cube(1.5, -4.75, -.75, 8.5, 11, .5, A, base=2), 99) + cube(8.5, -5.5, -1, 10.25, 13.75, 2.75, F, base=2) + cube(3, -2.25, .5, 7.5, 8.5, 1, A, base=3)))
    w.add(lean(cube(1.25, .75, -2, 7, 2, -.75, B, base=2) + cube(1.25, -2, -2, 7, -.75, -.75, B, base=2)))
    out = tuple(turn('y', 22.5) @ np.array([1., 0, 0]))
    w.drive('OPEN', 'move', out, 6.25, 0, .7, 'glide')
    w.drive('OPEN', 'turn', (0, 1, 0), 22.5, .5, 1, 'glide')
    p = a.part('spade', parent='keel', level=2, pivot=(0, -9.5, 0))
    p.add(cube(-1.25, -13.25, 1.25, 1.25, -6.25, 3.75, B, base=1))
    p.drive('OPEN', 'move', (0, -1, 0), 2.75, .3, 1, 'glide')
    a.socket('grip_r', 'back', (-4, 0, -6.75))
    a.socket('grip_l', 'back', (4, 0, -6.75))
    a.socket('tip', 'keel', (0, -2.25, 7))
    return done(a)
