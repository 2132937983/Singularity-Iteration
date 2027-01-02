# SPDX-License-Identifier: Apache-2.0
"""Writes the hangar: block models, texture sheets, Blockbench sources and the layout that the game reads.

python tools/hangar/build.py            writes into the project
python tools/hangar/build.py --out DIR  writes the same tree somewhere else, to look at it first

A texture that was changed by hand since the last run is kept (its hash differs from tools/hangar/written.json);
--force writes it all the same.
"""
import argparse
import hashlib
import json
from pathlib import Path

import floor
import gui
import hall
import table

ROOT = Path(__file__).resolve().parents[2]
ASSETS = 'src/main/resources/assets/mio_icif'
FOLDER = 'block/producer/armory/hall'
# Parts whose model has a place of its own: blocks and parts that existed before the hall.
PLACES = {'pod_low': 'block/producer/block_armor_showcase',
          'pod_high': 'block/producer/block_armor_showcase_upper', 'post': 'block/producer/block_armory_hangar_post', 'post_top': 'block/producer/block_armory_hangar_post_top',
          **{n: f'block/producer/armory/hangar/{n}' for n in ('beam', 'skirt', 'rack', 'rack_light')}}
GONE = {'table', 'table_on', 'arm_upper', 'arm_fore', 'arm_tool', 'key'}        # 0.1.11.488: the Armory is a block of the base now; its old parts keep their place on the sheet
CUTOUT = {'pod_low', 'pod_high'}
FACINGS = ('north', 'east', 'south', 'west')
PLAN = 'src/test/resources/hangar/hall_plan.txt'        # HangarHallTest compares the plan of the game with it


def apply(model, turn=0):
    return {'model': f'mio_icif:{model}', **({'y': turn % 4 * 90} if turn % 4 else {})}


def states():
    """The block states. The number of a part is its place in the plan (HangarHall counts the same way)."""
    plan = hall.layout()
    tiles = [part for kind, part, *_ in plan if kind == 'deck']
    beams = [(part, FACINGS.index(facing), slant) for kind, part, _, _, _, facing, slant in plan if kind == 'frame']
    deck = {'cell=0': apply('block/producer/block_armory_hangar_deck')}
    deck |= {f'cell={i},facing={f}': apply(f'{FOLDER}/floor/{part}', t) for i, part in enumerate(tiles, 1) for t, f in enumerate(FACINGS)}
    post = {f'cell=0,top={v}': apply('block/producer/block_armory_hangar_post' + end) for v, end in (('false', ''), ('true', '_top'))}
    post |= {f'cell={i},facing={f}': apply(f'{FOLDER}/{part}{"_slant" if slant else ""}', turn + t) for i, (part, turn, slant) in enumerate(beams, 1) for t, f in enumerate(FACINGS)}
    pad = {f'facing={f}': apply('block/producer/block_armory_hangar', t) for t, f in enumerate(FACINGS)}
    slanted = '|'.join(str(i) for i, b in enumerate(hall.BAYS, 1) if b[3])
    plain = '|'.join(str(i) for i in range(7) if str(i) not in slanted)
    bay = []
    for t, f in enumerate(FACINGS):
        for numbers, end in ((plain, ''), (slanted, '_slant')):
            for part in ('low', 'middle', 'high'):
                when = {'part': part, 'facing': f, 'number': numbers}
                bay.append({'when': when, 'apply': apply(f'{FOLDER}/bay_{part}{end}', t)})
                if end:
                    bay.append({'when': when, 'apply': apply(f'{FOLDER}/screen_{part}{end}', t)})
            bay.append({'when': {'part': 'high', 'facing': f, 'number': numbers, 'lit': 'true'}, 'apply': apply(f'{FOLDER}/crown_light{end}', t)})
        for n in range(1, 7):
            bay.append({'when': {'part': 'high', 'facing': f, 'number': str(n)}, 'apply': apply(f'{FOLDER}/number_{n}{"_slant" if str(n) in slanted else ""}', t)})
    return {'': {'variants': pad}, '_deck': {'variants': deck}, '_post': {'variants': post}, '_bay': {'multipart': bay}}


def stacked(sheet, texture, cells, size, display, extra=None):
    """Several cells on top of each other in one model of a smaller size, for the hand and the slot. cells: name, floor (in cells)."""
    parts = {p.name: p for p in sheet.parts}
    out = {**sheet.model(parts[cells[0][0]], texture, extra=extra), 'elements': []}

    def small(v, floor):
        return [round(8 + (v[0] - 8) * size, 4), round((v[1] + 16 * floor) * size, 4), round(8 + (v[2] - 8) * size, 4)]
    for name, floor in cells:
        for e in sheet.model(parts[name], texture)['elements']:
            e['from'], e['to'] = small(e['from'], floor), small(e['to'], floor)
            if 'rotation' in e:
                e['rotation']['origin'] = small(e['rotation']['origin'], floor)
            out['elements'].append(e)
    out['display'] = display
    return out


