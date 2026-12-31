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
    'catch': ('Catching %s', '去接 %s', '%s を受け止めに行く', 'Ловит: %s'),
    'catch.plain': ('Catching a falling squadmate', '去接坠落的队友', '落下する僚機を受け止めに行く', 'Ловит падающего ведомого'),
    'tow': ('Towing %s', '牵引 %s', '%s を牽引中', 'Буксирует: %s'),
    'tow.plain': ('Towing a squadmate', '牵引队友', '僚機を牽引中', 'Буксирует ведомого'),
    'feed': ('Sharing charge with %s', '向 %s 输送电力', '%s に電力を分けている', 'Делится зарядом: %s'),
    'feed.plain': ('Sharing charge', '输送电力', '電力を分けている', 'Делится зарядом'),
    'feed.you': ('Charging your suit', '给你的战甲输电', '君のスーツに電力を送っている', 'Заряжает ваш костюм'),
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

# ---------------------------------------------------------------- how much the suit may do by itself
put('suit.mio_icif.autonomy.', {
    'hint': ('Advise only', '仅提示', '警告のみ', 'Только подсказки'),
    'hint.desc': ('It warns you. Everything else is up to you.', '只提醒，不动手。一切由你操作。', '警告するだけで手は出さない。操作はすべて自分で行う。', 'Только предупреждает. Всё остальное делаете вы.'),
    'assist': ('Assist', '辅助', '補助', 'Помощь'),
    'assist.desc': ('Also minds its power and heat, charges your tool and brakes before walls.', '另外照看电量与温度，给手持工具充电，撞墙前减速。',
                    'さらに電力と温度を管理し、手の道具を充電し、壁の前で減速する。', 'Ещё следит за зарядом и нагревом, заряжает инструмент, тормозит перед стеной.'),
    'guard': ('Protect', '自动防护', '自動防護', 'Защита'),
    'guard.desc': ('Also protects you: heavy hits, deadly hits, a flight without power.', '另外替你挡重击、躲致命一击，断电时送你落地。',
                   'さらに重い一撃や致命の一撃から守り、電力切れの飛行を着地まで支える。', 'Ещё защищает: тяжёлый и смертельный удар, полёт без энергии.'),
    'full': ('Full autonomy', '高度自主', '高度自律', 'Автономия'),
    'full.desc': ('Also acts first: raises the force field and changes the scheme.', '另外主动出手：张开力场，按你做的事换方案。',
                  'さらに先手を打つ：力場を張り、行動に合わせてプランを替える。', 'Ещё действует первым: поднимает силовое поле, меняет схему.'),
    'own': ('Your own choice', '自选', '個別設定', 'Свой набор'),
    'own.desc': ('Single functions were switched. Choose a level to go back to it.', '有单项被改过。点一档即可恢复。', '項目を個別に変更済み。段階を選ぶと元に戻る。', 'Отдельные функции изменены. Выберите уровень, чтобы вернуться.'),
})
put('gui.mio_icif.suit_page.singly.', {
    'open': ('singly', '逐项', '個別', 'по одной'),
    'back': ('levels', '分档', '段階', 'уровни'),
    'tip': ('Shows either the four levels or each function with its own switch.', '在四个档位与逐项开关之间切换。', '四つの段階と個別スイッチの表示を切り替える。', 'Показывает либо четыре уровня, либо каждую функцию с переключателем.'),
    'from': ('From level: %s', '从此档起：%s', 'この段階から：%s', 'С уровня: %s'),
})
put('suit.mio_icif.reflex.', {
    'brake': ('Collision guard', '飞行防撞', '衝突防止', 'Защита от столкновений'),
    'brake.desc': ('In special maneuver flight: brakes before a wall and climbs over an edge of up to three blocks. It never turns you, and a dive at the ground stays yours.',
                   '特殊机动飞行中，撞墙前自动刹停；三格以内的坎会抬高越过。不改变你的朝向，也不干预俯冲落地。',
                   '特殊機動飛行中、壁の前で自動制動し、三ブロックまでの段差は上昇して越える。向きは変えず、地面への急降下には干渉しない。',
                   'В полёте особого манёвра тормозит перед стеной и перелетает уступ до трёх блоков. Не поворачивает вас и не мешает пикировать к земле.'),
    'brake.said': ('Wall ahead, braking', '前方有障碍，正在减速', '前方に障害物、減速中', 'Впереди стена, торможу'),
    'descent': ('Reserve descent', '断电缓降', '予備降下', 'Спуск на резерве'),
    'descent.desc': ('The flight never uses the last 1,000 EU. Out of power in the air, they let you down slowly for about 80 blocks.',
                     '特殊机动飞行不会动用最后 1,000 EU。空中断电时，用它们把你缓缓放下，约够 80 格。',
                     '特殊機動飛行は最後の 1,000 EU を使わない。空中で電力が切れると、それで約 80 ブロックをゆっくり降ろす。',
                     'Полёт не тратит последние 1 000 EU. Если энергия кончилась в воздухе, они медленно опустят вас примерно на 80 блоков.'),
    'descent.said': ('Out of power, letting you down on the reserve', '电量耗尽，正用储备电力缓降', '電力切れ、予備電力で降下中', 'Энергия кончилась, спуск на резерве'),
})

