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
    'mio_icif.configuration.muzzle_flash.tooltip': {
        'mio_icif.configuration.handheld_models': ('Built hand models', '手持立体模型', '手持ち立体モデル', 'Объёмные модели в руках'),
        'mio_icif.configuration.handheld_models.tooltip': (
            'Tools and weapons in the hand are built models with moving parts, held by your own hands. Off: the flat pictures, held as before. The pictures in the inventory are the same in both cases.',
            '手里的工具和武器是带活动部件的立体模型，由你自己的双手握持。关闭后用回原来的平面图片和旧握法。两种情况下物品栏图标都不变。',
            '手に持つ工具と武器は、可動部品のある立体モデルになり、自分の両手で握ります。オフ：従来の平面画像と持ち方。インベントリのアイコンはどちらでも同じです。',
            'Инструменты и оружие в руках — объёмные модели с подвижными частями, которые вы держите своими руками. Выключено: плоские картинки, как раньше. Значки в инвентаре в обоих случаях одинаковы.'),
        'mio_icif.configuration.tool_reach': ('Outline of area tools', '范围工具轮廓', '範囲ツールの輪郭', 'Контур инструментов по площади'),
        'mio_icif.configuration.tool_reach.tooltip': (
            'An area drill, a felling chainsaw and the electric hoe show a thin line round all that the next blow takes.',
            '范围钻头、伐木模式的电锯和电锄会用细线框出下一次动作会处理的全部方块。',
            '範囲モードのドリル、伐採モードのチェーンソー、電動クワは、次の一回で処理する全ブロックを細い線で囲みます。',
            'Бур по площади, пила в режиме валки и электромотыга обводят тонкой линией всё, что заберёт следующий удар.'),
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
