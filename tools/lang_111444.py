#!/usr/bin/env python3
"""0.1.11.444 language values (en_us / zh_cn / ja_jp / ru_ru): the options of the coherent field, and the flight options that mean
something else now.
A value per language; a language left out keeps its current value. Idempotent; keeps the line endings of each file. With
--check it only reports missing or different keys and removed keys that are still present.
Usage: lang_111444.py <repo root> [--check]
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
    'mio_icif.configuration.field_quality': v('Suit field quality', '战甲场特效质量', 'スーツフィールドの品質', 'Качество поля костюма'),
    'mio_icif.configuration.field_quality.tooltip': v(
        'Quality of the waves, lenses and wakes of the suits. AUTO goes by the time your graphics card needs. LOW draws at half resolution without glow, bent light and motion blur; you still see every effect.',
        '战甲的波纹、透镜和尾迹的质量。AUTO 按显卡实际用时自动升降。LOW 用一半分辨率绘制，去掉辉光、光线弯曲和动态模糊，但每种效果都还看得见。',
        'スーツの波紋、レンズ、航跡の品質。AUTO は GPU の所要時間で自動調整します。LOW は半分の解像度で描き、グロー、光の屈曲、モーションブラーを省きますが、どの効果も見えます。',
        'Качество волн, линз и следов костюмов. AUTO подстраивается по времени работы видеокарты. LOW рисует в половинном разрешении без свечения, искривления света и размытия, но все эффекты остаются видны.'),
    'mio_icif.configuration.motion_blur': v('Flight motion blur', '飞行动态模糊', '飛行のモーションブラー', 'Размытие в полёте'),
    'mio_icif.configuration.motion_blur.tooltip': v(
        'Motion blur in Special Maneuver Mode (0 = off, 1 = default). Your own suit and the middle of the picture stay sharp.',
        '特殊机动模式下的动态模糊（0 = 关闭，1 = 默认）。自己的战甲和画面中央保持清晰。',
        '特殊機動モードのモーションブラー（0 = オフ、1 = 標準）。自分のスーツと画面中央は鮮明なままです。',
        'Размытие в режиме особого манёвра (0 — выкл., 1 — обычное). Ваш костюм и центр экрана остаются чёткими.'),
    'mio_icif.configuration.warp_post': v('Bent light', '光线弯曲', '光の屈曲', 'Искривление света'),
    'mio_icif.configuration.warp_post.tooltip': v(
        'The suit bends the picture: fields, blinks and the slipstream work as lenses, fast flight draws the world together and turns it blue ahead. Works with shader packs. Also used by the slash arts of the collab blades (there only without a shader pack).',
        '战甲让画面弯曲：力场、跃迁和滑流像透镜一样折射，高速飞行时前方的世界收拢并变蓝。使用光影包时同样有效。联动刀的拔刀技也用这个开关（拔刀技的画面效果仅在不用光影包时显示）。',
        'スーツが映像を曲げます。フィールド、ブリンク、スリップストリームはレンズのように働き、高速飛行では前方の世界が集まって青くなります。シェーダーパックでも有効です。コラボ刀の奥義にも使います（こちらはシェーダーなしのときだけ）。',
        'Костюм искривляет изображение: поля, скачки и поток работают как линзы, а на скорости мир впереди сжимается и синеет. Работает с шейдерами. Также для приёмов клинков (там только без шейдеров).'),
    'mio_icif.configuration.vapor_effects': v('Spray and dust', '水花与扬尘', '水しぶきと砂塵', 'Брызги и пыль'),
    'mio_icif.configuration.vapor_effects.tooltip': v(
        'Low flight in Special Maneuver Mode raises spray from water and dust from the ground.',
        '特殊机动模式低空飞行时，掠过水面会扬起水花，掠过地面会扬起尘土。',
        '特殊機動モードの低空飛行で、水面からしぶき、地面から砂塵が上がります。',
        'Низкий полёт в режиме особого манёвра поднимает брызги с воды и пыль с земли.'),
    'mio_icif.configuration.vapor_intensity': v('Spray and dust amount', '水花与扬尘的量', '水しぶきと砂塵の量', 'Количество брызг и пыли'),
    'mio_icif.configuration.vapor_intensity.tooltip': v(
        'How much spray and dust low flight raises. Default 1.0.',
        '低空飞行扬起的水花和尘土有多少。默认 1.0。',
        '低空飛行で上がるしぶきと砂塵の量。標準は 1.0。',
        'Сколько брызг и пыли поднимает низкий полёт. По умолчанию 1.0.'),
    'mio_icif.configuration.dynamic_chase_cam': v('Chase camera', '追拍镜头', '追跡カメラ', 'Камера погони'),
    'mio_icif.configuration.dynamic_chase_cam.tooltip': v(
        'Third person in Special Maneuver Mode: the camera falls behind on a boost and catches up, stands off the middle in turns and runs up when you brake. It trembles only before the barrier and near the ground (0 = off, 1 = default, 2 = strong).',
        '特殊机动模式第三人称：推进时镜头被甩在后面再追上，转弯时让到外侧，急停时冲近。只在突破前和贴近地面时抖动（0 = 关闭，1 = 默认，2 = 强）。',
        '特殊機動モードの三人称視点：ブーストで置いていかれて追いつき、旋回で外側へずれ、急停止で近づきます。揺れるのは突破の直前と地面近くだけです（0 = オフ、1 = 標準、2 = 強）。',
        'Вид от третьего лица в режиме особого манёвра: камера отстаёт при ускорении и догоняет, в поворотах уходит наружу, при торможении приближается. Дрожит только перед барьером и у земли (0 — выкл., 1 — обычно, 2 — сильно).'),
}

REMOVE = []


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
