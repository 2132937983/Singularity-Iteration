"""PROJECT FORGE: the hard surface kernel. Armour and tools are written as solids: plates with an outside, an inside and a rim, extruded
profiles with chamfers, lofted hulls. Nothing here is a sheet: every builder returns a closed body.

Space: pixels (1/16 block), y up, z forward (where the chest looks, where a muzzle points), x to the LEFT of the wearer.
"""
import math
import numpy as np

V = lambda *a: np.array(a, float)
EPS = 1e-6


class Face:
    __slots__ = ('v', 'mat', 'twin', 'bevel', 'part', 'uv', 'inner', 'id', 'art', 'tone', 'plain', 'hair', 'out')

    def __init__(self, v, mat, bevel=False, inner=False, twin=None):
        self.v, self.mat, self.bevel, self.inner, self.twin = np.asarray(v, float), mat, bevel, inner, twin
        self.part = self.uv = self.id = self.art = None
        self.tone, self.plain = 2, False

    @property
    def normal(self):
        v, n = self.v, np.zeros(3)
        for i in range(len(v)):
            a, b = v[i], v[(i + 1) % len(v)]
            n += np.cross(a, b)
        l = np.linalg.norm(n)
        return n / l if l > 1e-12 else n

    @property
    def area(self):
        v, n = self.v, np.zeros(3)
        for i in range(len(v)):
            n += np.cross(v[i], v[(i + 1) % len(v)])
        return np.linalg.norm(n) / 2


def volume(faces):
    s = 0
    for f in faces:
        for i in range(1, len(f.v) - 1):
            s += np.dot(f.v[0], np.cross(f.v[i], f.v[i + 1]))
    return s / 6


def outward(faces):
    """A closed body that is inside out is turned."""
    if volume(faces) < 0:
        for f in faces:
            f.v = f.v[::-1].copy()
    return faces


def planar(faces):
    """Quads that are not flat become two triangles, along the diagonal that bulges outwards."""
    out = []
    for f in faces:
        v = f.v
        if len(v) == 4:
            n = f.normal
            if max(abs(np.dot(v[i] - v.mean(0), n)) for i in range(4)) > 0.02:
                a, b = (np.cross(v[1] - v[0], v[2] - v[0]), np.cross(v[2] - v[0], v[3] - v[0]))
                fold = np.dot(a, v[3] - v[0])      # > 0: the diagonal 0-2 is a valley
                tri = [(0, 1, 2), (0, 2, 3)] if fold < 0 else [(0, 1, 3), (1, 2, 3)]
                for t in tri:
                    out.append(Face(v[list(t)], f.mat, f.bevel, f.inner))
                continue
        out.append(f)
    return [f for f in out if f.area > 1e-4]


# ------------------------------------------------------------------------------------------------ flat outlines
def signed(p):
    return sum(p[i][0] * p[(i + 1) % len(p)][1] - p[(i + 1) % len(p)][0] * p[i][1] for i in range(len(p))) / 2


def ccw(p):
    p = [tuple(map(float, q)) for q in p]
    return p if signed(p) > 0 else p[::-1]


def inset(p, d):
    """An outline moved inwards by d, corner by corner."""
    n, out = len(p), []
    for i in range(n):
        a, b, c = np.array(p[i - 1]), np.array(p[i]), np.array(p[(i + 1) % n])
        u, w = b - a, c - b
        u, w = u / np.linalg.norm(u), w / np.linalg.norm(w)
        nu, nw = np.array([-u[1], u[0]]), np.array([-w[1], w[0]])
        k = 1 + np.dot(nu, nw)
        out.append(tuple(b + (nu + nw) / max(k, 0.35) * d))
    return out


def cut(p, c, which=None):
    """Corners cut off: c is how far along each edge (one number, or one for each corner)."""
    n, out = len(p), []
    for i in range(n):
        k = c[i] if hasattr(c, '__len__') else (c if which is None or i in which else 0)
        b = np.array(p[i], float)
        if k <= 0:
            out.append(tuple(b))
            continue
        for q in (np.array(p[i - 1], float), np.array(p[(i + 1) % n], float)):
            l = np.linalg.norm(q - b)
            out.append(tuple(b + (q - b) / l * min(k, l * 0.48)))
    return out


