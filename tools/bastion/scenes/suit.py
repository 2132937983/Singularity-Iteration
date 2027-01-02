"""
PROJECT BASTION: the stream puts a suit on you. It wraps the suit that hangs in its bay, draws tight, and unravels it from the feet up; two bands of cubes carry the
pieces over, one on each side, cross in front of you, wind upwards, and every piece closes as its band comes past the
place where it belongs. A third one comes straight from behind, as a cape does: it brings the back with its wings, and last of all the helmet, over your head.

python3 tools/bastion/scenes/suit.py rings|free [try t... | film | check]      rings: two rings hold the suit in its bay; free: the stream holds it
"""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import stream as F
from stream import *

TRAINS, STRANDS, LONG = 3, 6, (6.9, 6.9, 4.4)                   # bands; ribbons of each; how long each band is, blocks
B2 = V(9, 0, 4.4); YOU, YAW = V(9, 0, 8.8), 0                   # the bay; where you stand and look: in front of it
COME, TIGHT, PULL, E = .15, 1.95, 2.3, 9.6
#: when each piece closes: in pairs, from the feet up, then a breath, then the helmet
CLOSE = dict(boot=4.05, greave=4.30, knee=4.47, cuisse=4.64, belt=4.90, tasset=5.04, belly=5.22, gauntlet=5.40, guard=5.57, keel=5.80, spine=5.98, shoulder=6.20, helm=7.15)
ROOTS = [k for k in SHELL if PIECES[k]['parent'] < 0]
KIDS = [k for k in SHELL if PIECES[k]['parent'] >= 0]
shut = {k: CLOSE[k.split('_')[0]] + (.05 if k.endswith('_r') else 0) for k in ROOTS}
FLY = .46                                                       # from the train to its place, seconds
SLOT = 27 / 16

# ------------------------------------------------------------------------------------------------ how far the trains have run
VS = ((0, 0), (PULL, 0), (PULL + .40, 4.6), (3.3, 5.2), (4.0, 4.8), (5.8, 4.6), (6.25, 1.7), (6.85, 1.7), (7.2, 5.5), (8.0, 8.5), (E + 1, 8.5))
_t = np.linspace(0, E + 1, 4000); _s = np.concatenate([[0], np.cumsum(np.interp(_t[1:], *zip(*VS)) * np.diff(_t))])
run = lambda t: float(np.interp(t, _t, _s))
VB = ((0, 0), (4.35, 0), (4.75, 3.6), (5.5, 4.0), (5.9, 2.4), (6.9, 2.4), (7.2, 5.5), (8.0, 9.0), (E + 1, 9.0))      # the third one starts late
_b = np.concatenate([[0], np.cumsum(np.interp(_t[1:], *zip(*VB)) * np.diff(_t))])


class Way:
    """The way of one band: out of the bay on its side, past you, round in front of you and up on the other side, home into the seam. Asked by length, in blocks."""
    def __init__(self, j):
        g = self.g = 1 if j == 0 else -1; self.y0, self.y1, self.r = .26, 2.08, 1.06 if j == 0 else 1.30
        round_ = lambda a, r, y: YOU + V(r * sin(a), y, r * cos(a))
        low = [B2 + V(.55 * g, 1.15, .25), B2 + V(1.45 * g, 1.45, 1.15), B2 + V(1.95 * g, 1.15, 2.6), round_(146 * g, 1.66, .55)]
        up = [round_(g * (120 - 300 * f), self.r, self.y0 + (self.y1 - self.y0) * f) for f in np.linspace(0, 1, 13)]
        x = B2[0]; out_ = [V(x - 1.0 * g, 2.45, 6.5), V(x - 2.6 * g, 2.75, 5.0), V(x - 3.5 * g, 2.55, 3.0), V(x - 3.9 * g, 2.15, 1.6), V(x - 4.3 * g, SLOT, .97), V(x - 6.0 * g, SLOT, .97)]
        pts = low + up + out_; sp = spline(pts); q = sp(np.linspace(0, 1, 2400)); l = np.concatenate([[0], np.cumsum(np.linalg.norm(np.diff(q, axis=0), axis=1))]); n = len(pts) - 1
        self.q, self.l, self.len, self.up = q, l, l[-1], (l[int(2399 * 4 / n)], l[int(2399 * 16 / n)])
    def __call__(self, s): return np.stack([np.interp(s, self.l, self.q[:, c]) for c in range(3)], -1)
    def at(self, y): return self.up[0] + (self.up[1] - self.up[0]) * clip((y - self.y0) / (self.y1 - self.y0))


