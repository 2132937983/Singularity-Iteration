"""PROJECT FORGE: pixel art from geometry. Every texel knows where it is on the solid: which way its face looks, how deep it lies, how far
the next edge is. Its colour is one step of the ramp of its material; nothing is blurred, nothing is photographed.
"""
import math, os, subprocess, tempfile
import numpy as np
from hard import Face

HERE = os.path.dirname(os.path.abspath(__file__))


def ramp(s):
    return [tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) for h in s.split()]


class Mat:
    """ramp: dark to light; base: where a plain face sits (0..1); facing: how much the way it looks changes it; gloss: bands of a polished
    metal; grain: 'brushed', 'weave', 'rib', 'hex', 'cast' or ''; edge: how much a bevel stands out; glow: 0..1 light of its own."""

    def __init__(self, colours, base=0.45, facing=0.34, gloss=0.0, grain='', amount=0.05, edge=0.16, glow=0, deep=0.5, bands=0):
        self.ramp, self.base, self.facing, self.gloss, self.grain, self.amount, self.edge, self.glow, self.deep, self.bands = ramp(colours), base, facing, gloss, grain, amount, edge, glow, deep, bands


LIGHT = np.array([0.28, 0.84, 0.46])
LIGHT = LIGHT / np.linalg.norm(LIGHT)


def noise(ix, iy, seed):
    h = (ix.astype(np.int64) * 374761393 + iy.astype(np.int64) * 668265263 + int(seed) * 1274126177) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((h ^ (h >> 16)) & 0xFFFF) / 65535.0


def frame(f):
    """Right and up of a face: up is up in the world as far as it can be."""
    n = f.normal
    up = np.array([0, 1, 0]) if abs(n[1]) < 0.8 else np.array([0, 0, 1 if n[1] > 0 else -1])
    u = up - n * np.dot(up, n)
    u /= np.linalg.norm(u)
    r = np.cross(u, n)
    # a long thin face lies along its longest edge
    v = f.v
    e = max(((v[(i + 1) % len(v)] - v[i]) for i in range(len(v))), key=lambda d: np.dot(d, d))
    l = np.linalg.norm(e)
    if l > 1e-6:
        e = e / l
        a, b = np.dot(e, r), np.dot(e, u)
        if abs(a) >= abs(b):
            r = e * np.sign(a)
            u = np.cross(n, r)
        else:
            u = e * np.sign(b)
            r = np.cross(u, n)
    return r, u, n


class Tile:
    def __init__(self, f, density):
        self.f = f
        self.r, self.u, self.n = frame(f)
        a, b = f.v @ self.r, f.v @ self.u
        self.a0, self.b0, self.w, self.h = a.min(), b.min(), np.ptp(a), np.ptp(b)
        self.W, self.H = max(1, int(round(self.w * density))), max(1, int(round(self.h * density)))
        self.pa = (a - self.a0) / max(self.w, 1e-9) * self.W      # the corners in texels
        self.pb = (b - self.b0) / max(self.h, 1e-9) * self.H

    def grid(self):
        i, j = np.meshgrid(np.arange(self.W) + 0.5, np.arange(self.H) + 0.5)
        return i, j                                                # rows from the bottom up

    def points(self):
        i, j = self.grid()
        d = self.f.v @ self.n
        p = ((self.a0 + i / self.W * self.w)[..., None] * self.r + (self.b0 + j / self.H * self.h)[..., None] * self.u + d.mean() * self.n)
        return p


