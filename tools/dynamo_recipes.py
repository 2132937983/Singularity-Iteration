#!/usr/bin/env python3
"""0.1.11.455 (PROJECT DYNAMO): the times and energies of the mod's own recipes.

Every pair is listed with its old and its new value, thus the run is repeatable and --check says what is left to do.
Only the numbers change; the ids, the ingredients, the results and the layout of the files stay.
"""
import glob, json, re, sys

ROOT = 'src/main/resources/data/mio_icif/recipe/'
T, E = 'processingtime', 'energypertick'
# type -> {(time, EU/t or None): (time, EU/t or None)}
TIMED = {
    'compressor': {(100, 5): (65, 5), (400, 20): (240, 20), (500, 25): (300, 25), (300, 15): (190, 15), (200, 10): (130, 10),
                   (400, 32): (240, 32), (600, 30): (360, 30), (150, 8): (100, 8)},
    'extractor': {(100, 10): (60, 10), (300, None): (190, None), (50, 5): (30, 5), (150, 12): (90, 12)},
    'metal_former_rolling': {(300, None): (180, None), (100, 10): (60, 10), (200, None): (120, None), (200, 20): (120, 20)},
    'metal_former_extruding': {(200, None): (120, None), (300, None): (180, None), (400, None): (240, None), (200, 10): (120, 10)},
    'metal_former_cutting': {(200, None): (120, None)},
    'block_cutter': {(100, 2): (60, 2), (150, 16): (90, 16), (750, 16): (450, 16), (1200, 16): (720, 16)},
    'washer': {(200, 10): (125, 10)},
    'centrifuge': {(1200, None): (720, None)},
    'dynamic_canning': {(100, 5): (60, 5)},
    'fluid_refining': {(10, 8): (6, 8)},
    'neutron_polymerizer': {(1500, 1536): (1000, 1536)},
}
# type -> field -> {old: new}
PLAIN = {
    'blast_furnace': ('duration', {2400: 1500, 1000: 600, 750: 450, 6000: 3600}),
    'molecular_transformer': ('eu_cost', {9000000: 6300000, 60000: 42000, 70000: 49000, 15500000: 10850000, 1000000: 700000,
                              2108000000: 1475600000, 750000: 525000, 500000: 350000, 50000: 35000, 120000000: 84000000, 90000: 63000}),
    'fermenter': ('heat', {4000: 3000}),
}


def main():
    check, changed, unknown = '--check' in sys.argv, 0, []
    for path in sorted(glob.glob(ROOT + '**/*.json', recursive=True)):
        raw = open(path, encoding='utf-8', newline='').read()
        data = json.loads(raw)
        kind = data.get('type', '').replace('mio_icif:', '')
        new = raw
        if kind in TIMED and T in data:
            eu = data.get(E, data.get('energyPerTick'))
            table = TIMED[kind]
            if (data[T], eu) in table:
                new = re.sub(r'("%s"\s*:\s*)%d\b' % (T, data[T]), r'\g<1>%d' % table[(data[T], eu)][0], raw, count=1)
            elif (data[T], eu) not in table.values():
                unknown.append((path, data[T], eu))
        elif kind in PLAIN and PLAIN[kind][0] in data:
            field, table = PLAIN[kind]
            if data[field] in table:
                new = re.sub(r'("%s"\s*:\s*)%d\b' % (field, data[field]), r'\g<1>%d' % table[data[field]], raw, count=1)
            elif data[field] not in table.values():
                unknown.append((path, data[field]))
        if new != raw:
            json.loads(new)
            changed += 1
            if not check: open(path, 'w', encoding='utf-8', newline='').write(new)
    for u in unknown: print('no rule for', *u)
    print(f"{changed} recipe files {'to change' if check else 'changed'}")
    return 1 if unknown or check and changed else 0


if __name__ == '__main__': sys.exit(main())
