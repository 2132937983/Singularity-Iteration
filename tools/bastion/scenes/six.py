"""
PROJECT BASTION, study 1: six ways to build a place for suits. They differ in how the room is laid out, in what carries a suit and in what one
does there; not in paint. Every building has walls of the plain game; everything else is a module of tools/bastion/modules.py.

python3 tools/bastion/scenes/six.py [a b c d e f] [--film]
"""
import math, os, sys
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..'))
from show import *

KINDS = ['quantum', 'nano', 'eclipse', 'quantum', 'nano', 'eclipse', 'quantum', 'nano']
W, H = 1280, 720
CUT = dict(top='22272d', low='3a424b')
sin, cos = lambda d: math.sin(math.radians(d)), lambda d: math.cos(math.radians(d))


def suit(put, kind, at, yaw=0, person=False, small=1.0, **k):
    if person: put('player', at, yaw, size=S, free=1, **({'body': k['body']} if 'body' in k else {}))
    put('suit_' + kind, at, yaw, size=S * small, free=1, **k)


def tool(put, m, x, y, z, yaw, size=.72, lie=False):
    """Upright in a rack, or on its side in two forks."""
    put(m, (x, y, z), 0, turn=([0, yaw + 90, 0] if lie else [-90, yaw + 90, 0]), size=size, free=1)


def racks(s, x, z, yaw, tools, y=0):
    """Racks side by side along a wall, each with a tool that is really in it."""
    r = (cos(yaw), -sin(yaw))
    f = (sin(yaw), cos(yaw))
    for i, m in enumerate(tools):
        p = (x + r[0] * i, z + r[1] * i)
        s.thing('rack', (p[0], y, p[1]), yaw)
        if m: tool(s.thing, m, p[0] + f[0] * .0, y + (4 + 13 * .72) / 16, p[1] + f[1] * .0, yaw)


def a():
    """抽屉墙"""
    s = Live([-4, -2, -5], [14, 7, 12], W, H, day=.0); s.title = '一　抽屉墙'
    s.room(0, 0, 0, 9, 4, 9, 'stone_bricks', 'dark_oak_planks', 'spruce_planks')
    s.fill(1, 0, -2, 7, 3, 0)
    for z in (3.6, 6.6): s.thing('lampbar4', (4, 3, z))
    for x in (2, 4, 6): s.thing('lampbar', (x, 3.05, .3))
    for z in (2, 3, 4, 5): s.put('drawer', 8, 0, z, -90)
    racks(s, 8.5, 2.5, -90, ['drill', 'wrench', 'chainsaw', 'scanner'], 1)
    for i, m in enumerate(('quantum_saber', 'electric_rifle')):
        s.thing('cradle', (.5, 1 + 1.25 * i, 4.5), 90)
        s.thing(m, (.5, 1.52 + 1.25 * i, 4.5), 0, turn=[90, 0, 0] if m.endswith('saber') else [0, 180, 0], size=.85, free=1)
    s.put('table', 4, 0, 6) if False else None

    def live(t, put):
        out = [0, back(t, .3, 1.6, 9, 10) * 26, 0, 0, back(t, 3.6, 4.9, 9, 10) * 26, 0]
        for i in range(6):
            put('sled', (1.5 + i, 0, -.5), 0, {'sled': [0, 0, out[i]]})
            if out[i] > .1: suit(put, KINDS[i], (1.5 + i, 2 / 16, -.5 - 9 / 16 + out[i] / 16), 90)
        f = (3.95, 4, 1.9)
        w = back(t, 1.3, 2.3, 2.9, 3.9)
        v = back(t, 4.6, 5.6, 6.6, 7.6)
        up = sin(t * 150) * .28
        to = (2.9, 1.5 + up, .55) if t < 4 else (5.1, 1.5 + up, .55)
        aim = (-1, -.25, -.1) if t < 4 else (1, -.25, -.1)
        p = reach(f, 0, to, aim, 1.5, hang=True)
        q = easy(p, REST, 1 - max(w, v))
        put('arm', f, 0, q, turn=[0, 0, 180])
    s.live = live
    s.eye = lambda t: ([6.9 - t * .1, 1.75, 6.6 - t * .12], [3.4, 1.45, 0], 68)
    s.still('a1', 2.6, label='一　抽屉墙：六套甲收进一面墙，要哪套抽哪套')
    s.still('a2', 5.4, ([12.5, 10.5, 13.5], [4.3, .9, 1.2], 40), '一　抽屉墙：剖开看', [[1, 4.0, 1], [2, 8.9, 1], [0, 8.99, 1]], **CUT)
    return s, 7


