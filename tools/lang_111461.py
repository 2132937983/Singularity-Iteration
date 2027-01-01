#!/usr/bin/env python3
"""0.1.11.461 language values: the two towers are a rail gun and a star array now; what the three turrets do, and their subtitles.
A value per language. Idempotent; keeps the line endings of each file. With --check it only reports missing or different keys.
Usage: lang_111461.py <repo root> [--check]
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


# the ids stay, so nothing in a world changes
GUN = ('Rail Gun Turret', '轨道炮塔', 'レールガンタレット', 'Рельсотронная турель')
STAR = ('Sky Patrol Star Array', '巡天星阵', '天空哨戒スターアレイ', 'Звёздная решётка воздушного патруля')
put('', {
    'block.mio_icif.producer.block_laser_defense_tower': GUN, 'container.mio_icif.laser_defense_tower': GUN,
    'block.mio_icif.producer.block_sky_patrol_laser_tower': STAR, 'container.mio_icif.sky_patrol_laser_tower': STAR,
})
put('use.mio_icif.producer.', {
    'block_laser_defense_tower': (
        'Unfolds when enemies come near and hits them one after another; the target list can be set', '敌人靠近时展开，一发接一发依次打过去，名单可设',
        '敵が近づくと展開し、一体ずつ順に撃つ。対象リストを設定できる', 'Раскрывается при виде врагов и бьёт их по очереди; список целей настраивается'),
    'block_sky_patrol_laser_tower': (
        'Ten crystals rise, lock on and fire together; more range and more targets at once', '十枚晶体升空锁定后同时开火，范围更大，目标更多',
        '十個の結晶が浮かび、狙いを定めて同時に撃つ。射程が広く、対象も多い', 'Десять кристаллов взлетают, наводятся и стреляют разом; больше радиус и целей'),
})
put('death.attack.', {
    'laser_tower': ('%1$s was vaporised by a turret', '%1$s被炮塔汽化了', '%1$s はタレットに蒸発させられた', '%1$s был испарён турелью'),
    'laser_tower.player': ('%1$s was vaporised by a turret while fighting %2$s', '%1$s在与%2$s战斗时被炮塔汽化了', '%1$s は %2$s と戦闘中にタレットに蒸発させられた', '%1$s был испарён турелью в бою с %2$s'),
})
put('mio_icif.subtitle.tower.', {
    'lock': ('Turret locks on', '炮塔锁定目标', 'タレットが目標を捕捉する', 'Турель захватывает цель'),
    'charge': ('Turret charges', '炮塔充能', 'タレットが充填する', 'Турель заряжается'),
    'fire': ('Turret fires', '炮塔开火', 'タレットが発射する', 'Турель стреляет'),
    'hit': ('Turret shot hits', '炮塔命中', 'タレットの弾が当たる', 'Попадание турели'),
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
