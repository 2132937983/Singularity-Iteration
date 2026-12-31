"""Stock: what more than one machine is built from. Sight glasses, guards, throats, flues, rollers. Pixels of the block, as in kit."""
from kit import *

W = 'ffffff'
COIL = ['5d6468', '6b3a2c', 'b53512', 'f0701e', 'ffb648', 'ffe9b0']
LINING = ['4b3027', '5a2c1c', '7c2f12', 'a8431a']
EMBER = ['1d2023', '4a1408', 'b03a10', 'f58a2c', 'ffcf70']
BILLET = ['b0b4b8', 'c0653c', 'ea6a24', 'ffa640']
GRATE = ['2a0d08', '7c1c0a', 'd2430d', 'f58a2c']
RIM = {'basic': ('iron', 4, 2), 'advanced': ('alloy', 4, 2)}


def M(d): return 'alloy' if d.hull == 'advanced' else 'iron'


def machine(id, hull='basic', states=None, on='_on', kind='producer/block_', **body):
    d = Device(kind + id, hull, on, states)
    return d.body(**body) if body else d


def dark(w, h, m='graphite', b=1):
    s = Sheet(w, h, (m, b))
    return s.rect(0, 0, w, 1, (m, 0)).rect(0, 0, 1, h, (m, 0)).rect(w - 1, 0, w, h, (m, 0))


def bricks(w, h, b=2):
    """Fire brick, laid in a bond, with the shadow of the opening round it."""
    s = Sheet(w, h)
    for y in range(h):
        for x in range(w):
            row = y // 3
            joint = y % 3 == 2 or (x + row % 2 * 3) % 6 == 5
            k = b - (1 if joint else 0) + (1 if y % 3 == 0 and not joint else 0) - (1 if min(x, w - 1 - x, y) < 1 else 0)
            s.put(x, y, ('brick', k))
    return s


def view(d, x0, y0, x1, y1, depth, shape_=None, floor=None, rim='', side='north'):
    """A working window: a collar of the hull's metal, dark behind."""
    w, h = int((x1 - x0) * D), int((y1 - y0) * D)
    return d.window(side, x0, y0, x1, y1, depth, floor or dark(w, h), shape_, RIM[d.hull] if rim == '' else rim)


def port(n): return round_(n)


def oct_(w, h, c):
    """A window with cut corners."""
    return lambda x, y: min(x, w - 1 - x) + min(y, h - 1 - y) >= c


def pills(d, side, m, xs=(5, 9), y=4, n=5, b=5):
    """Level glasses in the side wall, the medium behind a cage; dark while the machine stands."""
    h = n * 1.5 - .5
    for x in xs:
        view(d, x, y, x + 2, y + h, .8, oct_(4, int(h * 2), 1), rim=('iron' if d.hull == 'basic' else 'alloy', 4, 1), side=side)
        cage = Sheet(4, int(h * 2))
        for i in range(1, n):
            cage.rect(0, i * 3 - 1, 4, i * 3, (M(d), 4))
        d.fix(*on_side(side, [nbox(x, y, x + 2, y + h, .1, .12, cage)]), side=side)
        lit = Sheet(4, int(h * 2), (m, b)).rect(0, 0, 1, int(h * 2), (m, b + 2)).rect(3, 0, 4, int(h * 2), (m, b - 1))
        d.part(f'level_{side}_{x}', on_side(side, [nbox(x, y, x + 2, y + h, .6, .62, lit)]), show='run', still=True, side=side, detail=True)
    return d