# ---------------------------------------------------------------- the service of a suit, and those on their way
put('gui.mio_icif.wingman.log.', {
    'number': ('No. %s · in service since day %s · %s in the air', '%s 号 · 第 %s 天服役 · 飞行 %s', '%s 号機 · %s 日目に就役 · 飛行 %s', '№ %s · в строю с %s-го дня · в воздухе %s'),
    'saves': ('Brought home: %s squadmates, you %s times · was caught %s times', '接住队友 %s 次 · 接住你 %s 次 · 被接住 %s 次', '僚機を %s 回、あなたを %s 回受け止めた · 受け止められた %s 回', 'Поймал: ведомых %s, вас %s · был пойман %s'),
    'worn': ('Still being mended: %s', '还在修：%s', '修理中：%s', 'Ещё чинится: %s'),
    'worn_now': ('Worn: %s', '受损：%s', '損耗：%s', 'Изношено: %s'),
    'worn_part': ('%s %s%%', '%s %s%%', '%s %s%%', '%s %s%%'),
    'mark': ('Day %s: %s', '第 %s 天：%s', '%s 日目：%s', 'День %s: %s'),
    'more': ('Hold Shift for more', '按住 Shift 看更多', 'Shift で続きを表示', 'Удерживайте Shift, чтобы увидеть больше'),
})
put('gui.mio_icif.wingman.log.mark.', {
    'commissioned': ('first flight', '首次出动', '初出撃', 'первый вылет'),
    'ranked': ('promoted to %s', '晋升%s', '%sに昇進', 'повышен до: %s'),
    'downed': ('shot down', '被击落', '撃墜された', 'сбит'),
    'caught_by': ('shot down and caught by No. %s', '坠落时被 %s 号接住', '墜落中に %s 号機に受け止められた', 'пойман в падении: № %s'),
    'caught_by.unknown': ('shot down and caught by a squadmate', '坠落时被队友接住', '墜落中に僚機に受け止められた', 'пойман в падении ведомым'),
    'caught': ('caught No. %s in its fall', '接住了坠落的 %s 号', '墜落する %s 号機を受け止めた', 'поймал в падении № %s'),
    'caught.unknown': ('caught a squadmate in its fall', '接住了坠落的队友', '墜落する僚機を受け止めた', 'поймал падавшего ведомого'),
    'saved_owner': ('caught you in a fall', '接住了坠落的你', '落下するあなたを受け止めた', 'поймал вас в падении'),
    'felled': ('ended a boss', '终结了一个首领', 'ボスにとどめを刺した', 'добил босса'),
    'limped_home': ('came home with a failed part: %s', '带伤返航：%s失效', '損傷したまま帰投：%sが故障', 'вернулся с отказом: %s'),
})
put('gui.mio_icif.command.where.', {
    'coming': ('ON ITS WAY %ss', '在路上 %s 秒', '移動中 %s 秒', 'В ПУТИ %s с'),
})
put('message.mio_icif.', {
    'wingman.coming': ('%s is on its way, about %s s', '%s 已出动，约 %s 秒后到', '%s が出動、約 %s 秒で到着', '%s в пути, примерно %s с'),
    'wingman.fill_waits': ('Fill: no reserve suit can fly yet (%s). The first that can will come.', '补位：后备战甲暂时飞不了（%s），能飞时自动过来。', '補充：予備スーツはまだ飛べない（%s）。飛べるようになり次第向かう。', 'Замена: резервный костюм пока не может лететь (%s). Первый готовый прилетит сам.'),
    'wingman.fill_waits.charge': ('%s is still charging', '%s 还在充电', '%s は充電中', '%s ещё заряжается'),
    'command.recall_given_up': ('Recall: %s was not found. Its row is free again; if it turns up, it brings its gear home.', '召回：没有找到 %s，它的栏位已空出。如果它再出现，会带着装备自己回来。', '呼び戻し：%s は見つからなかった。枠は空いた。再び現れれば装備ごと帰投する。', 'Отзыв: %s не найден. Его ряд снова свободен; если он объявится, то сам принесёт снаряжение домой.'),
})

