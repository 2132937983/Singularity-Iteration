#!/usr/bin/env python3
"""0.1.11.455: what the big goals cost in machine power and machine time, before and after.

Walks the recipe files of the mod from raw materials up to a goal and keeps, for every item, the way with the least EU. The
"before" side reads the recipes of the base commit (git), the "after" side the working tree. The result goes to costs.json,
which the lab page shows. An approximation: one machine without upgrades that starts cold (nothing for running on), every ore
at the stock hardness, vanilla items without a machine recipe cost nothing, fluids cost nothing.

  python3 tools/industrial_lab/costs.py [base commit]
"""
import io, json, math, os, subprocess, sys, tarfile

BASE = next((a for a in sys.argv[1:] if a[0] != '-'), '9051d992d')
RES = 'src/main/resources/'
# recipe type -> (ticks, EU/t) a recipe without its own numbers runs at: before, after
STOCK = {'powder': ((300, 2), (200, 2)), 'compressor': ((300, 2), (200, 2)), 'extractor': ((300, 2), (200, 2)),
         'metal_former_rolling': ((200, 10), (120, 10)), 'metal_former_extruding': ((200, 10), (120, 10)), 'metal_former_cutting': ((200, 10), (120, 10)),
         'centrifuge': ((500, 48), (300, 48)), 'washer': ((400, 16), (250, 16)), 'block_cutter': ((900, 48), (540, 48)),
         'canning': ((200, 10), (100, 10)), 'neutron_polymerizer': ((1500, 1536), (1000, 1536))}
SMELT, BLAST = ((100, 3), (70, 3)), ((40, 8000), (25, 8000))
TRANSFORMER_EU_T = 32768


def tree(ref):
    """path -> parsed json of the recipes and item tags at a commit (None: the working tree)."""
    out = {}
    if ref is None:
        for root in (RES + 'data',):
            for d, _, files in os.walk(root):
                for f in files:
                    if f.endswith('.json') and ('/recipe' in d or '/tags/item' in d): out[os.path.join(d, f)] = json.load(open(os.path.join(d, f), encoding='utf-8'))
        return out
    data = subprocess.run(['git', 'archive', ref, RES + 'data'], check=True, capture_output=True).stdout
    with tarfile.open(fileobj=io.BytesIO(data)) as tar:
        for m in tar:
            if m.name.endswith('.json') and ('/recipe/' in m.name or '/tags/item/' in m.name): out[m.name] = json.load(tar.extractfile(m))
    return out


def tags(files):
    raw = {}
    for path, d in files.items():
        if '/tags/item/' not in path: continue
        space, name = path[len(RES + 'data/'):-5].split('/tags/item/')
        raw[space + ':' + name] = [v if isinstance(v, str) else v['id'] for v in d.get('values', [])]
    def flat(tag, seen=()):
        for v in raw.get(tag, []):
            if v.startswith('#'):
                if v[1:] not in seen: yield from flat(v[1:], seen + (tag,))
            else: yield v
    return {t: list(flat(t)) for t in raw}


def options(ingredient, tag):
    if isinstance(ingredient, list): return [o for i in ingredient for o in options(i, tag)]
    if 'item' in ingredient: return [ingredient['item']]
    if 'tag' in ingredient: return tag.get(ingredient['tag']) or ['#' + ingredient['tag']]
    return [o for i in ingredient.get('children', ingredient.get('ingredients', [])) for o in options(i, tag)] or (options(ingredient['ingredient'], tag) if 'ingredient' in ingredient else [])


