#!/usr/bin/env python3
"""0.1.11.463: the armour of the mod for the page of the lab: build/advent/data/suits.js (meshes cut into components, textures, light masks). Not committed."""
import base64
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
A = os.path.join(os.path.dirname(os.path.dirname(HERE)), 'src/main/resources/assets/mio_icif')
SUITS = {'nano': 'nano', 'quantum': 'quantum', 'apex': 'quantum_apex'}


def png(path):
    return 'data:image/png;base64,' + base64.b64encode(open(path, 'rb').read()).decode()


def main():
    out = {}
    for suit, base in SUITS.items():
        skin = 'quantum' if suit != 'nano' else 'nano'
        pieces = {}
        for piece in ('helmet', 'chestplate', 'leggings', 'boots'):
            mesh = json.load(open(f'{A}/armor_models/{base}_{piece}.json'))
            plan = json.load(open(f'{A}/armor_models/assembly/{base}_{piece}.json'))
            comps = []
            for c in plan['components']:
                f = c['faces']
                quads = [mesh['parts'][c['part']][i] for a in range(0, len(f), 2) for i in range(f[a], f[a + 1] + 1)]
                comps.append({**{k: v for k, v in c.items() if k != 'faces'}, 'v': [round(x, 5) for q in quads for x in q['v']], 'n': [x for q in quads for x in q['n']]})
            pieces[piece] = comps
        tex = f'{A}/textures/models/armor/{skin}_chestplate'
        out[suit] = {'pieces': pieces, 'skin': png(tex + '.png'), 'glow': png(tex + '_glow.png')}
    to = os.path.join(HERE, '../../build/advent/data')
    os.makedirs(to, exist_ok=True)
    text = 'const SUITS=' + json.dumps(out, separators=(',', ':')) + ';'
    open(os.path.join(to, 'suits.js'), 'w').write(text)
    print(len(text) // 1024, 'KB')


main()
