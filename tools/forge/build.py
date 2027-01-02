"""Writes textures, models and rigs of every device in designs/ into src/main/resources. Same input, same files.

usage: build.py [--check] [--only text]     --check: nothing is written, differences are listed and the exit code is 1
"""
import hashlib
import importlib
import io
import json
import os
import pkgutil
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import goods  # noqa: E402
import kit  # noqa: E402
from kit import FACES, SIDES, Anim, Cut, Device  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, 'src/main/resources/assets/mio_icif')
NS = 'mio_icif:'
SHEET = 'block/works/parts'
SHEET_W = 256


def png(a):
    """The smallest honest file: indexed when it can be, and never a different pixel."""
    im = Image.fromarray(a)
    colors = {tuple(p) for p in a.reshape(-1, 4)}
    best = None
    tries = [im]
    if all(c[3] == 255 for c in colors):
        tries.append(im.convert('RGB'))
    if len(colors) <= 256:
        pal = sorted(colors, key=lambda c: (c[3], c))
        idx = {c: i for i, c in enumerate(pal)}
        p = Image.new('P', im.size)
        p.putdata([idx[tuple(q)] for q in a.reshape(-1, 4)])
        p.putpalette([v for c in pal for v in c[:3]])
        tries.append(p)
        clear = [c[3] for c in pal]
    for t in tries:
        b = io.BytesIO()
        kw = {'transparency': bytes(clear)} if t.mode == 'P' and min(clear) < 255 else {}
        t.save(b, 'PNG', optimize=True, **kw)
        b = b.getvalue()
        if best is None or len(b) < len(best):
            best = b
    assert (np.asarray(Image.open(io.BytesIO(best)).convert('RGBA'))[a[..., 3] > 0] == a[a[..., 3] > 0]).all()
    return best


class Textures:
    """One file for each different picture. What several devices share is named after what it is."""

    def __init__(self):
        self.by_hash, self.files, self.names = {}, {}, {}

    def share(self, face, name): self.names[self.key(face)] = name

    @staticmethod
    def key(face): return hashlib.sha1(face.a.tobytes() + str(face.a.shape).encode()).hexdigest()

    def add(self, face, name):
        k = self.key(face)
        if k not in self.by_hash:
            ref = 'block/works/' + self.names.get(k, name)
            n = 2
            while ref in self.files:
                ref, n = f'block/works/{name}_{n}', n + 1
            self.by_hash[k] = ref
            self.files[ref] = png(face.a)
        return self.by_hash[k]


class Sheet:
    """All textures of the moving parts on one picture, each with its edge repeated once."""

    def __init__(self):
        self.items, self.place = {}, {}

    def add(self, face):
        k = Textures.key(face)
        self.items.setdefault(k, face)
        return k

    def pack(self):
        """Rows of falling height. The height is a multiple of 16, so the sheet does not cost the atlas its smaller levels."""
        w0, x, y, row = SHEET_W, 0, 0, 0
        for k, f in sorted(self.items.items(), key=lambda e: (-e[1].h, -e[1].w, e[0])):
            w, h = f.w + 2, f.h + 2
            if x + w > w0:
                x, y, row = 0, y + row, 0
            self.place[k] = (x + 1, y + 1, f.w, f.h)
            x, row = x + w, max(row, h)
        self.h = (y + row + 15) // 16 * 16
        im = np.zeros((self.h, w0, 4), np.uint8)
        for k, (x, y, w, h) in self.place.items():
            im[y - 1:y + h + 1, x - 1:x + w + 1] = np.pad(self.items[k].a, ((1, 1), (1, 1), (0, 0)), 'edge')
        self.image = im
        return im

    def uv(self, k):
        x, y, w, h = self.place[k]
        sx, sy = 16 / SHEET_W, 16 / self.h
        return [round(v, 5) for v in (x * sx, y * sy, (x + w) * sx, (y + h) * sy)]


# ------------------------------------------------------------------------------------------------ geometry
def at(d, u, v, depth):
    """A pixel corner of a face, `depth` pixels into the block, in block pixels."""
    return {'north': (16 - u, 16 - v, depth), 'south': (u, 16 - v, 16 - depth), 'west': (depth, 16 - v, u),
            'east': (16 - depth, 16 - v, 16 - u), 'up': (u, 16 - depth, v), 'down': (u, depth, 16 - v)}[d]


OPP = {'north': 'south', 'south': 'north', 'west': 'east', 'east': 'west', 'up': 'down', 'down': 'up'}
#: the directions that the picture's left and top point to, seen from outside
LEFT = {'north': 'east', 'south': 'west', 'west': 'north', 'east': 'south', 'up': 'west', 'down': 'west'}
TOP = {'north': 'up', 'south': 'up', 'west': 'up', 'east': 'up', 'up': 'north', 'down': 'south'}


