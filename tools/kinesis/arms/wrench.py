"""The electric wrench: an adjustable wrench as tall as a head. One jaw is forged in one piece with the crosshead, the other rides on it; a worm behind the
crosshead, driven by the motor, runs it up and down the rack. The head leans at an angle to the grip, as on every wrench. Shut: the jaws touch. Open: nine pixels."""
from hard import *
from block import cube
from _pal import done

O, D, T, F, B = 'orange', 'dark', 'titan', 'steel', 'bright'
SIDE = ['55555555555', '44444444443', '44444444433', '44444444333', '44444443333', '44444433333', '44444333333', '33333333333', '22222222222']
WEB = ['44444444443', '33333333332', '31111111112', '31000000012', '31111111112', '22222222222']
AT = (0, 1, 3)


def make():
    a = Asset('wrench', 1, '电动扳手')
    b = a.part('motor', pivot=(0, 0, -4))
    b.add(cube(-4.5, -3.5, -10, 4.5, 5.5, 1, O, base=3, left=SIDE, right=SIDE))
    b.add(cube(-5, -4, -11.5, 5, 6, -9, D, base=3), cube(-3, 5.5, -8, 3, 7, 0, D, base=3))
    b.add(cube(-3.5, -2.5, 1, 3.5, 4.5, 3, D, base=2))
    h = a.part('handle', parent='motor', level=2, pivot=(0, 1, -11))
    h.add(cube(-1.75, -1, -23, 1.75, 3, -11.5, D, base=3), cube(-2.25, -1.5, -17.75, 2.25, 3.5, -16.5, T, base=2))
    h.add(cube(-2.5, -2, -26.5, 2.5, 4, -22, O, base=3), cube(-3, -2.5, -28, 3, 4.5, -26, D, base=3))
    lean = lambda q: rot(q, 'x', -22.5, AT)
    up = tuple(turn('x', -22.5) @ np.array([0, 1, 0]))
    c = a.part('crosshead', pivot=AT)
    q = cube(-2.5, -12, 3, 2.5, 9, 8.5, F, base=3) + cube(-3, 3.5, 4, 3, 10.5, 12, F, base=3) + cube(-2.5, 3.5, 12, 2.5, 9.5, 23, F, base=3, left=WEB, right=WEB) + cube(-2.25, 3.5, 23, 2.25, 7.5, 26, F, base=3, plain=True)
    for z in range(4):                                                             # coarse teeth: four blocks on each jaw
        q += cube(-3, 2.5, 12.5 + z * 3.25, 3, 4, 15 + z * 3.25, B, base=3)
    for y in (-11.5, -9.5, -7.5):
        q += cube(-2, y, 8.5, 2, y + 1, 9.5, B, base=3)
    c.add(lean(q))
    j = a.part('jaw', parent='crosshead', level=2, pivot=AT)
    q = cube(-3.75, -6, 2, 3.75, 2, 12, T, base=3) + cube(-2.5, -5, 12, 2.5, 1, 20, F, base=3) + cube(-2.25, -3, 20, 2.25, 1, 24, F, base=3, plain=True)
    for z in range(4):
        q += cube(-3, .75, 12.5 + z * 3.25, 3, 2.25, 15 + z * 3.25, B, base=3)
    j.add(lean(q))
    j.drive('OPEN', 'move', up, -8, 0, 1, 'glide')
    j.drive('WORK', 'move', up, 3, 0, 1, 'clack')                                    # it bites
    w = a.part('worm', parent='crosshead', level=2, pivot=tuple(turn('x', -22.5) @ np.array([0, -6.5, -3]) + np.array(AT)), kind='bit')
    w.add(lean(cube(-3, -9, -2, 3, -4, 2, B, base=2) + rot(cube(-2.5, -8.5, -2, 2.5, -4.5, 2, B, base=1), 'y', 45, (0, 0, 0))))
    w.drive('OPEN', 'turn', up, 360, 0, 1, 'glide')
    w.drive('SPIN', 'turn', up, 360, 0, 1, 'line')
    a.socket('grip_r', 'handle', (0, 1, -14))
    a.socket('grip_l', 'handle', (0, 1, -20))
    a.socket('tip', 'crosshead', tuple(turn('x', -22.5) @ np.array([0, 1.25, 17]) + np.array(AT)))
    return done(a, 8)
