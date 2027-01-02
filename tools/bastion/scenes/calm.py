"""PROJECT BASTION, the calm look: the wall that opens and hands a thing over, the hall. python3 tools/bastion/scenes/calm.py [try NAME t...| film NAME... | near]"""
import functools, importlib.util, os, sys
import numpy as np
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bay as BAY
from bay import *

spec = importlib.util.spec_from_file_location('calm_parts', os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'calm.py')); Q = importlib.util.module_from_spec(spec); spec.loader.exec_module(Q)
LIT = [.66, 0, 1, .15, .34, .35, .3, 1, .30, -.8, .2, .4, .14]
SHUT = [0, 27.8, -3]


def room(w, d, walls, h=6):
    """A room of w x d; walls: {the middle of a module along the back wall: another module}."""
    s = Live([-2, -2, -2], [w + 2, h + 3, d + 2], 1280, 720, day=.0); s.title = ''
    s.fill(-1, -1, -1, w + 1, h + 1, d + 1, 'deepslate_tiles'); s.fill(0, 0, 0, w, h, d)
    for i in range(w // 3):
        x = i * 3 + 1.5
        if x in walls: s.fill(int(x - 1.5), 1, -1, int(x + 1.5), 4, 0)
        else: s.thing('q_wall', (x, 0, .5), 0, free=1, g=0)
        for z in range(d // 3): s.thing('q_floor', (x, 0, z * 3 + 1.5), 0, free=1, g=0); s.thing('q_ceiling', (x, h - .03, z * 3 + 1.5), 0, free=1, g=0)
    for z in range(d // 3): s.thing('q_wall', (.5, 0, z * 3 + 1.5), 90, free=1, g=0); s.thing('q_wall', (w - .5, 0, z * 3 + 1.5), -90, free=1, g=0)
    return s


def soft(t, a, b, over=.05):
    """It arrives, goes a little past and comes to rest: what hangs in a field."""
    x = go(t, a, b)
    return x + (over * math.exp(-(t - b) * 3.2) * sin((t - b) * 300) if t > b else 0)


# ------------------------------------------------------------------------------------------------ one: a rifle out of the wall
KEPT = ['plasma_launcher', 'electric_rifle', 'drill']
MID = {'quantum_saber': [0, 3.5, 0], 'plasma_launcher': [0, 0, 4.5], 'electric_rifle': [0, -.5, 2], 'chainsaw': [0, 0, 3], 'drill': [0, 0, 4]}


def hang(put, m, at, turn, size=.75, mid=None, **k): put(m, at, 0, turn=turn, mid=mid or MID[m], size=size, free=1, key=LIT, **k)


def palm(you, yaw, arm):
    """Where the right hand is of one who stands there, his arm so far up."""
    f, k = (sin(yaw), 0, cos(yaw)), S / 16
    r = (-f[2], 0, f[0])
    return [you[0] + (r[0] * 5.5 + f[0] * 10 * sin(arm)) * k, (22 - 10 * cos(arm)) * k, you[2] + (r[2] * 5.5 + f[2] * 10 * sin(arm)) * k]


@functools.lru_cache(None)
def skin(item, size, mid):
    """Points all over the boxes of a thing, half a pixel apart or less, as it hangs by mid."""
    out = []
    for l in open(os.path.join(OUT, 'assets', item + '.pieces')):
        c = [float(x) for x in l.split()[4:10]]
        g = np.meshgrid(*[np.linspace(c[k] - c[k + 3], c[k] + c[k + 3], int(c[k + 3] * 2 * size / .45) + 2) for k in range(3)], indexing='ij')
        p = np.stack([x.ravel() for x in g], 1); out.append((p - np.array(mid)) * size)
    return np.vstack(out)


def turned_up(item, size, pitch, mid):
    """The same points while it is turned: across, up, along."""
    p = skin(item, size, tuple(mid)); return np.stack([p[:, 0], p[:, 1] * cos(pitch) - p[:, 2] * sin(pitch), p[:, 1] * sin(pitch) + p[:, 2] * cos(pitch)], 1)


@functools.lru_cache(None)
def below(item, size, pitch, mid):
    """How far down a thing reaches over its ring, pixels."""
    p = turned_up(item, size, pitch, mid); return float(-p[np.hypot(p[:, 0], p[:, 2]) < 6.2][:, 1].min())


@functools.lru_cache(None)
def coil(): return [field.trace(r, .3, [(4.2, 0, 1)], l, 14) for r, l in ((1.3, 13), (2.4, 12))]


LEDGE = (Q.SEAM + 1.5 + .7) / 16                                # where the small rings rest
GAP = 1.1                                                       # between a ring and what floats over it, pixels


def tray(put, at, glow=.5):
    put('q_tray', at, 0, free=1, drop='l', key=LIT); put('q_tray', at, 0, free=1, only='l', glow=glow)


def take():
    N, HY = 13.5, 42.5 / 16                                     # the middle of the wall that opens; how high the things hang
    s = room(18, 12, {N})
    C2 = (5.5, 0, 6.0)
    s.thing('q_eye', (C2[0], 5.95, C2[2]), 0, free=1, g=1); s.thing('q_sky', (C2[0], 5.95, C2[2]), 0, free=1, g=1); s.thing('q_base', (C2[0], 0, C2[2]), 0, free=1, g=1)
    you, yaw = (11.9, 0, 5.7), 155
    O, LIFTS, OUT_, AT, HELD, HOME, E = 1.0, 1.75, 2.6, 4.2, 4.95, 6.3, 7.8     # open; it lifts; it is out; it waits at the hand; it is held; the ring is home; the end
    hold = lambda t: 58 * go(t, AT - .8, AT + .1) - 12 * go(t, HELD + .2, HELD + 1.0)
    f, r = (sin(yaw), 0, cos(yaw)), (-cos(yaw), 0, sin(yaw))
    wait = add(add(palm(you, yaw, 58), f, .30), [0, .10, 0])    # a hand's breadth before the hand: you take it, it is not pressed on you

    def way(t):
        """The rifle on its way: first up, straight out, then over to you; each on its own clock, all of them there at once."""
        return [track(t, (0, N), (OUT_ - .25, N), (AT, wait[0])), HY + .11 * go(t, LIFTS, LIFTS + .5) + (wait[1] - HY - .11) * go(t, OUT_ + .1, AT), track(t, (0, -.06), (LIFTS + .25, -.06), (OUT_ + .15, 1.55), (AT, wait[2])) if t < OUT_ + .15 else 1.55 + (wait[2] - 1.55) * go(t, OUT_ - .1, AT)]

    def live(t, put):
        shut = go(t, .6, O + .55) * (1 - go(t, HOME + .15, HOME + 1.0)); off = go(t, .3, .62) * (1 - go(t, HOME + 1.0, HOME + 1.25))
        put('q_niche', (N, 0, .5), 0, {'shut': [0, SHUT[1] * shut, SHUT[2] * off]}, free=1, g=0)
        lvl = go(t, OUT_, AT - .1); pitch = -90 + 90 * lvl
        grip = go(t, AT + .35, HELD); q = add(way(t), [0, .012 * sin(t * 150) * (1 - grip), 0]); m = [c * (1 - grip) for c in MID['electric_rifle']]
        for i, n in enumerate(KEPT):
            x = N + Q.HOOKS[i] / 16; at = (x, HY + .02 * sin(t * 60 + i * 70) * (1 if i != 1 or t < LIFTS else 0), -.06)
            if i == 1: continue
            hang(put, n, at, [-90, 90, 0]); tray(put, (x, LEDGE, -.06))
        # the ring goes first by a hair, the rifle comes after; the gap between them stays
        u = back(t, LIFTS - .3, LIFTS, AT, HELD)
        down = (below('electric_rifle', .75, round(pitch, 1), tuple(MID['electric_rifle'])) + GAP + .6) / 16
        ring = add(way(t + .04), [0, -down, 0])
        if t < LIFTS + .5: ring[1] = max(ring[1], LEDGE)
        ring[1] -= .28 * go(t, AT + .3, HELD - .1)               # you have it: the ring lets go downwards
        h = go(t, HELD, HOME)                                   # and home again by itself: aside first, then up, so that it never meets what you hold
        if h > 0: ring = [ring[0] + .75 * go(h, 0, .3) * (1 - go(h, .4, .85)) + (N - ring[0]) * go(h, .1, .8), ring[1] + (LEDGE + .25 - ring[1]) * go(h, .2, .75) - .25 * go(h, .8, 1), ring[2] + (-.06 - ring[2]) * go(h, .15, .9)]
        tray(put, ring, .35 + .65 * u)
        p = palm(you, yaw, hold(t)); end = mix(q, p, grip)
        hang(put, 'electric_rifle', end, [pitch + 6 * go(t, HELD + .2, HELD + 1.0), 90 + (yaw - 90) * lvl, 0], .75 + .1 * grip, mid=m)
        take.now = dict(ring=ring, strong=u, at=end, pitch=pitch + 6 * go(t, HELD + .2, HELD + 1.0), yaw=90 + (yaw - 90) * lvl, size=.75 + .1 * grip, mid=m)
        b = {'shoulder_r': [-hold(t), 0, 0], 'head': [track(t, (0, -8), (OUT_, -8), (AT, 16), (HELD + .3, 16), (E, 0)), track(t, (0, 12), (OUT_, 12), (AT, -6), (E, 0)), 0]}
        for n, k in (('player', {}), ('suit_quantum', dict(only=LINING.replace('lining_head,', '')))): put(n, you, yaw, size=S, free=1, body=b, key=LIT, **k)
        at = (C2[0], (1 + LIFT + .3 * sin(t * 65)) / 16, C2[2])  # the suit of the next bay hangs there
        put('suit_quantum', at, 0, size=S, free=1, drop=LINING, key=KEY(1))
        for y in (1, HIGH): put('q_halo', (C2[0], y / 16, C2[2]), 0, free=1, key=[.61, 0, 1, .15, .3, .35, .3, 1, .30], glow=.6)

    def extra(t, e):
        keep = C[:]; BAY.C = C2; g = bottle(1, HIGH, e[0], .06); BAY.C = keep
        k = take.now                                            # the lines of one coil alone: they open upwards, round what floats there
        if k['strong'] > .02:
            for n in range(12):
                l = coil()[n % 2]; a = 30 * n + 15
                p = [[k['ring'][0] + r / 16 * sin(a), k['ring'][1] + y / 16, k['ring'][2] + r / 16 * cos(a)] for r, y in l]
                v = lambda i: .30 * k['strong'] * math.sin(math.pi * (1 - i / (len(p) - 1)) ** .7)
                for i in range(len(p) - 1): g += streak(p[i], p[i + 1], .006, e[0], ICE, v(i), v(i + 1))
        for a, x0, x1 in ((.05, 8, N), (HOME + 1.0, N, 8)):     # the seam carries the call to the wall that opens, and the word that it is shut
            if a < t < a + 1.05:
                q = go(t, a, a + .7); x = x0 + (x1 - x0) * q; d = 1 if x1 > x0 else -1
                g += streak([x - .9 * d, 27 / 16, 1.04], [x + .6 * d, 27 / 16, 1.04], .09, e[0], WHITE, 0, .9 * (1 - go(t, a + .65, a + 1.05)))
        return dict(level=[1, 1], glows=[[round(c, 4) for c in q] for q in g], rims=[[C2[0], HIGH / 16, C2[2], 1.45, 1.5, .2, *ICE]])
    s.live, s.extra = live, extra
    s.eye = lambda t: (track(t, (0, [16.6, 2.1, 7.9]), (OUT_, [16.5, 2.1, 7.6]), (AT + .3, [15.3, 1.7, 7.4]), (E, [15.9, 1.95, 8.2])), track(t, (0, [12.5, 2.0, 3.4]), (OUT_, [12.5, 2.05, 3.2]), (AT + .3, [12.0, 1.3, 4.7]), (E, [11.9, 1.7, 3.9])), track(t, (0, 55), (OUT_, 53), (AT + .3, 51), (E, 56)))
    s.secs = E
    return s


def near():
    """Measures take(): the nearest that ring and rifle come to each other, pixels, and when; from the lift to the end, both as the solid things they are."""
    s = take(); l = []
    for i in range(int(s.secs * 30)):
        s.live(i / 30, lambda *a, **k: None); k = take.now
        p = turned_up('electric_rifle', k['size'], k['pitch'], k['mid']); y_ = math.radians(k['yaw'])
        d = [(a - b) * 16 for a, b in zip(k['at'], k['ring'])]
        x, z = p[:, 0] * math.cos(y_) + p[:, 2] * math.sin(y_) + d[0], -p[:, 0] * math.sin(y_) + p[:, 2] * math.cos(y_) + d[2]
        r, y = np.hypot(x, z), p[:, 1] + d[1]
        l.append((round(float(np.hypot(np.maximum(np.maximum(3.4 - r, r - 4.9 / math.cos(math.radians(11.25))), 0), np.maximum(abs(y) - .6, 0)).min()), 2), round(i / 30, 2)))
    return sorted(l)[:4]


# ------------------------------------------------------------------------------------------------ two: the hall
def contours(f, n, levels, R):
    """The lines of equal height of f on a round plate of radius R: (level, a, b) in the plane."""
    out = []; h = 2 * R / n
    v = [[f(-R + i * h, -R + j * h) for i in range(n + 1)] for j in range(n + 1)]
    for l, z in enumerate(levels):
        for j in range(n):
            for i in range(n):
                c = [(i, j), (i + 1, j), (i + 1, j + 1), (i, j + 1)]; p = []
                for (a, b), (c_, d) in zip(c, c[1:] + c[:1]):
                    s, t = v[b][a], v[d][c_]
                    if (s < z) != (t < z): w = (z - s) / (t - s); p.append((-R + (a + (c_ - a) * w) * h, -R + (b + (d - b) * w) * h))
                for a, b in zip(p[::2], p[1::2]):
                    if max(math.hypot(*a), math.hypot(*b)) < R: out.append((l, a, b))
    return out


def land(x, z):
    g = lambda a, b, r, k: k * math.exp(-((x - a) ** 2 + (z - b) ** 2) / r ** 2)
    return g(-.35, -.3, .42, 1.0) + g(.45, -.1, .36, .74) + g(.05, .5, .34, .46) + g(-.7, .35, .3, .4) + .05 * math.sin(7 * x + 2) * math.cos(6 * z)


def hall():
    M = (14.0, 0, 14.0); A = Q.APO
    s = Live([-2, -2, -2], [30, 14, 30], 1280, 720, day=.0); s.title = ''
    s.fill(-1, -1, -1, 29, 13, 29, 'deepslate_tiles'); s.fill(0, 0, 0, 28, 12, 28)
    spot = lambda a, r, side=0.0: (M[0] + r * sin(a) + side * cos(a), 0, M[2] + r * cos(a) - side * sin(a))
    NICHES = []
    for k in range(8):
        a = 45 * k
        for side in (-3, 0, 3):
            if k == 0 and side == 0: continue                   # the way in
            if k in (3, 4, 5) and side: NICHES.append((spot(a, A + .5, side), a + 180, k)); continue
            s.thing('q_wall', spot(a, A + .5, side), a + 180, free=1, g=0)
        s.thing('q_corner', spot(a + 22.5, (A + .5) / math.cos(math.radians(22.5))), a + 202.5, free=1, g=0)
    s.thing('q_paving', M, 0, free=1, size=Q.WIDE, g=0)
    s.thing('q_dome', (M[0], 6, M[2]), 0, free=1, size=Q.WIDE, g=1)
    s.thing('q_eye', (M[0], 9.5, M[2]), 0, free=1, g=1, size=1.1); s.thing('q_sky', (M[0], 9.5, M[2]), 0, free=1, g=1, size=1.1)
    R = 7.5
    #: the far one first, then in pairs towards the way in
    BAYS = [(spot(45 * k, R), 45 * k + 180, abs(4 - k), 'quantum' if k % 2 == 0 else 'nano') for k in range(1, 8)]
    for at, yaw, n, kind in BAYS: s.thing('q_base', at, yaw, free=1, g=0)
    E = 11.0; s.secs = E
    TOUCH, FIRST, STEP, OPEN_ = .8, 1.7, .5, 6.0
    begin = lambda n: FIRST + STEP * n
    ring_y = lambda u: LOW + (HIGH - LOW) * go(u, .75, 2.9)
    lift = lambda u, k: LIFT * soft(u, .9, 2.5, .04) + .3 * sin(u * 62 + k * 50) * go(u, 2.5, 3.5)
    lines_ = contours(land, 26, [.12, .25, .4, .56, .74, .92], .98)

    def live(t, put):
        rise = 1.5 * soft(t, TOUCH, TOUCH + .9, .05)
        put('q_table', M, 0, {'top': [0, rise - 1.5, 0]}, free=1, key=LIT, glow=.15 + .85 * go(t, TOUCH, TOUCH + .6))
        for i, (at, yaw, n, kind) in enumerate(BAYS):
            u = t - begin(n); p = go(u, .2, .7); y = ring_y(u)
            k = [.50 * (.35 + .65 * p) + .08, 0, 1, .15, .3 * p, .35, .3, 1, .28 * p]
            put('q_halo', (at[0], 1 / 16, at[2]), yaw, free=1, key=k, glow=.1 + .7 * p); put('q_halo', (at[0], y / 16, at[2]), yaw, free=1, key=k, glow=.1 + .8 * p)
            put('suit_' + kind, (at[0], (1 + lift(u, i)) / 16, at[2]), yaw, size=S, free=1, drop=LINING, key=KEY(.35 + .65 * p), glow=.1 + .9 * go(u, 1.7, 2.3))
        for at, yaw, k in NICHES:
            a = OPEN_ + .35 * abs(4 - k)
            put('q_niche', at, yaw, {'shut': [0, SHUT[1] * go(t, a + .25, a + 1.1), SHUT[2] * go(t, a, a + .3)]}, free=1, g=0)
            if t > a:
                for i, m in enumerate(KEPT):
                    x, z = Q.HOOKS[i] / 16, -.56
                    u, v = at[0] + x * cos(yaw) + z * sin(yaw), at[2] - x * sin(yaw) + z * cos(yaw)
                    hang(put, m, (u, 42.5 / 16 + .02 * sin(t * 60 + i * 70), v), [-90, yaw + 90, 0]); tray(put, (u, LEDGE, v))
        up = 50 * back(t, .15, TOUCH, TOUCH + .9, TOUCH + 1.9)
        at = spot(52, 2.2)                                      # beside the line from the way in to the first bay: nobody stands in front of it
        b = {'shoulder_r': [-up, 0, 0], 'head': [track(t, (0, 14), (2.2, 14), (3.4, -4), (E, -4)), track(t, (0, 0), (4.2, 0), (5.6, 24), (7.4, 24), (9.0, -14), (E, -14)), 0]}
        for m, k in (('player', {}), ('suit_quantum', dict(only=LINING.replace('lining_head,', '')))): put(m, at, 52 + 180, size=S, free=1, body=b, key=LIT, **k)

    def extra(t, e):
        g, rims = [], []
        for l, a, b in lines_:                                  # the land comes up out of the ring, line by line
            v = go(t, TOUCH + .35 + .16 * l, TOUCH + .9 + .16 * l)
            if v > .01:
                y = 15.4 / 16 + (.05 + .085 * l) * v
                g += streak([M[0] + a[0] * 1.12, y, M[2] + a[1] * 1.12], [M[0] + b[0] * 1.12, y, M[2] + b[1] * 1.12], .013, e[0], ICE, (.5 + .1 * l) * v, (.5 + .1 * l) * v)
        keep = C[:]
        for i, (at, yaw, n, kind) in enumerate(BAYS):
            u = t - begin(n); d = unit(sub(at, M))
            if 0 < u < 1.2:                                     # what the bay needs comes to it from the middle
                q = go(u, 0, .6); a, b = 1.4 + 4.2 * max(0, q - .35) / .65, 1.4 + 4.2 * q
                for o in (-1, 1):
                    x = o * 1.6 * Q.WIDE / 16; c = [M[0] + x * d[2], .03, M[2] - x * d[0]]
                    g += streak(add(c, d, a), add(c, d, b), .05, e[0], WHITE, .1, .9 * (1 - go(u, .6, 1.2)))
            p = go(u, .2, .7)
            if p > 0:
                rims.append([at[0], ring_y(u) / 16, at[2], 1.45, 1.6, .22 * p, *ICE])
                BAY.C = at; g += bottle(1, ring_y(u), e[0], .05 * go(u, 1.4, 2.6) * (1 + 1.2 * back(u, 1.4, 2.0, 2.6, 3.6)), count=14, steps=11, r=.011)
        BAY.C = keep
        v = .46 + .54 * go(t, FIRST, FIRST + 2.6)
        return dict(level=[v, .40 + .60 * go(t, FIRST + .4, FIRST + 3.0)], glows=[[round(c, 4) for c in q] for q in g], rims=rims)
    s.live, s.extra = live, extra
    s.eye = lambda t: (track(t, (0, [14, 2.1, 19.6]), (5.8, [14, 2.35, 22.6]), (E, [14, 4.5, 24.4])), track(t, (0, [14, 1.45, 12]), (5.8, [14, 2.2, 11]), (E, [14, 2.35, 12.2])), track(t, (0, 52), (5.8, 62), (E, 70)))
    return s


CLIPS = {'take': take, 'hall': hall}

if __name__ == '__main__':
    what = sys.argv[1:] or ['near']
    if what[0] == 'near': print(near())
    elif what[0] == 'film':
        for n in what[1:] or CLIPS: s = CLIPS[n](); s.film('calm_' + n, s.secs, w=1280, h=720)
    else:
        s = CLIPS[what[1]]()
        for t in map(float, what[2:]): s.still('%s_%04d' % (what[1], round(t * 100)), t)
        s.draw('calm_' + what[1], os.path.join(OUT, 'calm'))
