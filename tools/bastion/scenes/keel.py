"""
PROJECT BASTION, study 2: the hall is a gun. Suits hang in settings between its ribs; the door at the end is its muzzle.

python3 tools/bastion/scenes/keel.py [names of pictures] [--film]
"""
import math, os, sys
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..'))
from show import *

sin, cos = lambda d: math.sin(math.radians(d)), lambda d: math.cos(math.radians(d))
STEP, N, X = 6, 6, .5                                           # blocks between two ribs, ribs, the middle of the track
TILT = (-22.5, 0, 22.5, 45, 67.5)
ROOT = (6.35, 1.0)
Z = [3.5 + STEP * i for i in range(N)]
END = Z[-1] + 4
DRUMS = (3, 6)                                                  # where arms hang instead of a suit
KINDS = ['quantum', 'nano', 'eclipse', 'quantum', 'eclipse', 'nano', 'nano', 'quantum', 'eclipse', 'quantum']
KEY = [.55, 0, .80, .60, .60, -.75, .45, .48, .35, .75, .45, .48, .25]      # in a setting: from above and in front, and two lights along the edges


def joints():
    p = [ROOT]
    for t in TILT: p.append((p[-1][0] - 3 * sin(t), p[-1][1] + 3 * cos(t)))
    return p


J = joints()
TOP = J[-1][1]


def sheet(a, b, c, d, ka, kb, kc, kd, col=(1, 1, 1)):
    return [*a, *b, *c, *d, *col, ka, kb, kc, kd]


def pool(x, y, z, rx, rz, k, n=6, col=(1, 1, 1)):
    """Light that lies on a floor: strongest in the middle."""
    f = lambda i, j: k * max(0, 1 - math.hypot(i, j)) ** 2
    out = []
    g = [(-1 + 2 * i / n) for i in range(n + 1)]
    for a, b in zip(g, g[1:]):
        for c, d in zip(g, g[1:]):
            q = [(a, d), (b, d), (b, c), (a, c)]
            if max(f(*p) for p in q) <= 0: continue
            out.append(sheet(*[(x + p[0] * rx, y, z + p[1] * rz) for p in q], *[f(*p) for p in q], col=col))
    return out


def fall(x, z, y0, y1, w0, w1, k, axis='x', col=(1, 1, 1)):
    """A sheet of light that falls out of a slit: brightest in its middle and at its top."""
    out = []
    for s in (-1, 1):
        p = lambda w, y: (x + s * w, y, z) if axis == 'x' else (x, y, z + s * w)
        m = (y0 + y1) / 2; wm = (w0 + w1) / 2
        out += [sheet(p(0, m), p(wm, m), p(w0, y0), p(0, y0), k * .42, 0, 0, k, col), sheet(p(0, y1), p(w1, y1), p(wm, m), p(0, m), 0, 0, 0, k * .42, col)]
    return out


def hall(day=1.0, gate=True, w=1280, h=720, ss=3):
    s = Live([-13, -2, -3], [14, 16, int(END) + 26], w, h, day=day, ss=ss)
    z1 = int(END)
    s.room(-8, 0, 0, 9, 14, z1, 'deepslate_tiles', 'polished_deepslate', 'deepslate_tiles')
    s.fill(-1, -1, 0, 2, 0, z1, 'air'); s.fill(-1, -2, 0, 2, -1, z1, 'deepslate_tiles')
    
    for y in range(0, 10):                                        # the muzzle is round: eight sides
        w = 5 if 1 < y < 7 else 4 if y in (1, 7) else 3
        s.fill(1 - w, y, z1, w, y + 1, z1 + 2)
    s.fill(-1, -1, z1, 2, 0, z1 + 9, 'air')                          # the muzzle
    s.fill(-13, 0, z1 + 2, 14, 16, z1 + 26)
    s.fill(-4, -1, z1 + 1, 5, 0, z1 + 9, 'polished_deepslate'); s.fill(-1, -1, z1, 2, 0, z1 + 9, 'air'); s.fill(-1, -2, z1, 2, -1, z1 + 9, 'deepslate_tiles')
    for i, z in enumerate(Z):
        for a, sg in ((0, 1), (180, -1)):
            s.thing('ribfoot', (X + sg * ROOT[0], 0, z), a)
            for k, t in enumerate(TILT):
                p = J[k]
                s.thing('rib', (X + sg * p[0], p[1], z), 0, turn=[0, a, t])
            s.thing('pole', (X + sg * 2.1, 0, z), a)
            if i < N - 1:
                for k, t in enumerate(TILT):
                    s.thing('hull', (X + sg * J[k][0], J[k][1], z + STEP / 2), 0, turn=[0, a, t])
                    if k in (1, 2, 3, 4): s.thing('stringer', (X + sg * (J[k][0] + .25), J[k][1], z + STEP / 2), a)
        s.thing('vertebra', (X, TOP, z), 0)
        s.light(0, int(TOP) - 2, int(z), 15, i)
        for sg in (1, -1):
            for x, y in ((5, 4), (5, 8), (4, 1)): s.light(sg * x, y, int(z), 15, i)
        if i < N - 1: s.thing('spine', (X, TOP, z + STEP / 2), 0)
    s.thing('spine', (X, TOP, Z[0] - 3), 0)
    for z in range(0, z1, 3):
        for sg in (1, -1):
            for x in (3.25, 6.75): s.thing('deck', (X + sg * x, 0, z + 1.5), 0 if sg > 0 else 180)
    for x in (-5, -2, 1, 4, 7, -8):                               # the bulkhead round the muzzle
        for y in range(0, 14, 3): s.thing('bulk', (x + 1.5, y + 1.5, z1), 0, free=1)
    for z in range(0, z1 + 9): s.thing('track', (X, -1, z + .5), 0, free=1)
    k = 0
    s.bays = []
    for i in range(N - 1):
        for sg, yaw in ((1, -90), (-1, 90)):
            at = (X + sg * 5.3, 0, Z[i] + STEP / 2)
            s.bays.append((at, yaw, KINDS[k % len(KINDS)], i)); k += 1
            p = turned((0, 2, .8), yaw)
            s.d['lights'].append([at[0] + p[0], 2, at[2] + p[2], 14, i])
    return s


