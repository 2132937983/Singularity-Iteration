#!/usr/bin/env python3
"""
0.1.11.463: cuts the baked armour meshes into the components they are built from, and plans how they go together.

Every cuboid of a mesh goes to exactly one component (RULES: body part, a box test on its middle and size). For each component the
planner then works out

  axis   the direction it comes in from (away from the body, part space): the one that hits nothing that is already in place
  need   what has to be in place before: the frame it sits on, and whatever lies under it
  layer  how deep it sits: 0 lining, 1 frame, 2 inner, 3 outer

and checks the plan: every face belongs to one component, the needs have no circle, and no component goes through another one on
its way in (a sweep of the cuboids in steps of an eighth of a pixel).

Usage: assembly.py [--check]     writes / checks assets/mio_icif/armor_models/assembly/<model>.json
"""
import collections
import json
import math
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
MODELS = os.path.join(ROOT, 'src/main/resources/assets/mio_icif/armor_models')
OUT = os.path.join(MODELS, 'assembly')
SUITS = ['nano', 'quantum', 'quantum_apex']
PIECES = ['helmet', 'chestplate', 'leggings', 'boots']
EXTRA = ['advanced_quantum_chestplate', 'heavy_quantum_chestplate', 'solar_helmet', 'advanced_solar_helmet', 'hybrid_solar_helmet', 'ultimate_solar_helmet']


class Cube:
    """Faces that share corners: one cuboid of the source model (or a nozzle with its inside)."""
    def __init__(self, quads, index):
        self.index = index
        pts = [quads[i]['v'][k * 5:k * 5 + 3] for i in index for k in range(4)]
        self.lo = [min(p[a] for p in pts) for a in range(3)]
        self.hi = [max(p[a] for p in pts) for a in range(3)]
        self.mid = [(self.lo[a] + self.hi[a]) / 2 for a in range(3)]
        self.size = [self.hi[a] - self.lo[a] for a in range(3)]
        self.volume = math.prod(s + 0.05 for s in self.size)


def cubes(quads):
    parent = list(range(len(quads)))

    def find(a):
        while parent[a] != a:
            parent[a] = parent[parent[a]]
            a = parent[a]
        return a
    seen = {}
    for i, q in enumerate(quads):
        for k in range(4):
            key = tuple(round(x * 50) for x in q['v'][k * 5:k * 5 + 3])
            if key in seen:
                parent[find(i)] = find(seen[key])
            else:
                seen[key] = i
    groups = collections.defaultdict(list)
    for i in range(len(quads)):
        groups[find(i)].append(i)
    return [Cube(quads, g) for g in groups.values()]


# ------------------------------------------------------------------ the components
# (id, pack, kind, weight, layer, test). {s} is the side: r (the wearer's right, -x) or l. The first rule that fits takes the cube.
# kind: lining (spreads over the body), frame (carries the rest), plate, power, joint, sensor
def side(c):
    return 'r' if c.mid[0] < 0 else 'l'


def mid(c, w=0.7):
    return abs(c.mid[0]) < w


