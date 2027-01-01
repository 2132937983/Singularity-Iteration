# SPDX-License-Identifier: Apache-2.0
"""The electric tools: one family. Orange housing with the motor in it, a rubber grip with a trigger, steel where it works."""
import math

from holds import hold, motor, scanner, turnkey
from kit import T, Thing


def power_grip(t, z=0., tall=4.2, tilt=14, trigger=True):
    """The handle every motor tool has: rubber on a steel core, the trigger before it, the cells under it."""
    t.box(-.95, -tall, z - 1.1, .95, .6, z + 1.1, 'rubber', rot=(-tilt, 0, 0), about=(0, 0, z), axis='y', d=[('ribs', 3, 'fb'), ('panel', .2, .8, 1, 'lr')])
    if trigger:
        t.g('trigger', (0, .2, z - 1.5), [T('work', 'a', -18), T('snap', 'a', -18, e='bump')])
        t.box(-.45, -1.7, z - 1.75, .45, .2, z - 1.15, 'graphite', g='trigger', axis='y')
    return t


def charge(t, x, y, z, n=4, step=1.0, g='body', side=1, on='7CFF6A'):
    """The cells it has left: one light for each quarter."""
    for i in range(n):
        t.lamp(x - .12, y, z - i * step - .7, x + .12, y + .55, z - i * step, 'energy', on, '16301A', g=g, e={'lo': i / n, 'hi': i / n + .06})
    return t


def housing(t, z0, z1, w=5., h=5., y=.6, m='shell', vents=True):
    """The motor housing: two shells on a seam, cooling slots over the brushes, a steel belt where the gearbox is bolted on."""
    x, c = w / 2, 1.15
    mid = z0 + (z1 - z0) * .56
    t.slab(-x, y, z0 + 1, x, y + h, mid, m, c, axis='z', d=[('rivets', 'lr')], hide='b')
    t.slab(-x, y, mid, x, y + h, z1, m, c, axis='z', lv=6, d=[('vent', .55, .85, 'lr')] if vents else [], taper=(1, 1))
    t.slab(-x + .1, y + .1, mid - .15, x - .1, y + h - .1, mid + .15, 'graphite', c, axis='z', d=[('band', 0, 1, 'graphite', 1)])
    t.slab(-x, y, z1, x, y + h, z1 + 1.4, 'rubber', c, axis='z', d=[('ribs', 2)], rot=(0, 180, 0), taper=(.72, .72), hide='f')
    t.slab(-x - .3, y - .3, z0, x + .3, y + h + .3, z0 + 1.1, 'steel', c, axis='z', d=[('rivets', 'lrud')])
    t.box(-.8, y + h - .05, z0 + 1.6, .8, y + h + .6, z1 - .8, 'graphite', d=[('vent', .15, .85, 'u')], hide='d')
    return t


def side_handle(t, z, y, x=-1, drop=4.6):
    """The second hand: a bar under the gearbox."""
    t.rod((x * 1.1, y, z), (x * 1.1, y - drop, z - .5), .82, 'rubber', d=[('ribs', 3)])
    t.rod((x * 1.1, y - drop, z - .5), (x * 1.1, y - drop - .5, z - .55), 1.05, 'steel')
    t.rod((x * 1.1, y + .7, z), (x * 1.1, y, z), .6, 'steel')
    return t.at('fore', x * 1.1, y - drop * .5, z - .25)


def auger(t, z0, z1, r0, r1, m='steel', g='bit', turns=1.6, n=9, blades=2, edge=None):
    """A twist drill: short flats, each turned on from the last, round a core; it ends in a point."""
    t.rod((0, 0, z0), (0, 0, z1 + .6), r0 * .46, m, r1 * .45, n=6, g=g, lv=4)
    L = (z0 - z1) / n
    for i in range(n):
        r = r0 + (r1 - r0) * (i + .5) / n
        a = i / n * turns * 360
        z = z0 - i * L
        k = edge if edge and i >= n - 3 else m
        t.box(-r, -r * .36, z - L * 1.06, r, r * .36, z, k, g=g, axis='z', rot=(0, 0, a), about=(0, 0, z), lv=5 + (i % 2), edge=False, d=[('band', 0, .3, k, 3)])
    t.rod((0, 0, z1 + .7), (0, 0, z1 - .9), r1 * .8, edge or m, .02, n=4, g=g, lv=6)
    return t


