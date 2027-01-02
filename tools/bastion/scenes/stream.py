"""
PROJECT BASTION: 流. Small cubes that fly. They come out of the black seam of the wall in ribbons, wind themselves round a thing, pull it out and carry it along, and the
stream changes its shape all the way. Its lines are closed, as those of a field are: up along the thing, back outside, without an end; so it never stops flowing.

python3 tools/bastion/scenes/stream.py [try t... | film | check]
"""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from calm import *

RATE, SUB = 30, 5
SIZE = .70                                                      # of the things in the wall
V = lambda *a: np.array(a, float)


#: how a cube is lit, by the light that runs through it: dark metal, or silver
LOOKS = {'dark': lambda l: [round(.10 + .52 * l, 2), .15, 1, .35, round(.27 + .4 * l, 2), 1, .1, .6, .10], 'silver': lambda l: [round(.20 + .35 * l, 2), .15, 1, .35, .58, 1, .1, .6, .18]}
LOOK = LOOKS[os.environ.get('LOOK', 'dark')]


def ease(x): x = np.clip(x, 0, 1); return x * x * x * (x * (6 * x - 15) + 10)
def key(t, *k): return track(t, *k)


def spline(pts):
    """A smooth way through the points, asked at 0..1."""
    P = np.array(pts, float); P = np.vstack([2 * P[0] - P[1], P, 2 * P[-1] - P[-2]]); n = len(P) - 3
    def at(x):
        x = np.clip(np.asarray(x, float), 0, 1) * n; i = np.minimum(x.astype(int), n - 1); f = (x - i)[..., None]
        a, b, c, d = P[i], P[i + 1], P[i + 2], P[i + 3]
        return .5 * (2 * b + (c - a) * f + (2 * a - 5 * b + 4 * c - d) * f ** 2 + (3 * b - a - 3 * c + d) * f ** 3)
    return at


def frame_of(a):
    """Two directions across a, steady while a turns."""
    a = a / (np.linalg.norm(a) or 1); u = V(.18, .22, 1.0) if abs(a[1]) > .8 else V(0, 1, 0)
    b = np.cross(u, a); b /= np.linalg.norm(b); return a, b, np.cross(a, b)