def occlusion(faces, tiles, reach):
    """How open every texel lies (0 shut, 1 free): rays against the whole asset, half as strong against another component."""
    tri, grp = [], []
    for f in faces:
        g = f.part.group
        for i in range(1, len(f.v) - 1):
            tri.append(np.concatenate([f.v[0], f.v[i], f.v[i + 1]]))
            grp.append(g)
    pts = []
    for t in tiles:
        p = t.points().reshape(-1, 3)
        c = t.f.v.mean(0)
        p = p + (c - p) * 0.04 + t.n * 0.02
        pts.append(np.hstack([p, np.repeat(t.n[None], len(p), 0), np.full((len(p), 1), t.f.part.group)]))
    pts = np.vstack(pts)
    tri = np.array(tri)
    with tempfile.TemporaryDirectory() as d:
        a, b = os.path.join(d, 'in'), os.path.join(d, 'out')
        with open(a, 'wb') as o:
            o.write(np.array([len(tri), len(pts)], '>i4').tobytes())
            o.write(np.hstack([tri, np.array(grp)[:, None]]).astype('>f4').tobytes())
            o.write(pts.astype('>f4').tobytes())
        java(['Occlusion', a, b, str(reach)])
        v = np.frombuffer(open(b, 'rb').read(), '>f4').astype(float)
    out, k = [], 0
    for t in tiles:
        m = t.W * t.H
        out.append(v[k:k + m].reshape(t.H, t.W))
        k += m
    return out


def java(args):
    root = os.path.abspath(os.path.join(HERE, '..', '..'))
    subprocess.run(['sh', os.path.join(HERE, 'run.sh'), 'java'] + args, cwd=root, check=True)


def edges(faces):
    """For every edge of every face: how it meets its neighbour: 1 outwards, -1 inwards, 0 flat or open."""
    at = {}
    key = lambda p: (round(p[0], 2), round(p[1], 2), round(p[2], 2))
    for f in faces:
        for i in range(len(f.v)):
            at.setdefault((f.part.name,) + tuple(sorted((key(f.v[i]), key(f.v[(i + 1) % len(f.v)])))), []).append(f)
    out = {}
    for f in faces:
        n, row = f.normal, []
        for i in range(len(f.v)):
            o = [g for g in at[(f.part.name,) + tuple(sorted((key(f.v[i]), key(f.v[(i + 1) % len(f.v)]))))] if g is not f]
            if not o:
                row.append((0, None))
                continue
            g = o[0]
            d = np.dot(g.v.mean(0) - f.v[i], n)
            ang = math.degrees(math.acos(max(-1, min(1, np.dot(n, g.normal)))))
            row.append((0 if ang < 14 else (1 if d < 0 else -1), g))
        out[id(f)] = row
    return out


