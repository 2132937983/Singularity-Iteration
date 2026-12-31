"""The engineering lab: machines put together from solid parts, checked for parts that run into each other, and cut open.

A plant is a list of parts. Lengths are in pixels of the block (1 px = 1/16 m), x to the right as one looks at the front... of the block's
own axes: x 0..16 west to east, y up, z from the front (0) to the back. A part has a material, a shape, and, if it moves, the space it
sweeps. The lab fills a grid of 6 cells to a pixel and finds: parts that overlap (but for fits that are named), moving parts that touch
anything on their way, hot parts too near to what must stay cool, and shafts that hang in the air.

usage: lab.py check                    all plants; the exit code is 1 when something is wrong
       lab.py draw <folder>            section, exploded view and flow sheet of every plant
"""
import importlib
import math
import os
import pkgutil
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import kit  # noqa: E402,F401  (its materials)
from metal import MAT  # noqa: E402

N = 6           # cells to a pixel
PLANTS = {}


# ------------------------------------------------------------------------------------------------ shapes: a test for points
def box(x0, y0, z0, x1, y1, z1):
    return lambda x, y, z: (x >= x0) & (x < x1) & (y >= y0) & (y < y1) & (z >= z0) & (z < z1)


def rod(axis, a0, a1, p, r, inner=0, r1=None):
    """Round, along an axis from a0 to a1 about p (the other two coordinates in the order x y z); inner: hollow; r1: a cone."""
    i = 'xyz'.index(axis)

    def f(x, y, z):
        q = [x, y, z]
        a = q.pop(i)
        d = np.hypot(q[0] - p[0], q[1] - p[1])
        k = r if r1 is None else r + (r1 - r) * np.clip((a - a0) / (a1 - a0), 0, 1)
        return (a >= a0) & (a < a1) & (d <= k) & (d >= (inner if r1 is None else k - (r - inner) if inner else 0))
    return f


def shell(x0, y0, z0, x1, y1, z1, t, *holes):
    """A closed box of sheet with openings."""
    a, b = box(x0, y0, z0, x1, y1, z1), box(x0 + t, y0 + t, z0 + t, x1 - t, y1 - t, z1 - t)

    def f(x, y, z):
        s = a(x, y, z) & ~b(x, y, z)
        for h in holes:
            s &= ~h(x, y, z)
        return s
    return f


def union(*s):
    def f(x, y, z):
        o = s[0](x, y, z)
        for q in s[1:]:
            o = o | q(x, y, z)
        return o
    return f


def less(a, *b):
    def f(x, y, z):
        o = a(x, y, z)
        for q in b:
            o = o & ~q(x, y, z)
        return o
    return f


def helix(axis, a0, a1, p, r, wire, turns):
    """A coil of wire."""
    i = 'xyz'.index(axis)

    def f(x, y, z):
        q = [x, y, z]
        a = q.pop(i)
        u, v = q[0] - p[0], q[1] - p[1]
        d = np.hypot(u, v)
        w = np.arctan2(v, u) / math.tau
        pitch = (a1 - a0) / turns
        s = ((a - a0) / pitch - w + .5) % 1 - .5
        return (a >= a0) & (a < a1) & (np.hypot(d - r, s * pitch) <= wire)
    return f


def ramp_(x0, x1, z0, y0, z1, y1, t):
    """An inclined plate that falls from (z1, y1) at the back to (z0, y0) in front."""
    k = (y1 - y0) / (z1 - z0)
    return lambda x, y, z: (x >= x0) & (x < x1) & (z >= z0) & (z < z1) & (y - (y0 + k * (z - z0)) >= 0) & (y - (y0 + k * (z - z0)) < t)


class Part:
    def __init__(self, name, m, shape, k=5, group=0, sweep=None, hot=0, cool=False, on=None):
        """k: how light; group: which way it goes in the exploded view (dx, dy, dz); sweep: the space it needs when it moves; hot: how
        many pixels everything marked cool must keep away; on: the parts that carry it."""
        self.name, self.m, self.shape, self.k, self.group, self.sweep, self.hot, self.cool, self.on = name, m, shape, k, group, sweep, hot, cool, on


