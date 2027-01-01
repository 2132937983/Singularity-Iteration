#!/usr/bin/env python3
"""0.1.11.460 language values: one rate for a KU, the four rams of the advanced compressor, and where the quantum generator has its energy from.
A value per language. Idempotent; keeps the line endings of each file. With --check it only reports missing or different keys.
Usage: lang_111460.py <repo root> [--check]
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


def put(prefix, table):
    for key, texts in table.items():
        assert len(texts) == 4, prefix + key
        KEYS[prefix + key] = dict(zip(LANGS, texts))


# a KU is worth the same whatever made it
REMOVE = [
    'gui.mio_icif.shaft.ratio_natural', 'gui.mio_icif.shaft.ratio_other', 'gui.mio_icif.shaft.tip_turbo',
    'spec.mio_icif.conversion_other', 'spec.mio_icif.conversion_motor',
    'gui.mio_icif.why.about.not_wind_or_water', 'gui.mio_icif.why.about.electric_drive',
]
BETTER_RATE = ('Turns KU at its front face into EU, at a better rate than the Kinetic Generator', '把正面的动能（KU）转为 EU，转换率高于动能发电机',
    '正面の運動エネルギー（KU）を EU に変える。変換率は運動エネルギー発電機より高い', 'Превращает KU с передней стороны в EU с большим коэффициентом, чем кинетический генератор')
put('use.mio_icif.generator.', {
    'block_turbo_kinetic_generator': BETTER_RATE,
    'block_twin_turbo_kinetic_generator': (
        'Turns KU at its front face into EU, at the best rate of the three kinetic generators', '把正面的动能（KU）转为 EU，三种动能发电机里转换率最高',
        '正面の運動エネルギー（KU）を EU に変える。3 種の運動エネルギー発電機で変換率が最も高い', 'Превращает KU с передней стороны в EU с лучшим коэффициентом из трёх кинетических генераторов'),
})
put('gui.mio_icif.', {
    'shaft.tip1': (
        'Takes KU from the machine on its front and turns it into EU. Every KU gives the same, whatever turns the shaft.',
        '从正面的机器取 KU 并转为 EU。不管由什么带动，每个 KU 都换同样多的 EU。',
        '正面の機械から KU を取り EU に変える。何が軸を回しても、1 KU は同じ EU になる。',
        'Берёт KU у машины спереди и превращает в EU. Каждый KU даёт одинаково, что бы ни вращало вал.'),
    'process.tip.accumulator.1': (
        'Left: the accumulator that feeds the four rams. The pump charges it from the grid. Its reading follows the energy inside: 32 MPa at about 20,000 EU. The red line marks the energy of one stroke.',
        '左边是给四个压头供油的蓄能器：油泵从电网充压，读数与存下的能量成正比，约 20,000 EU 时为满压 32 MPa。红线标出一次冲压要用的能量。',
        '左は 4 本のラムに油を送るアキュムレーター：ポンプが電力網から充圧する。表示は蓄えたエネルギーに比例し、約 20,000 EU で満圧 32 MPa。赤線は1回のストロークで使うエネルギー。',
        'Слева гидроаккумулятор, питающий четыре плунжера: насос заряжает его из сети. Показание пропорционально запасу: 32 МПа при примерно 20 000 EU. Красная линия — энергия одного хода.'),
})
# the quantum generator: zero-point energy is already the lowest level, so nothing can be taken from it; a step down can give some
put('gui.mio_icif.quantum_generator.', {
    'line_source': ('Source: the vacuum going down one level', '能源：真空降一级的落差', 'エネルギー源：真空が一段下がる落差', 'Источник: переход вакуума на уровень ниже'),
    'tip.core': (
        'Coherent confinement pulls a small portion of vacuum together here until it goes down one level. The size of the core is fixed, and so is the output.',
        '相干约束在这里把一小份真空收拢，让它降到更低的一级。核心大小固定，所以功率也固定。',
        'コヒーレント拘束がここで真空のごく一部を集め、一段低い準位へ下げる。コアの大きさが決まっているので、出力も一定。',
        'Когерентное удержание стягивает здесь малую порцию вакуума, пока она не перейдёт на уровень ниже. Размер ядра постоянен, поэтому постоянна и мощность.'),
    'tip.coil': (
        'Hold the confinement and send the light to the two sides.', '撑住相干约束，让光往两侧走。',
        '拘束を支え、光を両側へ送る。', 'Держат удержание и направляют свет в обе стороны.'),
    'tip.cavity': (
        'The difference between the two levels becomes pairs of photons, which fly to the panels.', '两级之间的落差在这里变成成对的光子，飞向两侧的板。',
        '二つの準位の差がここで光子の対になり、両側のパネルへ飛ぶ。', 'Разница двух уровней становится здесь парами фотонов, которые летят к панелям.'),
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