def reamers(t, z, r, m='steel', g='bit', n=3, tip=None):
    """For more than one block: arms that lie along the gearbox and swing out into the ring."""
    for i in range(n):
        a = i * 360 / n
        hub = f'arm{i}'
        t.g(hub, (r * .8 * math.sin(math.radians(a)), r * .8 * math.cos(math.radians(a)), z), [T('spin', 'c', 0), ], of=g)
        t.groups[hub]['move'] = [{'by': 'ready', 'do': 'c', 'k': -a}, T('wide', 'a', 78, 0, 1, 'smooth')]
        x, y, zz = t.groups[hub].get('at', [0, 0, 0])
        t.box(x - .45, y - .35, zz - .4, x + .45, y + .35, zz + 4.6, m, g=hub, d=[('seam', .7)])
        t.box(x - .5, y - .5, zz + 3.6, x + .5, y + .9, zz + 4.9, tip or m, g=hub, lv=6)
    return t


def drill(name, mass, turns, up):
    t = Thing(name, motor(mass=mass), up=up, down=up * 2.2, turns=turns, mass=mass)
    power_grip(t, .4)
    housing(t, -7, 1.8)
    t.rod((0, 3.1, -7), (0, 3.1, -9.4), 2.7, 'steel', 2.5, d=[('seam', .6)]).rod((0, 3.1, -9.4), (0, 3.1, -11), 2.2, 'graphite', 1.7)
    side_handle(t, -8.6, .6)
    charge(t, 2.55, 3.3, -2.6, step=.9)
    charge(t, -2.55, 3.3, -2.6, step=.9)
    t.g('bit', (0, 3.1, -11), [T('spin', 'c', 360)], hot=True)
    return t


def centred(t, build):
    """Solids made round the axis, then lifted onto the axis of the gearbox (y 3.1)."""
    before = {k: len(v['solids']) for k, v in t.groups.items()}
    build()
    for k, v in t.groups.items():
        for s in v['solids'][before.get(k, 0):]:
            for i in range(2 * s[0]):
                s[2 + i * 3 + 1] += 310
        if k not in before and 'at' in v:
            v['at'][1] += 3.1
    return t


def iron_driller():
    t = drill('item_tool_iron_driller', 1., 7, .28)

    def bit():
        t.rod((0, 0, -11), (0, 0, -12.8), 1.5, 'graphite', 1.2, n=6, g='bit', d=[('flutes',)])
        auger(t, -12.8, -19.5, 1.75, 1.0)
        reamers(t, -11.6, 2.2)
    return centred(t, bit).at('bit', 0, 3.1, -20.4, 'bit')


def diamond_driller():
    t = drill('item_tool_diamond_driller', 1.1, 9, .32)

    def bit():
        t.rod((0, 0, -11), (0, 0, -12.6), 1.6, 'steel', 1.9, g='bit', d=[('seam', .6)])
        # a core bit: a tube with teeth of diamond, the pilot in the middle
        for i in range(8):
            a = i * 45
            t.box(-.78, 1.45, -16.6, .78, 2.0, -12.6, 'steel', g='bit', axis='z', rot=(0, 0, a), about=(0, 0, -14), lv=5 + i % 2, d=[('slot', .3, .75, 'u')] if i % 2 else [])
            t.box(-.5, 1.35, -17.8, .5, 2.25, -16.5, 'diamond', g='bit', axis='z', rot=(0, 0, a), about=(0, 0, -14), taper=(.7, .6), lv=5)
        auger(t, -12.8, -18.6, .95, .6, edge='diamond', n=7)
        reamers(t, -11.6, 2.3, tip='diamond')
    return centred(t, bit).at('bit', 0, 3.1, -19.5, 'bit')


