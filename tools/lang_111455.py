#!/usr/bin/env python3
"""0.1.11.455 language values (en_us / zh_cn / ja_jp / ru_ru): the texts that name the numbers and the running of the machines and
generators (slower instead of off on a short supply, more work after running on, the new outputs), and three new keys.
A value per language. Idempotent; keeps the line endings of each file. With --check it only reports missing or different keys.
Usage: lang_111455.py <repo root> [--check]
"""
import json
import os
import re
import sys
from collections import OrderedDict

ROOT = sys.argv[1] if len(sys.argv) > 1 else '.'
CHECK = '--check' in sys.argv[2:]
LANG = os.path.join(ROOT, 'src/main/resources/assets/mio_icif/lang')
LANGS = ('en_us', 'zh_cn', 'ja_jp', 'ru_ru')
KEYS = OrderedDict()
REMOVE = []


def put(prefix, table):
    for key, texts in table.items():
        assert len(texts) == 4, prefix + key
        KEYS[prefix + key] = dict(zip(LANGS, texts))


# ---------------------------------------------------------------- new keys
put('', {
    'problem.mio_icif.about.supply': ('the power supply is too weak', '外部供电不足', '外からの電力が足りない', 'внешнего питания не хватает'),
    'gui.mio_icif.process.lining_bonus': ('Hot lining: +%s%% work', '炉衬加成 +%s%%', '炉壁の熱で +%s%%', 'Горячая футеровка: +%s%% работы'),
    'spec.mio_icif.conversion_motor': ('Conversion from an electric kinetic generator', '电力动能发生机的转换比', '電気運動エネルギー発生器の変換比', 'Преобразование от электрического кинетического генератора'),
    'gui.mio_icif.why.about.electric_drive': ('an electric kinetic generator drives it', '由电力动能发生机带动', '電気運動エネルギー発生器が動かしている', 'его вращает электрический кинетический генератор'),
    'spec.mio_icif.conversion_engine': ('Conversion for advanced and kinetic Stirling engines', '给进阶斯特林和斯特林动能供热时的转换比', '高度スターリングとスターリング運動への変換比', 'Преобразование для продвинутого и кинетического Стирлинга'),
})