BODY = [
    ('lining', 'core', 'lining', 1, 0, lambda c: c.size[0] > 8 and c.size[1] > 11),
    ('yoke', 'core', 'frame', 3, 1, lambda c: c.size[0] > 8.5 and c.mid[1] < 4),
    ('belt', 'core', 'frame', 2, 1, lambda c: c.size[0] > 8.5),
    ('backframe', 'power', 'frame', 3, 1, lambda c: mid(c) and c.size[0] > 7 and c.mid[2] > 1.5),
    ('abdomen', 'core', 'frame', 2, 1, lambda c: mid(c) and c.size[0] > 5.5 and c.mid[2] < 0),
    ('buckle', 'core', 'joint', 1, 3, lambda c: c.mid[2] < 0 and c.mid[1] > 9.8),
    ('lumbar', 'power', 'plate', 1, 2, lambda c: mid(c) and c.mid[2] > 0 and c.mid[1] > 9.5),
    ('spine', 'power', 'power', 2, 3, lambda c: mid(c) and c.mid[2] > 0),
    ('sternum', 'breast_{s}', 'power', 2, 3, lambda c: mid(c) and c.mid[1] < 6.1),
    ('midriff', 'core', 'plate', 1, 2, lambda c: mid(c)),
    ('breast_{s}', 'breast_{s}', 'plate', 2, 2, lambda c: c.mid[2] < 0 and c.mid[1] < 5.2),
    ('rib_{s}', 'breast_{s}', 'plate', 1, 2, lambda c: c.mid[2] < 0),
    ('pylon_{s}', 'power', 'frame', 2, 2, lambda c: c.hi[0] - c.lo[0] > 2.6 and c.lo[2] > 3.2 and c.hi[1] < 5.1 and c.lo[1] < -1 or c.lo[1] < -1.5),
    ('scapula_{s}', 'power', 'plate', 1, 2, lambda c: c.hi[2] < 4.3 and c.mid[1] < 2.6),
    ('radiator_{s}', 'power', 'plate', 1, 2, lambda c: c.hi[2] < 4.8),
    ('boom_{s}', 'power', 'power', 2, 3, lambda c: abs(c.mid[0]) > 4 and c.lo[2] > 4),
    ('mount_{s}', 'power', 'joint', 1, 3, lambda c: c.mid[1] < 6.1),
    ('nozzle_{s}', 'power', 'power', 2, 3, lambda c: True),
]
ARM = [
    ('lining_{s}', 'arm_{s}', 'lining', 1, 0, lambda c: c.size[1] > 9),
    ('shoulder_{s}', 'arm_{s}', 'frame', 2, 1, lambda c: c.size[0] > 5.3 and c.mid[1] < 1),
    ('pauldron_{s}', 'arm_{s}', 'plate', 2, 2, lambda c: c.mid[1] < 1.9),
    ('elbow_{s}', 'arm_{s}', 'joint', 1, 1, lambda c: c.size[0] > 4.5),
    ('upperarm_{s}', 'arm_{s}', 'plate', 1, 2, lambda c: c.mid[1] < 4.5),
    ('vambrace_{s}', 'arm_{s}', 'plate', 2, 2, lambda c: True),
]
HAND = [
    ('glove_{s}', 'arm_{s}', 'lining', 1, 0, lambda c: c.size[0] > 4.5 and c.size[1] > 2.3),
    ('gauntlet_{s}', 'arm_{s}', 'joint', 1, 2, lambda c: True),
]
LEG = [
    ('lining_{s}', 'leg_{s}', 'lining', 1, 0, lambda c: c.size[1] > 6.8 and c.size[0] > 4.5 and c.hi[1] < 8),
    ('hip_{s}', 'leg_{s}', 'frame', 2, 1, lambda c: c.size[0] > 4.8 and c.mid[1] < 2),
    ('knee_{s}', 'leg_{s}', 'joint', 1, 3, lambda c: c.mid[2] < -1.5 and c.mid[1] > 4.6),
    ('cuisse_{s}', 'leg_{s}', 'plate', 2, 2, lambda c: c.mid[2] < -1.5),
    ('hamstring_{s}', 'leg_{s}', 'plate', 1, 2, lambda c: c.mid[2] > 1.5),
    ('thigh_{s}', 'leg_{s}', 'plate', 1, 2, lambda c: True),
]
BOOT = [
    ('lining_{s}', 'boot_{s}', 'lining', 1, 0, lambda c: c.size[1] > 5.5 and c.size[0] > 4.5),
    ('sole_{s}', 'boot_{s}', 'frame', 2, 1, lambda c: c.size[2] > 7),
    ('calf_{s}', 'boot_{s}', 'frame', 2, 1, lambda c: c.size[0] > 4 and c.size[1] > 3.5 and c.mid[2] > 1.5),
    ('heel_{s}', 'boot_{s}', 'power', 1, 3, lambda c: c.mid[2] > 1.2),
    ('greave_{s}', 'boot_{s}', 'plate', 2, 2, lambda c: c.mid[2] < -1.5 and c.mid[1] < 9.6),
    ('instep_{s}', 'boot_{s}', 'plate', 1, 2, lambda c: c.mid[2] < -1.5),
    ('ankle_{s}', 'boot_{s}', 'plate', 1, 2, lambda c: True),
]
HEAD = [
    ('lining', 'helm', 'lining', 1, 0, lambda c: c.size[1] > 9 and c.size[0] > 9),
    ('crown', 'helm', 'frame', 3, 1, lambda c: c.size[0] > 9 and c.mid[1] < -7.9),
    ('visor', 'visor', 'sensor', 2, 2, lambda c: c.size[0] > 9 and c.mid[2] < -4 and c.mid[1] > -6),
    ('horn_{s}', 'helm', 'sensor', 1, 3, lambda c: abs(c.mid[0]) > 1 and c.lo[1] < -9.9),
    ('crest_{s}', 'helm', 'sensor', 1, 3, lambda c: abs(c.mid[0]) > 1 and c.lo[1] < -9.05 and c.size[2] > 4),
    ('brow', 'visor', 'frame', 2, 2, lambda c: c.size[0] > 8 and c.mid[2] < -4),
    ('jaw', 'visor', 'plate', 1, 3, lambda c: mid(c) and c.mid[2] < -4 and c.mid[1] > -2.3),
    ('bridge', 'visor', 'sensor', 1, 3, lambda c: mid(c) and c.mid[2] < -4),
    ('occiput', 'helm', 'plate', 2, 2, lambda c: mid(c) and c.mid[2] > 3),
    ('ear_{s}', 'helm', 'sensor', 1, 2, lambda c: abs(c.mid[0]) > 4.3 and c.mid[2] > -4 and c.mid[1] < -2.6),
    ('cheek_{s}', 'visor', 'plate', 1, 3, lambda c: abs(c.mid[0]) > 1 and c.mid[1] > -4.2 and c.mid[2] < 0),
    ('templ_{s}', 'visor', 'plate', 1, 3, lambda c: abs(c.mid[0]) > 0.7 and c.mid[2] < 0),
    ('nape_{s}', 'helm', 'plate', 1, 2, lambda c: True),
]
SOLAR = [('lining', 'helm', 'lining', 1, 0, lambda c: False),
         ('array', 'visor', 'power', 2, 3, lambda c: c.mid[1] < -8.6),
         ('shell', 'helm', 'frame', 3, 1, lambda c: True)]

