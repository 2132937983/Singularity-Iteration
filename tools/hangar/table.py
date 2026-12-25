# SPDX-License-Identifier: Apache-2.0
"""The Armory (one block), the display pod (two blocks) and the parts of the small hangar, in the language of the hall."""
import math

import numpy as np
from PIL import Image

import paint
from shape import Sheet

KEY_X = [3.5 + 1.6 * i for i in range(6)]      # west edges of the six keys, seen from the front from right to left (ArmoryRenderer)


def _corner_ribs(p, y0, y1, far, depth=2.6, tone=2.4, at=(6.4, 8.8), **k):
    """Two blades with a gap on each slanted corner; far: distance of their outer edge from the middle, depth: how far in they go."""
    for angle in (45, -45):
        turn = ('y', angle, (8, 8, 8))
        for z in at:
            for x in (8 - far, 8 + far - depth):
                p.box((x, y0, z), (x + depth, y1, z + 0.8), 'graphite', turn=turn, tone=tone, name='rib', seed=1, **k)


def armory():
    s = Sheet('armory', 128, 128)
    for name, seam, glow in (('table', 'seam', False), ('table_on', 'lit', True)):
        p = s.part(name, 'The Armory' + (' with power' if glow else ''))
        # foot
        p.octagon(1.0, 15.0, 1.0, 15.0, 3.6, 0, 2.0, 'graphite', tone=1.5, name='foot')
        p.octagon(2.0, 14.0, 2.0, 14.0, 3.3, 2.0, 3.0, 'graphite', tone=2.6, name='foot_step', ends=dict(down=None))
        # the well: a tube that hangs between the ribs, with a contact ring where cables end
        p.box((4.75, 3.0, 4.75), (11.25, 9.0, 11.25), 'liner', tone=1.2, open='ud', name='well', up=None, down=None)
        for side in ('west', 'east', 'south'):
            lo, hi = {'west': ((0.0, 5.0, 5.0), (4.75, 11.0, 11.0)), 'east': ((11.25, 5.0, 5.0), (16.0, 11.0, 11.0)), 'south': ((5.0, 5.0, 11.25), (11.0, 11.0, 16.0))}[side]
            i = 0 if side != 'south' else 2
            a, b = list(lo), list(hi)
            p.box(a, b, 'graphite', tone=1.9, name='port', **{side: 'liner'})
            ring_a, ring_b = list(a), list(b)
            if side == 'west':
                ring_a[0], ring_b[0] = 1.2, 2.4
            elif side == 'east':
                ring_a[0], ring_b[0] = 13.6, 14.8
            else:
                ring_a[2], ring_b[2] = 13.6, 14.8
            for k in range(3):
                if k != i:
                    ring_a[k] -= 0.4
                    ring_b[k] += 0.4
            p.box(ring_a, ring_b, 'contact', name='port_ring')
        # front: the column that shows the energy of the Armory, open to the room
        p.pair((4.6, 3.0, 2.6), (6.6, 9.4, 4.75), 'ceramic', tone=2.8, name='column_cheek')
        p.box((6.6, 3.0, 3.4), (9.4, 9.4, 4.75), 'seam', name='column', north=seam)
        _corner_ribs(p, 2.0, 10.0, 8.0, tone=2.8)
        # the ring of the table
        p.octagon(0.75, 15.25, 0.75, 15.25, 4.0, 9.4, 10.8, 'graphite', tone=1.7, name='lower_hoop')
        p.octagon(0.3, 15.7, 0.3, 15.7, 3.7, 10.8, 13.4, 'ceramic', tone=2.9, name='shell', ends=dict(up=None, down=None))
        p.octagon(0.75, 15.25, 0.75, 15.25, 4.0, 13.4, 14.4, 'graphite', tone=2.3, name='upper_hoop')
        # the rim of the well: eight sides round the iris, which the renderer draws just above the top
        for k, (a, b) in enumerate((((3.4, 14.4, 5.4), (4.6, 15.4, 10.6)), ((11.4, 14.4, 5.4), (12.6, 15.4, 10.6)), ((5.4, 14.4, 3.4), (10.6, 15.4, 4.6)), ((5.4, 14.4, 11.4), (10.6, 15.4, 12.6)))):
            p.box(a, b, 'ceramic', tone=3.4, name='rim', down=None, seed=3)
        for angle in (45, -45):
            for x in (3.35, 11.45):
                p.box((x, 14.4, 6.3), (x + 1.2, 15.3, 9.7), 'graphite', tone=1.6, turn=('y', angle, (8, 8, 8)), name='rim_cut', down=None)
        # the comb in which the keys stand; its slot is dark until something happens (ArmoryRenderer.slot), the window below tells of power
        p.box((3.1, 13.0, 0.0), (12.9, 14.6, 0.7), 'graphite', tone=2.2, name='comb_front')
        p.box((3.1, 14.4, 2.0), (12.9, 15.0, 2.8), 'graphite', tone=2.2, name='comb_back')
        p.box((3.2, 14.4, 0.7), (12.8, 14.5, 2.0), 'seam', name='comb_slot')
        # shoulders of the arms
        p.pair((0.6, 12.6, 12.6), (3.4, 16.2, 15.6), 'graphite', tone=1.8, bolts=False, name='shoulder')
        p.pair((0.3, 13.6, 13.3), (0.6, 15.4, 14.9), 'contact', name='shoulder_pin')

    p = s.part('key', 'One of the six keys on the front, x 8 z 8 in the middle, foot at 0')
    p.box((7.5, 0, 7.55), (8.5, 3.5, 8.45), 'ceramic', tone=3.2, name='blade')
    p.box((7.5, 3.5, 7.55), (8.5, 4.2, 8.45), 'contact', name='cap')

    p = s.part('arm_upper', 'Upper arm, joint at 8 0 8, along +y')
    p.pair((6.2, -1.0, 7.0), (7.3, 8.6, 9.0), 'ceramic', tone=2.8, name='blade')
    p.box((7.3, 0.8, 7.3), (8.7, 7.2, 8.7), 'liner', tone=1.0, name='rod')
    p.box((5.8, -1.1, 6.9), (10.2, 1.1, 9.1), 'graphite', tone=1.7, name='joint')
    p = s.part('arm_fore', 'Forearm')
    p.pair((6.9, 0.6, 7.3), (7.6, 5.0, 8.7), 'graphite', tone=2.6, name='blade')
    p.box((5.9, -0.9, 7.1), (10.1, 0.9, 8.9), 'graphite', tone=1.7, name='joint')
    p.box((7.6, 0.9, 7.6), (8.4, 4.8, 8.4), 'contact', name='rod')
    p = s.part('arm_tool', 'Tool: two tips round a gap')
    p.box((6.8, -0.6, 7.0), (9.2, 0.9, 9.0), 'ceramic', tone=2.4, name='wrist')
    p.pair((6.9, 0.9, 7.6), (7.5, 3.0, 8.4), 'contact', name='tip')

    # ------------------------------------------------------------------ the display pod
    p = s.part('pod_low', 'Display pod, lower half')
    p.octagon(0.5, 15.5, 0.5, 15.5, 3.6, 0, 2.0, 'graphite', tone=1.5, name='foot')
    p.octagon(1.5, 14.5, 1.5, 14.5, 3.4, 2.0, 7.0, 'ceramic', tone=2.7, name='shell', ends=dict(up=None, down=None))
    p.octagon(0.5, 15.5, 0.5, 15.5, 3.6, 7.0, 8.6, 'graphite', tone=2.2, name='hoop')
    p.octagon(2.6, 13.4, 2.6, 13.4, 3.0, 8.6, 9.0, 'liner', tone=1.6, name='turntable', ends=dict(down=None))
    p.box((5.0, 2.6, 0.9), (11.0, 6.4, 1.6), 'graphite', tone=1.8, name='plate')
    p.box((5.8, 3.8, 0.7), (10.2, 5.2, 0.9), 'seam', name='plate_line')
    p.box((5.0, 2.6, 14.4), (11.0, 6.4, 15.1), 'graphite', tone=1.8, name='plate_back')
    slim = dict(depth=1.3, at=(6.8, 8.5), open='ud', down=None, up=None)      # what stands in a pod is to be seen from every side
    _corner_ribs(p, 8.6, 16, 8.1, **slim)
    for part, y0, y1, height, open in ((p, 8.6, 16, 16, 'ulr'), (s.part('pod_high', 'Display pod, upper half'), 0, 13.4, 29, 'dlr')):
        g = dict(open=open, height=height)
        part.box((4.4, y0, 0.9), (11.6, y1, 1.1), 'glass', name='glass_front', up=None, down=None, west=None, east=None, **g)
        part.box((4.4, y0, 14.9), (11.6, y1, 15.1), 'glass', name='glass_back', up=None, down=None, west=None, east=None, **g)
        part.box((0.9, y0, 4.4), (1.1, y1, 11.6), 'glass', name='glass_west', up=None, down=None, north=None, south=None, **g)
        part.box((14.9, y0, 4.4), (15.1, y1, 11.6), 'glass', name='glass_east', up=None, down=None, north=None, south=None, **g)
        for angle in (45, -45):
            for x in (0.33, 15.47):
                part.box((x, y0, 5.53), (x + 0.2, y1, 10.47), 'glass', turn=('y', angle, (8, 8, 8)), name='glass_cut', up=None, down=None, north=None, south=None, **g)
    p = s.parts[-1]
    _corner_ribs(p, 0, 13.4, 8.1, **slim)
    p.octagon(0.5, 15.5, 0.5, 15.5, 3.6, 13.4, 14.6, 'graphite', tone=1.7, name='lower_hoop')
    p.octagon(1.0, 15.0, 1.0, 15.0, 3.5, 14.6, 15.4, 'ceramic', tone=2.9, name='cap', ends=dict(down=None))
    p.octagon(2.4, 13.6, 2.4, 13.6, 3.2, 15.4, 16.0, 'graphite', tone=2.4, name='cap_ring', ends=dict(down=None))
    return s


