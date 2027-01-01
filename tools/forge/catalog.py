"""The picture book of the works, from the files the game loads and its own motion classes. Not a view of the game.

usage: catalog.py <folder> [sheets] [goods] [works] [line] [compare --base <folder of an older tree>]     without a name: all but compare
"""
import json
import os
import subprocess
import sys
from concurrent.futures import ProcessPoolExecutor

import numpy as np
from PIL import Image, ImageDraw, ImageFont

import assets as A
import raster as R
import sheet
import show as S

FONT = '/System/Library/Fonts/Hiragino Sans GB.ttc'
BACK = (112, 128, 146)
GROUPS = {'processing': ('first', 'process'), 'power': ('power',), 'storage': ('storage',), 'logistics': ('logistics',), 'quantum': ('quantum',), 'turrets': ('turrets',), 'plants': ('plants',)}
TITLES = {'processing': '加工、冶炼和火力发电', 'power': '发电、供热和动能', 'storage': '储能和变压', 'logistics': '物流、田间和工作台', 'quantum': '物质、空间和先进设备', 'turrets': '炮台', 'plants': '大型设备的部件'}
MOVING = '''producer/block_powder_elc producer/block_compressor_elc producer/block_furnace_elc generator/block_thermal_generator producer/block_powder_advanced_elc producer/block_extractor_elc
producer/block_recycler_elc producer/block_metal_former producer/block_washer_elc producer/block_centrifuge_elc producer/block_block_cutter producer/block_pump_elc
producer/block_induction_elc producer/block_blast_furnace_elc producer/block_electrolyzer_elc producer/block_steam_generator generator/block_diesel_generator generator/block_stirling_generator
generator/block_steam_turbine generator/block_nuclear_reactor_generator producer/block_matter_elc producer/block_neutron_polymerizer producer/block_terra_elc wiring/block_mfsu'''.split()
SIX = '''producer/block_powder_elc producer/block_compressor_elc producer/block_furnace_elc generator/block_thermal_generator wiring/block_mfsu producer/block_powder_advanced_elc producer/block_molecular_transformer'''.split()


def names():
    with open(os.path.join(A.ROOT, 'src/main/resources/assets/mio_icif/lang/zh_cn.json'), encoding='utf-8-sig') as f: return json.load(f)


def font(n): return ImageFont.truetype(FONT, n)


def title(b, lang): return lang.get('block.mio_icif.' + b.replace('/', '.'), b)


def ids(modules):
    import importlib
    import kit
    out = []
    for m in modules:
        before = set(kit.Device.all)
        importlib.import_module('designs.' + m)
        out += [n for n, d in kit.Device.all.items() if n not in before and not d.of]
    return out


def pair(job):
    """One machine at rest and at work."""
    b, size, name, old, mode = job
    off, on = ({**w, **mode} if w else w for w in sheet.off_on(b))
    im = Image.new('RGB', (size * 2, size + 24), BACK)
    for i, (want, view) in enumerate(((off, S.LEFT), (on or off, S.RIGHT))):
        x = S.image(b, want, view, size, None if old or not i else S.frame_of(b, want), tick=7 * i)
        im.paste(x, (i * size, 0), x)
    ImageDraw.Draw(im).text((size, size + 8), name, fill='white', font=font(15), anchor='mm')
    return im


MODES = {'rolling': '（辊压）', 'cutting': '（切割）', 'extruding': '（挤压）'}


def looks(b):
    """A machine with a look for each of its modes has a card for each."""
    with open(A.blockstates()[b], encoding='utf-8-sig') as f: found = {q[5:] for k in json.load(f).get('variants', {}) for q in k.split(',') if q.startswith('mode=')}
    return [(name, {'mode': m}) for m, name in MODES.items() if m in found] or [('', {})]


def sheets(folder, pool):
    lang = names()
    groups = subprocess.run([sys.executable, '-B', __file__, '--ids'], capture_output=True, text=True, check=True).stdout
    for key, bs in json.loads(groups).items():
        cards = list(pool.map(pair, [(b, 170, title(b, lang) + more, False, mode) for b in bs for more, mode in looks(b)]))
        g = S.grid(cards, 5)
        im = Image.new('RGB', (g.width, g.height + 44), BACK)
        im.paste(g, (0, 44))
        ImageDraw.Draw(im).text((14, 12), f'{TITLES[key]}：{len(bs)} 台，左静止、右运行（离线渲染）', fill='white', font=font(20))
        im.quantize(160, dither=0).save(os.path.join(folder, f'devices_{key}.png'), optimize=True)
        print(key, len(bs))


