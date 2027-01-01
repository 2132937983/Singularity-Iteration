"""Not equipment: what the tools work on. A face of rock that gives way pixel by pixel, a trunk with the cut of the saw in it, and what flies off."""
from hard import *
from block import cube
import random


def pit(x, y, z, cx, cy, r, d, m):
    """A block with a square hole of half width r and depth d at (cx, cy) in its near face."""
    x0, x1, y0, y1 = max(x, cx - r), min(x + 16, cx + r), max(y, cy - r), min(y + 16, cy + r)
    q = cube(x, y, z + d, x + 16, y + 16, z + 16, m)
    for a in ((x, y, x0, y + 16), (x1, y, x + 16, y + 16), (x0, y, x1, y0), (x0, y1, x1, y + 16)):
        if a[2] - a[0] > .01 and a[3] - a[1] > .01:
            q += cube(a[0], a[1], z, a[2], a[3], z + d, m)
    return q


def make():
    w = Asset('ref_rock', 1, '石壁')
    p = w.part('wall')
    for x in (-40, -24, -8, 8):                                                    # the near side is cut away, so that one sees the bit in the rock
        for y in (0, 16, 32):
            for z in (0, 16, 32):
                if (x == 8 and z < 32) or (x, y) == (-8, 32) and z < 32:
                    continue
                if (x, y) not in ((-8, 0), (-8, 16)) or z == 32:
                    p.add(cube(x, y, z, x + 16, y + 16, z + 16, 'stone'))
    for b in range(2):                                                             # two blocks to cut, each in four states
        for k, (r, d) in enumerate(((0, 0), (3, 2), (5, 4), (7, 7))):
            w.part('core%d_%d' % (b, k)).add(cube(-8, 0, 16 * b, 8, 16, 16 * b + 16, 'stone') if k == 0 else pit(-8, 0, 16 * b, -2.5, 9, r, d, 'stone'))
    t = Asset('ref_log', 1, '树干')
    p = t.part('trunk')
    for y in (0, 16, 32):
        if y:
            p.add(cube(-8, y, 0, 8, y + 16, 16, 'bark'))
    for k in range(5):                                                             # the cut: as wide as the bar, one step deeper each time
        q = t.part('cut%d' % k)
        d = k * 2.5
        q.add(cube(-8, 0, 0, -1, 16, 16, 'bark') + cube(3, 0, 0, 8, 16, 16, 'bark') + cube(-1, 0, d, 3, 16, 16, 'bark' if k == 0 else 'wood'))
    c = Asset('ref_chips', 1, '碎屑')
    r = random.Random(3)
    for m in ('stone', 'wood', 'steel'):
        for i in range(4):
            s = (1.5, 1, 1, .75)[i] / 2
            c.part('%s%d' % (m, i)).add(cube(-s, -s * (1, .5)[i % 2], -s, s, s * (1, .5)[i % 2], s, m, base=2 + i % 2, plain=True))
    d = Asset('ref_dummy', 1, '靶子')                                              # a dummy to strike at: it stands on a spring, and it can be cut in two
    d.part('foot').add(cube(-5, 0, -5, 5, 1.5, 5, 'bark'), cube(-1, 1.5, -1, 1, 5, 1, 'bark'))
    d.part('lower').add(cube(-1, 5, -1, 1, 10, 1, 'bark'), cube(-4, 10, -2, 4, 20, 2, 'wood'))
    d.part('upper').add(cube(-4, 20, -2, 4, 25, 2, 'wood'), cube(-9, 21, -1, 9, 24, 1, 'bark'), cube(-4, 25, -4, 4, 33, 4, 'wood'))
    b = Asset('ref_base', 1, '石台')                                               # what the machine stands on
    b.part('base').add(cube(-8, 0, -8, 8, 16, 8, 'stone'))
    return [w, t, c, d, b]