def box(a, b):
    f, t = [min(p, q) for p, q in zip(a, b)], [max(p, q) for p, q in zip(a, b)]
    return [num(v) for v in f], [num(v) for v in t]


def num(v):
    v = round(float(v), 4)
    return int(v) if v == int(v) else v


def strips(rects, within=(0, 0, 16, 16)):
    """The rectangle `within` without the others, in as few pieces as rows allow."""
    X0, Y0, X1, Y1 = within
    ys = sorted({Y0, Y1, *[r[1] for r in rects], *[r[3] for r in rects]})
    rows = []
    for y0, y1 in zip(ys, ys[1:]):
        spans, x = [], X0
        for r in sorted(r for r in rects if r[1] <= y0 and r[3] >= y1):
            if r[0] > x:
                spans.append((x, r[0]))
            x = max(x, r[2])
        if x < X1:
            spans.append((x, X1))
        if rows and rows[-1][2] == spans:
            rows[-1][1] = y1
        else:
            rows.append([y0, y1, spans])
    return [(x0, y0, x1, y1) for y0, y1, spans in rows for x0, x1 in spans]


def inside(a, b): return a is not b and a[0] >= b[0] and a[1] >= b[1] and a[2] <= b[2] and a[3] <= b[3]


def body(dev):
    """The elements of the block: whole faces in one box, faces with recesses in strips, plates and walls. A recess may lie in the
    bottom of a larger one."""
    els = []
    if dev.bare:
        return els
    plain = {d: {'uv': [0, 0, 16, 16], 'texture': '#joint' if dev.joint else '#' + d, 'cullface': d} for d in FACES if d not in dev.recesses}
    if plain:
        els.append({'from': [0, 0, 0], 'to': [16, 16, 16], 'faces': plain})

    def sheet(d, rect, depth, casing=False):
        x0, y0, x1, y1 = rect
        if casing and dev.joint:
            f, t = box(at(d, x0, y0, 0), at(d, x1, y1, 0))
            els.append({'from': f, 'to': t, 'faces': {d: {'uv': [num(v) for v in rect], 'texture': '#joint', 'cullface': d}}})
            return
        f, t = box(at(d, x0, y0, depth), at(d, x1, y1, depth))
        els.append({'from': f, 'to': t, 'faces': {d: {'uv': [num(v) for v in (x0, y0, x1, y1)], 'texture': '#' + d, 'cullface': d}}})
    for d, rects in dev.recesses.items():
        around = {i: [j for j, o in enumerate(rects) if inside(r, o)] for i, r in enumerate(rects)}
        parent = {i: max(js, key=lambda j: rects[j][4]) if js else None for i, js in around.items()}
        for r in strips([rects[i][:4] for i in parent if parent[i] is None]):
            sheet(d, r, 0, True)
        for i, (x0, y0, x1, y1, depth, through) in enumerate(rects):
            for r in strips([rects[j][:4] for j in parent if parent[j] == i], (x0, y0, x1, y1)) if not through else ():
                sheet(d, r, depth)
            top = 0 if parent[i] is None else rects[parent[i]][4]
            if depth <= top:
                continue
            # the walls take the colour of the edge of the plate
            for a, b, looks, uv in (((x0, y0, top), (x0, y1, depth), OPP[LEFT[d]], [x0, y0, x0 + .5, y1]),
                                    ((x1, y0, top), (x1, y1, depth), LEFT[d], [x1 - .5, y0, x1, y1]),
                                    ((x0, y0, top), (x1, y0, depth), OPP[TOP[d]], [x0, y0, x1, y0 + .5]),
                                    ((x0, y1, top), (x1, y1, depth), TOP[d], [x0, y1 - .5, x1, y1])):
                f, t = box(at(d, *a), at(d, *b))
                els.append({'from': f, 'to': t, 'faces': {looks: {'uv': wall_uv(d, looks, uv), 'texture': '#' + d, 'cullface': d}}})
    return els


def wall_uv(d, looks, uv):
    return [num(v) for v in uv]