# what a component sits on when it is there (the planner adds what lies under it)
SEAT = {'yoke': ['lining'], 'belt': ['lining'], 'backframe': ['yoke'], 'abdomen': ['yoke'], 'spine': ['backframe'], 'lumbar': ['backframe', 'belt'],
        'breast_{s}': ['yoke'], 'sternum': ['yoke'], 'midriff': ['abdomen'], 'rib_{s}': ['abdomen'], 'buckle': ['belt'], 'scapula_{s}': ['backframe'],
        'radiator_{s}': ['backframe'], 'pylon_{s}': ['yoke'], 'mount_{s}': ['radiator_{s}', 'scapula_{s}'], 'boom_{s}': ['mount_{s}'], 'nozzle_{s}': ['mount_{s}'],
        'shoulder_{s}': ['lining_{s}'], 'pauldron_{s}': ['shoulder_{s}'], 'elbow_{s}': ['lining_{s}'], 'upperarm_{s}': ['lining_{s}'], 'vambrace_{s}': ['elbow_{s}'],
        'gauntlet_{s}': ['glove_{s}'], 'hip_{s}': ['lining_{s}'], 'cuisse_{s}': ['hip_{s}'], 'hamstring_{s}': ['hip_{s}'], 'thigh_{s}': ['hip_{s}'], 'knee_{s}': ['cuisse_{s}'],
        'sole_{s}': ['lining_{s}'], 'calf_{s}': ['lining_{s}'], 'heel_{s}': ['calf_{s}'], 'greave_{s}': ['lining_{s}'], 'instep_{s}': ['sole_{s}'], 'ankle_{s}': ['calf_{s}'],
        'crown': ['lining'], 'occiput': ['crown'], 'nape_{s}': ['crown'], 'ear_{s}': ['crown'], 'horn_{s}': ['crown'], 'crest_{s}': ['crown'],
        'visor': ['crown'], 'brow': ['visor'], 'jaw': ['visor'], 'bridge': ['visor'], 'cheek_{s}': ['visor'], 'templ_{s}': ['brow', 'visor'], 'array': ['shell']}
