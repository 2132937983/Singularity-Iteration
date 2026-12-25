"""Merges pixel-identical per-face textures made by split_block_sheets.py into one texture each and points the models
at it. A texture several machines share gets a name of its own (the basic machine casing side: casing/machine_side);
one a family shares is named after the family (block_titanium_tank_side); one a machine repeats on several faces is
named after the machine and its faces (block_chunk_loader_all). A standalone texture with the same pixels joins in.

Names of shared textures come from a JSON table (member texture path -> new path under textures/block/) made by looking
at the textures; groups that are not in it are named by the rules above.

usage:
  python dedup_block_textures.py <assets/<ns>> --split-backup <dir> [--names <json>] [--src <java dir>] [--apply] [--backup <dir>]
Undo with: python split_block_sheets.py --restore <dedup backup> --assets <assets/<ns>>   (before undoing the split)"""
import argparse
import collections
import datetime
import json
import os
import re
import shutil
import struct

from PIL import Image

DIRS = ['down', 'up', 'north', 'south', 'west', 'east']
SIDES = {'north', 'south', 'west', 'east'}


def png_size(path):
    with open(path, 'rb') as h:
        b = h.read(24)
    return struct.unpack('>II', b[16:24])


def pixels(path):
    img = Image.open(path).convert('RGBA')
    data = img.get_flattened_data() if hasattr(img, 'get_flattened_data') else img.getdata()
    return img.size, tuple((0, 0, 0, 0) if p[3] == 0 else p for p in data)


def face_label(dirs):
    dirs = set(dirs)
    if dirs == set(DIRS):
        return 'all'
    if dirs == SIDES:
        return 'side'
    if dirs == {'up', 'down'}:
        return 'end'
    if len(dirs) == 5:
        return 'except_' + (set(DIRS) - dirs).pop()
    return '_'.join(d for d in DIRS if d in dirs) or 'face'