def rect(x0, y0, x1, y1, c=0):
    p = [(x0, y0), (x1, y0), (x1, y1), (x0, y1)]
    return cut(p, c) if c else p


def ngon(n, r, turn=0.5, cx=0, cy=0, sx=1, sy=1):
    return [(cx + sx * r * math.cos(2 * math.pi * (i + turn) / n), cy + sy * r * math.sin(2 * math.pi * (i + turn) / n)) for i in range(n)]


PLANE = {  # outline (a, b) at height h -> space
    'x': lambda a, b, h: (h, b, a),      # drawn in z (right) and y (up), runs along x
    'y': lambda a, b, h: (a, h, b),      # drawn in x and z, runs along y
    'z': lambda a, b, h: (a, b, h),      # drawn in x and y, runs along z
}


def prism(outline, axis, lo, hi, mat, b0=0, b1=0, cap=None, cap0=None, edge=None):
    """An outline run along an axis from lo to hi, its two ends chamfered by b0 and b1."""
    p, at = ccw(outline), PLANE[axis]
    if hi < lo:
        lo, hi, b0, b1 = hi, lo, b1, b0
    rings = []
    if b0:
        rings.append((inset(p, b0), lo))
    rings.append((p, lo + b0))
    rings.append((p, hi - b1))
    if b1:
        rings.append((inset(p, b1), hi))
    return stack([[at(a, b, h) for a, b in ring] for ring, h in rings], mat, cap0 or cap or mat, cap or mat,
                 bevels=[i for i in range(len(rings) - 1) if (i == 0 and b0) or (i == len(rings) - 2 and b1)], edge=edge)


def stack(rings, mat, cap0=None, cap1=None, bevels=(), edge=None, mats=None, closed=True, shut=True):
    """Rings of equally many points, joined; the first and the last are shut."""
    faces, n = [], len(rings[0])
    for i in range(len(rings) - 1):
        a, b = rings[i], rings[i + 1]
        for k in range(n if closed else n - 1):
            j = (k + 1) % n
            m = (mats[i] if mats and i < len(mats) and mats[i] else mat) if not callable(mats) else (mats(i, k) or mat)
            q = [a[k], a[j], b[j], b[k]]
            u = []
            for c in q:
                if not any(np.linalg.norm(np.subtract(c, d)) < 1e-5 for d in u):
                    u.append(c)
            if len(u) >= 3:
                faces.append(Face(u, edge if i in bevels and edge else m, bevel=i in bevels))
    if shut:
        faces.append(Face(list(rings[0])[::-1], cap0 or mat))
        faces.append(Face(list(rings[-1]), cap1 or mat))
    return outward(planar(faces))


def box(x0, y0, z0, x1, y1, z1, mat, c=0, axis='y', b=0, **k):
    """A block with its four long edges (along axis) cut by c and its ends chamfered by b."""
    lo, hi = {'x': (x0, x1), 'y': (y0, y1), 'z': (z0, z1)}[axis]
    o = {'x': (z0, y0, z1, y1), 'y': (x0, z0, x1, z1), 'z': (x0, y0, x1, y1)}[axis]
    return prism(rect(min(o[0], o[2]), min(o[1], o[3]), max(o[0], o[2]), max(o[1], o[3]), c), axis, lo, hi, mat, b, b, **k)


def rod(a, b, r, mat, n=6, cap=None, r1=None, b0=0, turn=0.5):
    """A straight bar between two points, n flats."""
    a, b = np.array(a, float), np.array(b, float)
    d = b - a
    l = np.linalg.norm(d)
    d /= l
    u = np.cross(d, V(0, 1, 0) if abs(d[1]) < 0.9 else V(0, 0, 1))
    u /= np.linalg.norm(u)
    w = np.cross(d, u)
    r1 = r if r1 is None else r1
    ring = lambda at, q: [tuple(a + d * at + (u * math.cos(t) + w * math.sin(t)) * q) for t in (2 * math.pi * (i + turn) / n for i in range(n))]
    rings = ([ring(0, r - b0)] if b0 else []) + [ring(b0, r), ring(l - b0, r1)] + ([ring(l, r1 - b0)] if b0 else [])
    return stack(rings, mat, cap or mat, cap or mat, bevels=[0, len(rings) - 2] if b0 else [])


def loft(sections, mat, **k):
    """Outlines (x, y) at stations along z: [(z, outline), ...]; k as for stack."""
    return stack([[(x, y, z) for x, y in o] for z, o in sections], mat, **k)


