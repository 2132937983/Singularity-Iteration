# SPDX-License-Identifier: Apache-2.0
"""What carries an order or a record: transmitters, cards, the black box."""
from holds import card, case, hold, reader, turnkey
from instruments import GREEN, aerial, line, pad, screen
from kit import T, Thing


def freq():
    t = pad(Thing('item_freq', reader(), snap=.5), 5.4, 9, 1.8, 'iron', lv=3)
    screen(t, -1.7, -4.4, 1.7, 2.4, .9)
    for i, w in enumerate((2.6, 1.8, 2.8, 1.4, 2.2, 2.6)):
        line(t, -1.4, -4 + i * 1.05, -1.4 + w, -3.45 + i * 1.05, .9, 'snap', GREEN, '1E6A2C', e={'lo': .05 + i * .1, 'hi': .15 + i * .1})
    return aerial(t, 3, .2, -1.6, 5.6, '5CFF74').slab(2.4, -.5, -1.9, 3.6, .9, .2, 'graphite', .3, axis='z')


def remote():
    """A blasting machine: the bar is pushed down and turns the dynamo."""
    t = Thing('item_remote', hold(2, .6, .7, (5.4, -9.2, -12.5, 14, 24, 0), (-48, -20, 0), (38, 0, 0), .2, True, palm=(0, -3.6, .8), other=(-.75, -.35, -.35), lets_go=True), snap=.45, mass=1.1)
    t.slab(-3.4, -2, -3.4, 3.4, 3.4, 3.4, 'plain', .7, axis='y', lv=3, d=[('rivets', 'lrfb'), ('seam', .7)])
    t.slab(-3.6, -2.4, -3.6, 3.6, -1.6, 3.6, 'graphite', .7, axis='y')
    t.lamp(-1.6, .6, 3.35, -.4, 1.2, 3.5, 'snap', 'FF5A3A', '4A1A12', hide='f').lamp(.2, .6, 3.35, 1.4, 1.2, 3.5, 'ready', '5CFF74', '123A1A', hide='f', e={'lo': .6, 'hi': .9})
    t.g('bar', (0, 3.4, 0), [T('snap', 'y', -2.6, e='bump')])
    t.rod((0, 2, 0), (0, 7, 0), .6, 'steel', n=6, g='bar', lv=6).slab(-3.2, 6.6, -.7, 3.2, 8, .7, 'rubber', .35, g='bar', axis='x', d=[('ribs', 3)])
    return t.at('fore', -2.2, 8.6, 0, 'bar')


def armory_remote():
    t = pad(Thing('item_armory_remote', reader(), snap=.5), 6, 10, 2, 'iron', lv=4)
    screen(t, -1.9, -4.6, 1.9, -.9, 1)
    for x0, z0, x1, z1, c, o in ((-1.2, -4.1, -.1, -3, 'FF5A3A', '4A1610'), (.1, -4.1, 1.2, -3, 'FFC43A', '4A3810'), (-1.2, -2.6, 1.2, -1.5, 'FF5A3A', '4A1610')):
        line(t, x0, z0, x1, z1, 1, 'ready', c, o, e={'lo': .4, 'hi': .8})
    for x, c in ((-1.3, '5AFF7A'), (0, '5AA0FF'), (1.3, 'FF6A5A')):
        t.lamp(x - .4, .95, .1, x + .4, 1.35, .9, 'snap', c, '2A2E32')
    t.slab(-1.6, .9, 1.7, 1.6, 1.4, 2.7, 'yellow', .3, axis='x')
    # the caller opens when the order goes out
    for s in (-1, 1):
        g = 'wing' + ('r' if s > 0 else 'l')
        t.g(g, (s * .5, .3, -6.2), [T('snap', 'b', -s * 48, e='bump')])
        t.box(s * .5 - .45, -.4, -9, s * .5 + .45, .8, -6, 'steel', g=g, axis='z', lv=6, taper=(.6, .6))
    return t.lamp(-.3, -.1, -8.2, .3, .5, -6.3, 'snap', 'FFD27A', '3A3020', e={'lo': .05, 'hi': .2})


def trader():
    t = pad(Thing('item_portable_futures_trader', reader(2), snap=.5), 8.6, 9, 1.8, 'iron', z1=4)
    screen(t, -3.2, -4, 3.2, 1.2, .9)
    for i, (a, b, c) in enumerate(((.2, 1, 'FF5A4A'), (-.8, .4, GREEN), (-1.9, -.2, GREEN), (-1.2, -.4, 'FF5A4A'), (-3, -1, GREEN))):
        line(t, -2.6 + i * 1.15, a - .6, -1.9 + i * 1.15, b - .6, .9, 'ready', c, '181C1E', e={'lo': .2 + i * .14, 'hi': .3 + i * .14})
        line(t, -2.36 + i * 1.15, a - 1.1, -2.14 + i * 1.15, b - .2, .89, 'ready', c, '181C1E', e={'lo': .2 + i * .14, 'hi': .3 + i * .14})
    t.slab(-1.8, .85, 2, 1.8, 1.4, 3.3, 'yellow', .4, axis='x')
    for s in (-1, 1):
        t.slab(s * 4.4 - .5, -1, -2.2, s * 4.4 + .5, 1.1, 2.6, 'rubber', .4, axis='z', d=[('ribs', 3)])
    return t.at('fore', -4.4, -2.4, .2)