def dirs_of(label):
    """Directions a split label stands for (labels: north, side, end, all, except_up, up_2, east_west...)."""
    out = set()
    for t in label.split('_'):
        if t in DIRS:
            out.add(t)
        elif t == 'side':
            out |= SIDES
        elif t == 'end':
            out |= {'up', 'down'}
        elif t == 'all':
            out |= set(DIRS)
    if label.startswith('except_'):
        out = set(DIRS) - {label.split('_')[1]}
    return out


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('assets')
    ap.add_argument('--split-backup', required=True)
    ap.add_argument('--names')
    ap.add_argument('--src')
    ap.add_argument('--apply', action='store_true')
    ap.add_argument('--backup')
    a = ap.parse_args()

    assets = os.path.abspath(a.assets)
    ns = os.path.basename(assets.rstrip('/\\'))
    split = json.load(open(os.path.join(a.split_backup, 'manifest.json'), encoding='utf-8'))
    created = [r for r in split['created'] if os.path.exists(os.path.join(assets, r))]
    sheets = sorted({os.path.splitext(r)[0] for r in split['removed']}, key=len, reverse=True)
    names = json.load(open(a.names, encoding='utf-8')) if a.names else {}

    def sheet_of(rel):
        base = os.path.splitext(rel)[0]
        return next(s for s in sheets if base.startswith(s + '_'))

    def label_of(rel):
        return os.path.splitext(rel)[0][len(sheet_of(rel)) + 1:]

    def ref(rel):
        return ns + ':' + rel[len('textures/'):-4]

    # ---- groups of identical pixels: the split textures and the standalone block textures like them
    groups = collections.defaultdict(list)
    for rel in created:
        groups[pixels(os.path.join(assets, rel))].append(rel)
    standalone = collections.defaultdict(list)
    for d, _, fs in os.walk(os.path.join(assets, 'textures', 'block')):
        for f in fs:
            p = os.path.join(d, f)
            rel = os.path.relpath(p, assets).replace(os.sep, '/')
            if not f.endswith('.png') or rel in created or os.path.exists(p + '.mcmeta') or png_size(p) != (16, 16):
                continue
            k = pixels(p)
            if k in groups:
                standalone[k].append(rel)

    # standalone textures only models name can be folded into a new name
    other_text = []
    if a.src:
        for d, _, fs in os.walk(a.src):
            for f in fs:
                if f.endswith('.java'):
                    other_text.append(open(os.path.join(d, f), encoding='utf-8', errors='replace').read())
    for d, _, fs in os.walk(assets):
        if any(os.path.join(assets, x) in d for x in ('models', 'textures', 'lang')):
            continue
        for f in fs:
            if f.endswith('.json'):
                other_text.append(open(os.path.join(d, f), encoding='utf-8-sig', errors='replace').read())
    joined = '\n'.join(other_text)

    def model_only(rel):
        path = rel[len('textures/'):-4]
        return ('textures/' + path) not in joined and ('"' + path + '"') not in joined and (ns + ':' + path) not in joined

    taken = set()
    for d, _, fs in os.walk(os.path.join(assets, 'textures')):
        for f in fs:
            taken.add(os.path.relpath(os.path.join(d, f), assets).replace(os.sep, '/'))

    plan = []   # (target rel, members to replace, existing kept as target?)
    report = collections.Counter()
    for k, members in sorted(groups.items(), key=lambda kv: (-len(kv[1]), kv[1][0])):
        old = standalone.get(k, [])
        if len(members) + len(old) < 2:
            continue
        members = sorted(members)
        machines = sorted({sheet_of(m) for m in members})
        named = next((names[m] for m in members if m in names), None)
        target = None
        if named:
            target = 'textures/block/' + named + '.png'
            fold = [o for o in old if model_only(o)]
            keep = [o for o in old if o not in fold]
            if keep:   # a standalone texture that code names stays, and is the target
                target, fold = keep[0], fold
            members = members + fold
            report['named'] += 1
        elif old:
            target = old[0]
            report['standalone'] += 1
        else:
            labels = [label_of(m) for m in members]
            on = all(l.startswith('on_') for l in labels)
            stripped = {l[3:] if l.startswith('on_') else l for l in labels}
            dirs = set()
            for l in stripped:
                dirs |= dirs_of(l)
            face = next(iter(stripped)) if len(stripped) == 1 else face_label(dirs)
            if len(machines) == 1:
                base = machines[0]
                report['one machine'] += 1
            else:
                words = [m.split('/')[-1].split('_') for m in machines]
                shortest = min(len(w) for w in words)
                p = 0
                while p < shortest and all(w[p] == words[0][p] for w in words):
                    p += 1
                q = 0
                while q < shortest - p and all(w[-1 - q] == words[0][-1 - q] for w in words):
                    q += 1
                if p < 2:
                    report['unnamed (kept apart)'] += 1
                    continue
                folder = os.path.dirname(machines[0]) if len({os.path.dirname(m) for m in machines}) == 1 else 'textures/block/casing'
                base = folder + '/' + '_'.join(words[0][:p] + (words[0][-q:] if q else []))
                report['family'] += 1
            target = base + ('_on_' if on else '_') + face + '.png'
        # a free name: not another group's target, not an unrelated file
        stem, n = target[:-4], 2
        while (target in taken and target not in members and target not in old) or any(t == target for t, _ in plan):
            target = '%s_%d.png' % (stem, n)
            n += 1
        plan.append((target, [m for m in members if m != target]))

    gone = sum(len(m) for _, m in plan)
    new = sum(1 for t, m in plan if not os.path.exists(os.path.join(assets, t)))
    print('namespace %s: %d split textures in %d groups of identical pixels; %d groups merged (%s); %d files go, %d new names'
          % (ns, len(created), len(groups), len(plan), dict(report), gone, new))
    if not a.apply:
        for t, m in plan[:40]:
            print('  %-60s <- %d: %s' % (t[len('textures/block/'):], len(m), ', '.join(x.split('/')[-1] for x in m[:3])))
        return

    stamp = datetime.datetime.now().strftime('%Y%m%d-%H%M%S')
    backup = os.path.abspath(a.backup or ('texture-dedup-' + stamp))
    files = os.path.join(backup, 'files')
    manifest = {'assets': assets, 'created': [], 'changed': [], 'removed': []}

    def keep(rel, kind):
        dst = os.path.join(files, rel)
        if not os.path.exists(dst):
            os.makedirs(os.path.dirname(dst), exist_ok=True)
            shutil.copy2(os.path.join(assets, rel), dst)
        manifest[kind].append(rel)

    rename = {}
    for target, members in plan:
        tpath = os.path.join(assets, target)
        if not os.path.exists(tpath):
            os.makedirs(os.path.dirname(tpath), exist_ok=True)
            shutil.copy2(os.path.join(assets, members[0]), tpath)
            manifest['created'].append(target)
        for m in members:
            rename[ref(m)] = ref(target)

    # models
    import importlib.util
    spec = importlib.util.spec_from_file_location('split', os.path.join(os.path.dirname(os.path.abspath(__file__)), 'split_block_sheets.py'))
    split_tool = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(split_tool)
    changed = 0
    for d, _, fs in os.walk(os.path.join(assets, 'models')):
        for f in fs:
            if not f.endswith('.json'):
                continue
            p = os.path.join(d, f)
            m = split_tool.Model(p, '')
            tex = m.json.get('textures', {})
            hit = False
            for kname, v in list(tex.items()):
                if isinstance(v, str):
                    r = v if ':' in v else 'minecraft:' + v
                    if r in rename:
                        tex[kname] = rename[r]
                        hit = True
            if hit:
                keep(os.path.relpath(p, assets).replace(os.sep, '/'), 'changed')
                m.save()
                changed += 1
    for target, members in plan:
        for rel in members:
            keep(rel, 'removed')
            os.remove(os.path.join(assets, rel))
    os.makedirs(backup, exist_ok=True)
    json.dump(manifest, open(os.path.join(backup, 'manifest.json'), 'w', encoding='utf-8'), indent=1)
    print('applied: %d textures merged into %d (%d new names), %d models changed; backup %s'
          % (len(manifest['removed']), len(plan), len(manifest['created']), changed, backup))


if __name__ == '__main__':
    main()
