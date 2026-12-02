#!/usr/bin/env python3
"""0.1.11.269: generates the connected textures of the blocks that link up.

For each family it writes, from the existing art:
  * <texture>_ctm.png: the strip texture with each face's 2 pixel frame taken away (grid faces tile their middle outwards,
    the battery boxes fill the rim with the face's own background colour); faces that keep their look are copied as they are;
  * <texture>_frame.png: the frame's top strip (2 pixels, the rest clear), turned by the models for the other edges;
  * models/block/<model>_ctm.json: the model on the frameless texture;
  * models/block/ctm/<family>/<face>_<edge>.json: one frame strip a face edge, a hair outside the face;
  * the blockstate as multipart: the frameless model as before, and a frame strip on every edge whose neighbour is not
    linked (the block's north/east/south/west/up/down properties, see ConnectedFaces).
The basic solar panel gets the strips on its tilted panel only; the hybrid and photon lines get a steel bar on each linked
side instead. Run from the project root: python3 tools/connected_textures.py
"""
import json
import os
from collections import Counter
from PIL import Image

ROOT = 'src/main/resources/assets/mio_icif'
TEX = ROOT + '/textures/block/'
MOD = ROOT + '/models/block/'
BS = ROOT + '/blockstates/'
F = 2
DIRS = ['north', 'east', 'south', 'west', 'up', 'down']
# where each world direction lies on a face's texture: top, right, bottom, left (vanilla face UVs)
EDGES = {
    'up': ['north', 'east', 'south', 'west'],
    'down': ['south', 'east', 'north', 'west'],
    'north': ['up', 'west', 'down', 'east'],
    'south': ['up', 'east', 'down', 'west'],
    'west': ['up', 'south', 'down', 'north'],
    'east': ['up', 'north', 'down', 'south'],
}
PLANE = {
    'up': ([0, 16.01, 0], [16, 16.01, 16]), 'down': ([0, -0.01, 0], [16, -0.01, 16]),
    'north': ([0, 0, -0.01], [16, 16, -0.01]), 'south': ([0, 0, 16.01], [16, 16, 16.01]),
    'west': ([-0.01, 0, 0], [-0.01, 16, 16]), 'east': ([16.01, 0, 0], [16.01, 16, 16]),
}
Y_TURN = {'north': 0, 'east': 90, 'south': 180, 'west': 270}


def load(path):
    with open(path, encoding='utf-8') as f:
        return json.load(f)


