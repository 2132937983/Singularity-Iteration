"""
What is plugged into the socket of a helmet or a chestplate, as it stands on the new suits. Each is a file of its own: the suits stay as they are.
Solar arrays: shut they are one more plate of the helmet; in the sun a mast rises, the panel leans back and its shutters open. One panel; with two shutters; with four, mirrors, and the
receiver over the brow that the mirrors look at. The two cores of a chestplate only ever stand on the eclipse (they are what makes it one), in the hollow of its ring.
"""
from hard import *
from block import cube

def cells(w, h=7):
    """Three pixels of silicon, one of the gap between: a gloss runs over each cell."""
    gap = {8: (3, 4), 4: (3,), 3: ()}[w]
    return [''.join('0' if r == 3 or c in gap else '345'[(c + r) % 4 == 1] if (c + r) % 4 != 2 else '4' for c in range(w)) for r in range(h)]


def solar(suit, tier):
    F, P, L = {'nano': ('titan', 'graphite', 'green'), 'quantum': ('cool', 'silver', 'cyan'), 'eclipse': ('gold', 'midnight', 'corona')}[suit]
    a = Asset('core_%s_solar_%d' % (suit, tier), 1, '太阳能阵列')
    up = {'nano': 5.5, 'quantum': 7, 'eclipse': 3.5}[suit]
    m = a.part('mast', 'head', level=1, pivot=(0, 30, -6))
    if suit == 'eclipse':                                                          # between its two horns there is room for a tray
        m.add(cube(-2.5, 30.5, -2.5, -1.5, 34, -1.5, F, base=2), cube(1.5, 30.5, -2.5, 2.5, 34, -1.5, F, base=2))
        at, lean = lambda b: move(rot(b, 'x', 90, (0, 32, -6.5)), 0, 2.5, 10), -22.5
    else:
        m.add(cube(-2.5, 25, -6.5, -1.5, 32.5, -5.75, F, base=2), cube(1.5, 25, -6.5, 2.5, 32.5, -5.75, F, base=2))
        at, lean = lambda b: b, 67.5
    m.drive('OPEN', 'move', (0, 1, 0), up, 0, .5)
    hinge = (0, 32.5, -6.75) if suit != 'eclipse' else (0, 34.25, -2)
    p = a.part('panel', 'head', 'mast', level=2, pivot=hinge)
    c = 0 if suit == 'eclipse' else 1                                              # the crest of the other two comes through between the halves
    if c:
        half = cube(1, 25.5, -7.25, 4, 32.5, -6.5, 'cell', back=cells(3))
        p.add(half, flip(half))
    else:
        p.add(at(cube(-4, 25.5, -7.25, 4, 32.5, -6.5, 'cell', back=cells(8))))
    p.drive('OPEN', 'turn', (1, 0, 0), lean, .3, .65)
    for s in (1, -1) if tier > 1 else ():
        n = 'lr'[s < 0]
        line = lambda x, z: at([Face(np.array([(s * x, 25.5, z), (s * x, 32.5, z), (s * x, 32.5, z + .01)], float), P)])[0].v[:2]
        e = line(4, -7.25)
        ax = tuple(np.round((e[1] - e[0]) / 7, 3))
        b = cube(min(s * c, s * 4), 25.5, -7.75, max(s * c, s * 4), 32.5, -7.25, P, base=3)
        b[0].mat, b[0].art = 'cell', [q if s < 0 else q[::-1] for q in cells(4 - c)]
        w = a.part('leaf_' + n, 'head', 'panel', level=2, pivot=tuple(e[0]))
        w.add(at(b))
        w.drive('OPEN', 'turn', ax, -180 * s, .55, .85)
        if tier > 2:                                                               # mirrors: they stand up at the sides and send their light to the cells
            m = a.part('mirror_' + n, 'head', 'leaf_' + n, level=2, pivot=tuple(line(c, -7.75)[0]))
            m.add(at(cube(min(s * c, s * 4), 25.5, -8.25, max(s * c, s * 4), 32.5, -7.75, P, base=3)))
            m.faces[1].mat = 'bright'
            m.drive('OPEN', 'turn', ax, 225 * s, .75, 1)
    return a


def eclipse_graviton():
    """A weight that hangs in the middle of the ring: nothing but light holds it, and nothing moves it."""
    a = Asset('core_eclipse_graviton', 1, '重力子壁垒')
    h = a.part('bed', 'chest', level=1, pivot=(0, 20, -5))
    for s in (1, -1):
        h.add(cube(min(s * 2, s * 3), 17, -6.5, max(s * 2, s * 3), 23, -5, 'midnight', base=3))
    w = a.part('weight', 'chest', 'bed', level=2, pivot=(0, 20, -8))
    w.add(rot(cube(-2, 18, -10, 2, 22, -6.5, 'void', plain=True), 'z', 45, (0, 20, -8)))
    for s in (1, -1):
        h.add(cube(min(s * 3, s * 4.75), 19.5, -8, max(s * 3, s * 4.75), 20.5, -7, 'corona'))
    return a.socket('gyro', 'weight', (0, 20, -8))


def eclipse_propulsion():
    """A reactor, and two thrusters on it that look down and back."""
    a = Asset('core_eclipse_propulsion', 1, '高级推进')
    r = a.part('reactor', 'chest', level=1, pivot=(0, 20, -5))
    r.add(cube(-1.25, 17, -7, 1.25, 23.5, -4.5, 'midnight', base=3), cube(-.5, 17.5, -7.25, .5, 23, -7, 'corona'))
    t = a.part('thruster_l', 'chest', 'reactor', level=2, pivot=(2.5, 22, -6))
    t.add(cube(1.5, 18, -8, 4, 23.5, -5, 'midnight', base=3), cube(1.25, 16, -8.5, 4.25, 18, -4.75, 'gold', base=2), cube(1.75, 15.75, -8, 3.75, 16, -5.25, 'corona'))
    t.drive('FLIGHT', 'turn', (1, 0, 0), 22.5)
    return a.mirror().jets(jet=('thruster', (2.75, 15.75, -6.6)))


def make(v='a'):
    return [solar('nano', 1), solar('nano', 2)] + [solar(s, k) for s in ('quantum', 'eclipse') for k in (1, 2, 3)] + [eclipse_graviton(), eclipse_propulsion()]
