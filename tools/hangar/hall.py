# SPDX-License-Identifier: Apache-2.0
"""The parts of the full-size hangar. See docs/design/resonator_hangar.md for what each one is for.

Local axes of a wall part: north (z 0) looks into the hall, south (z 16) is outside. The suit of a bay stands at x 8, z 3.
"""
from shape import Sheet

SUIT_Z, SUIT_Y = 3.0, 4.0       # where a suit stands in the lowest cell of its bay (block pixels)
HEAD_LOW, HEAD_HIGH = 5.0, 37.0   # travel of the two phase heads, from the floor of the bay
HEAD_X = 10.0                   # from the middle of the suit to the inner face of a head


def frame():
    s = Sheet('hangar_frame', 128, 128)

    def rib(p, y0, y1, front, back, open='ud'):
        """Two flanged blades round a gap. front, back: depth of the flanges. The gap is a waveguide, the blades carry."""
        p.pair((4.25, y0, front), (6.25, y1, front + 3.0), 'graphite', tone=2.4, open=open, name='flange_in')
        p.pair((4.25, y0, back - 3.0), (6.25, y1, back), 'graphite', tone=2.4, open=open, name='flange_out')
        p.pair((5.0, y0, front + 3.0), (6.25, y1, back - 3.0), 'graphite', tone=1.2, open=open + 'lr', name='web')
        p.box((6.25, y0, front + 1.5), (9.75, y1, back - 1.5), 'liner', open='ud', up=None, down=None, north='seam', south='seam', tone=0.8, name='waveguide')

    # --- ribs: deep at the foot, slender at the joint
    p = s.part('rib_foot', 'Foot of a rib')
    rib(p, 3, 16, 0.75, 14.75, 'u')
    p.box((3.5, 0, 0.25), (12.5, 3, 15.5), 'graphite', tone=1.6, bolts=True, down=None, name='shoe', worn=True)
    p.pair((4.4, 3, 5.75), (5.0, 16, 9.75), 'ceramic', open='u', tone=2.2, name='inlay')
    p.box((6.25, 3, 1.5), (9.75, 5.5, 14.0), 'contact', name='foot_contact')
    p = s.part('rib_shaft', 'Middle of a rib')
    rib(p, 0, 16, 1.5, 14.0)
    p.pair((4.4, 0, 5.75), (5.0, 16, 9.75), 'ceramic', open='ud', tone=2.2, name='inlay')
    p.box((6.25, 12, 2.2), (9.75, 14, 13.3), 'graphite', tone=3, name='tie')
    p = s.part('rib_head', 'Top of a rib, below the joint')
    rib(p, 0, 11, 2.25, 13.25, 'd')
    p.pair((4.4, 0, 5.75), (5.0, 10, 9.75), 'ceramic', open='ud', tone=2.2, name='inlay')
    p.box((3.5, 10, 1.25), (12.5, 13, 14.25), 'graphite', tone=1.8, bolts=True, name='collar')
    p.pair((4.25, 13, 3.5), (6.5, 16, 12.5), 'graphite', tone=2.6, open='u', name='fork')
    p.box((6.5, 13, 5), (9.5, 16, 11), 'liner', tone=0.6, name='bearing_bed')

    def strut(name, about, inner, middle, outer, joint=True, open=''):
        """Leans 45 degrees towards the middle of the hall. The three lengths let its end follow what it meets."""
        p = s.part(name, about)
        lean = ('x', -45, (8, 0, 8))
        p.pair((4.25, 0, 3.75), (6.25, inner, 6.0), 'graphite', turn=lean, tone=2.4, open=open, name='flange_in')
        p.pair((4.25, 0, 10.0), (6.25, outer, 12.25), 'graphite', turn=lean, tone=2.4, open=open, name='flange_out')
        p.pair((5.0, 0, 6.0), (6.25, middle, 10.0), 'graphite', turn=lean, tone=1.2, open=open + 'lr', name='web')
        p.box((6.25, 0, 5.25), (9.75, middle, 10.75), 'liner', turn=lean, open='ud', north='seam', south='seam', tone=0.8, name='waveguide')
        if joint:
            p.box((6.25, 11.5, 4.5), (9.75, 13.5, 11.5), 'graphite', turn=lean, tone=3, name='tie')
            p.box((3.5, -2.75, 4.75), (12.5, 3.75, 11.25), 'graphite', tone=1.7, name='knuckle')      # the joint: a drum from two boxes
            p.box((3.55, -2.75, 4.75), (12.45, 3.75, 11.25), 'graphite', turn=('x', 45, (8, 0.5, 8)), tone=2.4, name='knuckle_turned')
            p.pair((3.0, -1.0, 6.5), (3.5, 2.0, 9.5), 'contact', name='pin')
        return p

    strut('strut', 'Leans from a side rib towards the ring', 22.6, 22.6, 22.6, open='u')
    p = strut('strut_end', 'Its last piece, to the outer face of the ring', 10.5, 8.0, 5.0, joint=False, open='d')
    p.box((3.75, 2.6, -2.6), (12.25, 11.4, 1.6), 'graphite', tone=1.8, bolts=True, name='saddle')
    p = strut('strut_back', 'Leans from a back rib and carries the ring from below', 25.0, 22.0, 19.5)
    p.box((3.75, 15.5, -14.5), (12.25, 18.5, -4.0), 'graphite', tone=1.8, name='saddle')

    # --- the ring: two hoops with a gap, the coil between them. North is the middle of the ring.
    def hoop(p, x0, x1, turn=None, close=None, **k):
        ends = dict(west=None, east=None)
        d = 0.04 if turn else 0.0        # the slant lies a hair inside, so that the overlap at the bend cannot flicker
        p.box((x0, 2.5 + d, 3.5), (x1, 6.0 - d, 12.5), 'graphite', turn=turn, name='lower_hoop', open='lr', tone=2.3, **ends)
        p.box((x0, 10.0 + d, 3.5), (x1, 13.5 - d, 12.5), 'graphite', turn=turn, name='upper_hoop', open='lr', tone=2.3, **ends)
        p.box((x0, 6.0, 5.0), (x1, 10.0, 11.0), 'liner', turn=turn, name='coil', open='lr', north='seam', south='liner', tone=1.0, up=None, down=None, **ends)
        p.box((x0, 3.4 + d, 12.5), (x1, 12.6 - d, 13.6), 'ceramic', turn=turn, name='outer_shell', open='lr', tone=2.8, rows=(5,), **ends)

    p = s.part('ring_side', 'Straight piece of the ring')
    hoop(p, 0, 16)
    p.pair((2.0, 5.5, 3.0), (4.0, 10.5, 12.0), 'graphite', tone=3.2, name='spacer')

    for name, mirror in (('ring_left', False), ('ring_right', True)):
        p = s.part(name, 'Corner piece of the ring: from the straight side to the middle of the slant')
        # the side runs along x and bends towards the middle (north) at x 5.25 of the cell
        def put(x0, x1, turn=None, mirror=mirror):
            if mirror:
                x0, x1 = 16 - x1, 16 - x0
                turn = turn and (turn[0], -turn[1], (16 - turn[2][0], *turn[2][1:]))
            hoop(p, x0, x1, turn)
        put(0, 6.2)
        put(4.3, 18.5, ('y', 45, (5.25, 8, 8)))
        a, b = (3.2, 7.3) if not mirror else (8.7, 12.8)
        turn = ('y', 22.5 if not mirror else -22.5, (5.25 if not mirror else 10.75, 8, 8))
        p.box((a, 1.9, 2.8), (b, 14.1, 14.2), 'graphite', turn=turn, tone=1.6, name='collar')
        p.box((a + 0.6, 6.6, 2.4), (b - 0.6, 9.4, 2.8), 'contact', turn=turn, name='electrode')
    return s


