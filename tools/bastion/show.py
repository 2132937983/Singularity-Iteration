"""Moving pictures of a place: what stands still is a Scene, what moves is a function of time. Eased moves, in seconds."""
import glob, math, os, shutil, subprocess
from scene import *

sin, cos = lambda d: math.sin(math.radians(d)), lambda d: math.cos(math.radians(d))
clip = lambda x: max(0.0, min(1.0, x))
def go(t, a, b):
    """0 before a, 1 after b; it starts and stops without a jerk."""
    x = clip((t - a) / (b - a)) if b > a else float(t >= a)
    return x * x * x * (x * (6 * x - 15) + 10)
def back(t, a, b, c, d): return go(t, a, b) - go(t, c, d)
def mix(a, b, w): return [x + (y - x) * w for x, y in zip(a, b)]
def track(t, *keys):
    """((time, value), ...): through the values, resting at each."""
    v = keys[0][1]
    for (a, p), (b, q) in zip(keys, keys[1:]):
        v = mix(p, q, go(t, a, b)) if t >= a and hasattr(q, '__len__') else v if t < a else p + (q - p) * go(t, a, b)
    return v
def easy(pose, rest, w):
    if pose is None:
        easy.lost = getattr(easy, 'lost', 0) + 1                 # out of reach: said at the end, never drawn as if it were there
        return rest
    return {k: mix(pose.get(k, [0] * len(rest.get(k, pose.get(k)))), rest.get(k, [0] * len(pose.get(k, [0] * 6))), w) for k in set(rest) | set(pose)}


class Live(Scene):
    """live(t, put): what moves; eye(t): where one looks from: (eye, at, fov)."""
    live, eye, title, cut, back, extra = None, None, '', None, {}, None         # extra(t, eye): what else a frame says: on, glows, level

    def film(self, name, secs, rate=30, w=960, h=540):
        d = os.path.join(OUT, 'films', name)
        shutil.rmtree(d, ignore_errors=True); os.makedirs(d)
        n = int(round(secs * rate))
        keep = self.d['frames'], self.d['w'], self.d['h']
        for a in range(0, n, 110):                              # piece by piece: a long film does not fit the memory at once
            self.d.update(frames=[self.frame('%05d' % i, i / rate, cut=self.cut, **self.back) for i in range(a, min(n, a + 110))], w=w, h=h, film=1)
            self.draw(name + '_film', d)
        self.d['frames'], self.d['w'], self.d['h'] = keep
        del self.d['film']
        return d

    def frame(self, name, t, eye=None, label=None, cut=None, **k):
        l = []
        put = lambda m, at, yaw=0, pose=None, **q: self.thing(m, at, yaw, pose, into=l, **q)
        if self.live: self.live(t, put)
        e = eye or self.eye(t)
        cam = dict(eye=e[0], at=e[1], fov=e[2] if len(e) > 2 else 70, **k)
        if label or self.title: cam['label'] = label or self.title
        f = dict(name=name, cam=cam, things=l)
        if cut: f['cut'] = cut
        if self.extra: f.update(self.extra(t, e))
        return f

    def still(self, name, t, eye=None, label=None, cut=None, **k):
        self.d['frames'].append(self.frame(name, t, eye, label, cut, **{**self.back, **k}))


def film(name, *folders, rate=30):
    o = os.path.join(OUT, 'show', name + '.mp4'); os.makedirs(os.path.dirname(o), exist_ok=True)
    subprocess.run(['swift', 'tools/kinesis/film.swift', o, str(rate)] + list(folders), cwd=ROOT, check=True, capture_output=True)
    return o


# ------------------------------------------------------------------------------------------------ light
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


def view(s, name, eye, at, fov, fill, **k):
    l = []
    fill(lambda m, a, yaw=0, pose=None, **q: s.thing(m, a, yaw, pose, into=l, **q))
    return s.shot(name, eye, at, fov, things=l, **{**dict(top='8d9db3', low='b3bfce'), **k})
