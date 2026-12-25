"""Splits multi-face block texture sheets into one 16x16 texture per face and points the block models at them.

A sheet is a block texture larger than 16x16 (a strip or grid of 16 px cells, not an animation). Each model face that
samples one cell of a sheet gets that cell as a texture of its own (named after the faces that use it, for example
block_canner_elc_north.png, block_canner_elc_on_north.png, block_canner_elc_side.png) and the UV inside that cell.
Faces that span several cells, and sheets used by code or by models this tool cannot change, are left as they are.

The pixels are copied, never redrawn: hand-edited textures keep every pixel. Before it writes anything, every model it
changes and every sheet it retires goes to the backup folder with a manifest (created, changed, removed), so a run can
be undone with --restore.

usage:
  python split_block_sheets.py <assets/<ns> dir> [--src <java dir>] [--apply] [--backup <dir>]
  python split_block_sheets.py --restore <backup dir> --assets <assets/<ns> dir>
Without --apply it only reports what it would do."""
import argparse
import collections
import datetime
import hashlib
import json
import math
import os
import re
import shutil
import struct
import sys

from PIL import Image

DIRS = ['down', 'up', 'north', 'south', 'west', 'east']
EPS = 0.12   # px


def png_size(path):
    with open(path, 'rb') as h:
        b = h.read(24)
    return struct.unpack('>II', b[16:24])


def compact(v, step, level=0):
    """JSON in the hand-written style of the models: objects one key a line, lists of plain values on one line
    ("uv": [0, 0, 16, 16]), and a short object of plain values on one line (a face:
    { "uv": [0, 0, 16, 16], "texture": "#north", "cullface": "north" })."""
    def plain(x):
        return not isinstance(x, (dict, list)) or (isinstance(x, list) and all(not isinstance(y, (dict, list)) for y in x))
    if isinstance(v, list) and all(not isinstance(x, (dict, list)) for x in v):
        return '[' + ', '.join(json.dumps(x, ensure_ascii=False) for x in v) + ']'
    if isinstance(v, dict) and v and level >= 3 and all(plain(x) for x in v.values()):
        one = '{ ' + ', '.join(json.dumps(k, ensure_ascii=False) + ': ' + compact(x, step, level + 1) for k, x in v.items()) + ' }'
        if len(one) <= 110:
            return one
    pad, inner = step * level, step * (level + 1)
    if isinstance(v, dict):
        if not v:
            return '{}'
        return '{\n' + ',\n'.join(inner + json.dumps(k, ensure_ascii=False) + ': ' + compact(x, step, level + 1)
                                    for k, x in v.items()) + '\n' + pad + '}'
    if isinstance(v, list):
        if not v:
            return '[]'
        return '[\n' + ',\n'.join(inner + compact(x, step, level + 1) for x in v) + '\n' + pad + ']'
    return json.dumps(v, ensure_ascii=False)


class Model:
    def __init__(self, path, model_id):
        self.path = path
        self.id = model_id
        raw = open(path, 'rb').read()
        self.bom = raw.startswith(b'\xef\xbb\xbf')
        text = raw.decode('utf-8-sig')
        self.crlf = '\r\n' in text
        m = re.search(r'\n([ \t]+)"', text)
        self.indent = m.group(1) if m else '    '
        self.json = json.loads(text)
        self.changed = False

    def save(self):
        text = compact(self.json, self.indent if self.indent.strip() == '' else '    ') + '\n'
        if self.crlf:
            text = text.replace('\n', '\r\n')
        data = text.encode('utf-8')
        if self.bom:
            data = b'\xef\xbb\xbf' + data
        open(self.path, 'wb').write(data)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('assets', nargs='?')
    ap.add_argument('--src')
    ap.add_argument('--apply', action='store_true')
    ap.add_argument('--backup')
    ap.add_argument('--restore')
    ap.add_argument('--assets', dest='assets_opt')
    a = ap.parse_args()
    if a.restore:
        return restore(a.restore, a.assets_opt)
    run(a)


def restore(backup, assets):
    manifest = json.load(open(os.path.join(backup, 'manifest.json'), encoding='utf-8'))
    for rel in manifest['created']:
        p = os.path.join(assets, rel)
        if os.path.exists(p):
            os.remove(p)
    for rel in manifest['changed'] + manifest['removed']:
        os.makedirs(os.path.dirname(os.path.join(assets, rel)), exist_ok=True)
        shutil.copy2(os.path.join(backup, 'files', rel), os.path.join(assets, rel))
    print('restored', len(manifest['changed']), 'changed and', len(manifest['removed']), 'removed files; deleted',
          len(manifest['created']), 'created')


