"""PROJECT BASTION, the calm look: the wall that opens, the arm, the gun, the hall. python3 tools/bastion/scenes/calm.py [try NAME t...| film NAME | look]"""
import importlib.util, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bay as BAY
from bay import *

spec = importlib.util.spec_from_file_location('calm_parts', os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'calm.py')); Q = importlib.util.module_from_spec(spec); spec.loader.exec_module(Q)
DIM = Q.LINKS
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


def upright(put, m, at, yaw, size=.75, mid=None, **k): put(m, at, 0, turn=[-90, yaw, 0], size=size, free=1, key=LIT, **({'mid': mid} if mid else {}), **k)


def soft(t, a, b, over=.05):
    """It arrives, goes a little past and comes to rest: what hangs in a field."""
    x = go(t, a, b)
    return x + (over * math.exp(-(t - b) * 3.2) * sin((t - b) * 300) if t > b else 0)


# ------------------------------------------------------------------------------------------------ one: a rifle out of the wall
KEPT = ['plasma_launcher', 'electric_rifle', 'drill']
MID = {'quantum_saber': [0, 3.5, 0], 'plasma_launcher': [0, 0, 4.5], 'electric_rifle': [0, 1, 3.8], 'chainsaw': [0, 0, 3], 'drill': [0, 0, 4]}


def hang(put, m, at, turn, size=.75, mid=None, **k): put(m, at, 0, turn=turn, mid=mid or MID[m], size=size, free=1, key=LIT, **k)


def palm(you, yaw, arm):
    """Where the right hand is of one who stands there, his arm so far up."""
    f, k = (sin(yaw), 0, cos(yaw)), S / 16
    r = (-f[2], 0, f[0])
    return [you[0] + (r[0] * 5.5 + f[0] * 10 * sin(arm)) * k, (22 - 10 * cos(arm)) * k, you[2] + (r[2] * 5.5 + f[2] * 10 * sin(arm)) * k]


#: how far each finger stands out for the rifle: as its shape wants it, never nearer than a third of a pixel (apart() measures that)
SPREAD = ((0, .4), (135, 2.5), (225, 2.5))                     # the single one from below, where there is room in front of the battery; the others over it


def apart(item='electric_rifle', size=.75):
    """The gap between each finger and what hangs between them, pixels. The thing lies across the fingers: its x runs along them."""
    boxes = [[float(c) for c in l.split()[4:10]] for l in open(os.path.join(OUT, 'assets', item + '.pieces'))]
    m, out = MID[item], []
    for a, r in SPREAD:
        near = 99
        for i in range(17):
            for j in range(14):
                u, v = -.8 + .1 * i, 3.5 + r + .1 * j
                for s in (1, -1):                               # which way round the hand holds it does not matter
                    y, z = u * sin(a) - v * cos(a), s * (v * sin(a) + u * cos(a))
                    for b in boxes:
                        d = [abs(y - (b[1] - m[1]) * size) - b[4] * size, abs(z - (b[2] - m[2]) * size) - b[5] * size]
                        near = min(near, max(d) if max(d) < 0 else math.hypot(max(d[0], 0), max(d[1], 0)))
        out.append(round(near, 2))
    return out