def iridium_driller():
    t = drill('item_tool_iridium_driller', 1.45, 11, .42)

    def bit():
        # a roller bit: three cones, each on its own axle; they roll while the head turns
        t.rod((0, 0, -11), (0, 0, -13), 1.9, 'iridium', 2.5, g='bit', d=[('seam', .5)])
        for i in range(3):
            a = i * 120
            r = math.radians(a)
            c = (1.35 * math.sin(r), 1.35 * math.cos(r), -14.6)
            t.box(-.7, 1.5, -15.2, .7, 2.6, -12.6, 'iridium', g='bit', axis='z', rot=(0, 0, -a), about=(0, 0, -14), lv=5)
            g = f'cone{i}'
            t.g(g, c, [T('ready', 'c', -a), T('ready', 'a', 34), T('spin', 'c', -540)], of='bit', hot=True)
            x, y, z = c
            t.rod((x, y, z + 1.1), (x, y, z - .3), 1.5, 'steel', 1.5, n=6, g=g, lv=5)
            t.rod((x, y, z - .3), (x, y, z - 2.2), 1.35, 'diamond', .45, n=6, g=g, lv=5)
            for k in range(6):
                t.box(x - .3, y + 1.25, z - .1, x + .3, y + 1.9, z + .7, 'diamond', g=g, axis='y', rot=(0, 0, k * 60), about=(x, y, z), lv=6)
        reamers(t, -11.6, 2.6, m='iridium', tip='diamond')
    t = centred(t, bit).at('bit', 0, 3.1, -16.8, 'bit')
    t.lamp(-.45, 6.1, -5.2, .45, 6.45, -.2, 'speed', 'FFC45A', '3A2A12')
    return t


def chainsaw():
    t = Thing('item_tool_iron_chainsaw', motor(scale=.6, mass=1.3, tremble=.13, first=(8.6, -8.4, -10.5, 6, 12, -6), stance=[T('ready', 'b', 4), T('work', 'b', -6)]), up=.3, down=.7, turns=5, mass=1.3, open=.25)
    power_grip(t, .4)
    housing(t, -6.5, 2.6, 5.4, 5.2)
    # the hoop for the second hand, and the guard before it that lifts for felling
    t.box(-3.5, 1.2, -5.2, -2.9, 7.4, -4.2, 'rubber', axis='y').box(2.9, 1.2, -5.2, 3.5, 7.4, -4.2, 'rubber', axis='y')
    t.box(-3.5, 7.1, -5.3, 3.5, 8.1, -4.1, 'rubber', axis='x', d=[('ribs', 3)]).at('fore', -3.2, 5.2, -4.7)
    t.g('guard', (0, 3.2, -7.2), [T('wide', 'a', -38, 0, 1, 'smooth')])
    t.box(-2.4, 3.2, -7.6, 2.4, 7.6, -7.1, 'graphite', g='guard', axis='y', d=[('panel', .3, .85, 2, 'fb')])
    # the bar and the chain that runs round it
    t.box(-.35, 1.7, -19, .35, 4.5, -6.5, 'steel', d=[('slot', .1, .85, 'lr')], lv=6)
    t.rod((-.36, 3.1, -18.9), (.36, 3.1, -18.9), 1.52, 'steel', n=8, lv=6)
    way, r, y0 = [], 1.75, 3.1
    for k in range(9):
        a = math.pi * k / 8
        way += [round(y0 - r * math.cos(a), 3), round(-18.9 - r * math.sin(a), 3)]
    way += [round(y0 + r, 3), -6.2, round(y0 - r, 3), -6.2]
    t.g('chain', (0, 0, 0), belt={'n': 26, 'by': 'spin', 'k': .42, 'way': way})
    t.box(-.5, -.15, -.45, .5, .3, .45, 'graphite', g='chain', lv=4, edge=False)
    t.box(-.3, .25, -.35, .3, .95, .15, 'steel', g='chain', axis='y', taper=(1, .4), lv=7, edge=False)
    charge(t, 2.75, 3.6, -1.7, step=.9)
    return charge(t, -2.75, 3.6, -1.7, step=.9)


def handle(t, z0=-5.2, z1=3.2, r=1.55):
    """The small handle: an orange grip with the cells in it, a steel collar where the tool is set in."""
    t.slab(-r, -r, z0, r, r, z1, 'shell', .8, axis='z', d=[('ribs', 4, 'lrd'), ('rivets', 'u')])
    t.slab(-r * .8, -r * .8, z1, r * .8, r * .8, z1 + .9, 'rubber', .7, axis='z')
    t.slab(-r - .2, -r - .2, z0 - .8, r + .2, r + .2, z0, 'steel', .8, axis='z')
    t.g('trigger', (0, -r, z0 + 1.6), [T('snap', 'y', .5, e='bump'), T('use', 'y', .5)])
    t.box(-.5, -r - .7, z0 + .8, .5, -r + .1, z0 + 2.4, 'graphite', g='trigger', axis='z')
    for i in range(4):
        t.lamp(-.3, r - .05, z0 + 1 + i * .95, .3, r + .25, z0 + 1.6 + i * .95, 'energy', '7CFF6A', '16301A', e={'lo': i / 4, 'hi': i / 4 + .06})
    return t


