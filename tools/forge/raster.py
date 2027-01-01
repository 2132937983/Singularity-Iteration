"""A small software renderer for block models: exact texels (nearest), the game's face shading, smooth-lighting style ambient
occlusion between full blocks, translucency and full-bright quads. Orthographic or perspective. numpy only, no game classes.
"""
import math

import numpy as np

import assets as A

SHADE = {'up': 1.0, 'down': 0.5, 'north': 0.8, 'south': 0.8, 'east': 0.6, 'west': 0.6}
NORMAL = {'up': (0, 1, 0), 'down': (0, -1, 0), 'north': (0, 0, -1), 'south': (0, 0, 1), 'east': (1, 0, 0), 'west': (-1, 0, 0)}


def corners(f, t, d):
    """The corners of a face in texture order: (u0,v0) (u1,v0) (u1,v1) (u0,v1)."""
    x0, y0, z0 = f
    x1, y1, z1 = t
    return np.array({'north': [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)],
                     'south': [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
                     'east': [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)],
                     'west': [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],
                     'up': [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)],
                     'down': [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)]}[d], float)


def default_uv(f, t, d):
    x0, y0, z0 = f
    x1, y1, z1 = t
    return {'north': (16 - x1, 16 - y1, 16 - x0, 16 - y0), 'south': (x0, 16 - y1, x1, 16 - y0),
            'east': (16 - z1, 16 - y1, 16 - z0, 16 - y0), 'west': (z0, 16 - y1, z1, 16 - y0),
            'up': (x0, z0, x1, z1), 'down': (x0, 16 - z1, x1, 16 - z0)}[d]


def axis_rot(axis, deg):
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)
    return np.array({'x': [[1, 0, 0], [0, c, -s], [0, s, c]], 'y': [[c, 0, s], [0, 1, 0], [-s, 0, c]],
                     'z': [[c, -s, 0], [s, c, 0], [0, 0, 1]]}[axis], float)


class Quad:
    __slots__ = ('p', 'uv', 'tex', 'n', 'shade', 'glow', 'tint', 'alpha', 'ao', 'soft')

    def __init__(self, p, uv, tex, n, shade=True, glow=0.0, tint=(1, 1, 1), alpha=1.0, ao=None, soft=0.0):
        self.p, self.uv, self.tex, self.n, self.shade, self.glow, self.tint, self.alpha, self.ao = p, uv, tex, n, shade, glow, tint, alpha, ao
        self.soft = soft


def shade_of(n):
    """The directional light of the game for any normal (net.minecraft.client.renderer: x 0.6, z 0.8, up 1, down 0.5)."""
    x, y, z = n
    return min(1.0, x * x * 0.6 + y * y * ((3 + y) / 4) + z * z * 0.8)


