# SPDX-License-Identifier: Apache-2.0
"""The hand tools: cast bronze on ash, forged steel, and what is carried by a handle."""
from holds import blade, case, haft, hold, turnkey
from kit import T, Thing


def shaft(t, z1=-14, r=.72, wrap=True, m='oak'):
    """A haft of wood: a little thicker where the hand is, bound with leather, a cap of metal at the end."""
    t.slab(-r, -r, z1, r, r, 3.4, m, .35, axis='z', d=[('grain', 5)])
    if wrap:
        t.slab(-r - .22, -r - .22, -2.6, r + .22, r + .22, 2.4, 'leather', .4, axis='z', d=[('wrap',)])
    t.slab(-r - .2, -r - .2, 3.3, r + .2, r + .2, 4.3, 'bronze', .4, axis='z')
    return t


def socket(t, z, m='bronze', w=1.35, h=1.5, L=2.6):
    t.slab(-w, -h, z - L / 2, w, h, z + L / 2, m, .4, axis='z', d=[('rivets', 'lr')])
    return t.box(-.5, -.5, z - L / 2 - .5, .5, .5, z - L / 2, 'oak', lv=3)


def bronze_pickaxe():
    t = socket(shaft(Thing('item_tool_bronze_pickaxe', haft())), -13.2)
    for s in (-1, 1):                                    # two horns that bend back to the hand
        y, z, h = 1.4, -13.2, 1.15
        for i, (dy, dz, h1) in enumerate(((2.4, .25, .95), (2.3, .8, .7), (2.1, 1.5, .28))):
            A = [(x * (.85 - i * .1), s * (y + 0), z + e * h) for x, e in ((-1, -1), (1, -1), (1, 1), (-1, 1))]
            B = [(x * (.75 - i * .12), s * (y + dy), z + dz + e * h1) for x, e in ((-1, -1), (1, -1), (1, 1), (-1, 1))]
            if s > 0:
                A, B = A[::-1], B[::-1]
            t.loft(A, B, 'bronze', lv=5 if i < 2 else 7)
            y, z, h = y + dy, z + dz, h1
    return t


def wedge(t, pts0, pts1, x0, x1, m, lv=5, g='body', **kw):
    """A blade that grows thin: the outline pts0 (y, z; half width x0) runs to pts1 (half width x1)."""
    (a, b), (c, d) = pts0, pts1
    A = [(-x0, *a), (x0, *a), (x0, *b), (-x0, *b)]
    B = [(-x1, *c), (x1, *c), (x1, *d), (-x1, *d)]
    import numpy as np
    n = np.cross(np.subtract(A[1], A[0]), np.subtract(A[3], A[0]))
    if np.dot(n, np.subtract(B[0], A[0])) > 0:
        pass
    else:
        A, B = [A[1], A[0], A[3], A[2]], [B[1], B[0], B[3], B[2]]
    return t.loft(A, B, m, g, lv=lv, **kw)


def bronze_axe():
    t = socket(shaft(Thing('item_tool_bronze_axe', haft(fm=()))), -13)
    wedge(t, ((-1.4, -14.1), (-1.4, -11.9)), ((-3.4, -15), (-3.4, -10.8)), .8, .55, 'bronze')
    wedge(t, ((-3.4, -15), (-3.4, -10.8)), ((-5.4, -16.2), (-5.4, -9.4)), .55, .1, 'bronze', lv=7)
    return t.box(-.9, 1.4, -14, .9, 2.6, -12, 'bronze', axis='y', lv=4)


def bronze_shovel():
    t = shaft(Thing('item_tool_bronze_shovel', haft()), -12)
    t.slab(-1, -1, -13.4, 1, 1, -10.8, 'bronze', .4, axis='z', d=[('rivets', 'lr')])
    # the blade lies across the swing and is a little hollow
    for x0, x1, a in ((-2.6, -.9, 14), (-.95, .95, 0), (.9, 2.6, -14)):
        t.box(x0, -.32, -18, x1, .32, -13, 'bronze', axis='z', rot=(0, 0, a), about=((x0 + x1) / 2, 0, -15))
    return wedge(t, ((-.32, -18), (.32, -18)), ((-.1, -20.4), (.1, -20.4)), 2.4, 1.1, 'bronze', lv=7)


def bronze_hoe():
    t = socket(shaft(Thing('item_tool_bronze_hoe', haft())), -13.2, L=2.2)
    t.box(-.7, -3, -14, .7, -1.3, -12.6, 'bronze', axis='y')
    return wedge(t, ((-3, -14), (-3, -12.6)), ((-5.6, -11.9), (-5.6, -11.5)), 2.3, 2.5, 'bronze', lv=6)


