#!/usr/bin/env python3
"""0.1.11.442 language values (en_us / zh_cn / ja_jp / ru_ru): a finished scan saves itself, the
screen says why it cannot, and to store a pattern takes no EU.
A value per language; a language left out keeps its current value. Idempotent; keeps the line endings of each file. With
--check it only reports missing or different keys and removed keys that are still present.
Usage: lang_111442.py <repo root> [--check]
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
    'gui.mio_icif.scanner.discard.hint': v('Discard the pattern that waits for a place', '丢弃等待保存的模式', '保存待ちのパターンを破棄します', 'Сбросить шаблон, который ждёт места'),
    'gui.mio_icif.scanner.state.no_storage.hint': v('To scan, put in an empty crystal or place a Pattern Storage with room beside it.', '要开始扫描，请放入空白水晶，或在旁边放一台有空位的模式存储机。扫描完成后自动保存。', None, None),
    'gui.mio_icif.scanner.state.paused': v('Paused: no place to save', '已暂停：没有保存位置', '一時停止：保存先なし', 'Пауза: некуда сохранить'),
    'gui.mio_icif.scanner.state.paused.hint': v('Put in an empty crystal or place a Pattern Storage with room beside it. The scan then goes on.', '放入空白水晶，或在旁边放一台有空位的模式存储机，就会接着扫描。', '空のクリスタルを入れるか、空きのあるパターンストレージを隣に置くと、続きからスキャンします。', 'Вставьте пустой кристалл или поставьте рядом хранилище шаблонов со свободным местом, и сканирование продолжится.'),
    'gui.mio_icif.scanner.state.completed': v('Finished, waiting to save', '扫描完成，等待保存', '完了、保存待ち', 'Готово, ждёт сохранения'),
    'gui.mio_icif.scanner.state.completed.hint': v('Put in an empty crystal or place a Pattern Storage with room beside it. The pattern is then saved by itself.', '放入空白水晶，或在旁边放一台有空位的模式存储机，就会自动保存。', '空のクリスタルを入れるか、空きのあるパターンストレージを隣に置くと、自動で保存します。', 'Вставьте пустой кристалл или поставьте рядом хранилище шаблонов со свободным местом, и шаблон сохранится сам.'),
    'gui.mio_icif.scanner.state.crystal_used': v('Crystal has another pattern', '水晶里已有别的模式', 'クリスタルは使用済み', 'Кристалл уже занят'),
    'gui.mio_icif.scanner.state.crystal_used.hint': v('Use an empty crystal, or place a Pattern Storage with room beside it.', '请换成空白水晶，或在旁边放一台有空位的模式存储机。', '空のクリスタルに替えるか、空きのあるパターンストレージを隣に置いてください。', 'Вставьте пустой кристалл или поставьте рядом хранилище шаблонов со свободным местом.'),
    'gui.mio_icif.scanner.state.storage_full': v('Pattern Storage is full', '模式存储机已满', 'パターンストレージが満杯', 'Хранилище шаблонов заполнено'),
    'gui.mio_icif.scanner.state.storage_full.hint': v('The Pattern Storage beside it already has 64 patterns. Put in an empty crystal, or place another one.', '旁边的模式存储机已经存满 64 个模式。请放入空白水晶，或再放一台。', '隣のパターンストレージには 64 個のパターンがあります。空のクリスタルを入れるか、もう 1 台置いてください。', 'В соседнем хранилище уже 64 шаблона. Вставьте пустой кристалл или поставьте ещё одно.'),
    'gui.mio_icif.scanner.state.saved_crystal': v('Saved to the crystal', '已存入水晶', 'クリスタルに保存しました', 'Сохранено в кристалл'),
    'gui.mio_icif.scanner.state.saved_crystal.hint': v('Put the crystal into a Replicator, or import it into a Pattern Storage.', '把水晶放进复制机就能复制，也可以导入模式存储机。', 'クリスタルを複製機に入れるか、パターンストレージに取り込んでください。', 'Вставьте кристалл в репликатор или импортируйте его в хранилище шаблонов.'),
    'gui.mio_icif.scanner.state.saved_storage': v('Saved to the Pattern Storage', '已存入模式存储机', 'パターンストレージに保存しました', 'Сохранено в хранилище шаблонов'),
    'gui.mio_icif.scanner.state.saved_storage.hint': v('A Replicator beside the Pattern Storage can copy it now.', '旁边的复制机现在就能复制它。', 'パターンストレージの隣の複製機で複製できます。', 'Репликатор рядом с хранилищем уже может его копировать.'),
    'gui.mio_icif.pattern_storage.import.hint': v("Copies the crystal's pattern into the storage. The crystal keeps it. Uses no EU.", '把水晶里的模式存进来，水晶里的模式会保留。不耗电。', 'クリスタルのパターンを取り込みます。クリスタルにも残ります。EU は使いません。', 'Копирует шаблон из кристалла, в кристалле он остаётся. Не тратит EU.'),
    'gui.mio_icif.pattern_storage.empty.hint': v('No patterns yet. Import one from a crystal, or place a Scanner beside it: it saves by itself.', '还没有模式。可以从水晶导入，也可以在旁边放模式扫描机，扫描完会自动存进来。', 'パターンがありません。クリスタルから取り込むか、隣にスキャナーを置くと自動で保存されます。', 'Шаблонов нет. Импортируйте из кристалла или поставьте рядом сканер: он сохраняет сам.'),
}

REMOVE = [
    'gui.mio_icif.scanner.save',
    'gui.mio_icif.scanner.save.hint',
    'gui.mio_icif.scanner.state.transfer_error',
    'gui.mio_icif.scanner.state.transfer_error.hint',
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