def heat_guard(d, side, x0, y0, x1, y1, depth=1.2, ramp_=GRATE):
    """A punched guard before something hot."""
    w, h = int((x1 - x0) * D), int((y1 - y0) * D)
    X, Y = int(x0 * D), int(y0 * D)
    f = d.draw(side)
    m = M(d)
    f.rect(X - 1, Y - 1, X + w + 1, Y + h + 1, (m, 2)).rect(X - 1, Y + h, X + w + 1, Y + h + 1, (m, 8))
    d.window(side, x0, y0, x1, y1, depth, dark(w, h), None, None)
    g = Sheet(w, h)
    for y in range(h):
        for x in range(w):
            if (x // 2 + y // 2) % 2 == 1:
                g.put(x, y, (m, 6 if y % 2 == 0 else 4))
    d.fix(*on_side(side, [nbox(x0, y0, x1, y1, .15, .2, g)]), side=side)
    if ramp_:
        d.part('hot_' + side, on_side(side, [nbox(x0, y0, x1, y1, depth - .2, depth - .1, Sheet(w, h, W))]), show='hot', still=True, side=side, light={'by': 'heat', 'ramp': ramp_})
    return d


def throat(d, hot=False, side='up', r=4, depth=3):
    """A round feed under a cross of flat iron."""
    n = int(r * 4)
    view(d, 8 - r, 8 - r, 8 + r, 8 + r, depth, round_(n), side=side)
    if hot:
        d.part('glow_' + side, on_side(side, [nbox(8 - r, 8 - r, 8 + r, 8 + r, depth - .2, depth - .1, disc(n, lambda q, a, x, y: 'ffffff' if q < .5 else 'c8c8c8' if q < 1 else '8a8a8a'))]),
               show='hot', side=side, light={'by': 'heat', 'ramp': GRATE})
    m = M(d)
    d.fix(*on_side(side, [nbar(7.25, 8 - r, 8.75, 8 + r, .5, 1.4, m, 5, sides=('north', 'west', 'east')), nbar(8 - r, 7.25, 8 + r, 8.75, .5, 1.4, m, 5, sides=('north', 'up', 'down'))]), side=side)
    return d


def flue(d, z=11, r=3, m='graphite', b=4, depth=4, puff='soot', rate=4, x=8, plain=True):
    """The way out for smoke or steam, where the boiler has it."""
    if plain:
        d.draw('up').a[:] = HULLS[d.hull]['front']().a
    n = int(r * 4)
    d.window('up', x - r, z - r, x + r, z + r, depth, dark(n, n), round_(n), (m, b, 2))
    if puff:
        d.puff(puff, (16 - x - r / 2, 16.2, z - r / 2), (16 - x + r / 2, 16.2, z + r / 2), rate=rate)
    return d


def louvres(d, side='south', x0=4.5, x1=11.5, y=9, n=3):
    slits(d.draw(side), int(x0 * D), int(x1 * D), [int(y * D) + i * 3 for i in range(n)], M(d))
    return d


def roller(a0, a1, p, r, m='steel', ks=(3, 5, 7, 6, 3, 5, 7, 6), axis='x', paint=None, ends=None):
    """A round bar or roll; paint(sheet, k) draws on its eight sides."""
    n, h = max(1, int(round((a1 - a0) * D))), max(1, int(round(.828 * r * D)))
    out = []
    for k in range(8):
        s = Sheet(n, h, (m, ks[k])) if axis != 'y' else Sheet(h, n, (m, ks[k]))
        if paint: paint(s, k)
        out.append(s)
    return drum(a0, a1, p, r, out, axis, ends)


def cap(r, m='steel', b=5):
    """The end of a roller."""
    n = int(r * 4)
    return disc(n, lambda q, a, x, y: None if q > 1 else (m, b + 1) if q > .75 and x + y < n else (m, b - 1) if q > .75 else (m, b) if q > .3 else ('graphite', 2))


def wire(w, h=3):
    """A coiled wire seen from the side: hoops that lean, air between them."""
    s = Sheet(w, h)
    for x in range(w):
        for y in range(h):
            k = (x + y) % 4
            if k < 2:
                s.put(x, y, W if k == 0 else 'a8a8a8')
    return s


def slide(axis, curve, amount, rate, **k): return {'do': 'slide', 'axis': axis, 'curve': curve, 'amount': amount, 'rate': rate, **k}


def ingot(u0, v0, u1, v1, z0, z1, m='copper', b=5): return nbar(u0, v0, u1, v1, z0, z1, m, b, sides=('north', 'up', 'west', 'east'))


def text(cols, rows, art, **colors):
    """A small picture from letters; colors: letter -> colour."""
    s = Sheet(cols, rows)
    for y, line in enumerate(art.strip('\n').split('\n')):
        for x, c in enumerate(line):
            if c in colors: s.put(x, y, colors[c])
    return s


def dial(d, u, v, n=6, by='load', name='needle', zones=((.75, ('graphite', 7)), (1, ('red', 5))), side='north'):
    """A round gauge of n pixels: a white-silver face, a scale, a hand. Only where the machine has something to read."""
    k = n * 2

    def paint(r, a, x, y):
        if r > 1: return None
        if r > .82: return ('graphite', 3 if x + y < k else 5)
        t = ((a - .375) % 1) / .75
        if r > .55 and t <= 1:
            for end, c in zones:
                if t <= end: return c if int(t * 14) % 2 == 0 or c[0] == 'red' else ('iron', 7)
        return ('iron', 7)
    d.fix(*on_side(side, [nbox(u, v, u + n, v + n, -.02, .0, disc(k, paint))]), side=side)
    cx, cy = u + n / 2, v + n / 2
    b = [nbox(cx - .25, cy - n * .36, cx + .25, cy + .25, -.06, -.04, solid(('red', 3)))]
    d.part(name, on_side(side, b), pivot=on_side(side, (16 - cx, 16 - cy, 0)), side=side, moves=[{'do': 'needle', 'axis': 'z', 'by': by, 'from': -135, 'to': 135}])
    return d


fire = Anim('fire', flames(32, 16, 16, 3), 2)
fire_back = Anim('fire_back', flames(32, 16, 16, 8, power=.9), 2)
LIQUID = {}


def pool(m, w=32, h=16, seed=2, bubbles=7, slow=3):
    """A liquid behind glass, one picture for each medium."""
    if m not in LIQUID:
        LIQUID[m] = Anim('liquid_' + m, liquid(m, 32, 16, 16, seed, bubbles), slow)
    return LIQUID[m].cut(w, h)