def save(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8') as f:
        json.dump(data, f, indent=2, ensure_ascii=False)
        f.write('\n')


def background(faces):
    """The block's plain colour: the most common middle colour of its most uniform face (the plain back of a battery box)."""
    best = None
    for face in faces:
        src = face.load()
        colour, count = Counter(src[x, y] for y in range(F, 16 - F) for x in range(F, 16 - F)).most_common(1)[0]
        if best is None or count > best[1]:
            best = (colour, count)
    return best[0]


def frameless(face, mode, bg=None):
    """A 16 x 16 face without its frame: grid faces tile their middle outwards, the others fill the rim with {bg}."""
    out = face.copy()
    px, src = out.load(), face.load()
    if mode == 'tile':
        span = 16 - 2 * F
        m = lambda v: v + span if v < F else v - span if v >= 16 - F else v
        for y in range(16):
            for x in range(16):
                px[x, y] = src[m(x), m(y)]
    else:
        for y in range(16):
            for x in range(16):
                if x < F or y < F or x >= 16 - F or y >= 16 - F:
                    px[x, y] = bg
    return out


def region(uv, width):
    """The 16 pixel face a model face's uv points at in a strip {width} wide."""
    return int(round(uv[0] / 16 * width / 16)) * 16


def texture_of(model):
    for k, v in model.get('textures', {}).items():
        if k != 'particle':
            return k, v
    raise ValueError('no texture')


def tex_path(ref):
    return TEX + ref.split(':', 1)[1].replace('block/', '', 1) + '.png'


def ctm_texture(ref, models, mode, keep_faces, frame_from='east'):
    """Writes <ref>_ctm.png and <ref>_frame.png; returns their references."""
    img = Image.open(tex_path(ref)).convert('RGBA')
    width = img.size[0]
    keep, used = set(), {}
    for m in models:
        for e in m['elements']:
            for face, info in e['faces'].items():
                r = region(info['uv'], width)
                used.setdefault(face, r)
                if face in keep_faces:
                    keep.add(r)
    out = img.copy()
    faces = [r for r in sorted(set(used.values())) if r not in keep]
    bg = background([img.crop((r, 0, r + 16, 16)) for r in faces]) if mode == 'fill' else None
    for r in faces:
        out.paste(frameless(img.crop((r, 0, r + 16, 16)), mode, bg), (r, 0))
    out.save(tex_path(ref + '_ctm'))
    source = used['up'] if frame_from == 'up' else used.get('east', used.get('up'))
    face = img.crop((source, 0, source + 16, 16))
    frame = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    frame.paste(face.crop((0, 0, 16, F)), (0, 0))
    frame.save(tex_path(ref + '_frame'))
    return ref + '_ctm', ref + '_frame'


def ctm_model(name, ref_ctm):
    m = load(MOD + name + '.json')
    key, _ = texture_of(m)
    m['textures'][key] = ref_ctm
    save(MOD + name + '_ctm.json', m)
    return 'mio_icif:block/' + name + '_ctm'


def frame_models(family, frame_ref, faces):
    out = {}
    for face in faces:
        for i, edge in enumerate(EDGES[face]):
            f, t = PLANE[face]
            name = 'ctm/%s/%s_%s' % (family, face, edge)
            save(MOD + name + '.json', {
                'parent': 'block/block', 'render_type': 'minecraft:cutout',
                'textures': {'frame': frame_ref, 'particle': frame_ref},
                'elements': [{'from': f, 'to': t, 'shade': True,
                              'faces': {face: {'uv': [0, 0, 16, 16], 'texture': '#frame', 'rotation': i * 90, 'cullface': face}}}]})
            out[(face, edge)] = 'mio_icif:block/' + name
    return out


def when_of(key):
    return dict(kv.split('=') for kv in key.split(',')) if key else {}


def base_parts(state, swap):
    parts = []
    for key, v in state['variants'].items():
        apply = dict(v if isinstance(v, dict) else v[0])
        apply['model'] = swap.get(apply['model'], apply['model'])
        parts.append({'when': when_of(key), 'apply': apply} if key else {'apply': apply})
    return parts


def cube_family(family, blockstate, model_names, mode, faces, keep_faces=()):
    state = load(BS + blockstate + '.json')
    if 'multipart' in state:
        raise SystemExit(blockstate + ' is multipart already; restore it from git first')
    models = [load(MOD + n + '.json') for n in model_names]
    _, ref = texture_of(models[0])
    ref_ctm, ref_frame = ctm_texture(ref, models, mode, keep_faces)
    swap = {'mio_icif:block/' + n: ctm_model(n, ref_ctm) for n in model_names}
    strips = frame_models(family, ref_frame, faces)
    parts = base_parts(state, swap)
    for (face, edge), model in strips.items():
        parts.append({'when': {edge: 'false'}, 'apply': {'model': model}})
    save(BS + blockstate + '.json', {'multipart': parts})


def basic_solar():
    name = 'generator/block_solar_generator'
    m = load(MOD + name + '.json')
    _, ref = texture_of(m)
    panel = m['elements'][1]
    # only the panel's top changes; its edges and underside keep their texture
    ref_ctm, ref_frame = ctm_texture(ref, [{'elements': [panel]}], 'tile', ('north', 'east', 'south', 'west', 'down'), frame_from='up')
    swap = {'mio_icif:block/' + name: ctm_model(name, ref_ctm)}
    f, t = panel['from'], panel['to']
    top = t[1] + 0.01
    strips = {}
    for i, edge in enumerate(['north', 'east', 'south', 'west']):
        n = 'ctm/solar_generator/panel_%s' % edge
        save(MOD + n + '.json', {
            'parent': 'block/block', 'render_type': 'minecraft:cutout',
            'textures': {'frame': ref_frame, 'particle': ref_frame},
            'elements': [{'from': [f[0], top, f[2]], 'to': [t[0], top, t[2]], 'rotation': panel['rotation'],
                          'faces': {'up': {'uv': [0, 0, 16, 16], 'texture': '#frame', 'rotation': i * 90}}}]})
        strips[edge] = 'mio_icif:block/' + n
    state = load(BS + name + '.json')
    if 'multipart' in state:
        raise SystemExit(name + ' is multipart already')
    parts = base_parts(state, swap)
    order = ['north', 'east', 'south', 'west']
    for facing, y in Y_TURN.items():
        for local in order:
            world = order[(order.index(local) + y // 90) % 4]
            parts.append({'when': {'facing': facing, world: 'false'}, 'apply': {'model': strips[local], 'y': y}})
    save(BS + name + '.json', {'multipart': parts})


def rails(blockstates):
    """A steel bar on the base, toward each linked side, meeting the neighbour's bar at the seam."""
    n = 'ctm/solar_rail'
    bar = lambda z: {'from': [12, 12, z], 'to': [16, 13.5, z + 2],
                     'faces': {d: {'uv': [0, 0, 16, 16], 'texture': '#steel'} for d in ['north', 'south', 'up', 'down', 'west']}}
    save(MOD + n + '.json', {'parent': 'block/block', 'textures': {'steel': 'mio_icif:block/producer/block_machine',
                                                                    'particle': 'mio_icif:block/producer/block_machine'},
                             'elements': [bar(3), bar(11)]})
    for b in blockstates:
        state = load(BS + b + '.json')
        if 'multipart' in state:
            raise SystemExit(b + ' is multipart already')
        parts = base_parts(state, {})
        for side, y in {'east': 0, 'south': 90, 'west': 180, 'north': 270}.items():
            parts.append({'when': {side: 'true'}, 'apply': {'model': 'mio_icif:block/' + n, 'y': y}})
        save(BS + b + '.json', {'multipart': parts})


def main():
    cube_family('solar_distiller', 'producer/block_solar_distiller',
                ['producer/block_solar_distiller', 'producer/block_solar_distiller_on'], 'tile',
                ['up', 'north', 'south', 'west', 'east'], keep_faces=('down',))
    for tier in ['bat_box', 'cesu', 'mfe', 'mfsu', 'lesu', 'eesu']:
        cube_family(tier, 'wiring/block_' + tier, ['wiring/block_' + tier], 'fill', DIRS)
        charger = 'block_batbox_charger' if tier == 'bat_box' else 'block_%s_charger' % tier
        models = ['wiring/' + charger] + (['wiring/' + charger + '_on'] if os.path.exists(MOD + 'wiring/' + charger + '_on.json') else [])
        cube_family(tier + '_charger', 'wiring/' + charger, models, 'fill', [d for d in DIRS if d != 'up'], keep_faces=('up',))
    basic_solar()
    rails(['generator/block_advanced_solar_panel', 'generator/block_hybrid_solar_panel', 'generator/block_ultimate_hybrid_solar_panel',
           'generator/block_mets_advanced_solar_generator', 'generator/block_photon_resonance_solar_generator',
           'generator/block_ultimate_photon_resonance_solar_generator'])


if __name__ == '__main__':
    main()
