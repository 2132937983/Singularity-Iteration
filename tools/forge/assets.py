"""Reads the mod's real block states, models and textures (both resource roots, then vanilla) for the offline tools.

Everything the previews show comes through here, so a preview can only show what the game would load.
"""
import functools
import glob
import io
import json
import os
import zipfile

import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
NS = 'mio_icif'
ROOTS = [os.path.join(ROOT, 'src/main/resources/assets'), os.path.join(ROOT, 'src/generated/resources/assets')]
#: another tree to read first (an older version of the mod, unpacked by git archive)
if os.environ.get('FORGE_BASE'):
    b = os.environ['FORGE_BASE']
    ROOTS = [os.path.join(b, 'src/main/resources/assets'), os.path.join(b, 'src/generated/resources/assets')]


@functools.lru_cache(None)
def vanilla():
    for p in sorted(glob.glob(os.path.join(ROOT, 'build/moddev/artifacts/*client-extra*.jar'))
                    + glob.glob(os.path.join(ROOT, 'build/moddev/artifacts/*resources*.jar'))):
        z = zipfile.ZipFile(p)
        if 'assets/minecraft/models/block/cube.json' in z.namelist():
            return z
    return None


def split(ref):
    return ref.split(':', 1) if ':' in ref else ('minecraft', ref)


def find(kind, ref, ext):
    ns, p = split(ref)
    for r in ROOTS:
        f = os.path.join(r, ns, kind, p + ext)
        if os.path.exists(f):
            return f
    return None


def raw(kind, ref, ext):
    f = find(kind, ref, ext)
    if f:
        with open(f, 'rb') as h:
            return h.read()
    ns, p = split(ref)
    z = vanilla()
    try:
        return z.read(f'assets/{ns}/{kind}/{p}{ext}') if z else None
    except KeyError:
        return None


@functools.lru_cache(None)
def model_json(ref):
    b = raw('models', ref, '.json')
    return json.loads(b.decode('utf-8-sig')) if b else None


@functools.lru_cache(None)
def model(ref):
    """(textures, elements, loader) with the parents followed and the #names resolved."""
    chain, r, loader = [], ref, None
    while r and not r.startswith('builtin/') and not r.startswith('minecraft:builtin/'):
        d = model_json(r)
        if d is None:
            chain.append({'missing': r})
            break
        chain.append(d)
        loader = loader or d.get('loader')
        r = d.get('parent')
    tex, els = {}, None
    for d in reversed(chain):
        tex.update(d.get('textures', {}))
    for d in chain:
        if 'elements' in d:
            els = d['elements']
            break

    def res(t):
        for _ in range(10):
            if not isinstance(t, str):
                t = t.get('sprite', '')
            if t.startswith('#'):
                t = tex.get(t[1:], '')
            else:
                return t
        return t
    return {k: res(v) for k, v in tex.items()}, els or [], loader


@functools.lru_cache(None)
def machine(ref):
    """(rig, whether it is the model of the running machine) of a mio_icif:machine model, or None."""
    r = ref
    while r and 'builtin/' not in r:
        d = model_json(r)
        if d is None:
            return None
        if d.get('loader') == 'mio_icif:machine':
            return d.get('rig', {}), 'running' in model(ref)[0]
        r = d.get('parent')
    return None


def look(ref, form='lump', food=False, tint='ffffff', shine=0):
    """What motion.play is told about goods: the pixels of their picture. The game finds the shape by itself (GoodsLooks)."""
    a = texture(ref)
    a = a[:a.shape[1]].reshape(-1, 4)
    t = [int(tint[i:i + 2], 16) for i in (0, 2, 4)]
    return {'form': form, 'food': food, 'shine': shine, 'pixels': [(int(p[0]) * t[0] // 255) << 16 | (int(p[1]) * t[1] // 255) << 8 | int(p[2]) * t[2] // 255 for p in a if p[3] > 120]}


@functools.lru_cache(None)
def texture(ref):
    """The first frame of a texture, RGBA uint8, or None."""
    b = raw('textures', ref, '.png')
    if b is None:
        return None
    im = Image.open(io.BytesIO(b)).convert('RGBA')
    meta = raw('textures', ref, '.png.mcmeta')
    a = np.asarray(im)
    if meta:
        an = json.loads(meta.decode('utf-8-sig')).get('animation')
        if an is not None:
            w = an.get('width', a.shape[1])
            h = an.get('height', min(a.shape[0], w))
            a = a[:h, :w]
    return a


def frames(ref):
    """Every frame of a texture and the ticks of each, as the game plays them."""
    b = raw('textures', ref, '.png')
    a = np.asarray(Image.open(io.BytesIO(b)).convert('RGBA'))
    meta = raw('textures', ref, '.png.mcmeta')
    if not meta:
        return [(a, 1)]
    an = json.loads(meta.decode('utf-8-sig')).get('animation', {})
    w = an.get('width', a.shape[1]); h = an.get('height', min(a.shape[0], w))
    all_ = [a[i:i + h, :w] for i in range(0, a.shape[0] - h + 1, h)]
    t = an.get('frametime', 1)
    order = an.get('frames') or list(range(len(all_)))
    return [(all_[f if isinstance(f, int) else f['index']], t if isinstance(f, int) else f.get('time', t)) for f in order]


def blockstates():
    seen = {}
    for r in ROOTS:
        base = os.path.join(r, NS, 'blockstates')
        for f in glob.glob(base + '/**/*.json', recursive=True):
            seen.setdefault(os.path.relpath(f, base)[:-5], f)
    return dict(sorted(seen.items()))


def state_models(block, want=None):
    """The (model, x, y) list of a block for the wanted properties (missing ones: whatever comes first)."""
    d = json.loads(open(blockstates()[block], encoding='utf-8-sig').read())
    want = want or {}

    def one(v):
        v = v[0] if isinstance(v, list) else v
        return v['model'], v.get('x', 0), v.get('y', 0)
    if 'variants' in d:
        best, score = None, -99
        for k, v in d['variants'].items():
            props = dict(p.split('=') for p in k.split(',') if '=' in p)
            s = sum((2 if props[p] == want[p] else -9) for p in props if p in want)
            s -= sum(0.1 for p in props if p not in want and props[p] not in ('false', 'north', '0'))
            if s > score:
                best, score = v, s
        return [one(best)]
    out = []
    for part in d['multipart']:
        w = part.get('when')

        def ok(c):
            if 'OR' in c:
                return any(ok(x) for x in c['OR'])
            if 'AND' in c:
                return all(ok(x) for x in c['AND'])
            return all(str(want.get(p, 'north' if p == 'facing' else 'false')) in str(v).split('|') for p, v in c.items())
        if w is None or ok(w):
            out.append(one(part['apply']))
    return out
