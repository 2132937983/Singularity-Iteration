"""What holds energy, and what changes its voltage. Each box shows the cells that it is built from (recipe and picture agree); they light
up from below as it fills. The outlet is a brass knob in a black ring, every other side has a plain socket."""
from stock import *

JOINTS['eesu'] = bank_of('alloy')


def belt(s, x0, y0, x1, y1, k=4):
    return s.rect(x0, y0, x1, y1, ('red', k)).rect(x0, y0, x1, y0 + 1, ('red', k + 1)).rect(x0, y1 - 1, x1, y1, ('red', k - 1))


def crystal_case(top, edges):
    """The case of the energy crystals. One red belt runs round the four sides and over the corners, a cross on the lid and the floor meets
    it; both run on into the next block of the bank."""
    s = bank_of('alloy')(top, edges)
    if top:
        belt(s, 0, 14, 32, 18).rect(14, 0, 18, 32, ('red', 4)).rect(14, 0, 15, 14, ('red', 5)).rect(17, 18, 18, 32, ('red', 3)).rect(14, 18, 15, 32, ('red', 5)).rect(17, 0, 18, 14, ('red', 3))
        belt(s, 7, 7, 25, 25).rect(7, 7, 8, 25, ('red', 5)).rect(24, 8, 25, 25, ('red', 3)).plate(10, 10, 22, 22, 'alloy', 6, .3)
        for x, y in ((3, 3), (27, 3), (3, 27), (27, 27)): s.rivet(x, y, 'alloy', 6)
    else:
        belt(s, 14, 0, 18, 3); belt(s, 14, 29, 18, 32)
        belt(s, 0, 13, 32, 19)
        shape(s, lambda x, y: abs(x - 15.5) * 1.3 + abs(y - 15.5) * .8 < 10.9 and 3 <= y < 29, 'alloy', 6, .2)
        belt(s, 0, 14, 9, 18); belt(s, 23, 14, 32, 18)
    return s


JOINTS['mfsu'] = crystal_case
JOINTS['iron'] = bank_of('iron')
JOINTS['bronze'] = bank_of('bronze')
JOINTS['oak'] = bank_of('oak', 4, planks)


