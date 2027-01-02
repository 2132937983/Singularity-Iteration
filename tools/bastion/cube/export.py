#!/usr/bin/env python3
"""
PROJECT BASTION IV, 0.1.11.488: everything the blocks of a base need beside their code: states, models, recipes, tags, names in four languages, and the files that the data generators
would make (loot table, item model, recipe unlock). Run it again after a change; --check says what is out of date and writes nothing. The picture comes from tools/bastion/paint.py.
"""
import json, os, sys
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', '..')
RES, GEN = os.path.join(ROOT, 'src/main/resources'), os.path.join(ROOT, 'src/generated/resources')
A, D = RES + '/assets/mio_icif', RES + '/data'
CHECK = '--check' in sys.argv
wrong = []

# name: what it is for the code (CubeModel), the sheet its crumbs come from, names and use in zh en ja ru
CUBES = {
    'hull_light': ('shell', 'hull_light', ('银白外壳', 'White Shell', '白い外殻', 'Белый корпус'),
        ('基地里会动的方块。用石墨框架围住一片外壳，再放一个驱动块，它就是门、天窗或升降台', 'The block of a base that moves. Frame a piece of it with graphite, add a drive, and it is a door, a hatch or a lift',
         '基地の中で動くブロック。黒鉛フレームで囲み、駆動ブロックを置くと、扉・天窓・昇降台になる', 'Блок базы, который движется. Обведите его графитовым каркасом, добавьте привод — и это дверь, люк или лифт')),
    'hull_dark': ('frame', 'hull_dark', ('石墨框架', 'Graphite Frame', '黒鉛フレーム', 'Графитовый каркас'),
        ('基地里不动的方块。门有多大，由它围出来', 'The block of a base that never moves. A door is as large as what it frames', '基地の中で動かないブロック。扉の大きさはこれで決まる', 'Блок базы, который не движется. Дверь такого размера, какой он обводит')),
    'deck_light': ('deck', 'deck_light', ('基地地板', 'Base Deck', '基地の床', 'Палуба базы'),
        ('脚下的方块。和外壳一样能开：围起来就是地面舱门', 'The block to walk on. It opens like a shell does: framed, it is a hatch in the floor', '足元のブロック。外殻と同じく開く。囲めば床のハッチになる', 'Блок под ногами. Открывается, как и корпус: в каркасе это люк в полу')),
    'deck_dark': ('frame', 'deck_dark', None, None),
    'pane': ('pane', 'hull_dark', ('基地玻璃窗', 'Base Window', '基地の窓', 'Окно базы'), ('连成一片就是一整块玻璃', 'Side by side they are one pane', '並べると一枚のガラスになる', 'Рядом — одно стекло')),
    'light': ('light', 'hull_light', ('基地灯', 'Base Light', '基地の灯', 'Лампа базы'),
        ('嵌在墙、地、顶里。没人时调暗，有人来就亮，整备时最亮', 'Sits in a wall, a floor or a ceiling. It rests where nobody is, wakes when somebody comes, and is brightest at work',
         '壁・床・天井に埋める。人がいなければ暗く、来ると明るく、整備中が最も明るい', 'Встаёт в стену, пол или потолок. Тускнеет без людей, загорается, когда подходят, и ярче всего за работой')),
    'drive': ('drive', 'hull_dark', ('驱动块', 'Drive', '駆動ブロック', 'Привод'),
        ('让它面前的外壳打开。放在框里：框多大门多大。放在墙后面：墙上开出一道暗门。上下两层对齐，就是升降台。人来就开，通红石也开', 'Opens the shell it looks at. In a frame: all that the frame holds. Behind a wall: a door nobody sees. Two floors in line are a lift. It opens for who comes, and for redstone',
         '正面の外殻を開く。フレームの中では囲んだ全体が開く。壁の裏では隠し扉になる。上下の階をそろえると昇降台になる。人が来ると開き、レッドストーンでも開く',
         'Открывает корпус, на который смотрит. В каркасе — всё, что он держит. За стеной — скрытая дверь. Два этажа друг над другом — лифт. Открывается тем, кто подходит, и от редстоуна')),
    'bay': ('bay', 'hull_light', ('整备块', 'Service Bay', '整備ブロック', 'Блок обслуживания'),
        ('一格就是一个整备位。嵌在地里：托住一套战甲。嵌在墙里：停一架僚机。48 格内有你的武装库，它会自己接上', 'One block, one bay. In a floor it holds a suit, in a wall a Wingman. Within 48 blocks of your Armory it links by itself',
         '一つで一つの整備位置。床ではスーツを、壁では僚機を支える。48 マス以内に自分の武装庫があれば自動でつながる', 'Один блок — одно место. В полу держит костюм, в стене — ведомого. В 48 блоках от вашего арсенала соединяется сам')),
    'rack': ('rack', 'hull_light', ('器械块', 'Gear Rack', '器械ブロック', 'Блок снаряжения'),
        ('关着是一面墙，走近才打开。每块放一件，连成一排就共用长度：长枪需要旁边有空位。48 格内你的武装库会充电和修理', 'Shut it is a wall, and it opens for who comes near. One thing to a block; a row shares its length, so a long rifle needs room beside it. An Armory of yours within 48 blocks charges and mends',
         '閉じていれば壁で、近づくと開く。一つに一点ずつ置く。並べると長さを分け合うので、長い銃は隣に空きが要る。48 マス以内の自分の武装庫が充電と修理をする', 'Закрытый — просто стена, открывается тем, кто подходит. По одному предмету в блоке; ряд делит длину, так что длинной винтовке нужно место рядом. Ваш арсенал в 48 блоках заряжает и чинит')),
    'units': ('units', 'hull_dark', ('工程元块', 'Unit Block', '工程セルブロック', 'Блок ячеек'), ('一整块待命的工程元。做墙、做柱都好看', 'A whole block of units at rest. For walls and columns', '待機する工程セルの塊。壁や柱に', 'Целый блок ячеек в покое. Для стен и колонн')),
}
H = {'tag': 'mio_icif:bastion_sheets'}
def shaped(out, count, rows, unlock, **key): return {'type': 'minecraft:crafting_shaped', 'category': 'building', 'key': dict(H=H, **key), 'pattern': rows, 'result': {'count': count, 'id': 'mio_icif:bastion/' + out}}, unlock
def cut(out, of, count=1): return {'type': 'minecraft:stonecutting', 'ingredient': of, 'result': {'id': 'mio_icif:bastion/' + out, 'count': count}}, of
def item(i): return {'item': i}
RECIPES = {
    'pane': shaped('pane', 8, ['GHG', 'HGH', 'GHG'], H, G={'tag': 'c:glass_blocks'}),
    'light': shaped('light', 8, ['HHH', 'HLH', 'HHH'], H, L=item('minecraft:glowstone')),
    'units': shaped('units', 8, ['HHH', 'HRH', 'HHH'], H, R=item('minecraft:redstone_block')),
    'drive': shaped('drive', 2, ['HHH', 'RPR', 'HHH'], H, R=item('minecraft:redstone'), P=item('minecraft:piston')),
    'bay': shaped('bay', 1, ['HHH', 'PSP', 'HHH'], item('mio_icif:producer/block_armor_showcase'), P={'tag': 'c:plates/iron'}, S=item('mio_icif:producer/block_armor_showcase')),
    'rack': shaped('rack', 3, ['HPH', 'PCP', 'HPH'], H, P={'tag': 'c:plates/iron'}, C={'tag': 'c:chests/wooden'}),
    # what was built of the modules goes on in the new blocks, for what it was made of and no more
    'shell_from_module': cut('hull_light', {'tag': 'mio_icif:bastion_modules'}, 2),
    'bay_from_cradle': cut('bay', item('mio_icif:bastion/cradle')), 'bay_from_dock': cut('bay', item('mio_icif:bastion/dock')), 'bay_from_magazine': cut('bay', item('mio_icif:bastion/magazine')),
    'rack_from_gear_wall': cut('rack', item('mio_icif:bastion/gear_wall'), 3),
    'drive_from_door': cut('drive', item('mio_icif:bastion/door')), 'drive_from_gate': cut('drive', item('mio_icif:bastion/gate'), 2), 'drive_from_sky': cut('drive', item('mio_icif:bastion/sky')), 'drive_from_landing': cut('drive', item('mio_icif:bastion/landing')),
}
WORDS = {
    'lattice.mio_icif.draft.opens': ('会打开：%s %s×%s', 'Will open: %s %s by %s', '開くもの：%s %s×%s', 'Откроет: %s %s×%s'),
    'lattice.mio_icif.draft.lift': ('和另一层对齐：会成为升降台', 'In line with another floor: it will be a lift', '別の階とそろう：昇降台になる', 'На одной линии с другим этажом: будет лифт'),
    'lattice.mio_icif.draft.stops': ('放在这里，这道门就不再打开', 'With this here, this door will not open any more', 'ここに置くと、この扉は開かなくなる', 'Если поставить здесь, эта дверь больше не откроется'),
    'lattice.mio_icif.draft.frame': ('还差 %s 格石墨框架', '%s more graphite frame', '黒鉛フレームがあと %s 個', 'Ещё каркаса: %s'),
    'lattice.mio_icif.draft.shell': ('还差 %s 格外壳', '%s more shell', '外殻があと %s 個', 'Ещё корпуса: %s'),
    'lattice.mio_icif.draft.row': ('连成一排，共 %s 格', 'One row of %s', '一列につながる：%s 個', 'Один ряд из %s'),
    'lattice.mio_icif.draft.tight': ('这里要空着，现在被挡住了', 'This has to stay free, and something is in the way', 'ここは空けておく場所だが、ふさがっている', 'Здесь должно быть свободно, но что-то мешает'),
    'message.mio_icif.drive.nothing': ('它面前没有能打开的外壳或地板', 'There is no shell or deck before it that could open', '正面に開ける外殻や床がない', 'Перед ним нет корпуса или палубы, что могли бы открыться'),
    'message.mio_icif.drive.frame': ('先用石墨框架把这片外壳围起来', 'Put a graphite frame round this piece of shell first', '先に黒鉛フレームでこの外殻を囲んでください', 'Сначала обведите этот участок корпуса графитовым каркасом'),
    'message.mio_icif.drive.large': ('太大了：最多 16×16', 'Too large: 16 by 16 at most', '大きすぎる：最大 16×16', 'Слишком большой: не более 16×16'),
    'message.mio_icif.drive.room': ('门板没地方收：旁边再加几格外壳或框架', 'The plates have nowhere to go: add shell or frame beside it', '扉板の収まる場所がない：横に外殻かフレームを足す', 'Створкам некуда уйти: добавьте рядом корпус или каркас'),
    'message.mio_icif.drive.low': ('太矮了，至少要两格高', 'Too low: two blocks at least', '低すぎる：高さは 2 マス以上', 'Слишком низко: нужно хотя бы два блока'),
    'message.mio_icif.gear_wall.narrow': ('这一排放不下了：旁边再接一块，或先取走一件', 'No room in this row: add a rack beside it, or take something out', 'この列には入らない：横に一つ足すか、先に一つ取り出す', 'В этом ряду нет места: добавьте блок рядом или уберите что-нибудь'),
    'lattice.mio_icif.drive.none': ('没有要打开的地方', 'Nothing to open', '開く場所がない', 'Нечего открывать'),
    'lattice.mio_icif.drive.nothing': ('面前没有外壳或地板', 'No shell or deck before it', '正面に外殻や床がない', 'Перед ним нет корпуса или палубы'),
    'lattice.mio_icif.drive.nothing.do': ('让它朝着一片外壳，或转个方向重放', 'Let it look at a piece of shell, or put it down another way', '外殻に向けるか、向きを変えて置き直す', 'Направьте его на корпус или поставьте иначе'),
    'lattice.mio_icif.drive.frame': ('这片外壳没有围好', 'This piece of shell is not framed', 'この外殻は囲みが途切れている', 'Этот участок корпуса не обведён'),
    'lattice.mio_icif.drive.frame.do': ('用石墨框架围满一圈', 'Put graphite frame all round it', '黒鉛フレームで一周囲む', 'Обведите его каркасом по всему краю'),
    'lattice.mio_icif.drive.large': ('开口太大', 'The opening is too large', '開口が大きすぎる', 'Проём слишком большой'),
    'lattice.mio_icif.drive.large.do': ('缩到 16×16 以内', 'Make it 16 by 16 or smaller', '16×16 以内にする', 'Уменьшите до 16×16'),
    'lattice.mio_icif.drive.room': ('门板没地方收', 'The plates have nowhere to go', '扉板の収まる場所がない', 'Створкам некуда уйти'),
    'lattice.mio_icif.drive.room.do': ('在旁边再加几格外壳或框架', 'Add shell or frame beside it', '横に外殻かフレームを足す', 'Добавьте рядом корпус или каркас'),
    'lattice.mio_icif.drive.low': ('开口太矮', 'The opening is too low', '開口が低すぎる', 'Проём слишком низкий'),
    'lattice.mio_icif.drive.low.do': ('至少留两格高', 'Leave two blocks of height', '高さを 2 マス以上にする', 'Нужно хотя бы два блока в высоту'),
    'lattice.mio_icif.drive.opens': ('正在打开', 'Opening', '開いている途中', 'Открывается'),
    'lattice.mio_icif.drive.shuts': ('正在关上', 'Shutting', '閉じている途中', 'Закрывается'),
    'lattice.mio_icif.drive.open': ('开着', 'Open', '開いている', 'Открыто'),
    'lattice.mio_icif.drive.shut': ('关着', 'Shut', '閉じている', 'Закрыто'),
    'lattice.mio_icif.drive.door': ('门', 'Door', '扉', 'Дверь'),
    'lattice.mio_icif.drive.hatch': ('舱门', 'Hatch', 'ハッチ', 'Люк'),
    'lattice.mio_icif.drive.hold': ('一直开着', 'Keep it open', '開けたままにする', 'Держать открытой'),
    'lattice.mio_icif.drive.self': ('恢复自动', 'Let it work by itself', '自動に戻す', 'Вернуть авторежим'),
    'lattice.mio_icif.drive.open.do': ('打开', 'Open it', '開ける', 'Открыть'),
    'lattice.mio_icif.drive.ride': ('跳起：上楼；潜行：下楼', 'Jump: up. Sneak: down', 'ジャンプ：上へ　スニーク：下へ', 'Прыжок — вверх, присесть — вниз'),
    'lattice.mio_icif.drive.call': ('右键：把台面叫过来', 'Use: call the deck', '右クリック：台を呼ぶ', 'ПКМ: вызвать платформу'),
    'lattice.mio_icif.drive.close': ('关上', 'Shut it', '閉じる', 'Закрыть'),
}