def slab(points, faces, t, mat, b=0.3, inner=None, rim=None, edge=None, mats=None, lean=None):
    """
    A plate: points and faces of its outside, t thick. Its rim is real and its outer border is chamfered by b. points: list of (x, y, z);
    faces: index lists, seen from outside counter-clockwise; mats: material by face number; lean: direction in which it is thick (else
    along the surface normals); t: one number, or one for each point.
    """
    P = [np.array(p, float) for p in points]
    n = len(P)
    for _ in range(300):                               # quads that are nearly flat become flat
        mv, c, worst = [np.zeros(3) for _ in P], [0] * n, 0
        for f in faces:
            if len(f) < 4:
                continue
            q = np.array([P[i] for i in f])
            m = q.mean(0)
            nn = Face(q, mat).normal
            h = (q - m) @ nn
            worst = max(worst, np.abs(h).max())
            for i, hh in zip(f, h):
                mv[i] -= nn * hh
                c[i] += 1
        if worst < 0.004:
            break
        for i in range(n):
            if c[i]:
                P[i] = P[i] + mv[i] / c[i]
    T = list(t) if hasattr(t, '__len__') else [t] * n
    norm = []
    fn = [Face([P[i] for i in f], mat).normal for f in faces]
    for i in range(n):
        ns = [fn[k] for k, f in enumerate(faces) if i in f]
        if lean is not None:
            d = np.array(lean, float)
            norm.append(d / np.linalg.norm(d))
            continue
        # the point that is one unit inside of all planes that meet here
        u = []
        for q in ns:
            if not any(np.dot(q, w) > 0.995 for w in u):
                u.append(q)
        a = np.array(u)
        d = np.linalg.pinv(a) @ np.ones(len(a))
        l = np.linalg.norm(d)
        norm.append(d if l < 1.6 else d / l * 1.6)
    # the border: edges that only one face has
    use = {}
    for k, f in enumerate(faces):
        for i in range(len(f)):
            use.setdefault(frozenset((f[i], f[(i + 1) % len(f)])), []).append((k, f[i], f[(i + 1) % len(f)]))
    border = [e[0] for e in use.values() if len(e) == 1]
    into = {}
    for k, i, j in border:
        d = np.cross(fn[k], P[j] - P[i])
        d /= np.linalg.norm(d)
        into.setdefault(i, []).append(d)
        into.setdefault(j, []).append(d)
    top, mid, low = [], [], []
    for i in range(n):
        q = P[i].copy()
        if i in into and b:
            ds = into[i]
            if len(ds) > 1:
                s = ds[0] + ds[1]
                k = 1 + np.dot(ds[0], ds[1])
                q = q + s / max(k, 0.4) * b
            else:
                q = q + ds[0] * b
        top.append(q)
        mid.append(P[i] - norm[i] * (min(b, T[i] * 0.6) if i in into else 0))
        low.append(P[i] - norm[i] * T[i])
    out = []
    for k, f in enumerate(faces):
        out.append(Face([top[i] for i in f], (mats or {}).get(k, mat)))
        out.append(Face([low[i] for i in f][::-1], inner or 'under', inner=True))
    for k, i, j in border:
        if b:
            out.append(Face([top[j], top[i], mid[i], mid[j]], edge or mat, bevel=True))
        out.append(Face([mid[j], mid[i], low[i], low[j]], rim or edge or mat))
    return outward(planar(out))


def grid(rows, **k):
    """A slab from rows of points (each row from left to right as seen from outside, rows from the top down)."""
    w = len(rows[0])
    pts = [p for r in rows for p in r]
    f = [[(r + 1) * w + c, (r + 1) * w + c + 1, r * w + c + 1, r * w + c] for r in range(len(rows) - 1) for c in range(w - 1)]
    return pts, f


def sheet(rows, t, mat, skip=(), **k):
    pts, f = grid(rows)
    keep = [q for i, q in enumerate(f) if i not in skip]
    used = sorted({i for q in keep for i in q})
    at = {i: n for n, i in enumerate(used)}
    return slab([pts[i] for i in used], [[at[i] for i in q] for q in keep], t, mat, **k)