class Plant:
    def __init__(self, key, title, parts, fits=(), rides=(), flows=(), cut=('x', 8.0)):
        """fits: pairs that are joined (a flange, a weld); rides: pairs that move together."""
        self.key, self.title, self.parts, self.fits, self.flows, self.cut = key, title, parts, {frozenset(f) for f in fits}, flows, cut
        self.rides = {frozenset(f) for f in rides}
        PLANTS[key] = self


def grid(n=N, size=(16, 16, 16), at=(0, 0, 0)):
    g = [(np.arange(int(s * n)) + .5) / n + o for s, o in zip(size, at)]
    return np.meshgrid(*g, indexing='ij', sparse=True)


# ------------------------------------------------------------------------------------------------ checks
def check(p):
    g = grid()
    full = lambda s: np.broadcast_to(s(*g), (16 * N,) * 3)
    solid = [full(q.shape) for q in p.parts]
    wrong = []
    names = [q.name for q in p.parts]
    ok = lambda a, b: frozenset((a, b)) in p.fits
    cells = N ** 3
    for i, a in enumerate(p.parts):
        if not solid[i].any():
            wrong.append(f'{a.name}：没有体积')
        for j in range(i + 1, len(p.parts)):
            v = np.count_nonzero(solid[i] & solid[j]) / cells
            if v > .02 and not ok(a.name, names[j]):
                wrong.append(f'{a.name} 与 {names[j]} 穿插 {v:.2f} px³')
        if a.sweep is not None:
            s = full(a.sweep)
            for j, b in enumerate(p.parts):
                if j != i and not ok(a.name, b.name) and frozenset((a.name, b.name)) not in p.rides:
                    v = np.count_nonzero(s & solid[j]) / cells
                    if v > .02:
                        wrong.append(f'{a.name} 运动时碰到 {b.name} {v:.2f} px³')
        if a.hot:
            near = solid[i]
            for ax in range(3):     # as far as `hot` in each direction
                r = int(a.hot * N)
                c = np.cumsum(np.pad(near.astype(np.int32), [(r + 1, r) if k == ax else (0, 0) for k in range(3)]), axis=ax)
                n = near.shape[ax]
                near = (np.take(c, np.arange(2 * r + 1, 2 * r + 1 + n), ax) - np.take(c, np.arange(0, n), ax)) > 0
            for j, b in enumerate(p.parts):
                if b.cool and np.count_nonzero(near & solid[j]) > 0:
                    wrong.append(f'{a.name} 离 {b.name} 不足 {a.hot} px')
        # everything lies on something: it touches a neighbour (or is named as carried)
        t = solid[i]
        touch = False
        for ax in range(3):
            for sgn in (1, -1):
                m = np.roll(t, sgn, ax)
                for j in range(len(p.parts)):
                    if j != i and np.count_nonzero(m & solid[j] & ~t):
                        touch = True
                        break
                if touch: break
            if touch: break
        if not touch and a.on is None:
            wrong.append(f'{a.name} 悬空')
    return wrong


# ------------------------------------------------------------------------------------------------ pictures
FONT = '/System/Library/Fonts/Hiragino Sans GB.ttc'
INK, PAPER = (24, 32, 40), (236, 240, 243)
YAW, PITCH = math.radians(-32), math.radians(26)


def view_axes():
    """Right, up and into the picture, in block axes; one looks at the front (north) from the left and above."""
    f = np.array([math.sin(YAW) * math.cos(PITCH), -math.sin(PITCH), math.cos(YAW) * math.cos(PITCH)])
    r = np.array([-math.cos(YAW), 0, math.sin(YAW)])
    u = np.cross(f, r)
    if u[1] < 0: u = -u
    return r, u, f