def plate(name, m, lv, chip, lines, dots=None):
    """A card: a chip with its contacts, and what is written on it in light."""
    t = Thing(name, card(), snap=.4, mass=.4)
    t.box(-3.4, -.25, -7.4, 3.4, .25, 2.6, m, axis='z', lv=lv)
    t.box(-2.5, .2, -6.4, -.3, .42, -4, chip, axis='z', hide='d', d=[('ribs', 2, 'u')])
    for x0, z0, x1, z1, on, off in lines:
        t.lamp(x0, .22, z0, x1, .34, z1, 'snap', on, off, e={'lo': .1, 'hi': .4}, m='flat', hide='d')
    if dots:
        for i in range(3):
            for j in range(4):
                t.lamp(.5 + i * .9, .22, -6 + j * 1.2, 1 + i * .9, .36, -5.5 + j * 1.2, 'snap', dots[0], dots[1], e={'lo': .05 + (i * 4 + j) * .05, 'hi': .12 + (i * 4 + j) * .05}, m='flat', hide='d')
    return t


def settings_card():
    return plate('item_settings_card', 'dark', 5, 'brass', ((.4, -6.4, 2.6, -6, '6FF0FF', '2E6A78'), (1.2, -5.2, 2.9, -4.8, 'FFFFFF', '7A8A92'), (-2.4, -2.4, .8, -2, '6FF0FF', '2E6A78'), (-.4, -1, 2.6, -.6, 'FFFFFF', '7A8A92'), (-2.4, .6, 1.4, 1, '6FF0FF', '2E6A78')))


def config_card():
    return plate('item_reactor_config_card', 'green', 1, 'brass', ((-2.4, -2, 2.6, -1.7, '8CFF7A', '28583C'),), ('B8FF8A', '2E5A40'))


def id_card():
    t = plate('item_id_card', 'sky', 5, 'brass', ((-2.6, -2.2, 2.6, -1.8, 'FFFFFF', 'D6ECFF'), (-2.6, -1.1, 1, -.7, 'FFFFFF', 'D6ECFF')))
    return t.box(.6, .2, -6.4, 2.7, .36, -3.8, 'paper', axis='z', hide='d', d=[('tag', .5, .25, 2, 2, 'blue', 4), ('tag', .5, .9, 3, 2, 'blue', 3)])


def blackbox():
    t = Thing('item_reactor_blackbox', case(.74), mass=1.3)
    t.slab(-.55, -.55, -2, .55, .55, 2, 'graphite', .3, axis='z')
    for z in (-2, 2):
        t.box(-.4, -1.8, z - .4, .4, .4, z + .4, 'graphite', axis='y')
    t.slab(-2.8, -8.6, -4.4, 2.8, -1.8, 4.4, 'shell', .7, axis='z', lv=4, d=[('rivets', 'lrud')])
    for z in (-4.5, 4.5):
        t.slab(-3, -8.8, z - .5, 3, -1.6, z + .5, 'red', .7, axis='z', lv=4)
    for x in (-2.85, 2.85):
        t.box(x - .08, -7.4, -2, x + .08, -3, 2, 'yellow', axis='y', d=[('tag', .5, .85, 2, 2, 'graphite', 1), ('tag', .1, .1, 2, 2, 'graphite', 1), ('tag', .9, .1, 2, 2, 'graphite', 1)])
    return t.lamp(-.5, -1.85, -3.6, .5, -1.5, -2.8, 'time', 'FF5A3A', '4A1610', e={'e': 'pulse', 'hi': .7})


def intelligence():
    t = pad(Thing('item_intelligence', reader(2), snap=.6), 9.4, 8, 1.6, 'iron', z1=3.8, lv=3)
    screen(t, -3.8, -3.2, 3.8, 2.4, .8)
    for i, z in enumerate((1.4, .9, -.6, -1.9, -2.3, -1.9, -.4, .9, 1.4)):       # a curve, drawn from left to right
        line(t, -3.4 + i * .76, z, -2.7 + i * .76, z + .5, .8, 'snap', 'FF4A3A', '5A1812', e={'lo': i * .08, 'hi': i * .08 + .06})
    for s in (-1, 1):
        t.slab(s * 4.8 - .4, -.9, -2, s * 4.8 + .4, 1, 2.4, 'rubber', .35, axis='z', d=[('ribs', 3)])
    return t.at('fore', -4.8, -2.4, .2)


def modify():
    """The loop that carries pollen from one plant to the other."""
    t = Thing('item_modify', turnkey(), snap=.4, mass=.5)
    t.slab(-.65, -.65, -3, .65, .65, 4, 'steel', .3, axis='z', lv=3, d=[('ribs', 3)]).rod((0, 0, -3), (0, 0, -7.2), .36, 'steel', n=6, lv=5)
    import math
    for i in range(8):
        a, b = i * math.pi / 4, (i + 1) * math.pi / 4
        t.rod((1.9 * math.sin(a), 0, -9.1 + 1.9 * math.cos(a)), (1.9 * math.sin(b), 0, -9.1 + 1.9 * math.cos(b)), .36, 'steel', n=4, lv=5)
    for x, z, c, o in ((-.7, -9.6, 'FF7A6A', 'B03A30'), (.5, -8.6, '8AFF6A', '3A9A2A'), (.2, -10, 'FFB0C0', 'B05A70'), (-.3, -8.4, '8AFF6A', '3A9A2A')):
        t.lamp(x - .28, -.2, z - .28, x + .28, .25, z + .28, 'snap', c, o)
    return t.box(-1.6, -.08, -10.7, 1.6, .08, -7.5, 'clear', axis='z', lv=3, edge=False)


ALL = [freq, remote, armory_remote, trader, settings_card, config_card, id_card, blackbox, intelligence, modify]
