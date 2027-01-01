"""Not equipment: the electric furnace of the mod, read from its own model and textures, so that the wrench has a real machine to turn. Its front looks to -z."""
import json, os
from PIL import Image
from hard import *
import asset

A = os.path.join(asset.ROOT, 'src/main/resources/assets/mio_icif')
LOOKS = {'north': (0, 0, -1), 'south': (0, 0, 1), 'west': (-1, 0, 0), 'east': (1, 0, 0), 'up': (0, 1, 0), 'down': (0, -1, 0)}


class Look(Face):
    """A face that brings its own picture."""
    __slots__ = ('box', 'side', 'image', 'uvs')


def corners(lo, hi, n):
    ax = [abs(c) for c in n].index(1)
    u, v = [(1, 2), (2, 0), (0, 1)][ax]
    o = []
    for a, b in ((0, 0), (1, 0), (1, 1), (0, 1)):
        p = [0, 0, 0]
        p[ax] = (hi if n[ax] > 0 else lo)[ax]
        p[u], p[v] = (lo, hi)[a][u], (lo, hi)[b][v]
        o.append(tuple(p))
    return o if n[ax] > 0 else o[::-1]


def paint(tile, mats, ao, row, seed):
    f, P = tile.f, tile.points() + 8
    lo, hi = f.box
    s = (P - lo) / np.maximum(hi - lo, 1e-6)
    x, y, z = s[..., 0], s[..., 1], s[..., 2]
    u, v = {'north': (1 - x, 1 - y), 'south': (x, 1 - y), 'west': (z, 1 - y), 'east': (1 - z, 1 - y), 'up': (x, z), 'down': (x, 1 - z)}[f.side]
    u0, v0, u1, v1 = f.uvs
    W = f.image.shape[1]
    i, j = (np.clip(((a0 + (a1 - a0) * t) * W / 16).astype(int), 0, W - 1) for a0, a1, t in ((u0, u1, u), (v0, v1, v)))
    return f.image[j, i]


def make():
    name = 'block/producer/block_furnace_elc'
    m = json.load(open(os.path.join(A, 'models', name + '.json')))
    tex = m['textures']
    seen = {}

    def image(r):
        while r[0] == '#':
            r = tex[r[1:]]
        if r not in seen:
            im = Image.open(os.path.join(A, 'textures', r.split(':')[1] + '.png')).convert('RGB')
            seen[r] = np.asarray(im)[:im.width]
        return seen[r]
    a = Asset('ref_machine', 1, '电炉')
    p = a.part('machine')
    for e in m['elements']:
        lo, hi = np.array(e['from'], float), np.array(e['to'], float)
        for side, q in e['faces'].items():
            if q['texture'] == '#parts':                                           # panes and wires: not needed to know it by
                continue
            f = Look(corners(lo - 8, hi - 8, LOOKS[side]), 'steel')
            f.box, f.side, f.image, f.uvs = (lo, hi), side, image(q['texture']), q.get('uv') or {'up': (lo[0], lo[2], hi[0], hi[2])}.get(side, (0, 0, 16, 16))
            f.art, f.tone, f.plain = None, 2, True
            p.add([f])
    a.painter = paint
    return a