class Back(Way):
    """The third: straight from the bay to your back, up, over your head, and home over the bay."""
    def __init__(self):
        x = B2[0]; self.g = 1
        pts = [B2 + V(0, 1.25, .2), B2 + V(0, 1.35, 1.3), YOU + V(0, 1.42, -1.75), YOU + V(0, 1.75, -1.12), YOU + V(0, 2.45, -.78), YOU + V(0, 2.98, -.15), YOU + V(0, 3.45, -.75), V(x, 3.72, 6.4), V(x, 3.75, 4.4), V(x, 3.2, 2.5), V(x, 2.3, 1.5), V(x, SLOT, .97), V(x - 2.4, SLOT, .97)]
        sp = spline(pts); q = sp(np.linspace(0, 1, 2400)); l = np.concatenate([[0], np.cumsum(np.linalg.norm(np.diff(q, axis=0), axis=1))]); n = len(pts) - 1
        self.q, self.l, self.len, self.mark = q, l, l[-1], dict(spine=l[int(2399 * 2.3 / n)], helm=l[int(2399 * 4.7 / n)])


WAYS = [Way(0), Way(1), Back()]
far = lambda j, t: float(np.interp(t, _t, _b)) if j == 2 else run(t) + (WAYS[j].up[0] - WAYS[0].up[0]) * go(t, PULL + .2, 3.5)
LEFT = ('boot_l', 'greave_l', 'knee_l', 'cuisse_l', 'belt', 'tasset_l', 'gauntlet_r', 'guard_r', 'keel', 'shoulder_r')      # what the left band carries: it is on the left at your feet and on the right at your shoulders


def share():
    at = {}
    for k in ROOTS:
        j = 2 if k in WAYS[2].mark else 0 if k in LEFT else 1
        at[k] = (j, far(j, shut[k] - FLY) - (WAYS[j].mark[k] if j == 2 else WAYS[j].at(PIECES[k]['mid'][1] * S / 16 + .2)))
    return at


AT = share()


class Trains(Stream):
    def __init__(self, n):
        super().__init__(n, TRAINS * STRANDS); self.tr = self.rib % TRAINS; self.st = self.rib // TRAINS; self.lag = self.u * np.array(LONG)[self.tr]
        self.size = (1.45 - .65 * self.u) * (.88 + .24 * np.random.RandomState(3).rand(n)) * np.minimum(1, .4 + 9 * self.u)

    def ride(self, t, held):
        """Six ribbons side by side, a band that waves like cloth; where it carries a piece they part and go round it, as water round a stone."""
        p = np.empty((self.n, 3)); s = np.empty(self.n)
        for j, w in enumerate(WAYS):
            m = self.tr == j; lag = self.lag[m]; x = far(j, t) - lag; s[m] = x; c = w(x); d = w(x + .06) - w(x - .06); d /= np.maximum(np.linalg.norm(d, axis=1), 1e-6)[:, None]
            if j == 2: e = np.broadcast_to(V(1, 0, 0), d.shape); b = np.cross(d, e)      # flat, as a cape
            else: b = np.cross(V(0, 1, 0), d); b /= np.maximum(np.linalg.norm(b, axis=1), 1e-6)[:, None]; e = np.cross(d, b); b = b * w.g      # upright; b: away from you
            o = (self.st[m] - (STRANDS - 1) / 2) / ((STRANDS - 1) / 2); part = np.zeros(len(x))
            for k, (i, l) in AT.items():
                if i == j and held[k] > 0: part = np.maximum(part, held[k] * WIDE_[k] * np.exp(-((lag - l - .1) / .36) ** 2))
            across = o * (2.7 + .7 * np.sin(1.1 * lag + 1.7 * t)) + np.sign(o) * part * np.abs(o) ** .5; off = 1.5 * np.sin(1.9 * lag - 4.2 * t + .5 * o) + part * .8 * (1 - np.abs(o))
            tw = .45 * np.sin(.8 * lag + 1.2 * t); u, v = across * np.cos(tw) - off * np.sin(tw), across * np.sin(tw) + off * np.cos(tw)
            p[m] = c + (u[:, None] * e + v[:, None] * b + self.loose[m] * .12) / 16
        return p, s


