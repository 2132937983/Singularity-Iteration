# SPDX-License-Identifier: Apache-2.0
"""The guns, the bow and what is thrown. Each has one mechanism that says how it works: what is charged, where it is held, what gives way."""
import math

from electric import charge, power_grip
from holds import gun, hold, turnkey
from kit import T, Thing


def stock(t, z, y=1.6, L=6, m='alloy', lv=5, butt='rubber'):
    """What takes the kick: a buffer tube and a pad."""
    t.slab(-.8, y - .2, z, .8, y + 1.6, z + L - 1, m, .4, axis='z', lv=lv)
    t.slab(-1.2, y - 3.2, z + L - 2.4, 1.2, y + 1.8, z + L - .8, m, .4, axis='y', lv=lv, d=[('panel', .2, .8, 1, 'lr')])
    return t.slab(-1.3, y - 3.4, z + L - .9, 1.3, y + 2, z + L, butt, .4, axis='y', d=[('ribs', 3)])


def rail(t, z0, z1, y, m='graphite', w=.9):
    return t.box(-w, y, z0, w, y + .5, z1, m, axis='z', d=[('ribs', 2, 'u')])


def rifle(name, skin, stage):
    """Electromagnetic: coils along a bore pull the slug through. Each model has one stage more; the carriage runs back with the shot."""
    L = (-17, -19.5, -21)[stage]
    t = Thing(name, gun(mass=(1, 1.1, .9)[stage]), up=.1, down=.5, turns=6, snap=.3, mass=1 + .1 * stage)
    power_grip(t, .2, 4)
    t.slab(-1.5, .6, -6.4, 1.5, 4, 3.4, 'alloy', .6, axis='z', lv=6, d=[('seam', .42), ('rivets', 'lr')])
    stock(t, 3.2)
    # the red (blue) keel is the store: it lies on top, from the stock to the coils
    t.slab(-1, 3.8, -7.6, 1, 5, 4.4, skin, .45, axis='z', lv=4, d=[('seam', .7)])
    t.box(-.85, -3.1, -5.2, .85, .8, -2.6, 'graphite', axis='y', rot=(10, 0, 0), about=(0, .8, -4), d=[('ribs', 3, 'fb'), ('tag', .5, .3, 2, 3, skin, 5, 'lr')])
    t.slab(-1.3, 1, -11, 1.3, 3.4, -6.3, 'graphite', .5, axis='z', d=[('vent', .2, .8, 'lr')]).at('fore', 0, .7, -9)
    t.g('carriage', (0, 0, 0), [T('kick', 'z', 1.5)], hot=True)
    t.rod((0, 2.3, -10.8), (0, 2.3, L), .62, 'steel', g='carriage', lv=6)
    n = 2 + stage
    for i in range(n):
        z = -11.8 - i * (abs(L) - 13) / n
        t.rod((0, 2.3, z), (0, 2.3, z - 1.1), 1.35, 'copper', lv=4, d=[('coil',)])
        t.lamp(-.45, 3.4, z - .95, .45, 3.9, z - .15, 'kick', ('FF8A6A', 'FF8A6A', '8AC8FF')[stage], ('3A1210', '3A1210', '101E3A')[stage], e={'lo': .15 + .2 * i, 'hi': .45 + .2 * i})
    for s in (-1, 1):
        t.box(s * 1.25 - .2, 1.8, L + .6, s * 1.25 + .2, 2.8, -10.8, 'alloy', axis='z', lv=6)
    t.rod((0, 2.3, L), (0, 2.3, L - 1.3), 1.1, 'graphite', .95, g='carriage', d=[('vent', .2, .8)]).at('muzzle', 0, 2.3, L - 1.4)
    if stage == 0:
        t.box(-.25, 5, -6.6, .25, 5.9, -6, 'graphite', axis='y').box(-.7, 5, 3, .7, 5.7, 3.5, 'graphite', axis='x')
    if stage == 1:                                        # a second store: the blue cell in the keel
        for i in range(3):
            t.lamp(-.55, 4.75, -5.6 + i * 1.6, .55, 5.25, -4.5 + i * 1.6, 'energy', '5AB4FF', '12244A', e={'lo': i / 3, 'hi': i / 3 + .1})
        t.box(-.3, 5, 2.6, .3, 6, 3.1, 'graphite', axis='y')
    if stage == 2:                                        # the sight, and fins that stand up when it is hot
        t.rod((0, 6.3, -3.6), (0, 6.3, 2), 1, 'graphite', d=[('band', 0, .12, 'steel', 5), ('band', .88, 1, 'steel', 5)]).box(-.4, 4.8, -2.6, .4, 5.6, .6, 'graphite', axis='z')
        t.lamprod((0, 6.3, -3.55), (0, 6.3, -3.75), .75, None, '6AB8FF')
        for s in (-1, 1):
            g = 'fin' + ('r' if s > 0 else 'l')
            t.g(g, (s * 1.3, 3.3, -8.6), [T('heat', 'c', -s * 48, .05, .7, 'smooth')])
            t.box(s * 1.3 - .18, 1.2, -10.8, s * 1.3 + .18, 3.3, -6.5, 'copper', g=g, axis='z', lv=5, d=[('ribs', 2)])
    return charge(t, 1.55, 1.3, -2.2, step=.9, on=('FF9A6A', 'FF9A6A', '7AC8FF')[stage])