# 0.1.11.488: the buildings of Works: name and what is in them
PLANS = {
    'room': (('整备间', 'Fitting Room', '整備室', 'Комната обслуживания'),
        ('一个整备位、八格器械、一座武装库，都在墙里。走近，墙才打开。', 'One bay, eight racks and an Armory, all of them in the walls. The walls open when you come near.', '整備位置一つ、器械八マス、武装庫一つ。すべて壁の中にある。近づくと壁が開く。', 'Одно место, восемь стоек и арсенал — всё в стенах. Стены открываются, когда вы подходите.')),
    'hall': (('整备厅', 'Fitting Hall', '整備ホール', 'Зал обслуживания'),
        ('两边各三个整备位，尽头是武装库和两面器械墙。', 'Three bays on each side. At the end the Armory stands between two walls of gear.', '左右に整備位置が三つずつ。奥に武装庫と二面の器械壁。', 'По три места с каждой стороны. В конце арсенал между двумя стенами снаряжения.')),
    'breech': (('枪膛', 'The Breech', '薬室', 'Казённик'),
        ('八角形的竖井。墙上停十四架僚机，地上三套战甲，屋顶能开。', 'An eight-sided shaft. Fourteen Wingmen on its walls, three suits on its floor, and a roof that opens.', '八角形の縦穴。壁に僚機十四機、床にスーツ三着。屋根が開く。', 'Восьмигранная шахта. Четырнадцать ведомых на стенах, три костюма на полу и открывающаяся крыша.')),
    'base': (('综合武装基地', 'Armed Base', '総合武装基地', 'Вооружённая база'),
        ('下层六套战甲，上层十二架僚机。中间有升降台和能开的屋顶，后面是指挥室。', 'Six suits below and twelve Wingmen above. A lift and an opening roof in the middle, a command room behind.', '下にスーツ六着、上に僚機十二機。中央に昇降台と開く屋根、奥に指揮室。', 'Внизу шесть костюмов, вверху двенадцать ведомых. В середине лифт и открывающаяся крыша, позади командный пункт.')),
    'cell': (('暗室', 'Hidden Cell', '隠し部屋', 'Тайная комната'),
        ('放在任何一面墙后面。从外面看，那里只有墙。', 'It goes behind any wall. From outside there is only the wall.', 'どんな壁の裏にも置ける。外からは壁しか見えない。', 'Встаёт за любой стеной. Снаружи видна только стена.')),
    'well': (('部署井', 'Deployment Well', '展開縦坑', 'Шахта развёртывания'),
        ('地面上只有一片地板。它打开，升降台送你到地下的整备间。', 'Above there is only a floor. It opens, and the lift takes you down to the room below.', '地上には床があるだけ。開くと昇降台が地下の整備室へ運ぶ。', 'Наверху только пол. Он открывается, и лифт везёт вас в комнату внизу.')),
    'stack': (('军械中心', 'Gear Stack', '兵器庫', 'Оружейный центр'),
        ('三层器械墙围着一口光井。一座升降台通到每一层。', 'Three floors of gear around a well of light. One lift goes to all of them.', '三層の器械壁が光の井戸を囲む。昇降台が各階へ通じる。', 'Три этажа снаряжения вокруг светового колодца. Один лифт идёт на все.')),
    'hangar': (('僚机机库', 'Wingman Hangar', '僚機格納庫', 'Ангар ведомых'),
        ('三面墙停四十八架僚机。闸门和大厅一样宽，可以一起出动。', 'Forty-eight Wingmen on three walls. The gate is as wide as the hall, and all of them can leave at once.', '三面の壁に僚機四十八機。扉は広間と同じ幅で、一斉に出られる。', 'Сорок восемь ведомых на трёх стенах. Ворота шириной с зал, и вылететь могут все сразу.')),
    'command': (('指挥中心', 'Command Centre', '指揮所', 'Командный центр'),
        ('四面都是窗。适合放在高处，配合晶格视界使用。', 'Windows on all sides. Put it up high, and use the lattice view from there.', '四方がすべて窓。高い場所に置き、格子の視界と合わせて使う。', 'Окна со всех сторон. Поставьте повыше и пользуйтесь видом решётки.')),
    'line': (('整备工厂', 'Service Line', '整備工場', 'Линия обслуживания'),
        ('七个整备位排成一条线，对面是整墙的器械。一头进，一头出。', 'Seven bays in a line, and a wall of gear across from them. In at one end, out at the other.', '七つの整備位置が一列に並び、向かいは器械の壁。片側から入り、反対側から出る。', 'Семь мест в ряд, напротив — стена снаряжения. Вход с одного конца, выход с другого.')),
}
for n, (name, note) in PLANS.items():
    WORDS['structure.mio_icif.arsenal_' + n] = name
    WORDS['structure.mio_icif.arsenal_' + n + '.note'] = note
