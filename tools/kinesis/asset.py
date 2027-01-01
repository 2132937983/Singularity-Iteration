"""PROJECT FORGE: an asset written in Python becomes what the game reads: one binary of components and one picture."""
import io, math, os, struct
import numpy as np
from PIL import Image
import paint as P
import hard as H
from mats import MATS

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..'))
OUT = os.path.join(ROOT, 'src/main/resources/assets/mio_icif/armament')
GEARS = 'SPIN SPEED WORK LOAD USE DRAW KICK SNAP HEAT OPEN WIDE MODE ENERGY AIM READY SWING CROSS TIME SHUT LOCK FLIGHT POWER FACE FOLD'.split()
EASES = ['line', 'glide', 'clack', 'snap', 'wave', 'slam']
HOWS = ['turn', 'move', 'grow']


def quads(f):
    """A flat polygon as quads; a triangle is a quad that ends where it began."""
    n = len(f.v)
    if n <= 4:
        return [list(range(n)) + [n - 1] * (4 - n)]
    nr, v = f.normal, f.v
    conv = all(np.dot(np.cross(v[(i + 1) % n] - v[i], v[(i + 2) % n] - v[(i + 1) % n]), nr) > -1e-7 for i in range(n))
    if conv:
        out, i = [], 1
        while i < n - 1:
            out.append([0, i, i + 1, i + 2] if i + 2 < n else [0, i, i + 1, i + 1])
            i += 2
        return out
    idx, tri = list(range(n)), []                      # ears
    guard = 0
    while len(idx) > 3 and guard < 999:
        guard += 1
        for k in range(len(idx)):
            a, b, c = idx[k - 1], idx[k], idx[(k + 1) % len(idx)]
            if np.dot(np.cross(v[b] - v[a], v[c] - v[b]), nr) <= 1e-9:
                continue
            inside = False
            for q in idx:
                if q in (a, b, c):
                    continue
                s = [np.dot(np.cross(v[y] - v[x], v[q] - v[x]), nr) for x, y in ((a, b), (b, c), (c, a))]
                if min(s) > -1e-9:
                    inside = True
                    break
            if not inside:
                tri.append([a, b, c])
                idx.pop(k)
                break
    tri.append(idx[:3])
    out, used = [], set()
    for i, t in enumerate(tri):                         # two ears that share an edge and bulge are one quad
        if i in used:
            continue
        for j in range(i + 1, len(tri)):
            if j in used:
                continue
            s = set(t) & set(tri[j])
            if len(s) != 2:
                continue
            o = (set(tri[j]) - s).pop()
            k = next(q for q in range(3) if t[q] in s and t[(q + 1) % 3] in s)
            q4 = [t[k], o, t[(k + 1) % 3], t[(k + 2) % 3]]
            w = v[q4]
            if all(np.dot(np.cross(w[(a + 1) % 4] - w[a], w[(a + 2) % 4] - w[(a + 1) % 4]), nr) > 1e-9 for a in range(4)):
                out.append(q4)
                used.add(j)
                break
        else:
            out.append(t + [t[2]])
    return out