def b():
    """船坞"""
    s = Live([-12, -2, -4], [13, 14, 34], W, H); s.title = '二　船坞'
    s.room(-8, 0, 0, 9, 12, 27, 'deepslate_bricks', 'polished_deepslate', 'deepslate_tiles')
    s.fill(-3, 0, 27, 4, 5, 34); s.fill(-4, 0, 28, 5, 11, 34); s.fill(-12, -1, 28, 13, 0, 34, 'grass_block_top')
    for z in (1.0, 7.5, 14, 20.5, 26):
        for x, yaw in ((-6.5, 0), (7.5, 180)):
            s.thing('pylon', (x, 0, z), yaw); s.thing('shaft', (x, 6, z), yaw); s.thing('haunch', (x, 11, z), yaw)
        s.thing('rafter', (.5, 11, z), 0)
    for x in (-5.1, 6.1):
        for z in (4.2, 12.2, 20.2): s.thing('rafter', (x, 6.5, z), 90)
    k = 0
    for z in (4.25, 10.75, 17.25, 23.25):
        for x, yaw in ((-7, 90), (8, -90)):
            s.thing('dock', (x, 0, z), yaw)
            d = 1 if yaw == 90 else -1
            if not (z == 10.75 and yaw == -90): s.suit(KINDS[k % 8], (x + d * .42, 5 / 16, z), yaw)
            k += 1
    for z in (3, 9, 15, 21):
        for x in (-4, -1.2, 2.2, 5): s.thing('lampbar4', (x, 10.2, z + 1.2), 90)
    for z in (4.2, 12.2, 20.2):
        for x in (-4.9, 5.9): s.light(x, 5.5, z, 14)
    s.thing('gate', (.5, 0, 27.6), 180, {'leaf%d' % i: [0, 56, 0] for i in range(5)})

    def live(t, put):
        z = track(t, (0, 21.0), (4.2, 10.75), (7, 10.75), (9, 16))
        x = track(t, (0, 0), (2.4, 0), (4.6, 92), (5.8, 92), (7.6, 30))
        down = back(t, 4.3, 5.8, 6.4, 7.6)
        off = t > 6.3
        c = {'trolley': [x, 0, 0], 'mast2': [0, 14 * (1 - down), 0], 'mast3': [0, 18 * (1 - down) - 8 * down, 0]}
        put('gantry', (.5, 7.55, z), 0, c)
        y = 7.55 + (-50 + c['mast2'][1] + c['mast3'][1]) / 16 - 7 / 16 - 24 * S / 16
        p = (.5 + x / 16, max(y, 5 / 16), z + .05)
        yaw = -90 * go(t, 2.4, 4.2)
        if off: p, yaw = (8 - .42, 5 / 16, 10.75), -90
        suit(put, 'eclipse', p, yaw)
        for x0, z0, a, to, aim, ph in ((-4.3, 9.4, -90, (-5.95, 1.75, 10.35), (-1, -.15, .4), 0), (-4.3, 12.2, -90, (-5.95, 1.2, 11.15), (-1, -.1, -.4), 60), (5.3, 9.3, 90, (6.9, 1.7, 10.35), (1, -.1, .4), 30), (5.3, 12.3, 90, (6.9, 1.3, 11.15), (1, -.1, -.4), 100)):
            u = 1 if x0 < 0 else go(t, 6.6, 7.8)
            p = reach((x0, 0, z0), a, (to[0], to[1] + .22 * sin(t * 110 + ph), to[2]), aim, 1.5)
            put('arm', (x0, 0, z0), a, easy(p, REST, 1 - u))
    s.live = live
    s.eye = lambda t: ([-1.9 + t * .12, 1.75, .9 + t * .25], [1.4, 3.3 - t * .06, 15], 74)
    s.still('b1', 3.1, label='二　船坞：门架、吊车，整套甲从头顶运过去')
    s.still('b2', 4.9, ([22, 19, -9], [0, 3.0, 12.5], 46), '二　船坞：剖开看', [[1, 11.9, 1], [0, 8.9, 1], [2, .1, -1]], **CUT)
    return s, 9


PARTS = [('foot_l,foot_r,shin_l,shin_r', 3), ('thigh_l,thigh_r,hip_l,hip_r,pelvis', 9), ('chest', 18), ('shoulder_l,upperarm_l,forearm_l', 17), ('shoulder_r,upperarm_r,forearm_r', 17), ('head', 28)]