WORDS.update({
    'structure.mio_icif.arsenal.note.deep': ('它有一部分在地下。先挖好坑，再放下去。', 'Part of it lies below the ground. Dig the hole first.', '一部は地下にある。先に穴を掘る。', 'Часть находится под землёй. Сначала выройте яму.'),
    'structure.mio_icif.arsenal.note.with': ('里面留了武装库的位置。48 格内的整备块和器械块会自己连上它。', 'It has a place for an Armory. Bays and racks within 48 blocks link to it by themselves.', '武装庫の場所がある。48 マス以内の整備ブロックと器械ブロックは自動でつながる。', 'Есть место для арсенала. Места и стойки в 48 блоках соединятся с ним сами.'),
    'structure.mio_icif.arsenal.note.armory': ('里面没有武装库。把你的武装库放在 48 格内，它们会自己连上。', 'There is no Armory in it. Put yours within 48 blocks, and everything links by itself.', '武装庫は入っていない。自分の武装庫を 48 マス以内に置けば自動でつながる。', 'Арсенала внутри нет. Поставьте свой в пределах 48 блоков, и всё соединится само.'),
})

def put(path, text):
    had = open(path, encoding='utf-8').read() if os.path.exists(path) else None
    if had is not None and (had == text or had.strip() == text.strip()): return
    wrong.append(os.path.relpath(path, ROOT))
    if CHECK: return
    os.makedirs(os.path.dirname(path), exist_ok=True)
    open(path, 'w', encoding='utf-8').write(text)