def show(gui, scale):
    """The usual poses of a block, for a model that fills its cell from the floor to the ceiling."""
    return {'gui': {'rotation': [24, 215, 0], 'translation': [0, 0, 0], 'scale': [gui] * 3},
            'ground': {'translation': [0, 3, 0], 'scale': [round(scale * 0.8, 3)] * 3}, 'fixed': {'scale': [round(scale * 1.6, 3)] * 3},
            'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [scale] * 3},
            'firstperson_righthand': {'rotation': [0, 215, 0], 'translation': [0, 1, 0], 'scale': [scale] * 3},
            'firstperson_lefthand': {'rotation': [0, 145, 0], 'translation': [0, 1, 0], 'scale': [scale] * 3}}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--out', type=Path, default=ROOT)
    ap.add_argument('--force', action='store_true')
    args = ap.parse_args()
    out, ledger = args.out, args.out / 'tools/hangar/written.json'
    known = json.loads(ledger.read_text()) if ledger.exists() else {}

    def write(path, data):
        p = out / path
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_bytes(data)

    def picture(path, image):
        import io
        raw = io.BytesIO()
        image.save(raw, 'PNG')
        p = out / path
        if p.exists() and not args.force and path in known and hashlib.md5(p.read_bytes()).hexdigest() != known[path]:
            print('kept, changed by hand:', path)
            return
        write(path, raw.getvalue())
        known[path] = hashlib.md5(raw.getvalue()).hexdigest()

    def text(path, value):
        write(path, (json.dumps(value, ensure_ascii=False, separators=(',', ':')) + '\n').encode())

    sheets = [s.pack() for s in (hall.frame(), hall.bay(), table.armory(), table.compact())]
    slanted = {part for _, part, *_, slant in hall.layout() if slant} | {'crown_light'} | {f'number_{n}' for n in range(1, 7)}
    only = {'screen_low', 'screen_middle', 'screen_high'}     # these exist beside slanted bays only
    for s in sheets:
        picture(f'{ASSETS}/textures/block/armory/hall/{s.name}.png', s.image)
        texture = f'mio_icif:block/armory/hall/{s.name}'
        for part in s.parts:
            if part.name in GONE:
                continue
            if part.name not in only:
                text(f'{ASSETS}/models/{PLACES.get(part.name, FOLDER + "/" + part.name)}.json',
                     s.model(part, texture, extra={'render_type': 'minecraft:cutout'} if part.name in CUTOUT else None))
            if part.name in slanted | only:
                text(f'{ASSETS}/models/{FOLDER}/{part.name}_slant.json', s.model(part, texture, turn=-45))
            text(f'tools/models/hangar_hall/{part.name}.bbmodel', s.blockbench(part))
        print(s.name, f'{len(s.parts)} parts', f'{s.fill:.0%} of the sheet', {p.name: sum(len(b.uv) for b in p.boxes) for p in s.parts})
    picture(f'{ASSETS}/textures/block/armory/hall/hangar_floor.png', floor.picture())
    picture(f'{ASSETS}/textures/block/armory/hall/iris.png', table.iris())
    picture(f'{ASSETS}/textures/gui/armory/window.png', gui.picture())
    for name, model in floor.models('mio_icif:block/armory/hall/hangar_floor').items():
        text(f'{ASSETS}/models/{FOLDER}/floor/{name}.json', model)
    for name, path in (('pad', 'block_armory_hangar'), ('deck', 'block_armory_hangar_deck')):
        text(f'{ASSETS}/models/block/producer/{path}.json', {'parent': f'mio_icif:{FOLDER}/floor/{name}'})
    sheet = 'mio_icif:block/armory/hall/'
    text(f'{ASSETS}/models/item/producer/block_armory_hangar_bay.json',
         stacked(sheets[1], sheet + 'hangar_bay', [('bay_low', 0), ('bay_middle', 1), ('bay_high', 2), ('crown_light', 2)], 1 / 3, show(0.95, 0.5)))
    text(f'{ASSETS}/models/item/producer/block_armor_showcase.json',
         stacked(sheets[2], sheet + 'armory', [('pod_low', 0), ('pod_high', 1)], 1 / 2, show(0.8, 0.45), {'render_type': 'minecraft:cutout'}))
    text(f'{ASSETS}/models/block/producer/block_armory_gone.json', {'textures': {'particle': sheet + 'armory'}, 'elements': []})
    for name, state in states().items():
        write(f'{ASSETS}/blockstates/producer/block_armory_hangar{name}.json', (json.dumps(state, indent=2) + '\n').encode())
    write(PLAN, '\n'.join(' '.join(str(v) for v in cell) for cell in hall.layout()).encode() + b'\n')
    ledger.parent.mkdir(parents=True, exist_ok=True)
    ledger.write_text(json.dumps(known, indent=1, sort_keys=True) + '\n')


if __name__ == '__main__':
    main()
