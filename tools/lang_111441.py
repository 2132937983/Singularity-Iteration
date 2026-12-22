#!/usr/bin/env python3
"""0.1.11.441 language values (en_us / zh_cn / ja_jp / ru_ru): one price for each item (written, or by its cheapest recipe), no
minimum and no saved prices.
A value per language; a language left out keeps its current value. Idempotent; keeps the line endings of each file. With
--check it only reports missing or different keys and removed keys that are still present.
Usage: lang_111441.py <repo root> [--check]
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
    'gui.mio_icif.scanner.hardening': v('Hardens in water', '遇水凝固', '水で固まる', 'Твердеет в воде'),
    'gui.mio_icif.scanner.why.fixed': v('The written price of a raw material. It is not split further.', '原料的固定价格，写在价格表里，不再往下拆分。', '価格表にある原料の固定価格です。これ以上は分けて表示しません。', 'Постоянная цена сырья из списка цен. Дальше она не делится.'),
    'gui.mio_icif.scanner.why.same_material': v('No recipe gives a price, so the lowest price of the same material counts.', '没有可用的配方，按同种材料中最低的价格计算。', '使えるレシピがないため、同じ素材の最も安い価格を使います。', 'Рецепты не дают цены, поэтому взята наименьшая цена того же материала.'),
    'gui.mio_icif.scanner.why.denied': v('A price list forbids copies of this item.', '价格表禁止复制这种物品。', '価格表で複製が禁止されています。', 'Список цен запрещает копировать этот предмет.'),
    'command.mio_icif.uu_scanner.price': v('%1$s: %2$s mB. %3$s', '%1$s：%2$s mB。%3$s', '%1$s：%2$s mB。%3$s', '%1$s: %2$s mB. %3$s'),
    'command.mio_icif.uu_scanner.none': v('%1$s cannot be copied. %2$s', '%1$s 不能复制。%2$s', '%1$s は複製できません。%2$s', '%1$s нельзя копировать. %2$s'),
}

REMOVE = [
    'gui.mio_icif.scanner.now',
    'gui.mio_icif.scanner.now.hint',
    'gui.mio_icif.scanner.recipe_cost',
    'gui.mio_icif.scanner.minimum',
    'gui.mio_icif.scanner.why.minimum',
    'gui.mio_icif.scanner.why.saved',
    'gui.mio_icif.scanner.source.recipe',
    'gui.mio_icif.scanner.source.estimate',
    'command.mio_icif.uu_scanner.published',
    'command.mio_icif.uu_scanner.saved',
    'command.mio_icif.uu_scanner.would',
    'command.mio_icif.uu_scanner.excluded',
    'command.mio_icif.uu_scanner.forgot',
    'command.mio_icif.uu_scanner.not_saved',
]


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