def laser_miner():
    """A pumped rod in a mirrored tube; the head before it carries ten lenses, and the mode turns the one it needs into the beam."""
    t = Thing('item_tool_laser_miner', gun(mass=.8), up=.2, down=.6, turns=4, snap=.3, mass=1.1)
    power_grip(t, .2, 4)
    t.slab(-1.9, .5, -9, 1.9, 4.5, 3.4, 'alloy', .9, axis='z', lv=6, d=[('seam', .7), ('rivets', 'lr')])
    t.slab(-2.05, .9, 3.3, 2.05, 4.1, 5, 'graphite', .8, axis='z', d=[('vent', 0, 1, 'lr')])
    for x in (-1.95, 1.95):                               # the rod, seen through the slot
        t.box(x - .06, 1.9, -7.8, x + .06, 3.1, 1.6, 'graphite', axis='z', lv=1).lamp(x - .12, 2.2, -7.4, x + .12, 2.8, 1.2, 'aim', 'FF5A4A', '5A1210', axis='z')
    t.slab(-1.2, -.6, -9, 1.2, .7, -5.2, 'rubber', .4, axis='z', d=[('ribs', 3)]).at('fore', 0, -.2, -7)
    t.box(-.8, 4.4, -5, .8, 5.2, 2, 'graphite', axis='z', d=[('ribs', 2, 'u')])
    t.rod((0, 2.5, -9), (0, 2.5, -11), 2.2, 'steel', 1.7, d=[('seam', .5)])
    t.g('turret', (0, 1.1, -12), [T('mode', 'c', 36)])
    t.rod((0, 1.1, -11), (0, 1.1, -12.6), 2.7, 'graphite', n=10, g='turret', d=[('rivets',)])
    for i in range(10):
        t.lamp(-.36, 2.15, -12.85, .36, 2.85, -12.5, None, ('FF6A5A', 'FFB05A')[i % 2], g='turret', rot=(0, 0, i * 36), about=(0, 1.1, -12))
    t.g('nozzle', (0, 2.5, -12.6), [T('kick', 'z', .9)], hot=True)
    t.rod((0, 2.5, -12.6), (0, 2.5, -15.6), 1.15, 'steel', .8, g='nozzle', lv=6, d=[('seam', .35)]).lamprod((0, 2.5, -15.6), (0, 2.5, -15.8), .55, 'aim', 'FFD0C0', '4A1A16', g='nozzle')
    charge(t, 1.95, 3.4, 2.6, step=.9, on='FF9A6A')
    return t.at('muzzle', 0, 2.5, -15.8)


