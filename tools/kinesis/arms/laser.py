"""The mining laser. Capacitors at the shoulder pump a crystal as long as a forearm; it lies between two rails that end in the fork that focuses the beam.
Shut, covers lie over the crystal. Open, the rails part and the covers fold down: their insides are the copper fins that carry the heat away."""
from hard import *
from block import cube
from _pal import lit, done

A, D, T, F, C, E, B = 'plate', 'dark', 'titan', 'steel', 'copper', 'ruby', 'bright'


def make():
    a = Asset('laser', 1, '采矿镭射枪')
    b = a.part('body', pivot=(0, 0, 0))
    b.add(cube(-3.5, -3, -10, 3.5, 5, 5, D, base=3), cube(-4, 0, -9, 4, 6, 3, A, base=3))
    b.add(cube(-5, -4.5, -17, 5, 7, -8, A, base=3), cube(-4, -5, -18.5, 4, 7.5, -17, D, base=3))
    for z in (-15.5, -12.75, -10):
        b.add(cube(-5.5, -2.5, z, 5.5, 5, z + 1.5, C, base=3))
    b.add(cube(-1.5, 0, 5, 1.5, 3, 7, B, base=3), cube(-1, .5, 7, 1, 2.5, 21, E), cube(-1.5, 0, 21, 1.5, 3, 24, B, base=3))     # mirror, crystal, mirror
    g = a.part('grip', parent='body', level=2, pivot=(0, -4, -12))                # under the capacitors: the weight lies over the hand
    g.add(rot(cube(-1.5, -12.5, -14.5, 1.5, -4, -11, D, base=3) + cube(-1.75, -13.5, -15, 1.75, -12, -10.5, T, base=2), 'x', 22.5, (0, -4, -12)))
    g = a.part('foregrip', parent='body', level=2, pivot=(0, -3, -4))               # behind the fins: the hand stays cool
    g.add(cube(-1.5, -10, -5.5, 1.5, -3, -2.5, D, base=3), cube(-2, -5, -6.5, 2, -2.75, -1.5, T, base=2))
    u = a.part('rail_up', parent='body', level=2, pivot=(0, 5, 5))
    u.add(cube(-3, 3, 4, 3, 7, 26, A, base=3), cube(-2, 7, 2, 2, 8.5, 18, T, base=3), cube(-2, 3, 26, 2, 5.5, 31, F, base=3))
    u.drive('OPEN', 'move', (0, 1, 0), 1.5, 0, .6, 'glide')
    u.drive('KICK', 'move', (0, 0, -1), 2, 0, 1, 'line')
    l = a.part('rail_low', parent='body', level=2, pivot=(0, -2, 5))
    l.add(cube(-3, -4, 4, 3, 0, 24, A, base=2), cube(-2, -2.5, 24, 2, 0, 31, F, base=3))
    l.drive('OPEN', 'move', (0, -1, 0), 1.5, 0, .6, 'glide')
    l.drive('KICK', 'move', (0, 0, -1), 2, 0, 1, 'line')
    for n, z in (('a', 5.5), ('b', 14.5)):
        c = a.part('cover_%s_l' % n, parent='rail_low', level=2, pivot=(3.75, -3, z))
        c.add(lit(cube(3, -3.5, z, 4.5, 6, z + 8.5, T, base=2)), *[cube(1.75, -1.5, z + k, 3, 5, z + k + 1, C, base=3) for k in (.75, 2.75, 4.75, 6.75)])
        c.drive('OPEN', 'turn', (0, 0, 1), -67.5, .2, 1, 'glide')
    a.socket('grip_r', 'grip', (0, -7.75, -14))
    a.socket('grip_l', 'foregrip', (0, -7.25, -4))
    a.socket('tip', 'body', (0, 1.5, 31))
    return done(a)
