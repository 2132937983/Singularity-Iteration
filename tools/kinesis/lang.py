#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
"""Language keys of PROJECT FORGE / KINESIS (0.1.12 on). Idempotent; keeps line ends. usage: lang.py [--check]"""
import json, pathlib, re, sys

LANG = pathlib.Path(__file__).resolve().parents[2] / 'src/main/resources/assets/mio_icif/lang'
# key it stands after -> key -> (en_us, zh_cn, ja_jp, ru_ru); a text of None keeps what is there
KEYS = {
    'mio_icif.configuration.handheld_models.tooltip': {
        'mio_icif.configuration.forged_arms': ('New suits, tools and movement', '新版装甲、武器与动作', '新型スーツ・武器と動き', 'Новые костюмы, оружие и движения'),
        'mio_icif.configuration.forged_arms.tooltip': (
            'The nano and quantum suits and ten tools and weapons are the new models, and the bodies of players who wear or hold them move with the weight of what they do. Off: the older models and the movement of the game. Nothing else changes.',
            '纳米、量子战甲和十件工具武器使用新模型，穿着或拿着它们的玩家身体会随重量和动作而动。关闭后用回旧模型和原版动作。其他都不变。',
            'ナノ・量子スーツと10種の工具・武器が新しいモデルになり、それを着たり持ったりするプレイヤーの体が重さと動作に合わせて動きます。オフ：従来のモデルとゲーム本来の動き。ほかは何も変わりません。',
            'Нано- и квантовый костюмы и десять инструментов и видов оружия — новые модели, а тела игроков, которые их носят или держат, движутся с учётом веса и действия. Выключено: прежние модели и обычные движения игры. Больше ничего не меняется.'),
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
