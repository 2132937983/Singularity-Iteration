"""Stock: what more than one machine is built from. Sight glasses, guards, throats, flues, rollers. Pixels of the block, as in kit."""
from kit import *

W = 'ffffff'
COIL = ['5d6468', '6b2a20', 'b0260c', 'e8480e', 'ff9a24', 'ffd878']
LINING = ['4b3027', '5a2c1c', '7c2f12', 'a8431a']
EMBER = ['1d2023', '4a1408', 'b03a10', 'f58a2c', 'ffcf70']
BILLET = ['b0b4b8', 'c0502c', 'e24a10', 'ff8a1c']
GRATE = ['2a0606', '7c100c', 'c81c14', 'ee3a1c']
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


def capsule(w, h, c=2):
    """A tube with round ends."""
    return oct_(w, h, c)


def real(plain, of='fluid', way='cold', **k):
    """The colour of what is really in it; plain: while nobody has said what that is."""
    return {'of': of, 'way': way, 'plain': plain, **k}


def lies(x, y, z, size=(1, 1, 1), of='work', way='cold', **k):
    """The real piece, in the shape of its kind (goods.py), on a foot at x, y, z. It has no back: for a window in the south, two sizes below 0 turn it round."""
    return {'of': of, 'way': way, 'at': [x, y, z], 'size': list(size), **k}


def cell(d, side, i, u, y, z, w, h, t=.25, show='run', **k):
    """What lies in cell i of the machine, its foot u from the left of the picture, y above the ground and z behind the face, w and h times as large as its shape, t times as deep."""
    size = {'north': (w, h, t), 'south': (-w, h, -t)}.get(side, (t * .55, h, w * 1.75))     # from the side one sees the end of it: as wide as the front
    d.part(f'cell_{side}_{i}', [], side=side, show=show, still=False, goods=lies(*on_side(side, (16 - u, y, z)), size, 'cell', cell=i))


def pills(d, side, m, xs=(5, 9), y=4, n=5, b=5):
    """Level glasses in the side wall, the medium behind a cage; dark while the machine stands. m: a material, or what real() gives."""
    goods, m = (m, 'clear') if isinstance(m, dict) else (None, m)
    h = n * 1.5 - .5
    for x in xs:
        view(d, x, y, x + 2, y + h, .8, oct_(4, int(h * 2), 1), rim=('iron' if d.hull == 'basic' else 'alloy', 4, 1), side=side)
        cage = Sheet(4, int(h * 2))
        for i in range(1, n):
            cage.rect(0, i * 3 - 1, 4, i * 3, (M(d), 4))
        d.fix(*on_side(side, [nbox(x, y, x + 2, y + h, .1, .12, cage)]), side=side)
        lit = Sheet(4, int(h * 2), (m, b)).rect(0, 0, 1, int(h * 2), (m, b + 2)).rect(3, 0, 4, int(h * 2), (m, b - 1))
        d.part(f'level_{side}_{x}', on_side(side, [nbox(x, y, x + 2, y + h, .6, .62, lit)]), show='run', still=True, side=side, detail=True, goods=goods)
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


def flue(d, z=8, r=3, m='graphite', b=4, depth=4, puff='soot', rate=4, x=8, plain=True):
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