def bronze_sword():
    t = Thing('item_tool_bronze_sword', blade(), blow=.42)
    t.slab(-.75, -.9, -2.2, .75, .9, 2.6, 'leather', .35, axis='z', d=[('wrap',)])
    t.slab(-1.05, -1.3, 2.5, 1.05, 1.3, 4.2, 'bronze', .5, axis='z', lv=4)
    t.slab(-.95, -3.6, -3.6, .95, 3.6, -2.2, 'bronze', .5, axis='y', lv=4, d=[('seam', .5)])
    for a, b, w0, w1 in ((-3.5, -8, 1.45, 1.3), (-8, -14, 1.3, 1.45), (-14, -18.5, 1.45, .9), (-18.5, -20.8, .9, .05)):   # a leaf blade with a rib
        for s in (-1, 1):
            wedge(t, ((0, a), (s * w0, a)), ((0, b), (s * w1, b)), .42, .34, 'bronze', lv=6 if s > 0 else 5, edge=False)
    return t.box(-.52, -.4, -17.5, .52, .4, -3.5, 'bronze', lv=4, taper=(.8, .6))


def hammer():
    t = shaft(Thing('item_tool_hammer', haft(fm=()), mass=1.4), -12.5)
    t.slab(-1.9, -3.8, -14.9, 1.9, 3.8, -11.3, 'steel', .6, axis='y', lv=5, d=[('band', .42, .58, 'steel', 3)])
    t.slab(-2.05, 3.4, -15.05, 2.05, 4.6, -11.15, 'steel', .7, axis='y', lv=7).slab(-2.05, -4.6, -15.05, 2.05, -3.4, -11.15, 'steel', .7, axis='y', lv=7)
    return t.box(-.6, -.6, -15.5, .6, .6, -14.8, 'oak', lv=3)


def cutter():
    t = Thing('item_tool_cutter', turnkey(), snap=.3, mass=.8)
    for s, g in ((1, 'upper'), (-1, 'lower')):           # two levers on one bolt; the stroke shuts them
        t.g(g, (0, 0, -6.6), [T('ready', 'a', -9 * s), T('snap', 'a', 9 * s, e='bump')])
        t.slab(-.75, s * 1.1 - .85, -4.6, .75, s * 1.1 + .85, 4.6, 'rubber', .35, g=g, axis='z', d=[('ribs', 3)])
        t.box(-.55, min(0, s * 1.5), -7.6, .55, max(0, s * 1.5), -4.4, 'steel', g=g, axis='z')
        t.box(-.5, min(0, -s * 1.9), -10.4, .5, max(0, -s * 1.9), -7.2, 'steel', g=g, axis='z', lv=6, taper=(.7, .55), shift=(0, s * .35), d=[('edge', .3, 1, 'd' if s < 0 else 'u')])
    return t.rod((-.95, 0, -6.6), (.95, 0, -6.6), .85, 'graphite', n=6, d=[('dish', 'steel')])


def wrench():
    t = Thing('item_tool_wrench', turnkey(), snap=.35, mass=.9)
    t.slab(-.7, -1.15, -9.4, .7, 1.15, 4.4, 'bronze', .3, axis='z', d=[('panel', .12, .88, 1, 'lr')])
    t.rod((-.72, 0, 4.2), (.72, 0, 4.2), 1.5, 'bronze', d=[('dish',)])
    t.slab(-.95, -2.5, -11.4, .95, 2.5, -9.2, 'bronze', .5, axis='y', lv=4)
    t.box(-.95, 1.1, -14.6, .95, 2.7, -11.2, 'bronze', axis='z', lv=6, taper=(1, .7), shift=(0, .2), d=[('ribs', 3, 'd')])
    t.g('jaw', (0, 0, 0), [T('snap', 'y', .7, e='bump')])      # the loose jaw runs on its screw
    t.box(-.95, -2.7, -14.6, .95, -1.1, -11.2, 'bronze', g='jaw', axis='z', lv=5, taper=(1, .7), shift=(0, -.2), d=[('ribs', 3, 'u')])
    t.g('screw', (0, -1.2, -8.3), [T('snap', 'c', 360, e='smooth')])
    return t.rod((0, -1.2, -9.3), (0, -1.2, -7.3), .95, 'steel', g='screw', d=[('flutes',)])


