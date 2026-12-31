#!/usr/bin/env python3
"""0.1.11.456 language values: the setting for moving parts, what the press reads out as pressure, and where superheated steam begins.
A value per language. Idempotent; keeps the line endings of each file. With --check it only reports missing or different keys.
Usage: lang_111456.py <repo root> [--check]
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


put('mio_icif.configuration.', {
    'machine_motion': ('Moving parts of machines', '机器的活动零件', '機械の可動部', 'Подвижные части машин'),
    'machine_motion.tooltip': (
        'Moving parts, glow and smoke of working machines. FULL: within 48 blocks. NEAR: within 20 blocks, fewer machines at once. OFF: a working machine glows, but nothing on it moves.',
        '机器工作时的活动零件、发光和冒烟。FULL：48 格以内。NEAR：20 格以内，同时活动的机器更少。OFF：工作的机器只发光，零件不动。',
        '稼働中の機械の可動部、発光、煙。FULL：48 ブロック以内。NEAR：20 ブロック以内で、同時に動く機械も少ない。OFF：稼働中の機械は光るだけで、部品は動かない。',
        'Подвижные части, свечение и дым работающих машин. FULL: в пределах 48 блоков. NEAR: в пределах 20 блоков, одновременно движется меньше машин. OFF: работающая машина светится, но ничего на ней не движется.'),
})
put('gui.mio_icif.', {
    'process.press_material': ('%s · mean oil pressure %s MPa', '%s · 平均油压 %s MPa', '%s · 平均油圧 %s MPa', '%s · среднее давление %s МПа'),
    'process.tip.press.1': (
        'A hydraulic press from the side: the cylinder drives the ram onto the charge in the die. Every stroke sweeps the same volume, so the mean oil pressure follows the work: the value in MPa is worked out from the energy of the operation.',
        '液压机侧视图：油缸推动压头压实模具里的物料。每次冲程扫过的体积相同，所以平均油压与压实功成正比；这里的 MPa 由每件耗电折算，不是某一刻的压力表读数。',
        '油圧プレスを横から見た図：シリンダーがラムを押し下げ、型の中の材料を圧縮する。1 行程の押しのけ容積は一定なので、平均油圧は仕事に比例する。MPa の値は 1 回の消費電力から求めたもので、その瞬間の圧力ではない。',
        'Гидравлический пресс сбоку: цилиндр опускает плунжер на заготовку в матрице. Объём хода всегда один, поэтому среднее давление пропорционально работе; значение в МПа вычислено из энергии операции, это не показание манометра.'),
    'process.tip.accumulator.1': (
        'Right: the accumulator. The pump charges it from the grid. Its reading follows the energy inside: 32 MPa at about 20,000 EU. The red line marks the energy of one stroke.',
        '右边是蓄能器：油泵从电网充压，读数与存下的能量成正比，约 20,000 EU 时为满压 32 MPa。红线标出一次冲压要用的能量。',
        '右はアキュムレーター：ポンプが電力網から充圧する。表示は蓄えたエネルギーに比例し、約 20,000 EU で満圧 32 MPa。赤線は1回のストロークで使うエネルギー。',
        'Справа гидроаккумулятор: насос заряжает его из сети. Показание пропорционально запасу: 32 МПа при примерно 20 000 EU. Красная линия — энергия одного хода.'),
    'steam.tip.boiler2': (
        '374 °C is the critical point of water. Below it the drum gives steam; a higher pressure setting takes it past that point, and superheated steam comes out. The thermostat stops the heat 20 °C above the boiling point; past 500 °C it would explode.',
        '374 °C 是水的临界温度：低于它出普通蒸汽，调高压力越过它，出来的就是过热蒸汽。比沸点高 20 °C 时恒温器停止取热；超过 500 °C 才会爆炸。',
        '374 °C は水の臨界温度。それより低いと蒸気、圧力設定を上げてこれを超えると過熱蒸気が出る。沸点より 20 °C 高いとサーモスタットが受熱を止める。500 °C を超えると爆発する。',
        '374 °C — критическая температура воды. Ниже неё выходит пар; при большем давлении котёл проходит её и даёт перегретый пар. Термостат прекращает нагрев на 20 °C выше точки кипения; выше 500 °C был бы взрыв.'),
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
