# SPDX-License-Identifier: Apache-2.0
"""Blades and the shield. Nano: a blade that is packed in the hilt and pushed out plate by plate. Quantum: one blade in several places, held on one line."""
from holds import blade, hold
from kit import T, Thing



def nanosaber():
    t = Thing('item_tool_nanosaber', blade(), blow=.42, open=.42, snap=.3, mass=.8)
    t.slab(-.8, -1, -2.6, .8, 1, 4, 'rubber', .35, axis='z', d=[('ribs', 3)])
    t.slab(-1, -1.3, 3.8, 1, 1.3, 5.2, 'carbon', .4, axis='z', lv=5)
    t.slab(-1.15, -1.9, -5.4, 1.15, 1.9, -2.5, 'carbon', .5, axis='z', lv=5, d=[('hex',), ('seam', .5)])
    for x in (-1.16, 1.16):
        t.lamp(x - .05, -.4, -4.8, x + .05, .4, -3, 'open', '5CFF7A', '12381C', axis='z')
    for s in (-1, 1):                                    # the mouth opens first
        g = 'lip' + ('a' if s > 0 else 'b')
        t.g(g, (0, s * 1.5, -5.2), [T('open', 'a', s * 20, 0, .25, 'smooth')])
        t.slab(-.95, min(s * .9, s * 2.3), -7, .95, max(s * .9, s * 2.3), -5, 'carbon', .3, g=g, axis='z', lv=6, taper=(.8, .7))
    # five plates lie in each other; each one is pushed out by the one behind it and carries its piece of the edge
    last, n, L = 'body', 5, 3.5
    for i in range(n):
        g = f'plate{i}'
        lo, hi = .12 + i * .13, .12 + i * .13 + .3
        t.g(g, (0, 0, -5.4), [T('open', 'z', -L if i else -L + .4, lo, hi, 'out')], of=last, show=('open', .1, 2))
        w = 1.5 - i * .14
        t.box(-.34 + i * .02, -w, -5.6, .34 - i * .02, w, -5.6 + L, 'carbon', g=g, axis='z', lv=6 - i % 2, edge=False, d=[('hex', 'lr')], taper=(.85 if i == n - 1 else 1, .35 if i == n - 1 else .94))
        t.lamp(-.37 + i * .02, -w - .2, -5.6, .37 - i * .02, -w + .3, -5.6 + L, 'open', '8CFFA4', '1E6A30', g=g, axis='z', e={'lo': hi, 'hi': hi + .14}, shift=(0, (.9 if i == n - 1 else .09)), m='flat')
        last = g
    return t.at('blade0', 0, 0, -6).at('blade1', 0, 0, -22.5)


def quantum_sword():
    t = Thing('item_tool_quantum_sword', blade(), blow=.42, open=.35, snap=.32, mass=.9)
    t.slab(-.8, -1, -2.4, .8, 1, 4, 'dark', .35, axis='z', lv=4, d=[('ribs', 3)])
    t.slab(-1, -1.35, 3.8, 1, 1.35, 5.2, 'white', .45, axis='z')
    t.slab(-1.2, -2.2, -4.6, 1.2, 2.2, -2.3, 'white', .6, axis='z', d=[('seam', .5)])
    t.lamp(-1.25, -.5, -4, 1.25, .5, -2.9, 'open', 'FF6A5A', '7AC8FF', axis='x')
    for s in (-1, 1):
        t.slab(-.7, min(s * 1.9, s * 3.6), -5.6, .7, max(s * 1.9, s * 3.6), -3.2, 'white', .35, axis='y', lv=6)
    # the line on which the blade is held, and the two halves that leave it when it runs free
    t.lamp(-.13, -.26, -23, .13, .26, -4.4, 'open', 'FFD8D0', 'D6F0FF', axis='z', m='flat', taper=(1, .3))
    for s in (-1, 1):
        last = 'body'
        for i in range(3):                               # three places of one half: a stroke leaves them behind by a hair, then they agree again
            g = ('fore' if s < 0 else 'back') + str(i)
            t.g(g, (0, 0, -5), [T('open', 'y', s * (.55 - i * .1), 0, 1, 'smooth'), T('open', 'z', -.35 * i, 0, 1, 'smooth'), T('snap', 'y', s * (.35 + .3 * i), e='bump'), T('snap', 'x', (-.2, .15, -.3)[i], e='bump')])
            z0, z1 = -5 - i * 6.1, -5 - (i + 1) * 6.1 + .25
            w0, w1 = 1.75 - i * .22, 1.75 - (i + 1) * .22
            tip = i == 2
            a, b = sorted((s * .3, s * w0))
            t.box(-.36, a, z1, .36, b, z0, 'white', g=g, axis='z', lv=6, edge=False, taper=(.8, .25 if tip else w1 / w0), shift=(0, -s * (.5 if tip else .06)), d=[('seam', .1, 'lr')])
            a, b = sorted((s * w0, s * (w0 + .42)))
            t.lamp(-.13, a, z1, .13, b, z0, 'open', 'FF6A5A', '7AD0FF', g=g, axis='z', m='flat', taper=(.7, .5), shift=(0, -s * (1.05 if tip else .2)))
    return t.at('blade0', 0, 0, -5).at('blade1', 0, 0, -23)


