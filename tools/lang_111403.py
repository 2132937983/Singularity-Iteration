#!/usr/bin/env python3
"""0.1.11.403 language values (en_us / zh_cn / ja_jp / ru_ru): the sorter, the distributors.
A value per language; a language left out keeps its current value. Idempotent; keeps the line endings of each file. With
--check it only reports missing or different keys and removed keys that are still present.
Usage: lang_111403.py <repo root> [--check]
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
    'gui.mio_icif.sorter.make_default': v('Click: what no filter takes goes here', '点击：没有被过滤器选中的物品都送到这里', 'クリック：どのフィルターにも合わない物をここへ送る', 'Нажмите: всё, что не взял ни один фильтр, пойдёт сюда'),
    'gui.mio_icif.sorter.takes_items': v('Takes items', '可以接收物品', 'アイテムを受け取れる', 'Принимает предметы'),
    'gui.mio_icif.sorter.no_items': v('Takes no items', '不能接收物品', 'アイテムを受け取れない', 'Не принимает предметы'),
    'gui.mio_icif.distributor.first': v('First', '最先', '最初', 'Первая'),
    'gui.mio_icif.distributor.last': v('Last', '最后', '最後', 'Последняя'),
    'gui.mio_icif.distributor.front': v('The front: it only takes in', '正面：只进不出', '正面：搬入専用', 'Лицевая сторона: только приём'),
    'gui.mio_icif.fluid_distributor.distribute.desc': v('In at the front, out at the other sides', '从正面进，从其他面平均流出', '正面から入り、他の面へ均等に出る', 'Вход спереди, выход с других сторон'),
    'gui.mio_icif.fluid_distributor.concentrate.desc': v('In at the other sides, out at the front', '从其他面进，从正面流出', '他の面から入り、正面へ出る', 'Вход с других сторон, выход спереди'),
    'gui.mio_icif.side.down': v('D', '下', '下', '↓'),
    'gui.mio_icif.side.up': v('U', '上', '上', '↑'),
    'gui.mio_icif.side.north': v('N', '北', '北', 'С'),
    'gui.mio_icif.side.south': v('S', '南', '南', 'Ю'),
    'gui.mio_icif.side.west': v('W', '西', '西', 'З'),
    'gui.mio_icif.side.east': v('E', '东', '東', 'В'),
}

REMOVE = ['gui.mio_icif.sorter.whitelist']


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
