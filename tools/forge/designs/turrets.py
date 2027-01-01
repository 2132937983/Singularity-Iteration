"""The turrets and the open coil (0.1.11.461). At rest each is a plain silver block that the chunk draws. What opens, turns and shines
is moved by common/client/turret, which takes the parts below by their names; here they stand as they lie in the closed block, a gun
looking north."""
from stock import *
import numpy as np

VIOLET = ['2a1446', '8a3fe0', 'd09cff', 'fbf0ff']
ROUND = (4, 6, 7, 6, 4, 3, 3, 3)


def block(x0, y0, z0, x1, y1, z1, m='alloy', b=5, **k): return bar((x0, y0, z0), (x1, y1, z1), m, b, **k)


def turned(boxes, degrees):
    """The boxes turned about the middle of the block, on top of a turn of their own."""
    for b in boxes: b.turn = degrees
    return boxes


def round_lid(n, m, hi, lo): return disc(n, lambda q, a, x, y: (m, hi if x + y < n else lo) if q <= 1 else None)


def lid_at(cx, cz, r, y, m, hi, lo):
    return Box((cx - r, y, cz - r), (cx + r, y + .02, cz + r), {'up': round_lid(max(3, int(r * 4)), m, hi, lo)})


def pillar(r, y0, y1, m, ks=ROUND, top=None):
    """An upright round column in the middle of the block."""
    out = drum(y0, y1, (8, 8), r, [Sheet(max(1, int(.83 * r * 2)), max(1, int((y1 - y0) * 2)), (m, k)) for k in ks], 'y')
    if top is not None:
        for b in out: b.tex['up'] = solid((m, top))
    return out


def ring_of(R, r, y, m, b, n=8):
    """A ring of round section about the middle: eight drums, each turned."""
    w = 2 * (R + r) * math.tan(math.pi / n) + .02
    st = [Sheet(max(1, int(w * 2)), max(1, int(r * 1.66)), (m, max(0, min(8, b + s)))) for s in (0, 1, 2, 1, 0, -2, -3, -2)]
    return [q for i in range(n) for q in turned(drum(8 - w / 2, 8 + w / 2, (y, 8 - R), r, st, 'x'), i * 360 / n)]