# ---------------------------------------------------------------- looks and sounds, and for whoever asks why
put('mio_icif.configuration.', {
    'wingman_engine_volume': ('Wingman drive volume', '僚机引擎音量', '僚機の駆動音量', 'Громкость приводов ведомых'),
    'wingman_engine_volume.tooltip': ('How loud the drives of flying Wingmen are (1.0 = default).', '飞行中僚机引擎的音量（1.0 为默认）。', '飛行中の僚機の駆動音の大きさ（1.0 が標準）。', 'Насколько громко звучат приводы летящих ведомых (1.0 — по умолчанию).'),
    'wingman_callout_volume': ('Wingman callout volume', '僚机通讯提示音量', '僚機通信の音量', 'Громкость сигналов ведомых'),
    'wingman_callout_volume.tooltip': ('How loud the chirp of a Wingman callout is (1.0 = default).', '僚机通讯提示音的音量（1.0 为默认）。', '僚機の通信音の大きさ（1.0 が標準）。', 'Насколько громко звучит сигнал сообщения ведомого (1.0 — по умолчанию).'),
})
put('command.mio_icif.wingman.', {
    'other': ('   could have: %s | parts: %s | ways: %s', '   其他选择：%s | 部件：%s | 性子：%s', '   他の選択肢：%s | 部品：%s | 気質：%s', '   мог бы: %s | части: %s | нрав: %s'),
})

put('mio_icif.subtitle.wingman.', {
    'drive': ('Wingman drive hums', '僚机引擎：嗡鸣', '僚機の駆動音', 'Привод ведомого гудит'),
    'fall': ('Suit falls', '战甲坠落：风声', 'スーツが落下する', 'Костюм падает'),
    'line': ('Tow line sings', '牵引线：绷响', '牽引索が鳴る', 'Трос звенит'),
    'charge': ('Charge flows over', '供能：电流声', '電力を分け与える', 'Заряд перетекает'),
    'catch': ('Wingman takes hold', '僚机：接住', '僚機が受け止める', 'Ведомый поймал'),
    'restart': ('Suit core restarts', '战甲核心：重启', 'スーツのコアが再起動', 'Ядро костюма запускается'),
    'part_fails': ('Suit part fails', '战甲部件：失效', 'スーツの部品が故障', 'Часть костюма отказала'),
    'radio': ('Wingman on the radio', '僚机：通讯', '僚機の通信', 'Ведомый на связи'),
    'radio_urgent': ('Wingman calls urgently', '僚机：紧急通讯', '僚機の緊急通信', 'Срочный вызов ведомого'),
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
