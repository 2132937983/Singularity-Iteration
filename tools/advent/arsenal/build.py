#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
"""Makes every thing in the hand. usage: build.py [--check] [name...]"""
import importlib, sys

from kit import OUT

FAMILIES = ['electric', 'manual', 'melee', 'ranged', 'instruments', 'cards']


def things():
    for f in FAMILIES:
        try:
            m = importlib.import_module(f)
        except ModuleNotFoundError as e:
            if e.name != f:
                raise
            continue
        for make in m.ALL:
            yield make()


def main():
    check, only = '--check' in sys.argv, [a for a in sys.argv[1:] if not a.startswith('-')]
    (OUT / 'handheld').mkdir(exist_ok=True)
    (OUT / 'textures/item/handheld').mkdir(exist_ok=True)
    stale, names, solids, size = [], [], 0, 0
    for t in things():
        names.append(t.name)
        if only and not any(o in t.name for o in only):
            continue
        text, png, n = t.write()
        solids += n
        size += len(text) + len(png)
        for path, data in ((OUT / f'handheld/{t.name}.json', text.encode()), (OUT / f'textures/item/handheld/{t.name}.png', png)):
            if not path.exists() or path.read_bytes() != data:
                stale.append(path.name)
                if not check:
                    path.write_bytes(data)
    if not only:
        for folder, end in ((OUT / 'handheld', '.json'), (OUT / 'textures/item/handheld', '.png')):
            for p in folder.glob('*' + end):
                if p.name[:-len(end)] not in names:
                    stale.append('left over ' + p.name)
                    if not check:
                        p.unlink()
    if check and stale:
        sys.exit('out of date: ' + ', '.join(stale[:6]))
    print(f'{len(names)} things, {solids} solids, {size // 1024} KB')


if __name__ == '__main__':
    main()
