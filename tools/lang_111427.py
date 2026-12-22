#!/usr/bin/env python3
"""0.1.11.427 language values (en_us / zh_cn / ja_jp / ru_ru): one automatic Wingman behaviour (no modes), its
intents on the squad cards, the short squad page of the wheel and the manual settings of the console.
A value per language; a language left out keeps its current value. Idempotent; keeps the line endings of each file. With
--check it only reports missing or different keys and removed keys that are still present.
Usage: lang_111427.py <repo root> [--check]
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
    'gui.mio_icif.command.sub.close': v('Back to me', '回我身边', 'そばに戻れ', 'Ко мне'),
    'gui.mio_icif.command.sub.free': v('Act freely', '自由行动', '自由行動', 'Действуйте сами'),
    'gui.mio_icif.command.desc.order_here': v('Aim at a creature: attack it. At a block: hold there. At the sky: hold where they are. Shift: clear the area', '指着生物就打它，指着方块就守那里，指着天空就原地驻守；按住 Shift 清扫那片区域', '生物を狙えば攻撃、ブロックならそこを守る、空ならその場を守る。Shift で区域を掃討', 'Существо в прицеле — атаковать, блок — держать там, небо — держать на месте. Shift — зачистить район'),
    'gui.mio_icif.command.desc.order_close': v('Break off at once and stay by you; they join in when you attack', '马上脱离战斗，回到你身边；你一动手，它们就跟上', 'すぐに戦闘を離れてそばに付く。あなたが攻撃すると加わる', 'Сразу выйти из боя и держаться рядом; вступят в бой, когда вы ударите'),
    'gui.mio_icif.command.desc.order_free': v('They judge for themselves again', '让它们重新自己判断', '再び自分で判断させる', 'Снова действуют сами'),
    'gui.mio_icif.command.action.5': v('BACK TO YOU', '回你身边', 'そばに戻る', 'К ВАМ'),
    'gui.mio_icif.command.action.5.off': v('ACT FREELY', '自由行动', '自由行動', 'САМОСТОЯТЕЛЬНО'),
    'gui.mio_icif.wingman.mode.auto': v('Automatic', '自动', '自動', 'Авто'),
    'gui.mio_icif.wingman.mode.close': v('By your side', '贴身护卫', 'そばで護衛', 'Рядом с вами'),
    'gui.mio_icif.armory_console.card.deploy.tip': v('Send it out as a Wingman.', '作为僚机出动。', '僚機として出撃する。', 'Отправить ведомым.'),
    'gui.mio_icif.armory_console.manual': v('Manual settings', '手动设置', '手動設定', 'Ручные настройки'),
    'gui.mio_icif.armory_console.manual.who': v('For: %s', '对象：%s', '対象：%s', 'Кому: %s'),
    'gui.mio_icif.armory_console.manual.mixed': v('mixed', '不一致', '混在', 'разные'),
    'gui.mio_icif.armory_console.manual.role': v('Role: %s', '分工：%s', '役割：%s', 'Роль: %s'),
    'gui.mio_icif.armory_console.manual.fire_auto': v('Free to fire', '自由开火', '射撃自由', 'Огонь свободный'),
    'gui.mio_icif.armory_console.manual.tip0': v('Click: whom these settings are for, all Wingmen or one. The Wingmen decide all of this by themselves; you need not set anything.', '点击：切换这些设置的对象，全部僚机或其中一架。这些事僚机都会自己决定，不设置也没关系。', 'クリック：設定の対象（全機か 1 機）を切り替える。どれも僚機が自分で決めるので、設定しなくてもよい。', 'Нажмите: для кого настройки, для всех ведомых или одного. Ведомые решают всё сами, настраивать не обязательно.'),
    'gui.mio_icif.armory_console.manual.tip1': v('Click: automatic stance (by the terrain), always in the air, or always on foot.', '点击：自动立场（按地形）、一直在空中、一直在地面。', 'クリック：自動スタンス（地形による）、常に空中、常に地上。', 'Нажмите: авто (по местности), всегда в воздухе или всегда на земле.'),
    'gui.mio_icif.armory_console.manual.tip2': v('Click with one Wingman chosen: its next role. With all chosen: every role automatic again.', '选中一架时点击：换下一个分工。选中全部时：都改回自动分工。', '1 機を選んでクリック：次の役割。全機を選んでいるとき：すべて自動に戻す。', 'Выбран один ведомый: следующая роль. Выбраны все: снова автоматические роли.'),
    'gui.mio_icif.armory_console.manual.tip3': v('Click: cease fire or free to fire. Under cease fire they pick no targets of their own, but still stop projectiles at you.', '点击：停火或自由开火。停火时不再自己挑目标，但仍会拦截射向你的弹射物。', 'クリック：撃ち方やめ、または射撃自由。撃ち方やめの間は自分で目標を選ばないが、あなたへの飛び道具は迎撃する。', 'Нажмите: прекратить огонь или стрелять свободно. Не выбирают целей, но сбивают снаряды, летящие в вас.'),
    'gui.mio_icif.wingman.intent.follow': v('In formation', '编队跟随', '編隊', 'В строю'),
    'gui.mio_icif.wingman.intent.protect': v('Protects you: %s', '护你：%s', '守る：%s', 'Защита: %s'),
    'gui.mio_icif.wingman.intent.protect.plain': v('Protects you', '保护你', 'あなたを守る', 'Защищает вас'),
    'gui.mio_icif.wingman.intent.intercept': v('Shot down a projectile', '拦下弹射物', '飛び道具を迎撃', 'Сбил снаряд'),
    'gui.mio_icif.wingman.intent.called': v('Your target: %s', '你的目标：%s', '指名：%s', 'Ваша цель: %s'),
    'gui.mio_icif.wingman.intent.called.plain': v('Your target', '打你的目标', '指名の目標', 'Ваша цель'),
    'gui.mio_icif.wingman.intent.fight': v('Clears: %s', '清场：%s', '掃討：%s', 'Бой: %s'),
    'gui.mio_icif.wingman.intent.fight.plain': v('Clears the area', '清场', '掃討中', 'Зачистка'),
    'gui.mio_icif.wingman.intent.wait': v('Next at: %s', '等位：%s', '順番待ち：%s', 'Ждёт: %s'),
    'gui.mio_icif.wingman.intent.wait.plain': v('Waits its turn', '等位', '順番待ち', 'Ждёт очереди'),
    'gui.mio_icif.wingman.intent.assist': v('Helps against: %s', '支援：%s', '支援：%s', 'Помощь: %s'),
    'gui.mio_icif.wingman.intent.assist.plain': v('Helps a squadmate', '支援队友', '仲間を支援', 'Помогает'),
    'gui.mio_icif.wingman.intent.withdraw': v('Badly hurt, breaks off', '残血脱离', '損傷大・離脱', 'Ранен, отходит'),
    'gui.mio_icif.wingman.intent.close': v('By your side', '贴身护卫', 'そばで護衛', 'Рядом с вами'),
    'mio_icif.configuration.wingmen.scanRange.tooltip': v('Blocks around the owner.', '主人周围的格数。', '主人の周りのブロック数。', 'Блоков вокруг владельца.'),
}

REMOVE = [
    'gui.mio_icif.armory_console.squad.mode',
    'gui.mio_icif.wingman.mode.cycle',
    'message.mio_icif.wingman.mode',
    'gui.mio_icif.wingman.mode.offensive',
    'gui.mio_icif.wingman.mode.offensive.tip',
    'gui.mio_icif.wingman.mode_short.offensive',
    'gui.mio_icif.command.desc.mode_offensive',
    'gui.mio_icif.wingman.mode.dispersal',
    'gui.mio_icif.wingman.mode.dispersal.tip',
    'gui.mio_icif.wingman.mode_short.dispersal',
    'gui.mio_icif.command.desc.mode_dispersal',
    'gui.mio_icif.wingman.mode.escort',
    'gui.mio_icif.wingman.mode.escort.tip',
    'gui.mio_icif.wingman.mode_short.escort',
    'gui.mio_icif.command.desc.mode_escort',
    'gui.mio_icif.command.sub.squad',
    'gui.mio_icif.command.action.6',
    'gui.mio_icif.command.action.17',
    'gui.mio_icif.command.sub.follow_squad',
    'gui.mio_icif.command.sub.deploy_all',
    'gui.mio_icif.command.sub.form_up',
    'gui.mio_icif.command.sub.retreat',
    'gui.mio_icif.command.sub.hold_here',
    'gui.mio_icif.command.sub.cease_fire',
    'gui.mio_icif.command.sub.free_fire',
    'gui.mio_icif.command.sub.role_next',
    'gui.mio_icif.command.sub.role_auto',
    'gui.mio_icif.command.page.mode',
    'gui.mio_icif.command.back',
    'gui.mio_icif.command.need_target',
    'gui.mio_icif.command.sub.suppress',
    'gui.mio_icif.command.sub.mode_menu',
    'gui.mio_icif.command.desc.order_focus',
    'gui.mio_icif.command.desc.order_suppress',
    'gui.mio_icif.command.desc.order_hold_point',
    'gui.mio_icif.command.desc.order_form_up',
    'gui.mio_icif.command.desc.order_retreat',
    'gui.mio_icif.command.desc.order_cease',
    'gui.mio_icif.command.desc.order_role',
    'gui.mio_icif.command.desc.order_hold_here',
    'gui.mio_icif.command.desc.squad_follow',
    'gui.mio_icif.command.desc.stance_auto',
    'gui.mio_icif.command.desc.stance_air',
    'gui.mio_icif.command.desc.stance_ground',
    'gui.mio_icif.command.desc.suit_deploy_all',
    'gui.mio_icif.command.desc.mode_menu',
]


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