def cast(ids, n, at, w, h, px, centre):
    """Rays through a grid of part numbers (0: air). Gives for each point of the picture the part, the side that was hit and the depth."""
    some = [np.nonzero(ids.any(axis=tuple(k for k in range(3) if k != i)))[0] for i in range(3)]
    lo = [int(v[0]) for v in some]
    ids = ids[tuple(slice(int(v[0]), int(v[-1]) + 1) for v in some)]
    at = [a + v / n for a, v in zip(at, lo)]
    r, u, f = view_axes()
    X, Y = np.meshgrid((np.arange(w) + .5 - w / 2) / px, (h / 2 - np.arange(h) - .5) / px)
    start = np.asarray(centre)[None, None] + X[..., None] * r + Y[..., None] * u - f * 40
    p = (start - np.asarray(at)) * n
    size = np.array(ids.shape)
    d = f.copy()
    d[np.abs(d) < 1e-9] = 1e-9
    a, b = (0 - p) / d, (size - p) / d
    near, far = np.minimum(a, b).max(-1), np.maximum(a, b).min(-1)
    hit = np.zeros((h, w), np.int32)
    side = np.zeros((h, w), np.int32)
    deep = np.full((h, w), 1e9)
    live = near < far
    t = np.maximum(near, 0) + 1e-4
    entry = np.argmax(np.minimum(a, b), -1)
    cell = np.floor(p + t[..., None] * d).astype(np.int64)
    step = np.sign(d).astype(np.int64)
    nxt = ((cell + (step > 0)) - p) / d
    dt = np.abs(1 / d)
    yy, xx = np.nonzero(live)
    c, nx, last, tt = cell[yy, xx], nxt[yy, xx], entry[yy, xx], t[yy, xx]
    while len(yy):
        inside = ((c >= 0) & (c < size)).all(1)
        yy, xx, c, nx, last, tt = (q[inside] for q in (yy, xx, c, nx, last, tt))
        if not len(yy): break
        v = ids[c[:, 0], c[:, 1], c[:, 2]]
        k = v > 0
        hit[yy[k], xx[k]] = v[k]; side[yy[k], xx[k]] = last[k]; deep[yy[k], xx[k]] = tt[k] / n
        yy, xx, c, nx, last, tt = (q[~k] for q in (yy, xx, c, nx, last, tt))
        ax = np.argmin(nx, 1)
        i = np.arange(len(ax))
        tt = nx[i, ax]
        c = c.copy(); nx = nx.copy()
        c[i, ax] += step[ax]; nx[i, ax] += dt[ax]
        last = ax
    return hit, side, deep


def paint(parts, hit, side, deep, cut=None):
    """Light by the side, a clean ink line wherever another part, another side or a step in depth begins."""
    h, w = hit.shape
    im = np.full((h, w, 3), PAPER, float)
    light = (.72, 1.12, .92)
    for i, p in enumerate(parts, 1):
        m = hit == i
        for s in range(3):
            q = m & (side == s)
            im[q] = np.minimum(255, np.array(MAT[p.m][p.k]) * light[s])
    if cut is not None:     # the cut itself is flat and bright, so the eye reads it as the sheet it is drawn on
        for i, p in enumerate(parts, 1):
            q = (hit == i) & cut
            im[q] = np.array(MAT[p.m][min(8, p.k + 1)]) * .75 + 255 * .25
    line = np.zeros((h, w), bool)
    for ax in (0, 1):
        a = np.diff(hit, axis=ax) != 0
        b = (np.diff(side, axis=ax) != 0) & (np.abs(np.diff(deep, axis=ax)) > .35)
        c = (np.abs(np.diff(deep, axis=ax)) > .8) & (np.abs(np.diff(deep, axis=ax)) < 1e6)
        q = a | b | c
        line[1:, :][q if ax == 0 else np.zeros((h - 1, w), bool)] = True
        if ax == 1: line[:, 1:][q] = True
    im[line] = im[line] * .25 + np.array(INK) * .75
    return im.astype(np.uint8)


