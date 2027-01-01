"""What holds energy, and what changes its voltage (docs/design/industry.md, 8). One rule for all of them, so that one look is enough:
 - the metal of a terminal is the metal of the cable that belongs there;
 - a knob gives, a ring with a hole takes;
 - a box and the transformer whose low side has its voltage stand in the same shell.
The cells of the recipe stand in a window and light up from below as the box fills; the crystal boxes keep the stripes of the old MFSU."""
from stock import *

CABLE = {'lv': 'tin', 'mv': 'copper', 'hv': 'gold', 'ev': 'steel', 'iv': 'fibre', 'luv': 'super', 'zpmv': 'super'}


# ------------------------------------------------------------------------------------------------ shells: what the blocks of a bank share
def outer(s, edges, m, b, at=3):
    """Rivets where a corner of the whole bank is."""
    for bits, x, y in ((9, at, at), (3, 30 - at, at), (12, at, 30 - at), (6, 30 - at, 30 - at)):
        if edges & bits == bits: s.rivet(x, y, m, b)
    return s


def oak(top, edges):
    """Boards, and two iron straps round them."""
    s = bank_of('oak', 4, planks)(top, edges)
    for y in () if top else (4, 25):
        s.rect(0, y, 32, y + 3, ('graphite', 4)).rect(0, y, 32, y + 1, ('graphite', 6)).rect(0, y + 2, 32, y + 3, ('graphite', 2))
    return s


def bronze(top, edges):
    s = outer(bank_of('bronze')(top, edges), edges, 'bronze', 5)
    return s.rect(6, 6, 26, 26, ('bronze', 2)).plate(7, 7, 25, 25, 'bronze', 6, .3) if top else s


def iron(top, edges):
    """The sheets of the basic hull; the seams of the lid run on into the next block."""
    s = outer(bank_of('iron')(top, edges), edges, 'iron', 5)
    if top:
        s.rect(15, 0, 17, 32, ('iron', 2)).rect(0, 15, 32, 17, ('iron', 2))
        s.rect(8, 8, 24, 24, ('iron', 2)).plate(9, 9, 23, 23, 'iron', 6, .3, gloss=.7)
        for x in (11, 19):
            for y in (11, 19): s.rivet(x, y, 'iron', 6)
        outer(s, edges, 'iron', 5)
    return s


def belted(c):
    """White alloy and a belt that runs round the sides and over the lid, on into the next block of the bank."""
    def belt(s, x0, y0, x1, y1, up=True):
        s.rect(x0, y0, x1, y1, (c, 4))
        return s.rect(x0, y0, x1, y0 + 1, (c, 5)).rect(x0, y1 - 1, x1, y1, (c, 3)) if up else s.rect(x0, y0, x0 + 1, y1, (c, 5)).rect(x1 - 1, y0, x1, y1, (c, 3))

    def paint(top, edges):
        s = bank_of('alloy')(top, edges)
        belt(s, 0, 13, 32, 19)
        if top:
            belt(s, 13, 0, 19, 32, False)
            belt(s, 7, 7, 25, 25).plate(10, 10, 22, 22, 'alloy', 6, .3)
        return s
    return paint


def striped(c):
    """The same with the lens of the old MFSU on its sides."""
    def paint(top, edges):
        s = belted(c)(top, edges)
        if not top:
            s.rect(13, 0, 19, 3, (c, 4)).rect(13, 29, 19, 32, (c, 4))
            shape(s, lambda x, y: abs(x - 15.5) * 1.3 + abs(y - 15.5) * .8 < 10.9 and 3 <= y < 29, 'alloy', 6, .2)
        return s
    return paint


JOINTS.update(oak=oak, bronze=bronze, iron=iron, mfsu=striped('red'), eesu=striped('teal'))


# ------------------------------------------------------------------------------------------------ terminals
def terminal(f, x, y, r, m, out):
    """An outlet or an inlet, flat: what gives and what takes changes places with the mode."""
    ring(f, x, y, 0, r + 1.6, 'graphite', 3)
    ring(f, x, y, 0, r + .6, 'graphite', 0)
    ring(f, x, y, 0, r, m, 5)
    return ring(f, x, y, 0, r * .45, m, 7) if out else ring(f, x, y, 0, r * .55, 'graphite', 0)


