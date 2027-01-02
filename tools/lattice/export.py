#!/usr/bin/env python3
"""
PROJECT BASTION II, 0.1.11.470: from the workshop into the mod. Reads build/lattice/assets (python3 tools/lattice/parts.py) and writes everything a module of a base needs:
its form and how open each corner lies (assets/mio_icif/bastion), its picture, model and states, recipes, tags, names in four languages, and the files that the data generators
would make (loot table, item model, recipe unlock). Run it again after a change; --check says what is out of date and writes nothing.
"""
import json, os, re, shutil, sys
from PIL import Image
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..')
SRC, RES, GEN = (os.path.join(ROOT, p) for p in ('build/lattice/assets', 'src/main/resources', 'src/generated/resources'))
A, D = RES + '/assets/mio_icif', RES + '/data'
CHECK = '--check' in sys.argv
wrong = []

# name: zh, en, ja, ru, and what it is for (use.*) in the same order
SHEETS = {
    'hull_light': (('堡垒外壳板', 'Bastion Hull Plate', '要塞外殻板', 'Плита корпуса бастиона'), ('堡垒的基本材料。其他构件都由它做成', 'The basic material of a base. All modules are made of it', '要塞の基本材料。ほかの部材はすべてこれから作る', 'Основной материал базы. Из него делают все модули')),
    'hull_dark': (('堡垒暗色板', 'Dark Hull Plate', '要塞暗色板', 'Тёмная плита корпуса'), ('深色的墙和顶', 'Dark walls and ceilings', '暗い壁と天井', 'Тёмные стены и потолки')),
    'deck_light': (('堡垒地板', 'Bastion Deck', '要塞床板', 'Палуба бастиона'), ('大块铺的地面', 'A floor of large plates', '大判の床', 'Пол из больших плит')),
    'deck_dark': (('堡垒暗色地板', 'Dark Bastion Deck', '要塞暗色床板', 'Тёмная палуба бастиона'), ('深色的地面，放机器用', 'A dark floor, for where machines stand', '暗い床。機械を置く場所に', 'Тёмный пол под машины')),
}
WALL = ('4×4 的墙。点着它的一端接着放，可以一直接下去', 'A wall, 4 by 4. Point at its end to go on from there', '4×4 の壁。端を指して置くと続けてつながる', 'Стена 4×4. Наведитесь на её край, чтобы продолжить')
COLUMN = ('柱子。接在墙端会转 45 度角；潜行时不转', 'A column. Past the end of a wall it starts a corner of 45 degrees; sneak to stay in line', '柱。壁の端につなぐと 45 度の角になる。スニーク中はまっすぐ', 'Колонна. У края стены начинает угол в 45°; крадитесь, чтобы идти прямо')
MODULES = {
    'wall_a': (('整备墙板', 'Hangar Wall', '整備壁パネル', 'Стеновая панель'), WALL),
    'wall_b': (('格栅墙板', 'Louvre Wall', 'ルーバー壁パネル', 'Панель с решёткой'), WALL),
    'wall_c': (('灯槽墙板', 'Lamp Slot Wall', '灯溝壁パネル', 'Панель со световой щелью'), WALL),
    'wall_g': (('肋板墙', 'Ribbed Wall', 'リブ壁', 'Ребристая стена'), WALL),
    'wall_r0': (('膛线墙板', 'Rifled Wall', '施条壁パネル', 'Нарезная стена'), ('灯线会从一块墙接着爬到下一块', 'Its lines of light climb on from wall to wall', '光の線が壁から壁へ登っていく', 'Линии света поднимаются от стены к стене')),
    'cells': (('工程元墙格', 'Cell Wall', '工程セル壁', 'Стена ячеек'), ('工程元平时停在这里', 'Where the small units rest', '工程セルの定位置', 'Здесь покоятся малые блоки')),
    'window': (('观察窗', 'Observation Window', '観察窓', 'Смотровое окно'), ('4×3 的窗', 'A window, 4 by 3', '4×3 の窓', 'Окно 4×3')),
    'parapet': (('女儿墙', 'Parapet', 'パラペット', 'Парапет'), ('高处地面的边', 'The edge of an upper floor', '上階の縁', 'Край верхнего этажа')),
    'beam': (('环梁', 'Ring Beam', 'リングビーム', 'Кольцевая балка'), ('压在墙顶上，把墙连成一圈', 'Lies on the walls and ties them together', '壁の上に載せて一周をつなぐ', 'Лежит на стенах и связывает их')),
    'beam_lit': (('带灯环梁', 'Lit Ring Beam', '灯付きリングビーム', 'Кольцевая балка с лампой'), ('环梁，下面有一条灯', 'A ring beam with a line of light under it', '下に灯のあるリングビーム', 'Кольцевая балка с линией света снизу')),
    'walk': (('栈桥', 'Gallery', 'ギャラリー', 'Галерея'), ('点着墙面放，会贴着墙站好', 'Point at a wall and it lines up with it', '壁面を指して置くと壁に沿う', 'Наведитесь на стену, и она встанет вдоль неё')),
    'walk_lit': (('带灯栈桥', 'Lit Gallery', '灯付きギャラリー', 'Галерея с лампой'), ('栈桥，底灯照亮下面的墙', 'A gallery whose lamp lights the wall below', '下の壁を照らすギャラリー', 'Галерея, лампа которой освещает стену внизу')),
    'walk_turn': (('栈桥转角', 'Gallery Corner', 'ギャラリーの角', 'Угол галереи'), ('接在栈桥一端，绕过柱子', 'Goes past the end of a gallery, round a column', 'ギャラリーの端につなぎ、柱を回る', 'Продолжает галерею вокруг колонны')),
    'corner_base': (('转角柱础', 'Corner Column Base', '角柱の礎', 'База угловой колонны'), COLUMN),
    'corner_mid': (('转角柱', 'Corner Column', '角柱', 'Угловая колонна'), COLUMN),
    'corner_lit': (('带灯转角柱', 'Lit Corner Column', '灯付き角柱', 'Угловая колонна с лампой'), COLUMN),
    'col_base': (('独立柱础', 'Column Base', '独立柱の礎', 'База колонны'), ('单独站立的柱子', 'A column that stands alone', '独立した柱', 'Отдельно стоящая колонна')),
    'col_mid': (('独立柱', 'Column', '独立柱', 'Колонна'), ('单独站立的柱子', 'A column that stands alone', '独立した柱', 'Отдельно стоящая колонна')),
    'col_lit': (('带灯独立柱', 'Lit Column', '灯付き独立柱', 'Колонна с лампой'), ('单独站立的柱子', 'A column that stands alone', '独立した柱', 'Отдельно стоящая колонна')),
    'spot': (('顶灯', 'Hall Lamp', '天井灯', 'Потолочная лампа'), ('挂在顶上，往下照', 'Hangs from a ceiling and shines down', '天井から下を照らす', 'Висит под потолком и светит вниз')),
}
# modules that do something: they have a recipe of their own and are not cut from a wall
DEVICES = {
    'cradle': (('整备位', 'Suit Bay', '整備ベイ', 'Место для костюма'), ('手持装备点它放上去；空手点它穿上或放回；拿武装库遥控器点它显示其中一套',
        'Use it with gear to hang it up, with an empty hand to put the suit on or back, with an Armory Remote to show a suit of that Armory',
        '装備を持って使うと掛ける。素手で使うと着る・戻す。武装庫リモコンで使うとその一式を映す',
        'С бронёй в руке — повесить, пустой рукой — надеть или вернуть, с пультом арсенала — показать комплект из него')),
    'gear_wall': (('器械壁', 'Gear Wall', '器械壁', 'Стена снаряжения'), ('三格，放武器和工具。空手点一格取出来；拿着东西点空格放进去，点有东西的格互换',
        'Three places for weapons and tools. Point at one: an empty hand gets what lies there, a thing in the hand goes there or changes places with it',
        '武器と道具を置く三段の棚。素手で使うと取り出す。持って使うと空きに置く、または入れ替える',
        'Три места для оружия и инструментов. Пустой рукой — взять, с предметом — положить или поменять местами')),
}
# other words: key, then the four languages
WORDS = {
    'lattice.mio_icif.parts': ('部件 %s / %s', 'Parts %s / %s', '部品 %s / %s', 'Детали %s / %s'),
    'lattice.mio_icif.cradle.on': ('空手右键：穿上', 'Use with an empty hand: put it on', '素手で右クリック：着る', 'ПКМ пустой рукой: надеть'),
    'lattice.mio_icif.cradle.off': ('空手右键：放回', 'Use with an empty hand: put it back', '素手で右クリック：戻す', 'ПКМ пустой рукой: вернуть'),
    'lattice.mio_icif.cradle.stop': ('空手右键：停下', 'Use with an empty hand: stop', '素手で右クリック：中止', 'ПКМ пустой рукой: остановить'),
    'lattice.mio_icif.cradle.put': ('右键：放上去', 'Use: hang it up', '右クリック：掛ける', 'ПКМ: повесить'),
    'lattice.mio_icif.cradle.empty': ('空：拿着装备右键放上去', 'Empty: use with gear to hang it up', '空：装備を持って右クリックで掛ける', 'Пусто: ПКМ с бронёй, чтобы повесить'),
    'lattice.mio_icif.gear_wall.take': ('空手右键：取出来', 'Use with an empty hand: take it', '素手で右クリック：取り出す', 'ПКМ пустой рукой: взять'),
    'lattice.mio_icif.gear_wall.put': ('右键：放进去', 'Use: put it here', '右クリック：置く', 'ПКМ: положить сюда'),
    'lattice.mio_icif.gear_wall.swap': ('右键：和手里的互换', 'Use: change places with what you hold', '右クリック：手の物と入れ替える', 'ПКМ: поменять с тем, что в руке'),
    'lattice.mio_icif.gear_wall.empty': ('空：拿着武器或工具右键放进去', 'Empty: use with a weapon or a tool to put it here', '空：武器か道具を持って右クリックで置く', 'Пусто: ПКМ с оружием или инструментом'),
    'lattice.mio_icif.charge': ('电量 %s%%', 'Charge %s%%', '電力 %s%%', 'Заряд %s%%'),
    'lattice.mio_icif.wear': ('耐久 %s / %s', 'Durability %s / %s', '耐久 %s / %s', 'Прочность %s / %s'),
    'message.mio_icif.gear_wall.empty': ('这一格是空的', 'Nothing lies here', 'この段は空', 'Здесь пусто'),
    'message.mio_icif.gear_wall.full': ('手里和背包都满了，东西还在器械壁里', 'Your hand and your pack are full: it is still in the wall', '手も持ち物もいっぱいで、器械壁に残した', 'Руки и рюкзак заняты: предмет остался в стене'),
    'message.mio_icif.gear_wall.not_owner': ('这面器械壁是别人的', 'This gear wall belongs to somebody else', 'この器械壁は他の人のもの', 'Эта стена снаряжения чужая'),
    'message.mio_icif.cradle.on': ('着装中：%s 件', 'Suiting up: %s pieces', '装着中：%s 個', 'Облачение: %s дет.'),
    'message.mio_icif.cradle.off': ('正在放回整备位：%s 件', 'Going back into the bay: %s pieces', '整備ベイへ戻しています：%s 個', 'Возвращается на место: %s дет.'),
    'message.mio_icif.cradle.empty': ('整备位是空的，你身上也没有可以放上去的装备', 'The bay is empty, and you wear nothing that could go into it', '整備ベイは空で、掛けられる装備も着ていない', 'Место пусто, и на вас нет ничего, что можно повесить'),
    'message.mio_icif.cradle.halted': ('已停下：还没穿上的部件回到整备位', 'Stopped: what you do not wear yet is back in the bay', '中止：まだ着ていない部品は整備ベイへ戻った', 'Остановлено: ненадетые детали вернулись на место'),
    'mio_icif.configuration.lattice_view': ('堡垒数字层', 'Bastion lattice view', '要塞の格子表示', 'Отображение решётки базы'),
    'mio_icif.configuration.lattice_view.tooltip': (
        '堡垒里的定位框、连线和标签显示多少。ALL：走近时也会报出自己是什么。TASKS：只在有任务时显示。OFF：不显示，所有信息仍能在界面里看到。',
        'How many marks, lines and words the lattice of a base shows. ALL: also what things say of themselves when you come near. TASKS: only while something is being done. OFF: none; everything can still be read in the windows.',
        '要塞の枠、線、ラベルをどこまで表示するか。ALL：近づくと自分が何かも示す。TASKS：作業中だけ表示する。OFF：表示しない。情報はすべて画面で確認できる。',
        'Сколько рамок, линий и подписей показывает решётка базы. ALL: предметы также сообщают о себе, когда вы рядом. TASKS: только во время работы. OFF: ничего; всё можно прочитать в окнах.'),
}
RIFLED = ['wall_r0', 'wall_r1', 'wall_r2', 'wall_r3']
BELOW = ('beam_lit', 'walk_lit', 'spot')                    # their lamps look down: in a slot one sees them from below
LAYER = dict(window='glass', walk='cutout', walk_lit='cutout', walk_turn='cutout')
ITEMS = list(SHEETS) + list(MODULES) + list(DEVICES)
BLOCKS = ITEMS + RIFLED[1:]
LANGS = ('zh_cn', 'en_us', 'ja_jp', 'ru_ru')