def bay(put, b, open_=0.0, turn=0.0, plug=0.0, suit=True, **k):
    """One setting. turn: the bayonet 0..1; open_: the claws 0..1; plug: how far the connector is drawn back."""
    at, yaw, kind, _ = b
    pose = {'lock': [0, 0, 0, 45 * turn, 0, 0, 1], 'plug': [0, 0, -9 * plug]}
    for i, a in enumerate((45, 135, 225, 315)):
        pose['claw%d' % i] = [0, 0, 0, -78 * open_, -cos(a), -sin(a), 0]
    put('prong', at, yaw, pose)
    if suit:
        f = turned((0, 0, .5), yaw)
        put('suit_' + kind, (at[0] + f[0], 1 + .0, at[2] + f[2]), yaw, size=S, free=1, key=KEY, **k)


ARMS = [('quantum_saber', 'y'), ('electric_rifle', 'z'), ('chainsaw', 'z'), ('laser', 'z'), ('drill', 'z'), ('plasma_launcher', 'z'), ('bow', 'y'), ('tactical_rifle', 'z')]


def euler(r):
    """Turned about z, then x, then y: what 'turn' wants, in degrees."""
    d = math.degrees
    return [d(math.asin(max(-1, min(1, -r[1][2])))), d(math.atan2(r[0][2], r[2][2])), d(math.atan2(r[1][0], r[1][1]))]


def drum(put, b, turn=0.0, out=None):
    at, yaw, _, _ = b
    put('drum', at, yaw, {'rotor': [0, 0, 0, turn, 0, 0, 1]})
    for k, (m, ax) in enumerate(ARMS):
        a = 45 * k + turn
        u = (-sin(a), cos(a), 0.0); n = (0, 0, 1.0)
        c = [u[1] * n[2] - u[2] * n[1], u[2] * n[0] - u[0] * n[2], u[0] * n[1] - u[1] * n[0]]      # u x n
        col = (n, c, u) if ax == 'z' else (n, u, [-v for v in c])
        col = [turned(v, yaw) for v in col]
        r = [[col[j][i] for j in range(3)] for i in range(3)]
        p = turned((u[0] * 20 / 16, 0, 3.5 / 16), yaw)
        put(m, (at[0] + p[0], (34 + u[1] * 20) / 16, at[2] + p[2]), yaw, turn=euler(r), size=.78, free=1, mid=MID[m], key=KEY, light=yaw)


MID = {'quantum_saber': (0, 6, 0), 'bow': (0, 0, 0)}
MID.update({m: (0, 0, 3) for m, a in ARMS if a == 'z'})


def lamps(level, z0=0):
    g = []
    for i, z in enumerate(Z):
        v = level[i]
        if v <= 0: continue
        for sg in (1, -1): g += fall(X + sg * 1.2, z, TOP - 1.4, .05, .35, 1.6, .16 * v)
        g += pool(X, .05, z, 5.2, 2.6, .20 * v)
    return g


def still():
    s = hall()
    s.title = ''
    on = (1 << 40) - 1
    leaf = lambda d: {**{'leaf%d' % k: [-d * sin(45 * k), d * cos(45 * k), 0] for k in range(8)}, 'ring': [0, 0, 0, 22.5 if d else 0, 0, 0, 1]}
    def put_all(put, d, skip=()):
        for n, b in enumerate(s.bays):
            if n in DRUMS: drum(put, b)
            elif n not in skip: bay(put, b)
        put('iris', (X, 4.5, END - .1), 180, leaf(d))
    def view(name, eye, at, fov, d=0, fn=None, label=None, **k):
        l = []
        put = lambda m, a, yaw=0, pose=None, **q: s.thing(m, a, yaw, pose, into=l, **q)
        put_all(put, d)
        if fn: fn(put)
        f = s.shot(name, eye, at, fov, label, things=l, glows=lamps([1] * N), **k)
        f['on'] = on
    return s, view


if __name__ == '__main__':
    ask = [x for x in sys.argv[1:] if not x.startswith('--')]
    s, view = still()
    def me(put):
        put('shuttle', (X, 0, 15.5), 0); put('player', (X, 5 / 16, 15.5), 0, size=S, free=1, key=[.30, 0, .9, -.2, .35, 0, .2, 1, .5])
    view('k1', [1.5, .9, 9.4], [.3, 3.3, 24], 66, 50, me)
    view('k2', [1.2, 1.3, 9.2], [-4.6, 2.3, 12.6], 58)
    view('k5', [-1.2, 1.5, 9.4], [5.4, 2.2, 12.7], 58)
    view('k3', [.5, 2.2, 27], [.5, 4.6, END], 78, 0)
    view('k4', [26, 20, -10], [.5, 4, 17], 42, 50, me, cut=None)
    s.d['frames'][-1]['cut'] = [[0, 4.4, 1], [2, .1, -1]]; s.d['frames'][-1]['cam'].update(top='22272d', low='3a424b')
    if ask: s.d['frames'] = [f for f in s.d['frames'] if f['name'] in ask]
    s.draw('keel', os.path.join(OUT, 'keel'))