# ------------------------------------------------------------------------------------------------ the grammar of the plates
def inset_by(p, d):
    """An outline whose edges move inwards, each by its own way (edge i runs from corner i to i + 1). They stay parallel, so what joins two such outlines is flat."""
    n, out = len(p), []
    L = []
    for i in range(n):
        a, b = np.array(p[i], float), np.array(p[(i + 1) % n], float)
        u = (b - a) / np.linalg.norm(b - a)
        q = np.array([-u[1], u[0]])
        L.append((a + q * d[i], u))
    for i in range(n):
        (a, u), (b, w) = L[i - 1], L[i]
        den = u[0] * w[1] - u[1] * w[0]
        if abs(den) < 1e-6:
            out.append(tuple(b))
            continue
        t = ((b[0] - a[0]) * w[1] - (b[1] - a[1]) * w[0]) / den
        out.append(tuple(a + u * t))
    return out


def gem(outline, tiers, mat, edge=None, top=None, pocket=(0.5, 0.5), floor='under', back=None, ribs=0, rib='dark'):
    """
    A plate cut like a stone, drawn in x and y, facing z. tiers: [(height, inset), ...] from the back to the front; an inset is a number or
    one for each edge (edge i: corner i to i + 1 as written); they add up. Its back has a wall and a pocket: (wall, depth); ribs: bars across the pocket.
    """
    o = [tuple(map(float, q)) for q in outline]
    turned = signed(o) < 0
    n = len(o)
    def each(d):
        d = list(d) if hasattr(d, '__len__') else [d] * n
        if turned:                                     # the same edges, counted the other way round
            d = [d[(n - 2 - i) % n] for i in range(n)]
        return d
    p = o[::-1] if turned else o
    rings, cur, h = [], p, 0
    for q, (hh, d) in enumerate(tiers):
        cur = inset_by(cur, each(d)) if (any(x for x in (d if hasattr(d, '__len__') else [d]))) else cur
        rings.append((hh, cur, any(x for x in (d if hasattr(d, '__len__') else [d]))))
    at = lambda ring, z: [(x, y, z) for x, y in ring]
    faces = []
    base = [(0.0, p, False)] + rings if rings[0][0] > 0 else rings
    for (z0, r0, _), (z1, r1, bev) in zip(base, base[1:]):
        for k in range(n):
            j = (k + 1) % n
            faces.append(Face([(*r0[k], z0), (*r0[j], z0), (*r1[j], z1), (*r1[k], z1)], (edge or mat) if bev else mat, bevel=bev))
    faces.append(Face(at(base[-1][1], base[-1][0]), top or mat))
    if pocket:
        wall, depth = pocket
        i0 = inset(p, wall)
        z = base[0][0]
        for k in range(n):
            j = (k + 1) % n
            faces.append(Face([(*p[j], z), (*p[k], z), (*i0[k], z), (*i0[j], z)], back or edge or mat, inner=True))
            faces.append(Face([(*i0[j], z), (*i0[k], z), (*i0[k], z + depth), (*i0[j], z + depth)], floor, inner=True))
        faces.append(Face(at(i0, z + depth)[::-1], floor, inner=True))
        if ribs:
            xs, ys = [q[0] for q in i0], [q[1] for q in i0]
            for r in range(ribs):
                y = min(ys) + (max(ys) - min(ys)) * (r + 1) / (ribs + 1)
                cut_ = sorted(cross(i0, y))
                if len(cut_) >= 2:
                    faces += box(cut_[0], y - 0.22, z + 0.06, cut_[-1], y + 0.22, z + depth, rib)
    else:
        faces.append(Face(at(p, base[0][0])[::-1], back or floor, inner=True))
    return planar([f for f in faces if f.area > 1e-4])


def cross(p, y):
    """Where a level line cuts an outline."""
    out = []
    for i in range(len(p)):
        a, b = p[i], p[(i + 1) % len(p)]
        if (a[1] - y) * (b[1] - y) < 0:
            out.append(a[0] + (b[0] - a[0]) * (y - a[1]) / (b[1] - a[1]))
    return out


def place(faces, at=(0, 0, 0), yaw=0, pitch=0, roll=0):
    """Something that faces z is turned (yaw: to the left, pitch: its face down, roll) and put somewhere."""
    m = turn('y', yaw) @ turn('x', pitch) @ turn('z', roll)
    out = copy(faces)
    for f in out:
        f.v = f.v @ m.T + np.array(at, float)
    return out


