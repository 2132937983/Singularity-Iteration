#!/usr/bin/env python3
"""0.1.11.455 language values of the new windows (en_us / zh_cn / ja_jp / ru_ru): the running figures, the machine pictures, the
dispatch of the energy terminal, the upgrade preview. A value per language. Idempotent; keeps the line endings of each file.
With --check it only reports missing or different keys.
Usage: lang_111455_ui.py <repo root> [--check]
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
# no code asks for these since 0.1.11.455
REMOVE = ['gui.mio_icif.grid_panel.dispatch.0', 'gui.mio_icif.grid_panel.dispatch.1', 'gui.mio_icif.grid_panel.dispatch.2',
          'gui.mio_icif.grid_panel.of_capacity', 'gui.mio_icif.grid_panel.critical_demand', 'gui.mio_icif.overclock.ticks',
          'gui.mio_icif.overclock.parallel', 'gui.mio_icif.overclock.power', 'gui.mio_icif.process.needs_temperature',
          'spec.mio_icif.start_temperature', 'gui.mio_icif.run.sent']


def put(prefix, table):
    for key, texts in table.items():
        assert len(texts) == 4, prefix + key
        KEYS[prefix + key] = dict(zip(LANGS, texts))


# ---------------------------------------------------------------- after the independent review
put('gui.mio_icif.grid_panel.', {
    'idle': ('%s cables asleep', '%s 根导线不在运行', '%s 本のケーブルが停止中', 'Кабелей не работает: %s'),
    'idle_tip': ('These cables are in chunks that do not run: the line is cut there.', '这些导线所在的区块没有运行，线路在那里断开。',
                 'これらのケーブルは動作していないチャンクにあり、線路はそこで切れている。', 'Эти кабели в чанках, которые не работают: линия там прервана.'),
})
put('spec.mio_icif.', {
    'conversion_boiler': ('Conversion for a Steam Generator', '给蒸汽机供热时的转换比', '蒸気発生器に熱を送るときの変換比', 'Преобразование для парового генератора'),
})

# ---------------------------------------------------------------- the running figures (RunPanel)
put('gui.mio_icif.run.', {
    'power': ('%s / %s EU/t', '%s / %s EU/t', '%s / %s EU/t', '%s / %s EU/t'),
    'left': ('%s left', '剩 %s', '残り %s', 'ещё %s'),
    'fuel': ('lasts %s', '还能用 %s', 'あと %s 使える', 'хватит на %s'),
    'until_full': ('full in %s', '%s 后充满', '%s で満充電', 'полный через %s'),
    'until_empty': ('empty in %s', '%s 后放空', '%s で空', 'пустой через %s'),
    'each': ('%s EU each', '每次 %s EU', '1 回 %s EU', 'по %s EU'),
    'rate': ('%s / min', '每分 %s 次', '毎分 %s 回', '%s в мин'),
    'row': ('%s: %s', '%s：%s', '%s：%s', '%s: %s'),
    'load': ('Load', '当前工作负载', '現在の負荷', 'Нагрузка'),
    'output': ('Output', '当前出力', '現在の出力', 'Выработка'),
    'fill': ('Charge', '电量', '充電量', 'Заряд'),
    'input': ('Power in', '实际输入', '実際の入力', 'Получает'),
    'made': ('Makes', '实际发电', '実際の発電', 'Вырабатывает'),
    'net': ('Net charge', '净充电', '正味の充電', 'Чистый заряд'),
    'rated': ('Full power', '额定功率', '定格', 'Полная мощность'),
    'delivered': ('Sent to the grid', '实际送出', '送り出した電力', 'Отдано в сеть'),
    'limit': ('Held back by: %s', '限制：%s', '制限：%s', 'Ограничено: %s'),
    'time': ('Time left', '预计剩余', '残り時間', 'Осталось'),
    'fuel_time': ('What it holds lasts', '存料还能用', '手持ちで動く時間', 'Запаса хватит на'),
    'full_time': ('Full in', '充满还要', '満充電まで', 'Полный через'),
    'empty_time': ('Lasts', '还能供电', '供給できる時間', 'Хватит на'),
    'per_operation': ('One operation', '每次耗电', '1 回の消費', 'За операцию'),
    'per_minute': ('Operations a minute', '每分钟次数', '毎分の回数', 'Операций в минуту'),
    'momentum': ('Running on', '连续运转加成', '連続運転の上乗せ', 'Прибавка за непрерывную работу'),
    'momentum.more': ('It grows while the machine works and fades slowly while it stands.', '机器连续工作时增长，停下后慢慢减少。', '運転を続けると増え、止まるとゆっくり減る。', 'Растёт при работе, медленно уходит в простое.'),
    'operations': ('Operations so far', '累计次数', '累計の回数', 'Всего операций'),
    'total': ('Energy so far', '累计电量', '累計の電力', 'Всего энергии'),
})

# ---------------------------------------------------------------- the machines that make power
put('gui.mio_icif.engine.', {
    'use': ('Uses %s mB/t', '油耗 %s mB/t', '消費 %s mB/t', 'Расход %s мВ/т'),
})
put('gui.mio_icif.blast_furnace.', {
    'air_line': ('Air %s mB', '空气 %s mB', '空気 %s mB', 'Воздух %s мВ'),
})
put('gui.mio_icif.incinerator.', {
    'line_burn': ('%s EU/t cold → %s at 850 °C · range %s', '冷炉 %s EU/t → 850 °C 时 %s · 范围 %s', '冷えた炉 %s EU/t → 850 °C で %s · 範囲 %s', '%s EU/t в холодной топке → %s при 850 °C · радиус %s'),
})

# ---------------------------------------------------------------- the grid control centre
put('gui.mio_icif.grid_panel.', {
    'order.0': ('Order: fuel first, storage last', '次序：先燃料，后储能', '順序：燃料が先、蓄電が後', 'Порядок: топливо, затем запас'),
    'order.1': ('Order: storage first, saves fuel', '次序：先储能，省燃料', '順序：蓄電が先、燃料を節約', 'Порядок: сначала запас'),
    'order.2': ('Order: generators in turn', '次序：发电机轮流', '順序：発電機を順番に', 'Порядок: по очереди'),
    'order.3': ('Order: smart', '次序：智能调度', '順序：スマート', 'Порядок: умный'),
    'order.server': ('%s (server)', '%s（服务器默认）', '%s（サーバー既定）', '%s (сервер)'),
    'order.0.tip': ('Sun, wind and heat first, then fuel, then storage. Fuel also charges the storage until it is full.',
        '先用太阳能、风力等不耗燃料的电，再用燃料，最后用储能。燃料发的电也会把储能充满。',
        '太陽光や風力など燃料の要らない電力、燃料、蓄電の順に使う。燃料の電力も蓄電が満ちるまで充電に回る。',
        'Сначала солнце, ветер и тепло, затем топливо, в конце запас. Топливо заряжает запас до конца.'),
    'order.1.tip': ('Sun, wind and heat first, then storage, then fuel. Fuel never charges the storage.',
        '先用不耗燃料的电，再用储能，最后才烧燃料。燃料发的电不给储能充电。',
        '燃料の要らない電力、蓄電、燃料の順に使う。燃料の電力は蓄電に回らない。',
        'Сначала солнце, ветер и тепло, затем запас, в конце топливо. Топливо не заряжает запас.'),
    'order.2.tip': ('All generators serve in turn, then the storage.', '所有发电机轮流供电，之后才用储能。', 'すべての発電機が順番に供給し、その後に蓄電を使う。', 'Все генераторы по очереди, затем запас.'),
    'order.3.tip': ('Sun, wind and heat first. Storage above the reserve comes next and fuel after it; below the reserve fuel comes first and charges the storage up to the reserve only.',
        '先用不耗燃料的电。储能高于储备线时先用储能、再烧燃料；低于储备线时先烧燃料，并且只把储能充到储备线，剩下的空间留给太阳能和风力。',
        '燃料の要らない電力を先に使う。蓄電が予備ラインより上なら蓄電、次に燃料。下なら燃料を先に使い、予備ラインまでだけ充電する。',
        'Сначала солнце, ветер и тепло. Запас выше резерва идёт раньше топлива; ниже резерва топливо идёт первым и заряжает запас только до резерва.'),
    'reserve': ('Reserve %s%%', '储备 %s%%', '予備 %s%%', 'Резерв %s%%'),
    'reserve_tip': ('Fuel keeps the storage at %s%%. Click: more, right click: less.', '燃料把储能保持在 %s%%。左键加，右键减。',
        '燃料で蓄電を %s%% に保つ。左クリックで増やし、右クリックで減らす。', 'Топливо держит запас на %s%%. Щелчок — больше, правый — меньше.'),
    'of_available': ('can %s · built %s', '可用 %s · 装机 %s', '可能 %s · 設備 %s', 'может %s · всего %s'),
    'generation_tip': ('Sending %s · could send now %s · installed %s', '正在发 %s · 现在最多能发 %s · 装机 %s', '送電中 %s · いま出せる %s · 設備容量 %s', 'Отдают %s · могут сейчас %s · установлено %s'),
    'full_in': ('full in %s', '%s 后充满', '%s で満充電', 'полный через %s'),
    'locate': ('%s · click to mark it in the world', '%s · 点击后在世界里标出来', '%s · クリックでワールドに表示', '%s · щелчок отметит место в мире'),
    'old': ('last read %s ago', '%s 前的数据', '%s 前の値', 'данные %s назад'),
    'old_tip': ('The terminal has sent nothing since then: its chunk may be asleep.', '终端之后没有再发来数据，它所在的区块可能没有运行。', 'それ以降、端末からの更新がない。端末のチャンクが動いていない可能性がある。', 'С тех пор терминал ничего не прислал: его чанк может не работать.'),
    'edges': ('%s cable ends unloaded', '%s 处导线通向未加载区块', '%s か所が未読込', 'не загружено концов: %s'),
    'edges_tip': ('Cables lead into chunks that are not loaded. What lies there is not in these figures.', '有导线通向未加载的区块，那边的设备没有算进这些数字。', '読み込まれていないチャンクへ導線が続いている。その先の機器はこの数値に含まれない。', 'Кабели уходят в незагруженные чанки. То, что там стоит, в этих числах не учтено.'),
    'cut': ('partly read', '只读了一部分', '一部のみ', 'прочитано частично'),
    'cut_tip': ('The network is larger than the terminal reads. The figures are of the part it has read.', '电网比终端能读的范围大，这些数字只是读到的那部分。', '電力網が端末の読める範囲より大きい。数値は読めた部分のもの。', 'Сеть больше, чем читает терминал. Числа только о прочитанной части.'),
    'verdict.nothing': ('No device on this network yet', '这个电网还没有设备', 'この電力網にはまだ機器がない', 'В этой сети пока нет устройств'),
    'verdict.open': ('The line is open: a breaker, a fuse or a switch', '线路断开：断路器、保险丝或开关断开了', '線路が切れている：遮断器・ヒューズ・スイッチ', 'Линия разомкнута: автомат, предохранитель или выключатель'),
    'verdict.fault': ('%s machines without power: %s', '%s 台机器没电：%s', '%s 台が停電：%s', 'Без питания машин: %s. %s'),
    'verdict.held': ('Machines miss %s although the generators have more: %s', '机器还差 %s，发电机却有余量：%s', '機械は %s 不足、発電機には余裕がある：%s', 'Машинам не хватает %s, хотя генераторы могут больше: %s'),
    'verdict.short': ('Not enough generation: %s short', '发电不够：还差 %s', '発電が足りない：%s 不足', 'Мало выработки: не хватает %s'),
    'verdict.draining': ('All supplied, storage gives %s of it', '供电充足，其中 %s 来自储能', 'すべて供給中、うち %s は蓄電から', 'Всем хватает, %s даёт запас'),
    'verdict.charging': ('All supplied, storage takes %s, full in %s', '供电充足，储能正在充入 %s，%s 后充满', 'すべて供給中、%s を充電、%s で満充電', 'Всем хватает, запас берёт %s, полный через %s'),
    'verdict.steady': ('All supplied, %s to spare', '供电充足，还有 %s 余量', 'すべて供給中、余力 %s', 'Всем хватает, в запасе %s'),
    'verdict.lasts': ('storage lasts %s', '储能还能撑 %s', '蓄電はあと %s', 'запаса хватит на %s'),
})

# ---------------------------------------------------------------- what an upgrade would change
put('gui.mio_icif.plan.', {
    'more': ('With %s more overclockers:', '再放入 %s 个超频升级后：', 'オーバークロッカーをあと %s 個入れると：', 'Ещё ускорителей: %s. Тогда:'),
    'time': ('One operation: %s', '每次加工：%s', '1 回の加工：%s', 'Одна операция: %s'),
    'rate': ('Output: %s a minute', '产量：每分 %s 次', '生産：毎分 %s 回', 'Выход: %s в минуту'),
    'power': ('Power: %s EU/t', '功率：%s EU/t', '電力：%s EU/t', 'Мощность: %s EU/t'),
    'each': ('Energy of one operation: %s EU', '每次耗电：%s EU', '1 回の消費：%s EU', 'За операцию: %s EU'),
    'supply.ok': ('Supply: enough, the generators can give %s EU/t', '供电：够用，发电机能供 %s EU/t', '供給：足りる。発電機は %s EU/t まで出せる', 'Питание: хватает, генераторы дают %s EU/t'),
    'supply.stored': ('Supply: the generators can give %s EU/t, the other %s come out of the storage', '供电：发电机能供 %s EU/t，另外 %s 由储能补上',
        '供給：発電機は %s EU/t、残り %s は蓄電から', 'Питание: генераторы дают %s EU/t, ещё %s из запаса'),
    'supply.short': ('Bottleneck: only %s EU/t arrive, so the output goes from %s to %s a minute', '瓶颈在供电：只有 %s EU/t，实际产量每分 %s → %s 次',
        '電力がネック：%s EU/t しか届かず、生産は毎分 %s → %s 回', 'Узкое место: приходит лишь %s EU/t, выход с %s до %s в минуту'),
    'supply.worse': ('Bottleneck: with only %s EU/t the output falls from %s to %s a minute. Add power first', '瓶颈在供电：只有 %s EU/t，产量反而从每分 %s 次降到 %s 次，先加发电',
        '電力がネック：%s EU/t では生産が毎分 %s 回から %s 回に落ちる。先に発電を増やす', 'Узкое место: при %s EU/t выход упадёт с %s до %s в минуту. Сначала добавьте энергии'),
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
