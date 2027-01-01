#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
"""Language keys of PROJECT FORGE / KINESIS (0.1.11.469 on). Idempotent; keeps line ends. usage: lang.py [--check]"""
import json, pathlib, re, sys

LANG = pathlib.Path(__file__).resolve().parents[2] / 'src/main/resources/assets/mio_icif/lang'
# key it stands after -> key -> (en_us, zh_cn, ja_jp, ru_ru); a text of None keeps what is there
KEYS = {
    'mio_icif.configuration.handheld_models.tooltip': {
        'mio_icif.configuration.body_motion': ('Bodies move with their load', '身体随装备而动', '装備に合わせた体の動き', 'Тело движется вместе со снаряжением'),
        'mio_icif.configuration.body_motion.tooltip': (
            'The body of a player who wears or holds things of this mod moves with their weight and with what it does: it swings with the hips, braces against a drill, reaches for a part that comes. Off: the movement of the game, for use with another mod that moves players. The models stay the same.',
            '穿着或拿着本模组装备的玩家，身体会随装备的重量和动作而动：挥动时用腰发力，开钻时顶住，着装时伸手去接。关闭后是原版动作，和别的动作模组冲突时可以关。模型不变。',
            'この MOD の装備を着たり持ったりするプレイヤーの体が、重さと動作に合わせて動きます。腰で振り、ドリルを踏ん張って支え、飛んでくる部品に手を伸ばします。オフ：ゲーム本来の動き。プレイヤーの動きを変える他の MOD と一緒に使うとき用です。モデルは変わりません。',
            'Тело игрока, который носит или держит снаряжение этого мода, движется с учётом веса и действия: замахивается корпусом, упирается при бурении, тянется к подлетающей детали. Выключено: обычные движения игры — для совместной работы с другим модом на движения игрока. Модели не меняются.'),
    },
    'mio_icif.configuration.hit_ripple.tooltip': {
        'mio_icif.configuration.suit_gimmicks': (None, None, None, None),
        'mio_icif.configuration.suit_gimmicks.tooltip': (
            'Nano and quantum suits: what they carry on the back and its fins swing out in flight and open further at full power, and the visor lights from its centre when it comes on.',
            '纳米和量子套装：飞行时背部设备和翼片展开，全功率时进一步打开；面罩启用时从中央亮起。',
            'ナノ・量子スーツ：飛行中は背中の装置とフィンが展開し、最大出力ではさらに開く。バイザーは点灯時に中央から灯る。',
            'Нано- и квантовый костюмы: в полёте ранцевый блок и его стабилизаторы раскрываются, а на полной мощности — ещё шире; визор загорается из центра при включении.'),
    },
}
GONE = ('mio_icif.configuration.forged_arms', 'mio_icif.configuration.forged_arms.tooltip')
ORDER = ('en_us', 'zh_cn', 'ja_jp', 'ru_ru')


def main():
    check, bad = '--check' in sys.argv, []
    for n, lang in enumerate(ORDER):
        path = LANG / f'{lang}.json'
        raw = path.read_bytes().decode('utf-8')
        nl, text = '\r\n' if '\r\n' in raw else '\n', raw
        for key in GONE:
            text = re.sub(r'^  ' + re.escape(json.dumps(key)) + r': "(?:[^"\\]|\\.)*",\r?\n', '', text, flags=re.M)
        for anchor, keys in KEYS.items():
            after = anchor
            for key, texts in keys.items():
                value = texts[n]
                if value is None:
                    after = key
                    continue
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