WIDE_ = {k: min(7.5, float(np.sort(PIECES[k]['half'])[1]) * S + 1.2) for k in ROOTS}


def rot(a):
    """Turned about y, then x, then z, as the game's bones are: a = (x, y, z) in degrees."""
    cx, sx, cy, sy, cz, sz = cos(a[0]), sin(a[0]), cos(a[1]), sin(a[1]), cos(a[2]), sin(a[2])
    return np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]) @ np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]]) @ np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])


def suit(rings=True):
    s = room(18, 15, {})
    s.thing('q_eye', (B2[0], 5.95, B2[2]), 0, free=1, g=1); s.thing('q_sky', (B2[0], 5.95, B2[2]), 0, free=1, g=1); s.thing('q_base', B2.tolist(), 0, free=1, g=1)
    S_ = Trains(2340); n = S_.n; k_ = S / 16; h = 1 / RATE / SUB; N_ = int(E * RATE) + 2
    hung = lambda t: V(0, (1 + LIFT + .3 * sin(t * 65) + .5 * go(t, TIGHT, PULL)) / 16, 0) + B2
    last = max(shut.values())

    def stand(t):
        """Where you stand: the stream takes your weight, gives a little under every piece that closes, and puts you down."""
        y = 3.0 * go(t, 3.5, 4.0) * (1 - go(t, last + .25, last + .55))
        for c in shut.values():
            if t > c: y -= .55 * math.exp(-(t - c) * 9) * math.sin(min(1, (t - c) * 9) * math.pi) * (y > .6)
        return YOU + V(0, max(0, y) / 16, 0)

    # the pieces: each hangs on its train by a spring, comes late, turns over; then it is drawn to its place from outside
    mids = np.array([PIECES[k]['mid'] for k in ROOTS]); tgt = lambda at, yaw: at + np.einsum('ij,kj->ki', rot((0, yaw, 0)), mids) * k_
    out_ = np.array([V(0, 1, 0) if k == 'helm' else V(0, -.5, .6) if k.startswith('boot') else V(0, .1, -1) if k == 'spine' else V(m[0], 0, m[2]) / math.hypot(m[0], m[2]) if math.hypot(m[0], m[2]) > 1.2 else V(0, 0, 1) for k, m in zip(ROOTS, mids)])
    out_ = np.einsum('ij,kj->ki', rot((0, YAW, 0)), out_)
    P, Vp = tgt(hung(0), 0), np.zeros((len(ROOTS), 3)); A, Va = np.zeros((len(ROOTS), 3)), np.zeros((len(ROOTS), 3)); film_ = []
    rel = np.array([shut[k] - FLY for k in ROOTS]); tr = [AT[k] for k in ROOTS]; ph = np.arange(len(ROOTS)) * 47.0

    def gone(t): return np.array([float(ease((far(j, t) - lag + .5) / .9)) if t > PULL else 0.0 for j, lag in tr])

    def pieces(t):
        g = ease((t - rel - FLY + .12) / .12)[:, None]
        return P * (1 - g) + tgt(stand(t), YAW) * g, A * (1 - g) + V(0, YAW, 0) * g

    def frames(t, pos, ang, off):
        """Every piece of the suit as a box in the room: middle, turn, half size; and the poses the picture needs."""
        at = stand(t); back_ = rot((0, -YAW, 0)); pose, T_ = {}, {}
        for i, k in enumerate(ROOTS):
            q = PIECES[k]; a = ang[i] - V(0, YAW, 0); R = rot(a); c = back_ @ (pos[i] - at) / k_; pv = V(*q['pivot']); d = c - pv - R @ (V(*q['mid']) - pv)
            pose[k] = [*d, *a]; T_[k] = (R, d + pv - R @ pv)
        for i, k in enumerate(KIDS):
            q = PIECES[k]; up_ = ORDER[q['parent']]; w = off[k]; pv = V(*q['pivot']); p = placed(k, w) if w > 0 else [0] * 6
            p = [*(c * 1.5 for c in p[:3]), 11 * w * sin(t * 330 + 70 * i), 9 * w * sin(t * 290 + 50 * i), 10 * w * sin(t * 310 + 90 * i)]
            R = rot(p[3:]); o = V(*p[:3]) + pv - R @ pv; Rp, op = T_[up_]; T_[k] = (Rp @ R, Rp @ o + op); pose[k] = p
        Y = rot((0, YAW, 0)); return pose, [(at + Y @ (R @ V(*PIECES[k]['mid']) + o) * k_, Y @ R, V(*PIECES[k]['half']) * k_, k) for k, (R, o) in T_.items()]

    def rooted(k):
        while PIECES[k]['parent'] >= 0: k = ORDER[PIECES[k]['parent']]
        return k

    def loose(t, w):
        o = {}
        for i, k in enumerate(KIDS):
            r = rooted(k); c = shut[r] + .10 + .05 * (KIDS.index(k) % 3) + .05 * (PIECES[ORDER[PIECES[k]['parent']]]['parent'] >= 0)
            o[k] = w[r] * (1 - go(t, c - .14, c))
        return o

    def apart(p, z, boxes):
        """No cube inside a piece, in you, behind the wall or under the floor."""
        r = np.hypot(p[:, 0] - YOU[0], p[:, 2] - YOU[2]); m = (r < .50) & (p[:, 1] < 2.15); f = (.50 / np.maximum(r, .02))[m]
        p[m, 0] = YOU[0] + (p[m, 0] - YOU[0]) * f; p[m, 2] = YOU[2] + (p[m, 2] - YOU[2]) * f
        for turn_ in range(2):
            for c, R, half, _ in boxes:
                e = half[None] + (z / 32 + .02)[:, None]; near_ = np.where(np.abs(p - c).max(1) < np.linalg.norm(half) + .1)[0]
                if not len(near_): continue
                l = np.einsum('ij,jk->ik', p[near_] - c, R); o = e[near_] - np.abs(l); m = (o > 0).all(1)
                if m.any():
                    w = np.where(m)[0]; i = np.argmin(o[w], 1); l[w, i] += np.where(l[w, i] < 0, -1, 1) * o[w, i]; p[near_[w]] = np.einsum('ij,kj->ik', l[w], R) + c
        p[:, 1] = np.maximum(p[:, 1], .05); face = (p[:, 2] < 1.04) & (abs(p[:, 1] - SLOT) > .055); p[face, 2] = 1.04
        for c, R, half, _ in boxes: z = np.where((np.abs(np.einsum('ij,jk->ik', p - c, R)) < half).all(1), 0, z)      # wedged between two pieces: not seen
        return p, z

    come = []
    for j in range(TRAINS):
        g = 1 if j == 0 else -1; x = B2[0]
        come.append(spline([(x + g * 5.6, SLOT, .97), (x + g * 3.8, SLOT, .97), (x + g * 3.0, 2.35, 1.5), (x + g * 2.5, 2.35, 2.9), (x + g * 1.75, 1.75, 4.4), (x + g * .9, 1.4, 5.4), (x, 1.4, 5.5)]))

    x = B2[0]; come[2] = spline([(x - 3.0, SLOT, .97), (x - 1.0, SLOT, .97), (x - .1, 2.25, 1.55), (x + .3, 2.2, 2.5), (x + .95, 1.7, 3.5), (x + .9, 1.4, 4.9), (x, 1.4, 5.5)])

    def aim(t, held, w_):
        c = hung(t) + V(0, 1.02, 0); T = .42 * t + .5 * max(0, t - PULL) - track(t, (0, 0), (TIGHT, 0), (PULL, .12))
        R_ = track(t, (0, 18.0), (1.5, 18.0), (TIGHT, 14.6), (PULL, 14.6), (PULL + .6, 17.0)); a = track(t, (0, 3.6), (1.5, 3.6), (TIGHT, 1.2), (PULL, 1.2), (PULL + .6, 2.5))
        p = S_.loop(c, V(0, 1, 0), T, R_, a, 16.5, loose=.10); z = S_.size.copy()
        if rings and t < TIGHT + .2:                            # out of the seam, from both sides
            late = COME + .45 * S_.u + .05 * S_.st; x = np.clip((t - late) / 1.35, 0, 1); x = ease(x) * .5 + .5 * x; q = np.empty_like(p)
            for j in range(TRAINS):
                m = S_.tr == j; d = come[j](x[m]); d[:, 1] += (2.6 * np.sin(1.05 * S_.st[m] + 6 * x[m])) / 16; d[:, 2] += (2.6 * np.cos(1.05 * S_.st[m] + 6 * x[m])) / 16; q[m] = d
            in_ = x < .2; q[in_, 1] = SLOT + S_.loose[in_, 1] * .012; q[in_, 2] = .97
            w = ease((t - late - 1.0) / .5)[:, None]; p = q * (1 - w) + p * w; z = z * ease((t - late) / .18) * np.where(x < .25, .55 + 1.8 * x, 1)
        if t > PULL:
            q, x = S_.ride(t, held); w = ease((x + .9) / 1.1)[:, None]; p = p * (1 - w) + q * w
            to = np.array([v.len for v in WAYS])[S_.tr] - x; in_ = to < 1.75; p[in_, 1] = SLOT + S_.loose[in_, 1] * .012; p[in_, 2] = .97
            z = z * np.clip(to / 1.8, 0, 1) ** .6
        return p, z

    none = {k: 0.0 for k in ROOTS}; p, z = aim(0, none, None); v = np.zeros_like(p); K_ = S_.stiff[:, None]
    for i in range(N_):
        t = i / RATE; w = gone(t); fl = {k: float(w[q] * (t < shut[k])) for q, k in enumerate(ROOTS)}
        pos, ang = pieces(t); off = loose(t, {k: float(w[q]) for q, k in enumerate(ROOTS)}); pose, boxes = frames(t, pos, ang, off)
        film_.append((pose, boxes, *apart(p.copy(), z, boxes), fl))
        for j_ in range(SUB):
            t = (i + (j_ + 1) / SUB) / RATE; w = gone(t); ride = np.array([WAYS[j](far(j, t) - lag) for j, lag in tr])
            to = tgt(hung(t), 0) * (1 - w[:, None]) + ride * w[:, None]; r = ease((t - rel) / .12)[:, None]; near_ = (1 - ease((t - rel - .06) / (FLY - .10)))[:, None]
            to = to * (1 - r) + (tgt(stand(t), YAW) + out_ * near_ * np.where(np.array(ROOTS) == 'helm', .62, .50)[:, None]) * r
            tum = np.stack([20 * np.sin(np.radians(t * 200 + ph)), YAW * w + 26 * np.sin(np.radians(t * 160 + 2 * ph)), 18 * np.sin(np.radians(t * 180 + 3 * ph))], 1) * np.stack([w, np.ones_like(w), w], 1)
            at_ = tum * (1 - r) + V(0, YAW, 0) * r
            k = 75 * (1 - r) + 430 * r + 60 * (1 - w[:, None]); Vp += (k * (to - P) - 2 * np.sqrt(k) * (.66 + .2 * r) * Vp) * h; P = P + Vp * h
            k = 60 * (1 - r) + 330 * r; Va += (k * (at_ - A) - 2 * np.sqrt(k) * (.6 + .3 * r) * Va) * h; A = A + Va * h
            held = {q: float(w[i_] * (1 - r[i_, 0])) for i_, q in enumerate(ROOTS)}; to, z = aim(t, held, w); v += (K_ * (to - p) - 2 * np.sqrt(K_) * .78 * v) * h; p = p + v * h
    suit.film, suit.size = film_, S_

    def live(t, put):
        pose, _, p, z, _ = film_[min(N_ - 1, int(round(t * RATE)))]; at = stand(t).tolist(); on = (1 - go(t, TIGHT, PULL + .2)) * .9 + go(t, last + .18, last + .42)
        put('suit_quantum', at, YAW, pose, size=S, free=1, drop=LINING, key=LIT, glow=.06 + .94 * min(1, on))
        b = {'head': [track(t, (0, 0), (3.2, 0), (4.3, 9), (5.6, 9), (6.5, 0)), track(t, (0, 0), (1.4, 0), (2.4, 34), (3.6, 34), (4.4, 0), (5.6, 0), (6.5, 0)), 0]}
        for c, o in (('player', {}), ('suit_quantum', dict(only=LINING if t > last - .03 else LINING.replace('lining_head,', '')))): put(c, at, YAW, size=S, free=1, body=b, key=LIT, **o)
        a, h_, r = S_.lie(p); gleam = np.maximum(0, np.sin(2 * math.pi * (2.2 * S_.u - 1.5 * t) + S_.rib * .9)) ** 6
        for (x, y, w), c, a_, b_, c_, l in zip(p.tolist(), z.tolist(), a.tolist(), h_.tolist(), r.tolist(), gleam.tolist()):
            if c >= .1: put('q_grain', (x, y, w), 0, size=round(c, 2), turn=[round(a_), round(b_), round(c_ % 360)], free=1, key=F.LOOK(l))
        if rings:
            for y in (1, HIGH): put('q_halo', (B2[0], y / 16, B2[2]), 0, free=1, key=[.61, 0, 1, .15, .3, .35, .3, 1, .30], glow=.6)

    def extra(t, e):
        if not rings: return dict(level=[1, 1], glows=[], rims=[])
        keep = C[:]; BAY.C = B2.tolist(); g = bottle(1, HIGH, e[0], .06 * (1 - go(t, TIGHT, PULL + .4))); BAY.C = keep
        return dict(level=[1, 1], glows=[[round(c, 4) for c in q] for q in g], rims=[[B2[0], HIGH / 16, B2[2], 1.45, 1.5, .2, *ICE]])
    s.live, s.extra, s.secs = live, extra, E
    s.eye = lambda t: (track(t, (0, [14.0, 2.3, 11.9]), (PULL, [13.2, 2.2, 11.4]), (4.2, [10.9, 1.8, 14.0]), (6.3, [9.9, 1.55, 13.5]), (E, [9.5, 1.1, 13.0])), track(t, (0, [9.1, 1.4, 6.4]), (PULL, [9.1, 1.45, 6.1]), (4.2, [9.0, 1.3, 8.4]), (6.3, [9.0, 1.35, 8.8]), (E, [9.0, 1.5, 8.8])), track(t, (0, 52), (PULL, 48), (4.2, 46), (E, 43)))
    return s