# ---------------------------------------------------------------- processing machines
put('gui.mio_icif.crop_scanner.tip.', {
    'oc_power': ('Power: ×%s (energy per job ×1.05 per card)', '功率：×%s（每张使单次任务能量 ×1.05）', '電力：×%s（1 枚ごとに 1 件のエネルギー ×1.05）',
                 'Мощность: ×%s (каждое умножает энергию одной задачи на 1.05)'),
    'slot_upgrade': ('Overclocker Upgrade: time ×0.7, power ×1.5 per card', '超频升级：每张时间 ×0.7、功率 ×1.5', 'オーバークロッカー：1 枚ごとに時間 ×0.7、電力 ×1.5',
                     'Улучшение «Разгон»: каждое ×0.7 к времени и ×1.5 к мощности'),
})
put('gui.mio_icif.process.', {
    'chamber': ('Lining %s °C', '炉衬 %s °C', '炉壁 %s °C', 'Футеровка %s °C'),
    'tip.hammer.2': (
        'It works at its rated speed at once. After running on for a while it does up to 25 %% more work at the same power.',
        '一开机就是额定速度。连续工作一段时间后，同样的功率最多多做 25%%。',
        '始めから定格の速さで動く。続けて動くと、同じ電力で最大 25 %% 多く処理する。',
        'Сразу работает с номинальной скоростью. При непрерывной работе та же мощность даёт до 25 %% больше.'),
    'tip.cyclone.2': (
        'The cyclone takes the fines away and sends the coarse part back (the circulating load), so nothing is overground: 25 %% less energy per item than the macerator.',
        '旋风分离器带走细粉，粗颗粒返回再磨（循环负荷），不会过磨，所以每件耗电比打粉机低 25%%。',
        'サイクロンが細粉を運び出し、粗い粒は戻して再粉砕する（循環負荷）。過粉砕しないので1個あたりの電力は粉砕機より 25 %% 少ない。',
        'Циклон уносит тонкую фракцию, крупную возвращает (циркуляционная нагрузка), поэтому нет переизмельчения: на 25 %% меньше энергии, чем у дробителя.'),
    'tip.cyclone.3': (
        'The rotor has inertia: +10 %% a second while working, −5 %% a second while idle. From rest it works at the rated speed; at full rotor speed the same power does 50 %% more work.',
        '转子有惯性：有活时每秒加速 10%%，没活时每秒减速 5%%。刚启动就是额定速度，转子满速时同样的功率多做 50%%。',
        'ローターには慣性がある：稼働中は毎秒 +10 %%、待機中は毎秒 −5 %%。始めから定格の速さで動き、全速では同じ電力で 50 %% 多く処理する。',
        'У ротора есть инерция: +10 %% в секунду при работе, −5 %% в секунду в простое. С места — номинальная скорость, на полных оборотах та же мощность даёт на 50 %% больше.'),
    'tip.hold.2': (
        'The next item then gets the full bonus at once. A redstone stop does not hold.',
        '下一件立刻有满速加成；被红石关闭时不保持。',
        '次の材料はすぐ全速の加算を受ける。レッドストーン停止中は保持しない。',
        'Следующий предмет сразу получает полную прибавку. При остановке красным камнем не держит.'),
    'tip.press.2': (
        'Time and power follow the recipe: soft blocks 65 ticks × 5 EU/t, dense plates 240 × 20, industrial diamond 360 × 30.',
        '每件的时间和功率按配方：软料 65 tick × 5 EU/t，致密板 240 tick × 20 EU/t，工业钻石 360 tick × 30 EU/t。',
        '時間と電力はレシピどおり：柔らかい材料 65 tick × 5 EU/t、高密度板 240 × 20、工業用ダイヤモンド 360 × 30。',
        'Время и мощность по рецепту: мягкие блоки 65 тиков × 5 EU/t, плотные пластины 240 × 20, технический алмаз 360 × 30.'),
    'tip.accumulator.1': (
        'Right: the accumulator. The pump charges it from the grid; full pressure, 32 MPa, holds about 20,000 EU. The red line marks the energy of one stroke.',
        '右边是蓄能器：油泵从电网充压，满压 32 MPa 约存 20,000 EU。红线标出一次冲压要用的能量。',
        '右はアキュムレーター：ポンプが電力網から充圧し、満圧 32 MPa で約 20,000 EU を蓄える。赤線は1回のストロークで使うエネルギー。',
        'Справа гидроаккумулятор: насос заряжает его из сети; полное давление 32 МПа хранит около 20 000 EU. Красная линия — энергия одного хода.'),
    'tip.accumulator.2': (
        'A stroke starts at once and takes a quarter of the recipe\'s time, four times the compressor\'s speed. At full pressure the same power does 50 %% more work.',
        '放入物料就开始冲压，一次用配方时间的四分之一，是压缩机的 4 倍速。满压时同样的功率多做 50%%。',
        '材料を入れるとすぐプレスし、1回はレシピ時間の4分の1で、圧縮機の4倍速。満圧では同じ電力で 50 %% 多く処理する。',
        'Ход начинается сразу и занимает четверть времени рецепта — вчетверо быстрее компрессора. При полном давлении та же мощность даёт на 50 %% больше.'),
    'tip.furnace.1': (
        'A resistance furnace from the front: heating coils above and below heat the item, and the lining stores heat. It warms by 10 °C a tick up to 1,100 °C while working; idle, it cools slowly (Newton\'s law).',
        '电阻炉正视图：上下两排电热丝加热物品，炉衬蓄热。工作时炉衬每 tick 升温 10 °C，最高 1,100 °C；不工作时按牛顿冷却慢慢降温。',
        '抵抗炉を正面から見た図：上下の電熱線がアイテムを加熱し、炉壁が熱を蓄える。稼働中は 1 tick に 10 °C、最高 1,100 °C まで上がり、止まるとゆっくり冷える（ニュートンの冷却）。',
        'Печь сопротивления спереди: нагреватели сверху и снизу греют предмет, футеровка запасает тепло. При работе +10 °C за тик до 1 100 °C, без работы медленно остывает (закон Ньютона).'),
    'tip.furnace.2': (
        'A cold furnace smelts at once: 70 ticks an item at 3 EU/t. With a hot lining the same power does up to 35 %% more work.',
        '冷炉也能立刻冶炼：70 tick 一件，3 EU/t。炉衬热了以后，同样的功率最多多做 35%%。',
        '冷えた炉でもすぐ精錬する：1個 70 tick、3 EU/t。炉壁が熱くなると、同じ電力で最大 35 %% 多く処理する。',
        'Холодная печь плавит сразу: 70 тиков на предмет при 3 EU/t. С горячей футеровкой та же мощность даёт до 35 %% больше.'),
    'tip.heat_hold.2': (
        'Holding only replaces the heat loss: about 6 EU/t at full heat, about 1.5 with a Thermal Retention Unit.',
        '保温只补散热：满温约 6 EU/t，装了保温单元约 1.5 EU/t。',
        '保温は放熱の分だけ：満温で約 6 EU/t、保温ユニット付きで約 1.5 EU/t。',
        'Удержание лишь восполняет теплопотери: около 6 EU/t при полном нагреве, около 1,5 с модулем теплоизоляции.'),
    'tip.induction.2': (
        'Up to 96 EU/t heats it from room temperature to 1,600 °C in about 20 seconds; the loss grows with the temperature, and an unheated furnace cools with a time constant of about 5 minutes.',
        '加热功率最高 96 EU/t，约 20 秒从室温升到 1,600 °C；散热与温度成正比，不加热时约 5 分钟降温（时间常数）。',
        '最大 96 EU/t で室温から 1,600 °C まで約 20 秒。放熱は温度に比例し、加熱しないと時定数約 5 分で冷える。',
        'До 96 EU/t нагревают её от комнатной до 1 600 °C примерно за 20 секунд; потери растут с температурой, без нагрева печь остывает с постоянной около 5 минут.'),
    'tip.induction.3': (
        'Smelting starts at once: 40 %% of full speed when cold, full speed at 1,600 °C. That is an item per lane every 10 ticks, for up to 15 EU/t more.',
        '放入物品就开始冶炼：冷炉是满速的 40%%，1,600 °C 满速。满速时两个槽位每 10 tick 各炼一件，另耗最多 15 EU/t。',
        'すぐ精錬が始まる：冷えた炉は全速の 40 %%、1,600 °C で全速。全速では2つのレーンでそれぞれ 10 tick ごとに1個、さらに最大 15 EU/t。',
        'Плавка начинается сразу: холодная печь даёт 40 %% скорости, при 1 600 °C — полную. Это предмет на дорожку каждые 10 тиков, плюс до 15 EU/t.'),
    'tip.centrifuge.3': (
        'The rotor has inertia: +10 %% a second while working, −5 %% a second while idle. At full rotor speed the same power does 50 %% more work. It heats only while it has something to process.',
        '转子有惯性：有活时每秒加速 10%%，没活时每秒减速 5%%。转子满速时同样的功率多做 50%%。只有有料时才加热。',
        'ローターには慣性がある：稼働中は毎秒 +10 %%、待機中は毎秒 −5 %%。全速では同じ電力で 50 %% 多く処理する。材料がある時だけ加熱する。',
        'У ротора есть инерция: +10 %% в секунду при работе, −5 %% в секунду в простое. На полных оборотах та же мощность даёт на 50 %% больше. Греет только при наличии загрузки.'),
    'tip.former.2': (
        'Time follows the recipe (60 to 240 ticks), at 10 EU/t (or the recipe\'s own power when it gives one).',
        '每件的时间按配方（60 到 240 tick），功率 10 EU/t（配方写了功率的按配方）。',
        '時間はレシピどおり（60〜240 tick）、10 EU/t（レシピに電力があればその値）。',
        'Время по рецепту (60–240 тиков), 10 EU/t (или мощность рецепта, если она указана).'),
    'tip.extractor.2': (
        'Each extraction runs the recipe\'s own time and power; a recipe without them runs 200 t at 2 EU/t.',
        '每次按配方写的工时和功率运行，没写的按 200 t × 2 EU/t。',
        'レシピに書かれた時間と電力で動く。書かれていなければ 200 t × 2 EU/t。',
        'Работает по времени и мощности рецепта; без них — 200 t × 2 EU/t.'),
})
put('gui.mio_icif.', {
    'polymerizer.tip.warmup': (
        'Running on: up to 50 %% more work after about 10 s, at the same draw; the bonus fades in about 20 s',
        '连续工作：约 10 秒后同样的耗电最多多做 50%%，停机约 20 秒后加成消失',
        '連続運転：約10秒で同じ消費のまま最大 50 %% 多く処理、停止後約20秒で元に戻る',
        'Непрерывная работа: примерно через 10 с до 50 %% больше при том же расходе; без работы прибавка уходит за 20 с'),
    'scanner.state.no_energy.hint': (
        'Full speed needs 256 EU a tick; with less it scans slower. The scan goes on when there is power.',
        '全速需要每 tick 256 EU，供电少时扫描变慢。恢复供电后继续扫描。',
        '全速には 1 tick に 256 EU が必要です。少ないと遅くなります。電力が戻るとスキャンを続けます。',
        'Для полной скорости нужно 256 EU за такт, при меньшем питании скан идёт медленнее. Он продолжится, когда появится энергия.'),
})
put('use.mio_icif.producer.', {
    'block_furnace_elc': ('Smelts furnace recipes with EU; faster once it is hot', '用电冶炼熔炉配方，炉子热了更快', 'かまどのレシピを電力で精錬する。温まると速くなる',
                          'Плавит по рецептам печи на EU; горячая работает быстрее'),
    'block_powder_advanced_elc': ('The Macerator recipes with less energy; faster at full rotor speed', '打粉机配方，更省电；转子转起来后更快', '粉砕機のレシピを省電力で処理する。ローターが全速になると速い',
                                  'Рецепты дробителя с меньшим расходом; на полных оборотах быстрее'),
})