def tiller():
    t = Thing('item_tool_iron_hoe', hold(2, .6, .8, (7.6, -5.4, -8.5, -14, 10, -6), (-48, -26, 0), (26, 22, 0), .3, True,
              [T('snap', 'z', -3, e='bump'), T('snap', 'y', -1.2, e='bump'), T('spin', 'y', .1, e='sine', w='work')], [T('snap', 'a', -18, e='bump')], [T('snap', 'b', -48, e='bump'), T('snap', 'a', -24, e='bump')], stance=[T('ready', 'b', 26)]), up=.12, down=.4, turns=5, snap=.45, mass=1.1)
    handle(t, -5, 3)
    t.slab(-1.9, -1.2, -9.6, 1.9, 2.4, -5.8, 'shell', .9, axis='z', d=[('vent', .3, .7, 'lr')])
    t.rod((0, .4, -9.6), (0, -.6, -17), .75, 'steel', d=[('seam', .15)])
    t.rod((0, .25, -10.6), (0, -.1, -13.2), 1.05, 'rubber', d=[('ribs', 3)]).at('fore', 0, .1, -12)
    t.box(-3, -2.1, -18.6, -2.5, .2, -16.4, 'iron').box(2.5, -2.1, -18.6, 3, .2, -16.4, 'iron').box(-3, -.4, -18.4, 3, .3, -16.6, 'iron', axis='x')
    t.g('rotor', (0, -1.3, -17.6), [T('spin', 'a', -360)])
    t.rod((-2.5, -1.3, -17.6), (2.5, -1.3, -17.6), .55, 'graphite', n=6, g='rotor')
    for k, x in enumerate((-1.8, -.6, .6, 1.8)):
        for j in range(3):
            a = k * 30 + j * 120
            t.box(x - .28, .2, -18, x + .28, 1.6, -17.2, 'steel', g='rotor', axis='y', rot=(a, 0, 0), about=(x, -1.3, -17.6), lv=5, edge=False)
            t.box(x - .28, 1.3, -18.9, x + .28, 1.9, -17.4, 'steel', g='rotor', axis='z', rot=(a, 0, 0), about=(x, -1.3, -17.6), lv=7, edge=False, taper=(1, .3))
    return t


def wrench_elc():
    t = Thing('item_tool_wrench_elc', turnkey(), up=.06, down=.25, turns=3, snap=.35, mass=.8)
    handle(t)
    t.rod((0, 0, -6), (0, 0, -8.2), 1.2, 'steel', d=[('seam', .5)]).rod((0, 0, -8.2), (0, 0, -11.5), .62, 'steel', n=6, lv=6)
    t.g('head', (0, 0, -11.5), [T('spin', 'c', 360)])
    # a ratchet head with two jaws
    t.slab(-1.7, -1.2, -13.2, 1.7, 1.2, -11.3, 'graphite', .7, g='head', axis='z', d=[('rivets', 'ud')])
    for x in (-1, 1):
        t.box(x * 1.2 - .5, -1.1, -16, x * 1.2 + .5, 1.1, -13.1, 'steel', g='head', axis='z', lv=6, taper=(.8, .85), shift=(.1 * x, 0), d=[('ribs', 3, 'r' if x < 0 else 'l')])
    return t


