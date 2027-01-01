"""Not shipped yet: the shape for the wrench without a motor, which really has a jaw. What everybody knows as a wrench. A flat open jaw, steel, leaning to the grip; the lower half of the jaw rides on a worm that the
motor turns. Shut: the jaw is narrow. Open: it is wide enough for a nut of eight pixels. At work it bites."""
from hard import *
from block import cube
from _pal import done

O, D, T, F, B = 'orange', 'dark', 'titan', 'steel', 'bright'
SIDE = ['5555555', '4444443', '4444433', '4444333', '2222222']
AT = (0, 0, 2)


def make():
    a = Asset('ref_hand_wrench', 1, '扳手')
    b = a.part('motor', pivot=(0, 0, -2))
    b.add(cube(-2.5, -2.5, -5, 2.5, 2.5, 2, O, base=3, left=SIDE, right=SIDE), cube(-2.75, -2.75, -6.25, 2.75, 2.75, -5, D, base=3))
    v = a.part('vent_l', parent='motor', level=2, pivot=(3, 0, -2))
    for z in (-4, -2, 0):
        v.add(cube(2.5, -1.25, z, 3, .5, z + 1, D, base=3))
    h = a.part('handle', parent='motor', level=2, pivot=(0, 0, -6))
    h.add(cube(-1.25, -1.5, -13, 1.25, 1.5, -6.25, D, base=3), cube(-1.75, -2, -14.5, 1.75, 2, -13, T, base=3), cube(-1.5, -1.75, -9.25, 1.5, 1.75, -8.25, T, base=2), cube(-.75, -2.25, -7.75, .75, -1.25, -6.75, O, base=3))
    lean = lambda q: rot(q, 'x', -22.5, AT)
    up = tuple(turn('x', -22.5) @ np.array([0, 1, 0]))
    c = a.part('crosshead', pivot=AT)                                                # the back of the jaw and its upper half are one piece
    c.add(lean(cube(-1.5, -1.75, 1, 1.5, 1.75, 5, T, base=2) + cube(-1.75, -5, 4, 1.75, 5, 8, F, base=3)
               + cube(-1.75, 2.75, 8, 1.75, 6.25, 13, F, base=3) + cube(-1.75, 5, 5.5, 1.75, 6.25, 8, F, base=3) + cube(-1.75, 2.75, 13, 1.75, 5, 14.75, F, base=3)
               + cube(-1.25, 2.25, 8.5, 1.25, 2.75, 14.25, B, base=3)))
    j = a.part('jaw', parent='crosshead', level=2, pivot=AT)
    j.add(lean(cube(-2, -5.25, 6.5, 2, -1.75, 13, T, base=3) + cube(-2, -4, 13, 2, -1.75, 14.75, T, base=3) + cube(-1.25, -1.75, 8.5, 1.25, -1.25, 14.25, B, base=3)))
    j.drive('OPEN', 'move', up, -2.5, 0, 1, 'glide')
    j.drive('WORK', 'move', up, 1, 0, 1, 'clack')                                    # it bites
    w = a.part('worm', parent='crosshead', level=2, pivot=tuple(turn('x', -22.5) @ np.array([0, -3, 1]) + np.array(AT)), kind='bit')
    w.add(lean(cube(-2.25, -4, 1.75, 2.25, -1.75, 4, B, base=2)))
    w.drive('OPEN', 'turn', up, 180, 0, 1, 'glide')
    a.socket('grip_r', 'handle', (0, 0, -9.5))
    a.socket('grip_l', 'handle', (0, 0, -12))
    a.socket('tip', 'crosshead', tuple(turn('x', -22.5) @ np.array([0, 0, 9]) + np.array(AT)))
    return done(a, 8)
