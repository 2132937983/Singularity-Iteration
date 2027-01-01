"""The mining laser. Capacitors at the shoulder pump a crystal as long as a forearm; it lies between two rails that end in the fork that focuses the beam.
Shut, covers lie over the crystal. Open, the rails part and the covers fold down: their insides are the copper fins that carry the heat away."""
from hard import *
from block import cube
from _pal import lit, done

A, D, T, F, C, E, B = 'plate', 'dark', 'titan', 'steel', 'copper', 'ruby', 'bright'


def make():
    a = Asset('laser', 1, '采矿镭射枪')
    b = a.part('body', pivot=(0, 0, 0))
    b.add(cube(-2.5, -2, -6, 2.5, 3.25, 3, D, base=3), cube(-3, 0, -5.5, 3, 4, 2, A, base=3))
    b.add(cube(-3.5, -3, -11, 3.5, 4.5, -5, A, base=3), cube(-3, -3.5, -12, 3, 5, -11, D, base=3))
    for z in (-10, -8.25, -6.5):
        b.add(cube(-4, -1.5, z, 4, 3.25, z + 1, C, base=3))
    b.add(cube(-1, 0, 3, 1, 2, 4.5, B, base=3), cube(-.75, .25, 4.5, .75, 1.75, 13, E), cube(-1, 0, 13, 1, 2, 15, B, base=3))       # mirror, crystal, mirror
    g = a.part('grip', parent='body', level=2, pivot=(0, -2.5, -7.5))             # under the capacitors: the weight lies over the hand
    g.add(rot(cube(-1, -8, -9.25, 1, -2.5, -7, D, base=3) + cube(-1.25, -8.75, -9.75, 1.25, -7.75, -6.5, T, base=2), 'x', 22.5, (0, -2.5, -7.5)))
    g = a.part('foregrip', parent='body', level=2, pivot=(0, -2, -2))               # behind the fins: the hand stays cool
    g.add(cube(-1, -6.5, -2.75, 1, -2, -.75, D, base=3), cube(-1.25, -3.25, -3.25, 1.25, -1.75, -.25, T, base=2))
    u = a.part('rail_up', parent='body', level=2, pivot=(0, 3, 3))
    u.add(cube(-2, 2, 2.5, 2, 4.75, 16, A, base=3), cube(-1.25, 4.75, 1.5, 1.25, 5.75, 11, T, base=3), cube(-1.25, 2, 16, 1.25, 3.75, 20, F, base=3))
    u.drive('OPEN', 'move', (0, 1, 0), 1, 0, .6, 'glide')
    u.drive('KICK', 'move', (0, 0, -1), 2, 0, 1, 'line')
    l = a.part('rail_low', parent='body', level=2, pivot=(0, -1, 3))
    l.add(cube(-2, -2.75, 2.5, 2, 0, 15, A, base=2), cube(-1.25, -1.75, 15, 1.25, 0, 20, F, base=3))
    l.drive('OPEN', 'move', (0, -1, 0), 1, 0, .6, 'glide')
    l.drive('KICK', 'move', (0, 0, -1), 2, 0, 1, 'line')
    for n, z in (('a', 3.25), ('b', 9)):
        c = a.part('cover_%s_l' % n, parent='rail_low', level=2, pivot=(2.75, -2, z))
        c.add(lit(cube(2, -2.25, z, 3, 4, z + 5.25, T, base=2)), *[cube(1.25, -1, z + k, 2, 3.25, z + k + .75, C, base=3) for k in (.5, 2, 3.5)])
        c.drive('OPEN', 'turn', (0, 0, 1), -67.5, .2, 1, 'glide')
    a.socket('grip_r', 'grip', (0, -5, -8.75))
    a.socket('grip_l', 'foregrip', (0, -4.75, -1.75))
    a.socket('tip', 'body', (0, 1, 20))
    return done(a)