def treetap():
    t = Thing('item_tool_wooden_treetap', turnkey(), snap=.45, mass=.6)
    t.rod((0, 0, 3.4), (0, 0, -7), 1.25, 'oak', 1.1, d=[('grain', 4), ('band', .62, .7, 'bronze', 4)])
    t.rod((0, 0, -7), (0, 0, -11), .95, 'oak', .5, d=[('grain', 6)], lv=4)
    t.rod((0, -.9, -4.6), (0, -3.4, -5.6), .8, 'oak', .62, n=6, d=[('grain', 7)])
    t.g('tap', (0, 1.1, -3), [T('snap', 'b', 90, e='bump')])
    t.rod((0, 1, -3), (0, 2.8, -3), .6, 'oak', n=6, g='tap', lv=4)
    return t.slab(-2.4, 2.6, -3.7, 2.4, 3.6, -2.3, 'oak', .35, g='tap', axis='x', lv=6, d=[('grain', 9)])


def trowel():
    t = Thing('item_weeding_trowel', turnkey(), snap=.4, mass=.6)
    t.slab(-.85, -.85, -2.6, .85, .85, 4, 'rubber', .4, axis='z', d=[('ribs', 3)])
    t.slab(-1, -1, -3.4, 1, 1, -2.5, 'steel', .4, axis='z')
    t.rod((0, 0, -3.4), (0, -.7, -9), .5, 'steel', n=6).slab(-1.7, -1.1, -10.4, 1.7, -.3, -8.8, 'steel', .3, axis='x', lv=4)
    for x in (-1, 1):
        t.box(x * 1.25 - .42, -1.05, -15.2, x * 1.25 + .42, -.35, -10.2, 'steel', axis='z', lv=6, taper=(.3, .5), shift=(-x * .25, -.5))
    return t


def painter():
    t = Thing('item_painter', hold(1, .62, .8, (8.2, -7.4, -10.5, 40, 4, 0), None, (52, 0, 0), fm=[T('snap', 'y', 2.4, e='bump'), T('snap', 'z', -2.6, e='bump'), T('snap', 'a', 14, e='bump')]), snap=.4, mass=.6)
    t.slab(-.85, -.85, -2.4, .85, .85, 4, 'rubber', .4, axis='z', d=[('ribs', 3)])
    t.rod((0, 0, -2.4), (0, 0, -6.2), .42, 'steel', n=6).rod((0, 0, -6.1), (3.9, 0, -7.4), .4, 'steel', n=6).rod((3.9, 0, -7.2), (3.9, 0, -10.6), .4, 'steel', n=6).rod((4.2, 0, -10.6), (2.9, 0, -10.6), .4, 'steel', n=6)
    t.g('roller', (0, 0, -10.6), [T('snap', 'a', -540, e='smooth')])
    t.rod((-3.5, 0, -10.6), (3.1, 0, -10.6), 1.75, 'paper', g='roller', lv=5, d=[('ribs', 3)])
    t.rod((-3.7, 0, -10.6), (3.3, 0, -10.6), .9, 'graphite', n=6, g='roller', hide='udfb')
    t.groups['roller']['dyed'] = True
    return t


def sprayer():
    t = Thing('item_cf_sprayer', hold(2, .6, .78, (7.4, -6.4, -9.5, 0, 5, 0), (-54, -28, 0), (22, 24, 0), .5, True,
              [T('use', 'z', .8), T('use', 'x', -.5), T('time', 'y', .08, e='sine', w='use')], [T('use', 'a', -39)], [T('use', 'b', -53), T('use', 'a', -22)], stance=[T('ready', 'b', 24), T('use', 'b', 10)]), mass=.9, turns=2)
    t.box(-.95, -4.2, -1.1, .95, .6, 1.1, 'rubber', rot=(-14, 0, 0), about=(0, 0, 0), axis='y', d=[('ribs', 3, 'fb')])
    t.g('trigger', (0, .2, -1.5), [T('use', 'a', -20)])
    t.box(-.4, -1.9, -1.8, .4, .2, -1.2, 'steel', g='trigger', axis='y')
    t.slab(-1.3, .4, -8.6, 1.3, 3, 3.4, 'steel', .6, axis='z', lv=6, d=[('seam', .3), ('rivets', 'lr')])
    t.rod((0, 1.7, -8.6), (0, 1.7, -12.8), .8, 'steel', lv=6, d=[('seam', .5)]).rod((0, 1.7, -12.8), (0, 1.7, -14.4), .9, 'graphite', 1.7, d=[('dish',)])
    # the can of foam under the barrel, its gauge and the valve that opens
    t.rod((0, .6, -6.2), (0, -6.2, -6.2), 2.1, 'iron', d=[('seam', .14), ('seam', .8)]).rod((0, -6.2, -6.2), (0, -7, -6.2), 1.7, 'graphite', 1.3).at('fore', 0, -2.6, -6.2)
    t.g('valve', (0, 3.2, -6.2), [T('use', 'b', 90)])
    t.rod((0, 3, -6.2), (0, 3.9, -6.2), .4, 'steel', n=6, g='valve').slab(-1.5, 3.7, -6.7, 1.5, 4.3, -5.7, 'red', .2, g='valve', axis='x')
    t.lamp(-.8, 1.1, 3.35, .8, 2.3, 3.5, 'energy', 'E6F2F6', '2A3236', hide='f')
    return t.at('muzzle', 0, 1.7, -14.4)


