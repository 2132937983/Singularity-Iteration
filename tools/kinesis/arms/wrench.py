"""The electric wrench. It has no nut to turn: it turns whole machines and takes them out. So it is one half of a motor, the half that stands still; the machine is the
other half. Five magnets, plain blocks of steel with the winding in a slit, hang before the grip as a square ring that is open ahead, and nothing but their field holds them there.
Carried: the ring stands on edge. Ready: it lies flat, in the plane in which a machine turns. CROSS turns it, in quarters. MODE shuts the gap: now it lifts out."""
from hard import *
from block import cube
from _pal import lit, done

S, K, T, D, F, C, A = 'silver', 'cool', 'titan', 'dark', 'steel', 'copper', 'amber'
MID = (0, 0, 10)


def magnet(x0, z0, x1, z1, inside):
    """A plain block of steel, slit above and below; the winding lies in the slit, and the pole looks into the ring. inside: the way to the middle of the ring, (x, z)."""
    o = lit(cube(x0, -2, z0, x1, 2, z1, S, base=2))
    cx, cz = (x0 + x1) / 2, (z0 + z1) / 2
    a, b = (.5, (z1 - z0) / 2 - 1) if z1 - z0 > x1 - x0 else ((x1 - x0) / 2 - 1, .5)
    o += cube(cx - a, -2.25, cz - b, cx + a, 2.25, cz + b, D, base=1)
    a, b = (a - .5, .25) if a > b else (.25, b - .5)
    o += cube(cx - a, -2.5, cz - b, cx + a, 2.5, cz + b, C, base=3)
    ix, iz = inside
    if ix:
        face, l = (x1 if ix > 0 else x0), (z1 - z0) / 2 - 1
        return o + cube(min(face, face + .5 * ix), -1, cz - l, max(face, face + .5 * ix), 1, cz + l, A)
    face, l = (z1 if iz > 0 else z0), (x1 - x0) / 2 - 1
    return o + cube(cx - l, -1, min(face, face + .5 * iz), cx + l, 1, max(face, face + .5 * iz), A)


def make():
    a = Asset('wrench', 1, '电动扳手')
    h = a.part('handle', pivot=(0, 0, -8))
    h.add(cube(-1.25, -1.5, -13, 1.25, 1.5, -5, D, base=3), cube(-1.5, -1.75, -9.5, 1.5, 1.75, -8.5, T, base=2), cube(-1.75, -2, -14.5, 1.75, 2, -13, T, base=3))
    h.add(lit(cube(-2.25, -2.25, -5, 2.25, 2.25, -1, S, base=2)), cube(-1.75, -1.75, -1, 1.75, 1.75, 0, D, base=3), cube(-1, -1, 0, 1, 1, .5, A))
    for s in (-1, 1):
        h.add(cube(-.75 + 2.25 * s, -1, -4, .75 + 2.25 * s, 1, -2, K, base=2))
    r = a.part('ring', level=2, pivot=MID)                                         # the magnet at the back carries the turn of all five
    r.add(magnet(-3.5, 2.5, 3.5, 6, (0, 1)))
    r.drive('READY', 'turn', (0, 0, 1), 90, 1, 0, 'glide')
    r.drive('CROSS', 'turn', (0, 1, 0), 90, 0, 0, 'line')
    r.drive('WORK', 'move', (0, 0, 1), .75, 0, 1, 'snap')
    s = a.part('side_l', parent='ring', level=2, pivot=(6, 0, 6.25))
    s.add(magnet(4.25, 3.25, 7.75, 9.25, (-1, 0)))
    s.drive('WORK', 'move', (1, 0, 0), .75, 0, 1, 'snap')
    t = a.part('tip_l', parent='side_l', level=2, pivot=(6, 0, 11.75))
    t.add(magnet(4.25, 10, 7.75, 17, (-1, 0)))
    t.drive('MODE', 'turn', (0, 1, 0), -90, 0, 1, 'clack')
    a.socket('grip_r', 'handle', (0, 0, -9))
    a.socket('grip_l', 'handle', (0, 0, -12))
    a.socket('tip', 'handle', (0, 0, 17))
    a.mirror()
    a.socket('pole_l', 'tip_l', (6, 0, 17))
    a.socket('pole_r', 'tip_r', (-6, 0, 17))
    return done(a, 8)