def compact():
    """The 3 x 3 x 3 hangar of older worlds: same places and same outer sizes as before, new parts."""
    s = Sheet('hangar_small', 128, 128)
    for name, y1 in (('post', 16), ('post_top', 12.5)):
        p = s.part(name, 'Post of the small hangar')
        for x in (5.5, 8.9):
            for z in (5.5, 8.9):
                p.box((x, 0, z), (x + 1.6, y1, z + 1.6), 'graphite', tone=2.4, open='ud' if y1 == 16 else 'd', name='blade', up=None, down=None)
        p.box((6.4, 0, 6.4), (9.6, y1, 9.6), 'liner', tone=0.8, open='ud', name='core', north='seam', south='seam', east='seam', west='seam', up=None, down=None)
        p.box((5.2, 5.0, 5.2), (10.8, 7.0, 10.8), 'graphite', tone=3.0, name='tie')
        if y1 != 16:
            p.box((4.6, 12.5, 4.6), (11.4, 14.5, 11.4), 'graphite', tone=1.7, name='collar')
            p.box((5.2, 14.5, 5.2), (10.8, 16.0, 10.8), 'contact', name='bearing')
    p = s.part('beam', 'Beam over two posts; the outside of the hangar is north')
    ends = dict(west=None, east=None, open='lr')
    p.box((3.0, 12.0, 5.0), (29.0, 13.2, 11.0), 'graphite', tone=2.0, name='lower_hoop', **ends)
    p.box((3.0, 14.8, 5.0), (29.0, 16.0, 11.0), 'graphite', tone=2.3, name='upper_hoop', **ends)
    p.box((3.0, 13.2, 6.0), (29.0, 14.8, 10.0), 'liner', tone=1.0, name='coil', up=None, down=None, south='seam', **ends)
    p.box((3.0, 12.4, 4.4), (29.0, 15.6, 5.0), 'ceramic', tone=2.8, name='shell', **ends)
    p.box((2.5, 11.8, 4.2), (4.5, 16.2, 11.5), 'graphite', tone=1.6, name='collar')
    p = s.part('skirt', 'Lip along the edge of the floor')
    p.box((-16, 14.6, -0.6), (32, 16.2, 0.6), 'graphite', tone=2.6, open='lr', name='lip', west=None, east=None)
    p = s.part('rack', 'Rack for a suit at 0.55: a small bay')
    p.box((3.6, 0, 3.6), (12.4, 1.2, 12.0), 'graphite', tone=1.8, name='base')
    p.pair((5.6, 1.2, 5.4), (7.7, 1.6, 8.8), 'ceramic', name='foot_plate')
    p.box((5.6, 1.2, 11.0), (10.4, 24.4, 11.8), 'mirror', across=-2.4 * 1.8, height=46, step=1.8, name='mirror', south='graphite')
    p.pair((3.0, 1.2, 9.6), (5.6, 24.4, 10.4), 'mirror', turn=('y', -22.5, (5.6, 8, 11.0)), across=2.4 * 1.8, height=46, step=1.8, name='mirror_side', south='graphite')
    p.box((7.4, 1.2, 11.8), (8.6, 24.4, 12.0), 'seam', name='back_joint')
    p.box((3.0, 24.4, 6.6), (13.0, 27.2, 12.0), 'graphite', tone=2.0, name='lintel')
    p.box((4.6, 24.8, 6.2), (11.4, 26.8, 6.6), 'liner', tone=0.6, name='lintel_front')
    p = s.part('rack_light', 'The line in the brow of a rack, in the colour of its state')
    p.box((5.2, 25.4, 6.0), (10.8, 26.2, 6.25), 'light', glow=True, name='line')
    return s