def along(line, d):
    """An open line of (x, z) moved outwards by d (outwards: to the right of its way, for a line that runs from the chest over the left to the back)."""
    n, out = len(line), []
    q = [np.array(p[:2], float) for p in line]
    nr = []
    for i in range(n - 1):
        u = q[i + 1] - q[i]
        u /= np.linalg.norm(u)
        nr.append(np.array([-u[1], u[0]]))
    for i in range(n):
        if i == 0:
            out.append(tuple(q[0] + nr[0] * d))
        elif i == n - 1:
            out.append(tuple(q[-1] + nr[-1] * d))
        else:
            k = 1 + np.dot(nr[i - 1], nr[i])
            out.append(tuple(q[i] + (nr[i - 1] + nr[i]) / max(k, 0.3) * d))
    return out


def wrap(line, rows, t, mat, shift=None, **k):
    """A shell round a limb: one line of (x, z), at several heights, moved outwards by its own way at each: every facet is flat.
    rows: [(y, d), ...] from the top down. The line runs from the chest side over the left to the back."""
    o = [[(x, y, z) for x, z in along(line, d)] for y, d in rows]
    return sheet(o, t, mat, **k)


def _mid(o, c):
    return c if c is not None else (sum(q[0] for q in o) / len(o), sum(q[1] for q in o) / len(o))


def front(outline, tiers, mat, z, yaw=0, pitch=0, roll=0, c=None, **k):
    """A plate on the chest side: outline in (x, y), its back at z; turned about its middle."""
    cx, cy = _mid(outline, c)
    return place(gem([(x - cx, y - cy) for x, y in outline], tiers, mat, **k), (cx, cy, z), yaw, pitch, roll)


def rear(outline, tiers, mat, z, yaw=0, pitch=0, roll=0, c=None, **k):
    """The same on the back: outline in (x, y) of the body, its back at z, and it looks to -z."""
    cx, cy = _mid(outline, c)
    return place(gem([(cx - x, y - cy) for x, y in outline], tiers, mat, **k), (cx, cy, z), 180 + yaw, pitch, roll)


def side(outline, tiers, mat, x, yaw=0, pitch=0, roll=0, c=None, **k):
    """On the left side: outline in (z, y), its back at x, and it looks to +x. yaw > 0 turns it to the back."""
    cz, cy = _mid(outline, c)
    return place(gem([(cz - z, y - cy) for z, y in outline], tiers, mat, **k), (x, cy, cz), 90 + yaw, pitch, roll)


def upper(outline, tiers, mat, y, yaw=0, pitch=0, roll=0, c=None, **k):
    """On top: outline in (x, z), its back at y, and it looks up. pitch > 0 leans it forward; roll > 0 leans it to the right."""
    cx, cz = _mid(outline, c)
    f = place(gem([(x - cx, cz - z) for x, z in outline], tiers, mat, **k), (0, 0, 0), 0, -90, 0)
    return place(f, (cx, y, cz), yaw, pitch, roll)


# ------------------------------------------------------------------------------------------------ moving and turning
def turn(axis, deg):
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)
    if axis == 'x':
        return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])
    if axis == 'y':
        return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])
    if axis == 'z':
        return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])
    x, y, z = np.array(axis, float) / np.linalg.norm(axis)
    return np.array([[c + x * x * (1 - c), x * y * (1 - c) - z * s, x * z * (1 - c) + y * s],
                     [y * x * (1 - c) + z * s, c + y * y * (1 - c), y * z * (1 - c) - x * s],
                     [z * x * (1 - c) - y * s, z * y * (1 - c) + x * s, c + z * z * (1 - c)]])


def copy(faces, twin=False):
    out = [Face(f.v.copy(), f.mat, f.bevel, f.inner, (f.twin or f) if twin else f.twin) for f in faces]
    for a, b in zip(faces, out):
        b.art, b.tone, b.plain = a.art, a.tone, a.plain
    return out


def move(faces, x=0, y=0, z=0):
    out = copy(faces)
    for f in out:
        f.v = f.v + np.array([x, y, z])
    return out


def rot(faces, axis, deg, at=(0, 0, 0)):
    m, c, out = turn(axis, deg), np.array(at, float), copy(faces)
    for f in out:
        f.v = (f.v - c) @ m.T + c
    return out


