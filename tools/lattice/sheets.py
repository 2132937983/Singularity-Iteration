#!/usr/bin/env python3
"""PROJECT BASTION II: the pictures that go with the design (docs/design/lattice). Draws the moments, puts them on sheets. About a minute.
First the sheets of the buildings: python3 tools/lattice/views.py > build/lattice/views.json && sh tools/lattice/run.sh still build/lattice/show/views build/lattice/views.json"""
import json, os, subprocess, sys
from PIL import Image
R = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..')); K = os.path.join(R, 'build/lattice/show/keys'); V = os.path.join(R, 'build/lattice/show/views'); O = os.path.join(R, 'docs/design/lattice')
M = dict(
    flagship=(4, [('flag', t) for t in (2, 8, 11.6, 14.6, 18.2, 20.9, 24.5, 27, 29.2, 31, 34, 38, 41, 43, 47, 53)]),
    digital=(3, [('survey', 2.6), ('survey', 4.0), ('survey', 7.0), ('sight', 2.0), ('sight', 4.4), ('sight', 8.2), ('rewrite', 3.0), ('rewrite', 5.0), ('rewrite', 7.2)]),
    swarm=(4, [('lock', 1.5), ('lock', 2.9), ('lock', 3.7), ('lock', 5.2), ('roll', 1.0), ('roll', 4.0), ('roll', 6.6), ('roll', 10.2), ('build', 2.2), ('build', 4.0), ('build', 6.2), ('build', 10.8)]),
    suits=(4, [('quantum', 1.8), ('quantum', 2.9), ('quantum', 4.0), ('quantum', 6.4), ('nano', 1.0), ('nano', 2.2), ('nano', 3.0), ('nano', 5.4), ('eclipse', 1.2), ('eclipse', 2.3), ('eclipse', 2.9), ('eclipse', 5.2)]),
    moving=(0, [('tour_chamber', 8), ('tour_deep', 8), ('tour_sky', 9), ('tour_wafer', 8)]),
    angles=(3, [('quantum', 2.9, 'grid'), ('nano', 2.2, 'grid'), ('eclipse', 2.6, 'grid')]))
GRID = [['front', '正面'], ['side', '侧面'], ['game', '游戏视角'], ['eye', '第一人称']]


def main():
    os.makedirs(K, exist_ok=True); os.makedirs(O, exist_ok=True); S = [dict(name=f'{n}_{i:02d}', film=q[0], t=q[1], w=1280, h=720, **(dict(grid=GRID, bare=1) if len(q) > 2 else {})) for n, (_, l) in M.items() for i, q in enumerate(l)]
    half, jobs = [S[0::2], S[1::2]], []
    for i, l in enumerate(half):
        p = os.path.join(K, f'spec{i}.json'); json.dump(l, open(p, 'w'), ensure_ascii=False); jobs.append(subprocess.Popen(['sh', 'tools/lattice/run.sh', 'still', K, p], cwd=R, stdout=subprocess.DEVNULL))
    assert all(j.wait() == 0 for j in jobs), 'the studio failed'
    for i in range(2): os.remove(os.path.join(K, f'spec{i}.json'))
    def sheet(name, cols, files, w=640, h=360):
        a = Image.new('RGB', (cols * w + (cols - 1) * 4, (len(files) + cols - 1) // cols * (h + 4) - 4))
        for i, f in enumerate(files): a.paste(Image.open(f).convert('RGB').resize((w, h), Image.LANCZOS), (i % cols * (w + 4), i // cols * (h + 4)))
        p = os.path.join(O, name + '.jpg'); a.save(p, quality=86, optimize=True); print(name, a.size, os.path.getsize(p) // 1024, 'KiB')
    for n, (c, l) in M.items():
        if c: sheet(n, c, [os.path.join(K, f'{n}_{i:02d}.png') for i in range(len(l))], *((800, 450) if n == 'angles' else (640, 360)))
    for i, b in enumerate(('chamber', 'deep', 'skybow', 'wafer')): sheet(b, 2, [os.path.join(V, f'{b}_{k}.png') for k in ('far', 'near', 'eye', 'device', 'whole', 'section', 'plan')] + [os.path.join(K, f'moving_{i:02d}.png')], 960, 540)


main()
