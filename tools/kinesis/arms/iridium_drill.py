"""The drill of the last stage. Same frame as the mining drill (cell below, loop behind, handle on top), another way to cut: a broadhead of four iridium
blades runs in the middle, four talons run round it the other way. Shut, the talons lie along the blades; open, they swing out and ream a wider hole."""
from hard import *
from block import cube
from _pal import done

O, D, T, F, I, E, B = 'orange', 'dark', 'titan', 'steel', 'iridium', 'ice', 'bright'
HULL = ['555555555555', '444444444455', '444444444554', '444444445533', '333333333333']


def make():
    a = Asset('iridium_drill', 1, '铱钻头')
    b = a.part('motor', pivot=(0, 0, -2))
    b.add(cube(-4, -3.5, -9.5, 4, 4.5, 3, D, base=2))
    b.add(cube(-4.75, -4, -8.5, 4.75, -1, 2, O, base=4))                            # the paint of the family stays below
    b.add(cube(-4.25, -1, -8, 4.25, 0, 1.5, E))                                     # the coil shows in the gap
    b.add(cube(-5.5, 0, -9.5, 5.5, 5, 2.5, I, base=3, left=HULL, right=HULL))
    b.add(cube(-5.75, -4.75, -11, 5.75, 4, -9.5, D, base=3))
    b.add(cube(-3, -8.5, -7, 3, -4, -1, D, base=3), cube(-3.5, -9.25, -5.5, 3.5, -5, -2.5, O, base=3))
    c = a.part('hood', parent='motor', level=2, pivot=(0, 6, 2))                   # three plates that step up and forward over the head
    c.add(cube(-6.5, -5.5, 2.5, 6.5, 6, 5.5, D, base=3))
    c.add(cube(-4.5, 5, -2, 4.5, 8, 6.5, I, base=3), cube(-3, 8, 1, 3, 9.25, 9, I, base=3), cube(5.5, -2.5, 1, 7.5, 5.5, 6.5, I, base=3), cube(-7.5, -2.5, 1, -5.5, 5.5, 6.5, I, base=3))
    r = a.part('ram_l', parent='motor', level=2, pivot=(6, 0, 0))
    r.add(cube(5.5, .75, -8, 7, 3.25, 1, T, base=2))
    h = a.part('handles', parent='motor', level=2, pivot=(0, 4, 0))
    h.add(cube(-1, 5, -9, 1, 7.5, -7.5, T, base=2), cube(-1.25, 7.5, -9.5, 1.25, 9.25, -1, D, base=3))
    h.add(cube(-1, 1.75, -15, 1, 3.25, -11, T, base=2), cube(-1, -4, -15, 1, -2.5, -11, T, base=2), cube(-1.25, -4.5, -16.5, 1.25, 3.75, -14.5, D, base=3))
    w = a.part('reamer', pivot=(0, 0, 7), kind='bit')                              # the outer head
    w.add(cube(-5.5, -5.5, 5.5, 5.5, 5.5, 9, F, base=2), rot(cube(-5.25, -5.25, 6, 5.25, 5.25, 8.5, T, base=2), 'z', 45))
    w.drive('SPIN', 'turn', (0, 0, 1), -360, 0, 1, 'line')
    for i in range(4):                                                             # an arm, and a talon that stays parallel to the axis when the arm swings out
        at = lambda *p: tuple(turn('z', 90 * i) @ np.array(p, float))
        m = a.part('arm_%d' % i, parent='reamer', level=2, pivot=at(7, 0, 8.5), kind='bit')
        m.add(rot(cube(5, -1.5, 7, 9, 1.5, 16, T, base=2), 'z', 90 * i))
        m.drive('OPEN', 'turn', at(0, 1, 0), 45, 0, 1, 'glide')
        n = a.part('talon_%d' % i, parent='arm_%d' % i, level=2, pivot=at(7.5, 0, 14.5), kind='bit')
        n.add(rot(cube(7.5, -2, 11.5, 10.5, 2, 20, T, base=2) + cube(6.5, -1.5, 20, 9.5, 1.5, 25, T, base=2) + cube(5, -1, 25, 8, 1, 28, I, base=3), 'z', 90 * i))
        n.drive('OPEN', 'turn', at(0, 1, 0), -45, 0, 1, 'glide')
    t = a.part('bit', pivot=(0, 0, 7), kind='bit')                                 # the broadhead
    t.drive('SPIN', 'turn', (0, 0, 1), 360, 0, 1, 'line')
    t.drive('WORK', 'move', (0, 0, 1), 1.5, 0, 1, 'glide')
    t.add(cube(-2.5, -2.5, 6.5, 2.5, 2.5, 10, F, base=1))
    z = 9
    for R, l, core in ((8, 6, 3), (7, 5, 2.5), (5.75, 5, 2), (4.25, 4, 1.5), (2.75, 4, 1)):
        t.add(cube(-core, -core, z, core, core, z + l, D, base=3))
        for i in range(4):
            t.add(rot(cube(core - .5, -.5, z, R, 1, z + l, I, base=3), 'z', 45 + 90 * i))
        z += l
    t.add(cube(-.75, -.75, z, .75, .75, z + 4, B, base=4))
    a.socket('grip_r', 'handles', (0, -.25, -15.5))
    a.socket('grip_l', 'handles', (0, 8.5, -5.5))
    a.socket('tip', 'bit', (0, 0, z + 4))
    return done(a)