# ------------------------------------------------------------------------------------------------ cells, as their items look
def battery(w=6, h=16):
    s = Sheet(w, h)
    s.rect(2, 0, 4, 1, ('steel', 6)).rect(0, 1, w, 4, ('yellow', 5)).rect(0, 1, 2, 4, ('yellow', 7)).rect(w - 1, 1, w, 4, ('yellow', 3))
    s.rect(0, 4, w, h - 2, ('graphite', 3)).rect(0, 4, 1, h - 2, ('graphite', 6)).rect(w - 1, 4, w, h - 2, ('graphite', 2))
    return s.rect(2, 5, 4, h - 3, ('yellow', 5)).rect(0, h - 2, w, h, ('steel', 5)).rect(0, h - 2, 2, h, ('steel', 7))


def pack(m, led, w=6, h=16):
    s = Sheet(w, h)
    for x in (1, w - 2): s.rect(x, 0, x + 1, 2, ('iron', 7))
    s.rect(0, 2, w, h, (m, 4)).rect(0, 2, 1, h, (m, 7)).rect(0, 2, w, 3, (m, 6)).rect(w - 1, 3, w, h, (m, 2)).rect(0, h - 1, w, h, (m, 2)).rect(1, 5, w - 1, h - 2, ('graphite', 1))
    for y in range(5, h - 2, 2): s.rect(1, y, w - 1, y + 1, (led, 5))
    return s


def crystal(m, w=6, h=17):
    s = Sheet(w, h)
    for y in range(h):
        half = min(w / 2, 1 + min(y, h - 1 - y) * .75)
        for x in range(w):
            q = abs(x + .5 - w / 2)
            if q <= half: s.put(x, y, (m, 2 if q > half - 1 and x > w / 2 else 4 if q > half - 1 else 7 if x < w / 2 else 5))
    return s


DIM = .34       # an empty cell, drawn in the chunk, in an item or far away, is never brighter than one that fills
RAMP = ['575757', 'a8a8a8', 'ffffff']


def shade(s, k):
    o = s.copy()
    o.a[..., :3] = (o.a[..., :3] * k).astype(np.uint8)
    return o


def window(d, side, sprite, level, m):
    """Three cells behind a pane; returns the picture of the side without and with charge."""
    x0, y0, w, h = 2.5, 3.5, 22, 18
    if d.joint: d.inset(side, x0 - 1, y0 - 1, x0 + 12, y0 + 10)
    d.window(side, x0, y0, x0 + 11, y0 + 9, 1.6, dark(w, h), None, (m, 4, 2))
    row = Sheet(w, h)
    for i in range(3): row.paste(sprite, 1 + i * 7, h - sprite.h)
    d.fix(*on_side(side, [nbox(x0, y0, x0 + 11, y0 + 9, .7, .75, shade(row, DIM))]), side=side)
    n = len(level)
    for i in range(n):
        a, b = h - h * (i + 1) // n, h - h * i // n
        level[i] += on_side(side, [nbox(x0, y0 + a / 2, x0 + 11, y0 + b / 2, .6, .65, row.sub(0, a, w, b))])
    return [d.faces[side].copy().paste(s, 5, 7) for s in (shade(row, DIM), row)]


def stripes(d, side, c, level):
    """The bars of the old MFSU: each pair is a sixth of the charge."""
    f = d.draw(side)
    d.inset(side, 1, 1, 15, 15)
    full, bar_ = f.copy(), Sheet(9, 2, (c, 5)).rect(0, 0, 9, 1, (c, 7))
    for i, y in enumerate((28, 24, 20, 10, 6, 2)):
        for x in (3, 20):
            slot_(f, x, y, 9, 2, 'alloy', (c, 1)).paste(shade(bar_, DIM), x, y)
            slot_(full, x, y, 9, 2, 'alloy', (c, 1)).paste(bar_, x, y)
            level[i] += on_side(side, [nbox(x / 2 - .06, y / 2 - .06, x / 2 + 4.56, y / 2 + 1.06, -.05, -.04, bar_)])
    return [f.copy(), full]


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