def grains(w=16, h=16, n=16, seed=4, m='plain', many=46):
    """Broken ore that falls: every grain comes back where it began when the picture starts again."""
    rng = np.random.default_rng(seed)
    g = [(int(rng.integers(0, w)), int(rng.integers(0, h)), int(rng.integers(1, 3)), int(rng.integers(3, 7)), int(rng.integers(1, 3))) for _ in range(many)]
    out = []
    for i in range(n):
        f = Sheet(w, h, (m, 0))
        for x, y, v, k, big in g:
            Y = (y + v * i * h // n) % h
            for a in range(big):
                for b in range(big): f.put((x + a) % w, (Y + b) % h, (m, k - (1 if a or b else 0)))
        out.append(f)
    return out


ore = Anim('ore', grains(), 2)
fire = Anim('fire', flames(32, 16, 16, 3), 2)
fire_back = Anim('fire_back', flames(32, 16, 16, 8, power=.9), 2)
LIQUID = {}


def pool(m, w=32, h=16, seed=2, bubbles=7, slow=3):
    """A liquid behind glass, one picture for each medium."""
    if m not in LIQUID:
        LIQUID[m] = Anim('liquid_' + m, liquid(m, 32, 16, 16, seed, bubbles), slow)
    return LIQUID[m].cut(w, h)

AXIS = {'north': ('z', 1), 'south': ('z', -1), 'west': ('x', 1), 'east': ('x', -1), 'up': ('y', -1), 'down': ('y', 1)}
MAT['gas'] = ramp('050A1C 0B1838 142C66 1F48A0 2E6CD0 4A92E6 6CB2F0 92CCF6 B4DEFA')
blue_fire = Anim('blue_fire', flames(32, 16, 16, 5, 'gas'), 2)


def rotor(d, name, u, v, r, z, paint, rate, same=1, blur=None, side='north', **k):
    """A flat wheel that turns behind one side of the block; paint as for disc. blur: what stands between its blades at speed."""
    a, way = AXIS[side]
    p = disc(int(r * 4), paint)
    b = on_side(side, [nbox(u - r, v - r, u + r, v + r, z, z + .1, p)])
    fast = on_side(side, [nbox(u - r, v - r, u + r, v + r, z, z + .1, smear(p, blur if isinstance(blur, tuple) else ('graphite', 1)))]) if blur else None
    return d.turn(name, b, on_side(side, (16 - u, 16 - v, z)), a, rate * way, same=same, blur=fast, side=side, flat=bool(blur), **k)


def fan(n, m='steel', lean=.5, wide=.42, hub='steel'):
    return lambda r, a, x, y: None if r > 1 else (hub, 6) if r < .24 else (m, 6) if (a * n + r * lean) % 1 < wide * .6 else (m, 4) if (a * n + r * lean) % 1 < wide else None


def contact(d, side='north', big=False):
    """The plate that gives or takes heat: stepped copper in a black frame. It glows as it warms up."""
    a = 3.5 if big else 4.5
    b = 16 - a
    n = int((b - a) * 2)
    d.window(side, a, a, b, b, 1, dark(n, n), None, ('graphite', 3, 2))
    d.fix(*on_side(side, [nbar(a + .5, a + .5, b - .5, b - .5, .6, 1, 'copper', 3, sides=('north',))]), side=side)
    c = Sheet(n - 4, n - 4, 'dedede').rect(0, 0, n - 4, 1, W).rect(0, 0, 1, n - 4, W).rect(2, 2, n - 6, n - 6, 'bcbcbc').rect(3, 3, n - 6, n - 6, 'ececec')
    d.part('contact_' + side, on_side(side, [nbox(a + 1, a + 1, b - 1, b - 1, .3, .6, {'north': c})]), side=side, light={'by': 'heat', 'ramp': ['b8693f', 'c8552c', 'ea6a24', 'ffa640'], 'glow': .8})
    return d


def coupling(d, rate=.5, side='north', m='steel'):
    """The shaft end that gives or takes rotation: a flange with a key."""
    d.window(side, 3.5, 3.5, 12.5, 12.5, 1.5, dark(18, 18), round_(18), ('graphite', 4, 2))

    def face(r, a, x, y):
        if r > 1: return None
        if r > .8: return (m, 6 if x + y < 13 else 4)
        if r > .62: return ('graphite', 5) if (a * 6) % 1 < .3 else (m, 3)
        if r > .36: return (m, 5 if x + y < 13 else 4)
        return ('graphite', 1) if r > .2 or abs(x - 6.5) < 1.6 else ('graphite', 3)
    a, way = AXIS[side]
    c = on_side(side, (8, 8, 1))
    b = on_side(side, [nbox(4.5, 4.5, 11.5, 11.5, .9, 1, disc(14, face))])
    if rate: d.turn('shaft_' + side, b, c, a, rate * way, same=2, side=side)
    else: d.fix(*b, side=side)
    return d


def socket(d, side='south', m='graphite'):
    """Where a shaft goes in from outside: a dark round seat with a square hole."""
    d.window(side, 4, 4, 12, 12, 1.2, disc(16, lambda r, a, x, y: ('graphite', 0) if r > 1 else (m, 5 if x + y < 15 else 3) if r > .7 else (m, 2) if r > .5 or (x < 6 or x > 9 or y < 6 or y > 9) else ('graphite', 0)), round_(16), ('graphite', 4, 2))
    return d


def trefoil(d, side, r=5.5, u=8, v=8, plate=True):
    """The sign of the nuclear machines, painted on a round plate."""
    n = int(r * 4)

    def paint(q, a, x, y):
        if q > 1: return None
        lit = 1 if x + y < n * .8 else 0
        if q > .93: return ('yellow', 3)
        if q < .14: return ('graphite', 1)
        if .24 < q < .86 and ((a * 3 + .25) % 1) < .5: return ('graphite', 1 + lit)
        return ('yellow', 5 + lit)
    p = disc(n, paint)
    f = d.draw(side)
    f.paste(p, int(u * 2 - n / 2), int(v * 2 - n / 2))
    return d


# ------------------------------------------------------------------------------------------------ banks and terminals
def bank_of(m, b=6, skin=None):
    """The casing that the blocks of a bank share: one skin, an edge only where the bank ends. edges: 1 top, 2 right, 4 bottom, 8 left."""
    def paint(top, edges):
        s = skin(top) if skin else Sheet(32, 32).plate(0, 0, 32, 32, m, b, .25, edge=0, gloss=.8)
        up, right, low, left = (bool(edges & k) for k in (1, 2, 4, 8))
        if up: s.rect(0, 0, 32, 1, (m, b + 2)).rect(0, 1, 32, 2, (m, b - 1))
        if left: s.rect(0, 0, 1, 32, (m, b + 1)).rect(1, 1 if up else 0, 2, 32, (m, b - 1))
        if low: s.rect(0, 31, 32, 32, (m, b - 3)).rect(1 if left else 0, 30, 32, 31, (m, b - 1))
        if right: s.rect(31, 0, 32, 32, (m, b - 2)).rect(30, 1 if up else 0, 31, 31 if low else 32, (m, b - 1))
        return s
    return paint


def planks(top=False):
    """Oak boards, four to a side."""
    s = Sheet(32, 32)
    for y in range(32):
        for x in range(32):
            row, q = y // 8, y % 8
            grain = ((x * 7 + row * 13 + (x // 5) * 3 + q * 5) % 17)
            k = 4 + (1 if q == 0 else 0) - (2 if q == 7 else 0) + (1 if grain == 0 else -1 if grain in (5, 11) else 0)
            if (x + row * 11) % 32 == 0 and q != 7: k = 2
            s.put(x, y, ('oak', k))
    return s


def seat(d, side, r, m, out=False, metal_='brass'):
    """A terminal. The outlet: a knob of brass in a black insulator, it stands out. An inlet: a plain socket."""
    f = d.draw(side)
    if out:
        ring(f, 16, 16, 0, r, 'graphite', 3)
        ring(f, 16, 16, 0, r - 1.2, 'graphite', 1)
        knob = Sheet(6, 6)
        ring(knob, 3, 3, 0, 3.4, metal_, 5)
        d.fix(*on_side(side, [nbox(6.5, 6.5, 9.5, 9.5, -.5, 0, {'north': knob}), nbar(7, 6.5, 9, 9.5, -.5, 0, metal_, 5, sides=('up', 'down', 'west', 'east')),
                              nbar(6.5, 7, 9.5, 9, -.5, 0, metal_, 5, sides=('up', 'down', 'west', 'east'))]), side=side)
    else:
        ring(f, 16, 16, 0, r, m, 4)
        ring(f, 16, 16, 0, r - 1, 'graphite', 2)
    if d.joint: d.inset(side, 8 - (r + 1) // 2 - (0 if out else 0), 8 - (r + 1) // 2, 8 + (r + 1) // 2, 8 + (r + 1) // 2)
    return d


def slot_(f, X, Y, w, h, m, dark_):
    """A seat for a cell in the skin of a bank (texels)."""
    f.rect(X - 1, Y - 1, X + w + 1, Y + h + 1, (m, 3)).rect(X - 1, Y + h, X + w + 1, Y + h + 1, (m, 8)).rect(X + w, Y - 1, X + w + 1, Y + h + 1, (m, 7))
    return f.rect(X, Y, X + w, Y + h, dark_)
