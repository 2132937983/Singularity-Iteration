"""The chainsaw: a bar as tall as a head, with a chain of few and coarse cutters. The chain runs back into a tall housing, a motor sits on both sides of
it, the front hand lies behind a guard, spikes hold the trunk. Shut, the bar is drawn back; open, it runs out by eight pixels and the spikes come forward."""
from hard import *
from block import cube
from _pal import done

O, D, T, F, B = 'orange', 'dark', 'titan', 'steel', 'bright'
SIDE = ['5555555555555', '4444444444443', '4444444444433', '4444444444333', '4444444443333', '4444444433333', '4444444333333', '4444443333333', '3333333333333', '2222222222222']
P, H, Z = 5, 5, 21                 # pitch of the chain, half height of the bar, middle of its nose (shut)


def make():
    a = Asset('chainsaw', 1, '电动链锯')
    b = a.part('motor', pivot=(0, 0, -2))
    b.add(cube(-3, -9.5, -6.5, 3, 9.5, 7, D, base=3))                                 # the chain turns round in here
    b.add(cube(-7, -4.5, -11, 7, 5.5, 2, O, base=3, left=SIDE, right=SIDE))
    b.add(cube(-7.5, -5.5, -12.5, 7.5, 6, -10, D, base=3))
    b.add(cube(-3.5, 7.5, -7.5, 3.5, 10.25, 3, O, base=3))
    b.add(cube(-4, -9.5, -12, 4, -5, -5, D, base=3), cube(-4.5, -10, -10.5, 4.5, -5.5, -6.5, O, base=3))
    c = a.part('cover_l', parent='motor', level=2, pivot=(4, 0, 4))
    c.add(cube(3, -6.5, 1, 5, 6.5, 8, T, base=2))
    d = a.part('spikes_l', parent='motor', level=2, pivot=(4, 0, 8))
    for y in (-6, -1.25, 3.5):
        d.add(cube(3.25, y, 6.5, 4.75, y + 2.5, 10, B, base=2))
    d.drive('OPEN', 'move', (0, 0, 1), 2, .4, 1, 'glide')
    v = a.part('vent_l', parent='motor', level=2, pivot=(7, 0, -3))
    for z in (-9, -7, -5, -3):
        v.add(cube(7, -3, z, 7.5, 1, z + 1, D, base=3))
    h = a.part('handles', parent='motor', level=2, pivot=(0, 4, 0))
    h.add(cube(-1.25, .5, -18, 1.25, 3, -12.5, D, base=3), cube(-1, -5, -18, 1, -3.5, -12.5, T, base=2), cube(-1.5, -5.25, -19.5, 1.5, 3.25, -17.25, T, base=2))
    h.add(cube(7, 2, -5.5, 8.5, 12.5, -3.5, T, base=2), cube(-8.5, 2, -5.5, -7, 12.5, -3.5, T, base=2), cube(-8.5, 12.5, -5.75, 8.5, 14.25, -3.25, D, base=3))
    g = a.part('guard', parent='motor', level=2, pivot=(0, 9.5, 2))                # in front of the hand
    g.add(rot(cube(-6.5, 9, 1, 6.5, 13, 2.5, T, base=2) + cube(-5, 13, .75, 5, 17, 2.75, O, base=3), 'x', 22.5, (0, 9.5, 2)))
    g.drive('WORK', 'turn', (1, 0, 0), -22.5, 0, 1, 'glide')
    r = a.part('bar', pivot=(0, 0, 8))
    r.drive('OPEN', 'move', (0, 0, 1), 8, 0, .8, 'glide')
    s = .75
    r.add(cube(-s, 1.5, -2, s, H, Z, B, base=2), cube(-s, -H, -2, s, -1.5, Z, B, base=1))
    for z in (-2, 8, 18):
        r.add(cube(-s, -1.5, z, s, 1.5, z + 3, B, base=1))
    r.add(cube(-s, -4, Z, s, 4, Z + 2.5, B, base=1), cube(-s, -2.5, Z + 2.5, s, 2.5, Z + 4, B, base=1))
    # a link, and on it a cutter that leans into its way
    link = lambda z, w=1.25: cube(-w, H, z - 2.25, w, H + 1.25, z + 2.25, D, base=3) + cube(-1.5, H + 1.25, z - 2, 1.5, H + 2.5, z + 1.5, B, base=1) + cube(-2, H + 2.5, z - .5, 2, H + 4, z + 2.25, B, base=3)
    for name, at, way in (('chain_top', 1, 1), ('chain_low', 0, -1)):
        p = a.part(name, parent='bar', level=2, pivot=(0, 0, Z), kind='bit')
        for k in range(at, at + 5):
            p.add(link(Z - k * P) if way > 0 else rot(link(Z - k * P), 'x', 180, (0, 0, Z - k * P)))
        p.drive('SPIN', 'move', (0, 0, way), P, 0, 1, 'line')
    n = a.part('chain_nose', parent='bar', level=2, pivot=(0, 0, Z), kind='bit')
    for k in range(4):
        n.add(rot(link(Z, 1.3), 'x', 45 * k, (0, 0, Z)))
    n.drive('SPIN', 'turn', (1, 0, 0), 45, 0, 1, 'line')
    a.socket('grip_r', 'handles', (0, 1.75, -15))
    a.socket('grip_l', 'handles', (5, 13.25, -4.5))
    a.socket('tip', 'bar', (0, 0, Z + 9))
    return done(a)