def run(a):
    assets = os.path.abspath(a.assets)
    ns = os.path.basename(assets.rstrip('/\\'))
    tex_root = os.path.join(assets, 'textures')

    # ---- sheets
    sheets = {}
    for d, _, fs in os.walk(os.path.join(tex_root, 'block')):
        for f in fs:
            if not f.endswith('.png'):
                continue
            p = os.path.join(d, f)
            w, h = png_size(p)
            if (w > 16 or h > 16) and w % 16 == 0 and h % 16 == 0 and not os.path.exists(p + '.mcmeta'):
                ref = ns + ':' + os.path.relpath(p, tex_root).replace(os.sep, '/')[:-4]
                sheets[ref] = (w, h, p)

    # ---- models
    models = {}
    for d, _, fs in os.walk(os.path.join(assets, 'models')):
        for f in fs:
            if f.endswith('.json'):
                p = os.path.join(d, f)
                mid = ns + ':' + os.path.relpath(p, os.path.join(assets, 'models')).replace(os.sep, '/')[:-5]
                try:
                    models[mid] = Model(p, mid)
                except Exception as e:
                    print('skip unreadable model', p, e)

    def norm_ref(r):
        return r if ':' in r else 'minecraft:' + r

    def parent(m):
        p = m.json.get('parent')
        return models.get(norm_ref(p)) if isinstance(p, str) else None

    def chain(m):
        out = []
        while m is not None and m not in out:
            out.append(m)
            m = parent(m)
        return out

    def textures_of(m):
        t = {}
        for x in reversed(chain(m)):
            t.update(x.json.get('textures', {}))
        return t

    def resolve(tex, var, depth=0):
        v = tex.get(var)
        while isinstance(v, str) and v.startswith('#') and depth < 10:
            v = tex.get(v[1:])
            depth += 1
        return norm_ref(v) if isinstance(v, str) else None

    def owner(m):
        for x in chain(m):
            if 'elements' in x.json:
                return x
        return None

    children = collections.defaultdict(list)
    for m in models.values():
        p = parent(m)
        if p:
            children[p.id].append(m)

    def descendants(m):
        out, todo = [], list(children[m.id])
        while todo:
            c = todo.pop()
            if 'elements' in c.json:
                continue   # has its own elements
            out.append(c)
            todo += children[c.id]
        return out

    # ---- which faces sample which cell, per model that draws them
    report = collections.Counter()
    skipped = []
    uses = collections.defaultdict(list)   # sheet -> [(model id, dir, cell)]

    def face_cell(face, sheet, el):
        w, h, _ = sheets[sheet]
        uv = face.get('uv')
        if uv is None:
            return None, 'no uv (whole sheet)'
        su, sv = w / 16.0, h / 16.0
        px = [uv[0] * su, uv[1] * sv, uv[2] * su, uv[3] * sv]
        px = [round(x) if abs(x - round(x)) < EPS else x for x in px]
        x0, x1 = min(px[0], px[2]), max(px[0], px[2])
        y0, y1 = min(px[1], px[3]), max(px[1], px[3])
        cx, cy = int(math.floor((x0 + EPS) / 16)), int(math.floor((y0 + EPS) / 16))
        if x1 > cx * 16 + 16 + EPS or y1 > cy * 16 + 16 + EPS:
            return None, 'spans cells'
        local = [px[0] - cx * 16, px[1] - cy * 16, px[2] - cx * 16, px[3] - cy * 16]
        local = [int(v) if abs(v - round(v)) < 1e-6 else round(v, 4) for v in local]
        return ((cx, cy), local), None

    def drawn_models():
        """Each model whose elements (own or inherited) sample a sheet, with the textures it sees."""
        for m in models.values():
            if 'loader' in m.json:
                continue
            o = owner(m)
            if o is None:
                continue
            tex = textures_of(m)
            yield m, o, tex

    rest_cache = {}

    def suffix(model_id, sheet):
        """What tells this model apart from the sheet's other models: the words of its name that they do not all share
        at the start or the end (block_condenser / block_condenser_on -> '' / 'on';
        block_batbox_charger_ctm / block_batbox_charger_on_ctm -> '' / 'on')."""
        if sheet not in rest_cache:
            names = sorted({mid.split('/')[-1] for mid, _, _ in uses.get(sheet, [])})
            words = [n.split('_') for n in names]
            shortest = min((len(w) for w in words), default=0)
            p = 0
            while p < shortest and all(w[p] == words[0][p] for w in words):
                p += 1
            q = 0
            while q < shortest - p and all(w[-1 - q] == words[0][-1 - q] for w in words):
                q += 1
            rest_cache[sheet] = {n: '_'.join(w[p:len(w) - q]) for n, w in zip(names, words)}
        return rest_cache[sheet].get(model_id.split('/')[-1], model_id.split('/')[-1])

    plan = []   # (model, owner, tex)
    for m, o, tex in drawn_models():
        hits = False
        for el in o.json['elements']:
            for d, face in el.get('faces', {}).items():
                t = face.get('texture', '')
                ref = resolve(tex, t[1:]) if t.startswith('#') else None
                if ref in sheets:
                    hits = True
                    cell, why = face_cell(face, ref, el)
                    if cell:
                        uses[ref].append((m.id, d, cell[0]))
                    else:
                        skipped.append((m.id, d, ref, why))
        if hits:
            plan.append((m, o, tex))

    # ---- a sheet is split only when every face on it samples one cell and some face samples a whole cell (a six-face
    # machine sheet); Blockbench atlases (parts across cells, or only pieces of cells) stay as they are
    whole = set()
    for m, o, tex in plan:
        for el in o.json['elements']:
            for d, face in el.get('faces', {}).items():
                t = face.get('texture', '')
                ref = resolve(tex, t[1:]) if t.startswith('#') else None
                if ref in sheets:
                    cell, why = face_cell(face, ref, el)
                    if cell and sorted(map(abs, [cell[1][2] - cell[1][0], cell[1][3] - cell[1][1]])) == [16, 16]:
                        whole.add(ref)
    blocked = set(x[2] for x in skipped) | (set(uses) - whole)
    for sheet in list(uses):
        if sheet in blocked:
            del uses[sheet]
    plan = [(m, o, tex) for m, o, tex in plan if any(
        (resolve(tex, f.get('texture', '')[1:]) if f.get('texture', '').startswith('#') else None) in uses
        for el in o.json['elements'] for f in el.get('faces', {}).values())]

    # ---- names of the cells
    order = {d: i for i, d in enumerate(DIRS)}
    labels = {}   # (sheet, cell) -> label
    for sheet, us in uses.items():
        by_cell = collections.defaultdict(list)
        for mid, d, cell in us:
            by_cell[cell].append((suffix(mid, sheet), d))
        taken = set()
        for cell in sorted(by_cell):
            pairs = by_cell[cell]
            sfx = sorted({s for s, _ in pairs}, key=lambda s: (s != '', len(s), s))[0]
            dirs = sorted({d for s, d in pairs if s == sfx}, key=lambda d: order.get(d, 9))
            if set(dirs) == {'north', 'south', 'west', 'east'}:
                name = 'side'
            elif set(dirs) == set(DIRS):
                name = 'all'
            elif set(dirs) == {'down', 'up'}:
                name = 'end'
            elif len(set(dirs)) == 5:
                name = 'except_' + (set(DIRS) - set(dirs)).pop()
            else:
                name = '_'.join(dirs)
            label = (sfx + '_' + name) if sfx else name
            base, n = label, 2
            while label in taken:
                label = '%s_%d' % (base, n)
                n += 1
            taken.add(label)
            labels[(sheet, cell)] = label

    def cell_ref(sheet, cell):
        return sheet + '_' + labels[(sheet, cell)]

    # ---- files to make
    created = {}
    conflicts = []
    for (sheet, cell), label in labels.items():
        w, h, path = sheets[sheet]
        out = path[:-4] + '_' + label + '.png'
        created[out] = (path, cell)
        if os.path.exists(out):
            conflicts.append(out)

    # ---- changes to models
    flatten = set()
    for m, o, tex in plan:
        if o is m:
            continue
        # a model that inherits its elements gets a copy of them only when it sees other textures on them than the
        # model that owns them (an item model that just points at its block model follows the converted block model)
        otex = textures_of(o)
        faces_vars = {f.get('texture', '')[1:] for el in o.json['elements'] for f in el.get('faces', {}).values()
                      if f.get('texture', '').startswith('#')}
        if any(resolve(tex, v) != resolve(otex, v) for v in faces_vars):
            flatten.add(m.id)
    # an element owner whose faces become per-cell variables: children that inherit its elements and set the sheet
    # variables themselves get their own copy of the elements first
    for m, o, tex in plan:
        if o is m:
            for c in descendants(m):
                own = c.json.get('textures', {})
                if any(k in own for k in m.json.get('textures', {})):
                    flatten.add(c.id)

    owners_changed = len([1 for m, o, _ in plan if o is m or m.id in flatten])
    print('namespace %s: %d sheets, %d split; %d models to change (%d of them get their own copy of inherited elements); %d face uses -> %d textures'
          % (ns, len(sheets), len(uses), owners_changed, len(flatten), sum(len(v) for v in uses.values()), len(labels)))
    print('sheets left whole (Blockbench atlases, faces across cells):', len(set(x[2] for x in skipped) | (set(sheets) - set(uses))))
    if conflicts:
        print('existing files that would be overwritten (left alone):', len(conflicts), conflicts[:5])

    # sheets still needed after the change: faces left on them, models not changed, code or other assets naming them
    still = set(s[2] for s in skipped)
    for m in models.values():
        if 'loader' in m.json:
            for v in textures_of(m).values():
                if isinstance(v, str) and norm_ref(v) in sheets:
                    still.add(norm_ref(v))
    named = set()
    if a.src:
        names = {s: s.split(':', 1)[1] for s in sheets}
        for d, _, fs in os.walk(a.src):
            for f in fs:
                if f.endswith('.java'):
                    t = open(os.path.join(d, f), encoding='utf-8', errors='replace').read()
                    for s, path in names.items():
                        if 'textures/' + path in t or '"' + path + '"' in t:
                            named.add(s)
    for d, _, fs in os.walk(assets):
        if any(os.path.join(assets, x) in d for x in ('models', 'textures', 'blockstates', 'lang')):
            continue
        for f in fs:
            if f.endswith('.json'):
                t = open(os.path.join(d, f), encoding='utf-8-sig', errors='replace').read()
                for s in sheets:
                    if s in t or s.split(':', 1)[1] in t:
                        named.add(s)
    print('named:', sorted(named & set(uses))[:20])
    retire = [s for s in uses if s not in still and s not in named]
    print('sheets kept (faces left on them / loaders):', len(still & set(uses)), '; named by code or other assets:', len(named & set(uses)),
          '; retired:', len(retire))
    if not a.apply:
        return

    stamp = datetime.datetime.now().strftime('%Y%m%d-%H%M%S')
    backup = os.path.abspath(a.backup or os.path.join(os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(assets)))),
                                                      'backup', 'texture-split-' + stamp))
    files = os.path.join(backup, 'files')
    manifest = {'assets': assets, 'created': [], 'changed': [], 'removed': []}

    def keep(path, kind):
        rel = os.path.relpath(path, assets)
        dst = os.path.join(files, rel)
        if not os.path.exists(dst):
            os.makedirs(os.path.dirname(dst), exist_ok=True)
            shutil.copy2(path, dst)
        manifest[kind].append(rel.replace(os.sep, '/'))

    # textures
    for out, (path, (cx, cy)) in created.items():
        if out in conflicts:
            continue
        with Image.open(path) as img:
            img.convert('RGBA').crop((cx * 16, cy * 16, cx * 16 + 16, cy * 16 + 16)).save(out)
        manifest['created'].append(os.path.relpath(out, assets).replace(os.sep, '/'))

    # models
    import copy
    for mid in sorted(flatten):
        m = models[mid]
        o = owner(m)
        if o is not m:
            m.json['elements'] = copy.deepcopy(o.json['elements'])
    for m, o, tex in plan:
        if o is not m and m.id not in flatten:
            continue   # follows its converted owner
        o = owner(m)
        tex = textures_of(m)
        own_tex = m.json.setdefault('textures', {})
        for el in m.json['elements']:
            for d, face in el.get('faces', {}).items():
                t = face.get('texture', '')
                ref = resolve(tex, t[1:]) if t.startswith('#') else None
                if ref not in sheets:
                    continue
                cell, why = face_cell(face, ref, el)
                if not cell or (ref, cell[0]) not in labels:
                    continue
                new_ref = cell_ref(ref, cell[0])
                if os.path.join(tex_root, new_ref.split(':', 1)[1].replace('/', os.sep) + '.png') in conflicts:
                    continue
                var = labels[(ref, cell[0])]
                if var in own_tex and own_tex[var] != new_ref:
                    var = ref.split('/')[-1] + '_' + var
                own_tex[var] = new_ref
                face['texture'] = '#' + var
                face['uv'] = cell[1]
                m.changed = True
        # the particle of a sheet: the first cell made from it
        p = resolve(textures_of(m), 'particle')
        if p in sheets and p in uses:
            first = sorted(c for (s, c) in labels if s == p)[0]
            own_tex['particle'] = cell_ref(p, first)
            m.changed = True
    for mid in flatten:
        models[mid].changed = True
    # texture variables that still name a retired sheet (no face samples it any more)
    gone = set(retire)
    for m in models.values():
        own = m.json.get('textures', {})
        for k in [k for k, v in own.items() if isinstance(v, str) and norm_ref(v) in gone]:
            del own[k]
            m.changed = True
    for m in models.values():
        if m.changed:
            keep(m.path, 'changed')
            m.save()

    for s in retire:
        path = sheets[s][2]
        keep(path, 'removed')
        os.remove(path)

    os.makedirs(backup, exist_ok=True)
    json.dump(manifest, open(os.path.join(backup, 'manifest.json'), 'w', encoding='utf-8'), indent=1)
    print('applied: %d textures made, %d models changed, %d sheets retired; backup %s'
          % (len(manifest['created']), len(manifest['changed']), len(manifest['removed']), backup))


if __name__ == '__main__':
    main()