def cell(w, h, m, k=3):
    if h == 2: return Sheet(w, h, (m, k)).rect(0, 1, w, 2, (m, k - 1))      # a bar: too thin for more than its light and its shadow
    """A cell that is empty: dark glass over the colour of what is in it."""
    return Sheet(w, h, (m, k)).rect(0, 0, w, 1, (m, k + 1)).rect(0, h - 1, w, h, (m, k - 2)).rect(1, 1, max(2, w // 2), 2, (m, k + 2)).rect(w - 2, 2, w, h - 2, (m, k - 1))


def lit(w, h, m, k=5):
    if h == 2: return Sheet(w, h, (m, k)).rect(0, 1, w, 2, (m, k - 1)).rect(1, 0, 3, 1, (m, k + 2))
    return Sheet(w, h, (m, k)).rect(0, 0, w, 1, (m, k + 2)).rect(0, h - 1, w, h, (m, k - 2)).rect(1, 1, max(2, w // 2), 2, (m, k + 3))


def box(id, joint, m, cells, medium, glow, seat_m=None, pad=False, k=(3, 5), extra=None):
    """cells: the seats on a side (x, y, w, h, step), step counts from the first that fills."""
    d = machine(id, 'advanced', ('facing4', 'lit') if pad else ('facing6',), '_on' if pad else '', 'wiring/block_', up=.6, down=.9)
    d.joint = joint
    steps = max(c[4] for c in cells) + 1
    level = [[] for _ in range(steps)]
    skin = JOINTS[joint]
    for side in SIDES:
        f = d.draw(side)
        f.a[:] = skin(False, 15).a
        x0, y0, x1, y1 = min(c[0] for c in cells), min(c[1] for c in cells), max(c[0] + c[2] for c in cells), max(c[1] + c[3] for c in cells)
        if extra: extra(f)
        d.inset(side, 1, 1, 15, 15)      # what is inside the rim is the same in every bank
        deep = .7 if min(c[2] for c in cells) >= 3 else 0      # narrow cells lie flush: nobody would see how deep they sit
        for x, y, w, h, step in cells:
            slot_(f, int(x * 2), int(y * 2), int(w * 2), int(h * 2), seat_m or m, (medium, 0))
            f.paste(cell(int(w * 2), int(h * 2), medium, k[0]), int(x * 2), int(y * 2))
            if deep: d.recess(side, x, y, x + w, y + h, deep)
            level[step] += on_side(side, [nbox(x, y, x + w, y + h, deep - .08, deep, lit(int(w * 2), int(h * 2), medium, k[1]))])
        if joint == 'mfsu': port_of(d, side, side == 'north')
        else: seat(d, side, 5.2 if side == 'north' else 3.6, seat_m or m, side == 'north')
    if not pad:     # the same faces flat, for the box's window: a side when empty, a side when full, the outlet
        flat = Sheet(96, 32)
        for i, side in enumerate(('south', 'south', 'north')):
            flat.paste(d.faces[side], i * 32, 0)
            for x, y, w, h, _ in cells:
                flat.paste((lit if i == 1 else cell)(int(w * 2), int(h * 2), medium, k[1 if i == 1 else 0]), i * 32 + int(x * 2), int(y * 2))
        ring(flat, 80, 16, 0, 3.4, 'brass', 5)
        SKINS['gui/storage/' + id] = flat
    for i, b in enumerate(level):
        d.part(f'level_{i}', b, light={'by': 'level', 'glow': 1, 'from': i / steps, 'to': (i + 1) / steps, 'ramp': glow}, show='level', side='none')
    for side in ('up', 'down'):
        d.draw(side).a[:] = skin(True, 0).a
        if side == 'up' and pad:
            charger(d, medium, seat_m or m)
        elif joint == 'mfsu':
            port_of(d, side)
        else:
            lid_of(d, side, m, medium, joint)
            seat(d, side, 3.6, seat_m or m)
    return d


def port_of(d, side, out=False):
    """The crystals' terminals: the outlet is the only side with a black ring and a yellow knob."""
    if out: return seat(d, side, 5.4, 'alloy', True, 'yellow')
    f = d.draw(side)
    ring(f, 16, 16, 0, 3.4, 'alloy', 3); ring(f, 16, 16, 0, 2.2, 'red', 4)
    d.inset(side, 6, 6, 10, 10)


def lid_of(d, side, m, medium, joint):
    f = d.draw(side)
    if joint == 'oak':
        f.rect(6, 6, 26, 26, ('graphite', 2)).plate(7, 7, 25, 25, 'iron', 5, .3)
    else:
        f.rect(6, 6, 26, 26, (medium, 1)).rect(7, 7, 25, 25, (medium, 4)).rect(6, 6, 26, 7, (medium, 6)).plate(9, 9, 23, 23, m, 6, .3)
    d.inset(side, 3, 3, 13, 13)


def charger(d, medium, m):
    """The plate one stands on: a flat coil below glass. It shines while somebody is charged."""
    f = d.draw('up')
    f.rect(3, 3, 29, 29, (m, 3)).rect(3, 28, 29, 29, (m, 8)).rect(28, 3, 29, 29, (m, 7)).rect(4, 4, 28, 28, ('graphite', 1))
    d.inset('up', 1.5, 1.5, 14.5, 14.5).recess('up', 2, 2, 14, 14, .6)
    coil = Sheet(24, 24)
    for i in (1, 4, 7):
        coil.rect(i, i, 24 - i, i + 2, ('copper', 5)).rect(i, 22 - i, 24 - i, 24 - i, ('copper', 4)).rect(i, i, i + 2, 24 - i, ('copper', 5)).rect(22 - i, i, 24 - i, 24 - i, ('copper', 3))
    d.fix(*on_side('up', [nbox(2, 2, 14, 14, .4, .5, coil), nbar(7, 7, 9, 9, .2, .5, 'steel', 6, sides=('north', 'up', 'down', 'west', 'east'))]), side='up')
    for n, i in enumerate((1, 4, 7)):
        q = Sheet(24, 24)
        q.rect(i, i, 24 - i, i + 2, (medium, 6)).rect(i, 22 - i, 24 - i, 24 - i, (medium, 5)).rect(i, i, i + 2, 24 - i, (medium, 6)).rect(22 - i, i, 24 - i, 24 - i, (medium, 5))
        d.part(f'coil_{n}', on_side('up', [nbox(2, 2, 14, 14, .3, .35, q)]), show='run', side='up', light={'glow': 1, 'beat': .8, 'floor': .35})


def bands(f):
    """Iron straps round the wooden box."""
    for y in (4, 25):
        f.rect(0, y, 32, y + 3, ('graphite', 4)).rect(0, y, 32, y + 1, ('graphite', 6)).rect(0, y + 2, 32, y + 3, ('graphite', 2))
        for x in (3, 28): f.put(x, y + 1, ('graphite', 7))


PAIR = [(x, y, 3, 3, i) for i, y in enumerate((11, 6.5, 2)) for x in (1.5, 11.5)]
BARS = [(x, y, 4.5, 1, i) for i, y in enumerate((14, 12, 10, 5, 3, 1)) for x in (1.5, 10)]
BOX = {
    'bat_box': ('oak', 'oak', [(2, 5, 2, 6.5, 0), (12, 5, 2, 6.5, 0)], 'red', ['3a1012', 'a02a28', 'ffffff'], 'graphite', (2, 5), bands),
    'cesu': ('bronze', 'bronze', [(x, y, 2, 3, i) for i, (y, xs) in enumerate(((11, (2, 5, 9, 12)), (2, (2, 5, 9, 12)))) for x in xs], 'yellow', ['4a3208', 'b07818', 'ffffff'], None, (3, 5), None),
    'mfe': ('iron', 'iron', [(2, 11, 12, 2, 0), (2, 3, 12, 2, 1)], 'fire', ['4a1408', 'c05018', 'ffffff'], None, (3, 5), None),
    'mfsu': ('mfsu', 'alloy', BARS, 'red', ['6a1014', 'a02024', 'ffffff'], None, (2, 5), None),
    'lesu': ('iron', 'iron', [(x, y, 1.5, 5, i) for i, y in enumerate((8.5, 2.5)) for x in (1.5, 3.5, 11, 13)], 'green', ['0c2c24', '1e6a52', 'ffffff'], None, (3, 5), None),
    'eesu': ('eesu', 'alloy', PAIR[:2] + [(1.5, 2, 3, 3, 3), (11.5, 2, 3, 3, 3), (1.5, 6.5, 3, 3, 1), (11.5, 6.5, 3, 3, 2)], 'violet', ['220f3a', '6a3c9c', 'ffffff'], None, (3, 5), None),
}
for id, (joint, m, cells, medium, glow, seat_m, k, extra) in BOX.items():
    for pad in (False, True):
        name = id if not pad else ('batbox' if id == 'bat_box' else id) + '_charger'
        box(name, joint, m, cells, medium, glow, seat_m, pad, k, extra)

# ------------------------------------------------------------------------------------------------ transformers: a core of iron sheets in copper, the high side in front
#   one ring of the insulator for each step of voltage; brass is where the current leaves


def insulator(f, rings, out):
    r = 3.2 + rings * 1.35
    for i in range(rings):
        q = r - i * 1.35
        ring(f, 16, 16, 0, q, 'graphite', 5 if i % 2 == 0 else 2)
    ring(f, 16, 16, 0, 3.4, 'graphite', 1)
    ring(f, 16, 16, 0, 2.6, 'brass' if out else 'steel', 5 if out else 3)
    return f


def core(f, m, bright):
    """The windings between the plates of the core."""
    f.rect(4, 5, 28, 27, ('graphite', 1)).rect(3, 27, 28, 28, (m, 8))
    for x in range(4, 28):
        f.rect(x, 5, x + 1, 8, ('steel', 3 if x % 2 else 5)).rect(x, 24, x + 1, 27, ('steel', 2 if x % 2 else 4))
    for i, y in enumerate(range(8, 24, 2)):
        for x0, x1 in ((5, 27),):
            f.rect(x0, y, x1, y + 1, ('copper', bright)).rect(x0, y + 1, x1, y + 2, ('copper', bright - 3)).rect(x0, y, x0 + 2, y + 1, ('copper', bright + 1))
    return f


for i, (id, hull) in enumerate((('lv_mv', 'oak'), ('mv_hv', 'basic'), ('hv_ev', 'basic'), ('ev_sc', 'advanced'), ('iv_luv', 'advanced'), ('luv_zpmv', 'advanced'))):
    d = machine('transformer_' + id, 'basic' if hull == 'oak' else hull, ('facing6', 'active'), '_on', 'wiring/')
    for side in FACES:
        for up in (False, True):
            f = d.draw(side) if not up else d.on.setdefault(side, d.faces[side].copy())
            if hull == 'oak':
                f.a[:] = JOINTS['oak'](side in ('up', 'down'), 15).a
                bands(f)
            if side == 'north':
                insulator(f, i + 2, up)
            else:
                core(f, 'graphite' if hull == 'oak' else M(d), 5)
                insulator(f, min(i + 1, 4), not up)