def scale(faces, sx, sy=None, sz=None, at=(0, 0, 0)):
    s, c, out = np.array([sx, sx if sy is None else sy, sx if sz is None else sz], float), np.array(at, float), copy(faces)
    for f in out:
        f.v = (f.v - c) * s + c
    return outward(out)


def flip(faces):
    """Mirrored to the other side (x); it shares the texture of the original."""
    out = copy(faces, twin=True)
    for f in out:
        f.v = f.v * np.array([-1, 1, 1])
        f.v = f.v[::-1].copy()
    return out


def both(faces):
    return faces + flip(faces)


# ------------------------------------------------------------------------------------------------ assets
class Part:
    """One rigid component. pivot: what its drives turn about; level: 1 flies, 2 unfolds, 3 locks."""

    def __init__(self, name, bone='root', parent=None, pivot=(0, 0, 0), level=1, kind='plate'):
        self.name, self.bone, self.parent, self.pivot, self.level, self.kind = name, bone, parent, tuple(map(float, pivot)), level, kind
        self.faces, self.drives, self.marks, self.seams, self.lod = [], [], [], [], 0
        self.wait = 0

    def add(self, *bodies, **paint):
        for b in bodies:
            for f in b:
                f.part = self
            self.faces += b
        return self

    def drive(self, channel, how, axis, amount, a=0.0, b=1.0, ease='glide'):
        """how: 'turn' (degrees about axis through the pivot), 'move' (pixels along axis), 'grow' (size 1 + amount)."""
        if how == 'move':
            l = np.linalg.norm(axis)
            axis, amount = tuple(np.array(axis, float) / l), amount * 1.0
        self.drives.append((channel, how, tuple(map(float, axis)), float(amount), float(a), float(b), ease))
        return self

    def mark(self, mat, lo, hi, n=None, tone=0):
        """Every texel of this part inside the box takes another material (or another tone, mat None)."""
        self.marks.append((mat, np.minimum(lo, hi), np.maximum(lo, hi), None if n is None else np.array(n, float), tone))
        return self

    def seam(self, axis, at, lo=(-99, -99, -99), hi=(99, 99, 99), tone=-2, n=None):
        """A parting line: one texel wide where the plane cuts the part."""
        self.seams.append(('xyz'.index(axis) if isinstance(axis, str) else np.array(axis, float), at, np.minimum(lo, hi), np.maximum(lo, hi), tone, None if n is None else np.array(n, float)))
        return self


class Asset:
    def __init__(self, name, density=2, title=''):
        self.name, self.density, self.title = name, density, title
        self.parts, self.sockets, self.data = [], [], {}

    def part(self, name, *a, **k):
        p = Part(name, *a, **k)
        self.parts.append(p)
        return p

    def __getitem__(self, name):
        return next(p for p in self.parts if p.name == name)

    def mirror(self, *names):
        """The other side of parts called ..._l."""
        for name in names or [p.name for p in list(self.parts) if p.name.endswith('_l')]:
            p = self[name]
            other = lambda s: s[:-2] + '_r' if s and s.endswith('_l') else s
            if any(q.name == other(name) for q in self.parts):
                continue
            q = self.part(other(name), other(p.bone), other(p.parent), (-p.pivot[0], p.pivot[1], p.pivot[2]), p.level, p.kind)
            q.faces = flip(p.faces)
            q.lod, q.wait = p.lod, p.wait
            for f in q.faces:
                f.part = q
            for ch, how, ax, am, a, b, e in p.drives:
                q.drives.append((ch, how, (-ax[0], ax[1], ax[2]) if how != 'turn' else (ax[0], -ax[1], -ax[2]), am, a, b, e))
        return self

    def socket(self, name, part, at, fwd=(0, 0, 1), up=(0, 1, 0)):
        """A place on a part: where a hand, a spark or another thing goes. fwd and up give its attitude."""
        self.sockets.append((name, part, tuple(map(float, at)), tuple(map(float, fwd)), tuple(map(float, up))))
        return self

    def jets(self, **at):
        """Where a flame comes out of a pair of parts ..._l, ..._r: name=(part, place on the left side). It goes straight down."""
        for name, (part, (x, y, z)) in at.items():
            for side, s in (('_l', 1), ('_r', -1)):
                self.socket(name + side, part + side, (s * x, y, z), (0, -1, 0), (0, 0, 1))
        return self
