"""Checks a split_block_sheets.py run: for every model of the namespace, every face samples the same pixels before
(backup) and after (assets). usage: verify_sheet_split.py <backup dir>"""
import json
import os
import sys

from PIL import Image

backup = sys.argv[1]
manifest = json.load(open(os.path.join(backup, 'manifest.json'), encoding='utf-8'))
assets = manifest['assets']
ns = os.path.basename(assets.rstrip('/\\'))
old_files = {rel: os.path.join(backup, 'files', rel) for rel in manifest['changed'] + manifest['removed']}
created = set(manifest['created'])


def path_of(rel, old):
    if old:
        if rel in created:
            return None
        if rel in old_files:
            return old_files[rel]
    p = os.path.join(assets, rel)
    return p if os.path.exists(p) else None


def load_models(old):
    out = {}
    for d, _, fs in os.walk(os.path.join(assets, 'models')):
        for f in fs:
            if f.endswith('.json'):
                rel = os.path.relpath(os.path.join(d, f), assets).replace(os.sep, '/')
                p = path_of(rel, old)
                out[ns + ':' + rel[len('models/'):-5]] = json.loads(open(p, 'rb').read().decode('utf-8-sig'))
    return out


def norm(r):
    return r if ':' in r else 'minecraft:' + r


def chain(models, mid):
    out = []
    while mid in models and mid not in out:
        out.append(mid)
        p = models[mid].get('parent')
        mid = norm(p) if isinstance(p, str) else None
    return out


def effective(models, mid):
    c = chain(models, mid)
    tex = {}
    for x in reversed(c):
        tex.update(models[x].get('textures', {}))
    els = next((models[x]['elements'] for x in c if 'elements' in models[x]), None)
    return els, tex


def resolve(tex, var):
    v = tex.get(var)
    for _ in range(10):
        if isinstance(v, str) and v.startswith('#'):
            v = tex.get(v[1:])
    return norm(v) if isinstance(v, str) else None


cache = {}


def image(ref, old):
    key = (ref, old)
    if key not in cache:
        tns, path = ref.split(':', 1)
        rel = 'textures/' + path + '.png'
        p = path_of(rel, old) if tns == ns else None
        cache[key] = Image.open(p).convert('RGBA') if p else None
    return cache[key]


def sample(img, uv):
    """16x16 nearest-neighbour samples of the uv rectangle (orientation kept)."""
    w, h = img.size
    out = []
    for j in range(16):
        for i in range(16):
            u = uv[0] + (uv[2] - uv[0]) * (i + 0.5) / 16
            v = uv[1] + (uv[3] - uv[1]) * (j + 0.5) / 16
            x = min(w - 1, max(0, int(u * w / 16)))
            y = min(h - 1, max(0, int(v * h / 16)))
            out.append(img.getpixel((x, y)))
    return out


old_models, new_models = load_models(True), load_models(False)
checked = bad = 0
for mid in new_models:
    if 'loader' in new_models[mid]:
        continue
    oe, ot = effective(old_models, mid) if mid in old_models else (None, None)
    ne, nt = effective(new_models, mid)
    if oe is None or ne is None:
        continue
    for ei, (a, b) in enumerate(zip(oe, ne)):
        for d in a.get('faces', {}):
            fa, fb = a['faces'][d], b['faces'].get(d)
            if fb is None or 'uv' not in fa or 'uv' not in fb:
                continue
            ra = resolve(ot, fa.get('texture', '#')[1:])
            rb = resolve(nt, fb.get('texture', '#')[1:])
            if not ra or not rb or not ra.startswith(ns + ':') or not rb.startswith(ns + ':'):
                continue
            ia, ib = image(ra, True), image(rb, False)
            if ia is None or ib is None:
                print('missing texture', mid, d, ra, rb)
                bad += 1
                continue
            checked += 1
            if sample(ia, fa['uv']) != sample(ib, fb['uv']):
                bad += 1
                if bad < 20:
                    print('differs', mid, 'element', ei, d, ra, fa['uv'], '->', rb, fb['uv'])
print('faces checked %d, different %d' % (checked, bad))