AXES = [(1, 0, 0), (-1, 0, 0), (0, -1, 0), (0, 1, 0), (0, 0, -1), (0, 0, 1)]
REACH = 7.0          # pixels a component travels along its axis before it is home


def rules(model, part):
    if 'solar' in model:
        return SOLAR
    if part == 'head':
        return HEAD
    if part == 'body':
        return BODY
    if part.endswith('_arm'):
        return ARM
    if part.endswith('_hand'):
        return HAND
    return BOOT if model.endswith('boots') else LEG


def hits(a, b, shift):
    """Cuboid a, moved by shift, goes into cuboid b deeper than the joint allows (plates sit in each other by up to a pixel)."""
    for k in range(3):
        if min(a.hi[k] + shift[k], b.hi[k]) - max(a.lo[k] + shift[k], b.lo[k]) <= 0.02:
            return 0
    return math.prod(min(a.hi[k] + shift[k], b.hi[k]) - max(a.lo[k] + shift[k], b.lo[k]) for k in range(3))


def clash(mine, others, axis):
    """How much more mine cuts into others on its way out than it does at rest (pixels cubed), at its worst."""
    rest = sum(hits(a, b, (0, 0, 0)) for a in mine for b in others)
    worst = 0
    for i in range(1, int(REACH * 8) + 1):
        d = i / 8
        worst = max(worst, sum(hits(a, b, [axis[k] * d for k in range(3)]) for a in mine for b in others) - rest)
    return worst


def plan(model):
    data = json.load(open(os.path.join(MODELS, model + '.json')))
    comps = {}
    for part, quads in data['parts'].items():
        for cube in cubes(quads):
            for cid, pack, kind, weight, layer, test in rules(model, part):
                if test(cube):
                    break
            else:
                raise SystemExit(f'{model} {part}: no rule for {cube.lo} {cube.hi}')
            s = ('l' if part.startswith('left') else 'r') if part not in ('body', 'head') else side(cube)
            name = cid.replace('{s}', s)
            pack = pack.replace('{s}', 'l' if cid == 'sternum' else s)
            c = comps.setdefault(name, {'id': name, 'rule': cid, 'side': s, 'part': part, 'pack': pack, 'kind': kind, 'weight': weight, 'layer': layer, 'cubes': []})
            c['cubes'].append(cube)
    todo = sorted(comps.values(), key=lambda c: (c['layer'], -sum(q.volume for q in c['cubes'])))
    for c in todo:
        need = []
        for n in SEAT.get(c['rule'], []):
            n = n.replace('{s}', c['side'])
            if n in comps:
                need.append(n)
                if c['rule'] not in ('lumbar', 'mount_{s}'):
                    break
        c['need'] = need
    for c in todo:
        under = [o for o in todo if o is not c and o['part'] == c['part'] and o['layer'] < c['layer'] and o['kind'] != 'lining']
        solid = [q for o in under for q in o['cubes']]
        lo, hi = [min(q.lo[a] for q in c['cubes']) for a in range(3)], [max(q.hi[a] for q in c['cubes']) for a in range(3)]
        centre = [(lo[a] + hi[a]) / 2 for a in range(3)]
        heart = {'body': (0, 6, 0.4), 'head': (0, -4.5, 0), 'right_arm': (-1, 3, 0), 'left_arm': (1, 3, 0), 'right_hand': (-1, 9, 0), 'left_hand': (1, 9, 0)}.get(c['part'], (0, 3.4 if model.endswith('leggings') else 9.5, 0))
        out = [centre[a] - heart[a] for a in range(3)]
        if c['part'] == 'body':
            out[1] *= 0.35                                              # the torso opens to the front and to the back, not upwards
        n = math.sqrt(sum(v * v for v in out)) or 1
        fixed = {'crown': (0, -1, 0), 'sole_{s}': (0, 1, 0), 'abdomen': (0, 0, -1), 'backframe': (0, 0, 1), 'shell': (0, -1, 0), 'array': (0, -1, 0), 'visor': (0, 0, -1), 'calf_{s}': (0, 0, 1),
                 'brow': (0, 0, -1), 'midriff': (0, 0, -1), 'sternum': (0, 0, -1), 'occiput': (0, 0, 1), 'buckle': (0, 0, -1), 'spine': (0, 0, 1), 'lumbar': (0, 0, 1)}.get(c['rule'])
        if c['rule'] in ('yoke', 'belt', 'shoulder_{s}', 'elbow_{s}', 'hip_{s}', 'glove_{s}') or c['kind'] == 'lining':
            c['axis'], c['clash'] = [0, 0, 0], 0                        # a ring: it closes round the limb, it does not slide on
            c['ring'] = c['kind'] != 'lining'
            continue
        best = None
        for a in ([fixed] if fixed else AXES):
            score = clash(c['cubes'], solid, a) * 4 - sum(a[k] * out[k] for k in range(3)) / n
            if best is None or score < best[0]:
                best = (score, a)
        c['axis'] = list(best[1])
        c['clash'] = round(clash(c['cubes'], solid, best[1]), 2)
    return data, todo