def bay():
    s = Sheet('hangar_bay', 128, 128)
    # --- a bay: the wall is a hollow mirror, the suit stands in its focus, the two heads ride on the rails beside it
    def wall(p, y0, y1, cell, open='ud'):
        ends = dict(up=None, down=None, open=open)
        top = dict(height=cell * 16 + y1)
        p.box((4.0, y0, 15.0), (12.0, y1, 16.5), 'mirror', south='graphite', name='mirror_middle', across=-4.0, **top, **ends)
        p.pair((-1.6, y0, 15.0), (4.0, y1, 16.0), 'mirror', turn=('y', -22.5, (4.0, 8, 15.0)), south='graphite', name='mirror_side', across=4.0, step=0.92, **top, **ends)
        p.box((7.0, y0, 14.2), (9.0, y1, 15.0), 'liner', north='seam', tone=0.6, name='spine', **ends)
        p.pair((-3.4, y0, 8.9), (-1.7, y1, 11.0), 'graphite', tone=3.0, east='seam', name='rail', **ends)
        # outside: two shells with an open joint down the back
        p.pair((1.0, y0, 16.5), (7.2, y1, 18.0), 'ceramic', name='shell', tone=2.8, **ends)
        p.pair((-3.2, y0, 16.4), (1.4, y1, 17.6), 'ceramic', turn=('y', -22.5, (1.4, 8, 17.0)), name='shell_side', tone=2.0, **ends)
        p.box((7.2, y0, 16.5), (8.8, y1, 17.0), 'seam', name='back_joint', **ends)

    p = s.part('bay_low', 'Lowest cell of a bay: the stand')
    wall(p, 3, 16, 0)
    p.box((1.0, 0, -2.0), (15.0, 2.0, 15.0), 'graphite', tone=1.8, down=None, name='base', worn=True)
    p.pair((-3.6, 0, 6.0), (1.0, 2.0, 15.0), 'graphite', tone=1.6, down=None, name='rail_foot', bolts=True)
    p.pair((-1.4, 2.0, 11.0), (1.0, 3.0, 15.0), 'graphite', tone=2.2, name='sill_side')
    p.box((1.0, 2.0, 11.0), (15.0, 2.9, 15.0), 'graphite', tone=2.4, name='sill')
    p.pair((3.4, 2.0, -0.6), (7.4, 3.0, 6.6), 'ceramic', name='foot_plate', cols=(1,), up='liner')
    p.pair((4.2, 2.0, 7.0), (6.6, 3.6, 8.2), 'contact', name='heel_contact')
    p.box((1.6, 0.4, -2.4), (14.4, 1.6, -2.0), 'seam', name='front_joint')
    p.pair((1.0, 0, 15.0), (7.2, 3, 18.0), 'ceramic', name='back_skirt', tone=2)
    p.box((7.2, 0, 15.0), (8.8, 3, 17.0), 'contact', name='back_feed')

    p = s.part('bay_middle', 'Middle cell of a bay')
    wall(p, 0, 16, 1)
    p.pair((5.0, 4.0, 13.4), (7.0, 5.4, 15.2), 'contact', name='waist_contact')
    p.box((4.6, 3.6, 14.4), (11.4, 5.8, 15.1), 'graphite', tone=3.2, name='waist_yoke')
    for y in (3.0, 6.0, 9.0):
        p.pair((2.2, y, 18.0), (6.0, y + 1.2, 18.5), 'graphite', tone=1.6, name='back_louvre')

    p = s.part('bay_high', 'Highest cell of a bay: the crown')
    wall(p, 0, 11, 2)
    p.box((-1.0, 11.0, 3.0), (17.0, 14.5, 16.5), 'graphite', tone=2.0, name='lintel', rows=(1,))
    p.box((1.0, 14.5, 4.5), (15.0, 15.5, 15.5), 'graphite', tone=2.8, name='lintel_top')
    p.box((3.0, 11.6, 2.2), (13.0, 14.0, 3.0), 'liner', tone=0.6, name='number_plate')
    p.pair((-3.6, 11.0, 7.0), (-1.0, 14.0, 13.0), 'graphite', tone=1.6, bolts=True, name='rail_head')
    p.box((3.0, 10.4, 5.0), (13.0, 11.0, 13.0), 'mirror', name='lid_mirror', up=None)
    p.pair((1.0, 11.0, 16.5), (7.2, 15.0, 18.0), 'ceramic', name='back_brow')
    p.box((7.2, 11.0, 16.5), (8.8, 15.0, 17.0), 'contact', name='back_feed')

    # what fills the wider gap beside a slanted bay
    for name, y0, y1, open in (('screen_low', 0, 16, 'u'), ('screen_middle', 0, 16, 'ud'), ('screen_high', 0, 13, 'd')):
        p = s.part(name, 'Louvres between a slanted bay and its ribs')
        for i, x in enumerate((-5.9, -8.0, -10.1)):
            p.pair((x, y0, 10.5), (x + 0.8, y1, 14.5), 'liner', turn=('y', 22.5, (x + 0.4, 8, 12.5)), tone=1.6 + 0.3 * i, open=open, name='louvre')
        if y1 == 13:
            p.pair((-11.0, 13, 9.5), (-1.0, 14.5, 15.0), 'graphite', tone=2.0, name='louvre_head')
        if name == 'screen_low':
            p.pair((-11.0, 0, 9.5), (-3.6, 2.0, 15.0), 'graphite', tone=1.6, down=None, name='louvre_foot')
    # the number of a bay: six keys in the brow, as many of them out as the number says
    for n in range(1, 7):
        p = s.part(f'number_{n}', f'Number {n}')
        for k in range(6):
            x = 12.0 - 1.6 * k - 0.5
            if k < n:
                p.box((x - 0.5, 11.9, 1.6), (x + 0.5, 13.7, 2.3), 'ceramic', tone=4, seed=0, name='key')

    # the phase head, drawn by the renderer. Its inner face is x 8 and looks east; z 8 is the middle of the suit
    p = s.part('phase_head', 'One of the two heads that ride beside a suit')
    p.box((6.1, 4.5, 4.0), (7.4, 11.5, 13.0), 'graphite', tone=2.6, name='body', rows=(3,))
    p.box((7.4, 4.9, 4.4), (8.0, 7.3, 12.6), 'mirror', name='plate_low', wide=0.6)
    p.box((7.4, 8.7, 4.4), (8.0, 11.1, 12.6), 'mirror', name='plate_high', wide=0.6)
    p.box((7.4, 7.3, 4.8), (7.6, 8.7, 12.2), 'seam', name='gap')
    p.box((6.0, 6.0, 13.0), (8.0, 10.0, 16.4), 'graphite', tone=1.6, name='carriage', bolts=True)
    p.box((5.9, 7.2, 4.8), (6.1, 8.8, 12.2), 'contact', name='outer_line')
    p = s.part('crown_light', 'The lamp in the crown of a bay: the slit in front of the lid mirror')
    p.box((3.4, 10.9, 3.9), (12.6, 11.0, 4.7), 'light', name='slit', glow=True)
    p = s.part('phase_glow', 'The light in the gap of a head')
    p.box((7.4, 7.45, 4.8), (7.75, 8.55, 12.2), 'light', name='gap', glow=True)
    return s