def js(path, o): put(path, json.dumps(o, indent=2, ensure_ascii=False))

def unlock(name, needs):
    return {'parent': 'minecraft:recipes/root', 'criteria': {
        'has_ingredient': {'conditions': {'items': [{'items': '#' + needs['tag'] if 'tag' in needs else needs['item']}]}, 'trigger': 'minecraft:inventory_changed'},
        'has_the_recipe': {'conditions': {'recipe': 'mio_icif:bastion/' + name}, 'trigger': 'minecraft:recipe_unlocked'}},
        'requirements': [['has_the_recipe', 'has_ingredient']], 'rewards': {'recipes': ['mio_icif:bastion/' + name]}}

def words(all):
    for n, l in enumerate(['zh_cn', 'en_us', 'ja_jp', 'ru_ru']):
        path = A + '/lang/%s.json' % l
        lines = open(path, encoding='utf-8').read().split('\n')
        at = {x.strip().split('": "', 1)[0][1:]: i for i, x in enumerate(lines) if '": "' in x}
        new = []
        for k, v in all.items():
            t = '  %s: %s' % (json.dumps(k), json.dumps(v[n], ensure_ascii=False))
            if k in at: lines[at[k]] = t + (',' if lines[at[k]].rstrip().endswith(',') else '')
            else: new.append(t + ',')
        i = at['use.mio_icif.bastion.deck_dark'] + 1
        lines[i:i] = new
        text = '\n'.join(lines)
        json.loads(text)
        put(path, text)

