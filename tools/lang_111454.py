#!/usr/bin/env python3
"""0.1.11.454 language values (en_us / zh_cn / ja_jp / ru_ru): the captions of what happens to a Wingman, and the option for the voices.
A value per language. Idempotent; keeps the line endings of each file. With --check it only reports missing or different keys.
Usage: lang_111454.py <repo root> [--check]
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
    'wingman.hit.blade': ('Blade rings on Wingman armour', '利刃劈中僚机装甲', '刃が僚機の装甲に当たる', 'Клинок бьёт по броне ведомого'),
    'wingman.hit.shot': ('Impact on Wingman armour', '僚机装甲中弹', '僚機の装甲に衝撃', 'Удар по броне ведомого'),
    'wingman.hit.blast': ('Blast wave strikes a Wingman', '爆炸冲击僚机', '爆風が僚機を打つ', 'Взрывная волна бьёт по ведомому'),
    'wingman.hit.heat': ('Wingman armour scorches', '僚机装甲灼烧', '僚機の装甲が焼ける', 'Броня ведомого обгорает'),
    'wingman.hit.shock': ('Current runs through a Wingman', '电流击穿僚机', '電流が僚機を走る', 'Ток проходит по ведомому'),
    'wingman.fault.thrust': ('Wingman thruster fails', '僚机推进器失效', '僚機のスラスターが故障', 'Отказ двигателя ведомого'),
    'wingman.fault.core': ('Wingman core cuts out', '僚机核心停转', '僚機のコアが停止', 'Ядро ведомого отключилось'),
    'wingman.fault.eyes': ('Wingman sensors go dark', '僚机传感器失效', '僚機のセンサーが故障', 'Отказ сенсоров ведомого'),
    'wingman.fault.arms': ('Wingman weapon mount jams', '僚机武器挂架卡死', '僚機の兵装マウントが故障', 'Заклинило подвеску ведомого'),
    'wingman.fault.link': ('Wingman data link drops', '僚机数据链中断', '僚機のデータリンクが切れる', 'Канал данных ведомого потерян'),
    'wingman.rescue.release': ('Tow hook opens', '牵引钩松开', '牽引フックが外れる', 'Буксирный крюк раскрыт'),
    'wingman.rescue.ground': ('Damaged Wingman is set down', '受损僚机落地', '損傷した僚機が降ろされる', 'Повреждённый ведомый опущен'),
    'wingman.rescue.patch': ('Wingman seals its armour', '僚机修补装甲', '僚機が装甲を補修する', 'Ведомый латает броню'),
    'wingman.service.clamp': ('Bay clamps close', '机位夹具锁紧', 'ベイのクランプが閉まる', 'Захваты отсека сомкнулись'),
    'wingman.service.panel': ('Armour plate comes off', '装甲板拆下', '装甲板が外される', 'Снята бронеплита'),
    'wingman.service.extract': ('Broken part comes out', '取出损坏部件', '壊れた部品が抜かれる', 'Извлечена сломанная деталь'),
    'wingman.service.weld': ('Repair arm welds', '机械臂焊接', '修理アームが溶接する', 'Манипулятор варит'),
    'wingman.service.fit': ('New part locks in', '新部件装入', '新しい部品がはまる', 'Новая деталь встала на место'),
    'wingman.service.test': ('Servos are tested', '伺服校准', 'サーボを試験する', 'Проверка сервоприводов'),
    'wingman.service.clear': ('Bay clamps open', '机位夹具松开', 'ベイのクランプが開く', 'Захваты отсека раскрылись'),
    'wingman.wear.bearing': ('Worn thruster grinds', '受损推进器摩擦', '傷んだスラスターがきしむ', 'Скрежет изношенного двигателя'),
    'wingman.wear.core': ('Damaged core hums unevenly', '受损核心供能不稳', '傷んだコアの出力が揺れる', 'Повреждённое ядро гудит неровно'),
    'wingman.wear.rattle': ('Loose armour rattles', '松动装甲颤响', '緩んだ装甲が鳴る', 'Дребезжит разболтанная броня'),
})
REMOVE += ['mio_icif.subtitle.wingman.part_fails']

# ---------------------------------------------------------------- options
put('mio_icif.configuration.', {
    'wingman_radio_voices': ('Recorded radio voices', '英语通讯语音', '英語の通信音声', 'Голоса на английском'),
    'wingman_radio_voices.tooltip': (
        'Recorded English voices say the most important callouts in place of the mechanical words. Wingmen 1 to 4 each have a voice of their own. The text stays in your language. Uses the volume of the squad radio.',
        '最重要的通讯改用英语录音，代替机械提示音。一至四号僚机各有自己的声音，字幕仍是你的语言。音量跟随战术通讯音。',
        '重要な通信を機械音の代わりに英語の録音で伝える。1〜4番機はそれぞれ別の声。字幕は選んだ言語のまま。音量は編隊無線に従う。',
        'Самые важные сообщения звучат записанными голосами на английском вместо механических сигналов. У ведомых с 1 по 4 свои голоса. Текст остаётся на вашем языке. Громкость — как у радио звена.'),
    'wingman_voice.tooltip': (
        'The voice of the operating system reads the callouts that come with a sound, except those that a recorded voice says. Its volume is that of the system.',
        '用操作系统的合成语音朗读带提示音的通讯；已有英语录音的那一句不再朗读。音量由系统决定。',
        '音の付く通信を OS の合成音声が読み上げる。英語の録音で流れるものは読まない。音量は OS の設定による。',
        'Системный голос читает сообщения, которые идут со звуком, кроме тех, что звучат в записи. Громкость задаёт система.'),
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
