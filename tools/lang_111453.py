#!/usr/bin/env python3
"""0.1.11.453 language values (en_us / zh_cn / ja_jp / ru_ru): the captions of the sounds of the batch S10.5.
A value per language. Idempotent; keeps the line endings of each file. With --check it only reports missing or different keys.
Usage: lang_111453.py <repo root> [--check]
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


# ---------------------------------------------------------------- captions
put('mio_icif.subtitle.', {
    'combat.shield_break': ('Energy shield collapses', '能量护盾击穿', 'エネルギーシールドが破れる', 'Энергощит пробит'),
    'combat.melee.swing': ('Powered arm swings', '动力挥臂', '動力アームが振られる', 'Взмах силовой руки'),
    'combat.melee.hit': ('Powered blow lands', '动力近战命中', '動力の打撃が当たる', 'Силовой удар попадает'),
    'combat.melee.heavy': ('Heavy powered blow', '蓄力重击', '渾身の動力打撃', 'Тяжёлый силовой удар'),
    'combat.blast.small': ('Small blast', '小型爆炸', '小さな爆発', 'Небольшой взрыв'),
    'combat.blast.large': ('Blast', '爆炸', '爆発', 'Взрыв'),
    'combat.link': ('Squad link builds up', '小队连携增强', '編隊の連携が高まる', 'Связка звена крепнет'),
    'armory.showcase.place': ('Armour piece settles on the stand', '装甲落座展示架', '装甲がスタンドに収まる', 'Часть брони встаёт на стойку'),
    'armory.showcase.take': ('Armour piece leaves the stand', '装甲从展示架解锁', '装甲がスタンドから外れる', 'Часть брони снята со стойки'),
    'flight.water.enter': ('Flight hits the water', '高速入水', '高速で水に突入する', 'Влёт в воду'),
    'flight.water.leave': ('Flight bursts out of the water', '高速破水而出', '水面を突き破る', 'Вылет из воды'),
    'flight.water.cavitation': ('Thrusters churn the water', '推进器空化', 'スラスターが水を泡立てる', 'Двигатели вспенивают воду'),
    'suit.own.cooling': ('Suit vents its heat', '战甲泄压散热', 'スーツが熱を逃がす', 'Костюм сбрасывает тепло'),
    'suit.own.circulation': ('Coolant circulates', '冷却液循环', '冷却液が循環する', 'Циркулирует охладитель'),
    'suit.own.valve': ('Cooling valve closes', '冷却阀关闭', '冷却弁が閉じる', 'Клапан охлаждения закрыт'),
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
