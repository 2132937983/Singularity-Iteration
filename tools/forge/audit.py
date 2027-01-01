"""Looks through the resources without the game: what ModelFilesGameTests checks in it, and what a redraw must not change.

usage: audit.py [--base <commit>]
 - no file lies in both resource roots;
 - every block state and item model leads to models and textures that exist, and no face names a texture nobody defines;
 - with --base: every block state of that commit still has exactly one variant, turned the same way, and no item model is gone.
"""
import json
import os
import subprocess
import sys

import assets as A

ROOTS = [os.path.join(A.ROOT, r) for r in ('src/main/resources', 'src/generated/resources')]


def paths(root, below='assets/mio_icif'):
    return {os.path.relpath(os.path.join(b, f), root) for b, _, fs in os.walk(os.path.join(root, below)) for f in fs if not f.startswith('.')}


def refs(node, key='model'):
    if isinstance(node, dict):
        for k, v in node.items():
            if k == key and isinstance(v, str): yield v
            else: yield from refs(v, key)
    elif isinstance(node, list):
        for v in node: yield from refs(v, key)


def variants(d):
    return {frozenset(q for q in k.split(',') if q): (v[0] if isinstance(v, list) else v) for k, v in d['variants'].items()}


def turned(v): return v.get('x', 0) % 360, v.get('y', 0) % 360


def faced(old):
    """Of a multipart file: how the part that only asks for the facing is turned."""
    out = {}
    for p in old['multipart']:
        w, v = p.get('when', {}), p['apply']
        v = v[0] if isinstance(v, list) else v
        f = w.get('facing') if set(w) == {'facing'} else None
        if f: out.setdefault(frozenset({f'facing={f}'}), v)
    return out


def models(todo, wrong):
    seen, above, blank = set(), set(), {}
    while todo:
        ref, why = todo.pop()
        ref = ref if ':' in ref else 'minecraft:' + ref
        if ref in seen or not ref.startswith('mio_icif:'): continue
        seen.add(ref)
        d = A.model_json(ref)
        if d is None: wrong.append(f'{why}: no model {ref}'); continue
        if isinstance(d.get('parent'), str): todo.append((d['parent'], ref)); above.add(d['parent'])
        todo += [(m, ref) for m in refs(d.get('overrides', []))]
        for k, t in d.get('textures', {}).items():
            if isinstance(t, str) and t.startswith('mio_icif:') and not A.find('textures', t, '.png'): wrong.append(f'{ref}: no texture {t}')
        tex, p = {}, d
        while p:        # the names this model and its parents define
            tex = {**p.get('textures', {}), **tex}
            q = p.get('parent')
            p = A.model_json(q) if isinstance(q, str) and 'builtin/' not in q else None
        for e in d.get('elements', []):
            for f in e.get('faces', {}).values():
                t = f['texture']
                hops = 0
                while t.startswith('#') and hops < 9: t, hops = tex.get(t[1:], ''), hops + 1
                if not t: blank[ref] = f['texture']
    # a model that others build on may leave its textures to them
    wrong += [f'{r}: nobody defines {t}' for r, t in blank.items() if r not in above]
    return seen


def main():
    wrong = []
    main_, made = paths(ROOTS[0]), paths(ROOTS[1])
    wrong += [f'in both roots: {p}' for p in sorted(main_ & made)]
    all_ = main_ | made
    todo = []
    for p in sorted(all_):
        if p.startswith('assets/mio_icif/blockstates/') and p.endswith('.json'):
            d = json.load(open(next(os.path.join(r, p) for r in ROOTS if os.path.exists(os.path.join(r, p))), encoding='utf-8-sig'))
            todo += [(m, p[28:]) for m in refs(d)]
        elif p.startswith('assets/mio_icif/models/item/') and p.endswith('.json'):
            todo.append(('mio_icif:' + p[23:-5], 'item'))
    seen = models(todo, wrong)
    states = 0
    if '--base' in sys.argv:
        base = sys.argv[sys.argv.index('--base') + 1]
        ls = subprocess.run(['git', 'ls-tree', '-r', '--name-only', base, 'src/main/resources/assets/mio_icif', 'src/generated/resources/assets/mio_icif'], cwd=A.ROOT, capture_output=True, text=True, check=True).stdout.split('\n')
        diff = set(subprocess.run(['git', 'diff', '--name-only', base], cwd=A.ROOT, capture_output=True, text=True, check=True).stdout.split('\n'))
        for f in ls:
            short = f.split('/resources/', 1)[-1]
            if '/models/item/' in f and short not in all_: wrong.append(f'gone: {short}')
            if '/blockstates/' not in f: continue
            if short not in all_: wrong.append(f'gone: {short}'); continue
            if f not in diff: continue
            old = json.loads(subprocess.run(['git', 'show', f'{base}:{f}'], cwd=A.ROOT, capture_output=True, check=True).stdout.decode('utf-8-sig'))
            new = json.load(open(next(os.path.join(r, short) for r in ROOTS if os.path.exists(os.path.join(r, short))), encoding='utf-8-sig'))
            if 'variants' not in new: print('look at it by hand (multipart):', short); continue
            now = variants(new)
            for k, v in (variants(old) if 'variants' in old else faced(old)).items():
                states += 1
                # a file may name more properties than before, as long as all of those stand the same way
                fit = [w for q, w in now.items() if q <= k] or list({turned(w): w for q, w in now.items() if k < q}.values())
                if len(fit) != 1: wrong.append(f'{short}: {len(fit)} variants for {",".join(sorted(k))}')
                elif turned(fit[0]) != turned(v): wrong.append(f'{short}: {",".join(sorted(k))} was turned {turned(v)}, now {turned(fit[0])}')
    for w in wrong[:80]: print(w)
    print(f'{len(all_)} files, {len(seen)} models looked at, {states} old states compared, {len(wrong)} faults')
    return 1 if wrong else 0


if __name__ == '__main__':
    sys.exit(main())