def take():
    N = 13.5                                                    # the middle of the wall that opens
    s = room(18, 12, {N})
    C2 = (5.0, 0, 4.6)
    s.thing('q_eye', (C2[0], 5.95, C2[2]), 0, free=1, g=1); s.thing('q_sky', (C2[0], 5.95, C2[2]), 0, free=1, g=1); s.thing('q_seat', (C2[0], 0, C2[2]), 0, free=1, g=1)
    F, HY = (N, 0, 3.3), 42.5 / 16
    you, yaw = (11.7, 0, 7.0), 155
    O, G, L, H, E = 1.0, 2.6, 3.2, 5.9, 8.2                     # the wall is open; the fingers are round it; it leaves; it is at the hand; the end
    far = F[2] + .06                                            # from the foot to where the rifle hangs

    def where(t):
        """Round its own foot: heading, how far out, how high."""
        h = track(t, (0, 200), (1.4, 200), (G - .3, 180), (L + .55, 180), (H, 337), (H + .8, 337), (E - .2, 300), (E + 1, 300))
        r = track(t, (0, 1.5), (1.4, 1.5), (G, far), (L, far), (L + .9, 2.1), (H - .8, 2.2), (H, 2.75), (H + .5, 2.75), (E - .2, 1.7), (E + 1, 1.7))
        y = track(t, (0, 2.3), (1.0, 2.3), (G - .2, HY), (L, HY), (L + .9, HY + .12), (H, 1.42), (H + .5, 1.42), (E - .2, 2.3), (E + 1, 2.3))
        return [F[0] + r * sin(h), y, F[2] + r * cos(h)], h

    def live(t, put):
        put('q_niche', (N, 0, .5), 0, {'shut': [0, SHUT[1] * go(t, .6, O + .55), SHUT[2] * go(t, .3, .62)]}, free=1, g=0)
        to, h = where(t)
        down = track(t, (0, 0), (L + .6, 0), (H - .4, -.2), (E, -.2))
        lvl = lambda u: go(u, L + .5, H - .5)
        p = reach(F, 0, to, (sin(h), down, cos(h)), 0, roll=270 + 90 * lvl(t), dim=DIM)
        wide = track(t, (0, 1.2), (G - .1, 1.2), (G + .35, 0), (H + .25, 0), (H + .6, 1.5), (E, 1.5))
        if p:
            for k, (a, r) in enumerate(SPREAD): p['f%d' % k] = [(r + wide) * sin(a), 0, (r + wide) * cos(a)]
            p.pop('jaw_l', 0); p.pop('jaw_r', 0)
        else: easy.lost = getattr(easy, 'lost', 0) + 1; print('out of reach', t)
        put('q_arm', F, 0, p or {}, free=1, key=LIT)
        up = 58 * go(t, H - .7, H + .1)
        for i, m in enumerate(KEPT):
            at = (N + Q.HOOKS[i] / 16, HY + .02 * sin(t * 60 + i * 70), -.06)
            if i != 1: hang(put, m, at, [-90, 90, 0]); continue
            # the one that is taken: it comes after the hand a little late; the hand turns it level, across, as one hands a thing to somebody
            u = t - .05
            q, hq = where(u) if u > L else (at, 180)
            f = go(t, H + .2, H + .95)
            hang(put, m, mix(q, palm(you, yaw, up), f), [-90 + 90 * lvl(u), (hq - 90) * (1 - f) + yaw * f, 0], .75 + .1 * f, mid=[c * (1 - f) for c in MID[m]])
        b = {'shoulder_r': [-up, 0, 0], 'head': [0, track(t, (0, 18), (L, 18), (H, -6), (E, 0)), 0]}
        for m, k in (('player', {}), ('suit_quantum', dict(only=LINING.replace('lining_head,', '')))): put(m, you, yaw, size=S, free=1, body=b, key=LIT, **k)
        at = (C2[0], (1 + LIFT + .3 * sin(t * 65)) / 16, C2[2])      # the suit of the next bay hangs there
        put('suit_quantum', at, 0, size=S, free=1, drop=LINING, key=KEY(1))
        for y in (1, HIGH): put('q_halo', (C2[0], y / 16, C2[2]), 0, free=1, key=[.61, 0, 1, .15, .3, .35, .3, 1, .30], glow=.6)

    def extra(t, e):
        keep = C[:]; BAY.C = C2; g = bottle(1, HIGH, e[0], .06); BAY.C = keep
        if .05 < t < 1.1:                                       # the seam carries the call to the wall that opens
            q = go(t, .05, .75); x = 8 + (N - 8) * q; g += streak([x - .9, 27 / 16, 1.04], [x + .6, 27 / 16, 1.04], .09, e[0], WHITE, 0, .9 * (1 - go(t, .7, 1.1)))
        return dict(level=[1, 1], glows=[[round(c, 4) for c in q] for q in g], rims=[[C2[0], HIGH / 16, C2[2], 1.45, 1.5, .2, *ICE]])
    s.live, s.extra, s.where = live, extra, where
    s.eye = lambda t: (track(t, (0, [16.6, 2.15, 6.4]), (3.2, [16.6, 2.15, 5.5]), (E, [15.6, 1.9, 9.6])), track(t, (0, [12.6, 2.0, 2.2]), (L, [12.6, 2.05, 2.0]), (H, [11.8, 1.6, 4.6]), (E, [11.2, 1.5, 5.2])), 58)
    s.secs = E
    return s