def hull(h, m, win=None, top=None):
    """The lower part of a block, h pixels high, with a window (pixels from the upper left of the side) in each of its four sides."""
    H = int(h * 2)
    side = Sheet(32, H).plate(0, 0, 32, H, m, 5, .25)
    if m == 'alloy':
        for x in (4, 27): side.rect(x, 1, x + 1, H - 1, (m, 2))
    else:
        for x in (2, 28): side.rivet(x, H // 2 - 1, m, 5)
    out = []
    if win:
        x0, y0, x1, y1 = [int(v * 2) for v in win]
        side.rect(x0 - 1, y0 - 1, x1 + 1, y1 + 1, (m, 3)).rect(x0 - 1, y1, x1 + 1, y1 + 1, (m, 8)).clear(x0, y0, x1, y1)
        x0, y0, x1, y1 = win
        d, v = 2.2, 16 - h
        for s in SIDES:
            out += on_side(s, [nbox(x0, v + y0, x1, v + y1, d, d + .1, dark(int((x1 - x0) * 2), int((y1 - y0) * 2))),
                Box((16 - x1, h - y1, 0), (16 - x1 + .01, h - y0, d), {'east': solid((m, 2))}), Box((16 - x0 - .01, h - y1, 0), (16 - x0, h - y0, d), {'west': solid((m, 4))}),
                Box((16 - x1, h - y1 - .01, 0), (16 - x0, h - y1, d), {'up': solid((m, 6))}), Box((16 - x1, h - y0, 0), (16 - x0, h - y0 + .01, d), {'down': solid((m, 1))})])
    deck = top or Sheet(32, 32).plate(0, 0, 32, 32, m, 6, .25)
    return [Box((0, 0, 0), (16, h, 16), {**{s: side for s in SIDES}, 'up': deck, 'down': Sheet(32, 32).plate(0, 0, 32, 32, m, 4, .25)})] + out


def turret(id, hull_):
    d = machine(id, hull_, ('facing4', 'active'))
    d.bare = True
    return d


# ------------------------------------------------------------------------------------------------ rail gun (the ground tower)
d = turret('laser_defense_tower', 'advanced')
H, WIN = 9, (3, 2.2, 13, 6.2)
deck = Sheet(32, 32).plate(0, 0, 32, 32, 'alloy', 5, .25).rect(1, 1, 31, 31, ('graphite', 1)).rect(3, 3, 29, 29, ('graphite', 3))
for k in (3, 28): deck.rect(3, k, 29, k + 1, ('graphite', 5)).rect(k, 3, k + 1, 29, ('graphite', 5))
d.fix(*hull(H, 'alloy', WIN, deck), side=None)
# five cells in the window, one for each shot, each between its two contacts
for i in range(5):
    x, v, cell = 3.7 + i * 1.8, 16 - H + 2.2, []
    for s in SIDES:
        d.fix(*on_side(s, [nbar(x - .15, v + .3, x + 1.55, v + .8, .9, 2, 'steel', 6, sides=('north', 'down')), nbar(x - .15, v + 3.2, x + 1.55, v + 3.7, .9, 2, 'steel', 6, sides=('north', 'up'))]), side=None)
        cell += on_side(s, [nbox(x, v + .8, x + 1.4, v + 3.2, 1.1, 1.2, Sheet(3, 5, W).rect(2, 0, 3, 5, 'b4b4b4'))])
    d.part(f'cell{i}', cell, side='none', light={'by': 'speed', 'ramp': ['101c24', '2b5f78'], 'glow': 1})
# what sinks into the hull when it opens, and the two halves of the roof
coat, lining, rim_ = Sheet(30, 14).plate(0, 0, 30, 14, 'alloy', 6, .25), Sheet(28, 14, ('graphite', 2)), solid(('alloy', 7))
for x in (4, 25): coat.rect(x, 1, x + 1, 13, ('alloy', 3))
coat.rect(0, 12, 30, 13, ('alloy', 4))
d.part('sleeve', [Box((.5, 9, .5), (15.5, 16, 15.5), {s: coat for s in SIDES}),
                  Box((1.3, 9, 1.3), (1.31, 16, 14.7), {'east': lining}), Box((14.69, 9, 1.3), (14.7, 16, 14.7), {'west': lining}),
                  Box((1.3, 9, 1.3), (14.7, 16, 1.31), {'south': lining}), Box((1.3, 9, 14.69), (14.7, 16, 14.7), {'north': lining}),
                  Box((.5, 15.98, .5), (1.3, 16, 15.5), {'up': rim_}), Box((14.7, 15.98, .5), (15.5, 16, 15.5), {'up': rim_}),
                  Box((1.3, 15.98, .5), (14.7, 16, 1.3), {'up': rim_}), Box((1.3, 15.98, 14.7), (14.7, 16, 15.5), {'up': rim_})], side='none')
for side, x0, x1 in (('L', 1.3, 8), ('R', 8, 14.7)):
    t = Sheet(13, 27).plate(0, 0, 13, 27, 'alloy', 6, .25)
    for z in (6, 20): t.rect(2, z, 11, z + 1, ('alloy', 4))
    d.part('roof' + side, [Box((x0, 15.2, 1.3), (x1, 16, 14.7), {'up': t, 'down': Sheet(13, 27, ('graphite', 3)), 'north': solid(('alloy', 5)), 'south': solid(('alloy', 4)),
                                                               'west': solid(('alloy', 6)), 'east': solid(('alloy', 3))})], side='none')


def inside(name, *boxes): d.part(name, [q for b in boxes for q in (b if isinstance(b, list) else [b])], side='none', still=False)


inside('shaft', pillar(4.2, 4, 9.7, 'graphite'))
inside('table', pillar(6.2, 8.9, 10, 'steel', top=6), pillar(4.8, 9.9, 10.04, 'graphite', top=3),
       *[b for x in (2.4, 11.9) for b in (block(x, 10, 5.4, x + 1.7, 13.9, 11), block(x - .25, 11.4, 7, x + 1.95, 13.4, 9, 'graphite', 4))])
inside('body', block(4.3, 9.9, 5.4, 11.7, 11, 13.6), block(4.3, 14, 5.4, 11.7, 15.1, 13.6, b=6), block(4.3, 11, 6.5, 5.3, 14, 13.6, b=4), block(10.7, 11, 6.5, 11.7, 14, 13.6, b=4),
       block(5, 10.6, 13.6, 11, 14.4, 14.2, 'graphite', 3), *[block(5.4 + i * 1.4, 10.9, 14.2, 6.1 + i * 1.4, 14.1, 14.6, 'steel', 5) for i in range(4)],
       *[block(x, 10.6, 8, x + .5, 14.4, 12.6, 'graphite', 4) for x in (3.95, 11.55)])
# first stage: two thick rails and the clamps that hold them together, for a current pushes the rails of a gun apart
inside('first', block(5.7, 13.3, 1.2, 10.3, 14.9, 12.2, b=6), block(5.7, 10.1, 1.2, 10.3, 11.7, 12.2, b=4),
       *[block(x, 10.9, z, x + .55, 14.1, z + 1.1, 'graphite', 4) for x in (5.35, 10.1) for z in (1.8, 5, 8.2)])


def pits(w, h):
    """How hot each pixel of a rail gets: most along the middle, where the arc ran, and in the pits it left."""
    s, r = np.zeros((h, w)), np.random.RandomState(w * 7 + h)
    for y in range(h):
        for x in range(w):
            m = 1 - abs((x if w < h else y) - (min(w, h) - 1) / 2) / max(1, min(w, h) / 2)
            s[y, x] = min(255, 120 + 70 * m + r.randint(0, 50) + (30 if r.rand() < .16 else 0)) / 255
    return s


def tinted(field, color):
    s = Sheet(field.shape[1], field.shape[0], W)
    for y in range(s.h):
        for x in range(s.w): s.a[y, x, :3] = [int(round(255 * min(1, max(0, v)))) for v in color(field[y, x])]
    return s


def ember(heat):
    """The colour of copper that is this hot: it is dark red first, then orange, and only the hottest spots are white."""
    step = lambda a, b, v: (lambda t: t * t * (3 - 2 * t))(min(1, max(0, (v - a) / (b - a))))
    return lambda q: (.65 * q * .72 + 1.1 * step(.04, .42, q * heat), .65 * q * .44 + .95 * step(.1, 1.05, q * heat), .65 * q * .28 + .8 * step(.72, 1.3, q * heat))


INNER = Sheet(5, 22, ('copper', 5)).rect(0, 0, 1, 22, ('copper', 7)).rect(4, 0, 5, 22, ('copper', 3))
HEATS = 8
for name, y0, y1, k in (('top', 13.3, 14.5, 7), ('bottom', 10.5, 11.7, 5)):
    top = name == 'top'
    face, foot = ('down', -.3) if top else ('up', .3)
    # second stage: slim prongs, copper on the inner side
    inside('prong_' + name, block(6.7, y0, 1, 9.3, y1, 12, 'alloy', k, **{face: INNER}), block(6.4, y0 - (0 if top else .3), .6, 9.6, y1 + (.3 if top else 0), 1.9, 'graphite', 4))

    def skin(paint):
        y = y0 - .02 if top else y1 + .02
        return [Box((6.7, y - .01, 1), (9.3, y + .01, 12), {face: tinted(pits(5, 22), paint)}),
                Box((6.68, y0 if top else y1 - .45, 1), (9.32, y0 + .45 if top else y1, 12), {'west': tinted(pits(22, 1), paint), 'east': tinted(pits(22, 1), paint)}),
                Box((6.7, y0 if top else y1 - .5, .58), (9.3, y0 + .5 if top else y1, .6), {'north': tinted(np.full((1, 5), .8), paint)})]
    inside('live_' + name, skin(lambda q: (q, q, q)))       # coloured by the charge that runs up the rails
    for i in range(1, HEATS + 1): inside(f'hot_{name}_{i}', skin(ember(1.5 * i / HEATS)))

# ------------------------------------------------------------------------------------------------ array of ten crystals (the station)
d = turret('sky_patrol_laser_tower', 'advanced')
H, WIN, AT = 7.6, (3.5, 2, 12.5, 5.4), [(8 + 5.75 * math.sin(i * math.tau / 10), 8 - 5.75 * math.cos(i * math.tau / 10)) for i in range(10)]
deck = Sheet(32, 32).plate(0, 0, 32, 32, 'alloy', 6, .25)
deck.paste(disc(30, lambda r, a, x, y: ('graphite', 2) if .58 < r < .96 else ('alloy', 4) if .5 < r <= 1 else None), 1, 1)
d.fix(*hull(H, 'alloy', WIN, deck), *[lid_at(x, z, 1.35, H + .02, 'graphite', 0, 0) for x, z in AT], *pillar(3, H, H + .8, 'steel', top=7), side=None)
v, c = 16 - H, (WIN[1] + WIN[3]) / 2
rod = []
for s in SIDES:
    d.fix(*on_side(s, [nbar(x, v + c - 1, x + 1, v + c + 1, .5, 1.8, 'steel', 5, sides=('north', 'up', 'west', 'east')) for x in (WIN[0], WIN[2] - 1)]), side=None)
    rod += on_side(s, [nbox(WIN[0] + 1, v + c - .75, WIN[2] - 1, v + c + .75, 1, 1.1, Sheet(14, 3, W).rect(0, 2, 14, 3, 'c0c0c0'))])
d.part('rod', rod, side='none', light={'by': 'speed', 'ramp': ['36205a', 'a46be3'], 'glow': 1})
d.part('eye', [lid_at(8, 8, 1.9, H + .84, 'plain', 8, 7)], side='none', light={'by': 'speed', 'ramp': ['2c1c48', '8664bd'], 'glow': 1})
#: half width, from, to (pixels from the middle), half depth, shade (0: the dark band)
CRYSTAL = ((1.25, -2.4, 2.2, 1.05, 6), (.95, 2.2, 4.1, .7, 7), (.65, 4.1, 5.4, .4, 8), (.9, -4.2, -2.4, .65, 4), (1.4, -1, -.2, 1.2, 0))
shut = []
for x, z in AT:
    for w, a, b, hz, k in CRYSTAL:
        q = block(x - w, 10.6 + a, z - hz, x + w, 10.6 + b, z + hz, 'alloy' if k else 'graphite', k or 4)
        for s in ('north', 'south'):       # the slit between its two shells
            f = q.tex[s] = q.tex[s].copy()
            f.rect(f.w // 2, 0, f.w // 2 + 1, f.h, VIOLET[0])
        shut.append(q)
d.part('rack', shut, side='none')
# one of them, its middle in the middle of the block and its tip up: two shells and the light between them
for name, sx in (('left', -1), ('right', 1)):
    inside(name, *[block(*(lambda p, q: (p, 8 + a, 8 - hz, q, 8 + b, 8 + hz))(*sorted((8 + sx * .3, 8 + sx * w))), 'alloy' if k else 'graphite', k or 4) for w, a, b, hz, k in CRYSTAL])
inside('core', Box((7.7, 4.2, 7.45), (8.3, 13, 8.55), {k: solid(W) for k in FACES}))

# ------------------------------------------------------------------------------------------------ tesla coil, in the open
d = machine('tesla', 'basic', ('facing4', 'active'))
d.bare = True
SHADED = (3, 5, 6, 5, 3, 2, 2, 2)
d.fix(*hull(3.6, 'iron'), Box((.5, 3.6, .5), (15.5, 3.64, 15.5), {'up': round_lid(30, 'graphite', 2, 2)}), side=None)
for R, y in ((7.0, 4.7), (5.5, 4.4)): d.fix(*ring_of(R, .62, y, 'copper', 5), side=None)       # the thick winding below: few turns, much current
for i in range(4): d.fix(*turned([block(7.5, 3.6, .9, 8.5, 4.2, 3.6, 'graphite', 4)], i * 90 + 45), side=None)
wind = []
for k in ROUND:
    s = Sheet(4, 13)
    for y in range(13): s.rect(0, y, 4, y + 1, ('copper', k if y % 2 == 0 else max(1, k - 3)))
    wind.append(s)
d.fix(*pillar(3.3, 3.6, 5, 'graphite', SHADED, top=5), *drum(5, 11.5, (8, 8), 2.4, wind, 'y'), *pillar(2.9, 11.5, 12.4, 'graphite', SHADED), side=None)     # the fine one
d.fix(*ring_of(4.9, 1.7, 14, 'alloy', 5), Box((4, 13.7, 4), (12, 13.75, 12), {'up': round_lid(16, 'alloy', 5, 4), 'down': round_lid(16, 'alloy', 2, 2)}), lid_at(8, 8, 1.2, 13.8, 'steel', 7, 5), side=None)
