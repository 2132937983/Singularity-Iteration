"""
PROJECT BASTION: one bay in the calm look. Two rings hold a suit; the same ring that lifts it also looks after it and puts it on.

python3 tools/bastion/scenes/bay.py [try | film | stills]
"""
import functools, os, sys
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..'))
from show import *
import field

S = .9375
C = (6.5, 0, 5.5)                                               # the middle of the bay
R0, LOW, HIGH = 24, 5.2, 47.0                                   # the rings, pixels: inside; the moving one at rest on the other one, and in its place
ICE = (.70, .87, 1.0)
WHITE = (1.0, .97, .92)
LIFT = 4.6

# ------------------------------------------------------------------------------------------------ the suit, piece by piece
PIECES = {}
for l in open(os.path.join(OUT, 'assets', 'suit_quantum.pieces')):
    q = l.split()
    PIECES[q[0]] = dict(name=q[0], bone=q[1], parent=int(q[2]), level=int(q[3]), mid=[float(c) for c in q[4:7]], half=[float(c) for c in q[7:10]], pivot=[float(c) for c in q[11:14]])
ORDER = list(PIECES)
#: where a piece waits while the suit is open: the angle about the axis (0: the front, 90: its left), how far out, how high. Three storeys on one
#: circle, every piece under or over another one. The back stays free: there one walks in.
OPEN = {'keel': (0, 20, 18.5), 'belt': (0, 20, 8.5), 'shoulder_l': (62, 20, 29), 'guard_l': (90, 20, 21), 'gauntlet_l': (90, 20, 12), 'cuisse_l': (45, 20, 14), 'greave_l': (45, 20, 5), 'boot_l': (90, 20, 2.5)}
OPEN.update({k[:-1] + 'r': (-a, r, y) for k, (a, r, y) in list(OPEN.items()) if k.endswith('_l')})
HOST = {'belly': 'belt', 'tasset_l': 'cuisse_l', 'tasset_r': 'cuisse_r', 'knee_l': 'greave_l', 'knee_r': 'greave_r'}      # what hangs on the body itself goes with its neighbour
LINING = ','.join(k for k in ORDER if k.startswith('lining'))
SHELL = [k for k in ORDER if not k.startswith('lining')]


def root(k):
    while PIECES[k]['parent'] >= 0: k = ORDER[PIECES[k]['parent']]
    return HOST.get(k, k)


def placed(k, w):
    """The pose of a piece that is w of the way out of the suit (0: on it)."""
    p = PIECES[k]
    if p['parent'] >= 0:                                        # it stands off a little from the one it hangs on
        if k.startswith('feather'): return [(6 if k.endswith('l') else -6) * w, 4 * w, 0, 0, 0, 0]      # aside: there goes a head
        q = PIECES[ORDER[p['parent']]]
        d = [p['mid'][i] - q['mid'][i] for i in range(3)]; l = math.sqrt(sum(c * c for c in d)) or 1
        return [c / l * 1.5 * w for c in d] + [0, 0, 0]
    if k == 'helm': return [0, 13 * w, 0, 0, 0, 0]
    if k == 'spine': return [0, 21 * w, -11 * w, 0, 0, 0]       # high enough that one walks in under it
    o = PIECES[HOST.get(k, k)]
    a, r, y = OPEN[o['name']]
    m = o['mid']
    a0 = math.degrees(math.atan2(m[0], m[2])) if abs(m[0]) > .5 else 0
    r0 = math.hypot(m[0], m[2])
    # round the axis and outwards at the same time, never through the middle
    b = a0 + (a - a0) * w; r = r0 + (r - r0) * (1 - (1 - w) ** 1.6); y = m[1] + (y - m[1]) * w
    t = b * w if abs(m[0]) > .5 else b - a0                     # in the end it looks straight outwards
    spin = lambda d: [d[0] * cos(t) + d[2] * sin(t), d[1], -d[0] * sin(t) + d[2] * cos(t)]
    to = add((r * sin(b), y, r * cos(b)), spin(sub(p['mid'], m)))
    return sub(sub(to, p['pivot']), spin(sub(p['mid'], p['pivot']))) + [0, t, 0]


def loosened(k, w):
    """A little off its place, straight outwards: how a piece answers when the ring goes past."""
    p = PIECES[k]
    if p['parent'] >= 0: return placed(k, w * .45)
    m = p['mid']; l = math.hypot(m[0], m[2])
    f = [m[0] / l, 0, m[2] / l] if l > 1.2 else [0, 1, 0]
    return [c * 2.0 * w for c in f] + [0, 0, 0]


