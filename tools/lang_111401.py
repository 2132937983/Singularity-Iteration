#!/usr/bin/env python3
"""0.1.11.401 language values (en_us / zh_cn / ja_jp / ru_ru): the gauges, the blast furnaces, the barrel, the workbench.
A value per language; a language left out keeps its current value. Idempotent; keeps the line endings of each file. With
--check it only reports missing or different keys and removed keys that are still present.
Usage: lang_111401.py <repo root> [--check]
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


def v(en=None, zh=None, ja=None, ru=None):
    return {k: t for k, t in zip(LANGS, (en, zh, ja, ru)) if t is not None}


KEYS = {
    'gui.mio_icif.gauge.progress': v('Progress: %s', '进度：%s', '進捗：%s', 'Прогресс: %s'),
    'gui.mio_icif.gauge.heat': v('Heat: %s / %s HU', '热量：%s / %s HU', '熱量：%s / %s HU', 'Тепло: %s / %s HU'),
    'gui.mio_icif.gauge.idle': v('Idle', '待机', '待機中', 'Простаивает'),
    'gui.mio_icif.blast_furnace.needs_heat': v('Works only when the heat is full', '热量满后才能工作', '熱量が満タンになると動きます', 'Работает только при полном нагреве'),
    'gui.mio_icif.blast_furnace.no_heat': v('No heat', '没有热源', '熱源なし', 'Нет тепла'),
    'gui.mio_icif.blast_furnace.no_air': v('No air', '缺少空气', '空気不足', 'Нет воздуха'),
    'gui.mio_icif.industrial_workbench.clear': v('Clear the grid', '清空合成格', 'クラフト欄を空にする', 'Очистить сетку'),
    'gui.mio_icif.barrel.slot.raw': v('%s (beer) or %s (rum)', '%s（啤酒）或%s（朗姆酒）', '%s（ビール）または%s（ラム酒）', '%s (пиво) или %s (ром)'),
    'gui.mio_icif.barrel.empty': v('Empty', '酒桶是空的', '空です', 'Пусто'),
    'gui.mio_icif.barrel.beer': v('Beer · %s · %s%%', '啤酒 · %s · %s%%', 'ビール · %s · %s%%', 'Пиво · %s · %s%%'),
    'gui.mio_icif.barrel.rum': v('Rum · %s%%', '朗姆酒 · %s%%', 'ラム酒 · %s%%', 'Ром · %s%%'),
    'gui.mio_icif.barrel.stage.0': v('Brew', '酿造液', '仕込み', 'Сусло'),
    'gui.mio_icif.barrel.stage.1': v('Young beer', '新酒', '若いビール', 'Молодое пиво'),
    'gui.mio_icif.barrel.stage.2': v('Beer', '熟啤', 'ビール', 'Пиво'),
    'gui.mio_icif.barrel.stage.3': v('Ale', '麦酒', 'エール', 'Эль'),
    'gui.mio_icif.barrel.stage.4': v('Dragonblood', '龙血', 'ドラゴンブラッド', 'Драконья кровь'),
    'gui.mio_icif.barrel.stage.5': v('Black Stuff', '黑啤', '黒ビール', 'Тёмное пиво'),
}

REMOVE = ['message.mio_icif.barrel.' + k for k in ('empty', 'beer_brew', 'beer_fermenting', 'beer_ready', 'rum_fermenting', 'rum_ready')]


def main():
    bad = 0
    for lang in LANGS:
        path = os.path.join(LANG, lang + '.json')
        raw = open(path, 'rb').read()
        eol = '\r\n' if b'\r\n' in raw else '\n'
        data = json.loads(raw.decode('utf-8-sig'), object_pairs_hook=OrderedDict)
        mine = {k: t[lang] for k, t in KEYS.items() if lang in t}
        if CHECK:
            stray = [k for k, t in mine.items() if '%' in re.sub(r'%(?:\d+\$)?([A-Za-z%]|$)', '', t)]
            bad += len(stray)
            if stray:
                print(lang, 'stray %:', stray)
            wrong = [k for k, t in mine.items() if data.get(k) != t]
            left = [k for k in REMOVE if k in data]
            bad += len(wrong) + len(left)
            print(lang, 'missing or different:', len(wrong), wrong[:5], 'still present:', len(left), left)
            continue
        removed = sum(1 for k in REMOVE if data.pop(k, None) is not None)
        for key, t in mine.items():
            data[key] = t
        text = json.dumps(data, indent=2, ensure_ascii=False) + '\n'
        with open(path, 'wb') as f:
            f.write(text.replace('\n', eol).encode('utf-8'))
        print(lang, 'keys set:', len(mine), 'removed:', removed)
    if CHECK and bad:
        sys.exit(1)


if __name__ == '__main__':
    main()