def part_elements(boxes, sheet, anims, cull=None):
    out = []
    for b in boxes:
        faces = {}
        for d, f in b.tex.items():
            if isinstance(f, (Anim, Cut)):
                a, uv = (f.anim, f.uv) if isinstance(f, Cut) else (f, [0, 0, 16, 16])
                anims.add(a.name)
                faces[d] = {'uv': uv, 'texture': '#' + a.name}
            else:
                faces[d] = {'uv': sheet.uv(sheet.add(f)), 'texture': '#parts'}
            if cull:
                faces[d]['cullface'] = cull
        e = {'from': [num(v) for v in b.f], 'to': [num(v) for v in b.t]}
        if b.r:
            e['rotation'] = {'origin': [num(v) for v in b.r[2]], 'axis': b.r[0], 'angle': num(b.r[1])}
        if b.turn % 360: e['turn'] = num(b.turn % 360)
        e['faces'] = faces
        out.append(e)
    return out


def make_rig(dev, sheet, anims):
    if not (dev.parts or dev.air):
        return None
    rig = {'spin': dict(zip(('up', 'down', 'warm', 'cool'), dev.spin or (1.2, 2.4, 6, 14)))}
    if dev.free: rig['spin']['free'] = True
    if period(dev):
        rig['period'] = period(dev)
    rig['parts'] = []
    for p in dev.parts:
        j = {'name': p.name, 'pivot': [num(v) for v in p.pivot]}
        if p.side != 'north':
            j['side'] = p.side
        for k in ('moves', 'light', 'show', 'goods'):
            if getattr(p, k):
                j[k] = getattr(p, k)
        if p.detail:
            j['detail'] = True
        if not p.still:
            j['still'] = False
        if p.boxes:
            j['elements'] = part_elements(p.boxes, sheet, anims)
        rig['parts'].append(j)
    if dev.air:
        rig['air'] = dev.air
    return rig


def period(dev):
    """After how many seconds of full work every part stands as at rest again. A wheel looks the same after a part of its turn
    (`same`: how many times in a turn), so machines do not need long to come to rest."""
    from fractions import Fraction
    whole = Fraction(0)
    for p in dev.parts:
        if not p.still or p.show in ('run', 'fast', 'hot', 'fault', 'level'):
            continue        # it is not there when the machine stands
        for m in p.moves:
            if m.get('rate') and m['do'] != 'shake':
                one = 1 / Fraction(abs(m['rate'])).limit_denominator(1000) / m.get('same', 1)
                if not whole:
                    whole = one
                else:   # the least common multiple of two fractions
                    a, b = whole, one
                    whole = Fraction(np.lcm(a.numerator * b.denominator, b.numerator * a.denominator).item(), a.denominator * b.denominator)
    assert whole <= 40, (dev.id, 'comes to rest only after', float(whole), 's')
    return round(float(whole), 12)       # a machine runs for hours: a small error adds up


#: casings that banks share: name -> picture(top, edges)
JOINTS = kit.JOINTS


# ------------------------------------------------------------------------------------------------ files
def designs():
    import designs as package
    for m in sorted(pkgutil.iter_modules(package.__path__), key=lambda m: m.name):
        importlib.import_module('designs.' + m.name)
    return Device.all


def variants(dev):
    """The turns of a block. Other properties (links) are not named, thus every state finds its model; a mode is named when it has a look."""
    turns = {'north': {}, 'east': {'y': 90}, 'south': {'y': 180}, 'west': {'y': 270}}
    if 'facing6' in dev.states:
        turns |= {'up': {'x': 270}, 'down': {'x': 90}}
    if not {'facing4', 'facing6'} & set(dev.states):
        turns = {None: {}}
    run = next((p for p in ('active', 'lit', 'working') if p in dev.states), None)
    if 'charging' in dev.states:    # works in both directions
        return {f'charging={a},discharging={b},facing={f}': {'model': NS + 'block/' + dev.id + (dev.on_suffix if 'true' in (a, b) else ''), **turn}
                for f, turn in turns.items() for a in ('false', 'true') for b in ('false', 'true')}
    out = {}
    mode, looks = dev.modes or (None, {None: dev.id})
    for f, turn in turns.items():
        for on in ('false', 'true') if run else (None,):
            for value, id in looks.items():
                key = ','.join(q for q in (f'{run}={on}' if run == 'active' else '', f and f'facing={f}', f'{run}={on}' if run and run != 'active' else '', mode and f'{mode}={value}') if q)
                out[key] = {'model': NS + 'block/' + id + (dev.on_suffix if on == 'true' else ''), **turn}
    return out


def dumps(d): return (json.dumps(d, separators=(',', ':'), ensure_ascii=False) + '\n').encode()