def check():
    """Picture by picture: cubes inside a piece, in you, under the floor, behind the wall; pieces that cross you while they fly."""
    bad = dict(nowhere=0, piece=0, person=0, floor=0, wall=0); cross = {}; all_ = 0
    for i, (pose, boxes, p, z, fl) in enumerate(suit.film[:int(E * RATE)]):
        on = z >= .1; bad['nowhere'] += int((~np.isfinite(p)).any(1).sum()); p = p[on]; all_ += len(p); in_ = np.zeros(len(p), bool)
        for c, R, half, k in boxes:
            in_ |= (np.abs(np.einsum('ij,jk->ik', p - c, R)) < half).all(1)
            if fl.get(k, 0) > .5 and i / RATE < shut[k] - FLY and math.hypot(c[0] - YOU[0], c[2] - YOU[2]) < .30 and c[1] < 2.0: cross[k] = cross.get(k, 0) + 1
        bad['piece'] += int(in_.sum()); bad['person'] += int(((np.hypot(p[:, 0] - YOU[0], p[:, 2] - YOU[2]) < .25) & (p[:, 1] < 1.9)).sum()); bad['floor'] += int((p[:, 1] < 0).sum())
        bad['wall'] += int(((p[:, 2] < .95) & (abs(p[:, 1] - SLOT) > .07)).sum())
    return bad, 'of', all_, 'pieces through you:', cross


if __name__ == '__main__':
    kind = sys.argv[1]; what = sys.argv[2:] or ['film']; s = suit(kind == 'rings')
    if what[0] == 'check': print({k: (j, round(l, 2)) for k, (j, l) in AT.items()}); print(*check())
    elif what[0] == 'film': s.film('suit_' + kind, s.secs, w=1280, h=720)
    else:
        for t in map(float, what[1:]): s.still('s_%04d' % round(t * 100), t)
        s.draw('suit_' + kind, os.path.join(OUT, 'suit_' + kind))