def element_quads(els, tex, pick=None, joint=None):
    out = []
    for e in els:
        f, t = e['from'], e['to']
        R = None
        if e.get('rotation'):
            r = e['rotation']
            R = axis_rot(r['axis'], r['angle'])
            o = np.array(r['origin'], float)
        for d, fd in e.get('faces', {}).items():
            ref = fd['texture']
            if ref == '#joint' and joint:
                ref = joint(d)
            ref = tex.get(ref[1:], ref) if isinstance(ref, str) and ref.startswith('#') else ref
            im = pick(ref) if pick else A.texture(ref)
            if im is None:
                im = np.array([[[255, 0, 255, 255], [0, 0, 0, 255]], [[0, 0, 0, 255], [255, 0, 255, 255]]], np.uint8)
            p = corners(f, t, d)
            n = np.array(NORMAL[d], float)
            if R is not None:
                p = (p - o) @ R.T + o
                n = R @ n
            if e.get('turn'):       # of our own loader: about the upright line through the middle
                T = axis_rot('y', e['turn'])
                p = (p - 8) @ T.T + 8
                n = T @ n
            u0, v0, u1, v1 = fd.get('uv') or default_uv(f, t, d)
            uv = np.array([(u0, v0), (u1, v0), (u1, v1), (u0, v1)], float) / 16
            k = (fd.get('rotation', 0) // 90) % 4
            uv = np.roll(uv, k, axis=0)
            glow = fd.get('neoforge_data', e.get('neoforge_data', {})).get('block_light', 0) >= 10
            out.append(Quad(p / 16, uv, im, n, e.get('shade', True), float(glow)))
    return out


def turned(quads, x=0, y=0):
    """The block state rotation: x then y, as the game does it (both clockwise seen from the positive end)."""
    if not x and not y:
        return quads
    R = axis_rot('y', -y) @ axis_rot('x', -x)
    c = np.array([.5, .5, .5])
    return [Quad((q.p - c) @ R.T + c, q.uv, q.tex, R @ q.n, q.shade, q.glow, q.tint, q.alpha, q.ao, q.soft) for q in quads]


def moved(quads, at):
    at = np.array(at, float)
    return [Quad(q.p + at, q.uv, q.tex, q.n, q.shade, q.glow, q.tint, q.alpha, q.ao, q.soft) for q in quads]


def model_quads(ref, pick=None, frame=None, joint=None):
    """frame: what motion.play says about the parts of a machine at one moment; without it they stand as in the chunk mesh."""
    d = A.model_json(ref) or {}
    if d.get('loader') == 'neoforge:composite':
        out = []
        for ch in d.get('children', {}).values():
            tex, els, _ = A.model(ch['parent']) if 'parent' in ch else ({}, ch.get('elements', []), None)
            own = {**d.get('textures', {}), **ch.get('textures', {})}
            out += element_quads(ch.get('elements', els), {**tex, **own}, pick)
        return out
    tex, els, loader = A.model(ref)
    name, r = '', ref
    while joint and r and 'builtin/' not in r and not name:
        name, r = (A.model_json(r) or {}).get('joint', ''), (A.model_json(r) or {}).get('parent')
    out = element_quads(els, tex, pick, (lambda d: joint(name, d)) if name else None)
    m = A.machine(ref)
    if m:
        import motion
        rig, running = m
        frame = frame or motion.still(rig, running)
        for part, at in zip(rig.get('parts', []), frame['parts']):
            if at and len(at) > 16:
                out += shaped(at, pick)
            elif at:
                out += placed(element_quads(part.get('elements', []), tex, pick), at)
    return out


def shaped(at, pick=None):
    """Goods in the shape of their kind: behind the sixteen numbers stand its name and the colours of the five tones."""
    ref = 'mio_icif:block/works/goods'
    tex, _, _ = A.model(ref)
    out = []
    for part in A.machine(ref)[0]['parts']:
        name, tone = part['name'].split('_')
        if name == at[16]:
            k = 17 + int(tone) * 3
            out += placed(element_quads(part['elements'], tex, pick), [*at[:12], *at[k:k + 3], at[15]])
    return out


def placed(quads, at):
    """Quads of a part where the motion has put it: twelve numbers, three of colour, one of its own light."""
    m = np.array(at[:12], float).reshape(3, 4)
    R, t, tint, own = m[:, :3], m[:, 3], tuple(at[12:15]), at[15]
    out = []
    for q in quads:
        n = R @ q.n
        k = np.linalg.norm(n)
        if k > 1e-6:
            out.append(Quad(q.p @ R.T + t, q.uv, q.tex, n / k, q.shade, own, tint, q.alpha, q.ao, q.soft))
    return out


AROUND = {'down': 'south west north east', 'up': 'north east south west', 'north': 'up west down east', 'south': 'up east down west',
          'west': 'up south down north', 'east': 'up north down south'}


def joints(want, x, y):
    """The picture of a face of a bank's casing: which of its edges are open (MachineModel.jointed)."""
    R = axis_rot('y', -y) @ axis_rot('x', -x)

    def world(d):
        n = np.round(R @ np.array(NORMAL[d], float)).astype(int)
        return next(k for k, v in NORMAL.items() if tuple(n) == v)

    def pick(name, d):
        open_ = sum(1 << i for i, e in enumerate(AROUND[d].split()) if want.get(world(e)) != 'true')
        return f"{name}_{'top' if d in ('up', 'down') else 'side'}_{open_}"
    return pick


def block_quads(block, want=None, pick=None, frame=None):
    out = []
    for m, x, y in A.state_models(block, want):
        out += turned(model_quads(m, pick, frame, joints(want or {}, x, y)), x, y)
    for q in out: q.soft = .5 if not block.startswith('minecraft') else 0
    return out


class View:
    """yaw 0 looks at the north face from the north; pitch is the height of the eye above the horizon."""

    def __init__(self, w, h, yaw=30, pitch=30, scale=64, center=(.5, .5, .5), fov=None, dist=8, bg=(0, 0, 0, 0), light=1.0):
        self.w, self.h, self.scale, self.c, self.fov, self.dist = w, h, scale, np.array(center, float), fov, dist
        a, b = math.radians(yaw), math.radians(pitch)
        # the direction from the scene to the eye
        self.eye = np.array([-math.sin(a) * math.cos(b), math.sin(b), -math.cos(a) * math.cos(b)])
        self.right = np.array([-math.cos(a), 0, math.sin(a)])
        self.up = np.cross(self.eye, self.right)
        self.light = light
        self.img = np.zeros((h, w, 4), float)
        self.img[:] = np.array(bg, float)
        self.z = np.full((h, w), -1e18)

    def project(self, p):
        q = p - self.c
        x, y, d = q @ self.right, q @ self.up, q @ self.eye
        if self.fov:
            w = (self.dist - d) / self.dist
            return self.w / 2 + x * self.scale / w, self.h / 2 - y * self.scale / w, w, d
        return self.w / 2 + x * self.scale, self.h / 2 - y * self.scale, np.ones(len(p)), d

    def draw(self, quads):
        solid = [q for q in quads if q.alpha >= 1 and not self._clear(q)]
        clear = [q for q in quads if not (q.alpha >= 1 and not self._clear(q))]
        for q in solid:
            self.quad(q)
        clear.sort(key=lambda q: float((q.p.mean(0) - self.c) @ self.eye))
        for q in clear:
            self.quad(q, True)
        return self

    _seen = {}

    def _clear(self, q):
        k = id(q.tex)
        if k not in self._seen:
            a = q.tex[..., 3]
            self._seen[k] = (bool(((a > 25) & (a < 250)).any()), q.tex)
        return self._seen[k][0]

    def quad(self, q, blend=False):
        toward = self.eye if not self.fov else (self.c + self.eye * self.dist - q.p.mean(0))
        if q.n @ toward <= 1e-6:
            return
        x, y, w, d = self.project(q.p)
        if (w <= 0.02).any():
            return
        x0, x1 = max(0, math.floor(x.min())), min(self.w, math.ceil(x.max()) + 1)
        y0, y1 = max(0, math.floor(y.min())), min(self.h, math.ceil(y.max()) + 1)
        if x0 >= x1 or y0 >= y1:
            return
        # screen = (a + s*b + t*c) / w : a homography from (s, t) to the screen (the quad is a parallelogram in space)
        X, Y = x * w, y * w
        M = np.array([[X[1] - X[0], X[3] - X[0], X[0]], [Y[1] - Y[0], Y[3] - Y[0], Y[0]], [w[1] - w[0], w[3] - w[0], w[0]]])
        det = np.linalg.det(M)
        if abs(det) < 1e-9:
            return
        I = np.linalg.inv(M)
        gx, gy = np.meshgrid(np.arange(x0, x1) + .5, np.arange(y0, y1) + .5)
        S = I[0, 0] * gx + I[0, 1] * gy + I[0, 2]
        T = I[1, 0] * gx + I[1, 1] * gy + I[1, 2]
        W = I[2, 0] * gx + I[2, 1] * gy + I[2, 2]
        with np.errstate(divide='ignore', invalid='ignore'):
            s, t = S / W, T / W
        inside = (s >= -1e-9) & (s < 1 + 1e-9) & (t >= -1e-9) & (t < 1 + 1e-9) & (W > 0)
        if not inside.any():
            return
        s, t = np.clip(np.nan_to_num(s), 0, 1), np.clip(np.nan_to_num(t), 0, 1)
        depth = d[0] + (d[1] - d[0]) * s + (d[3] - d[0]) * t
        zb = self.z[y0:y1, x0:x1]
        ok = inside & (depth > zb + 1e-7)
        if not ok.any():
            return
        uv = q.uv
        u = uv[0, 0] + (uv[1, 0] - uv[0, 0]) * s + (uv[3, 0] - uv[0, 0]) * t
        v = uv[0, 1] + (uv[1, 1] - uv[0, 1]) * s + (uv[3, 1] - uv[0, 1]) * t
        th, tw = q.tex.shape[:2]
        # a hair inside the face, as the game shrinks its sprites
        cu, cv = uv[:, 0].mean(), uv[:, 1].mean()
        u, v = u + (cu - u) * 1e-4, v + (cv - v) * 1e-4
        c = q.tex[np.clip((v * th).astype(int), 0, th - 1), np.clip((u * tw).astype(int), 0, tw - 1)].astype(float) / 255
        a = c[..., 3] * q.alpha
        ok &= a > (0.004 if blend else 0.1)
        k = (1 - (1 - shade_of(q.n)) * (1 - q.soft) if q.shade else 1.0) * self.light
        if q.ao is not None:
            ao = q.ao
            k = k * ((ao[0] * (1 - s) + ao[1] * s) * (1 - t) + (ao[3] * (1 - s) + ao[2] * s) * t)
            k = k[..., None]
        k = k + (1 - k) * q.glow
        rgb = c[..., :3] * np.array(q.tint) * k
        im = self.img[y0:y1, x0:x1]
        if blend:
            aa = a[..., None]
            under = im[..., 3:4]
            na = aa + under * (1 - aa)
            nr = (rgb * aa + im[..., :3] * under * (1 - aa)) / np.maximum(na, 1e-6)
            im[ok] = np.concatenate([nr, na], -1)[ok]
        else:
            im[ok] = np.concatenate([rgb, np.ones_like(a)[..., None]], -1)[ok]
            zb[ok] = depth[ok]

    def add(self, x, y, r, color, strength=1.0):
        """An additive soft spot on the screen (particles, sparks), depth ignored."""
        x0, x1, y0, y1 = max(0, int(x - r)), min(self.w, int(x + r) + 1), max(0, int(y - r)), min(self.h, int(y + r) + 1)
        if x0 < x1 and y0 < y1:
            self.img[y0:y1, x0:x1, :3] = np.minimum(1, self.img[y0:y1, x0:x1, :3] + np.array(color) * strength)

    def out(self):
        return (np.clip(self.img, 0, 1) * 255 + .5).astype(np.uint8)


# ---------------------------------------------------------------------------------------------------- scenes of full blocks
def ambient(quads_by_pos, solid):
    """Smooth-lighting ambient occlusion of the outer faces, from which neighbours are solid."""
    lvl = [0.5, 0.7, 0.85, 1.0]
    for pos, quads in quads_by_pos.items():
        for q in quads:
            n = np.round(q.n).astype(int)
            if abs(q.n - n).max() > 1e-3 or abs(n).sum() != 1:
                continue
            ax = int(np.argmax(abs(n)))
            face = pos[ax] + (1 if n[ax] > 0 else 0)
            if abs(q.p[:, ax] - face).max() > 1e-3:
                continue
            base = tuple(np.array(pos) + n)
            o = [i for i in range(3) if i != ax]
            ao = []
            for c in q.p:
                k = []
                f = [c[i] - pos[i] for i in o]
                # bilinear between the four block corners, as the game does for smaller faces
                tot = 0
                for a in (0, 1):
                    for b in (0, 1):
                        w = (f[0] if a else 1 - f[0]) * (f[1] if b else 1 - f[1])
                        s1 = list(base); s1[o[0]] += 1 if a else -1
                        s2 = list(base); s2[o[1]] += 1 if b else -1
                        s3 = list(base); s3[o[0]] += 1 if a else -1; s3[o[1]] += 1 if b else -1
                        h1, h2, h3 = tuple(s1) in solid, tuple(s2) in solid, tuple(s3) in solid
                        val = 0 if h1 and h2 else 3 - h1 - h2 - h3
                        tot += w * lvl[val]
                ao.append(tot)
            q.ao = ao


def scene(blocks, pick=None, extra=None):
    """blocks: {(x,y,z): (block, properties)}. Faces hidden by a full neighbour are left out. Returns quads."""
    solid = set(blocks)
    by = {}
    cache = {}
    for pos, (b, want) in blocks.items():
        key = (b, tuple(sorted((want or {}).items())))
        if key not in cache:
            cache[key] = block_quads(b, want, pick) if not callable(b) else b(want)
        qs = moved(cache[key], pos)
        keep = []
        for q in qs:
            n = np.round(q.n).astype(int)
            if abs(q.n - n).max() < 1e-3:
                ax = int(np.argmax(abs(n)))
                face = pos[ax] + (1 if n[ax] > 0 else 0)
                if abs(q.p[:, ax] - face).max() < 1e-3 and tuple(np.array(pos) + n) in solid:
                    continue
            keep.append(q)
        by[pos] = keep
    ambient(by, solid)
    out = [q for qs in by.values() for q in qs]
    return out + (extra or [])