# ------------------------------------------------------------------------------------------------ two: the pillar becomes a gun
def fire():
    s = Live([-3, -3, -3], [28, 14, 20], 1280, 720, day=.44); s.title = ''; s.back = dict(top='0e1420', low='4d5f78')
    s.fill(0, -1, 0, 24, 0, 18, 'deepslate_tiles')
    for x in range(8):
        for z in range(6): s.thing('q_floor', (x * 3 + 1.5, 0, z * 3 + 1.5), 0, free=1)
        s.thing('q_parapet', (x * 3 + 1.5, 0, .5), 0, free=1)
    for z in range(1, 7): s.thing('q_parapet', (.5, 0, z * 3 - .5), 90, free=1)
    P = (9, 0, 6); YAW = 68; E = 9.6
    UP, TILT, PART, LOAD, HOT, SHOT, BACK, REST = .7, 1.2, 2.1, 3.3, 4.3, 4.75, 6.2, 8.9
    s.secs = E
    slide = lambda k, t: soft(t, PART + .1 * (4 - k), PART + .75 + .1 * (4 - k), .03) * (1 - go(t, BACK + .1 * k, BACK + .8 + .1 * k))

    def pose(t):
        w = go(t, UP, PART + .25) * (1 - go(t, BACK + .7, REST - .2))
        rise = soft(t, .35, UP + .9, .04) * (1 - go(t, BACK + 1.2, REST))
        kick = 0 if t < SHOT else 9 * min(1, (t - SHOT) / .05) * math.exp(-max(0, t - SHOT - .05) * 2.6) * cos(min(90, (t - SHOT) * 70))
        gap = 1.9 * go(t, PART - .1, PART + .6) * (1 - go(t, BACK, BACK + .6))
        bob = .35 * sin(t * 70)
        return dict(yaw=YAW * go(t, UP, PART + .3) * (1 - go(t, BACK + .6, REST - .3)), tilt=(90 - 11) * w, rise=7 * rise + bob, kick=kick, gap=gap)

    def along(t):
        """A point on its axis: so many pixels from its middle, towards the muzzle."""
        q = pose(t); a = 90 - q['tilt']
        d = [sin(q['yaw']) * cos(a), sin(a), cos(q['yaw']) * cos(a)]
        o = [P[0], P[1] + (Q.GUN + q['rise']) / 16, P[2]]
        return (lambda y: add(o, d, (y - Q.GUN - q['kick']) / 16)), d

    def live(t, put):
        q = pose(t); a = math.radians(q['tilt'])
        g = {'turret': [0, 0, 0, 0, q['yaw'], 0], 'gun': [0, q['rise'] - q['kick'] * math.cos(a), -q['kick'] * math.sin(a), q['tilt'], 0, 0], 'rail_a': [0, 0, -q['gap']], 'rail_b': [0, 0, q['gap']]}
        for k in range(5): g['c%d' % k] = [0, (14.5 + 7.4 * k - 11 - 2.2 * k) * slide(k, t), 0]
        put('q_gun', P, 0, g, free=1, key=LIT, drop=','.join('g%d' % k for k in range(5)))
        for k in range(5):                                      # the coils take their turn, from the breech on; then all of them are dark for a moment
            v = .16 + .84 * back(t, LOAD + .16 * k, LOAD + .16 * k + .2, HOT, HOT + .12)
            if t >= SHOT: v = max(.16, math.exp(-abs(t - SHOT - .018 * k) * 5))
            put('q_gun', P, 0, g, free=1, only='g%d' % k, glow=v)
        put('player', (6.9, 0, 5.0), 62, size=S, free=1, key=[.5, 0, 1, .2, .3, .4, .3, 1, .25])

    def extra(t, e):
        eye, g = e[0], []
        at, d = along(t); tip = 57
        load = go(t, LOAD, HOT) * (1 - go(t, HOT, HOT + .14))
        if t < SHOT:
            if load > 0:
                for k in range(5):
                    v = back(t, LOAD + .16 * k, LOAD + .16 * k + .2, HOT, HOT + .12); g += flare(at(14.5 + 7.4 * k), .62, eye, ION, .10 * v, 16)
                g += streak(at(9), at(9 + 48 * load), .05 + .05 * load, eye, ION, .2 * load, .55 * load)
        else:
            u = t - SHOT; v = math.exp(-u * 6.5); m = at(tip + 2)
            if u < .7:
                far = add(m, d, 34)
                g += streak(at(10), m, .10 * v + .02, eye, ION, .2 * v, .8 * v) + streak(m, far, .20 * v + .03, eye, ION, .6 * v, .5 * v) + streak(m, far, .06, eye, (1, 1, 1), .9 * v, .9 * v)
                g += flare(m, .6 * v + .15, eye, ION, .4 * v, 16)
                # two rings of light run ahead: what the shot pushes before it, thinner and wider
                f, r = unit(cross(d, [0, 1, 0])), 0; h = cross(f, d)
                for n, z in enumerate((9, 24)):
                    w = math.exp(-u * 5) * (1 if u > .02 * n else 0); R = (.45 + .25 * n) + u * (1.5 + .6 * n); c = add(at(tip), d, z / 16 + u * 1.2)
                    pts = [add(add(c, f, R * cos(a)), h, R * sin(a)) for a in range(0, 361, 15)]
                    for p, q_ in zip(pts, pts[1:]): g += streak(p, q_, .035, eye, ICE, .6 * w, .6 * w)
        move = max(back(t, .4, 1.0, PART, PART + .8), back(t, BACK, BACK + .5, REST - .3, REST))
        q = pose(t)
        return dict(glows=[[round(c, 4) for c in q_] for q_ in g], rims=[[P[0], 5 / 16, P[2], .35, 1.3, .25 + .5 * move, *ICE]] + ([[*at(tip), .05, 5.5, 1.1 * math.exp(-(t - SHOT) * 7), *ICE]] if SHOT <= t < SHOT + .6 else []))
    s.live, s.extra = live, extra

    def eye(t):
        k = math.exp(-(t - SHOT) * 9) * .06 if t >= SHOT else 0
        j = [k * sin(t * 4100), k * sin(t * 5300 + 40), 0]
        return add(track(t, (0, [8.6, 1.7, 12.4]), (PART + .4, [10.6, 1.25, 12.2]), (BACK, [10.9, 1.2, 12.0]), (E, [9.2, 1.6, 12.6])), j), add(track(t, (0, [8.9, 1.95, 6]), (PART + .4, [10.2, 2.05, 6.4]), (BACK, [10.3, 2.05, 6.4]), (E, [9.0, 1.9, 6])), j), 50
    s.eye = eye
    return s