def plasma_gun():
    """A magnetic bottle: gas is heated between two rings and let out at the front."""
    t = Thing('item_tool_electric_plasma_gun', gun(mass=1.3), up=.2, down=.6, turns=3, mass=1.3)
    power_grip(t, .2, 4)
    t.slab(-1.7, .5, -4.4, 1.7, 4.3, 3.4, 'alloy', .7, axis='z', lv=6, d=[('seam', .45), ('rivets', 'lr')])
    stock(t, 3.2)
    t.slab(-1.1, 4.1, -15, 1.1, 5.4, 4, 'crimson', .45, axis='z', lv=4, d=[('seam', .35), ('seam', .7)])
    t.slab(-1.3, .2, -9, 1.3, 1.2, -4.2, 'graphite', .4, axis='z').slab(-1, -1, -8.4, 1, .4, -5, 'rubber', .4, axis='z', d=[('ribs', 3)]).at('fore', 0, -.4, -6.8)
    t.lamprod((0, 2.6, -4.4), (0, 2.6, -10.2), 1.05, 'aim', '9AE0FF', '1C3E6A')
    for i in range(3):                                    # the rings of the bottle close up before it is let go
        g = f'ring{i}'
        t.g(g, (0, 2.6, -5.6 - i * 1.9), [T('aim', 'z', -.7 * (i - 1)), T('kick', 'z', .5 * i)])
        t.rod((0, 2.6, -5.1 - i * 1.9), (0, 2.6, -6.1 - i * 1.9), 1.9, 'copper', g=g, lv=5, d=[('coil',)])
    t.slab(-1.5, 1.1, -13, 1.5, 4.1, -10.2, 'steel', .7, axis='z', lv=5)
    t.g('barrel', (0, 2.6, -13), [T('kick', 'z', 1.1)], hot=True)
    t.rod((0, 2.6, -13), (0, 2.6, -17), 1.2, 'graphite', 1.5, g='barrel', d=[('seam', .6)]).lamprod((0, 2.6, -17), (0, 2.6, -17.2), 1, 'aim', 'CFF0FF', '142440', g='barrel')
    charge(t, 1.75, 1.6, 2.4, step=.9, on='7AC8FF')
    return t.at('muzzle', 0, 2.6, -17.2)


def launcher():
    """Heavy plasma: the rings on the barrel draw back and press the charge together; they fly forward with it."""
    t = Thing('item_tool_plasma_launcher', gun(mass=1.9, scale=.56, scale3=.78, first=(7.6, -6.6, -8.5, 0, 3, 0)), up=.3, down=.8, turns=2, mass=1.9)
    power_grip(t, .6, 4.4)
    t.slab(-2.6, .4, -6, 2.6, 5.8, 4.4, 'titanium', 1.1, axis='z', lv=4, d=[('seam', .5), ('rivets', 'lr')])
    t.slab(-2.3, .8, 4.3, 2.3, 5.4, 6.6, 'graphite', 1, axis='z', d=[('vent', .1, .9, 'lru')])
    t.slab(-1.3, -1.2, -10.4, 1.3, .6, -5.6, 'rubber', .5, axis='z', d=[('ribs', 3)]).at('fore', 0, -.6, -8)
    t.slab(-.9, 5.6, -5, .9, 7, 2.4, 'graphite', .4, axis='z').lamp(-.5, 6.9, -4.4, .5, 7.2, 1.8, 'draw', 'C08AFF', '241436', axis='z')
    t.rod((0, 3.1, -6), (0, 3.1, -7.4), 2.7, 'steel', 2.2, d=[('seam', .5)])
    t.lamprod((0, 3.1, -7.2), (0, 3.1, -16.4), 1.15, 'draw', 'D8B4FF', '3E2466')
    for i in range(4):
        g = f'ring{i}'
        t.g(g, (0, 3.1, -8.6 - i * 2.3), [T('draw', 'z', .5 * i + .2), T('kick', 'z', -.9), T('draw', 'c', 45 * (1 if i % 2 else -1))])
        t.rod((0, 3.1, -8.1 - i * 2.3), (0, 3.1, -9.2 - i * 2.3), 2.1, 'white', g=g, lv=5, d=[('seam', .5)])
        for a in (0, 180):
            t.box(-.4, 4.9, -9.1 - i * 2.3, .4, 5.8, -8.2 - i * 2.3, 'copper', g=g, axis='y', rot=(0, 0, a), about=(0, 3.1, 0))
    for s in (-1, 1):
        t.box(s * 2.5 - .3, 2.6, -17, s * 2.5 + .3, 3.6, -5.8, 'titanium', axis='z', lv=5)
    t.rod((0, 3.1, -16.2), (0, 3.1, -18.4), 2.5, 'titanium', 2, d=[('dish',), ('seam', .5)], lv=5)
    charge(t, 2.65, 1.3, 2.6, on='C08AFF')
    return t.at('muzzle', 0, 3.1, -18.5)