def tag(path, add):
    o = json.load(open(path, encoding='utf-8'))
    have = {v if isinstance(v, str) else v['id'] for v in o['values']}
    for a in add:
        if a not in have: o['values'].append({'id': a, 'required': False})
    js(path, o)

say = {}
for name, (what, crumbs, names, use) in CUBES.items():
    b = 'bastion/' + name
    js(A + '/blockstates/%s.json' % b, {'variants': {'': {'model': 'mio_icif:block/' + b}}})
    js(A + '/models/block/%s.json' % b, {'parent': 'minecraft:block/block', 'loader': 'mio_icif:cube', 'cube': what, 'textures': {'all': 'mio_icif:block/bastion/cube', 'particle': 'mio_icif:block/bastion/' + crumbs}})
    js(GEN + '/assets/mio_icif/models/item/%s.json' % b, {'parent': 'mio_icif:block/' + b})
    js(GEN + '/data/mio_icif/loot_table/blocks/%s.json' % b, {'type': 'minecraft:block', 'pools': [{'bonus_rolls': 0.0, 'conditions': [{'condition': 'minecraft:survives_explosion'}],
        'entries': [{'type': 'minecraft:item', 'name': 'mio_icif:' + b}], 'rolls': 1.0}], 'random_sequence': 'mio_icif:blocks/' + b})
    if names: say['block.mio_icif.bastion.' + name] = names
    if use: say['use.mio_icif.bastion.' + name] = use
for name, (r, needs) in RECIPES.items():
    js(D + '/mio_icif/recipe/bastion/%s.json' % name, r)
    js(GEN + '/data/mio_icif/advancement/recipes/bastion/%s.json' % name, unlock(name, needs))
# the Armory: its id is older than the base, and its form is made like that of every block of one
b = 'producer/block_armory'
js(A + '/blockstates/%s.json' % b, {'variants': {'half=lower': {'model': 'mio_icif:block/' + b}, 'half=upper': {'model': 'mio_icif:block/' + b + '_gone'}}})
js(A + '/models/block/%s.json' % b, {'parent': 'minecraft:block/block', 'loader': 'mio_icif:cube', 'cube': 'core', 'textures': {'all': 'mio_icif:block/bastion/cube', 'particle': 'mio_icif:block/bastion/hull_light'}})
js(A + '/models/item/%s.json' % b, {'parent': 'mio_icif:block/' + b})
tag(D + '/minecraft/tags/block/mineable/pickaxe.json', ['mio_icif:bastion/' + n for n in CUBES])
words({**say, **WORDS})
print('\n'.join(wrong) or 'up to date')
sys.exit(1 if CHECK and wrong else 0)
