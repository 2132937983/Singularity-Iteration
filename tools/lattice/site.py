#!/usr/bin/env python3
"""PROJECT BASTION II: the folder for a browser (build/lattice/site): the same scripts, the models in one json, the sheet. No picture of the game is in it."""
import base64, json, os, shutil
R = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..'); W, B, O = (os.path.join(R, p) for p in ('tools/lattice/web', 'build/lattice/web', 'build/lattice/site'))
shutil.rmtree(O, ignore_errors=True); os.makedirs(O)
for f in sorted(os.listdir(W)):
    if f.endswith(('.js', '.html')) and f not in ('studio.js', 'studio.html'): shutil.copy(os.path.join(W, f), O)
shutil.copy(os.path.join(B, 'atlas.png'), O)
j = json.load(open(os.path.join(B, 'pack.json'))); j['data'] = base64.b64encode(open(os.path.join(B, 'pack.bin'), 'rb').read()).decode(); json.dump(j, open(os.path.join(O, 'pack.json'), 'w'))
print(len(os.listdir(O)), 'files', sum(os.path.getsize(os.path.join(O, f)) for f in os.listdir(O)) // 1024, 'KiB')