def tachyon():
    """Quantum: nothing is pushed out. Two rings turn against each other until the crystal between them answers."""
    t = Thing('item_tool_tachyon_disruptor', gun(mass=1.2, scale=.55), up=.5, down=1.4, turns=1.4, mass=1.4)
    power_grip(t, .4, 4.2)
    t.slab(-2, .4, -5, 2, 4.9, 4, 'dark', 1, axis='z', lv=5, d=[('seam', .55)])
    t.slab(-1.5, 1, 3.9, 1.5, 4.5, 7, 'dark', .9, axis='z', lv=4, d=[('ribs', 4)]).slab(-1.7, -.2, 6.8, 1.7, 5.2, 7.8, 'rubber', .6, axis='y')
    t.slab(-1.1, -.9, -9.4, 1.1, .6, -5, 'dark', .5, axis='z', lv=4, d=[('ribs', 3)]).at('fore', 0, -.3, -7.2)
    for s in (-1, 1):                                     # the fork that holds the field
        t.slab(s * 2.3 - .5, 1.5, -16, s * 2.3 + .5, 3.9, -4.6, 'dark', .35, axis='z', lv=6, taper=(.8, .7), d=[('seam', .3)])
        t.lamp(s * 2.3 + s * .46 - .06, 2.5, -14.6, s * 2.3 + s * .46 + .06, 2.9, -6, 'aim', '8AE4FF', '1C3A50', axis='z')
    t.g('crystal', (0, 2.7, -9.6), [T('time', 'c', 30), T('spin', 'c', 360)])
    t.lamprod((0, 2.7, -7.6), (0, 2.7, -9.6), .25, 'aim', 'F0DCFF', '7A4AC0', g='crystal', n=4, r1=1.15).lamprod((0, 2.7, -9.6), (0, 2.7, -12.6), 1.15, 'aim', 'F0DCFF', '7A4AC0', g='crystal', n=4, r1=.1)
    for i, (z, k) in enumerate(((-7.4, 360), (-12.2, -360))):
        g = f'halo{i}'
        t.g(g, (0, 2.7, z), [T('time', 'c', 24 * (1 - 2 * i)), T('spin', 'c', k)])
        for j in range(6):
            a = j * 60
            t.box(-.95, 4.25, z - .4, .95, 4.85, z + .4, 'white', g=g, axis='x', rot=(0, 0, a), about=(0, 2.7, z), lv=5)
            if j % 2 == 0:
                t.lamp(-.3, 4.1, z - .2, .3, 4.3, z + .2, 'speed', 'E0C0FF', '4A2A7A', g=g, rot=(0, 0, a), about=(0, 2.7, z))
    t.rod((0, 2.7, -5), (0, 2.7, -6.2), 1.6, 'steel', 1, lv=5)
    t.slab(-.7, 4.7, -3.6, .7, 5.9, 2, 'dark', .35, axis='z', lv=5)
    charge(t, 2.05, 2.9, 2, step=.9, on='B48AFF')
    return t.at('muzzle', 0, 2.7, -16)


def air_cannon():
    """It tears the air into plasma between four vanes; while it charges they spread and the core between them wakes."""
    t = Thing('item_tool_plasma_air_cannon', gun(mass=1.6, scale=.56, first=(7.4, -6.4, -9, 0, 3, 0)), up=.5, down=1, turns=3, mass=1.6)
    power_grip(t, .4, 4.2)
    t.slab(-1.8, .5, -3.6, 1.8, 4.6, 3.6, 'dark', .8, axis='z', lv=4, d=[('seam', .5), ('rivets', 'lr')])
    stock(t, 3.4, m='dark', lv=5)
    t.slab(-1.1, -.9, -9, 1.1, .7, -4.4, 'rubber', .45, axis='z', d=[('ribs', 3)]).at('fore', 0, -.3, -6.8).slab(-1.3, .4, -9.4, 1.3, 1.2, -3.4, 'dark', .3, axis='z', lv=5)
    t.g('fan', (0, 2.6, -4.6), [T('time', 'c', 40), T('spin', 'c', 360)])
    t.rod((0, 2.6, -3.6), (0, 2.6, -5.8), 2.2, 'graphite', 1.7, d=[('dish',)])
    t.lamprod((0, 2.6, -5.7), (0, 2.6, -7.2), 1.15, 'draw', 'FF5A5A', '5A1016', r1=.7)
    for i in range(4):
        t.box(-.2, 2.8, -6.6, .2, 4.2, -5.9, 'steel', g='fan', axis='y', rot=(0, 0, i * 90), about=(0, 2.6, 0), lv=6)
    for i in range(4):
        g, a = f'vane{i}', 45 + i * 90
        t.g(g, (0, 2.6, -7), [T('ready', 'c', a), T('draw', 'a', 7, 0, 1, 'smooth'), T('kick', 'a', -5)])
        t.slab(-.65, 3.7, -19, .65, 4.9, -5.4, 'dark', .3, g=g, axis='z', lv=5, taper=(.7, .7), d=[('seam', .25), ('seam', .6)])
        for k in range(4):
            t.lamp(-.3, 3.56, -9.4 - k * 2.4, .3, 3.74, -8 - k * 2.4, 'draw', '7AD4FF', '12344E', g=g, e={'lo': k * .22, 'hi': k * .22 + .2}, axis='z')
    charge(t, 1.85, 3.3, 2.2, step=.9, on='7AD4FF')
    return t.at('muzzle', 0, 2.6, -18.5)