def build(a, reach=5.0, out=None, verbose=True, painter=None, mats=None):
    """Bakes the texture, drops what nobody can ever see, writes the files. Returns the numbers that the audit wants."""
    MATS, draw = mats or globals()['MATS'], painter or P.paint
    names = [p.name for p in a.parts]
    assert len(set(names)) == len(names), 'two parts of one name in ' + a.name
    group = {}
    for p in a.parts:                                   # a component and what hangs on it are baked together
        q = p
        while q.parent:
            q = a[q.parent]
        p.group = group.setdefault(q.name, len(group))
    faces = [f for p in a.parts for f in p.faces]
    for f in faces:
        f.part = next(p for p in a.parts if p.name == f.part.name) if f.part is None else f.part
    own = [f for f in faces if f.twin is None]
    have = {id(f) for f in own}
    for f in faces:
        if f.twin is not None:
            while f.twin.twin is not None:
                f.twin = f.twin.twin
            if id(f.twin) not in have:                  # its original is not part of the asset
                f.twin = None
                own.append(f)
    tiles = [P.Tile(f, a.density) for f in own]
    ao = P.occlusion(faces, tiles, reach)
    rows = P.edges(faces)
    images = [draw(t, MATS, o, rows[id(t.f)], 17 + i) for i, (t, o) in enumerate(zip(tiles, ao))]
    # equal pictures, straight or turned over, are stored once
    seen, first, turned = {}, [], []
    for im in images:
        for k, v in ((0, im), (1, im[:, ::-1]), (2, im[::-1]), (3, im[::-1, ::-1])):
            key = (v.shape, v.tobytes())
            if key in seen:
                first.append(seen[key]); turned.append(k)
                break
        else:
            seen[(im.shape, im.tobytes())] = len(first)
            first.append(len(first)); turned.append(0)
    kept = [i for i in range(len(images)) if first[i] == i]
    W, HH, at = P.pack([images[i] for i in kept])
    place = {k: at[n] for n, k in enumerate(kept)}
    pic = np.zeros((HH, W, 3), np.uint8)
    for k in kept:
        x, y = place[k]
        pic[y:y + images[k].shape[0], x:x + images[k].shape[1]] = images[k]
    for i, t in enumerate(tiles):
        x, y = place[first[i]]
        u, v = t.pa.copy(), t.H - t.pb
        if turned[i] & 1:
            u = t.W - u
        if turned[i] & 2:
            v = t.H - v
        e = 0.04                                        # a hair inside, so that no neighbour shows
        u, v = np.clip(u, e, t.W - e), np.clip(v, e, t.H - e)
        t.f.uv = np.stack([x + u, y + v], 1)
    for f in faces:
        if f.twin is not None:
            f.uv = f.twin.uv[::-1]
    hidden = unseen(a, faces)
    b = io.BytesIO()
    w = lambda fmt, *v: b.write(struct.pack('>' + fmt, *v))
    s = lambda t: (w('H', len(t.encode())), b.write(t.encode()))
    w('i', 0x53494B32); s(a.name); w('HH', W, HH); w('H', len(a.parts))
    total = dropped = 0
    for p in a.parts:
        s(p.name); s(p.bone); s(p.kind)
        w('hB', names.index(p.parent) if p.parent else -1, p.level)
        assert not p.parent or names.index(p.parent) < names.index(p.name), p.name + ' comes before what carries it'
        w('3f', *p.pivot); w('B', len(p.drives))
        for ch, how, ax, am, lo, hi, e in p.drives:
            w('BB3f3fB', GEARS.index(ch), HOWS.index(how), *ax, math.radians(am) if how == 'turn' else am, lo, hi, EASES.index(e))
        q = []
        for k, f in enumerate(p.faces):
            if hidden[id(f)] == 2:                      # shut in on all sides, whatever moves
                dropped += 1
                continue
            for c in quads(f):
                q.append((f, c, k // 6))
        total += len(q)
        w('H', len(q))
        for f, c, block in q:
            n = f.normal
            w('bB3b', (1 if MATS[f.mat].glow else 0) | (2 if hidden[id(f)] else 0) | (4 if f.inner else 0) | (8 if f.mat == 'dye' else 0), block, *[int(round(x * 127)) for x in n])
            for i in c:
                w('3h2h', *[int(round(x * 256)) for x in getattr(f, 'out', f.v)[i]], int(round(f.uv[i][0] * 16)), int(round(f.uv[i][1] * 16)))
    w('H', len(a.sockets))
    for name, part, pos, fwd, up in a.sockets:
        z = np.array(fwd) / np.linalg.norm(fwd)
        x = np.cross(up, z); x /= np.linalg.norm(x)
        y = np.cross(z, x)
        s(name); w('H', names.index(part)); w('3f4f', *pos, *quat(np.stack([x, y, z], 1)))
    w('H', len(a.data))
    for k, v in a.data.items():
        v = list(v) if hasattr(v, '__len__') else [v]
        s(k); w('H', len(v)); w('%df' % len(v), *map(float, v))
    d = out or OUT
    os.makedirs(d, exist_ok=True)
    with open(os.path.join(d, a.name + '.arms'), 'wb') as o:
        o.write(b.getvalue())
    im = Image.fromarray(pic).convert('RGB')
    colours = len(im.getcolors(99999))
    im.quantize(min(256, colours), dither=Image.Dither.NONE).save(os.path.join(d, a.name + '.png'), optimize=True) if colours <= 256 else im.save(os.path.join(d, a.name + '.png'), optimize=True)
    r = dict(name=a.name, parts=len(a.parts), quads=total, hidden=sum(1 for f in faces if hidden[id(f)]), dropped=dropped, tex='%dx%d' % (W, HH), colours=colours, used=round(sum(images[i].shape[0] * images[i].shape[1] for i in kept) / (W * HH), 2), bytes=len(b.getvalue()))
    if verbose:
        print(r)
    return r


def unseen(a, faces):
    """0: can be seen; 1: not while everything is shut; 2: never (closed in by its own component)."""
    tiles = [P.Tile(f, 4.0) for f in faces]                # four looks to a pixel: a strip of a quarter pixel must not be lost
    far = P.occlusion(faces, tiles, 1e6)
    g = [p.group for p in a.parts]
    for p in a.parts:
        p.group = a.parts.index(p)
    near = P.occlusion(faces, tiles, 1e6)
    for p, k in zip(a.parts, g):
        p.group = k
    # with the group of its own: a ray that only its own part stops counts whole, one that another part stops half
    return {id(f): 2 if n.max() < 0.004 else 1 if open_(t) else 0 for f, n, t in zip(faces, near, far)}


def open_(t):
    return t.max() < 0.504                              # every ray ends on something: 1 by the own component, at least one half by others


def quat(m):
    t = np.trace(m)
    if t > 0:
        s = math.sqrt(t + 1) * 2
        return ((m[2, 1] - m[1, 2]) / s, (m[0, 2] - m[2, 0]) / s, (m[1, 0] - m[0, 1]) / s, s / 4)
    i = int(np.argmax(np.diag(m)))
    j, k = (i + 1) % 3, (i + 2) % 3
    s = math.sqrt(max(1e-12, 1 + m[i, i] - m[j, j] - m[k, k])) * 2
    q = [0, 0, 0, (m[k, j] - m[j, k]) / s]
    q[i], q[j], q[k] = s / 4, (m[j, i] + m[i, j]) / s, (m[k, i] + m[i, k]) / s
    return tuple(q)
