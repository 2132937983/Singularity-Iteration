"""PROJECT BASTION, the new look: samples. python3 tools/bastion/scenes/samples.py [names]"""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from keel import *
import works

DIM = works.LINKS
REST2 = {'turret': [0] * 6, 'upper': [0, 0, 0, -20, 0, 0], 'fore': [0, 0, 0, 125, 0, 0], 'wrist': [0, 0, 0, -20, 0, 0]}


def arm(put, foot, yaw, to, aim, jaws=.6, w=1.0, **k):
    p = reach(foot, yaw, to, aim, jaws, dim=DIM)
    p = easy(p, REST2, 1 - w)
    p.update(works.actuator(p['fore'][3]))
    put('w_arm', foot, yaw, p, **k)


def show():
    """One arm and one gun, before and after, on the same floor."""
    s = Live([-3, -2, -4], [19, 9, 12], 1280, 720, day=1.0)
    s.fill(-3, -1, -4, 19, 0, 12, 'smooth_stone')
    return s


def view(s, name, eye, at, fov, fill, **k):
    l = []
    fill(lambda m, a, yaw=0, pose=None, **q: s.thing(m, a, yaw, pose, into=l, **q))
    return s.shot(name, eye, at, fov, things=l, **{**dict(top='8d9db3', low='b3bfce'), **k})


def arms(put):
    put('arm', (.6, 0, .5), 0, easy(reach((.6, 0, .5), 0, (.7, .7, 2.0), (0, -1, .1), 1.5), REST, 0))
    arm(put, (4.2, 0, .3), 0, (4.3, 1.3, 3.3), (0, -1, .25))


def guns(put): put('w_gun', (11, 0, .5), 62, {'gun': [0, 0, 0, -8, 0, 0]}, drop='arc')


MACHINES = ['generator/block_thermal_generator', 'producer/block_powder_elc', 'producer/block_furnace_elc', 'producer/block_compressor_elc']


def room():
    """A room of five blocks' height, built of nothing but the new blocks: base, plates, pipes, posts, cove with lamps, deck, roof."""
    s = Live([-2, -3, -2], [19, 9, 13], 1280, 720, day=.0)
    s.room(0, 0, 0, 17, 5, 9, 'deepslate_tiles')

    def wall(x0, z0, yaw, row):
        """row: what stands side by side, from left to right as one looks at it: (name, blocks); z0: the middle of the blocks."""
        r = (cos(yaw), -sin(yaw)); d = 0
        for name, w in row:
            at = lambda u, y: (x0 + r[0] * (d + u), y, z0 + r[1] * (d + u))
            put = lambda m, u, y: s.thing(m, at(u, y), yaw, free=1)
            if name == 'post': put('w_post', .5, 0)
            else:
                for i in range(w): put('w_plinth', i + .5, 0); put('w_cornice', i + .5, 4)
                if name == 'hull': put('w_hull', 1, 1); put('w_hull1', 1, 3)
                if name == 'service': put('w_service', .5, 1)
                if name == 'vent': [put('w_vent', .5, y) for y in (1, 2, 3)]
                if name == 'window': put('w_window', 1, 1); put('w_hull1', 1, 3)
            d += w
    wall(0, .5, 0, [('post', 1), ('hull', 2), ('service', 1), ('hull', 2), ('post', 1), ('window', 2), ('window', 2), ('post', 1), ('hull', 2), ('vent', 1), ('hull', 2), ]); s.thing('w_post', (16.5, 0, .5), 0, free=1)
    wall(16.5, 1, -90, [('hull', 2), ('service', 1), ('hull', 2), ('service', 1), ('hull', 2)])
    wall(17, 9, 180, [('hull', 2), ('service', 1), ('hull', 2), ('post', 1)] * 2 + [('hull', 2), ('service', 1), ('hull', 2)])
    for x in range(1, 17, 2):
        for z in (2, 6, 8): s.thing('w_deck', (x, 0, z), 0, free=1)
        for z in (2, 4, 6, 8): s.thing('w_roof', (x, 4.9, z), 0, free=1)
    for x in range(0, 16): s.thing('w_grate', (x + .5, 0, 3.5), 90, free=1); s.thing('w_grate', (x + .5, 0, 4.5), 90, free=1)
    for x in (.5, 6.5, 11.5, 16.5): s.thing('w_girder', (x, 4, 3), 90, free=1); s.thing('w_girder', (x, 4, 7), 90, free=1)
    for x in range(1, 16, 3): s.light(x, 3, 5, 15)
    for i, m in enumerate(MACHINES): s.machine('mio_icif:block/' + m + ('_on' if i != 1 else ''), (11 + i, 0, 1), 0)
    return s