# ---------------------------------------------------------------- generators
put('gui.mio_icif.engine.', {
    'state.warming': ('Warming up · a warm engine makes 10 %% more from its fuel', '暖机中 · 热起来后同样的燃料多发 10%%', '暖機中 · 温まると同じ燃料で 10%% 多く発電する',
                      'Прогрев · тёплый двигатель даёт на 10 %% больше с топлива'),
    'state.low_load': ('Low load · fuel per EU as at full load', '低负荷 · 每 EU 油耗与满负荷相当', '低負荷 · 1 EU あたりの燃料は全負荷と同じくらい', 'Малая нагрузка · расход на EU как при полной'),
    'tip.4': (
        'Fuel per EU is lowest near 80 %% load (8 %% less) and never more than at full load; a warm engine makes 10 %% more from its fuel.',
        '约 80%% 负荷时每 EU 最省油（省 8%%），其他负荷也不会比满负荷更费油；水温升上来后同样的燃料多发 10%%。',
        '1 EU あたりの燃料は負荷 80%% 付近で最少（8%% 減）、全負荷より増えることはない。温まったエンジンは同じ燃料で 10%% 多く発電する。',
        'Расход на EU минимален около 80 %% нагрузки (на 8 %% меньше) и не бывает выше, чем при полной; тёплый двигатель даёт на 10 %% больше.'),
    'tip.5': (
        'Efficiency 100 %% is the fuel value at full load, cold; near 80 %% load it reaches 108 %%, and about 119 %% when warm.',
        '效率 100%% 即冷机满负荷时的燃料值；约 80%% 负荷时可达 108%%，热机时约 119%%。',
        '効率 100%% は冷えたエンジンの全負荷時の燃料値。負荷 80%% 付近で 108%%、温まると約 119%% に達する。',
        'КПД 100 %% — ценность топлива при полной нагрузке на холодную; около 80 %% — до 108 %%, на тёплом двигателе около 119 %%.'),
})
put('gui.mio_icif.', {
    'thermal.tip.fuel2': (
        'The fuel burns at the same speed hot or cold: a cold furnace makes 16 EU/t from it, a hot one 20 EU/t.',
        '炉子冷热都按同样的速度烧燃料：冷炉 16 EU/t，热炉 20 EU/t。',
        '燃料の減る速さは炉温によらず同じです。冷えた炉は 16 EU/t、熱い炉は 20 EU/t です。',
        'Топливо горит с одной скоростью: холодная топка даёт 16 EU/t, горячая — 20 EU/t.'),
    'stirling.state.warming': ('Warming up · a cold heater converts a little less', '暖机中 · 加热头未热，转换率略低', '暖機中 · 冷えたヘッドは変換がやや少ない', 'Прогрев · холодный нагреватель даёт чуть меньше'),
    'stirling.tip2': (
        'The heater gets hotter with more heat flowing (650 °C at the rated flow); a cold or lightly loaded engine still makes at least 90 %% of its rating per HU.',
        '热流越大加热头越热（额定热流时 650 °C）；冷机或轻载时每 HU 的产出也不低于额定的 90%%。',
        '熱流が多いほど加熱ヘッドは熱くなる（定格で 650 °C）。冷えたエンジンや低負荷でも 1 HU あたりの出力は定格の 90%% 以上。',
        'Чем больше поток тепла, тем горячее нагреватель (650 °C при номинале); холодный или малонагруженный двигатель даёт на HU не меньше 90 %% номинала.'),
    'water.gen_tank': ('Tank %s / %s mB → 6 EU/t at 1 mB/t', '水罐 %s / %s mB → 6 EU/t，每 tick 1 mB', 'タンク %s / %s mB → 6 EU/t、1 mB/t', 'Бак %s / %s mB → 6 EU/t при 1 mB/t'),
    'water.gen_tip2': (
        'Water in the tank (buckets or pipes) gives 6 EU/t more, using 1 mB a tick.',
        '水罐里的水（水桶或管道）再给 6 EU/t，每 tick 用 1 mB。',
        'タンクの水（バケツか配管）でさらに 6 EU/t、1 tick に 1 mB 使う。',
        'Вода в баке (вёдра или трубы) даёт ещё 6 EU/t, расходуя 1 mB за тик.'),
    'geo.line_tank': ('Tank %s / %s mB → 30 EU/t · stored %s / %s EU', '岩浆罐 %s / %s mB → 30 EU/t · 储电 %s / %s EU', 'タンク %s / %s mB → 30 EU/t · 蓄電 %s / %s EU', 'Бак %s / %s mB → 30 EU/t · заряд %s / %s EU'),
    'geo.tip1': (
        'Lava within 2 blocks heats it: touching a face 1.5 EU/t, further 0.75; flowing lava counts half.',
        '2 格内的岩浆给它热：紧贴一面的 1.5 EU/t，更远的 0.75；流动的岩浆减半。',
        '2 ブロック以内の溶岩が熱を与える：面に接するもの 1.5 EU/t、それより遠いもの 0.75、流れる溶岩は半分。',
        'Лава в пределах 2 блоков греет его: касающаяся грани 1,5 EU/t, дальше 0,75; текущая — вдвое меньше.'),
    'geo.tip2': (
        'Deeper is hotter: ×1 at Y 64 and above, ×2 at Y -64; ×1.5 in the Nether; at most 18 EU/t from the lava around.',
        '越深越热：Y 64 以上 ×1，Y -64 为 ×2；下界 ×1.5；周围岩浆最多 18 EU/t。',
        '深いほど熱い：Y 64 以上 ×1、Y -64 で ×2、ネザー ×1.5。周囲の溶岩は最大 18 EU/t。',
        'Чем глубже, тем горячее: ×1 на Y 64 и выше, ×2 на Y -64; ×1,5 в Незере; от лавы вокруг до 18 EU/t.'),
    'geo.tip3': (
        'Lava in the tank (buckets, cells, pipes) gives 30 EU/t at 15 EU per mB.',
        '罐里的岩浆（桶、单元、管道）给 30 EU/t，每 mB 15 EU。',
        'タンクの溶岩（バケツ・セル・配管）で 30 EU/t、1 mB あたり 15 EU。',
        'Лава в баке (вёдра, капсулы, трубы) даёт 30 EU/t, 15 EU на mB.'),
    'incinerator.line_chamber': ('Chamber %s °C · efficiency %s · 150%% at 850 °C', '炉膛 %s °C · 效率 %s · 850 °C 时 150%%', '炉内 %s °C · 効率 %s · 850 °C で 150%%', 'Топка %s °C · КПД %s · 150%% при 850 °C'),
    'incinerator.line_fuel': ('Fuel %s ticks · %s EU a tick cold, half more at 850 °C · range %s', '燃料 %s tick · 冷炉每 tick %s EU，850 °C 多一半 · 范围 %s', '燃料 %s tick · 冷えた炉で 1 tick %s EU、850 °C で 1.5 倍 · 範囲 %s',
                              'Топливо %s тиков · %s EU за тик, при 850 °C в 1,5 раза больше · радиус %s'),
    'incinerator.state.igniting': ('Running cold · more power above 300 °C', '冷炉运行 · 超过 300 °C 后发电更多', '低温運転 · 300 °C を超えると発電が増える', 'Холодная топка · выше 300 °C мощность растёт'),
    'incinerator.state.warming': ('Warming up · the most power at 850 °C', '升温中 · 850 °C 时发电最多', '昇温中 · 850 °C で発電が最大', 'Прогрев · больше всего при 850 °C'),
    'incinerator.tip2': (
        'Power follows the chamber: the base output up to 300 °C, 1.5 times as much at 850 °C. Orange marks: burning items; grey: others.',
        '发电随炉温：300 °C 以下为基础输出，850 °C 时为 1.5 倍。橙色记号是可燃物，灰色是不可燃物。',
        '発電は炉温に従う：300 °C までは基本出力、850 °C で 1.5 倍。橙の印は燃えるもの、灰色はそれ以外。',
        'Мощность следует за топкой: до 300 °C базовая, при 850 °C в 1,5 раза больше. Оранжевые метки — горючее, серые — прочее.'),
    'rtg.heat_tip': (
        'The pellets give heat (3 to 96 HU/t) to the machine on the front face; they never run out.',
        '靶丸把热（3～96 HU/t）给正面的机器；靶丸不会耗尽。',
        'ペレットは正面の機械に熱（3〜96 HU/t）を渡す。ペレットは尽きない。',
        'Таблетки отдают тепло (3–96 HU/t) машине спереди; они не истощаются.'),
    'steam.tip.boiler2': (
        'Below 374 °C it makes steam, above it superheated steam. The thermostat stops the heat 20 °C above the boiling point; past 500 °C it would explode.',
        '374 °C 以下产蒸汽，以上产过热蒸汽。比沸点高 20 °C 时恒温器停止取热；超过 500 °C 才会爆炸。',
        '374 °C 未満で蒸気、以上で過熱蒸気。沸点より 20 °C 高いとサーモスタットが受熱を止める。500 °C を超えると爆発する。',
        'Ниже 374 °C даёт пар, выше — перегретый. Термостат прекращает нагрев на 20 °C выше точки кипения; выше 500 °C был бы взрыв.'),
    'shaft.tip1': (
        'Takes KU from the machine on its front and turns it into EU. KU from an electric motor gives 0.24 EU each.',
        '从正面的机器取 KU 并转为 EU。电动马达产生的 KU 每个只换 0.24 EU。',
        '正面の機械から KU を取り EU に変える。電気モーターの KU は 1 KU あたり 0.24 EU。',
        'Берёт KU у машины спереди и превращает в EU. KU от электромотора даёт по 0,24 EU.'),
    'wind.tip.height': (
        'Output = weather × wind × (effective height − start) / 300; effective height = Y − obstacles around it',
        '出力 = 天气 × 风力 × (有效高度 − 起点) / 300；有效高度 = Y − 周围障碍数',
        '出力 = 天気 × 風力 × (有効高度 − 起点) / 300。有効高度 = Y − 周囲の障害数',
        'Выход = погода × ветер × (эфф. высота − старт) / 300; эфф. высота = Y − помехи вокруг'),
})
put('structure.mio_icif.steam_tunnel.', {
    'power_port': (
        'Power port: up to 4,960 EU/t with rotors (superheated steam: about 10,160), as HV packets (512 EU)',
        '电力端口：装满转子时最多 4,960 EU/t（过热蒸汽约 10,160），HV 数据包（512 EU）',
        '電力ポート：ローター込みで最大 4,960 EU/t（過熱蒸気で約 10,160）、HV パケット（512 EU）',
        'Энергетический порт: до 4 960 EU/t с роторами (на перегретом паре около 10 160), пакетами HV (512 EU)'),
    'note.output': (
        '1,024 mB of steam make 640 EU (each rotor adds 40 to 200), up to 4 times a tick; 12,500 EU buffer',
        '每 1,024 mB 蒸汽产生 640 EU（每个转子另加 40～200），每 tick 最多 4 次；缓存 12,500 EU',
        '蒸気 1,024 mB で 640 EU（ローター 1 個ごとに 40～200 増える）、1 tick に最大 4 回。バッファ 12,500 EU',
        '1 024 mB пара дают 640 EU (каждый ротор добавляет от 40 до 200), до 4 раз за тик; буфер 12 500 EU'),
})
put('jei.mio_icif.reactor_layout.', {
    'steam_model': (
        'Steam Reactor: unlimited water and steam room; the EU/t is an estimate for steam turbines without a Condenser.',
        '蒸汽反应堆：水与蒸汽空间不限；EU/t 按没有冷凝机的蒸汽涡轮发电机估算。',
        '蒸気原子炉: 水と蒸気の空きは無制限。EU/t は凝縮器のない蒸気タービン発電機での見積もり。',
        'Паровой реактор: неограниченный запас воды и место для пара; EU/t — оценка для паровых турбин без конденсатора.'),
})


