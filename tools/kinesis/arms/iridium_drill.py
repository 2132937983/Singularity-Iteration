"""The drill of the last stage. Same frame as the mining drill (cell below, loop behind, handle on top), another way to cut: a broadhead of four iridium
blades runs in the middle, four talons run round it the other way. Shut, the talons lie along the blades; open, they swing out and ream a wider hole."""
from hard import *
from block import cube
from _pal import done

O, D, T, F, I, E, B = 'orange', 'dark', 'titan', 'steel', 'iridium', 'ice', 'bright'
HULL = ['55555555', '44444455', '44445533', '33333333']


def make():
    a = Asset('iridium_drill', 1, '铱钻头')
    b = a.part('motor', pivot=(0, 0, -2))
    b.add(cube(-3, -2.5, -6.5, 3, 3.5, 2.5, D, base=2))
    b.add(cube(-3.5, -3, -5.5, 3.5, -1, 1.5, O, base=4))                            # the paint of the family stays below
    b.add(cube(-3.25, -1, -5, 3.25, 0, 1, E))                                       # the coil shows in the gap
    b.add(cube(-4, 0, -6.25, 4, 4, 1.75, I, base=3, left=HULL, right=HULL))
    b.add(cube(-4.25, -3.5, -7.5, 4.25, 3, -6.25, D, base=3))
    b.add(cube(-2.25, -6, -4.5, 2.25, -3, 0, D, base=3), cube(-2.5, -6.5, -3.5, 2.5, -4, -1, O, base=3))
    c = a.part('hood', parent='motor', level=2, pivot=(0, 4, 2))                   # plates that step up and forward over the head
    c.add(cube(-4.75, -4, 1.75, 4.75, 4.5, 4, D, base=3))
    c.add(cube(-3, 4, -1.5, 3, 6, 4.75, I, base=3), cube(-2, 6, .5, 2, 7, 6.5, I, base=3), cube(4.25, -2, .75, 5.75, 4, 4.75, I, base=3), cube(-5.75, -2, .75, -4.25, 4, 4.75, I, base=3))
    h = a.part('handles', parent='motor', level=2, pivot=(0, 3, 0))
    h.add(cube(4, -2, -2.25, 5, .25, -.25, T, base=2), cube(5, -1.75, -2, 9, 0, -.5, D, base=3), cube(9, -2, -2.25, 9.75, .25, -.25, T, base=3))
    h.add(cube(-.75, 1.25, -11, .75, 2.5, -7.5, T, base=2), cube(-.75, -3, -11, .75, -1.75, -7.5, T, base=2), cube(-1, -3.25, -12.25, 1, 2.75, -10.5, D, base=3))
    w = a.part('reamer', pivot=(0, 0, 5), kind='bit')                              # the outer head
    w.add(cube(-4, -4, 4, 4, 4, 6.5, F, base=2), rot(cube(-3.75, -3.75, 4.5, 3.75, 3.75, 6, T, base=2), 'z', 45))
    w.drive('SPIN', 'turn', (0, 0, 1), -360, 0, 1, 'line')
    for i in range(4):                                                             # an arm, and a talon that stays parallel to the axis when the arm swings out
        at = lambda *p: tuple(turn('z', 90 * i) @ np.array(p, float))
        m = a.part('arm_%d' % i, parent='reamer', level=2, pivot=at(5, 0, 6), kind='bit')
        m.add(rot(cube(3.75, -1.25, 5, 6.5, 1.25, 10.75, T, base=2), 'z', 90 * i))
        m.drive('OPEN', 'turn', at(0, 1, 0), 45, 0, 1, 'glide')
        n = a.part('talon_%d' % i, parent='arm_%d' % i, level=2, pivot=at(5.5, 0, 10.5), kind='bit')
        n.add(rot(cube(5.25, -1.5, 8.5, 7.5, 1.5, 14, T, base=2) + cube(4.5, -1.25, 14, 6.75, 1.25, 17, T, base=2) + cube(3.75, -.75, 17, 5.75, .75, 19, I, base=3), 'z', 90 * i))
        n.drive('OPEN', 'turn', at(0, 1, 0), -45, 0, 1, 'glide')
    t = a.part('bit', pivot=(0, 0, 5), kind='bit')                                 # the broadhead
    t.drive('SPIN', 'turn', (0, 0, 1), 360, 0, 1, 'line')
    t.drive('WORK', 'move', (0, 0, 1), 1.5, 0, 1, 'glide')
    t.add(cube(-2, -2, 5, 2, 2, 7, F, base=1))
    z = 6.5
    for R, l, core in ((6, 4.5, 2.25), (5, 3.75, 1.75), (3.75, 3.25, 1.25), (2.25, 2.75, .75)):
        t.add(cube(-core, -core, z, core, core, z + l, D, base=3))
        for i in range(4):
            t.add(rot(cube(core - .5, -.5, z, R, .75, z + l, I, base=3), 'z', 45 + 90 * i))
        z += l
    t.add(cube(-.5, -.5, z, .5, .5, z + 2, B, base=4))
    a.socket('grip_r', 'handles', (0, -.25, -11.25))
    a.socket('grip_l', 'handles', (7, -.75, -1.25))
    a.socket('tip', 'bit', (0, 0, z + 2))
    return done(a)