def before():
    """The same room of the modules of the first study."""
    s = Live([-2, -3, -2], [19, 9, 13], 1280, 720, day=.0)
    s.room(0, 0, 0, 17, 5, 9, 'deepslate_tiles', 'smooth_stone', 'deepslate_tiles')
    for x in (1, 7, 13): s.thing('shaft', (x, 0, .5), 0, free=1)
    for x in (3, 5, 9, 11, 15):
        for y in (0, 2): s.thing('panel2x2', (x, y, .5), 0, free=1)
    for z in (1, 3, 5, 7):
        for y in (0, 2): s.thing('panel2x2', (16.5, y, z + 1), -90, free=1)
    for x in (1, 7, 13): s.thing('rafter', (x, 4, 4.5), 90, free=1)
    for x in range(4, 17, 3):
        for z in (2.5, 6.5): s.thing('lampbar', (x, 4, z), 0)
    return s


SEEN = ([1.0, 2.1, 7.7], [9.0, 1.85, 1.6], 74)


def sheet(name, rows, w=960):
    """Pictures side by side: (title, before, after); the words on them are in Chinese."""
    from PIL import Image, ImageDraw, ImageFont
    d = os.path.join(OUT, 'works'); h = w * 9 // 16; top = 54
    font = lambda n: ImageFont.truetype('/System/Library/Fonts/STHeiti Medium.ttc', n)
    im = Image.new('RGB', (w * 2 + 12, (h + top) * len(rows)), (24, 28, 33)); dr = ImageDraw.Draw(im)
    for r, (title, *two) in enumerate(rows):
        for c, (f, word) in enumerate(zip(two, ('之前', '现在'))):
            im.paste(Image.open(os.path.join(d, f + '.png')).convert('RGB').resize((w, h), Image.LANCZOS), (c * (w + 12), r * (h + top) + top))
            dr.text((c * (w + 12) + 18, r * (h + top) + 12), title + '　' + word, (236, 240, 244), font(28))
    o = os.path.join(OUT, 'show', name + '.png'); im.save(o); return o


# ------------------------------------------------------------------------------------------------ moving pictures
ION = (.62, .84, 1.0)


def sub(a, b): return [x - y for x, y in zip(a, b)]
def add(a, b, k=1.0): return [x + y * k for x, y in zip(a, b)]
def cross(a, b): return [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]]
def unit(a):
    l = math.sqrt(sum(x * x for x in a)) or 1
    return [x / l for x in a]


def streak(a, b, r, eye, c, i0, i1):
    """A band of light from a to b that looks at the eye and fades to its sides."""
    n = unit(cross(sub(b, a), sub(eye, a)))
    return [[*a, *b, *add(b, n, s * r), *add(a, n, s * r), *c, i0, i1, 0, 0] for s in (1, -1)]


def flare(p, r, eye, c, i, n=8, turn=0):
    """A round light; n corners."""
    f = unit(sub(eye, p)); p = add(p, f, .6); u = unit(cross(f, [0, 1, 0])); v = cross(u, f)
    at = lambda k, q: add(add(p, u, q * cos(turn + 360 * k / n)), v, q * sin(turn + 360 * k / n))
    return [[*p, *at(k, r), *at(k + .5, r * (1 if n > 5 else .25)), *at(k + 1, r), *c, i, 0, 0, 0] for k in range(n)]