def treetap_elc():
    t = Thing('item_tool_treetap_elc', turnkey(), up=.06, down=.3, turns=3, snap=.45, mass=.8)
    handle(t)
    t.rod((0, 0, -6), (0, 0, -8), 1.25, 'steel', d=[('seam', .4)]).rod((0, 0, -8), (0, 0, -13), .7, 'steel', lv=6)
    t.g('bit', (0, 0, -13), [T('spin', 'c', 360)])
    t.rod((0, 0, -12.6), (0, 0, -15.6), .8, 'steel', .35, n=6, g='bit', lv=7, d=[('flutes',)])
    # the pump: a wheel that squeezes the hose, and the bowl under it
    t.g('pump', (0, 1.6, -7.4), [T('spin', 'a', 360)])
    t.rod((-.8, 1.9, -7.4), (.8, 1.9, -7.4), 1.15, 'graphite', n=6, g='pump', d=[('dish', 'steel')])
    t.box(-.25, -2.1, -10.6, .25, -.4, -10, 'rubber')
    t.slab(-1.2, -4.2, -11.6, 1.2, -2.1, -9.1, 'clear', .5, axis='y', lv=3)
    return t.lamp(-.95, -3.9, -11.3, .95, -2.9, -9.4, 'snap', 'E8B860', '8A5A20')


def fishing_rod():
    t = Thing('item_electric_fishing_rod', hold(1, .62, .8, (8.8, -6.8, -10.5, 34, 2, 0), None, (62, 0, 0), fm=[T('open', 'a', -14, e='smooth'), T('snap', 'a', 26, e='bump')], am=[T('open', 'a', -46), T('open', 'b', -8)], wm=[T('open', 'a', 20)]), up=.15, down=.3, turns=4, open=.25, snap=.35, mass=.6)
    handle(t, -4.6, 4.4)
    # the reel with its motor
    t.slab(-.9, -3.4, -5.4, .9, -1.2, -3.4, 'graphite', .5, axis='z').rod((-1.9, -2.7, -4.4), (1.9, -2.7, -4.4), 1.2, 'steel', d=[('coil',)])
    t.g('reel', (0, -2.7, -4.4), [T('open', 'a', 720, e='smooth'), T('snap', 'a', 720, e='smooth')])
    t.box(1.9, -2.95, -4.65, 2.5, -1.2, -4.15, 'steel', g='reel', axis='y').rod((2.4, -1.4, -4.4), (3.6, -1.4, -4.4), .45, 'shell', n=6, g='reel')
    # the rod bends with the line
    last, z, r, y = 'body', -5.4, .55, 0
    for i in range(4):
        g = f'rod{i}'
        t.g(g, (0, 0, z), [T('open', 'a', -4.5, e='smooth'), T('snap', 'a', 9, e='bump')], of=last)
        t.rod((0, 0, z), (0, 0, z - 5), r, 'steel', r - .1, n=6, g=g, lv=6)
        t.box(-.28, -.95, z - 4.9, .28, -.3, z - 4.5, 'graphite', g=g, axis='y', edge=False)
        last, z, r = g, z - 5, r - .11
    t.at('line', 0, -.6, z + .2, last)
    return t


def lighter():
    t = Thing('item_electric_lighter', hold(1, .62, .75, (7.8, -6.4, -10.5, 4, 4, 0), (-40, -6, 0), (0, 0, 0), .4, True, [T('snap', 'z', -1.6, e='bump'), T('snap', 'a', 4, e='bump')], [T('snap', 'a', -34, e='bump'), T('use', 'a', -34)]), snap=.35, mass=.7)
    power_grip(t, .6, 3.8)
    t.slab(-1.9, .5, -6, 1.9, 4.3, 3.4, 'steel', .9, axis='z', lv=4, d=[('seam', .55), ('vent', .16, .36, 'lr')])
    t.slab(-2.1, .3, -7.2, 2.1, 4.5, -6, 'graphite', .9, axis='z', d=[('rivets', 'lrud')])
    t.box(-.6, 4.2, -4.8, .6, 5, 2, 'shell', d=[('ribs', 3, 'u')])
    for x in (-1.15, 1.15):           # two electrodes, the arc between them
        t.rod((x, 2.4, -7.2), (x, 2.4, -9.2), .62, 'white', d=[('ribs', 2)]).rod((x, 2.4, -9.2), (x * .55, 2.4, -11.4), .38, 'copper', .16, n=6, lv=6)
    t.lamp(-.62, 2.3, -11.5, .62, 2.5, -11.25, 'snap', 'CFEFFF', '20262C', e={'lo': .02, 'hi': .1})
    charge(t, 1.95, 2.4, -1.4, step=.9)
    return charge(t, -1.95, 2.4, -1.4, step=.9).at('muzzle', 0, 2.4, -11.4)