def recipes(files, side):
    tag, out = tags(files), []
    for path, d in files.items():
        if '/recipe/' not in path or '/compat/' in path or '"mod_loaded"' in json.dumps(d): continue
        kind = d.get('type', '').replace('mio_icif:', '')
        res = d.get('result') or (d.get('results') or [None])[0]
        if isinstance(res, list): res = res[0] if res else None
        if isinstance(res, str): res = {'id': res}
        if not isinstance(res, dict) or not (res.get('id') or res.get('item')): continue
        item, n = res.get('id') or res['item'], res.get('count', 1)
        need, eu, ticks = [], 0, 0
        if kind in ('minecraft:crafting_shaped', 'charge_carrying'):
            if 'pattern' not in d: continue
            for row in d['pattern']:
                for c in row:
                    if c != ' ': need.append((options(d['key'][c], tag), 1))
        elif kind in ('minecraft:crafting_shapeless', 'charge_carrying_shapeless'):
            need = [(options(i, tag), 1) for i in d['ingredients']]
        elif kind == 'minecraft:smelting':
            need, (ticks, p) = [(options(d['ingredient'], tag), 1)], SMELT[side]; eu = ticks * p
        elif kind == 'blast_furnace':
            need, (ticks, p) = [(options(d.get('ingredient', {}), tag), d.get('count', 1))], BLAST[side]; eu = ticks * p
        elif kind == 'molecular_transformer':
            need, eu = [(options(d.get('ingredient', d.get('input', {})), tag), d.get('count', 1))], d['eu_cost']
            ticks = eu / TRANSFORMER_EU_T
        elif kind in STOCK:
            t, p = STOCK[kind][side]
            t = d.get('processingtime', t); t = STOCK[kind][side][0] if t is None or t < 0 else t
            p = d.get('energypertick', d.get('energyPerTick', p)); p = STOCK[kind][side][1] if p is None or p < 0 else p
            ingredient = d.get('ingredient') or d.get('input') or d.get('ingredients')
            if not ingredient: continue
            need, ticks, eu = [(options(ingredient, tag), d.get('count', 1))], t, t * p
        else: continue
        if any(not o for o, _ in need): continue
        out.append((item, n, need, eu, ticks))
    return out


def solve(rs):
    made = {r[0] for r in rs}
    cost = {}
    def price(names):
        best = None
        for name in names:
            c = cost.get(name)
            if c is None and name not in made: c = (0.0, 0.0)
            if c is not None and (best is None or c < best): best = c
        return best
    raw = {'minecraft:raw_iron', 'minecraft:raw_gold', 'minecraft:raw_copper', 'minecraft:coal', 'minecraft:redstone', 'minecraft:diamond', 'minecraft:lapis_lazuli',
           'minecraft:glowstone_dust', 'minecraft:quartz', 'minecraft:emerald', 'minecraft:sand', 'minecraft:gravel', 'minecraft:cobblestone', 'minecraft:stone', 'minecraft:clay_ball',
           'minecraft:netherite_scrap', 'minecraft:nether_star', 'minecraft:flint', 'minecraft:string', 'minecraft:stick', 'minecraft:white_wool', 'minecraft:blue_wool', 'minecraft:obsidian',
           'minecraft:slime_ball', 'minecraft:ender_pearl', 'minecraft:blaze_rod', 'minecraft:gunpowder', 'minecraft:ghast_tear'}
    for item in made:
        if item in raw or item.startswith('mio_icif:') and ('raw_' in item or item.endswith('_ore')): cost[item] = (0.0, 0.0)
    for _ in range(60):
        changed = False
        for item, n, need, eu, ticks in rs:
            total, time = eu, ticks
            for names, k in need:
                c = price(names)
                if c is None: break
                total += c[0] * k; time += c[1] * k
            else:
                new = (total / n, time / n)
                if item not in cost or new[0] < cost[item][0] - 1e-6: cost[item] = new; changed = True
        if not changed: break
    return cost


def main():
    before, after = solve(recipes(tree(BASE), 0)), solve(recipes(tree(None), 1))
    names = sorted(k for k in after if k.startswith('mio_icif:'))
    if '--list' in sys.argv: print('\n'.join('%-60s %14.0f %14.0f' % (k, before.get(k, (0, 0))[0], after[k][0]) for k in names)); return
    rows, missing = [], []
    for zh, key in json.load(open('tools/industrial_lab/goals.json', encoding='utf-8')):
        key = 'mio_icif:' + key
        if key not in before or key not in after: missing.append(key); continue
        rows.append(dict(name=zh, item=key, euBefore=round(before[key][0]), euAfter=round(after[key][0]), hoursBefore=round(before[key][1] / 72000, 3), hoursAfter=round(after[key][1] / 72000, 3)))
    json.dump(rows, open('tools/industrial_lab/costs.json', 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
    for r in rows: print('%-16s %14d EU -> %14d EU  %8.3f h -> %8.3f h' % (r['name'], r['euBefore'], r['euAfter'], r['hoursBefore'], r['hoursAfter']))
    if missing: sys.exit('no way found to: ' + ', '.join(missing))


if __name__ == '__main__': main()
