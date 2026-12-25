# SPDX-License-Identifier: Apache-2.0
"""Follows the Armory and hangar block states and item models to every model and texture they need, without the game.

python tools/hangar/files.py
"""
import itertools
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
TREES = [ROOT / 'src/main/resources/assets/mio_icif', ROOT / 'src/generated/resources/assets/mio_icif']
TURN = ['north', 'east', 'south', 'west']
YES = ['false', 'true']
# every property of the blocks, as the game registers them
BLOCKS = {'block_armory': {'facing': TURN, 'half': ['upper', 'lower'], 'lit': YES},
          'block_armor_showcase': {'facing': TURN, 'half': ['upper', 'lower'], 'powered': YES},
          'block_armory_hangar': {'facing': TURN, 'lit': YES},
          'block_armory_hangar_deck': {'cell': [str(i) for i in range(39)], 'facing': TURN},
          'block_armory_hangar_post': {'cell': [str(i) for i in range(45)], 'facing': TURN, 'top': YES},
          'block_armory_hangar_bay': {'facing': TURN, 'part': ['low', 'middle', 'high'], 'number': [str(i) for i in range(7)], 'lit': YES, 'held': YES}}
PARTS = ['armory/arm_upper', 'armory/arm_fore', 'armory/arm_tool', 'armory/key', 'armory/hangar/beam', 'armory/hangar/skirt', 'armory/hangar/rack', 'armory/hangar/rack_light',
         'armory/hall/phase_head', 'armory/hall/phase_glow']      # drawn by the renderers


def find(path):
    found = [t / path for t in TREES if (t / path).exists()]
    if len(found) != 1:
        raise SystemExit(f'{path}: {len(found)} files')
    return found[0]


def main():
    models, wrong = {f'block/producer/{p}' for p in PARTS}, []
    for name, properties in BLOCKS.items():
        state = json.loads(find(f'blockstates/producer/{name}.json').read_text(encoding='utf-8'))
        models.add(f'item/producer/{name}')
        for values in itertools.product(*properties.values()):
            now = dict(zip(properties, values))
            if 'variants' in state:
                fits = [v for k, v in state['variants'].items() if all(now[p.split('=')[0]] == p.split('=')[1] for p in k.split(',') if p)]
                if len(fits) != 1:
                    wrong.append(f'{name} {now}: {len(fits)} variants')
            else:
                fits = [c['apply'] for c in state['multipart'] if all(now[p] in v.split('|') for p, v in c.get('when', {}).items())]
                if not fits:
                    wrong.append(f'{name} {now}: nothing to draw')
            models |= {f['model'].split(':')[1] for f in fits}
    todo, faces = list(models), 0
    while todo:
        name = todo.pop()
        m = json.loads(find(f'models/{name}.json').read_text(encoding='utf-8'))
        if m.get('parent', '').startswith('mio_icif:') and m['parent'].split(':')[1] not in models:
            models.add(m['parent'].split(':')[1])
            todo.append(m['parent'].split(':')[1])
        for t in m.get('textures', {}).values():
            if not t.startswith('#'):
                find(f'textures/{t.split(":")[1]}.png')
        for e in m.get('elements', ()):
            for v in (*e['from'], *e['to']):
                if not -16 <= v <= 32:
                    wrong.append(f'{name}: {e.get("name")} reaches {v}')
            r = e.get('rotation')
            if r and r['angle'] not in (-45, -22.5, 0, 22.5, 45):
                wrong.append(f'{name}: {e.get("name")} turned by {r["angle"]}')
            for f in e['faces'].values():
                faces += 1
                if f['texture'][1:] not in m.get('textures', {}):
                    wrong.append(f'{name}: no texture {f["texture"]}')
                if not all(0 <= c <= 16 for c in f['uv']):
                    wrong.append(f'{name}: uv {f["uv"]}')
    print('\n'.join(wrong) or f'clean: {len(models)} models, {faces} faces')
    raise SystemExit(bool(wrong))


if __name__ == '__main__':
    main()