# ------------------------------------------------------------------------------------------------ the room
def place():
    s = Live([-2, -2, -2], [15, 9, 15], 1280, 720, day=.0); s.title = ''
    s.fill(-1, -1, -1, 14, 7, 14, 'deepslate_tiles'); s.fill(0, 0, 0, 13, 6, 13)
    for x in (.5, 3.5, 6.5, 9.5, 12.5):
        s.thing('q_wall', (x, 0, .5), 0, free=1, g=0)
    for z in (1.5, 4.5, 7.5, 10.5, 13.5):
        s.thing('q_wall', (.5, 0, z), 90, free=1, g=0); s.thing('q_wall', (12.5, 0, z), -90, free=1, g=0)
    for x in (2, 5, 8, 11, 14):
        for z in (1, 4, 7, 10, 13): s.thing('q_floor', (x, 0, z), 0, free=1, g=0); s.thing('q_ceiling', (x, 5.97, z), 0, free=1, g=0)
    s.thing('q_eye', (C[0], 5.95, C[2]), 0, free=1, g=1); s.thing('q_sky', (C[0], 5.95, C[2]), 0, free=1, g=1)
    s.thing('q_seat', (C[0], .0, C[2]), 0, free=1, g=1, shade=1)
    return s


def ring(put, y, lit, power, up=.40):
    """lit: how bright each of its sixteen pieces is, or one number."""
    at = (C[0], C[1] + y / 16, C[2])
    put('q_halo', at, 0, free=1, drop=','.join('l%d' % k for k in range(16)), rim=0, key=[.56 * power + .05, 0, 1, .15, up * power, .35, .3, 1, .30 * power])
    for k in range(16): put('q_halo', at, 0, free=1, only='l%d' % k, glow=.10 + .90 * (lit[k] if hasattr(lit, '__len__') else lit))


@functools.lru_cache(None)
def lines(y0, y1, steps): return field.lines([18.5], [(26, y0, 1), (26, y1, 1)], y0, y1, steps)


def bottle(y0, y1, eye, v, beat=None, count=24, steps=22, r=.014):
    """The lines of the field from one ring to the other. v: how strong they are seen; beat: a place between 0 and 1 where they are brighter."""
    if v <= .004 or y1 - y0 < 3: return []
    ys, rs = lines(round(y0, 2), round(y1, 2), steps)
    out = []
    for n in range(count):
        a = 360 / count * (n + .5)
        p = [[C[0] + q[0] / 16 * sin(a), C[1] + y / 16, C[2] + q[0] / 16 * cos(a)] for y, q in zip(ys, rs)]
        # only what faces us sideways is seen: lines pile up at the rim of the bottle, as on a soap bubble
        out_ = unit([sin(a), 0, cos(a)]); e = unit(sub(eye, [C[0], eye[1], C[2]])); side = 1 - abs(sum(x * y for x, y in zip(out_, e)))
        for i in range(len(p) - 1):
            f = lambda j: v * (.25 + .75 * side) * (math.sin(math.pi * (j + .3) / (len(p) - .4)) ** .5) * (1 if beat is None else .25 + 1.6 * math.exp(-((j / (len(p) - 1) - beat) / .13) ** 2))
            out += streak(p[i], p[i + 1], r, eye, ICE, f(i), f(i + 1))
    return out


def light(y, k=1.0): return [C[0], C[1] + y / 16, C[2], (R0 - 1) / 16, 1.55, .62 * k, *ICE]


KEY = lambda p: [.30 * p + .05, 0, 1, .25, .45 * p, .55, .25, .9, .48 * p, -.8, .1, .4, .16 * p]


def walking(t, w):
    a = 27 * w * sin(t * 360 / 1.0)
    return {'hip_l': [a, 0, 0], 'hip_r': [-a, 0, 0], 'thigh_l': [a, 0, 0], 'thigh_r': [-a, 0, 0], 'shoulder_l': [-a * .8, 0, 0], 'shoulder_r': [a * .8, 0, 0], 'shin_l': [max(0, 16 * w * sin(t * 360 - 70)), 0, 0], 'shin_r': [max(0, 16 * w * sin(t * 360 + 110)), 0, 0]}