#: box -> its shell, its voltage, the colour of its charge, a cell (None: stripes), the metal round its window
BOX = {
    'bat_box': ('oak', 'lv', 'yellow', battery(), 'graphite'),
    'cesu': ('bronze', 'mv', 'orange', pack('orange', 'yellow'), 'bronze'),
    'lesu': ('iron', 'hv', 'sky', pack('steel', 'sky'), 'iron'),
    'mfe': ('iron', 'hv', 'red', crystal('red'), 'iron'),
    'mfsu': ('mfsu', 'ev', 'red', None, 'alloy'),
    'eesu': ('eesu', 'iv', 'teal', None, 'alloy'),
}


def box(id, name, pad):
    shell, volts, c, sprite, m = BOX[id]
    d = machine(name, 'advanced', ('facing4', 'lit') if pad else ('facing6',), '_on' if pad else '', 'wiring/block_', up=.6, down=.9)
    d.joint = shell
    for side in FACES: d.draw(side).a[:] = JOINTS[shell](side in ('up', 'down'), 15).a
    n = 6
    level = [[] for _ in range(n)]
    for side in SIDES if sprite is None else SIDES[1:]:
        looks = window(d, side, sprite, level, m) if sprite else stripes(d, side, c, level)
        if side == 'south': empty, full = looks
    knob = outlet(d, 'north', CABLE[volts])
    for i, b in enumerate(level):
        d.part(f'level_{i}', b, light={'by': 'level', 'glow': 1, 'from': i / n, 'to': (i + 1) / n, 'ramp': RAMP}, show='level', side='none')
    if pad: charger(d, c, {'oak': 'graphite', 'bronze': 'bronze', 'iron': 'iron'}.get(shell, 'alloy'))
    else:       # the same faces flat, for the box's window: a side when empty, a side when full, the outlet
        SKINS['gui/storage/' + id] = Sheet(96, 32).paste(empty, 0, 0).paste(full, 32, 0).paste(d.faces['north'].copy().paste(knob, 12, 12), 64, 0)


for id in BOX:
    box(id, id, False)
    box(id, ('batbox' if id == 'bat_box' else id) + '_charger', True)


# ------------------------------------------------------------------------------------------------ transformers: five terminals for the high side, one on each of the others
def windings(d, side):
    """Two coils on an iron core, below the lid."""
    view(d, 2.5, 2.5, 13.5, 13.5, 2.5, side=side, rim=('graphite', 4, 2))
    s = Sheet(22, 22)
    for x in range(22): s.rect(x, 1, x + 1, 5, ('steel', 3 if x % 2 else 6)).rect(x, 17, x + 1, 21, ('steel', 3 if x % 2 else 6))
    for x in (1, 12):
        for y in range(5, 17, 2):
            s.rect(x, y, x + 9, y + 1, ('copper', 6)).rect(x, y + 1, x + 9, y + 2, ('copper', 3)).rect(x, y, x + 2, y + 1, ('copper', 8)).rect(x + 8, y, x + 9, y + 2, ('copper', 2))
    d.fix(*on_side(side, [nbox(2.5, 2.5, 13.5, 13.5, .8, .85, s)]), side=side)


SHELL = {'lv': oak, 'mv': bronze, 'hv': iron, 'ev': belted('red'), 'iv': belted('teal'), 'luv': belted('super')}
for id, low, high in (('lv_mv', 'lv', 'mv'), ('mv_hv', 'mv', 'hv'), ('hv_ev', 'hv', 'ev'), ('ev_sc', 'ev', 'iv'), ('iv_luv', 'iv', 'luv'), ('luv_zpmv', 'luv', 'zpmv')):
    d = machine('transformer_' + id, 'basic', ('facing6', 'active'), '_on', 'wiring/')
    for side in FACES:
        for up in (False, True):        # down: the high side takes
            f = SHELL[low](side in ('up', 'down'), 15)
            if side == 'north':
                if low in ('ev', 'iv', 'luv'): f.rect(2, 2, 30, 30, ('alloy', 2)).plate(3, 3, 29, 29, 'alloy', 6, .2)
                for x, y in ((8, 8), (24, 8), (8, 24), (24, 24), (16, 16)): terminal(f, x, y, 2.9, CABLE[high], up)
            elif side != 'up': terminal(f, 16, 16, 3.1, CABLE[low], not up)
            if up: d.on[side] = f
            else: d.faces[side] = f
    windings(d, 'up')
    d.on['up'] = d.faces['up']