def rocket_launcher():
    """A tube on the shoulder, open behind: what flies forward is paid for by what is blown out of the back, and it hardly kicks. The breech swings open behind the shot, and the next round slides in."""
    t = Thing('item_tool_rocket_launcher', gun(mass=2.1, push=.3, scale=.58, scale3=.9, first=(8.2, -6.2, -7.5, 0, 3, 0)), snap=1.1, mass=2.1)
    power_grip(t, 0, 4.2)
    y = 4.2
    t.rod((0, y, 8), (0, y, -15), 2.5, 'plain', d=[('seam', .2), ('seam', .5), ('seam', .78)], lv=6)
    t.rod((0, y, -15), (0, y, -16.6), 2.9, 'graphite', 3.1, d=[('dish',)])
    t.slab(-1, .4, -9, 1, 2.2, 2.6, 'graphite', .4, axis='z').slab(-.95, -3.6, -8.6, .95, .6, -6.8, 'rubber', .45, axis='y', d=[('ribs', 3)]).at('fore', 0, -1.6, -7.7)
    t.slab(-2, .9, 2, 2, 2.3, 6, 'rubber', .5, axis='z', d=[('ribs', 3, 'd')])
    t.g('breech', (0, y + 2.4, 8), [T('snap', 'a', 105, .05, .95, 'bump')])
    t.rod((0, y, 8), (0, y, 10.4), 2.7, 'graphite', 3, g='breech', d=[('dish',), ('seam', .4)])
    t.g('round', (0, y, 0), [T('snap', 'z', -9, .4, .8, 'smooth'), ], show=('snap', .3, .85))
    t.rod((0, y, 20), (0, y, 12), 1.6, 'steel', g='round').rod((0, y, 12), (0, y, 9.6), 1.6, 'red', .4, g='round')
    t.g('sight', (-2.4, y + 1.6, -4), [T('ready', 'c', 88, 1, 0), T('aim', 'x', -.2)])
    t.slab(-4.6, y + 1.3, -5.2, -2.3, y + 3.5, -3, 'graphite', .35, g='sight', axis='z').lamp(-4.2, y + 1.7, -2.98, -2.7, y + 3.1, -2.9, 'aim', 'FFC85A', '3A2E14', g='sight', hide='f')
    return t.at('muzzle', 0, y, -16.6).at('exhaust', 0, y, 10.4)


