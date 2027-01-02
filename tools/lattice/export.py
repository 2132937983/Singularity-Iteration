#!/usr/bin/env python3
"""
PROJECT BASTION II, 0.1.11.470: from the workshop into the mod. Reads build/lattice/assets (python3 tools/lattice/parts.py) and writes everything a module of a base needs:
its form and how open each corner lies (assets/mio_icif/bastion), its picture, model and states, recipes, tags, names in four languages, and the files that the data generators
would make (loot table, item model, recipe unlock). Run it again after a change; --check says what is out of date and writes nothing.
"""
import io, json, os, re, shutil, sys
from PIL import Image, ImageChops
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
    'walk_open': (('带口栈桥', 'Open Gallery', '開口付きギャラリー', 'Галерея с проходом'), ('前面的栏杆留了一个口，升降机停在这里', 'Its rail has a way through: a lift stops here', '手すりに開口がある。昇降機はここに止まる', 'В перилах есть проход: здесь останавливается лифт')),
    'corner_base': (('转角柱础', 'Corner Column Base', '角柱の礎', 'База угловой колонны'), COLUMN),
    'corner_mid': (('转角柱', 'Corner Column', '角柱', 'Угловая колонна'), COLUMN),
    'corner_lit': (('带灯转角柱', 'Lit Corner Column', '灯付き角柱', 'Угловая колонна с лампой'), COLUMN),
    'col_base': (('独立柱础', 'Column Base', '独立柱の礎', 'База колонны'), ('单独站立的柱子', 'A column that stands alone', '独立した柱', 'Отдельно стоящая колонна')),
    'col_mid': (('独立柱', 'Column', '独立柱', 'Колонна'), ('单独站立的柱子', 'A column that stands alone', '独立した柱', 'Отдельно стоящая колонна')),
    'col_lit': (('带灯独立柱', 'Lit Column', '灯付き独立柱', 'Колонна с лампой'), ('单独站立的柱子', 'A column that stands alone', '独立した柱', 'Отдельно стоящая колонна')),
    'dais': (('中央台', 'Hall Dais', '中央ステージ', 'Помост зала'), ('8×8，嵌在地面里，放在天门正下方。在这里穿上装甲时，周围的灯会一起亮起来', 'Lies in the floor, 8 by 8, under the roof that opens. The lamps round it brighten while a suit goes on here', '8×8。床に埋め込み、天門の真下に置く。ここで装着すると周りの灯が明るくなる', 'Лежит в полу, 8×8, под открывающейся крышей. Лампы вокруг разгораются, пока здесь надевают костюм')),
    'spot': (('顶灯', 'Hall Lamp', '天井灯', 'Потолочная лампа'), ('挂在顶上，往下照', 'Hangs from a ceiling and shines down', '天井から下を照らす', 'Висит под потолком и светит вниз')),
}
# modules that do something: they have a recipe of their own and are not cut from a wall
DEVICES = {
    'cradle': (('整备位', 'Suit Bay', '整備ベイ', 'Место для костюма'), ('手持装备点它放上去；空手点它穿上或放回；拿武装库遥控器点它显示其中一套。48 格内有你的武装库时，空着的整备位会自己挂上一套还没有位置的装备',
        'Use it with gear to hang it up, with an empty hand to put the suit on or back, with an Armory Remote to show a suit of that Armory. Within 48 blocks of your Armory an empty bay takes a suit that has no place yet by itself',
        '装備を持って使うと掛ける。素手で使うと着る・戻す。武装庫リモコンで使うとその一式を映す。48 マス以内に自分の武装庫があれば、空の整備ベイはまだ場所のない一式を自動で掛ける',
        'С бронёй в руке — повесить, пустой рукой — надеть или вернуть, с пультом арсенала — показать комплект из него. В 48 блоках от вашего арсенала пустое место само берёт комплект, у которого ещё нет места')),
    'gear_wall': (('器械壁', 'Gear Wall', '器械壁', 'Стена снаряжения'), ('三格，放武器和工具。空手点一格取出来；拿着东西点空格放进去，点有东西的格互换。48 格内你的武装库会给它们充电和修理',
        'Three places for weapons and tools. Point at one: an empty hand gets what lies there, a thing in the hand goes there or changes places with it. An Armory of yours within 48 blocks charges and mends them',
        '武器と道具を置く三段の棚。素手で使うと取り出す。持って使うと空きに置く、または入れ替える。48 マス以内の自分の武装庫が充電と修理をする',
        'Три места для оружия и инструментов. Пустой рукой — взять, с предметом — положить или поменять местами. Ваш арсенал в 48 блоках заряжает и чинит их')),
    'magazine': (('弹仓', 'Suit Magazine', 'スーツマガジン', 'Барабан костюмов'), ('武装库里的六套装备挂在一个转鼓上。右键正面那套：穿上 / 放回；右键别的一套：转到正面。放在武装库 48 格内会自己连上。没人在旁边时，最需要整备的那套会自己转到正面', 'The six suits of an Armory on one drum. Use the one in front: on / back. Use another one: it turns to the front. Within 48 blocks of your Armory it links by itself. With nobody there it turns the suit to the front that needs it most',
        '武装庫の 6 着を一つのドラムに掛ける。正面の一着を右クリック：着る／戻す。ほかの一着を右クリック：正面へ回す。武装庫から 48 マス以内なら自動でつながる。近くに誰もいなければ、整備が最も必要な一着が正面へ回る', 'Шесть костюмов арсенала на одном барабане. ПКМ по переднему — надеть / вернуть; по другому — повернуть его вперёд. В 48 блоках от арсенала соединяется сам. Когда рядом никого нет, вперёд поворачивается тот, кому это нужнее')),
    'dock': (('停靠位', 'Wingman Dock', 'ドック', 'Док ведомого'), ('点着墙面放，高一点也行。僚机从这里出发，也回到这里：快到家时卡爪先张开，站稳后夹住靴子、托住后背。48 格内的武装库会自己给它分一套。用法和整备位一样',
        'Point at a wall, as high as you like. A Wingman starts here and comes home here: the jaws open before he arrives, then close on his boots, and a yoke holds his back. An Armory within 48 blocks gives it a suit by itself. It works like a suit bay',
        '壁面を指して置く。高い所でもよい。僚機はここから出て、ここへ戻る。到着前に爪が開き、立つと靴を挟んで背中を支える。48 マス以内の武装庫が自動で一式を割り当てる。使い方は整備ベイと同じ',
        'Наведитесь на стену, хоть на высоте. Ведомый вылетает отсюда и сюда возвращается: захваты раскрываются заранее, потом смыкаются на ботинках, а упор держит спину. Арсенал в 48 блоках сам даёт ему костюм. Работает как место для костюма')),
    'door': (('小门', 'Door', '小型扉', 'Дверь'), ('有人走近就开，走了就关。右键：一直开着 / 恢复自动。通红石也会开', 'Opens when somebody comes near and shuts behind him. Use: keep it open, or let it work by itself again. Redstone opens it too',
        '近づくと開き、離れると閉じる。右クリックで開けたまま／自動を切り替え。レッドストーンでも開く', 'Открывается, когда кто-то подходит, и закрывается за ним. ПКМ — держать открытой или вернуть авторежим. Редстоун тоже открывает')),
    'gate': (('主闸门', 'Main Gate', '主ゲート', 'Главные ворота'), ('8×8 的大门，过人、过机器、过僚机。用法和小门一样', 'A gate, 8 by 8, for people, machines and Wingmen. It works like the door',
        '8×8 の大扉。人も機械も僚機も通れる。使い方は小型扉と同じ', 'Ворота 8×8 для людей, машин и ведомых. Работают как дверь')),
    'sky': (('天门', 'Sky Gate', '天門', 'Небесные ворота'), ('会开的屋顶，一条宽 4 长 12，中间开 8 格。并排放会连成一扇。右键或通红石：开关。有人或僚机飞来会自己开', 'A roof that opens: a strip 4 wide and 12 long with a way of 8 in the middle. Strips side by side are one gate. Use it or power it to open and shut. It opens by itself for who flies through',
        '開く屋根。幅 4・長さ 12 で、中央の 8 マスが開く。並べると一枚になる。右クリックかレッドストーンで開閉。飛んで通る人や僚機には自動で開く', 'Крыша, которая открывается: полоса 4×12 с проходом в 8 блоков. Полосы рядом — одни ворота. ПКМ или редстоун — открыть и закрыть. Сама открывается тем, кто летит сквозь неё')),
    'landing': (('升降台', 'Lift Landing', '昇降台', 'Площадка лифта'), ('每层楼板上放一个，上下对齐，就是一部升降机。站在台上跳一下上楼，潜行下楼；右键没有台面的一层，把它叫过来', 'One in every floor, one above the other, are a lift. On the deck: jump to go up, sneak to go down. Use a landing without the deck to call it',
        '各階の床に縦にそろえて置くと昇降機になる。台の上でジャンプすると上へ、スニークで下へ。台がない階を右クリックすると呼べる', 'По одной на каждом этаже, друг над другом — это лифт. На платформе: прыжок — вверх, присесть — вниз. ПКМ по пустой площадке — вызвать')),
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
    'lattice.mio_icif.gate.self': ('自动：有人过来就开', 'By itself: it opens for who comes', '自動：近づくと開く', 'Авто: открывается, когда кто-то идёт'),
    'lattice.mio_icif.gate.held': ('一直开着', 'Kept open', '開けたまま', 'Держится открытой'),
    'lattice.mio_icif.gate.shut': ('关着：有人飞来就开', 'Shut: opens for who flies to it', '閉：飛んで近づくと開く', 'Закрыто: откроется, если подлететь'),
    'lattice.mio_icif.gate.powered': ('红石让它开着', 'Kept open by redstone', 'レッドストーンで開いている', 'Открыто редстоуном'),
    'lattice.mio_icif.gate.closed': ('只认主人和同队', 'For its owner and team only', '持ち主とチームだけ', 'Только для хозяина и команды'),
    'lattice.mio_icif.gate.hold': ('右键：一直开着', 'Use: keep it open', '右クリック：開けたままにする', 'ПКМ: держать открытой'),
    'lattice.mio_icif.gate.let': ('右键：恢复自动', 'Use: let it work by itself', '右クリック：自動に戻す', 'ПКМ: вернуть авторежим'),
    'lattice.mio_icif.gate.open': ('右键：打开', 'Use: open it', '右クリック：開く', 'ПКМ: открыть'),
    'lattice.mio_icif.gate.close': ('右键：关上', 'Use: shut it', '右クリック：閉じる', 'ПКМ: закрыть'),
    'message.mio_icif.gate.held': ('这扇门会一直开着', 'It stays open now', 'この扉は開いたままになる', 'Теперь она остаётся открытой'),
    'message.mio_icif.gate.self': ('恢复自动：有人过来就开', 'It works by itself again: it opens for who comes', '自動に戻した：近づくと開く', 'Снова авто: открывается, когда кто-то идёт'),
    'message.mio_icif.gate.powered': ('恢复自动；现在有红石信号，所以还开着', 'It works by itself again; redstone keeps it open now', '自動に戻した。今はレッドストーンで開いている', 'Снова авто; сейчас её держит редстоун'),
    'message.mio_icif.gate.signal': ('有红石信号，关不上', 'Redstone keeps it open', 'レッドストーンの信号で閉じられない', 'Редстоун не даёт закрыть'),
    'message.mio_icif.gate.closed': ('现在只给你和同队的人开', 'It opens for you and your team only', 'あなたとチームだけに開く', 'Теперь открывается только вам и вашей команде'),
    'message.mio_icif.gate.all': ('现在谁来都开', 'It opens for everybody', '誰にでも開く', 'Теперь открывается всем'),
    'message.mio_icif.gate.not_owner': ('这扇门只认主人和同队的人', 'It opens for its owner and his team only', 'この扉は持ち主とチームだけに開く', 'Открывается только хозяину и его команде'),
    'entity.mio_icif.bastion_lift': ('升降台', 'Lift', '昇降台', 'Лифт'),
    'message.mio_icif.magazine.none': ('48 格内没有你的武装库：先放一个，或用武装库遥控器连上', 'No Armory of yours within 48 blocks: put one down, or link one with the Armory Remote', '48 マス以内に自分の武装庫がない：置くか、武装リモコンでつなぐ', 'В 48 блоках нет вашего арсенала: поставьте его или свяжите пультом'),
    'message.mio_icif.magazine.linked': ('弹仓已连上武装库', 'The magazine is linked to your Armory', 'マガジンを武装庫につないだ', 'Барабан связан с арсеналом'),
    'message.mio_icif.magazine.elsewhere': ('%s 挂在别的整备位上', '%s hangs in another bay', '%s は別の整備ベイに掛かっている', '%s висит в другом доке'),
    'lattice.mio_icif.magazine.turn': ('右键：转到正面', 'Use: turn it to the front', '右クリック：正面へ回す', 'ПКМ: повернуть вперёд'),
    'lattice.mio_icif.magazine.link': ('右键：连上附近的武装库', 'Use: link the Armory near it', '右クリック：近くの武装庫につなぐ', 'ПКМ: связать с арсеналом рядом'),
    'message.mio_icif.landing.alone': ('只有这一层：在正上方或正下方再放一个升降台', 'This is the only landing: put another one right above or below', 'この階だけ。真上か真下にもう一つ置く', 'Площадка одна: поставьте ещё одну прямо над или под ней'),
    'message.mio_icif.landing.blocked': ('井道里有方块：%s %s %s', 'A block stands in the shaft: %s %s %s', '昇降路にブロックがある：%s %s %s', 'В шахте мешает блок: %s %s %s'),
    'message.mio_icif.landing.somebody': ('井道下面有人，先不下去', 'Somebody is in the shaft below: it stays', '下に誰かいるので動かさない', 'Внизу в шахте кто-то есть: лифт стоит'),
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
LAYER = dict(window='glass', walk='cutout', walk_lit='cutout', walk_open='cutout', walk_turn='cutout')
ITEMS = list(SHEETS) + list(MODULES) + list(DEVICES)
BLOCKS = ITEMS + RIFLED[1:]
LANGS = ('zh_cn', 'en_us', 'ja_jp', 'ru_ru')


def alike(path, old, new):
    """The workshop looks at all modules in one go, each at another place: the same module comes out a step or two different when there is one more of them. That is no change."""
    if path.endswith('.open'): return len(old) == len(new) and max((abs(a - b) for a, b in zip(old, new)), default=0) <= 6
    if not path.endswith('.png'): return False
    a, b = (Image.open(io.BytesIO(x)).convert('RGBA') for x in (old, new))
    return a.size == b.size and max(hi for lo, hi in ImageChops.difference(a, b).getextrema()) <= 8


def put(path, data):
    """Writes a file when it differs."""
    data = data if isinstance(data, bytes) else data.encode('utf-8')
    old = open(path, 'rb').read() if os.path.exists(path) else None
    if old == data or old and alike(path, old, data): return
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
    def device(n, rows, **key):      # sheets round what does the work
        recipe(f'bastion/{n}', {'type': 'minecraft:crafting_shaped', 'category': 'misc', 'key': {'H': {'tag': 'mio_icif:bastion_sheets'}, **{k: {'item': v} for k, v in key.items()}},
            'pattern': rows, 'result': {'count': 1, 'id': f'mio_icif:bastion/{n}'}}, '#mio_icif:bastion_sheets')
    device('door', ['HHH', 'HDH', 'HHH'], D='minecraft:iron_door')
    device('gate', ['HHH', 'DPD', 'HHH'], D='mio_icif:bastion/door', P='minecraft:piston')
    device('sky', ['HHH', 'TPT', 'HHH'], T='minecraft:iron_trapdoor', P='minecraft:piston')
    device('landing', ['HHH', 'TRT', 'HHH'], T='minecraft:iron_trapdoor', R='minecraft:powered_rail')
    device('dock', ['HHH', 'BCB', 'HHH'], C='mio_icif:bastion/cradle', B='minecraft:iron_bars')
    device('magazine', ['HHH', 'PCP', 'HHH'], C='mio_icif:bastion/cradle', P='minecraft:piston')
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