def files():
    """Every file of the devices: path below assets/mio_icif -> bytes."""
    devices = designs()
    tex, sheet, out = Textures(), Sheet(), {}
    for name, h in kit.HULLS.items():
        for k, paint in h.items():
            tex.share(paint(), f'hull_{name}_{k}')
    for d in devices.values():
        for b in [b for p in d.parts for b in p.boxes] + [b for b, _ in d.extra]:
            for f in b.tex.values():
                if not isinstance(f, (Anim, Cut)):
                    sheet.add(f)
    shapes = goods.parts()
    for boxes in shapes.values():
        for b in boxes:
            for f in b.tex.values(): sheet.add(f)
    if sheet.items:
        out['textures/' + SHEET + '.png'] = png(sheet.pack())
    for dev in devices.values():
        short = dev.id.split('/', 1)[-1].replace('block_', '')
        anims = set()
        rig = make_rig(dev, sheet, anims)
        t = {f: NS + tex.add(dev.faces[f], short + '_' + f) for f in ('north', 'south', 'west', 'east', 'up', 'down') if not dev.bare and (not dev.joint or f in dev.recesses)}
        if dev.joint:
            t['joint'] = NS + f'block/works/{dev.joint}_side_15'
            for i in range(32):
                out[f'textures/block/works/{dev.joint}_{"top" if i > 15 else "side"}_{i % 16}.png'] = png(JOINTS[dev.joint](i > 15, i % 16).a)
        t['particle'] = t['joint'] if dev.joint else NS + tex.add(kit.HULLS[dev.hull]['side'](), 'hull')
        els = body(dev) + [e for b, side in dev.extra for e in part_elements([b], sheet, anims, side)]
        if rig and rig.get('parts') or dev.extra:
            t['parts'] = NS + SHEET
        for a in sorted(anims):
            t[a] = NS + 'block/works/' + a
        out[f'models/block/{dev.id}.json'] = dumps({'parent': 'minecraft:block/block', 'loader': NS + 'machine', **({'joint': NS + 'block/works/' + dev.joint} if dev.joint else {}), 'textures': t, 'elements': els, **({'rig': rig} if rig else {})})
        if dev.on_suffix:   # the running machine: the same shape, other pictures
            lit = {f: NS + tex.add(p, short + '_' + f + '_on') for f, p in dev.on.items()}
            out[f'models/block/{dev.id}{dev.on_suffix}.json'] = dumps({'parent': NS + 'block/' + dev.id, 'textures': {**{f: r for f, r in lit.items() if r != t[f]}, **({'running': '#particle'} if rig else {})}})
        # the data generation writes the block states of the registry's machine blocks: those are not written twice (audit.py compares them)
        if dev.states is not None and not os.path.exists(os.path.join(ROOT, 'src/generated/resources/assets/mio_icif/blockstates', dev.id + '.json')):
            out[f'blockstates/{dev.id}.json'] = dumps({'variants': variants(dev)})
    out['models/block/works/goods.json'] = dumps({'loader': NS + 'machine', 'textures': {'parts': NS + SHEET, 'particle': NS + SHEET}, 'elements': [], 'rig': {
        'parts': [{'name': n, 'still': False, 'elements': part_elements(boxes, sheet, set())} for n, boxes in shapes.items()]}})
    for a in Anim.all.values():
        out[f'textures/block/works/{a.name}.png'] = png(np.concatenate([f.a for f in a.frames]))
        out[f'textures/block/works/{a.name}.png.mcmeta'] = dumps({'animation': {'frametime': a.ticks, **({'height': a.h, 'width': a.w} if a.h != a.w else {}),
                                                                                   **({'interpolate': True} if a.blend else {})}})
    for path, f in kit.SKINS.items():
        out['textures/' + path + '.png'] = png(f.a)
    for ref, b in tex.files.items():
        out['textures/' + ref + '.png'] = b
    return out


def main():
    check = '--check' in sys.argv
    wrong = 0
    made = files()
    for path, data in sorted(made.items()):
        f = os.path.join(OUT, path)
        old = open(f, 'rb').read() if os.path.exists(f) else None
        if old != data:
            wrong += 1
            if check:
                print('differs' if old else 'missing', path)
            else:
                os.makedirs(os.path.dirname(f), exist_ok=True)
                open(f, 'wb').write(data)
    # what an earlier run made and this one does not
    for folder in ('textures/block/works',):
        for base, _, names in os.walk(os.path.join(OUT, folder)):
            for n in names:
                p = os.path.relpath(os.path.join(base, n), OUT)
                if p not in made:
                    wrong += 1
                    print('left over' if check else 'removed', p)
                    if not check:
                        os.remove(os.path.join(base, n))
    tex = sum(len(b) for p, b in made.items() if p.endswith('.png'))
    print(f'{len(Device.all)} devices, {len(made)} files, {wrong} changed; textures {tex} bytes in {sum(p.endswith(".png") for p in made)} files')
    return 1 if check and wrong else 0


if __name__ == '__main__':
    sys.exit(main())