def put(path, data):
    """Writes a file when it differs."""
    data = data if isinstance(data, bytes) else data.encode('utf-8')
    old = open(path, 'rb').read() if os.path.exists(path) else None
    if old == data: return
    if CHECK: wrong.append(os.path.relpath(path, ROOT)); return
    os.makedirs(os.path.dirname(path), exist_ok=True); open(path, 'wb').write(data)


def js(o): return json.dumps(o, indent=2, ensure_ascii=False)


def assets():
    for n in BLOCKS:
        im = Image.open(f'{SRC}/{n}.png'); assert im.width % 16 == 0 and im.height % 16 == 0, (n, 'would take the finer mip levels from every block of the game')
        put(f'{A}/textures/block/bastion/{n}.png', open(f'{SRC}/{n}.png', 'rb').read())
        model = {'parent': 'minecraft:block/block', 'loader': 'mio_icif:bastion'}
        if n in SHEETS: model['sheet'] = True
        else:
            model['module'] = n
            if n in LAYER: model['layer'] = LAYER[n]
            if n in BELOW: model['display'] = {'gui': {'rotation': [-30, 225, 0], 'translation': [0, 0, 0], 'scale': [.625, .625, .625]}}
            for e in ('arms', 'open'): put(f'{A}/bastion/{n}.{e}', open(f'{SRC}/{n}.{e}', 'rb').read())
        model['textures'] = {'particle': f'mio_icif:block/bastion/{n}'}
        put(f'{A}/models/block/bastion/{n}.json', js(model))
        put(f'{A}/blockstates/bastion/{n}.json', js({'variants': {'': {'model': f'mio_icif:block/bastion/{n}'}}}))