def toolbox(big):
    w, h, d = (5.4, 7, 7.6) if big else (4.4, 5.4, 6.4)
    t = Thing('item_toolbox_x' if big else 'item_toolbox', case(), open=.3, mass=1.3)
    # it hangs from its handle: the long side along the way it is carried
    t.slab(-.6, -.6, -2.6, .6, .6, 2.6, 'rubber', .3, axis='z', d=[('ribs', 3)])
    for z in (-3, 3):
        t.box(-.4, -2, z - .4, .4, .5, z + .4, 'iron', axis='y')
    t.slab(-w / 2, -2 - h, -d, w / 2, -2 - h * .36, d, 'shell', .5, axis='z', d=[('rivets', 'lr'), ('panel', .1, .9, 2, 'lr')])
    for s in (-1, 1):                                    # two halves of the lid, each on its edge
        g = 'near' if s > 0 else 'far'
        t.g(g, (s * w / 2, -2 - h * .36, 0), [T('open', 'c', -s * 105, e='smooth')])
        t.slab(min(0, s * w / 2), -2 - h * .36, -d, max(0, s * w / 2), -2, d, 'shell', .2, g=g, axis='z', lv=6, d=[('rivets', 'u')])
        t.box(s * w / 2 - .15, -2 - h * .36 - .9, -1, s * w / 2 + .2, -2 - h * .3, 1, 'iron', g=g, axis='y')
    for z in (-d, d):
        t.slab(-w / 2 - .2, -2.2 - h, z - .5, w / 2 + .2, -1.8 - h * .36, z + .5, 'graphite' if big else 'iron', .5, axis='z')
    return t.box(-w / 2 + .4, -2.05 - h * .36, -d + .8, w / 2 - .4, -1.95 - h * .36, d - .8, 'graphite', lv=1, edge=False)


def containment():
    t = Thing('item_contain_ment_box', case(), open=.45, mass=1.6)
    t.slab(-.6, -.6, -2.4, .6, .6, 2.4, 'rubber', .3, axis='z', d=[('ribs', 3)])
    t.slab(-3.4, -8.4, -5, 3.4, -3.6, 5, 'steel', .8, axis='z', lv=5, d=[('rivets', 'lr')])
    t.g('lid', (3, -3.6, 0), [T('open', 'y', 1, 0, .3, 'smooth'), T('open', 'c', -70, .3, 1, 'smooth')])   # lead: it is lifted, then it turns
    for z in (-2.8, 2.8):
        t.box(-.4, -2, z - .4, .4, .5, z + .4, 'steel', axis='y')
    t.slab(-3.6, -3.6, -5.2, 3.6, -1.9, 5.2, 'titanium', .8, g='lid', axis='z', lv=5, d=[('rivets', 'u')])
    for x in (-3.42, 3.42):                              # the sign: three blades on yellow
        t.box(x - .08, -7.8, -2, x + .08, -4.2, 2, 'yellow', axis='y', d=[('tag', .5, .12, 2, 2, 'graphite', 1), ('tag', .1, .85, 2, 2, 'graphite', 1), ('tag', .9, .85, 2, 2, 'graphite', 1), ('tag', .5, .5, 1, 1, 'graphite', 1)])
    t.box(-2.8, -3.75, -4.4, 2.8, -3.55, 4.4, 'graphite', lv=0, edge=False)
    return t.lamp(-2, -3.56, -3.6, 2, -3.5, 3.6, 'open', '9CFF6A', '0E1A0A', m='flat', hide='d')


ALL = [bronze_pickaxe, bronze_axe, bronze_shovel, bronze_hoe, bronze_sword, hammer, cutter, wrench, treetap, trowel, painter, sprayer, lambda: toolbox(False), lambda: toolbox(True), containment]
