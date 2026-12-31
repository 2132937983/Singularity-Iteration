#!/usr/bin/env python3
"""0.1.11.451 language values (en_us / zh_cn / ja_jp / ru_ru): the captions of the new sounds, the squad radio and its options.
A value per language. Idempotent; keeps the line endings of each file. With --check it only reports missing or different keys.
Usage: lang_111451.py <repo root> [--check]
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
REMOVE = ['mio_icif.subtitle.armory.turbine_loop',
    'mio_icif.subtitle.machine.loop.extruder',
    'mio_icif.subtitle.machine.macerator.chute',
    'mio_icif.subtitle.machine.workshop.contract',
    'mio_icif.subtitle.machine.workshop.exhaust',
    'mio_icif.subtitle.machine.workshop.jam',
    'mio_icif.subtitle.machine.workshop.release',
    'mio_icif.subtitle.service.panel.close',
    'mio_icif.subtitle.service.panel.open',
    'mio_icif.subtitle.storage.latch',
    'mio_icif.subtitle.suit.link_off',
    'mio_icif.subtitle.wingman.radio',
    'mio_icif.subtitle.wingman.radio_urgent']


def put(prefix, table):
    for key, texts in table.items():
        assert len(texts) == 4, prefix + key
        KEYS[prefix + key] = dict(zip(LANGS, texts))


# ---------------------------------------------------------------- captions
put('mio_icif.subtitle.', {
    'terminal.boot': ('Energy terminal comes on', '能源终端启动', 'エネルギー端末が起動する', 'Энерготерминал включается'),
    'terminal.shutdown': ('Energy terminal goes off', '能源终端关闭', 'エネルギー端末が停止する', 'Энерготерминал выключается'),
    'terminal.offline': ('Energy terminal loses its power', '能源终端失去供电', 'エネルギー端末の電源が落ちる', 'Энерготерминал обесточен'),
    'terminal.isolate': ('A device is cut off the grid', '隔离支路', '機器が系統から切り離される', 'Устройство отключено от сети'),
    'terminal.restore': ('A device is back on the grid', '支路恢复送电', '機器が系統に復帰する', 'Устройство снова в сети'),
    'terminal.priority': ('Supply priority changes', '调整供电优先级', '給電の優先度が変わる', 'Приоритет питания изменён'),
    'blueprint.finish': ('Building is finished', '蓝图建造完成', '建築が完了する', 'Постройка завершена'),
    'machine.start.resume': ('Machine starts up', '机构复位', '機械が動き出す', 'Механизм запускается'),
    'machine.stop.brake': ('Heavy brake grips', '重型制动', '重いブレーキがかかる', 'Срабатывает тяжёлый тормоз'),
    'machine.stop.coast': ('Machine comes to rest', '机构归位', '機械が止まる', 'Механизм останавливается'),
    'machine.stop.jam': ('Machine jams', '堵料制动', '機械が詰まる', 'Механизм заклинило'),
    'machine.stop.unload': ('Load springs back', '卸载回弹', '荷重が抜ける', 'Нагрузка сброшена'),
    'tool.drill.iron': ('Drill turns', '铁钻主轴', 'ドリルが回る', 'Бур вращается'),
    'tool.drill.diamond': ('Diamond drill turns', '钻石钻主轴', 'ダイヤモンドドリルが回る', 'Алмазный бур вращается'),
    'tool.drill.iridium': ('Iridium drill turns', '铱钻主轴', 'イリジウムドリルが回る', 'Иридиевый бур вращается'),
    'tool.drill.stone': ('Drill bites into rock', '电钻切削岩石', 'ドリルが岩を削る', 'Бур вгрызается в камень'),
    'tool.drill.ore': ('Drill meets ore', '电钻触及矿脉', 'ドリルが鉱脈に当たる', 'Бур наткнулся на руду'),
    'tool.drill.deep': ('Drill labours in deepslate', '电钻深入深板岩', 'ドリルが深層岩を削る', 'Бур идёт по глубинному сланцу'),
    'tool.drill.soil': ('Drill digs earth', '电钻掘土', 'ドリルが土を掘る', 'Бур роет землю'),
    'tool.chainsaw.idle': ('Chainsaw idles', '链锯空转', 'チェーンソーが空転する', 'Цепная пила работает вхолостую'),
    'tool.chainsaw.cut': ('Chainsaw cuts wood', '链锯切入木料', 'チェーンソーが木を切る', 'Цепная пила режет дерево'),
    'tool.chainsaw.leaves': ('Chainsaw trims leaves', '链锯修剪枝叶', 'チェーンソーが枝葉を払う', 'Цепная пила срезает листву'),
    'tool.wrench.turn': ('Wrench turns', '扳手旋转', 'レンチが回る', 'Ключ поворачивается'),
    'tool.wrench.power': ('Electric wrench turns', '电动扳手旋转', '電動レンチが回る', 'Электроключ поворачивается'),
    'tool.hammer.strike': ('Hammer strikes metal', '锻造锤击打金属', 'ハンマーが金属を打つ', 'Молот бьёт по металлу'),
    'tool.cutter.snip': ('Wire cutters snip', '剪线钳剪断线材', 'ワイヤーカッターが切る', 'Кусачки перекусывают провод'),
    'tool.treetap.collect': ('Resin drips', '木龙头采集树脂', '樹脂がしたたる', 'Капает смола'),
    'build.machine.place': ('Machine settles', '设备落座', '機械を据える', 'Машина встаёт на место'),
    'build.casing.hit': ('Knock on a metal casing', '敲击金属机壳', '金属筐体を叩く', 'Стук по металлическому корпусу'),
    'build.casing.break': ('Metal casing gives way', '金属机壳破拆', '金属筐体が壊れる', 'Металлический корпус поддаётся'),
    'build.glass.place': ('Industrial glass set', '工业玻璃安装', '工業用ガラスをはめる', 'Установлено промышленное стекло'),
    'build.glass.break': ('Industrial glass breaks', '工业玻璃碎裂', '工業用ガラスが割れる', 'Промышленное стекло разбивается'),
    'build.reinforced.place': ('Reinforced stone laid', '强化石砌筑', '強化石を積む', 'Уложен укреплённый камень'),
    'build.reinforced.break': ('Reinforced stone breaks', '强化石破碎', '強化石が砕ける', 'Укреплённый камень раскалывается'),
    'build.scaffold.wood': ('Wooden scaffold creaks', '木脚手架加固', '木製足場がきしむ', 'Скрипят деревянные леса'),
    'build.scaffold.metal': ('Metal scaffold locks', '金属脚手架加固', '金属足場を固定する', 'Металлические леса закреплены'),
    'build.grating.step': ('Footsteps on a grating', '金属格栅脚步', '金網を歩く足音', 'Шаги по решётке'),
    'cable.connect': ('Cable connected', '电缆接入', 'ケーブルをつなぐ', 'Кабель подключён'),
    'cable.disconnect': ('Cable pulled out', '电缆拔出', 'ケーブルを抜く', 'Кабель отключён'),
    'cable.strip': ('Insulation stripped', '剥离绝缘层', '被覆をはがす', 'Изоляция снята'),
    'cable.insulate': ('Insulation wrapped', '包覆绝缘层', '被覆を巻く', 'Изоляция намотана'),
    'pipe.connect': ('Pipe connected', '管道接驳', 'パイプをつなぐ', 'Труба подключена'),
    'pipe.disconnect': ('Pipe taken apart', '管道拆开', 'パイプを外す', 'Труба отсоединена'),
    'service.module_in': ('Upgrade slides in', '升级模块插入', 'アップグレードを差し込む', 'Модуль вставлен'),
    'service.module_out': ('Upgrade pulled out', '升级模块拔出', 'アップグレードを抜く', 'Модуль вынут'),
    'service.battery_in': ('Battery pushed in', '电池推入', '電池を押し込む', 'Батарея вставлена'),
    'service.battery_out': ('Battery released', '电池弹出', '電池が外れる', 'Батарея вынута'),
    'service.fuse': ('Fuse clicks in', '保险件扣入', 'ヒューズをはめる', 'Предохранитель защёлкнут'),
    'service.calibrate': ('Instrument calibrates', '机构校准', '機構を調整する', 'Калибровка'),
    'storage.open': ('Industrial box opens', '工业储物箱开启', '工業用収納箱が開く', 'Промышленный ящик открывается'),
    'storage.close': ('Industrial box closes', '工业储物箱关闭', '工業用収納箱が閉じる', 'Промышленный ящик закрывается'),
    'cell.fill': ('Cell fills', '流体单元灌入', 'セルに注ぐ', 'Капсула наполняется'),
    'cell.empty': ('Cell empties', '流体单元排出', 'セルを空ける', 'Капсула опорожняется'),
    'cell.hot': ('Hot fluid runs out', '高温流体排出', '高温の流体が流れ出る', 'Вытекает раскалённая жидкость'),
    'earmuffs.on': ('Earmuffs put on', '防护耳罩戴上', 'イヤーマフを着ける', 'Наушники надеты'),
    'earmuffs.off': ('Earmuffs taken off', '防护耳罩摘下', 'イヤーマフを外す', 'Наушники сняты'),
    'tool.drill.start': ('Drill starts', '电钻启动', 'ドリルが始動する', 'Бур запускается'),
    'tool.drill.stop': ('Drill runs down', '电钻停转', 'ドリルが止まる', 'Бур останавливается'),
    'tool.drill.mode': ('Drill changes its range', '电钻切换范围', 'ドリルの範囲を切り替える', 'Бур меняет режим'),
    'tool.chainsaw.start': ('Chainsaw starts', '链锯启动', 'チェーンソーが始動する', 'Цепная пила запускается'),
    'tool.chainsaw.stop': ('Chainsaw runs down', '链锯停转', 'チェーンソーが止まる', 'Цепная пила останавливается'),
    'tool.chainsaw.mode': ('Chainsaw changes its mode', '链锯切换模式', 'チェーンソーのモードを切り替える', 'Цепная пила меняет режим'),
    'tool.power.empty': ('Tool runs out of power', '工具动力不足', '工具の電力が切れる', 'У инструмента кончился заряд'),
    'tool.wrench.grip': ('Wrench grips', '扳手咬合', 'レンチがかむ', 'Ключ зацепился'),
    'tool.wrench.slip': ('Wrench slips', '扳手打滑', 'レンチが滑る', 'Ключ соскользнул'),
    'build.foam.apply': ('Foam spreads', '建筑泡沫包覆', 'フォームが広がる', 'Пена растекается'),
    'build.foam.harden': ('Foam hardens', '建筑泡沫固化', 'フォームが固まる', 'Пена твердеет'),
    'build.hatch.open': ('Hatch opens', '舱门开启', 'ハッチが開く', 'Люк открывается'),
    'build.hatch.close': ('Hatch closes', '舱门关闭', 'ハッチが閉じる', 'Люк закрывается'),
    'wingman.pass': ('Wingman shoots past', '僚机近场飞掠', '僚機がかすめ飛ぶ', 'Ведомый проносится мимо'),
    'flight.hover': ('Thrusters trim the hover', '悬停微调', 'ホバリングの微調整', 'Двигатели держат зависание'),
    'flight.dive': ('Air rushes past', '俯冲气流', '急降下の風切り音', 'Свист воздуха в пике'),
    'flight.afterburn': ('Afterburner burns', '加力推进', 'アフターバーナー', 'Форсаж'),
    'flight.brake': ('Air brake', '空中制动', '空中制動', 'Торможение в воздухе'),
    'flight.touchdown': ('Soft touchdown', '轻触地面', '静かに着地', 'Мягкое касание'),
    'armor.visor_close': ('Visor closes', '面罩合拢', 'バイザーが閉じる', 'Забрало закрывается'),
    'armor.visor_open': ('Visor opens', '面罩开启', 'バイザーが開く', 'Забрало открывается'),
    'armor.servo': ('Joint servos', '关节伺服', '関節のサーボ', 'Сервоприводы суставов'),
    'armor.step': ('Heavy armored step', '重装迈步', '重装の足音', 'Тяжёлый шаг брони'),
    'armor.charge': ('Shield recharges', '护盾回充', 'シールドが充填される', 'Щит заряжается'),
    'armor.break': ('Shield breaks', '护盾破裂', 'シールドが破れる', 'Щит пробит'),
    'weapon.rocket.pass': ('Rocket flies past', '火箭掠过', 'ロケットがかすめる', 'Ракета пролетает мимо'),
    'power.spin': ('Drive starts', '动力启动', '動力が始動する', 'Привод запускается'),
    'power.warm': ('Drive warms up', '动力预热', '動力が暖まる', 'Привод прогревается'),
    'power.load': ('Power surges', '能源负载上升', '出力が上がる', 'Нагрузка растёт'),
    'power.cut': ('Thrust cuts out', '推进器异常断续', '推力が途切れる', 'Тяга обрывается'),
    'power.cool': ('Heat valve vents', '散热阀泄压', '放熱弁が開く', 'Клапан сбрасывает жар'),
    'power.fold': ('Mechanism unfolds and locks', '机构展开锁定', '機構が展開して固定される', 'Механизм раскрывается и фиксируется'),
})


# ---------------------------------------------------------------- the squad radio
put('command.mio_icif.wingman.', {
    'said': ('   Said %s s ago: %s', '   %s 秒前说过：%s', '   %s 秒前の通信：%s', '   Сказано %s с назад: %s'),
})
put('callout.mio_icif.wingman.', {
    'unit.1': ('Number One', '一号机', '一番機', 'Первый'),
    'unit.2': ('Number Two', '二号机', '二番機', 'Второй'),
    'unit.3': ('Number Three', '三号机', '三番機', 'Третий'),
    'unit.4': ('Number Four', '四号机', '四番機', 'Четвёртый'),
    'rescuing': ('Dangerous fall detected. %s is on the way', '检测到危险坠落，%s正在接应', '危険な落下を検知。%sが受け止めに向かう', 'Опасное падение. %s идёт на перехват'),
    'caught': ('%s: got you', '%s：已接住你', '%s：受け止めた', '%s: поймал'),
    'break_drive': ('%s: drive fault, breaking off', '%s动力异常，正在脱离', '%s、動力異常、離脱中', '%s: отказ тяги, выхожу из боя'),
    'break_off': ('%s: badly damaged, breaking off', '%s受损严重，正在脱离', '%s、大破、離脱中', '%s: тяжёлые повреждения, выхожу из боя'),
    'drive_failed': ('%s: drive fault, %s has failed', '%s动力异常：%s失效', '%s、動力異常：%sが故障', '%s: отказ тяги (%s)'),
    'part_failed': ('%s: %s has failed', '%s：%s失效', '%s：%sが故障', '%s: отказ — %s'),
    'relief': ('%s has taken over the guard from %s', '%s已接替%s护卫', '%sが%sの護衛を引き継いだ', '%s принял охрану, %s вышел'),
    'all_back': ('All units back in formation', '全员归队', '全機、編隊に復帰', 'Все в строю'),
    'reinforce': ('%s has left the hangar, joining as reinforcement', '%s已离库，前来增援', '%s、格納庫を発進、増援に向かう', '%s вышел из ангара на подмогу'),
    'eclipse_dark': ('Eclipse over, the suit decoheres', '食甚结束，进入失相阶段', '食甚終了、デコヒーレンスに入る', 'Затмение окончено, костюм теряет когерентность'),
    'eclipse_over': ('Eclipse over', '食甚结束', '食甚終了', 'Затмение окончено'),
})
put('mio_icif.configuration.', {
    'machine_sounds.tooltip': ('Working sounds of machines: their loops, starts, stops and the job-finished chime. Alarms, tools, flight and weapons still play. Soundproof Earmuffs mute the same sounds while worn.',
        '机器的工作声音：运转、启动、停机和完成提示。警报、工具、飞行与武器的声音不受影响。佩戴隔音耳罩时同样会静音这些声音。',
        '機械の作動音：運転、始動、停止、完了の合図。警報、工具、飛行、武器の音はそのまま鳴る。防音イヤーマフを着けている間も同じ音が消える。',
        'Рабочие звуки машин: работа, пуск, остановка и сигнал готовности. Тревоги, инструменты, полёт и оружие звучат как прежде. Звукоизолирующие наушники глушат те же звуки.'),
    'machine_acoustics': ('Dynamic acoustics', '动态声学', '動的音響', 'Динамическая акустика'),
    'machine_acoustics.tooltip': ('All sounds of the mod pass through the building: walls, doors, rooms and water change them, what flies past bends its pitch, load and faults of machines can be heard. Off: the game plays them, with a few simple loops.',
        '本模组的所有声音都会穿过建筑：墙、门、房间和水都会改变听感，掠过的物体有多普勒，机器的负载和故障也能听出来。关闭后由原版播放，只保留少量简单循环音。',
        'この MOD のすべての音が建物を通って届く：壁、扉、部屋、水が音を変え、通り過ぎるものは音程が曲がり、機械の負荷や故障も聞き分けられる。オフ：ゲーム標準の再生と簡単なループだけ。',
        'Все звуки мода проходят через постройку: стены, двери, помещения и вода меняют их, пролетающее меняет высоту тона, слышны нагрузка и неисправности машин. Выкл.: звук играет сама игра, с несколькими простыми петлями.'),
    'wingman_callout_sound': ('Squad radio', '战术通讯音', '編隊無線', 'Радио звена'),
    'wingman_callout_sound.tooltip': ('Short mechanical words with the callouts that matter: trouble, rescue, relief, all back. The other lines are only shown.',
        '重要通讯伴随简短的机械提示音：故障、救援、接替、全员归队。其余内容只显示字幕。',
        '重要な通信に短い機械音を付ける：故障、救助、引き継ぎ、全機復帰。ほかは字幕だけ。',
        'Короткие механические сигналы к важным сообщениям: неисправность, спасение, смена охраны, сбор. Остальное — только текстом.'),
    'wingman_callout_volume': ('Squad radio volume', '战术通讯音量', '編隊無線の音量', 'Громкость радио звена'),
    'wingman_callout_volume.tooltip': ('Volume of the squad radio (1.0 = default). 0 leaves the subtitles.', '战术通讯提示音的音量（1.0 为默认）。设为 0 时仍显示字幕。', '編隊無線の音量（1.0 が標準）。0 でも字幕は出る。', 'Громкость радио звена (1.0 — обычная). При 0 остаются субтитры.'),
    'wingman_voice': ('Radio read aloud', '合成语音朗读', '合成音声で読み上げ', 'Чтение вслух'),
    'wingman_voice.tooltip': ('The voice of the operating system reads the callouts that come with a sound. Its volume is that of the system.', '用操作系统的合成语音朗读带提示音的通讯。音量由系统决定。', '音の付く通信を OS の合成音声が読み上げる。音量は OS の設定による。', 'Системный голос читает сообщения, которые идут со звуком. Громкость задаёт система.'),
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