def generated():
    for n in BLOCKS:
        item = 'wall_r0' if n in RIFLED else n
        put(f'{GEN}/data/mio_icif/loot_table/blocks/bastion/{n}.json', js({'type': 'minecraft:block', 'pools': [{'bonus_rolls': 0.0, 'conditions': [{'condition': 'minecraft:survives_explosion'}],
            'entries': [{'type': 'minecraft:item', 'name': f'mio_icif:bastion/{item}'}], 'rolls': 1.0}], 'random_sequence': f'mio_icif:blocks/bastion/{n}'}))
    for n in ITEMS: put(f'{GEN}/assets/mio_icif/models/item/bastion/{n}.json', js({'parent': f'mio_icif:block/bastion/{n}'}))


def unlock(path, item):
    name = f'mio_icif:{path}'
    put(f'{GEN}/data/mio_icif/advancement/recipes/{path}.json', js({'parent': 'minecraft:recipes/root', 'criteria': {
        'has_ingredient': {'conditions': {'items': [{'items': item}]}, 'trigger': 'minecraft:inventory_changed'},
        'has_the_recipe': {'conditions': {'recipe': name}, 'trigger': 'minecraft:recipe_unlocked'}},
        'requirements': [['has_the_recipe', 'has_ingredient']], 'rewards': {'recipes': [name]}}))