class Stream:
    """n cubes in ribbons. A cube knows its ribbon, its place in it (0: the head) and its size; nothing else about it is chance but a hair of looseness."""
    def __init__(self, n, ribbons=6, seed=5):
        r = np.random.RandomState(seed)
        self.n, self.k = n, ribbons
        self.rib = np.arange(n) % ribbons; self.u = (np.arange(n) // ribbons) / (n / ribbons)
        self.loose = r.normal(0, 1, (n, 3)); self.size = (1.5 - 1.1 * self.u ** .9) * (.88 + .24 * r.rand(n)) * np.minimum(1, .4 + 9 * self.u)
        self.stiff = 200 - 95 * self.u + 22 * np.sin(2.4 * self.rib)      # a ribbon keeps together, one ribbon leaves the other

    def lie(self, p):
        """How each cube is turned: along its ribbon, as its neighbours are; and round that way a little further from one to the next."""
        k, m = self.k, self.n // self.k; q = p[:k * m].reshape(m, k, 3); d = np.empty_like(q)
        d[2:-2] = q[:-4] - q[4:]; d[:2] = q[:2] - q[2:4]; d[-2:] = q[-4:-2] - q[-2:]
        d = d.reshape(-1, 3); l = np.maximum(np.linalg.norm(d, axis=1), 1e-6)
        return -np.degrees(np.arcsin(np.clip(d[:, 1] / l, -1, 1))), np.degrees(np.arctan2(d[:, 0], d[:, 2])), self.u[:k * m] * 540

    def loop(self, c, axis, turn, R, a, L, tail=0.0, lean=0.0, loose=.5):
        """Closed lines round an axis through c: along the thing inside, back outside. turn: how far the stream has run, rounds. Lengths in pixels, c in blocks."""
        A, B, C_ = frame_of(axis)
        psi = 2 * math.pi * (turn - .80 * self.u + self.rib / self.k * .5); phi = 2 * math.pi * self.rib / self.k + .55 * psi + lean
        s = np.sin(psi); r = (R + a * np.cos(psi)) * (1 - .45 * tail * np.abs(s)); l = L * s * np.where(s < 0, 1 + 1.3 * tail, 1)
        q = np.outer(l, A) + np.outer(r * np.cos(phi), B) + np.outer(r * np.sin(phi), C_) + self.loose * loose
        return np.array(c) + q / 16

    def along(self, way, x, wide, t, loose=.14):
        """The ribbons side by side on a way, twisting round it; x: how far each cube is, 0..1."""
        p = way(x); d = way(np.clip(x + .01, 0, 1)) - way(np.clip(x - .01, 0, 1)); d /= np.maximum(np.linalg.norm(d, axis=1), 1e-6)[:, None]
        b = np.cross(np.broadcast_to(V(0, 1, 0), d.shape), d); b /= np.maximum(np.linalg.norm(b, axis=1), 1e-6)[:, None]; c = np.cross(d, b)
        phi = 2 * math.pi * self.rib / self.k + 9 * x + 1.6 * t; r = wide * (1 + .35 * np.sin(14 * x - 5 * t))
        return p + ((r * np.cos(phi))[:, None] * b + (r * np.sin(phi))[:, None] * c + self.loose * loose) / 16


def take():
    N, HY = 13.5, 43 / 16
    s = room(18, 12, {N}); C2 = (5.5, 0, 6.0)
    s.thing('q_eye', (C2[0], 5.95, C2[2]), 0, free=1, g=1); s.thing('q_sky', (C2[0], 5.95, C2[2]), 0, free=1, g=1); s.thing('q_base', (C2[0], 0, C2[2]), 0, free=1, g=1)
    you, yaw = (11.9, 0, 5.9), 155
    #: they come; the wall is open; they are round it; they draw tight and are still; the pull; it is there; you have it; they are gone; the end
    COME, OPEN_, ROUND, TIGHT, PULL, THERE, HELD, GONE, E = .1, 1.25, 1.7, 2.2, 2.45, 4.1, 4.95, 7.3, 8.6
    hold = lambda t: 58 * go(t, THERE - .7, THERE + .2) - 12 * go(t, HELD + .2, HELD + 1.0)
    f = V(sin(yaw), 0, cos(yaw)); wait = V(*palm(you, yaw, 58)) + f * .34 + V(0, .12, 0)
    M = V(*MID['electric_rifle']); home = V(N, HY, -.06); slot = 27 / 16

    S_ = Stream(800, 5); n = S_.n
    fly = spline([home, (N, HY + .04, 1.3), (N + .5, HY + .18, 2.6), (N + .25, 2.15, 3.9), wait + V(.25, .05, -.25), wait])
    lead = lambda t: float(ease((t - PULL) / (THERE - PULL)) * .5 + .5 * min(1, max(0, (t - PULL) / (THERE - PULL)) ** 1.5))
    come = spline([(N - 5.2, slot, .97), (N - 3.9, slot, .97), (N - 3.0, 2.25, 1.9), (N - 1.9, 3.15, 2.9), (N - .2, 2.75, 3.3), (N + 1.05, 2.0, 2.5), (N + .75, 2.35, 1.5), (N, HY, .9), home])
    side = V(-f[2], 0, f[0])
    about = V(you[0], 0, you[2])
    leave = spline([wait, wait + side * .45 + V(0, .05, 0), about + side * 1.05 + V(0, 1.15, 0), about - f * 1.05 + V(0, 1.35, 0), about - side * 1.1 + V(0, 1.75, 0), about - side * .6 + f * 1.3 + V(0, 2.25, 0),
                    (N - 1.9, 2.6, 3.0), (N - 2.3, 2.1, 1.7), (N - 3.0, slot, .97), (N - 4.6, slot, .97)])

    def turns(t):                                               # how far the stream has run: it hurries, holds its breath, hurries
        return .95 * t + .55 * (t - ROUND) * go(t, ROUND, TIGHT) - key(t, (0, 0), (TIGHT - .05, 0), (PULL, .32)) + .35 * max(0, t - PULL)

    # the thing itself hangs on the stream: it is pulled, comes late, swings
    P, Vp = home.copy(), V(0, 0, 0); ang, Va = V(-90, 90, 0), V(0, 0, 0); track_ = []; h = 1 / RATE / SUB
    for i in range(int(E * RATE) + 2):
        t = i / RATE; track_.append((P.copy(), ang.copy(), Vp.copy()))
        for j in range(SUB):
            t = (i + j / SUB) / RATE; x = lead(t); to = fly(x); w = go(t, THERE - .35, THERE + .25)
            if t < PULL: to = home + V(0, .012 * sin(t * 150) + .035 * go(t, TIGHT - .1, PULL), 0)
            d = fly(min(1, x + .03)) - fly(max(0, x - .03)); d /= np.linalg.norm(d) or 1
            sw = go(t, PULL + .15, PULL + .6) * (1 - w)
            aim = V(-90, 90, 0) * (1 - go(t, PULL + .1, PULL + .7)) + V(-34 * sw * d[1] - 24 * sw * sin((t - PULL) * 330), 155 + sw * 30 * sin((t - PULL) * 250), sw * 34 * sin((t - PULL) * 280 + 40)) * go(t, PULL + .1, PULL + .7)
            k = 70 + 90 * w; Vp += (k * (to - P) - 2 * math.sqrt(k) * (.62 + .3 * w) * Vp) * h; P = P + Vp * h
            k = 75 + 60 * w; Va += (k * (aim - ang) - 2 * math.sqrt(k) * (.55 + .4 * w) * Va) * h; ang = ang + Va * h

    def rifle(t):
        q, a, v = track_[min(len(track_) - 1, int(round(t * RATE)))]; g = go(t, THERE + .4, HELD)
        q = np.array(mix(q, palm(you, yaw, hold(t)), g)); a = a + V(6 * go(t, HELD + .2, HELD + 1.0), 0, 0)
        return q, a, SIZE + (.85 - SIZE) * g, M * (1 - g), g, v

    LOOSE = {'slide': V(0, 3.4, 3.0), 'battery': V(0, -3.6, 1.6), 'grip': V(0, -2.2, -4.4), 'packet': V(0, 4.6, 7.0)}

    def parts(t):
        """On the way its pieces let go of each other and stream after the body; before your hand they close, one click after the other."""
        out = {}
        for i, (k, d) in enumerate(LOOSE.items()):
            w = go(t, PULL + .18 + .07 * i, PULL + .75 + .07 * i) * (1 - go(t, THERE - .05 + .09 * i, THERE + .17 + .09 * i))
            out[k] = [*(d * w * (1 + .18 * sin(t * 420 + 80 * i))), 16 * w * sin(t * 380 + 90 * i), 12 * w * sin(t * 300 + 50 * i), 14 * w * cos(t * 340 + 70 * i)]
        return out

    boxes = [[float(x) for x in l.split()[4:10]] + [l.split()[0]] for l in open(os.path.join(OUT, 'assets', 'electric_rifle.pieces'))]

    def basis(a):
        cx, sx, cy, sy, cz, sz = cos(a[0]), sin(a[0]), cos(a[1]), sin(a[1]), cos(a[2]), sin(a[2])
        X = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]]); Y = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]); Z = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
        return Y @ X @ Z

    def apart(p, z, t, gap=.35):
        """No cube inside the thing, in you, in a wall or in the floor: it goes round."""
        q, a, size, m, g, _ = rifle(t); R = basis(a); l = ((p - q) * 16) @ R / size + m; L = parts(t)
        for b in boxes:
            d = l - V(*b[:3]) - V(*L[b[6]][:3]) * (b[6] in L) if b[6] in L else l - V(*b[:3])
            e = V(*b[3:6]) + ((z / 2 + gap) / size)[:, None]; o = e - np.abs(d); m_ = (o > 0).all(1)
            if m_.any():
                i = np.argmin(o[m_], 1); w = np.where(m_)[0]; sg = np.where(d[w, i] < 0, -1, 1); l[w, i] += sg * o[w, i]
        p = ((l - m) * size) @ R.T / 16 + q
        r = np.hypot(p[:, 0] - you[0], p[:, 2] - you[2]); m_ = (r < .44) & (p[:, 1] < 1.95); k = (.44 / np.maximum(r, .02))[m_]
        p[m_, 0] = you[0] + (p[m_, 0] - you[0]) * k; p[m_, 2] = you[2] + (p[m_, 2] - you[2]) * k
        p[:, 1] = np.maximum(p[:, 1], .05)
        into, up, wide = 1.04 - p[:, 2], p[:, 1] - 3.38, abs(p[:, 0] - N) - 1.32       # behind the face of the wall there is only the niche: back into it, or out to the front, whichever is nearer
        wall = (into > 0) & (abs(p[:, 1] - slot) > .055); near_ = wall & (p[:, 1] > 1.83) & (np.maximum(up, wide) < into)
        m_ = near_ & (up > 0); p[m_, 1] = 3.38; m_ = near_ & (wide > 0); p[m_, 0] = N + np.sign(p[m_, 0] - N) * 1.32
        p[wall & ~near_, 2] = 1.04
        # you and the wall may have pushed one back into the rifle: the nearest way out that is out of all of them
        mid, half = np.array([V(*b[:3]) + (V(*L[b[6]][:3]) if b[6] in L else 0) for b in boxes]), np.array([b[3:6] for b in boxes])
        l = np.einsum('ij,jk->ik', (p - q) * 16, R) / size + m
        taken = lambda u: bool((np.abs(u - mid) < half).all(1).any())
        for i in np.where((np.abs(l[:, None] - mid) < half).all(2).any(1))[0]:
            ways = []
            for c, h_ in zip(mid, half):
                for k in range(3):
                    for g_ in (-1, 1):
                        u = l[i].copy(); u[k] = c[k] + g_ * (h_[k] + .3); w = R @ ((u - m) * size) / 16 + q
                        body_ = math.hypot(w[0] - you[0], w[2] - you[2]) < .27 and w[1] < 1.95; niche = abs(w[0] - N) < 1.36 and 1.75 < w[1] < 3.45
                        if not body_ and w[1] > .03 and (w[2] > 1.0 or niche) and not taken(u): ways.append((abs(u[k] - l[i, k]), tuple(w)))
            if ways: p[i] = min(ways)[1]
        return p

    def aim(t):
        q, a, size, m, g, v = rifle(t); R = basis(a); T = turns(t); sp = min(1, np.linalg.norm(v) / 2.6)
        long = R @ V(0, 0, 1); d = v / (np.linalg.norm(v) or 1); to = d if d @ long < 0 else d
        ax = long * (1 - sp) * (1 if d @ long > 0 else -1) + d * sp; ax = ax if np.linalg.norm(ax) > .2 else long
        Rm = key(t, (0, 6.6), (ROUND, 6.6), (TIGHT, 4.3), (PULL, 4.3), (PULL + .5, 6.4), (THERE - .2, 6.8), (THERE + .4, 6.4), (HELD, 7.2))
        aa = key(t, (0, 2.6), (ROUND, 2.6), (TIGHT, .9), (PULL, .9), (PULL + .5, 3.0), (THERE + .4, 3.6)); L = key(t, (0, 12), (TIGHT, 10), (PULL, 9), (PULL + .5, 15), (THERE - .1, 14), (THERE + .5, 11))
        front = (fly(min(1, lead(t) + .05)) - q) * .35 * go(t, PULL, PULL + .2) * (1 - go(t, THERE - .4, THERE))
        p = S_.loop(q + front, ax, T, Rm, aa, L, tail=sp, loose=.10 + .22 * sp); z = S_.size.copy()
        late = COME + .55 * S_.u + .10 * S_.rib / S_.k
        x = ease((t - late) / 1.55) * .6 + .4 * np.clip((t - late) / 1.55, 0, 1)
        if t < ROUND + .8:
            w = ease((t - late - 1.25) / .45)[:, None]; p = S_.along(come, x, 1.1 + 5.5 * math.sin(math.pi * min(1, max(0, (t - .2) / 1.7))), t) * (1 - w) + p * w
            inside = x < .16; p[inside, 1] = slot + S_.loose[inside, 1] * .012; p[inside, 2] = .97
            z = z * ease((t - late) / .18) * np.where(x < .2, .55 + 2.25 * x, 1)
        if t > THERE + .5:                                       # yours: once round you, and home
            go_ = THERE + .55 + .62 * S_.u + .08 * S_.rib / S_.k; y = np.clip((t - go_) / 2.0, 0, 1); y = ease(y) * .55 + .45 * y
            w = ease((t - go_) / .35)[:, None]; r = S_.along(leave, y, 3.4 * (1 - go(t, GONE - .9, GONE)) + .5, t)
            in_ = y > .86; r[in_, 1] = slot + S_.loose[in_, 1] * .012; r[in_, 2] = .97
            p = p * (1 - w) + r * w; z = z * np.where(y > .8, np.clip(1 - (y - .8) * 5, 0, 1) ** .6, 1)
        return p, z

    p, z = aim(0); v = np.zeros_like(p); run = []; k = S_.stiff[:, None]
    for i in range(int(E * RATE) + 2):
        q = apart(p.copy(), z, i / RATE); run.append((q, z))
        for j in range(SUB):
            t = (i + (j + 1) / SUB) / RATE; to, z = aim(t)
            v += (k * (to - p) - 2 * np.sqrt(k) * .78 * v) * h; p = p + v * h
    take.run, take.rifle, take.boxes, take.parts, take.basis = run, rifle, boxes, parts, basis

    def live(t, put):
        shut = go(t, .55, OPEN_) * (1 - go(t, GONE + .05, GONE + .8)); off = go(t, .25, .57) * (1 - go(t, GONE + .8, GONE + 1.05))
        put('q_niche', (N, 0, .5), 0, {'shut': [0, SHUT[1] * shut, SHUT[2] * off]}, free=1, g=0)
        q, a, size, m, g, _ = rifle(t)
        for i, c in enumerate(KEPT):
            if i != 1: hang(put, c, (N + Q.HOOKS[i] / 16, HY + .012 * sin(t * 60 + i * 70), -.06), [-90, 90, 0], SIZE)
        put('electric_rifle', q.tolist(), 0, parts(t), turn=a.tolist(), mid=m.tolist(), size=size, free=1, key=LIT)
        p, z = run[min(len(run) - 1, int(round(t * RATE)))]; a, h_, r = S_.lie(p)
        gleam = np.maximum(0, np.sin(2 * math.pi * (2.2 * S_.u - 1.5 * t) + S_.rib * .9)) ** 6          # a light that runs down the ribbons, head to tail
        for (x, y, w), c, a_, b_, c_, l in zip(p.tolist(), z.tolist(), a.tolist(), h_.tolist(), r.tolist(), gleam.tolist()):
            if c < .1: continue
            put('q_grain', (x, y, w), 0, size=round(c, 2), turn=[round(a_), round(b_), round(c_ % 360)], free=1, key=LOOK(l))
        b = {'shoulder_r': [-hold(t), 0, 0], 'head': [key(t, (0, -8), (PULL + .4, -12), (THERE, 14), (HELD + .3, 14), (HELD + 1.4, -6), (E, 0)), key(t, (0, 12), (PULL, 12), (THERE, -6), (E, 0)), 0]}
        for c, o in (('player', {}), ('suit_quantum', dict(only=LINING.replace('lining_head,', '')))): put(c, you, yaw, size=S, free=1, body=b, key=LIT, **o)
        a = (C2[0], (1 + LIFT + .3 * sin(t * 65)) / 16, C2[2]); put('suit_quantum', a, 0, size=S, free=1, drop=LINING, key=KEY(1))
        for y in (1, HIGH): put('q_halo', (C2[0], y / 16, C2[2]), 0, free=1, key=[.61, 0, 1, .15, .3, .35, .3, 1, .30], glow=.6)

    def extra(t, e):
        keep = C[:]; BAY.C = C2; g = bottle(1, HIGH, e[0], .06); BAY.C = keep
        return dict(level=[1, 1], glows=[[round(c, 4) for c in q] for q in g], rims=[[C2[0], HIGH / 16, C2[2], 1.45, 1.5, .2, *ICE]])
    s.live, s.extra, s.secs = live, extra, E
    s.eye = lambda t: (track(t, (0, [16.2, 2.3, 7.4]), (PULL, [15.7, 2.35, 5.6]), (PULL + .75, [15.9, 2.35, 7.3]), (THERE, [15.3, 1.9, 8.0]), (E, [15.9, 2.0, 8.8])), track(t, (0, [12.4, 2.2, 2.4]), (PULL, [13.2, 2.3, 1.2]), (PULL + .75, [13.2, 2.25, 2.4]), (THERE, [12.3, 1.45, 5.0]), (HELD + 1.0, [12.1, 1.6, 4.9]), (E, [12.1, 1.8, 3.9])), track(t, (0, 56), (PULL, 50), (THERE, 48), (E, 56)))
    return s