def iris():
    """The shutter over a launch tube, seen from above: six blades, each over the next, with a contact ring where their tips meet.

    Nothing on it is bright. The light of a launch comes from below, when the blades open (ArmoryRenderer.irisAt).
    """
    n = 16
    t = np.empty((n, n))
    ring = np.zeros((n, n), bool)
    for y in range(n):
        for x in range(n):
            u, v = x + 0.5 - n / 2, y + 0.5 - n / 2
            r, turn = math.hypot(u, v), (math.atan2(v, u) / (math.pi / 3)) % 1.0
            off = min(turn, 1 - turn) * r * math.pi / 3          # texels to the nearest edge of a blade
            t[y, x] = 2.5 - 0.9 * turn + (0.9 if turn < 0.5 and 0.7 < off < 1.6 else 0)
            if off < 0.55 and r > 2.6:
                t[y, x] = 0
            ring[y, x] = 1.5 < r < 2.9
    out = paint._tones('graphite', t)
    copper = paint._tones('contact', np.full((n, n), 2.0) + np.linspace(1, -1, n)[:, None] * 2)
    out[ring] = copper[ring]
    hole = paint._tones('seam', np.full((n, n), 1.0))
    mid = np.hypot(*(np.mgrid[0:n, 0:n] + 0.5 - n / 2)) <= 1.5
    out[mid] = hole[mid]
    return Image.fromarray(out, 'RGBA')