def nano_bow():
    """Two stacks of carbon that are one spring; the string is light between their tips, and the arrow is grown on it while it is drawn."""
    t = Thing('item_tool_nano_bow', hold(2, .56, .78, (6.4, -3.2, -16, -3, 6, -14), (-26, -10, 0), (0, 0, 0), .0, True,
              [T('draw', 'x', -2.4), T('use', 'x', -.8), T('use', 'c', 10), T('use', 'a', 4), T('kick', 'z', -1.2), T('draw', 'x', .05)],
              [T('use', 'a', -64), T('use', 'b', 6)], frm=(.66, -.95, -.2), other=(.8, -.5, .1), lets_go=True, stance=[T('use', 'b', -52)]), open=.2, mass=.7)
    t.slab(-.75, -2, -.9, .75, 2, .9, 'rubber', .35, axis='y', d=[('ribs', 3)])
    t.slab(-.95, 1.9, -1.4, .95, 3.4, 1, 'carbon', .4, axis='y', lv=5, d=[('hex',)]).slab(-.95, -3.4, -1.4, .95, -1.9, 1, 'carbon', .4, axis='y', lv=5, d=[('hex',)])
    t.lamp(-1, 2.3, -.9, 1, 2.9, -.4, 'energy', '4CE0E8', '0E3236', axis='x').lamp(-1, -2.9, -.9, 1, -2.3, -.4, 'energy', '4CE0E8', '0E3236', axis='x')
    tips = {}
    for s in (1, -1):
        last, y, z, w = 'body', 3.3, -.4, .95
        for i in range(4):
            g = ('up' if s > 0 else 'low') + str(i)
            t.g(g, (0, s * y, z), [T('ready', 'a', s * (26, -6, -14, -16)[i], 0, 1, 'back'), T('draw', 'a', s * (5, 7, 8, 9)[i]), T('kick', 'a', -s * 2.5)], of=last)
            L = (3.6, 3.3, 3, 2.6)[i]
            lo, hi = sorted((s * y, s * (y + L)))
            t.slab(-w, lo, z - .6, w, hi, z + .55, 'carbon', .3, g=g, axis='y', lv=5 + i % 2, d=[('hex',)])
            a, b = sorted((s * (y + .5), s * (y + L - .5)))
            t.lamp(-w * .45, a, z - .78, w * .45, b, z - .55, 'draw', '8AFFF6', '1E7A84', g=g, axis='y', e={'lo': -.6 + .2 * i, 'hi': .4 + .2 * i})
            last, y, w = g, y + L, w - .13
        tips[s] = (last, y)
    for s in (1, -1):
        t.at('tip' + ('u' if s > 0 else 'd'), 0, s * tips[s][1], .5, tips[s][0])
    # the nock follows the hand; the arrow stands on it
    t.g('nock', (0, 0, 3.2), [T('draw', 'z', 6.4)])
    t.at('fore', 0, -.4, 3.9, 'nock').at('nock', 0, 0, 3.2, 'nock')
    t.cord('tipu', 'nock', .09, 'draw', 'E8FFFC', '2E8A90').cord('tipd', 'nock', .09, 'draw', 'E8FFFC', '2E8A90')
    t.g('arrow', (0, 0, 3.2), [], of='nock', show=('draw', .06, 2))
    t.lamp(-.16, -.16, -12.5, .16, .16, 3.2, 'draw', 'E8FFFC', '2E8A90', g='arrow', axis='z').lamp(-.5, -.08, -14.4, .5, .08, -12.4, 'draw', 'FFFFFF', '2E8A90', g='arrow', axis='z', taper=(.1, 1)).lamp(-.08, -.5, -14.4, .08, .5, -12.4, 'draw', 'FFFFFF', '2E8A90', g='arrow', axis='z', taper=(1, .1))
    return t.at('muzzle', 0, 0, -1.4)


def rocket():
    t = Thing('item_rocket', turnkey(), mass=.9)
    t.rod((0, 0, 4), (0, 0, -6), 1.5, 'steel', d=[('seam', .3), ('band', .5, .62, 'sky', 4), ('seam', .8)]).rod((0, 0, -6), (0, 0, -9.4), 1.5, 'red', .25, lv=5).rod((0, 0, 4), (0, 0, 5.2), 1.2, 'graphite', 1.5, d=[('dish',)])
    for i in range(4):
        t.box(-.16, 1.2, 1, .16, 3.1, 4.8, 'graphite', axis='y', rot=(0, 0, 45 + i * 90), about=(0, 0, 0), lv=5, taper=(1, .6), shift=(0, -.8))
    return t


def dynamite(sticky):
    t = Thing('item_sticky_dynamite' if sticky else 'item_dynamite', turnkey(), mass=.5)
    t.rod((0, 0, 4), (0, 0, -5.6), 1.35, 'red', lv=5, d=[('band', .0, .08, 'red', 2), ('band', .9, 1, 'red', 2), ('band', .4, .56, 'paper', 4)])
    if sticky:
        for z, r in ((2.4, 1.6), (-2.2, 1.7), (-4.4, 1.5)):
            t.rod((0, 0, z), (0, 0, z - 1.3), r, 'clear', lv=4, n=6, d=[('fade', 1)])
    t.rod((0, 0, -5.6), (.3, .5, -7.2), .25, 'paper', n=4, lv=4).rod((.3, .5, -7.2), (1.3, .8, -8.4), .25, 'paper', n=4, lv=5)
    return t.lamp(1.1, .6, -8.9, 1.6, 1.1, -8.3, 'time', 'FFD08A', 'C05A2A', e={'e': 'pulse', 'hi': 3})


ALL = [laser_miner, lambda: rifle('item_tool_electric_rifle', 'crimson', 0), lambda: rifle('item_tool_advanced_electric_rifle', 'crimson', 1), lambda: rifle('item_tool_tactical_laser_rifle', 'navy', 2),
       plasma_gun, tachyon, launcher, air_cannon, rocket_launcher, nano_bow, rocket, lambda: dynamite(False), lambda: dynamite(True)]