def main():
    bad = 0
    for lang in LANGS:
        path = os.path.join(LANG, lang + '.json')
        raw = open(path, 'rb').read()
        eol = '\r\n' if b'\r\n' in raw else '\n'
        data = json.loads(raw.decode('utf-8-sig'), object_pairs_hook=OrderedDict)
        mine = {k: t[lang] for k, t in KEYS.items()}
        gone = [k for k in data if k in REMOVE]
        if CHECK:
            shape = [k for k, t in KEYS.items() if sorted(re.findall(r'%(?:\d+\$)?s', t[lang])) != sorted(re.findall(r'%(?:\d+\$)?s', t['en_us']))]
            wrong = [k for k, t in mine.items() if data.get(k) != t]
            bad += len(wrong) + len(gone) + len(shape)
            print(lang, 'missing or different:', len(wrong), wrong[:5], 'still present:', len(gone), gone[:5], 'other arguments:', shape)
            continue
        for k in gone:
            del data[k]
        data.update(mine)
        text = json.dumps(data, indent=2, ensure_ascii=False) + '\n'
        with open(path, 'wb') as f:
            f.write(text.replace('\n', eol).encode('utf-8'))
        print(lang, 'keys set:', len(mine), 'removed:', len(gone))
    if CHECK and bad:
        sys.exit(1)


if __name__ == '__main__':
    main()
