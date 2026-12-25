"""Applies a texture merge list: every model that names a member texture names the target instead, and the members
go. A target that does not exist yet is made from the member given as "source"; "keep_target" targets are never
written. --sync <assets/ns of another project> <path>... first copies those textures from that project (used to bring
the hand-drawn textures of 1.21.1 to the 26.x ports).

usage: python merge_textures.py <assets/ns> <merge json> [--sync <from assets/ns> <textures/... path>...] [--apply] [--backup <dir>]
Undo with: python split_block_sheets.py --restore <backup> --assets <assets/ns>"""
import argparse
import importlib.util
import json
import os
import shutil


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('assets')
    ap.add_argument('merges')
    ap.add_argument('--sync', nargs='+')
    ap.add_argument('--apply', action='store_true')
    ap.add_argument('--backup')
    a = ap.parse_args()
    assets = os.path.abspath(a.assets)
    ns = os.path.basename(assets.rstrip('/\\'))
    merges = json.load(open(a.merges, encoding='utf-8'))

    def ref(rel):
        return ns + ':' + rel[len('textures/'):-4]

    missing = [m for g in merges for m in g['members'] if not os.path.exists(os.path.join(assets, m))]
    print('%d merges, %d member textures (%d not found)' % (len(merges), sum(len(g['members']) for g in merges), len(missing)))
    for m in missing:
        print('  not found:', m)
    if not a.apply:
        return

    backup = os.path.abspath(a.backup)
    files = os.path.join(backup, 'files')
    manifest = {'assets': assets, 'created': [], 'changed': [], 'removed': []}

    def keep(rel, kind):
        dst = os.path.join(files, rel)
        if not os.path.exists(dst):
            os.makedirs(os.path.dirname(dst), exist_ok=True)
            shutil.copy2(os.path.join(assets, rel), dst)
        manifest[kind].append(rel)

    if a.sync:
        src = os.path.abspath(a.sync[0])
        for rel in a.sync[1:]:
            dst = os.path.join(assets, rel)
            if os.path.exists(dst):
                if open(dst, 'rb').read() == open(os.path.join(src, rel), 'rb').read():
                    continue
                keep(rel, 'changed')
            else:
                manifest['created'].append(rel)
            os.makedirs(os.path.dirname(dst), exist_ok=True)
            shutil.copy2(os.path.join(src, rel), dst)
            print('synced', rel)

    rename = {}
    for g in merges:
        members = [m for m in g['members'] if os.path.exists(os.path.join(assets, m))]
        target = g['target']
        tpath = os.path.join(assets, target)
        if not os.path.exists(tpath):
            if g.get('keep_target'):
                raise SystemExit('target missing: ' + target)
            os.makedirs(os.path.dirname(tpath), exist_ok=True)
            shutil.copy2(os.path.join(assets, g['source']), tpath)
            manifest['created'].append(target)
        for m in members:
            rename[ref(m)] = ref(target)

    spec = importlib.util.spec_from_file_location('split', os.path.join(os.path.dirname(os.path.abspath(__file__)), 'split_block_sheets.py'))
    split_tool = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(split_tool)
    changed = 0
    for d, _, fs in os.walk(os.path.join(assets, 'models')):
        for f in fs:
            if not f.endswith('.json'):
                continue
            p = os.path.join(d, f)
            model = split_tool.Model(p, '')
            tex = model.json.get('textures', {})
            hit = False
            for k, v in list(tex.items()):
                if isinstance(v, str) and (v if ':' in v else 'minecraft:' + v) in rename:
                    tex[k] = rename[v if ':' in v else 'minecraft:' + v]
                    hit = True
            if hit:
                keep(os.path.relpath(p, assets).replace(os.sep, '/'), 'changed')
                model.save()
                changed += 1
    for g in merges:
        for m in g['members']:
            if os.path.exists(os.path.join(assets, m)):
                keep(m, 'removed')
                os.remove(os.path.join(assets, m))
    os.makedirs(backup, exist_ok=True)
    json.dump(manifest, open(os.path.join(backup, 'manifest.json'), 'w', encoding='utf-8'), indent=1)
    print('applied: %d textures removed, %d made, %d models changed; backup %s'
          % (len(manifest['removed']), len([c for c in manifest['created'] if not c.endswith('.png') or True]), changed, backup))


if __name__ == '__main__':
    main()