# --- where the parts go: the pad is the origin, x east, y up, z south; the hall opens to the north
TURNS = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
BAYS = [(-4, 0, 'east', False), (-3, 2, 'north', True), (-1, 3, 'north', False), (1, 3, 'north', False), (3, 2, 'west', True), (4, 0, 'west', False)]
RIBS = [(-4, -1, 'east', False), (-4, 1, 'east', False), (-2, 3, 'north', True), (0, 3, 'north', False), (2, 3, 'west', True), (4, 1, 'west', False), (4, -1, 'west', False)]


def layout():
    """kind, part, x, y, z, facing, diagonal"""
    out = [('pad', 'pad', 0, 0, 0, 'north', False)]
    floor = {(x, z) for x in range(-3, 4) for z in range(-1, 2)} | {(x, 2) for x in range(-2, 3)}
    floor |= {(x, z) for x, z, _, _ in BAYS + RIBS}
    floor.discard((0, 0))
    out += [('deck', f'deck_{i}', x, 0, z, 'north', False) for i, (x, z) in enumerate(sorted(floor, key=lambda c: (c[1], c[0])), 1)]
    for x, z, facing, slant in RIBS:
        for y, part in ((1, 'rib_foot'), (2, 'rib_shaft'), (3, 'rib_head'), (4, 'strut' if abs(x) == 4 else 'strut_back')):
            out.append(('frame', part, x, y, z, facing, slant))
        if abs(x) == 4:
            out.append(('frame', 'strut_end', x - x // 4, 5, z, facing, False))
    for side, (dx, dz) in {'north': (0, 1), 'east': (-1, 0), 'south': (0, -1), 'west': (1, 0)}.items():     # HangarHall counts the same way
        out.append(('frame', 'ring_side', 2 * dx, 5, 2 * dz, side, False))
        # a quarter turn clockwise from the way it looks is the end where the left piece sits
        rx, rz = {'north': (1, 0), 'east': (0, 1), 'south': (-1, 0), 'west': (0, -1)}[side]
        out.append(('frame', 'ring_left', 2 * dx + rx, 5, 2 * dz + rz, side, False))
        out.append(('frame', 'ring_right', 2 * dx - rx, 5, 2 * dz - rz, side, False))
    for n, (x, z, facing, slant) in enumerate(BAYS, 1):
        for y, part in ((1, 'low'), (2, 'middle'), (3, 'high')):
            out.append(('bay', 'bay_' + part, x, y, z, facing, slant))
    return out
