# SPDX-License-Identifier: Apache-2.0
"""The instruments: pressed steel, a dark screen, and the one part of each that does the measuring."""
from electric import handle
from holds import hold, reader, turnkey
from kit import T, Thing

GREEN, DIM = '5CFF74', '0F2A16'


def pad(t, w, L, h=1.8, m='iron', lv=5, z1=3.6, grip='graphite'):
    """The body of a hand instrument, longer than wide; its face looks up. The grip is under its middle."""
    t.slab(-w / 2, -h / 2, z1 - L, w / 2, h / 2, z1, m, .6, axis='z', lv=lv, d=[('rivets', 'u')])
    return t.slab(-w / 2 + .7, -h / 2 - .5, z1 - L * .62, w / 2 - .7, -h / 2 + .05, z1 - .6, grip, .5, axis='z', d=[('ribs', 3, 'd')])


def screen(t, x0, z0, x1, z1, y, glass='glass'):
    t.box(x0 - .35, y - .1, z0 - .35, x1 + .35, y + .25, z1 + .35, 'graphite', axis='z', lv=2, hide='d')
    return t.box(x0, y + .1, z0, x1, y + .32, z1, glass, axis='z', lv=1, edge=False, hide='d')


def line(t, x0, z0, x1, z1, y, by, on, off=DIM, e=None, g='body'):
    return t.lamp(x0, y + .3, z0, x1, y + .38, z1, by, on, off, e=e, g=g, m='flat', hide='d')


def aerial(t, x, y, z, L, tip, g='body', lean=0, by='time', e=None):
    t.rod((x, y, z), (x + lean, y, z - L), .32, 'steel', .2, n=6, g=g, lv=6)
    return t.lamprod((x + lean, y, z - L), (x + lean, y, z - L - .9), .42, by, tip, '3A1414' if tip[0] == 'F' else '1A1A2A', g=g, n=6, e=e or {'e': 'pulse', 'hi': .6})


def meter():
    t = pad(Thing('item_tool_meter', reader(), snap=.5), 7.4, 6.4, 2.4, 'iron')
    screen(t, -2.6, -1.9, 1, .2, 1.2)
    for i, w in enumerate((2.8, 2.0, 2.4)):
        line(t, -2.3, -1.6 + i * .6, -2.3 + w, -1.25 + i * .6, 1.2, 'ready', GREEN, e={'lo': .3 + i * .2, 'hi': .5 + i * .2})
    # the needle under its glass
    screen(t, 1.9, -1.9, 3.1, 1.4, 1.2, 'paper')
    t.g('needle', (2.5, 1.6, 1.1), [T('ready', 'b', 30), T('snap', 'b', -62, e='bump'), T('time', 'b', 2, e='sine')])
    t.box(2.38, 1.5, -1.5, 2.62, 1.72, 1.2, 'red', g='needle', axis='z', edge=False)
    for x in (-2.2, -.9, .4):
        t.rod((x, 1.1, 1.8), (x, 1.6, 1.8), .5, 'graphite', n=6)
    # two probes that are set on the block
    for s, c in ((-1, 'red'), (1, 'blue')):
        g = 'probe' + c
        t.g(g, (s * 2.4, 0, -2.8), [T('snap', 'z', -3.4, e='bump')])
        t.rod((s * 2.4, -.1, -2), (s * 2.4, -.1, -5), .62, c, g=g, n=6, d=[('ribs', 2)]).rod((s * 2.4, -.1, -5), (s * 2.1, -.1, -7), .26, 'steel', .1, n=6, g=g, lv=7)
    return t


def scanner(name, m, rods, tone):
    """Ore scanners: the sweep runs over the screen; each rod is one more range it listens in."""
    t = pad(Thing(name, reader(2), snap=.6), 9.6, 8.4, 2, m, z1=3.8)
    screen(t, -3.7, -2.9, 3.7, 2.2, 1)
    for i, w in enumerate((4.6, 2.2, 3.4, 1.5)):
        line(t, -3.2, -2.4 + i * 1.15, -3.2 + w, -1.9 + i * 1.15, 1, 'snap', tone, DIM if tone == GREEN else '2E2408', e={'lo': .1 + i * .18, 'hi': .2 + i * .18})
    t.g('sweep', (0, 0, 0), [T('time', 'z', 4.6, e='saw')])
    line(t, -3.7, -2.9, 3.7, -2.65, 1.02, None, tone, g='sweep')
    for i in range(rods):
        x = 3.2 - i * 1.5
        g = f'rod{i}'
        t.g(g, (x, .3, -4.4), [T('ready', 'z', 2.2, 1, 0), T('snap', 'z', -1.4, e='bump')])
        aerial(t, x, .3, -3.6, 3.2, 'FF4A3A', g)
    t.slab(-3.9, -.7, -5.2, -1.2 if rods > 1 else 1.6, .7, -4.4, 'graphite', .3, axis='x', d=[('vent', .1, .9, 'f')])
    for s in (-1, 1):
        t.slab(s * 4.9 - .5, -1.1, -2.2, s * 4.9 + .5, 1.2, 2.4, 'rubber', .4, axis='z', d=[('ribs', 3)])
    return t.at('fore', -4.9, -2.6, .2).at('muzzle', 0, 0, -5.2)