def _item(name, form, **k): return A.look('minecraft:' + name, form, **k)


def goods_rows():
    """What the picture of the goods shows: a machine and three things each, half way or at three moments."""
    raw, bar, sheet_, cube = (lambda m: _item(f'item/raw_{m}', 'lump')), (lambda m: _item(f'item/{m}_ingot', 'bar')), (lambda m: _item(f'item/{m}_ingot', 'sheet')), (lambda b: _item('block/' + b, 'cube'))
    water, lava = A.look('minecraft:block/water_still', 'cube', tint='3f76e4'), A.look('minecraft:block/lava_still', 'cube', shine=1)
    pair_ = lambda a, b: {'piece': a, 'product': b}
    one = lambda a: {'piece': a}
    wood, stone = cube('oak_planks'), cube('cobblestone')
    return [
        ('producer/block_furnace_elc', [('粗铁', pair_(raw('iron'), bar('iron'))), ('沙子', pair_(_item('block/sand', 'heap'), cube('glass'))), ('生牛肉', pair_(_item('item/beef', 'slab', food=True), _item('item/cooked_beef', 'slab', food=True)))], (.02, .5, .97)),
        ('producer/block_compressor_elc', [('雪球', pair_(_item('item/snowball', 'lump'), cube('ice'))), ('荧石粉', pair_(_item('item/glowstone_dust', 'heap'), cube('glowstone'))), ('金锭', pair_(bar('gold'), sheet_('gold')))], (.1, .5, .9)),
        ('producer/block_blast_furnace', [('铁锭', one(bar('iron'))), ('粗铜', one(raw('copper'))), ('粗金', one(raw('gold')))], (.02, .5, .9)),
        ('producer/block_replicator_elc', [('钻石', pair_(_item('item/diamond', 'lump'), _item('item/diamond', 'lump'))), ('铁块', pair_(cube('iron_block'), cube('iron_block'))), ('金锭', pair_(bar('gold'), bar('gold')))], (.1, .5, .95)),
        ('producer/block_powder_advanced_elc', [('粗铁', one(raw('iron'))), ('青金石', one(_item('item/lapis_lazuli', 'lump'))), ('红石', one(_item('item/redstone', 'heap')))], None),
        ('producer/block_metal_former', [('铁锭', one(bar('iron'))), ('铜锭', one(bar('copper'))), ('金锭', one(bar('gold')))], None),
        ('generator/block_thermal_generator', [('煤炭', one(_item('item/coal', 'lump'))), ('原木', one(_item('block/oak_log', 'log'))), ('木板', one(cube('oak_planks')))], None),
        ('producer/block_pump_elc', [('水', {'fluid': water}), ('岩浆', {'fluid': lava}), ('没有流体', {})], None),
        ('producer/block_batch_crafter', [('活塞', {'cells': [wood] * 3 + [stone, bar('iron'), stone, stone, _item('item/redstone', 'heap'), stone]}), ('箱子', {'cells': [wood] * 4 + [None] + [wood] * 4}), ('没有在做', {'cells': []})], None),
        ('producer/block_item_buffer_elc', [('存四种以上', {'cells': [raw('iron'), _item('block/oak_log', 'log'), bar('gold'), _item('item/redstone', 'heap')]}), ('存两种', {'cells': [_item('item/diamond', 'lump'), bar('copper')]}), ('空', {'cells': []})], None),
        ('producer/block_item_distributor_elc', [('苹果', one(_item('item/apple', 'lump'))), ('原木', one(_item('block/oak_log', 'log'))), ('空', {})], None),
        ('producer/block_canner_elc', [('熟牛肉', one(_item('item/cooked_beef', 'slab', food=True))), ('面包', one(_item('item/bread', 'slab', food=True))), ('胡萝卜', one(_item('item/carrot', 'slab', food=True)))], None),
        ('producer/block_fluid_distributor_elc', [('水', {'fluid': water}), ('岩浆', {'fluid': lava}), ('没有流体', {})], None)]