def obscurator():
    t = Thing('item_obscurator', hold(2, .6, .62, (5.6, -5.8, -10.5, 34, 6, 0), (-58, -20, 0), (30, 0, 0), .3, True, palm=(0, -2.4, .4), fm=[T('snap', 'y', 1.1, e='bump'), T('snap', 'z', 1, e='bump')], am=[T('snap', 'a', -14, e='bump')]), snap=.5, mass=.8)
    t.slab(-5.4, -.2, -9.4, 5.4, 1.6, 1.6, 'iron', .7, axis='z', d=[('rivets', 'u')])
    t.box(-4.5, 1.5, -8.6, 4.5, 1.75, .6, 'glass', hide='d', lv=2, edge=False)
    t.lamp(-4.1, 1.7, -8.2, 4.1, 1.82, .2, 'snap', 'D8ECF4', '12181C', m='flat', hide='d')
    for x, c in ((-2.4, 'FF4A3A'), (0, '5AFF5A'), (2.4, '4A8AFF')):
        t.lamp(x - .5, 1.7, .75, x + .5, 1.95, 1.3, 'time', c, '18181C', e={'e': 'pulse', 'hi': .5})
    for x in (-5.9, 5.9):
        t.slab(x - .8, -.6, -6.6, x + .8, 1.9, -.6, 'rubber', .5, axis='z', d=[('ribs', 3)])
    # the lens under it looks at what is copied; its leaves shut for the picture
    t.rod((0, .4, -5), (0, -2.4, -5), 2.3, 'graphite', 1.9, d=[('ribs', 2)]).rod((0, -2.4, -5), (0, -2.5, -5), 1.5, 'glass', lv=5)
    for i in range(6):
        g = f'leaf{i}'
        t.g(g, (0, -2.5, -5), [T('ready', 'b', i * 60), T('snap', 'x', -1.1, e='bump')])
        t.box(1.1, -2.75, -6.1, 2.2, -2.55, -3.9, 'graphite', g=g, edge=False)
    return t.at('fore', -5.9, -2, -3.2)


def power_unit(small):
    t = Thing('item_tool_power_unit_small' if small else 'item_tool_power_unit', hold(1, .62, .75, (7.8, -6.2, -10.5, 24, 24, 0), None, (30, 0, 0)))
    r = 1.7 if small else 2.5
    t.slab(-r, -r, -r * 1.7, r, r, r * 1.7, 'shell', .9, axis='z', d=[('vent', .3, .62, 'lr'), ('rivets', 'u')])
    t.slab(-r - .2, -r - .2, -r * 1.7 - .8, r + .2, r + .2, -r * 1.7, 'steel', .9, axis='z', d=[('rivets', 'lrud')])
    t.rod((0, 0, -r * 1.7 - .8), (0, 0, -r * 1.7 - 2.4), .7, 'steel', n=6, lv=6)
    t.slab(-r * .7, -r * .7, r * 1.7, r * .7, r * .7, r * 1.7 + .7, 'graphite', .6, axis='z', d=[('dish', 'copper')])
    if not small:
        t.box(-3.1, -3.1, -3.6, -2.4, -2.3, 3.6, 'iron').box(2.4, -3.1, -3.6, 3.1, -2.3, 3.6, 'iron').box(-3.1, -2.6, -2.3, -2.3, -1.2, -1.7, 'iron', axis='y').box(2.3, -2.6, -2.3, 3.1, -1.2, -1.7, 'iron', axis='y').box(-3.1, -2.6, 1.7, -2.3, -1.2, 2.3, 'iron', axis='y').box(2.3, -2.6, 1.7, 3.1, -1.2, 2.3, 'iron', axis='y').box(-3.1, -3.1, 1.6, 3.1, -2.4, 2.4, 'iron', axis='x').box(-3.1, -3.1, -2.4, 3.1, -2.4, -1.6, 'iron', axis='x')
        t.rod((-1.5, 2.4, 1.8), (-1.5, 3.7, 1.8), .55, 'copper', n=6).rod((1.5, 2.4, 1.8), (1.5, 3.7, 1.8), .55, 'copper', n=6)
    return t


ALL = [iron_driller, diamond_driller, iridium_driller, chainsaw, tiller, wrench_elc, treetap_elc, fishing_rod, lighter, obscurator, lambda: power_unit(False), lambda: power_unit(True)]