# ------------------------------------------------------------------------------------------------ what happens when
T = dict(wake=.7, rise=2.5, up=4.9, care=6.3, cared=8.6, open=8.7, opened=10.1, enter=9.2, inside=11.0, close=11.7, closed=14.5, down=14.9, stood=15.9, end=17.4)


def when(y, a, b, y0, y1):
    """The moment at which the ring, on its way from y0 to y1 between a and b, is at y."""
    lo, hi = a, b
    for _ in range(24):
        m = (lo + hi) / 2
        if (y0 + (y1 - y0) * go(m, a, b) - y) * (1 if y1 > y0 else -1) < 0: lo = m
        else: hi = m
    return (lo + hi) / 2


def height(t):
    return LOW + (HIGH - LOW) * go(t, T['rise'], T['up']) - (HIGH - LOW) * go(t, T['care'], T['cared']) + (HIGH - LOW) * go(t, T['close'], T['closed'])


def lift(t):
    f = LIFT * go(t, T['rise'] + .5, T['up'] + .7) * (1 - go(t, T['down'], T['stood']))
    return f + .35 * sin((t - 5) * 70) * go(t, T['up'] + .4, T['up'] + 1.6) * (1 - go(t, T['open'], T['open'] + .6))


def bay():
    s = place()
    up = {}
    for k in SHELL:                                             # when a piece closes: as the ring comes past
        q = root(k)
        y = (PIECES[q]['mid'][1] + (6 if q == 'helm' else 0)) * S + LIFT
        up[k] = when(min(HIGH - 1, y), T['close'], T['closed'], LOW, HIGH) + (.16 if PIECES[k]['level'] == 2 else 0)

    def live(t, put):
        y, h = height(t), lift(t)
        power = .16 + .84 * go(t, T['wake'], T['wake'] + 1.5)
        # the light of the rings: first it runs round once; during the care it says how far the work is; then it is calm
        run = lambda k: go(t, T['wake'] + .7 + k * .045, T['wake'] + .95 + k * .045)
        calm = .55 + .45 * max(back(t, T['rise'] - .2, T['rise'] + .4, T['up'], T['up'] + .8), back(t, T['close'] - .3, T['close'] + .2, T['closed'], T['closed'] + .8))
        done = 16 * (HIGH - y) / (HIGH - LOW)
        care = back(t, T['care'] - .5, T['care'], T['cared'], T['cared'] + .6)
        lit = [run(k) * (calm * (1 - care) + care * (.12 + .88 * clip(done - k))) for k in range(16)]
        ring(put, y, lit, power); ring(put, 1.0, [run(k) * calm for k in range(16)], power, .22)
        pose = {}
        wave = back(t, T['care'], T['care'] + .5, T['cared'] - .3, T['cared'])
        for i, k in enumerate(SHELL):
            w = go(t, T['open'] + .012 * i, T['open'] + 1.1 + .012 * i) * (1 - go(t, up[k] - .42, up[k] + .14))
            if w > 0: pose[k] = placed(k, w)
            elif wave > 0:
                d = (PIECES[k]['mid'][1] * S + h - y) / 6.5
                pose[k] = loosened(k, wave * math.exp(-d * d))
        on = go(t, T['wake'] + .9, T['wake'] + 1.6) * (1 - go(t, T['open'], T['open'] + .5)) + go(t, T['closed'] + .1, T['closed'] + .35)
        at = (C[0], C[1] + (1 + h) / 16, C[2])
        put('suit_quantum', at, 0, pose, size=S, free=1, drop=LINING, key=KEY(power), glow=.06 + .94 * on)
        if t > T['enter'] - .1:
            g = go(t, T['enter'], T['inside']); w = back(t, T['enter'], T['enter'] + .3, T['inside'] - .45, T['inside'])
            p = (C[0], C[1] + (1 + h * go(t, T['inside'] - .2, T['inside'] + .6)) / 16, C[2] - 4.3 * (1 - g))
            b = walking(t - T['enter'], w)
            for m, k in (('player', {}), ('suit_quantum', dict(only=LINING if t > up['helm'] + .1 else LINING.replace('lining_head,', '')))): put(m, p, 0, size=S, free=1, body=b, key=KEY(power), **k)

    def extra(t, e):
        y = height(t); power = go(t, T['wake'], T['wake'] + 1.5)
        v = .07 * go(t, T['rise'] + .6, T['up']) + .17 * max(back(t, T['rise'] + .3, T['up'] - .8, T['up'], T['up'] + 1.4), back(t, T['close'] + .2, T['close'] + 1.2, T['closed'], T['closed'] + 1.0)) + .10 * back(t, T['care'], T['care'] + .3, T['cared'] - .8, T['cared'] - .2)
        move = max(back(t, T['rise'], T['rise'] + .5, T['up'] - .2, T['up'] + .6), back(t, T['care'], T['care'] + .3, T['cared'] - .2, T['cared'] + .4), back(t, T['close'], T['close'] + .4, T['closed'] - .1, T['closed'] + .7))
        g = bottle(1, y, e[0], v)
        q = go(t, T['wake'] + .1, T['wake'] + 1.1)              # what the place needs comes along the seam, from both sides
        if 0 < q < 1:
            for sg in (1, -1):
                x = C[0] + sg * 6.0 * (1 - q); z = 1.04
                g += streak([x - .9 * sg, 27 / 16, z], [x + .5 * sg, 27 / 16, z], .09, e[0], WHITE, .0, .9) if sg < 0 else streak([x + .5, 27 / 16, z], [x - .9, 27 / 16, z], .09, e[0], WHITE, .9, .0)
        return dict(level=[.14 + .86 * power, .10 + .90 * go(t, T['wake'] + .5, T['wake'] + 1.9)], glows=[[round(c, 4) for c in q] for q in g], rims=[light(y, power * (.35 + .9 * move)), light(1, power * .35),
            [C[0], 1.2 / 16, C[2], 2.5 / 16, (9 + 1.1 * max(0, lift(t))) / 16, -power * (.62 - .035 * lift(t)) * (1 - .55 * back(t, T['open'], T['open'] + .8, T['inside'] - .5, T['inside'])), 1, 1, 1]])      # the shadow: the higher, the wider and the softer
    s.live, s.extra = live, extra
    s.eye = lambda t: (track(t, (0, [9.3, 1.25, 11.0]), (5.6, [8.9, 1.75, 10.6]), (8.6, [7.7, 1.9, 10.2]), (11.2, [7.1, 1.9, 10.7]), (17.4, [6.5, 1.6, 10.5])), track(t, (0, [6.5, 1.35, 5.3]), (5.6, [6.5, 1.62, 5.3]), (17.4, [6.5, 1.55, 5.4])), 52)
    return s