def c():
    """圆厅"""
    s = Live([-14, -2, -14], [15, 15, 15], W, H); s.title = '三　圆厅'
    s.fill(-13, -1, -13, 14, 12, 14, 'deepslate_tiles')
    for y in range(0, 10):
        r = 9.3 if y < 7 else 9.3 - (y - 6) * 1.5
        for z in range(-10, 11):
            q = r * r - z * z
            if q > 0: w = int(math.sqrt(q)); s.fill(-w, y, z, w + 1, y + 1, z + 1)
    for z in range(-10, 11):
        w = int(math.sqrt(max(0, 9.3 ** 2 - z * z))); s.fill(-w, -1, z, w + 1, 0, z + 1, 'polished_deepslate')
    s.fill(-2, 9, -2, 3, 12, 3); s.fill(-1, 0, 8, 2, 4, 14)
    C = .5
    for k in range(8):
        y = 45 * k
        d = lambda r: (C + r * sin(y), 0, C + r * cos(y))
        if k:
            p = d(7.6); s.thing('dock', p, y + 180)
            if k != 4: p = d(7.15); s.suit(KINDS[k], (p[0], 5 / 16, p[2]), y + 180)
        p = d(5.2); s.thing('lampbar4', (p[0], 7.2, p[2]), y); s.light(p[0] - .5, 5, p[2] - .5, 13)
        a = y + 22.5; s.thing('pylon', (C + 8.7 * sin(a), 0, C + 8.7 * cos(a)), a)
    s.thing('dais', (C, 0, C)); s.light(0, 4, 0, 15)
    for x in (-1.5, 2.5): s.thing('rafter3', (x, 9, .5), 90)
    for z in (-4.5, 5.5): s.thing('lampbar4', (.5, 8.4, z)); s.light(0, 7, z - .5, 14)

    def live(t, put):
        put('player', (C, .5, C), 0, size=S, free=1)
        for k in range(4):
            a = 45 + 90 * k
            f = (C + 1.95 * sin(a), .25, C + 1.95 * cos(a))
            todo = [(i, 1.0 + .8 * j) for j, i in enumerate(range(6)) if i % 4 == k]
            pose = None
            for i, at in todo:
                n, h = PARTS[i]
                w, l = go(t, at - .9, at + .5), go(t, at + .7, at + 1.5)
                if w <= 0 or l >= 1: continue
                away = 1.35 * (1 - go(t, at - .35, at + .5))
                side = .55 if i != 5 else .42
                y = .5 + h * S / 16 + away * .5
                to = (C + (side + away) * sin(a), y, C + (side + away) * cos(a))
                p = reach(f, a + 180, to, (-sin(a), -.15, -cos(a)), 1.5 if t < at + .5 else 3)
                if p is None: p = REST
                pose = easy(p, REST, 1 - w * (1 - l))
                if at - .35 < t < at + .5: put('suit_quantum', (C + away * sin(a), .5 + away * .5, C + away * cos(a)), 0, size=S, free=1, only=n)
            for i, at in todo:
                if t >= at + .5: put('suit_quantum', (C, .5, C), 0, size=S, free=1, only=PARTS[i][0])
            put('arm', f, a + 180, pose or REST)
    s.live = live
    s.eye = lambda t: ([.9 + 1.5 * sin(t * 9), 1.75, 5.9 + .9 * cos(t * 9)], [.5, 2.1, 0], 78)
    s.still('c1', 3.3, label='三　圆厅：站到中间，四面的臂把甲一件件递过来')
    s.still('c2', 2.5, ([12, 15, 15], [.5, .9, .2], 44), '三　圆厅：剖开看', [[1, 6.4, 1]], **CUT)
    return s, 7.5