def check():
    """Over the whole film, picture by picture: cubes that are nowhere, and cubes whose middle lies in the rifle, in the one who takes it, in the floor or behind the wall."""
    s = take(); bad = dict(nowhere=0, rifle=0, person=0, floor=0, wall=0); N, slot = 13.5, 27 / 16
    for i in range(int(s.secs * RATE)):
        t = i / RATE; p, z = take.run[i]; on = z >= .1; bad['nowhere'] += int((~np.isfinite(p)).any(1).sum()); p = p[on]
        q, a, size, m, g, _ = take.rifle(t); l = np.einsum('ij,jk->ik', (p - q) * 16, take.basis(a)) / size + m; L = take.parts(t); in_ = np.zeros(len(p), bool)
        for b in take.boxes: in_ |= (np.abs(l - V(*b[:3]) - (V(*L[b[6]][:3]) if b[6] in L else 0)) < V(*b[3:6])).all(1)
        bad['rifle'] += int(in_.sum()); bad['person'] += int(((np.hypot(p[:, 0] - 11.9, p[:, 2] - 5.9) < .25) & (p[:, 1] < 1.9)).sum()); bad['floor'] += int((p[:, 1] < 0).sum())
        bad['wall'] += int(((p[:, 2] < .95) & (abs(p[:, 1] - slot) > .07) & ~((abs(p[:, 0] - N) < 1.4) & (p[:, 1] > 1.7) & (p[:, 1] < 3.5))).sum())
    return bad, 'of', int(sum((z >= .1).sum() for _, z in take.run[:int(s.secs * RATE)]))


if __name__ == '__main__':
    what = sys.argv[1:] or ['film']; s = take()
    if what[0] == 'check': print(*check())
    elif what[0] == 'film': s.film('stream', s.secs, w=1280, h=720)
    else:
        for t in map(float, what[1:]): s.still('s_%04d' % round(t * 100), t)
        s.draw('stream', os.path.join(OUT, os.environ.get('TO', 'stream')))