# ------------------------------------------------------------------------------------------------ three: the hall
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
                    hang(put, m, (at[0] + x * cos(yaw) + z * sin(yaw), 42.5 / 16 + .02 * sin(t * 60 + i * 70), at[2] - x * sin(yaw) + z * cos(yaw)), [-90, yaw + 90, 0])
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


def look():
    """The parts by themselves."""
    s = Live([-3, -2, -4], [19, 9, 12], 1280, 720, day=1.0); s.title = ''; s.fill(-3, -1, -4, 19, 0, 12, 'smooth_stone')
    def arms(put):
        p = reach((3, 0, 1), 0, (3.2, 1.6, 3.6), (0, -.5, 1), 0, dim=DIM); put('q_arm', (3, 0, 1), 0, p, key=LIT)
    def guns(put):
        put('q_gun', (9, 0, 1), 0, key=LIT)
        put('q_gun', (12.5, 0, 1), 65, {'gun': [0, 6, 0, 82, 0, 0], 'rail_a': [0, 0, -2.2], 'rail_b': [0, 0, 2.2], **{'c%d' % k: [0, 15 + 7 * k - 11 - 2.2 * k, 0] for k in range(5)}}, key=LIT)
    view(s, 'arm', [6.4, 2.0, 5.4], [3.1, 1.5, 1.8], 46, arms, top='2a3340', low='8794a6')
    view(s, 'gun', [11.2, 1.9, 7.0], [11.4, 1.7, 1.2], 50, guns, top='2a3340', low='8794a6')
    view(s, 'niche', [3, 2, 7.0], [3, 2.6, 0], 56, lambda put: (put('q_niche', (1.5, 0, .5), 0, free=1), put('q_niche', (4.5, 0, .5), 0, {'shut': [0, 33, -3]}, free=1)), top='2a3340', low='8794a6')
    s.draw('look', os.path.join(OUT, 'calm'))


CLIPS = {'take': take, 'fire': fire, 'hall': hall}

if __name__ == '__main__':
    what = sys.argv[1:] or ['look']
    if what[0] == 'look': look()
    elif what[0] == 'apart': print(apart())
    elif what[0] == 'film':
        for n in what[1:] or CLIPS: s = CLIPS[n](); s.film('calm_' + n, s.secs, w=1280, h=720)
    elif what[0] == 'hand':
        s = take(); e = s.eye
        for n, t, eye in (('grip', 2.97, [15.3, 3.2, 1.7]), ('carry', 5.0, [13.9, 2.7, 5.6]), ('give', 6.0, [14.2, 2.0, 7.4])):
            at, d = s.where(t); s.still('hand_' + n, t, (eye, at, 34))
        s.draw('calm_hand', os.path.join(OUT, 'calm'))
    else:
        s = CLIPS[what[1]]()
        for t in map(float, what[2:]): s.still('%s_%04d' % (what[1], round(t * 100)), t)
        s.draw('calm_' + what[1], os.path.join(OUT, 'calm'))