def goods_card(job):
    b, name, state, done, size = job
    off, on = sheet.off_on(b)
    im = Image.new('RGB', (size, size + 24), BACK)
    x = S.image(b, on or off, S.RIGHT, size, S.frame_of(b, on or off, t=5.9, done=.35 if done is None else done, **{'piece': None, 'product': None, **state}), tick=7)
    im.paste(x, (0, 0), x)
    ImageDraw.Draw(im).text((size // 2, size + 8), name, fill='white', font=font(14), anchor='mm')
    return im


def goods(folder, pool):
    """The same machines with different things in them."""
    jobs, z = [], 150
    for b, things, moments in goods_rows():
        for n, st in things:
            jobs += [(b, f'{n} {round(m * 100)} %', st, m, z) for m in moments] if moments else [(b, n, st, None, z)]
    cards = list(pool.map(goods_card, jobs))
    lang, rows, i = names(), [], 0
    for b, things, moments in goods_rows():
        n = len(things) * (len(moments) if moments else 1)
        rows.append((title(b, lang), cards[i:i + n])); i += n
    long, short = [r for r in rows if len(r[1]) == 9], [r for r in rows if len(r[1]) == 3]
    im = Image.new('RGB', (z * 9 + 20, 44 + (z + 54) * (len(long) + (len(short) + 2) // 3)), BACK)
    d = ImageDraw.Draw(im)
    d.text((14, 12), '同一台机器，窗口里的料随实际物品变化（离线渲染）', fill='white', font=font(20))
    y = 44
    for group, per in ((long, 1), (short, 3)):
        for k, (t, cs) in enumerate(group):
            x0 = 10 + k % per * z * 3
            d.text((x0 + 4, y + 4), t, fill='white', font=font(16))
            for c, card in enumerate(cs): im.paste(card, (x0 + c * z, y + 26))
            if k % per == per - 1 or k == len(group) - 1: y += z + 54
    im.crop((0, 0, im.width, y)).quantize(220, dither=0).save(os.path.join(folder, 'goods.png'), optimize=True)
    print('goods.png', len(cards))


FRAMES, SECONDS = 24, 2.4


def film(b):
    off, on = sheet.off_on(b)
    out = []
    for i in range(FRAMES):
        t = 2 + i * SECONDS / FRAMES
        im = Image.new('RGB', (150, 150), BACK)
        x = S.image(b, on or off, S.RIGHT, 150, S.frame_of(b, on or off, t=t), tick=int(t * 20))
        im.paste(x, (0, 0), x)
        out.append(im)
    return out


def works(folder, pool):
    al = list(pool.map(film, MOVING))
    full = [S.grid([a[i] for a in al], 6).convert('RGB') for i in range(FRAMES)]
    # one palette for all pictures: half for the colours seen most (the silver), half for all there are (a small red cell stays red)
    every = np.stack([np.asarray(f) for f in full[::6]]).reshape(1, -1, 3)
    seen = np.unique(np.concatenate([np.unique(np.asarray(f).reshape(-1, 3) >> 2, axis=0) for f in full]), axis=0).astype(np.uint8)[None] << 2
    pal = Image.new('P', (1, 1))
    pal.putpalette(sum((Image.fromarray(x).quantize(127, method=Image.Quantize.MEDIANCUT).getpalette()[:381] for x in (every, seen)), []))
    fr = [f.quantize(palette=pal, dither=Image.Dither.NONE) for f in full]
    fr[0].save(os.path.join(folder, 'works.gif'), save_all=True, append_images=fr[1:], duration=int(1000 * SECONDS / FRAMES), loop=0, optimize=True)
    print('works.gif', len(al))


#: rows from the front to the back; each step stands one block higher
LINE = ['generator/block_thermal_generator producer/block_powder_elc producer/block_washer_elc producer/block_centrifuge_elc producer/block_furnace_elc producer/block_metal_former producer/block_compressor_elc producer/block_extractor_elc producer/block_recycler_elc producer/block_item_buffer_elc',
        'generator/block_diesel_generator producer/block_steam_generator generator/block_steam_turbine generator/block_stirling_generator producer/block_blast_furnace producer/block_blast_furnace_elc producer/block_induction_elc producer/block_powder_advanced_elc producer/block_compressor_advanced_elc producer/block_electrolyzer_elc',
        'wiring/transformer_mv_hv M M M wiring/transformer_hv_ev producer/block_matter_elc producer/block_replicator_elc producer/block_neutron_polymerizer producer/block_molecular_transformer producer/block_scanner_elc',
        'wiring/transformer_ev_sc M M M H H H H H H']


def line(folder, _pool=None):
    blocks = {}

    def put(at, b, want, run=True):
        if b.startswith('minecraft:'): blocks[at] = ((lambda want, b=b: R.model_quads(b)), None)
        else: blocks[at] = ((lambda want, b=b, run=run: R.block_quads(b, want, lambda ref: S.at_tick(ref, 7), S.frame_of(b, want) if run else None)), want)
    bank = {(x, y) for x in (1, 2, 3) for y in (2, 3)}
    for z, row in enumerate(LINE):
        for i, b in enumerate(row.split()):
            x = -i       # seen from the north, the first stands on the left
            if b == 'M':
                want = {'facing': 'north', **{d: str((i + dx, z + dy) in bank).lower() for d, dx, dy in (('east', -1, 0), ('west', 1, 0), ('up', 0, 1), ('down', 0, -1))}, 'north': 'false', 'south': 'false'}
                put((x, z, z), 'wiring/block_mfsu', want)
            elif b == 'H': put((x, z, z), 'producer/block_machine_hull_advanced', {}, False)
            else:
                off, on = sheet.off_on(b)
                put((x, z, z), b, on or off)
            for y in range(z): put((x, y, z), 'producer/block_machine_hull_basic', {}, False)
    for x in range(-11, 3):
        for z in range(-3, 5): put((x, -1, z), 'minecraft:block/smooth_stone' if (x + z) % 2 else 'minecraft:block/polished_andesite', None)
    v = R.View(1500, 960, 22, 22, 112, (-4.3, 1.75, 1.0), bg=(.55, .62, .70, 1))
    v.draw(R.scene(blocks))
    Image.fromarray(v.out()).convert('RGB').save(os.path.join(folder, 'line.png'), optimize=True)
    print('line.png', len(blocks))


def compare(folder, pool):
    """Strips of the representative machines: an older tree above, this one below."""
    base = sys.argv[sys.argv.index('--base') + 1]
    lang = names()
    new = list(pool.map(pair, [(b, 200, title(b, lang), False, {}) for b in SIX]))
    old = subprocess.run([sys.executable, '-B', __file__, '--old', os.path.join(folder, '.old.png')], env={**os.environ, 'FORGE_BASE': base}, check=True)
    was = Image.open(os.path.join(folder, '.old.png'))
    os.remove(os.path.join(folder, '.old.png'))
    w = new[0].width
    im = Image.new('RGB', (w * 2 + 60, 44 + new[0].height * len(SIX)), BACK)
    d = ImageDraw.Draw(im)
    d.text((14, 12), '旧（0.1.11.455）', fill='white', font=font(20)); d.text((w + 74, 12), '新：左静止、右运行', fill='white', font=font(20))
    im.paste(was, (0, 44))
    for i, c in enumerate(new): im.paste(c, (w + 60, 44 + i * c.height))
    im.quantize(200, dither=0).save(os.path.join(folder, 'before_after.png'), optimize=True)
    print('before_after.png')


if __name__ == '__main__':
    if sys.argv[1] == '--ids':
        print(json.dumps({k: ids(m) for k, m in GROUPS.items()}))
        sys.exit()
    if sys.argv[1] == '--old':
        S.grid([pair((b, 200, '', True, {})) for b in SIX], 1).save(sys.argv[2])
        sys.exit()
    todo = [w for w in ('sheets', 'goods', 'works', 'line', 'compare') if w in sys.argv[2:]] or ['sheets', 'goods', 'works', 'line']
    os.makedirs(sys.argv[1], exist_ok=True)
    with ProcessPoolExecutor(4) as workers:
        for w in todo: globals()[w](sys.argv[1], workers)