def area_scanner():
    t = pad(Thing('item_tool_area_scanner', reader(2), snap=.6), 9, 8, 2, 'iron', z1=3.8)
    screen(t, -3.4, -2.6, 3.4, 2, 1)
    for x0, z0, x1, z1 in ((-2.8, -2.1, -1, -1.75), (.2, -2.1, 2, -1.75), (-2, 1.2, -.2, 1.55), (1, 1.2, 2.8, 1.55), (-2.8, -1.4, -2.45, 0), (2.45, -.9, 2.8, .6)):
        line(t, x0, z0, x1, z1, 1, 'time', 'F2C93A', '5A4812', e={'e': 'pulse', 'hi': .5})
    # the dish turns over the ground
    t.g('mast', (2.6, .8, -4.3), [T('time', 'b', 70)])
    t.rod((2.6, .4, -4.3), (2.6, 2.6, -4.3), .35, 'steel', n=6, g='mast').slab(1.1, 2.2, -4.7, 4.1, 3.8, -4.1, 'steel', .4, g='mast', axis='x', lv=6, d=[('dish', 'copper', 'f')])
    for s in (-1, 1):
        t.slab(s * 4.6 - .5, -1.1, -2, s * 4.6 + .5, 1.2, 2.4, 'rubber', .4, axis='z', d=[('ribs', 3)])
    for x, c in ((-1.2, 'FF5A4A'), (-.3, '5AA0FF')):
        t.lamp(x - .3, 1, 2.75, x + .3, 1.35, 3.25, 'time', c, '202024', e={'e': 'pulse', 'hi': .9})
    return t.at('fore', -4.6, -2.6, .2).at('muzzle', 0, 0, -4.4)


def windmeter():
    t = Thing('item_tool_windmeter', turnkey(), up=.8, down=3, turns=1.2, snap=.5, mass=.7)
    handle(t)
    t.rod((0, 0, -6), (0, 0, -12), .6, 'steel', n=6, lv=6, d=[('seam', .5)]).rod((0, 0, -12), (0, 0, -13), .95, 'graphite', n=6)
    t.g('cups', (0, 0, -13.5), [T('time', 'c', 60), T('spin', 'c', 360)])
    t.rod((0, 0, -13), (0, 0, -14.2), .6, 'steel', n=6, g='cups')
    for i in range(3):
        a = i * 120
        t.box(-.2, 0, -13.8, .2, 3.3, -13.4, 'steel', g='cups', axis='y', rot=(0, 0, a), about=(0, 0, -13.6), edge=False)
        t.rod((-.75, 3.7, -13.6), (.95, 3.7, -13.6), 1.15, 'white', .5, n=6, g='cups', rot=(0, 0, a), about=(0, 0, -13.6), d=[('dish',)])
    return t


def geomagnetic():
    t = pad(Thing('item_geomagnetic_detector', reader(), snap=.6), 7, 6.4, 2.2, 'iron')
    screen(t, -2.6, .4, 2.6, 2.4, 1.1)
    for i in range(5):
        line(t, -2.2 + i * .95, .8, -1.6 + i * .95, 2, 1.1, 'snap', GREEN, e={'lo': .1 + i * .15, 'hi': .2 + i * .15})
    # a needle that floats under glass and finds north
    t.rod((0, 1, -1.9), (0, 1.8, -1.9), 2.2, 'graphite').rod((0, 1.8, -1.9), (0, 1.9, -1.9), 1.8, 'glass', edge=False, lv=2)
    t.g('needle', (0, 2.1, -1.9), [T('time', 'b', 14, e='sine'), T('snap', 'b', 200, e='bump')])
    t.box(-.3, 1.95, -3.5, .3, 2.25, -1.9, 'red', g='needle', axis='z', taper=(.2, 1), edge=False, lv=6).box(-.3, 1.95, -1.9, .3, 2.25, -.3, 'blue', g='needle', axis='z', rot=(0, 180, 0), about=(0, 2.1, -1.1), taper=(.2, 1), edge=False, lv=5)
    return t