def fill(parts, size, at, shift=None):
    """The part in each cell (its number, 0: air). Each part is looked for only where it can be: in its own block and 1 px around."""
    ids = np.zeros([int(s * N) for s in size], np.int16)
    g = grid(N, (18, 18, 18), (-1, -1, -1))
    for i, p in enumerate(parts, 1):
        m = np.broadcast_to(p.shape(*g), (18 * N,) * 3)
        o = [int(round((d - 1 - a) * N)) for d, a in zip(shift(p) if shift else (0, 0, 0), at)]
        lo = [max(0, -v) for v in o]
        hi = [min(18 * N, n - v) for v, n in zip(o, ids.shape)]
        ids[tuple(slice(v + a, v + b) for v, a, b in zip(o, lo, hi))][m[tuple(slice(a, b) for a, b in zip(lo, hi))]] = i
    return ids


def project(q, w, h, px, centre):
    r, u, _ = view_axes()
    v = np.asarray(q, float) - centre
    return w / 2 + v @ r * px, h / 2 - v @ u * px


def shrink(a, k=2):
    im = Image.fromarray(a)
    return im.resize((im.width // k, im.height // k), Image.LANCZOS)


def section(p, px=26, w=620, h=600):
    """One half taken away. The hull is cut too; what turns is left whole."""
    axis, at = p.cut
    i = 'xyz'.index(axis)
    ids = fill(p.parts, (16, 16, 16), (0, 0, 0))
    k = int(at * N)
    whole = {n for n, q in enumerate(p.parts, 1) if q.sweep is not None}
    sl = [slice(None)] * 3
    sl[i] = slice(k, None) if axis == 'x' else slice(0, k)
    gone = ids[tuple(sl)]
    gone[~np.isin(gone, list(whole))] = 0
    W, H = w * 2, h * 2
    c = (8, 8, 8)
    hit, side, deep = cast(ids, N, (0, 0, 0), W, H, px * 2, c)
    # where the ray met the plane of the cut
    r, u, f = view_axes()
    X, Y = np.meshgrid((np.arange(W) + .5 - W / 2) / (px * 2), (H / 2 - np.arange(H) - .5) / (px * 2))
    pos = (np.asarray(c) - f * 40)[i] + X * r[i] + Y * u[i] + deep * f[i]
    cut = (side == i) & (np.abs(pos - at) < .12)
    return shrink(paint(p.parts, hit, side, deep, cut)), hit[::2, ::2]


def exploded(p, px=15, w=900, h=760):
    size, at = (56, 52, 56), (-20, -18, -20)
    ids = fill(p.parts, size, at, lambda q: q.group or (0, 0, 0))
    hit, side, deep = cast(ids, N, at, w * 2, h * 2, px * 2, (8, 8, 8))
    return shrink(paint(p.parts, hit, side, deep)), hit[::2, ::2]


FLOW = {'料': (198, 112, 40), '电': (206, 168, 0), '热': (206, 58, 36), '气': (58, 128, 190), '力': (70, 84, 96), '油': (120, 86, 24), '光': (30, 160, 176)}


def label(im, p, px, ids=None, flows=True):
    """Numbers on the parts, their names beside, and the ways of matter and energy as arrows."""
    w, h = im.size
    out = Image.new('RGB', (w + 300, h), PAPER)
    out.paste(im, (0, 0))
    d = ImageDraw.Draw(out)
    f = lambda s: ImageFont.truetype(FONT, s)
    d.text((16, 12), p.title, fill=INK, font=f(20))
    for i, q in enumerate(p.parts, 1):
        y = 44 + (i - 1) * 23
        d.ellipse((w + 4, y, w + 22, y + 18), fill=tuple(MAT[q.m][q.k]), outline=INK)
        d.text((w + 13, y + 9), str(i), fill=INK if sum(MAT[q.m][q.k]) > 330 else (255, 255, 255), font=f(11), anchor='mm')
        d.text((w + 30, y + 9), q.name, fill=INK, font=f(14), anchor='lm')
    if flows:
        used = []
        for kind, pts in p.flows:
            c = FLOW[kind]
            q = [project(v, w, h, px, (8, 8, 8)) for v in pts]
            d.line(q, fill=(255, 255, 255), width=7, joint='curve'); d.line(q, fill=c, width=4, joint='curve')
            (x0, y0), (x1, y1) = q[-2], q[-1]
            a = math.atan2(y1 - y0, x1 - x0)
            t = lambda s, l: (x1 + math.cos(a + s) * l, y1 + math.sin(a + s) * l)
            d.polygon([t(0, 9), t(2.5, 11), t(-2.5, 11)], fill=c, outline=(255, 255, 255))
            if kind not in used: used.append(kind)
        names = {'料': '物料', '电': '电能', '热': '热量', '气': '空气与烟气', '力': '机械功', '油': '液压油', '光': '约束场'}
        for i, k in enumerate(used):
            d.line((w + 6, h - 24 * (len(used) - i), w + 30, h - 24 * (len(used) - i)), fill=FLOW[k], width=5)
            d.text((w + 38, h - 24 * (len(used) - i)), names[k], fill=INK, font=f(14), anchor='lm')
    return out


def number(im, p, hit):
    """The number of each part where most of it is seen."""
    w, h = im.size
    d = ImageDraw.Draw(im)
    fnt = ImageFont.truetype(FONT, 12)
    for i in range(1, len(p.parts) + 1):
        yy, xx = np.nonzero(hit == i)
        if len(yy) < 25: continue
        # the point deepest inside the part's picture
        m = hit == i
        best, bp = -1, None
        for s in range(0, len(yy), max(1, len(yy) // 160)):
            y, x = yy[s], xx[s]
            r = 0
            while r < 14 and y - r >= 0 and x - r >= 0 and y + r < h and x + r < w and m[y - r, x] and m[y + r, x] and m[y, x - r] and m[y, x + r]: r += 1
            v = r - .004 * math.hypot(y - yy.mean(), x - xx.mean())
            if v > best: best, bp = v, (x, y)
        x, y = bp
        d.ellipse((x - 9, y - 9, x + 9, y + 9), fill=(255, 255, 255), outline=INK)
        d.text((x, y), str(i), fill=INK, font=fnt, anchor='mm')
    return im


def load():
    import plant
    for m in sorted(pkgutil.iter_modules(plant.__path__), key=lambda m: m.name):
        importlib.import_module('plant.' + m.name)
    return PLANTS


def draw(key, folder):
    p = load()[key]
    im, hit = section(p)
    label(number(im, p, hit), p, 26).quantize(128, dither=0).save(os.path.join(folder, p.key + '_section.png'), optimize=True)
    ex, hit = exploded(p)
    ImageDraw.Draw(ex).text((16, 12), p.title + '：装配', fill=INK, font=ImageFont.truetype(FONT, 20))
    number(ex, p, hit).quantize(128, dither=0).save(os.path.join(folder, p.key + '_exploded.png'), optimize=True)
    return key


def main():
    load()
    if sys.argv[1] == 'check':
        bad = 0
        for p in PLANTS.values():
            w = check(p)
            bad += len(w)
            print(f'{p.title}：{len(p.parts)} 个零件，' + ('通过' if not w else f'{len(w)} 处问题'))
            for q in w: print('   ', q)
        sys.exit(1 if bad else 0)
    os.makedirs(sys.argv[2], exist_ok=True)
    from concurrent.futures import ProcessPoolExecutor
    keys = sys.argv[3:] or list(PLANTS)
    with ProcessPoolExecutor(3) as pool:
        for k in pool.map(draw, keys, [sys.argv[2]] * len(keys)):
            print(k)


if __name__ == '__main__':
    import lab      # the plants know it by this name
    lab.main()