def steel_shield():
    """A door for one: it is carried folded; raised, its wings swing out and lock, and the window is before the eyes; what it stops drives it back."""
    t = Thing('item_tool_steel_shield', hold(1, .7, .92, (9.6, -9.5, -11, 4, -22, 0), None, (-90, 180, 0, 0, 0, -1), fm=[T('use', 'x', -4.6, e='smooth'), T('use', 'y', 4.2, e='smooth'), T('use', 'b', 20, e='smooth'), T('snap', 'z', 1.8, e='bump'), T('kick', 'z', 2.6), T('kick', 'a', 7), T('kick', 'c', -2)],
              am=[T('use', 'a', -70), T('use', 'b', -36), T('kick', 'a', 13), T('kick', 'b', -6)], wm=[T('use', 'a', 90), T('use', 'b', -216), T('use', 'a', 20)]), open=.22, snap=.35, mass=1.8)
    t.slab(-.8, -2.4, -.8, .8, 2.4, .8, 'rubber', .35, axis='y', d=[('ribs', 3)])
    for y in (-2.9, 2.4):
        t.box(-.6, y, -2.6, .6, y + .6, .8, 'steel', axis='z')
    t.box(-4.4, -9, -3.3, 4.4, 7.6, -2.5, 'iron', axis='y', lv=5, d=[('seam', .12), ('seam', .62), ('rivets', 'fb')])
    t.box(-3.2, 3.3, -3.42, 3.2, 6.3, -2.38, 'graphite', axis='x', lv=2).box(-2.7, 3.8, -3.5, 2.7, 5.8, -2.3, 'sky', axis='x', lv=7, d=[('tag', .2, .3, 3, 1, 'sky', 8)])
    t.slab(-4.7, -9.6, -3.5, 4.7, -8.6, -2.3, 'graphite', .3, axis='x').slab(-4.7, 7.2, -3.5, 4.7, 8.2, -2.3, 'graphite', .3, axis='x')
    t.box(-3.4, -1.6, -3.6, 3.4, .2, -3.2, 'yellow', axis='x', d=[('stripes', 0, 1)], hide='b')
    for s in (-1, 1):
        g = 'wing' + ('r' if s > 0 else 'l')
        t.g(g, (s * 4.4, 0, -2.5), [T('ready', 'b', -s * 172), T('use', 'b', s * 148, 0, 1, 'smooth')])
        a, b = sorted((s * 4.4, s * 7.6))
        t.box(a, -8.4, -3.2, b, 7, -2.6, 'iron', g=g, axis='y', lv=6, d=[('seam', .3), ('seam', .7), ('rivets', 'fb')])
        t.rod((s * 4.4, -7.4, -2.5), (s * 4.4, 6, -2.5), .45, 'graphite', n=6)
    return t


ALL = [nanosaber, quantum_sword, steel_shield]