def clear():
    """Does the one who walks in touch a piece that hangs there? Boxes of the body against boxes of the pieces, every thirtieth of a second."""
    bad = set()
    for i in range(int(T['enter'] * 30), int((T['close'] - .1) * 30)):
        t = i / 30; z = -4.3 * 16 / S * (1 - go(t, T['enter'], T['inside'])); h = lift(t) / S
        for k in SHELL:
            w = go(t, T['open'] + .012 * SHELL.index(k), T['open'] + 1.1 + .012 * SHELL.index(k)); p = placed(k, w); q = PIECES[k]
            if q['parent'] >= 0: p = add(p, placed(ORDER[q['parent']], w)) if PIECES[ORDER[q['parent']]]['parent'] < 0 and p[4] == 0 and placed(ORDER[q['parent']], w)[4] == 0 else None
            if not p or p[4]: continue                          # the turned ones stand on the circle, 20 from the axis
            m = [q['mid'][j] + p[j] + (h if j == 1 else 0) for j in range(3)]
            for lo, hi in (((-4, 24, -4), (4, 32, 4)), ((-8, 12, -2), (8, 24, 2)), ((-4, 0, -2), (4, 12, 2))):
                if all(m[j] - q['half'][j] < hi[j] + (z if j == 2 else 0) and m[j] + q['half'][j] > lo[j] + (z if j == 2 else 0) for j in range(3)): bad.add((k, round(t, 1)))
    return sorted(bad)


if __name__ == '__main__':
    what = sys.argv[1:] or ['try']
    if what[0] == 'clear': print(clear()); raise SystemExit
    s = bay()
    if what[0] == 'film': s.film('bay', T['end'], w=1280, h=720)
    else:
        for t in ([float(c) for c in what[1:]] or (.4, 1.6, 3.9, 5.9, 7.5, 10.2, 13.0, 16.6)): s.still('bay_%04d' % round(t * 100), t)
        if not what[1:]: s.still('bay_wide', 5.9, ([10.6, 1.2, 12.2], [6.4, 2.62, 5.4], 70))
        s.draw('bay', os.path.join(OUT, 'bay'))