def recipes():
    """Two things to learn: plates make hull, hull makes a wall. A stonecutter turns one plain block into another, and one module into another."""
    def recipe(path, o, item): put(f'{D}/mio_icif/recipe/{path}.json', js(o)); unlock(path, item)
    recipe('bastion/hull_light', {'type': 'minecraft:crafting_shaped', 'category': 'building', 'key': {'P': {'tag': 'c:plates/iron'}, 'S': {'tag': 'c:stones'}}, 'pattern': ['SPS', 'PSP', 'SPS'],
        'result': {'count': 16, 'id': 'mio_icif:bastion/hull_light'}}, '#c:plates/iron')
    recipe('bastion/wall_a', {'type': 'minecraft:crafting_shaped', 'category': 'building', 'key': {'H': {'tag': 'mio_icif:bastion_sheets'}}, 'pattern': ['HH', 'HH'],
        'result': {'count': 2, 'id': 'mio_icif:bastion/wall_a'}}, '#mio_icif:bastion_sheets')
    recipe('bastion/cradle', {'type': 'minecraft:crafting_shaped', 'category': 'misc', 'key': {'H': {'tag': 'mio_icif:bastion_sheets'}, 'S': {'item': 'mio_icif:producer/block_armor_showcase'}},
        'pattern': ['HHH', 'HSH', 'HHH'], 'result': {'count': 1, 'id': 'mio_icif:bastion/cradle'}}, 'mio_icif:producer/block_armor_showcase')
    recipe('bastion/gear_wall', {'type': 'minecraft:crafting_shaped', 'category': 'misc', 'key': {'H': {'tag': 'mio_icif:bastion_sheets'}, 'P': {'tag': 'c:plates/iron'}, 'C': {'tag': 'c:chests/wooden'}},
        'pattern': ['HPH', 'PCP', 'HPH'], 'result': {'count': 1, 'id': 'mio_icif:bastion/gear_wall'}}, '#mio_icif:bastion_sheets')
    for n in [*SHEETS, *MODULES]:
        tag = 'mio_icif:bastion_sheets' if n in SHEETS else 'mio_icif:bastion_modules'
        recipe(f'bastion/cut_{n}', {'type': 'minecraft:stonecutting', 'ingredient': {'tag': tag}, 'result': {'id': f'mio_icif:bastion/{n}', 'count': 1}}, '#' + tag)


