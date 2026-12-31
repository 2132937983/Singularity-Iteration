#!/usr/bin/env python3
"""0.1.11.450 language values (en_us / zh_cn / ja_jp / ru_ru): what a Wingman does that is not a fight (it catches, tows, gives charge,
keeps watch), why, its parts, its record, and the helping hand of the suit.
A value per language. Idempotent; keeps the line endings of each file. With --check it only reports missing or different keys.
Usage: lang_111450.py <repo root> [--check]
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


# ---------------------------------------------------------------- what it does now, and why
put('gui.mio_icif.wingman.intent.', {
    'catch': ('Catching a falling squadmate', '去接坠落的队友', '落下する僚機を受け止めに行く', 'Ловит падающего ведомого'),
    'tow': ('Towing a squadmate', '牵引队友', '僚機を牽引中', 'Буксирует ведомого'),
    'feed': ('Sharing charge', '输送电力', '電力を分けている', 'Делится зарядом'),
    'picket': ('Keeping watch', '外圈放哨', '外周を見張る', 'Несёт дозор'),
})
put('gui.mio_icif.wingman.reason.', {
    'bare': ('your suit is down', '你的战甲没有防护', '君のスーツが無防備', 'ваш костюм не защищает'),
    'broken': ('a part has failed', '有部件失效', '部位が故障', 'отказал узел'),
    'cut_off': ('data link lost', '数据链中断', 'データリンク断絶', 'связь потеряна'),
})

# ---------------------------------------------------------------- what it says of it, and its parts
put('callout.mio_icif.wingman.', {
    'damaged': ('%s: my %s is badly hit', '%s：%s严重受损', '%s：%sが大きく損傷', '%s: сильно повреждено — %s'),
    'got_mate': ('%s: I have %s', '%s：接住 %s 了', '%s：%s を受け止めた', '%s: держу %s'),
    'awake': ('%s: core is back up, flying home', '%s：核心重启，自行返航', '%s：コア再起動、自力で帰投する', '%s: ядро перезапущено, лечу домой'),
    'feed_you': ('%s: you are low, sharing charge', '%s：你电量不足，正在给你供电', '%s：残量が少ない、給電する', '%s: у вас мало заряда, делюсь'),
})
put('gui.mio_icif.wingman.part.', {
    'left': ('left thruster', '左侧推进器', '左スラスター', 'левый двигатель'),
    'right': ('right thruster', '右侧推进器', '右スラスター', 'правый двигатель'),
    'core': ('power core', '动力核心', '動力コア', 'энергоядро'),
    'eyes': ('sensors', '传感器', 'センサー', 'сенсоры'),
    'arms': ('weapon mounts', '武器挂架', '兵装マウント', 'оружейные крепления'),
    'link': ('data link', '数据链', 'データリンク', 'канал связи'),
})
put('message.mio_icif.wingman.', {
    'broken': ('%s flies home for repair: %s has failed', '%s 返航维修：%s失效', '%s は修理のため帰投：%sが故障', '%s летит на ремонт: отказ — %s'),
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
