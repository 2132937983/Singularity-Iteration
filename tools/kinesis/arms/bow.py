"""The nano bow, in the plane of y and z; it shoots to +z. The hand lies below the way of the bolt. Two limbs of two black plates each, the current between them; the string is a line of the field that
stands between the tips. Shut, both limbs lie forward beside the riser, like a fork; open, they swing out and the string lights up. Drawn, the limbs bend and a bolt grows."""
import math
from hard import *
from block import cube
from _pal import lit, done

G, T, D, E, F = 'graphite', 'titan', 'dark', 'green', 'steel'
R = (0, 2, .75)                              # where the arms of the riser begin to lean
UP = tuple(turn('x', -22.5) @ (np.array([0, 6.5, .75]) - np.array(R)) + np.array(R))    # where a limb turns
Z0, PULL = -9, 6                             # where the string stands, how far it is drawn
A, B = 22.5, 22.5                            # how far a limb leans back, and its outer half once more
BEND = (7, 11)                               # by how much each half gives way at full draw
Y = 7                                        # how long the inner half is


def tip(d):
    """Where the string leaves the upper limb at draw d: (y, z)."""
    r = lambda p, c, t: turn('x', t) @ (np.array(p, float) - c) + c
    c0 = np.array(UP, float); c1 = c0 + [0, Y, 0]
    return r(r(c1 + [0, 7.5, -.5], c1, -B - BEND[1] * d), c0, -A - BEND[0] * d)


def make():
    a = Asset('bow', 1, '纳米复合弓')
    b = a.part('riser', pivot=(0, 0, 0))
    b.add(cube(-1, -5.5, -5, 1, -1.5, -3, D, base=3), cube(-.75, -2, -4.5, .75, -1, .5, T, base=2), cube(-.75, -6, -4.5, .75, -5, 0, T, base=2), cube(-.75, -4, 2.5, .75, 4, 4, T, base=3), cube(-1.25, -3.5, .5, 1.25, 3.5, 2, G, base=3), cube(-.5, -2, 2, .5, 2, 2.75, E))
    b.add(cube(-1.25, -1.75, 3.5, 1.25, 1.75, 6, G, base=3), cube(-.5, -.75, 6, .5, .75, 7.25, T, base=3))
    arm = rot(cube(-1.5, 2, -1, 1.5, 7.25, 2.25, G, base=3) + cube(-.75, 2.75, 2.25, .75, 6, 3.25, T, base=2), 'x', -22.5, R)
    b.add(arm, rot(arm, 'z', 180))
    for s, n in ((1, 'up'), (-1, 'low')):
        m = lambda q: q if s > 0 else rot(q, 'z', 180)
        v = lambda p: (p[0] * s, p[1] * s, p[2])
        fold = lambda q: m(rot(move(q, *UP), 'x', 90, UP))
        at = lambda p: v(tuple(turn('x', 90) @ np.array(p, float) + np.array(UP)))
        l = a.part('limb_' + n, level=2, pivot=v(UP))                                # two plates, drawn with the joint at 0
        l.add(fold(lit(cube(-2, -.75, .25, 2, Y, 2, G, base=3)) + cube(-1.25, 0, -.25, 1.25, Y - 1, .25, E) + cube(-1.75, -.75, -1.75, 1.75, Y - 1.5, -.25, G, base=3) + cube(-1, 1.5, 2, 1, Y + 1, 2.75, T, base=3)))
        l.drive('OPEN', 'turn', (s, 0, 0), -90 - A, 0, .7, 'glide')
        l.drive('DRAW', 'turn', (s, 0, 0), -BEND[0], 0, 1, 'line')
        o = a.part('tip_' + n, parent='limb_' + n, level=2, pivot=at((0, Y, 0)))
        q = lit(cube(-1.5, -1, -.25, 1.5, 7.5, 1.25, G, base=3)) + cube(-1, 0, -.75, 1, 6, -.25, E) + cube(-1, 6.5, -1, 1, 8.5, 1, T, base=3)
        q += rot(cube(-.5, 7.5, -.5, .5, 11.5, .75, T, base=3), 'x', 45, (0, 8, 0))
        o.add(fold(move(q, 0, Y, 0)))
        o.drive('OPEN', 'turn', (s, 0, 0), -B, .2, .8, 'glide')
        o.drive('DRAW', 'turn', (s, 0, 0), -BEND[1], 0, 1, 'line')
        # the string: built small inside the riser, it goes back to its place and reaches for the tip
        L = lambda d: math.hypot(tip(d)[1], tip(d)[2] - (Z0 - PULL * d))
        W = lambda d: math.degrees(math.atan2(tip(d)[2] - (Z0 - PULL * d), tip(d)[1]))
        g = a.part('string_' + n, level=2, pivot=(0, 0, 1.25), kind='glow')
        g.add(m(cube(-.25, 0, 1, .25, 1, 1.5, E)))
        g.drive('OPEN', 'move', (0, 0, -1), 1.25 - Z0, .7, .75, 'line')
        for i in range(3):
            g.drive('DRAW', 'move', (0, 0, -1), PULL / 3, i / 3, (i + 1) / 3, 'line')
        g.drive('OPEN', 'turn', (s, 0, 0), W(0), .7, .75, 'line')
        for i in range(3):
            g.drive('DRAW', 'turn', (s, 0, 0), W((i + 1) / 3) - W(i / 3), i / 3, (i + 1) / 3, 'line')
        g.drive('OPEN', 'grow', (0, 1, 0), L(0) - 1, .75, 1, 'glide')
        for i in range(3):
            g.drive('DRAW', 'grow', (0, 1, 0), L((i + 1) / 3) / L(i / 3) - 1, i / 3, (i + 1) / 3, 'line')
    q = a.part('bolt', level=2, pivot=(0, 0, 3), kind='glow')
    q.add(cube(-.5, -.5, 3, .5, .5, 4, E))
    q.drive('DRAW', 'move', (0, 0, -1), PULL - Z0 + 3, 0, 1, 'line')
    q.drive('DRAW', 'grow', (0, 0, 1), 22, 0, 1, 'line')
    a.socket('grip_r', 'riser', (0, -3.5, -4))
    a.socket('grip_l', 'bolt', (0, 0, 3))
    a.socket('string', 'bolt', (0, 0, 3))
    a.socket('tip', 'riser', (0, 0, 7.25))
    a.socket('string_up', 'string_up', (0, 1, 1.25))
    a.socket('string_low', 'string_low', (0, -1, 1.25))
    return done(a)