def write(model):
    data, todo = plan(model)
    faces = {p: len(q) for p, q in data['parts'].items()}
    seen = collections.Counter()
    rows = []
    for c in todo:
        index = sorted(i for q in c['cubes'] for i in q.index)
        seen.update((c['part'], i) for i in index)
        runs = []
        for i in index:
            if runs and runs[-1][1] == i - 1:
                runs[-1][1] = i
            else:
                runs.append([i, i])
        row = {'id': c['id'], 'part': c['part'], 'pack': c['pack'], 'kind': c['kind'], 'weight': c['weight'], 'layer': c['layer']}
        if c.get('ring'):
            row['ring'] = True
        else:
            row['axis'] = c['axis']
        if c['need']:
            row['need'] = c['need']
        row['faces'] = [v for r in runs for v in r]
        rows.append(row)
    assert sum(faces.values()) == len(seen) and max(seen.values()) == 1, f'{model}: a face is missing or doubled'
    done = set()
    while len(done) < len(rows):
        step = [r['id'] for r in rows if r['id'] not in done and all(n in done for n in r.get('need', []))]
        assert step, f'{model}: the needs go round in a circle'
        done.update(step)
    text = '{\n  "format": "mio_icif:assembly/1",\n  "faces": ' + json.dumps(faces) + ',\n  "components": [\n' + ',\n'.join('    ' + json.dumps(r) for r in rows) + '\n  ]\n}\n'
    return text, rows, {c['id']: c['clash'] for c in todo}


def main():
    check = '--check' in sys.argv
    os.makedirs(OUT, exist_ok=True)
    bad = total = 0
    for model in [f'{s}_{p}' for s in SUITS for p in PIECES] + EXTRA:
        text, rows, clashes = write(model)
        path = os.path.join(OUT, model + '.json')
        old = open(path).read() if os.path.exists(path) else None
        if check and old != text:
            print('differs:', model)
            bad += 1
        if not check:
            open(path, 'w').write(text)
        total += len(rows)
        over = {k: v for k, v in clashes.items() if v > 1.0}
        print(f'{model:30} {len(rows):3} components, {len({r["pack"] for r in rows})} packs' + (f'  cuts through on the way in: {over}' if over else ''))
        bad += bool(over)
    print(f'{total} components, problems {bad}')
    sys.exit(bool(bad) and check)


if __name__ == '__main__':
    main()