def paint(tile, mats, ao, row, seed):
    f, W, H = tile.f, tile.W, tile.H
    i, j = tile.grid()
    P = tile.points()
    n = tile.n
    name = np.full((H, W), 0)
    names = [f.mat]
    extra = np.zeros((H, W))
    for mat, lo, hi, dr, tone in f.part.marks:
        if dr is not None and np.dot(dr, n) < 0.5:
            continue
        m = np.all((P >= lo - 1e-3) & (P <= hi + 1e-3), axis=2)
        if not m.any():
            continue
        if mat:
            names.append(mat)
            name[m] = len(names) - 1
        extra[m] += tone / 8
    for ax, at, lo, hi, tone, dr in f.part.seams:
        if dr is not None and np.dot(dr, n) < 0.5:
            continue
        a = np.eye(3)[ax] if isinstance(ax, int) else ax
        across = a - n * np.dot(a, n)
        l = np.linalg.norm(across)
        if l < 0.35:
            continue
        d = (P @ a - at) / l
        px = 0.5 / (W / max(tile.w, 1e-6) if abs(np.dot(across / l, tile.r)) > 0.7 else H / max(tile.h, 1e-6))
        m = (d > -px) & (d <= px) & np.all((P >= lo - 1e-3) & (P <= hi + 1e-3), axis=2)
        extra[m] += tone / 8
        m2 = (d > px) & (d <= 3 * px) & np.all((P >= lo - 1e-3) & (P <= hi + 1e-3), axis=2)
        if tone < 0:
            extra[m2 & (np.dot(a, [0.3, 1, 0.3]) < 0)] += 0.7 / 8
    out = np.zeros((H, W, 3), np.uint8)
    for k, mn in enumerate(names):
        sel = name == k
        if not sel.any():
            continue
        m = mats[mn]
        t = np.full((H, W), m.base) + extra
        if m.glow:
            # light: hottest along its middle
            di = np.minimum(i, W - i) / max(W / 2, 1)
            dj = np.minimum(j, H - j) / max(H / 2, 1)
            t += 0.30 * np.minimum(di, dj) if min(W, H) > 2 else 0.1
        else:
            look = np.dot(n, LIGHT)
            t += m.facing * (look * 0.62 - 0.12 + (0.10 if n[2] > 0.5 else 0))
            if m.gloss:
                # a polished face mirrors a sky, a horizon and a floor; where depends on how it lies
                s = (P @ np.array([0.30, 0.86, 0.34])) * 0.11 + n[1] * 0.9 + n[2] * 0.35 + abs(n[0]) * 0.55
                band = np.sin(s * 2 * math.pi * 0.72)
                t += m.gloss * np.sign(band) * np.abs(band) ** 0.7
            if H > 3:
                t += 0.07 * (j / H - 0.5) * (1 if abs(n[1]) < 0.8 else 0.4)
            t -= m.deep * (1 - ao) ** 1.15
            gi, gj = np.floor(P @ tile.r * 2), np.floor(P @ tile.u * 2)
            if m.grain == 'brushed':
                t += m.amount * (noise(np.floor(gi / 5 + noise(gj * 0, gj, seed) * 7), gj, seed + 3) - 0.5) * 2
            elif m.grain == 'cast':
                t += m.amount * (noise(np.floor(gi / 2), np.floor(gj / 2), seed) - 0.5) * 2
            elif m.grain == 'weave':
                t += m.amount * (((gi + gj) % 2) * 2 - 1)
            elif m.grain == 'rib':
                t += m.amount * ((gj % 2) * 2 - 1)
            elif m.grain == 'hex':
                t += m.amount * (((np.floor(gi / 2) + gj) % 2) * 2 - 1) * (noise(np.floor(gi / 2), gj, seed) > 0.35)
            if f.bevel:
                t += m.edge * (0.55 + 0.75 * max(-0.6, look))
            elif min(W, H) >= 3:
                for e, (bend, g) in enumerate(row):
                    if not bend or g.bevel and bend > 0:
                        continue
                    ax, ay, bx, by = tile.pa[e], tile.pb[e], tile.pa[(e + 1) % len(f.v)], tile.pb[(e + 1) % len(f.v)]
                    dx, dy = bx - ax, by - ay
                    l = math.hypot(dx, dy)
                    if l < 1.2:
                        continue
                    d = ((i - ax) * -dy + (j - ay) * dx) / l
                    s = ((i - ax) * dx + (j - ay) * dy) / l
                    near = (np.abs(d) < 1.0) & (s > -0.5) & (s < l + 0.5)
                    if bend > 0:
                        up = np.dot((f.v[e] + f.v[(e + 1) % len(f.v)]) / 2 - f.v.mean(0), LIGHT)
                        t[near] += m.edge * (0.8 if up > 0 else -0.35)
                    else:
                        t[near] -= m.edge * 0.7
            if f.inner:
                t -= 0.10
        idx = np.clip(np.floor(t * len(m.ramp)), 0, len(m.ramp) - 1).astype(int)
        out[sel] = np.array(m.ramp, np.uint8)[idx][sel]
    return out[::-1]                                               # rows from the top down


def pack(images):
    """Shelves: places for rectangles in the smallest texture (a power of two each way) that takes them. Equal pictures share a place."""
    order = sorted(range(len(images)), key=lambda k: (-images[k].shape[0], -images[k].shape[1]))
    area = sum(im.shape[0] * im.shape[1] for im in images)
    sizes = sorted(((w, h) for w in (16, 32, 64, 128, 256, 512) for h in (16, 32, 64, 128, 256, 512) if w * h >= area and w >= h and w <= 4 * h), key=lambda s: s[0] * s[1])
    for W, H in sizes:
        sky = [0] * W
        at, ok = {}, True
        for k in order:
            h, w = images[k].shape[:2]
            best = None
            if w > W:
                ok = False
                break
            x = 0
            while x + w <= W:
                y = max(sky[x:x + w])
                if best is None or y < best[0]:
                    best = (y, x)
                x += 1
            if best is None or best[0] + h > H:
                ok = False
                break
            at[k] = (best[1], best[0])
            for q in range(best[1], best[1] + w):
                sky[q] = best[0] + h
        if ok:
            return W, H, at
    raise ValueError('too much for one texture: %d texels' % area)