def crop_analyzer():
    t = pad(Thing('item_crop_analyzer', reader(), snap=.55), 7.2, 8, 1.8, 'iron', lv=4)
    screen(t, -2, -2.6, 2, 1.4, .9)
    for i, w in enumerate((1.4, 2.4, 1, 2)):
        line(t, -1.4, -2.2 + i * .9, -1.4 + w, -1.75 + i * .9, .9, 'snap', GREEN, e={'lo': .15 + i * .18, 'hi': .25 + i * .18})
    for x in (-2.4, -.8, .8, 2.4):
        t.lamp(x - .3, .85, 2.3, x + .3, 1.2, 2.9, 'ready', GREEN, DIM, e={'lo': .5, 'hi': .9})
    # two leaves of a clip that closes on the plant
    for s in (-1, 1):
        g = 'clip' + ('a' if s > 0 else 'b')
        t.g(g, (0, s * .2, -4.2), [T('ready', 'a', 9 * s), T('snap', 'a', -9 * s, e='bump')])
        t.box(-1.1, s * .45 - .25, -8, 1.1, s * .45 + .25, -4.2, 'steel', g=g, axis='z', lv=6, taper=(.7, 1))
        t.lamp(-.5, s * .2 - .06, -7.7, .5, s * .2 + .06, -6.7, 'snap', 'A8FFB8', DIM, g=g, m='flat', e={'lo': .05, 'hi': .2})
    return t


def radio(name, glow, off, tip, m='iron'):
    t = pad(Thing(name, reader(), snap=.5), 5.8, 9, 2, m)
    screen(t, -2, -4.5, 2, -1.9, 1)
    line(t, -1.6, -4.1, 1.6, -2.3, 1, 'energy', glow, off)
    for z in (-.4, 1.4):
        for x in (-1.2, 1.2):
            t.rod((x, .9, z), (x, 1.5, z), .62, 'graphite', n=6)
    return aerial(t, 3.3, .2, -2.6, 5, tip).slab(2.7, -.5, -2.8, 3.9, .9, -1, 'graphite', .3, axis='z')


def pack(name, glow, off, kind):
    """A module that looks after its bearer: one sign, one thing that gives it."""
    t = Thing(name, reader(first=(6.6, -6.2, -10, 46, 14, 0)), snap=.5)
    t.slab(-4, -1.6, -4, 4, 1.6, 4, 'white', .8, axis='z', lv=5, d=[('rivets', 'u'), ('seam', .5, 'lr')])
    t.slab(-3.1, 1.4, -3.1, 3.1, 1.85, 3.1, 'graphite', .7, axis='z', hide='d')
    e = {'e': 'pulse', 'hi': .4}
    if kind == 'field':                                   # a coil that stands in the middle; rings of it turn against each other
        t.lamp(-.7, 1.8, -.7, .7, 2.3, .7, 'time', glow, off, e=e)
        for i, (r, k) in enumerate(((1.5, 90), (2.4, -60))):
            g = f'ring{i}'
            t.g(g, (0, 2.1, 0), [T('time', 'b', k)])
            for j in range(6):
                t.box(-.56 * r, 1.85, r - .22, .56 * r, 2.35, r + .22, 'copper', g=g, axis='x', rot=(0, j * 60, 0), about=(0, 2.1, 0), lv=5)
    else:
        t.lamp(-.75, 1.8, -2.2, .75, 2.1, 2.2, 'time', glow, off, e=e, hide='d').lamp(-2.2, 1.8, -.75, -.75, 2.1, .75, 'time', glow, off, e=e, axis='x', hide='d').lamp(.75, 1.8, -.75, 2.2, 2.1, .75, 'time', glow, off, e=e, axis='x', hide='d')
        n = 2 if kind == 'food' else 1
        for i in range(n):                                # cartridges with what is given
            x = (i - (n - 1) / 2) * 3.4
            t.rod((x, 0, -3.8), (x, 0, -6.4), 1.1, 'clear', lv=5).lamprod((x, 0, -4), (x, 0, -6.2), .8, None, glow, n=6).rod((x, 0, -6.4), (x, 0, -7.2), .7, 'steel', .25, n=6)
    return t


ALL = [meter, lambda: scanner('item_tool_od_scanner', 'tape', 1, GREEN), lambda: scanner('item_tool_ov_scanner', 'shell', 3, GREEN), area_scanner, windmeter, geomagnetic, crop_analyzer,
       lambda: radio('item_electric_wireless_manager', '4CF06A', '103A18', 'FF4A3A'), lambda: radio('item_tesu_connector', 'A85AFF', '28123E', '9A4CFF', 'plain'),
       lambda: pack('item_electric_nutrition_supply', '6CFF4A', '16380E', 'food'), lambda: pack('item_electric_first_aid_life_support', 'FF4A4A', '3E1010', 'aid'),
       lambda: pack('item_electric_force_field_generator', 'FFC83A', '40300A', 'field')]
