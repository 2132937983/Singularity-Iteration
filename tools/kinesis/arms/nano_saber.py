"""The nano blade. There is no blade, there are cubes of carbon, and a field that puts them in order; light is where the current jumps from one to the next. Shut,
only the grip is there. Open, they come out of its mouth one behind the other, the farthest first, and click into their rows. SWING: a wide cut, the back row runs
ahead and the blade is long and thin. WIDE: a heavy one, the far end comes down before the edge and is the head of an axe. Every cube is a component, so a blow can
knock some out of their places (Swarm). It is built as it stands when it is open; the edge looks to +z."""
from hard import *
from block import cube
from _pal import done, calm

G, T, D, E, B = 'graphite', 'titan', 'dark', 'green', 'bright'
MOUTH = np.array([0, 1, 0])


def make():
    a = Asset('nano_saber', 1, '纳米剑')
    a.shut = True
    h = a.part('hilt', pivot=(0, 0, 0))
    h.add(cube(-1, -10, -1.25, 1, -2, 1.25, D, base=3), cube(-1.25, -6, -1.5, 1.25, -5, 1.5, T, base=2), cube(-1.25, -11, -1.5, 1.25, -10, 1.5, T, base=3))
    h.add(cube(-1.25, -2, .75, 1.25, 2.5, 2, G, base=3), cube(-1.25, -2, -2, 1.25, 1.75, -.75, G, base=3), cube(-1, -2, -.75, 1, .75, .75, D, base=2), cube(-.75, .75, -.75, .75, 1.25, .5, E))
    #         y from, to, z from, to, half its thickness; what the long form does with it (up, ahead); what the heavy form does
    rows = [('s0', 2.75, 7, -2, 0, .75, None, None), ('s1', 7.5, 10, -2, 0, .75, None, None), ('s2', 10.5, 15, -2, 0, .75, (19.5, 2), None), ('s3', 15.5, 18, -2, 0, .75, (12, 2), None), ('s4', 18.5, 23, -2, 0, .75, (3, 0), None),
            ('e0', 4.5, 8.5, .5, 2, .75, None, None), ('e1', 9, 12.5, .5, 2, .75, None, None), ('e2', 13, 17, .5, 2, .75, None, None), ('e3', 17.5, 20.5, .5, 2, .75, None, None), ('e4', 21, 25, .5, 2, .75, None, (-6, 2.75)),
            ('f0', 23.5, 26.5, -1.25, 0, .5, (3.25, 0), (-3, 1.75)), ('f1', 25.5, 28.5, .5, 2, .5, (9, 0), (-6, 2.75)), ('f2', 29.5, 32, .75, 2, .5, (9.5, 0), (-12.5, 5))]
    rows.sort(key=lambda r: -r[2])                                                 # the farthest comes out first
    n = len(rows)
    beside = lambda a0, a1, b0, b1: min(a1, b1) - max(a0, b0) > .1
    for k, (name, y0, y1, z0, z1, x, long, wide) in enumerate(rows):
        y, z = (y0 + y1) / 2, (z0 + z1) / 2
        p = a.part('bit_' + name, level=2, pivot=(0, y, z), kind='bit')
        # the light is where the next cube is, and nowhere else
        side = lambda test: .25 if any(test(*r[1:5]) for r in rows if r[0] != name) else -.25
        up, down = side(lambda a0, a1, b0, b1: 0 < a0 - y1 < .75 and beside(z0, z1, b0, b1)), side(lambda a0, a1, b0, b1: 0 < y0 - a1 < .75 and beside(z0, z1, b0, b1))
        fore, aft = side(lambda a0, a1, b0, b1: 0 < b0 - z1 < .75 and beside(y0, y1, a0, a1)), side(lambda a0, a1, b0, b1: 0 < z0 - b1 < .75 and beside(y0, y1, a0, a1))
        p.add(calm(cube(-x, y0, z0, x, y1, z1, G, base=3 + (name in ('s1', 's3', 'e0', 'e3', 'f1'))), 9), cube(.25 - x, y0 - down, z0 - aft, x - .25, y1 + up, z1 + fore, E))
        if name[0] == 'e' or name in ('f1', 'f2'):                                 # what cuts
            p.add(cube(-.25, y0, z1, .25, y1, z1 + .75, B, base=5, plain=True))
        start, there = .56 * k / n, .56 * k / n + .44
        p.drive('OPEN', 'move', (0, 1, 0), MOUTH[1] - y, there - .1, start, 'line')
        p.drive('OPEN', 'move', (0, 0, 1), -z, there, there - .13, 'glide')
        for ch, to in (('SWING', long), ('WIDE', wide)):
            if to:
                p.drive(ch, 'move', (0, *to), float(np.hypot(*to)), 0, 1, 'line')
        p.drive('OPEN', 'grow', (1, 1, 1), -1, start + .12, start, 'line')
    a.socket('grip_r', 'hilt', (0, -5.5, 0))
    a.socket('grip_l', 'hilt', (0, -9, 0))
    a.socket('root', 'hilt', (0, 3, 1))
    a.socket('tip', 'hilt', (0, 31, 2))                                            # where it is when the blade is open: what is not there yet still has to be held the right way round
    return done(a)