def d():
    """高架"""
    s = Live([-8, -2, -4], [9, 13, 30], W, H); s.title = '四　高架'
    s.room(-4, 0, 0, 5, 10, 26, 'light_gray_concrete', 'smooth_stone', 'light_gray_concrete')
    n, GAP = 0, (9, 4)
    for z in range(1, 15):
        for y in range(0, 8, 2):
            for x, yaw in ((-2, 90), (2, -90)):
                s.put('shelf', x, y, z, yaw)
                n += 1
                c = (x + .5, y + 2 / 16, z + .5)
                if (z, y) == GAP and x == -2: continue
                if (z * 7 + y * 3 + x) % 5 < 3: suit(s.thing, KINDS[(z + y + n) % 8], c, yaw, small=.64)
                elif (z + y) % 4: s.thing('case', c, yaw); s.thing('case', (c[0], c[1] + 11 / 16, c[2]), yaw)
    for z in (1, 5, 9, 13): s.fill(-4, 0, z, -2, 8, z + 1, 'light_gray_concrete'); s.fill(3, 0, z, 5, 8, z + 1, 'light_gray_concrete')
    for z in (4.5, 8.5, 12.5): s.thing('rail4', (.5, -12.5 / 16, z), 0)
    for z in range(2, 24, 3): s.thing('lampbar4', (.5, 9, z + .5), 0)
    for z in (2, 5, 8, 11, 14):
        for y in (2, 5): s.light(0, y, z, 13)
    s.thing('dais', (.5, 0, 20)); s.light(0, 5, 20, 15)
    for z in (17, 23):
        for x, y in ((-3.5, 90), (4.5, -90)): s.thing('pylon', (x, 0, z + .5), y)

    def live(t, put):
        up = track(t, (0, 0), (2.6, 4 * 16 - 10), (4.1, 4 * 16 - 10), (6.6, 0))
        z = track(t, (0, 14.5), (2.4, 9.5), (4.2, 9.5), (6.8, 14.9))
        fork = back(t, 2.6, 3.2, 3.6, 4.2)
        have = go(t, 3.4, 3.41)
        put('stacker', (.5, 3.5 / 16, z), 90, {'lift': [0, up, 0], 'fork': [0, 0, -26 * fork]})
        p = (-1.5, 4 + 2 / 16, 9.5) if not have else (.5 - 26 * fork / 16, 3.5 / 16 + (up + 13) / 16, z)
        suit(put, 'eclipse', p, 90, small=.64)
    s.live = live
    s.eye = lambda t: ([11.5 - .15 * t, 6.4, 17.6 - .2 * t], [-.6, 4.0 - .1 * t, 9.6], 50)
    s.cut, s.back = [[0, 1.9, 1]], CUT
    s.still('d1', 4.6, label='四　高架：一百一十二格，一台堆垛机来回取', cut=s.cut, **CUT)
    s.still('d2', 5.2, ([19, 15, 30], [.3, 2.6, 11.5], 42), '四　高架：剖开看', [[1, 9.0, 1], [0, 4.0, 1], [2, 25.9, 1]], **CUT)
    return s, 7.5


def e():
    """静场"""
    s = Live([-10, -2, -4], [11, 12, 30], W, H); s.title = '五　静场'
    s.room(-7, 0, 0, 8, 8, 26, 'gray_concrete', 'polished_blackstone', 'gray_concrete')
    k = 0
    for i in range(5):
        z = 1.0 + i * 3.5
        for x, yaw in ((-4.4, 90), (5.4, -90)):
            s.thing('slab', (x, 0, z), -90); s.thing('slab', (x, 0, z + 2.4), 90)
            if (i, x) != (1, 5.4): s.suit(KINDS[k % 8], (x, .85, z + 1.2), yaw)
            k += 1
        for x in (-3, .5, 4): s.thing('lampbar4', (x, 7, z + 1.2), 90)
        s.light(0, 4, z + .7, 14)
    for a in range(4):
        r = 45 + 90 * a; s.thing('slab', (.5 + 3.2 * sin(r), 0, 21.4 + 3.2 * cos(r)), r + 90)
    s.light(0, 6, 21, 15); s.light(0, 3, 24, 13)
    s.thing('lampbar4', (.5, 7, 21), 0)

    def live(t, put):
        # out of the gap, down the middle, into the crossing: it turns as it goes, and nothing holds it
        u = go(t, .6, 2.2); v = go(t, 1.9, 5.2)
        x, z = 5.4 + (.5 - 5.4) * u, 5.7 + (21.4 - 5.7) * v
        bob = .85 + .25 * (u - go(t, 5, 6))
        suit(put, 'nano', (x, bob, z), -90 + 90 * go(t, 1.2, 2.8))
    s.live = live
    s.eye = lambda t: ([.5, 1.75, 25.3], [.5, 2.1, 10], 66)
    s.still('e1', 3.5, label='五　静场：没有架子和臂，甲自己从两堵壁的缝里滑出来')
    s.still('e2', 2.6, ([19, 14, -8], [.3, 1.4, 11], 44), '五　静场：剖开看', [[1, 6.6, 1], [0, 7.9, 1], [2, .1, -1]], **CUT)
    return s, 7