def tags():
    for name, items in (('bastion_sheets', SHEETS), ('bastion_modules', MODULES)):
        put(f'{D}/mio_icif/tags/item/{name}.json', js({'values': [f'mio_icif:bastion/{n}' for n in items]}))
    p = f'{D}/minecraft/tags/block/mineable/pickaxe.json'; raw = open(p, encoding='utf-8', newline='').read(); have = {v['id'] if isinstance(v, dict) else v for v in json.loads(raw)['values']}
    new = [f'mio_icif:bastion/{n}' for n in BLOCKS if f'mio_icif:bastion/{n}' not in have]
    if new:
        nl = '\r\n' if '\r\n' in raw else '\n'
        i = raw.rindex(']'); head = raw[:i].rstrip()
        put(p, head + ',' + ','.join(f'{nl}    {{{nl}      "id": "{n}",{nl}      "required": false{nl}    }}' for n in new) + nl + '  ' + raw[i:])


def words():
    keys = [{}, {}, {}, {}]
    for n, (name, use) in {**SHEETS, **MODULES, **DEVICES}.items():
        for i in range(4): keys[i][f'block.mio_icif.bastion.{n}'] = name[i]; keys[i][f'use.mio_icif.bastion.{n}'] = use[i]
    for k, v in WORDS.items():
        for i in range(4): keys[i][k] = v[i]
    for n in RIFLED[1:]:
        for i in range(4): keys[i][f'block.mio_icif.bastion.{n}'] = MODULES['wall_r0'][0][i]
    for lang, new in zip(LANGS, keys):
        p = f'{A}/lang/{lang}.json'; raw = open(p, encoding='utf-8', newline='').read(); have = json.loads(raw); nl = '\r\n' if '\r\n' in raw else '\n'
        for k, v in new.items():
            line = f'  {json.dumps(k)}: {json.dumps(v, ensure_ascii=False)}'
            if k not in have: i = raw.rindex('}'); raw = raw[:i].rstrip() + ',' + nl + line + nl + raw[i:]
            elif have[k] != v: raw = re.sub(r'  ' + re.escape(json.dumps(k)) + r': "(?:[^"\\]|\\.)*"', lambda m: line, raw)
        put(p, raw)


if __name__ == '__main__':
    assets(); generated(); recipes(); tags(); words()
    if wrong: print(len(wrong), 'files are out of date, e.g.', wrong[:5]); sys.exit(1)
    print(len(BLOCKS), 'blocks,', len(ITEMS), 'items')
