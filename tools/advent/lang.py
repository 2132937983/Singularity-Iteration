#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
"""Language keys of PROJECT ASCENSION (0.1.11.463 on). Idempotent; keeps line ends. usage: lang.py [--check]"""
import json, pathlib, re, sys

LANG = pathlib.Path(__file__).resolve().parents[2] / 'src/main/resources/assets/mio_icif/lang'
# key it stands after -> key -> (en_us, zh_cn, ja_jp, ru_ru); a text of None keeps what is there
KEYS = {
    'mio_icif.configuration.visor_boot.tooltip': {
        'mio_icif.configuration.suit_up_style': ('Suit-up style', '着装方式', 'スーツ装着スタイル', 'Стиль надевания костюма'),
        'mio_icif.configuration.suit_up_style.tooltip': (
            'How a called suit closes round you. ADAPTIVE: as the moment allows, long in peace, short in a fight, at once in danger. COMPLETE, STANDARD, QUICK: always so. MINIMAL: each piece comes as one. Your armor protects you the same with each of them.',
            '召唤来的战甲怎样合到身上。ADAPTIVE：看情况，平时从容，战斗中缩短，危急时立刻完成。COMPLETE、STANDARD、QUICK：固定用完整、标准、快速。MINIMAL：每件整体到位。无论选哪种，防护都一样。',
            '呼び出したスーツの閉じ方。ADAPTIVE：状況に応じて、平時はゆっくり、戦闘中は短く、危険時は即座に。COMPLETE、STANDARD、QUICK：常にその長さ。MINIMAL：各部位がひとまとまりで届きます。どれを選んでも防御は同じです。',
            'Как вызванный костюм смыкается на вас. ADAPTIVE: по обстановке — долго в покое, коротко в бою, сразу в опасности. COMPLETE, STANDARD, QUICK: всегда так. MINIMAL: каждая часть приходит целиком. Защита во всех случаях одинакова.'),
    },
}
ORDER = ('en_us', 'zh_cn', 'ja_jp', 'ru_ru')


def main():
    check, bad = '--check' in sys.argv, []
    for n, lang in enumerate(ORDER):
        path = LANG / f'{lang}.json'
        raw = path.read_bytes().decode('utf-8')
        nl, text = '\r\n' if '\r\n' in raw else '\n', raw
        for anchor, keys in KEYS.items():
            after = anchor
            for key, texts in keys.items():
                value = texts[n]
                line = f'  {json.dumps(key)}: {json.dumps(value, ensure_ascii=False)}'
                have = re.search(r'^  ' + re.escape(json.dumps(key)) + r': ("(?:[^"\\]|\\.)*")', text, re.M)
                if have:
                    text = text[:have.start()] + line + text[have.end():]
                else:
                    at = re.search(r'^  ' + re.escape(json.dumps(after)) + r': "(?:[^"\\]|\\.)*"(,?)', text, re.M)
                    if not at:
                        sys.exit(f'{lang}: no {after}')
                    text = text[:at.end()] + ('' if at.group(1) else ',') + nl + line + at.group(1) + text[at.end():]
                after = key
        json.loads(text)
        if text != raw:
            bad.append(lang)
            if not check:
                path.write_bytes(text.encode('utf-8'))
    if check and bad:
        sys.exit('out of date: ' + ', '.join(bad))
    print('ok' if check or not bad else 'wrote ' + ', '.join(bad))


if __name__ == '__main__':
    main()