def f():
    """脊"""
    s = Live([-8, -2, -4], [9, 11, 40], W, H); s.title = '六　脊'
    s.room(-5, 0, 0, 6, 7, 26, 'stone_bricks', 'polished_andesite', 'smooth_stone')
    s.fill(-3, 0, 26, 4, 5, 40); s.fill(-8, 0, 28, 9, 11, 40); s.fill(-8, -1, 28, 9, 0, 40, 'grass_block_top')
    Z = (4.5, 8.5, 12.5, 16.5, 20.5)
    for z in range(1, 25, 4):
        for x in (-2.9, 3.9): s.thing('rail4', (x, 6, z + 2), 0)
    for z in (2.5, 6.5, 10.5, 14.5, 18.5, 22.5): s.thing('lampbar4', (.5, 6, z), 0); s.light(0, 4, z, 14)
    for z in (6.5, 10.5, 14.5, 18.5):
        for x, yaw in ((-4.5, 90), (5.5, -90)): s.thing('mast', (x, 0, z), yaw); s.suit(KINDS[int(z + x) % 8], (x + (.15 if yaw == 90 else -.15), 3 / 16, z), yaw)
    s.thing('gate', (.5, 0, 26.6), 180, {'leaf%d' % i: [0, 60, 0] for i in range(5)})
    GET = [PARTS[0][0], PARTS[1][0], PARTS[2][0], PARTS[3][0] + ',' + PARTS[4][0], PARTS[5][0]]
    HAND = [(0,), (1,), (2,), (2, 3), (3,)]

    def live(t, put):
        V = 3.6
        z = 1.2 + V * t
        ph = t * 360 / .95
        q = lambda d: sin(ph + d)
        w = {'thigh_l': [-30 * q(0), 0, 0], 'thigh_r': [30 * q(0), 0, 0], 'shin_l': [max(0, 42 * q(-70)), 0, 0], 'shin_r': [max(0, 42 * q(110)), 0, 0], 'upperarm_l': [26 * q(0), 0, 4], 'upperarm_r': [-26 * q(0), 0, -4], 'forearm_l': [-16, 0, 0], 'forearm_r': [-16, 0, 0], 'chest': [2, 5 * q(0), 0], 'root': [0, .5 * abs(q(90)) - .5, 0]}
        at = (.5, 1 / 16, z)
        put('player', at, 0, size=S, free=1, body=w)
        worn = [g for g, a in zip(GET, Z) if z > a]
        if worn: put('suit_quantum', at, 0, size=S, free=1, body=w, only=','.join(worn))
        for i, a in enumerate(Z):
            n = clip(1 - abs(z - a + .1) / 1.5); n = n * n * (3 - 2 * n)
            pose = {}
            for k in range(4):
                on = n if k in HAND[i] else 0
                for c, sg in (('l', 1), ('r', -1)): pose['hand%d_%s' % (k, c)] = [-11 * sg * on, 0, 0]
            put('arch', (.5, 0, a), 0, pose)
            if z <= a and n > .02:                                # the piece waits in the jambs, in two halves, and closes on him
                for side, names in ((1, [x for x in GET[i].split(',') if not x.endswith('_r')]), (-1, [x for x in GET[i].split(',') if x.endswith('_r')])):
                    if names: put('suit_quantum', (.5 + side * .95 * (1 - n), 1 / 16, a), 0, size=S, free=1, only=','.join(names))
    s.live = live
    s.eye = lambda t: ([1.3, 1.9, 5.6 + 3.6 * t], [.3, 1.35, .6 + 3.6 * t], 66)
    s.still('f1', 4.05, ([1.9, 1.75, 20.0], [.3, 1.5, 13], 72), '六　脊：往外走，走过五道门，甲就穿好了')
    s.still('f2', 3.0, ([16, 12, -6], [.3, .9, 12.5], 42), '六　脊：剖开看', [[1, 5.5, 1], [0, 5.9, 1], [2, .1, -1]], **CUT)
    return s, 6.2


if __name__ == '__main__':
    ask = [x for x in sys.argv[1:] if len(x) == 1] or list('abcdef')
    for n in ask:
        s, secs = globals()[n]()
        if '--film' in sys.argv: s.film('six_' + n, secs)
        else: s.draw('six_' + n, os.path.join(OUT, 'six'))
        if getattr(easy, 'lost', 0): print(n, 'out of reach', easy.lost); easy.lost = 0