def take():
    """一、取枪: the arm takes a rifle off the bench and hands it over."""
    s = room(); s.title = ''
    F, N = (4.0, 0, 2.4), (4.0, 0, 5.2)
    s.thing('w_bench', N, 0, free=1)
    lie, over = (4.0, 1.13, 5.2), (4.0, 1.9, 5.0)
    give = (6.0, 1.35, 3.9)
    HOLD = .10                                                  # the fingers close this high above the middle of the piece

    def live(t, put):
        to = track(t, (0, over), (.4, over), (1.2, add(lie, [0, HOLD, 0])), (1.75, add(lie, [0, HOLD, 0])), (2.5, over), (3.9, add(give, [0, HOLD, 0])), (9, add(give, [0, HOLD, 0])))
        jaws = track(t, (0, 2.2), (1.25, 2.2), (1.6, -.4), (9, -.4))
        p = reach(F, 0, to, (0, -1, 0), jaws, dim=DIM)
        w = go(t, -.2, .6) if t < .6 else 1
        p = easy(p, REST2, 1 - w); p.update(works.actuator(p['fore'][3]))
        put('w_arm', F, 0, p)
        held = t > 1.6
        put('electric_rifle', sub(to, [0, HOLD, 0]) if held else lie, 0, turn=[0, p['turret'][4] if held else 0, 90], size=.85, free=1)
        put('player', (7.1, 0, 4.3), -108, size=S, free=1)
    s.live = live
    s.eye = lambda t: (mix([1.3, 2.2, 7.6], [2.3, 2.0, 7.9], go(t, 0, 5)), mix([4.2, 1.35, 3.6], [5.4, 1.3, 3.6], go(t, 1.6, 4)), 62)
    return s


def fire():
    """二、开火: it turns, lifts, loads; then it is still for a moment; then it fires and runs back."""
    s = Live([-3, -3, -3], [25, 12, 19], 1280, 720, day=.46); s.title = ''; s.back = dict(top='141b27', low='5d6f88')
    for x in range(0, 22, 2):
        for z in range(0, 16, 2): s.thing('w_deck', (x + 1, 0, z + 1), 0, free=1)
    s.fill(0, -1, 0, 22, 0, 16, 'deepslate_tiles')
    for x in range(22): s.thing('w_plinth', (x + .5, 0, .5), 0)
    for z in range(1, 16): s.thing('w_plinth', (.5, 0, z + .5), 90)
    for x in (4, 9, 14, 19): s.thing('w_girder', (x, 0, 1.5), 0) if False else None
    G = (8, 0, 6); T0, T1 = 2.5, 2.9                            # loaded; fired
    for k in (2, 4, 6): s.light(G[0] - .5 + k * sin(58), 1.6, G[2] - .5 + k * cos(58), 15, group=0)
    yaw = lambda t: track(t, (0, -25), (.3, -25), (1.5, 58), (9, 58))
    lift = lambda t: track(t, (0, 2), (.8, 2), (1.7, 9), (9, 9))
    back_ = lambda t: 0 if t < T1 else 8 * min(1, (t - T1) / .05) * (1 - go(t, T1 + .25, T1 + 1.3))

    def along(t):
        """(a point of the barrel, its direction); z in pixels from the trunnion."""
        y, p = yaw(t), lift(t)
        d = [sin(y) * cos(p), sin(p), cos(y) * cos(p)]
        o = [G[0] - .5 / 16 * sin(y), G[1] + 23.4 / 16, G[2] - .5 / 16 * cos(y)]
        return (lambda z: add(o, d, (z - back_(t)) / 16)), d

    def live(t, put):
        load = go(t, 1.5, T0)
        k = {} if 1.9 < t < T1 + .1 else {'drop': 'arc'}
        put('w_gun', G, yaw(t), {'gun': [0, 0, 0, -lift(t), 0, 0], 'barrel': [0, 0, -back_(t)]}, **k)
        put('player', (5.3, 0, 4.2), 70, size=S, free=1)

    def extra(t, e):
        eye, g = e[0], []
        at, d = along(t)
        load = go(t, 1.5, T0)
        if t < T1:
            for z in (25, 31, 37):                              # the clamps light up one after the other, from the breech on
                v = go(t, 1.5 + (z - 25) / 24, 1.8 + (z - 25) / 24)
                if v > 0: g += flare(at(z), .42, eye, ION, .16 * v)
            if load > 0: g += streak(at(6), at(6 + 52 * load), .08 + .10 * load, eye, ION, .15 * load, .45 * load) + flare(at(58), .15 + .3 * load, eye, ION, .35 * load)
        else:
            u = t - T1; m = at(60 + back_(t)); v = math.exp(-u * 7)
            if u < .5:
                far = add(m, d, 30)
                g += streak(m, far, .22 * v + .04, eye, ION, .55 * v, .5 * v) + streak(m, far, .07, eye, (1, 1, 1), .9 * v, .9 * v)
                g += flare(m, .7 * v + .15, eye, ION, .42 * v) + flare(m, 1.5 * v, eye, (.85, .93, 1), .6 * v, 4, 0) + flare(m, .8 * v, eye, (.85, .93, 1), .6 * v, 4, 45)
            for z in (25, 31, 37): g += flare(at(z), .5, eye, (1, .55, .25), .22 * math.exp(-u * 1.6))      # the copper is hot afterwards
        return dict(glows=g, on=1 if T1 <= t < T1 + .12 else 0)
    s.live, s.extra = live, extra

    def eye(t):
        k = math.exp(-(t - T1) * 9) * .09 if t >= T1 else 0
        j = [k * sin(t * 4100), k * sin(t * 5300 + 40), 0]
        return add(mix([9.0, 1.5, 12.6], [10.6, 1.05, 12.0], go(t, 0, T1)), j), add(mix([8.0, 1.5, 6], [9.7, 1.75, 6.6], go(t, .3, 1.8)), j), 50
    s.eye = eye
    return s


