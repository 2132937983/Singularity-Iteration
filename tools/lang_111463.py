#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
"""Language keys of PROJECT ASCENSION (0.1.11.463 on). Idempotent; keeps line ends. usage: lang_111463.py [--check]"""
import json, pathlib, re, sys

LANG = pathlib.Path(__file__).resolve().parents[1] / 'src/main/resources/assets/mio_icif/lang'
# key it stands after -> key -> (en_us, zh_cn, ja_jp, ru_ru); a text of None keeps what is there
KEYS = {
    'mio_icif.configuration.visor_boot.tooltip': {
        'mio_icif.configuration.suit_up_style': ('Suit-up style', '着装方式', 'スーツ装着スタイル', 'Стиль надевания костюма'),
        'mio_icif.configuration.suit_up_style.tooltip': (
            'How a called suit closes round you. ADAPTIVE: as the moment allows, long in peace, short in a fight, at once in danger. COMPLETE, STANDARD, QUICK: always so. MINIMAL: each piece comes as one. Your armor protects you the same with each of them.',
            '召唤来的战甲怎样合到身上。ADAPTIVE：看情况，平时从容，战斗中缩短，危急时立刻完成。COMPLETE、STANDARD、QUICK：固定用完整、标准、快速。MINIMAL：每件整体到位。无论选哪种，防护都一样。',
            '呼び出したスーツの閉じ方。ADAPTIVE：状況に応じて、平時はゆっくり、戦闘中は短く、危険時は即座に。COMPLETE、STANDARD、QUICK：常にその長さ。MINIMAL：各部位がひとまとまりで届きます。どれを選んでも防御は同じです。',
            'Как вызванный костюм смыкается на вас. ADAPTIVE: по обстановке — долго в покое, коротко в бою, сразу в опасности. COMPLETE, STANDARD, QUICK: всегда так. MINIMAL: каждая часть приходит целиком. Защита во всех случаях одинакова.'),
    },
    'mio_icif.configuration.muzzle_flash.tooltip': {
        'mio_icif.configuration.handheld_models': ('Built hand models', '手持立体模型', '手持ち立体モデル', 'Объёмные модели в руках'),
        'mio_icif.configuration.handheld_models.tooltip': (
            'Tools and weapons in the hand are built models with moving parts, held by your own hands. Off: the flat pictures, held as before. The pictures in the inventory are the same in both cases.',
            '手里的工具和武器是带活动部件的立体模型，由你自己的双手握持。关闭后用回原来的平面图片和旧握法。两种情况下物品栏图标都不变。',
            '手に持つ工具と武器は、可動部品のある立体モデルになり、自分の両手で握ります。オフ：従来の平面画像と持ち方。インベントリのアイコンはどちらでも同じです。',
            'Инструменты и оружие в руках — объёмные модели с подвижными частями, которые вы держите своими руками. Выключено: плоские картинки, как раньше. Значки в инвентаре в обоих случаях одинаковы.'),
        'mio_icif.configuration.tool_reach': ('Outline of area tools', '范围工具轮廓', '範囲ツールの輪郭', 'Контур инструментов по площади'),
        'mio_icif.configuration.tool_reach.tooltip': (
            'An area drill, a felling chainsaw and the electric hoe show a thin line round all that the next blow takes.',
            '范围钻头、伐木模式的电锯和电锄会用细线框出下一次动作会处理的全部方块。',
            '範囲モードのドリル、伐採モードのチェーンソー、電動クワは、次の一回で処理する全ブロックを細い線で囲みます。',
            'Бур по площади, пила в режиме валки и электромотыга обводят тонкой линией всё, что заберёт следующий удар.'),
    },
    'gui.mio_icif.command.page.actions': {
        'gui.mio_icif.command.page.arms': ('Armory', '武装', '武装', 'Арсенал'),
        'gui.mio_icif.command.arms.hint': (
            'The six suits of your Armory. Shift: Wingmen follow', '武装库里的六套装备，位置不变。Shift：僚机随行',
            '武装庫の六つの装備一式。Shift：ウィングマンも出撃', 'Шесть комплектов арсенала. Shift: ведомые следом'),
        'gui.mio_icif.command.arms.asking': ('Asking the Armory…', '正在询问武装库…', '武装庫に問い合わせ中…', 'Запрос арсенала…'),
        # %1$s what it is for, %2$s pieces, %3$s EU
        'gui.mio_icif.command.arms.suit': ('%1$s · %2$s pieces · about %3$s EU', '%1$s · %2$s 件 · 约 %3$s EU', '%1$s · %2$s 点 · 約 %3$s EU', '%1$s · частей: %2$s · около %3$s EU'),
        'gui.mio_icif.command.arms.with_squad': ('%s · Shift: Wingmen follow', '%s · Shift：僚机随行', '%s · Shift：ウィングマンも出撃', '%s · Shift: ведомые следом'),
        'gui.mio_icif.command.arms.worn': ('You wear this suit', '这一套就在你身上', 'この一式は装着中です', 'Этот комплект на вас'),
        'gui.mio_icif.command.arms.empty': ('This place is empty', '这个架位是空的', 'この場所は空です', 'Это место пусто'),
        'gui.mio_icif.command.arms.out': ('This suit flies as a Wingman', '这一套正作为僚机在外', 'この一式はウィングマンとして出撃中です', 'Этот комплект летает ведомым'),
        'gui.mio_icif.command.arms.no_remote': ('No paired Armory Remote with you', '身上没有配对好的武装库遥控器', 'ペアリング済みの武装庫リモコンがありません', 'Нет привязанного пульта арсенала'),
        'gui.mio_icif.command.arms.home': ('Send home', '送回', '返送', 'Вернуть'),
        'gui.mio_icif.command.arms.home_desc': ('What you wear flies back to the Armory', '身上的装备飞回武装库', '身に着けた装備が武装庫へ戻ります', 'Снаряжение летит обратно в арсенал'),
        'gui.mio_icif.command.arms.home_to': ('What you wear flies back to its place: %s', '身上的装备飞回原来的架位：%s', '身に着けた装備が元の場所へ戻ります：%s', 'Снаряжение летит на своё место: %s'),
        'gui.mio_icif.command.mission.none': ('Empty', '空', '空', 'Пусто'),
        'gui.mio_icif.command.mission.tools': ('Tools', '工具', '工具', 'Инструменты'),
        'gui.mio_icif.command.mission.mining': ('Mining', '采矿', '採掘', 'Добыча'),
        'gui.mio_icif.command.mission.building': ('Construction', '工业建设', '工業建設', 'Строительство'),
        'gui.mio_icif.command.mission.exploring': ('Exploration', '探索', '探索', 'Разведка'),
        'gui.mio_icif.command.mission.mobility': ('High mobility', '高速机动', '高速機動', 'Манёвр'),
        'gui.mio_icif.command.mission.sky': ('Air combat', '空中作战', '空中戦闘', 'Воздушный бой'),
        'gui.mio_icif.command.mission.guard': ('Heavy protection', '重型防护', '重防護', 'Тяжёлая защита'),
        'gui.mio_icif.command.mission.hazard': ('Hazard protection', '特殊环境', '特殊環境', 'Опасная среда'),
        'gui.mio_icif.command.mission.combat': ('Combat', '作战', '戦闘', 'Бой'),
        'gui.mio_icif.command.mission.all_round': ('All-round', '综合武装', '総合武装', 'Универсальный'),
    },
    'gui.mio_icif.piece_call.call': {
        'gui.mio_icif.piece_call.from': ('%1$s from %2$s', '%1$s，来自 %2$s', '%1$s（%2$s から）', '%1$s из «%2$s»'),
        'gui.mio_icif.piece_call.more': ('%1$s · scroll: %2$s stored', '%1$s · 滚轮换一件（共 %2$s 件）', '%1$s · ホイールで切替（%2$s 点）', '%1$s · колесо: всего %2$s'),
    },
    'message.mio_icif.armory.piece_called': {
        'message.mio_icif.armory.summoned_squad': ('%1$s launched, %2$s EU. %3$s Wingmen follow', '%1$s 已升空，耗 %2$s EU，%3$s 架僚机随后到', '%1$s 発進、%2$s EU。ウィングマン %3$s 機が続きます', '%1$s в пути, %2$s EU. Следом ведомых: %3$s'),
    },
}
ORDER = ('en_us', 'zh_cn', 'ja_jp', 'ru_ru')


def main():
    check, bad = '--check' in sys.argv, []
    for n, lang in enumerate(ORDER):
        path = LANG / f'{lang}.json'
        raw = path.read_bytes().decode('utf-8')
        nl, text = '\r\n' if '\r\n' in raw else '\n', raw
        for anchor, keys in KEYS.items():
            after = anchor
            for key, texts in keys.items():
                value = texts[n]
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
