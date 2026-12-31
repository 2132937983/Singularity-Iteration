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
REMOVE = []


def put(prefix, table):
    for key, texts in table.items():
        assert len(texts) == 4, prefix + key
        KEYS[prefix + key] = dict(zip(LANGS, texts))


# ---------------------------------------------------------------- the running figures (RunPanel)
put('gui.mio_icif.run.', {
    'power': ('%s / %s EU/t', '%s / %s EU/t', '%s / %s EU/t', '%s / %s EU/t'),
    'sent': ('%s / %s EU/t', '%s / %s EU/t', '%s / %s EU/t', '%s / %s EU/t'),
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