CLIPS = {'take': (take, 4.6), 'fire': (fire, 4.8)}

if __name__ == '__main__':
    if sys.argv[1:2] == ['film']:
        for n in sys.argv[2:] or CLIPS: CLIPS[n][0]().film('works_' + n, CLIPS[n][1], w=960, h=540)
        raise SystemExit
    if sys.argv[1:2] == ['try']:
        for n, ts in (('take', (.5, 1.5, 2.6, 4.4)), ('fire', (.3, 2.45, 2.93, 3.3))):
            s = CLIPS[n][0]()
            for t in ts: s.still('%s_%d' % (n, t * 100), t)
            s.draw('try_' + n, os.path.join(OUT, 'works'))
        raise SystemExit
    s = show()
    old = lambda put: put('arm', (4.2, 0, .3), 0, easy(reach((4.2, 0, .3), 0, (4.3, .55, 2.1), (0, -1, .1), 1.5), REST, 0))
    new = lambda put: arm(put, (4.2, 0, .3), 0, (4.3, 1.3, 3.3), (0, -1, .25))
    eye = [7.3, 2.2, 4.4], [4.3, 1.45, 1.1], 46
    view(s, 'arm_a', *eye, old); view(s, 'arm_b', *eye, new)
    view(s, 'arm_back', [1.2, 2.9, -2.4], [4.2, 1.6, 1.1], 44, new)
    eye = [15.4, 1.5, 6.0], [12.1, 1.55, 1.0], 54
    view(s, 'gun_b', *eye, guns)
    view(s, 'gun_side', [9.3, 2.0, 5.2], [12.0, 1.4, 1.2], 50, guns)
    s.draw('works', os.path.join(OUT, 'works'))
    s = show(); s.machine('mio_icif:block/producer/block_laser_defense_tower', (10.5, 0, 0), 62)
    view(s, 'gun_a', *eye, lambda put: None)
    s.draw('works_old', os.path.join(OUT, 'works'))
    s = before()
    view(s, 'room_a', *SEEN, lambda put: (put('arm', (4.0, 0, 2.4), 0, easy(reach((4.0, 0, 2.4), 0, (4.3, .7, 4.1), (0, -1, .1), 1.5), REST, 0)), put('player', (8.3, 0, 3.4), 160, size=S, free=1)))
    view(s, 'wall_a', [4.6, 2.2, 5.4], [4.6, 2.3, 0], 62, lambda put: None)
    s.draw('before', os.path.join(OUT, 'works'))
    s = room()
    def inside(put):
        arm(put, (4.0, 0, 2.4), 0, (4.6, 1.2, 5.3), (0, -1, .2)); put('w_gun', (13.4, 0, 6.2), -125, {'gun': [0, 0, 0, -8, 0, 0]}, drop='arc')
        put('player', (8.3, 0, 3.4), 160, size=S, free=1)
    view(s, 'room_b', *SEEN, inside)
    view(s, 'wall_b', [4.6, 2.2, 5.4], [4.6, 2.3, 0], 62, lambda put: None)
    s.draw('room', os.path.join(OUT, 'works'))
    print(sheet('works', [('墙、地、柱、梁', 'room_a', 'room_b'), ('机械臂', 'arm_a', 'arm_b'), ('轨道炮（待机）', 'gun_a', 'gun_b')]))
