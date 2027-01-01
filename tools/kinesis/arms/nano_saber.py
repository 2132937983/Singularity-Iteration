"""The nano blade. It stands along y, its edge looks to +z. Two black blades with the current in the gap between them: the front one cuts, the rear one is the
spine. Shut, three lengths of both lie inside each other in the case above the grip and only the point looks out; open, they run out and lock, and the two guards that hung round the fist swing up to a V."""
from hard import *
from block import cube
from _pal import sides, cols

G, T, D, E = 'graphite', 'titan', 'dark', 'green'


def make():
    a = Asset('nano_saber', 1, '纳米剑')
    b = a.part('hilt', pivot=(0, 0, 0))
    b.add(cube(-1.25, -8, -1.75, 1.25, 0, 1.75, D, base=3), cube(-1.5, -4.5, -2.25, 1.5, -3.5, 2.25, T, base=2))
    b.add(cube(-1.75, -10, -2.5, 1.75, -8, 2.5, G, base=3), cube(-1.25, -11.5, -2, 1.25, -9.5, 1, T, base=2))
    b.add(cube(-2, -1, -4.25, 2, 2, 5.25, T, base=2, **sides(3, '4444333322', '5555544444', '2222222222')))
    b.add(cube(-2.5, 2, 1, 2.5, 11, 6, G, base=3, front=cols(9, '43334', '55555', '22222'), **sides(9, '44332', '55544', '33222')))
    b.add(cube(-2.5, 2, -5, 2.5, 9, 0, G, base=3, back=cols(7, '43334', '55555', '22222'), **sides(7, '43322', '55444', '32222')), cube(-1.75, 1.5, 0, 1.75, 8.25, 1, E))
    f = a.part('guard_front', parent='hilt', level=2, pivot=(0, 1, 6))             # shut, both guards hang down round the fist
    f.add(cube(-1.5, -8, 5.25, 1.5, 2.25, 7.5, T, base=3), cube(-1, -12, 6.25, 1, -8, 7.5, T, base=3))
    f.drive('OPEN', 'turn', (1, 0, 0), -135, .2, 1, 'glide')
    r = a.part('guard_back', parent='hilt', level=2, pivot=(0, 1, -5))
    r.add(cube(-1.5, -6, -6.5, 1.5, 2.25, -4.25, T, base=3), cube(-1, -10, -6.5, 1, -6, -5.25, T, base=3))
    r.drive('OPEN', 'turn', (1, 0, 0), 112.5, .2, 1, 'glide')
    for i, (x, way, up, z0, top) in enumerate(((1.75, 7.5, 0, -4, 9), (1.25, 12.5, 2, -3, 9), (.75, 17.25, 4, -2, 6))):
        p = a.part('blade_%d' % i, level=2, pivot=(0, 5, 0), kind='blade')          # up: shut, each stands out of the one before, and the point out of the case
        n, q = top - 1, []
        q += cube(-x, 1, 1, x, top, 4, G, base=4, **sides(n, '543', '554', '432')) + cube(-x + .5, 1, 4, x - .5, top, 5 - .25 * i, T, base=5, **sides(n, '5'))
        q += cube(-x, 1, z0, x, top - 1, 0, G, base=4, **sides(n - 1, '4332'[:-z0], '5544'[:-z0], '3222'[:-z0])) + cube(-x + .25, 1, 0, x - .25, top - 1 - i * .25, 1, E)
        if i == 2:                                                                  # the point: the front blade runs on, past the gap
            q += cube(-.75, 6, 2, .75, 8, 4, G, base=4, **sides(2, '54', '55')) + cube(-.75, 8, 3, .75, 10, 4, G, base=4, **sides(2, '5')) + cube(-.25, 5.75, 4, .25, 11.75, 4.5, T, base=5, **sides(6, '5'))
        for f in q:
            f.v = f.v + np.array([0, up, 0])
        p.add(q)
        p.drive('OPEN', 'move', (0, 1, 0), way, 0, .8, 'glide')
    a.socket('grip_r', 'hilt', (0, -3.5, 0), fwd=(0, 0, 1))
    a.socket('grip_l', 'hilt', (0, -7, 0), fwd=(0, 0, 1))
    a.socket('tip', 'blade_2', (0, 15.75, 4), fwd=(0, 1, 0), up=(0, 0, -1))
    return a
