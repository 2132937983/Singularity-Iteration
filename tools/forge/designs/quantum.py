"""Matter, patterns, places. Fewer parts than before, nothing that wears; light stands only where the work is."""
from stock import *

# ------------------------------------------------------------------------------------------------ matter generator
d = machine('matter_elc', 'advanced', up=3.5, down=6, warm=8, cool=14)
BEAM = {'by': 'speed', 'ramp': ['0b3f47', '18b4c4', 'c8fbff'], 'glow': 1, 'beat': .5, 'floor': .75}
view(d, 3, 2, 13, 14, 5, oct_(20, 24, 3), rim=('graphite', 3, 2))


def spark(n, core=.34):
    return disc(n, lambda r, a, x, y: None if r > 1 else 'ffffff' if r < core else 'e9a8ff' if r < .7 else 'a845d0')


def tank(v0, v1):
    """The glass the matter drips into: what stands in it is what the tank holds."""
    w, h = 18, int((v1 - v0) * 2)
    d.fix(nbox(3.5, v0, 12.5, v1, 3.9, 4, Sheet(w, h, ('graphite', 1))))
    d.part('matter', [nbox(3.5, v0, 12.5, v1, 1.5, 1.6, pool('uu', w, h)), nbox(3.5, v0, 12.5, v0 + .01, 1.5, 3.9, {'up': Sheet(18, 5, ('uu', 5)).rect(0, 4, 18, 5, ('uu', 7))})], pivot=(8, 16 - v1, 2), light={'glow': .45},
           show='level', moves=[{'do': 'grow', 'axis': 'y', 'by': 'level', 'from': .04, 'to': 1}])
    glass = Sheet(w, h)
    for y in range(h): glass.put(1, y, ('glass', 7)).put(w - 2, y, ('glass', 5))
    for y in range(1, h, 2): glass.put(w - 3, y, ('steel', 8))
    d.fix(nbox(3.5, v0, 12.5, v1, 1.3, 1.35, glass), nbar(3, v0 - .5, 13, v0, 1.1, 1.9, 'steel', 6, sides=('north', 'up', 'down')), nbar(3, v1, 13, 14, .6, 4.4, 'steel', 5, sides=('north', 'up')))
# two beams of light meet: where they cross, light turns into matter, and the matter drips into the glass
tank(10.5, 13.3)
for side, x in ((0, 3), (1, 13)):
    m_ = lambda a, b: (a, b) if not side else (16 - b, 16 - a)
    for (u0, u1), v, r, k, mm in ((m_(3, 4), 6, 2.1, 6, 'steel'), (m_(4, 4.6), 6, 1.6, 5, 'copper'), (m_(4.6, 5.2), 6, 1.0, 7, 'steel')):
        d.fix(nbar(u0, v - r, u1, v + r, 2.6 - r * .7, 2.6 + r * .7, mm, k, sides=('north', 'up', 'down', 'west', 'east')))
    u0, u1 = m_(5.2, 7.4)
    d.part(f'beam_{side}', [nbox(u0, 5.5, u1, 6.5, 2.5, 2.6, Sheet(4, 2, W))], light=BEAM, show='run', still=False)
d.part('spark', [nbox(6.75, 4.75, 9.25, 7.25, 2.3, 2.35, spark(5))], pivot=(8, 10, 2.3), light={'glow': 1, 'beat': .5, 'curve': 'pulse', 'floor': .7}, show='run', still=False)
d.part('target', [], show='run', still=False, goods=lies(8, 9.45, 1.9, (.42, .42, .3), 'piece'))     # scrap in the amplifier slot: the beams hit it instead of each other
d.part('drop', [nbox(7.25, 6.6, 8.75, 8.2, 2.35, 2.4, disc(3, lambda r, a, x, y: ('uu', 8) if x + y == 1 else ('uu', 6)))], pivot=(8, 8, 2.4), light={'glow': .8}, show='run', still=False, moves=[{'do': 'slide', 'axis': 'y', 'curve': 'saw', 'amount': -3.6, 'rate': .5}])
for s in ('west', 'east'):
    view(d, 5, 6, 11, 10, 1.2, side=s)
    for i, v in enumerate((6.5, 7.75, 9)):
        d.part(f'line_{s}_{i}', on_side(s, [nbox(5, v, 11, v + .5, .7, .8, solid(W))]), side=s, light={'by': 'speed', 'ramp': ['0b3f47', '0f8a98', '35d0d8'], 'glow': 1})

# ------------------------------------------------------------------------------------------------ replicator: a beam builds a cube
d = machine('replicator_elc', 'advanced', up=1, down=2)
view(d, 3, 2, 13, 13.5, 6)
d.fix(nbar(3, 12, 13, 13.5, .5, 5.9, 'steel', 5, sides=('north', 'up')), nbar(3, 2, 13, 3.2, .6, 5.9, 'steel', 5, sides=('north', 'down')), *[nbar(u, 3.2, u + .8, 12, 4.4, 5.4, 'copper', 5, sides=('north', 'west', 'east')) for u in (3.6, 11.6)])
d.part('copy', [], show='run', still=False, goods=lies(8, 4, 3.5, (1.1, 1.1, 1.1), 'product', 'grow'))
d.part('beam', [nbox(7.75, 4.4, 8.25, 12, 3.2, 3.3, solid(W))], show='run', still=False, light={'glow': 1, 'by': 'speed', 'ramp': ['1a8390', 'c8fafa'], 'beat': 2, 'floor': .4}, moves=[slide('x', 'sine', 1.6, 1.25)])
d.part('head', [nbar(7, 3.2, 9, 4.4, 2.4, 4.2, 'steel', 7, sides=('north', 'down', 'west', 'east'))], moves=[slide('x', 'sine', 1.6, 1.25)])
for s in ('west', 'east', 'south'):
    view(d, 5, 5, 11, 11, 1, side=s)
    d.fix(*on_side(s, [nbar(5.5, v, 10.5, v + .8, .3, .9, 'copper', 5, sides=('north', 'up', 'down')) for v in (5.6, 7, 8.4, 9.8)]), side=s)

# ------------------------------------------------------------------------------------------------ scanner: a sample between two lenses, a line of light
d = machine('scanner_elc', 'advanced', (), '')
for s in SIDES:
    d.draw(s).a[:] = HULLS['advanced']['front']().a
    view(d, 3, 3, 13, 12.5, 2.5, side=s)
    grid = Sheet(20, 19, ('cyan', 0))
    for i in range(0, 20, 4): grid.rect(i, 0, i + 1, 19, ('cyan', 1))
    for i in range(2, 19, 4): grid.rect(0, i, 20, i + 1, ('cyan', 1))
    grid.rect(0, 9, 20, 10, ('cyan', 5)).rect(0, 10, 20, 11, ('cyan', 3))
    d.fix(*on_side(s, [nbox(3, 3, 13, 12.5, 2.1, 2.2, grid), nbar(3, 11.5, 13, 12.5, .4, 2, 'steel', 5, sides=('north', 'up'))]), side=s)
    at_ = on_side(s, (8, 4.5, 1.2))
    d.part('sample_' + s, [], side=s, show='run', still=False, goods=lies(*at_, {'north': (1, 1, .28), 'south': (-1, 1, -.28)}.get(s, (.28, 1, 1)), 'piece'))
view(d, 4, 4, 12, 12, 2, round_(16), side='up')
d.fix(*on_side('up', [nbox(4, 4, 12, 12, 1.4, 1.5, disc(16, lambda r, a, x, y: ('cyan', 6) if r < .3 else ('cyan', 4) if r < .55 else ('cyan', 2) if r < .8 else ('graphite', 2)))]), side='up')

# ------------------------------------------------------------------------------------------------ pattern storage: a rack of crystal plates
d = machine('pattern_storage', 'advanced', up=.4, down=.8)
plate_ = text(3, 4, 'LLm\nLmm\nmmd\nmdd', L=('cyan', 7), m=('cyan', 5), d=('cyan', 3))
for y in (2.5, 6.5, 10.5):
    view(d, 2.5, y, 13.5, y + 3, 2.6, rim=('alloy', 4, 1))
    d.fix(*[nbox(3 + i * 1.75, y + .5, 4.5 + i * 1.75, y + 2.5, .8, 2.4, {'north': plate_, 'up': solid(('cyan', 6)), 'west': solid(('cyan', 4)), 'east': solid(('cyan', 2))}) for i in range(6)])
d.part('reader', [nbox(7.05, 2.7, 8.95, 5.3, .5, .55, text(4, 5, 'wwww\nw..w\nw..w\nw..w\nwwww', w=W))], show='run', still=False, light={'glow': 1}, moves=[slide('x', 'wave', -4.2, .25)])
louvres(d)

# ------------------------------------------------------------------------------------------------ neutron polymerizer: two chains of beads round a source
d = machine('neutron_polymerizer', 'advanced', up=1.4, down=2.6)
view(d, 2.5, 2.5, 13.5, 13.5, 4.5, round_(22))
for k, (n, r, m, way) in enumerate(((12, 4.4, 'cyan', 1), (6, 2.5, 'violet', -1))):
    b = [nbox(8 - r - .2, 8 - r - .2, 8 + r + .2, 8 + r + .2, 2.4 + k * .6, 2.5 + k * .6, disc(int(r * 4) + 1, lambda q, a, x, y: ('steel', 5) if .88 < q <= 1 else None))]
    for i in range(n):
        a = math.tau * i / n
        u, v = 8 + r * math.cos(a), 8 + r * math.sin(a)
        b.append(nbox(u - .75, v - .75, u + .75, v + .75, 1.6 + k * .6, 2.6 + k * .6, {'north': Sheet(3, 3, (m, 4)).rect(0, 0, 2, 1, (m, 7)).put(0, 1, (m, 7)).rect(1, 2, 3, 3, (m, 3)), 'up': solid((m, 6)), 'west': solid((m, 5)), 'east': solid((m, 3)), 'down': solid((m, 2))}))
    d.turn(f'chain_{k}', b, (8, 8, 2), 'z', .25 * way, same=n)
d.part('source', [nbox(7, 7, 9, 9, 1.4, 4.4, {'north': Sheet(4, 4, W), 'up': solid(W), 'west': solid(W), 'east': solid(W), 'down': solid('d0d0d0')})], light={'by': 'speed', 'ramp': ['5d6468', 'a8f4f4', 'ffffff'], 'glow': 1, 'beat': 1, 'floor': .6})
louvres(d)

# ------------------------------------------------------------------------------------------------ teleporter: bars of light on the sides, a plate to stand on
d = machine('teleporter_elc', 'advanced', ('active',), up=1.2, down=2.5)
CY = ['0b3f47', '1a8390', '43cbd4']
for s in SIDES:
    d.draw(s).a[:] = HULLS['advanced']['front']().a
    for i, u in enumerate((3.5, 7, 10.5)):
        view(d, u, 2.5, u + 2, 13.5, 1.4, side=s, rim=('alloy', 4, 1))
        d.part(f'bar_{s}_{i}', on_side(s, [nbox(u, 2.5, u + 2, 13.5, .9, 1, Sheet(4, 22, W).rect(3, 0, 4, 22, 'c0c0c0'))]), side=s, light={'by': 'speed', 'ramp': CY, 'glow': 1, 'beat': .5, 'floor': .8})
view(d, 2.5, 2.5, 13.5, 13.5, 1.5, round_(22), side='up')
d.part('plate', on_side('up', [nbox(2.5, 2.5, 13.5, 13.5, 1, 1.1, disc(22, lambda r, a, x, y: 'ffffff' if r < .3 else 'b8b8b8' if r < .42 else 'e0e0e0' if r < .78 else '909090'))]), side='up', light={'by': 'speed', 'ramp': CY, 'glow': 1, 'beat': .5, 'floor': .8})
for a in range(4):
    d.fix(*on_side('up', [nbar(*((7.25, 2.5, 8.75, 5), (11, 7.25, 13.5, 8.75), (7.25, 11, 8.75, 13.5), (2.5, 7.25, 5, 8.75))[a], .2, 1, 'alloy', 5, sides=('north', 'up', 'down', 'west', 'east'))]), side='up')

# ------------------------------------------------------------------------------------------------ chunk loader: a pearl in brass that keeps the place
d = machine('chunk_loader', 'basic', ('lit',), up=1.5, down=3)
for s in FACES:
    if s in SIDES: d.draw(s).a[:] = HULLS['basic']['front']().a
    view(d, 3, 3, 13, 13, 2.5, round_(20), side=s, rim=('brass', 4, 2))
    d.part('pearl_' + s, on_side(s, [nbox(5.5, 5.5, 10.5, 10.5, 1.4, 1.5, disc(10, lambda r, a, x, y: None if r > 1 else 'ffffff' if (x - 3) ** 2 + (y - 3) ** 2 < 3 else 'd0d0d0' if r < .7 else '989898'))]), side=s, light={'by': 'speed', 'ramp': ['0e382d', '217a5e', '7dd4b5'], 'glow': 1, 'beat': .4, 'floor': .7})
    rotor(d, 'ring_' + s, 8, 8, 4.5, .9, lambda r, a, x, y: ('blue', 5 if x + y < 17 else 3) if .8 < r <= 1 and (a * 4) % 1 < .74 else None, .1, 4, side=s)

# ------------------------------------------------------------------------------------------------ tesla coil
d = machine('tesla', 'basic', ('facing4', 'active'), up=.8, down=1.4)
wind = Sheet(32, 4).rect(0, 0, 32, 1, ('copper', 6)).rect(0, 1, 32, 2, ('copper', 4)).rect(0, 2, 32, 3, ('copper', 2)).rect(0, 3, 32, 4, ('graphite', 1))
for s in SIDES:
    f = d.draw(s)
    f.rect(0, 0, 32, 32, ('graphite', 1))
    for i in range(7): f.paste(wind, 0, 2 + i * 4)
    f.rect(0, 0, 32, 2, ('graphite', 4)).rect(0, 0, 32, 1, ('graphite', 6)).rect(0, 30, 32, 32, ('graphite', 3)).rect(0, 31, 32, 32, ('graphite', 2))
for s in ('up', 'down'):
    d.draw(s).a[:] = quarters('graphite', 4).a
d.fix(*on_side('up', [nbox(4, 4, 12, 12, -.4, 0, {'north': disc(16, lambda r, a, x, y: None if r > 1 else ('copper', 7 if x + y < 12 else 5 if r < .8 else 3))})]), side='up')
d.part('corona', on_side('up', [nbox(2, 2, 14, 14, -.05, -.02, disc(24, lambda r, a, x, y: 'ffffff' if .74 < r <= 1 and (a * 9 + r * 3) % 1 < .3 else None))]), show='run', still=False, side='up', light={'glow': 1, 'beat': 3, 'floor': .1, 'by': 'speed', 'ramp': ['5a80d0', 'e8f0fc']})
d.puff('glint', (4, 16.4, 4), (12, 16.8, 12), rate=2, by='speed')

# ------------------------------------------------------------------------------------------------ quantum generator; what only creative players have
VI = ['28143f', '5b3085', 'b990e2']


def iris(d, sides, r=5.5):
    for s in sides:
        if s in SIDES: d.draw(s).a[:] = HULLS['advanced']['front']().a
        view(d, 8 - r, 8 - r, 8 + r, 8 + r, 3, round_(int(r * 4)), side=s)
        d.fix(*on_side(s, [nbox(8 - r, 8 - r, 8 + r, 8 + r, 1.2, 1.3, disc(int(r * 4), lambda q, a, x, y: ('steel', 5 if (a * 8) % 1 < .5 else 3) if .62 < q <= 1 and (a * 8 + q * 1.4) % 1 > .12 else None))]), side=s)
        yield s


d = machine('quantum_generator', 'advanced', ('facing4', 'active'), '_on', 'generator/block_', up=3, down=6)
for s in iris(d, SIDES):
    d.part('core_' + s, on_side(s, [nbox(4.5, 4.5, 11.5, 11.5, 2.2, 2.3, disc(14, lambda r, a, x, y: 'ffffff' if r < .4 else 'd0d0d0' if r < .7 else 'a0a0a0' if r < 1 else None))]), side=s, light={'by': 'speed', 'ramp': VI, 'glow': 1, 'beat': .5, 'floor': .75})
# One window in front, a terminal on every other side. What gives as much as one sets: a bolt, and a lamp for each voltage that the
# output reaches. What never ends: a band without an end, its light runs on and on.
BOLT = [(11, 17), (10, 16), (9, 14), (8, 13), (7, 11), (6, 10), (5, 16), (4, 15), (9, 14), (8, 13), (7, 11), (6, 10), (5, 9), (4, 7)]     # each row: from, to


def socketed(id, m, states, on):
    d = machine(id, 'advanced', states, on, 'generator/block_', up=.4, down=.4)
    for s in FACES:
        d.draw(s).a[:] = HULLS['advanced']['front']().a
        if s != 'north': outlet(d, s, m)
    return d


bolt = Sheet(22, 22)
for y, (a, b) in enumerate(BOLT, 1): bolt.rect(a, y, b, y + 1, ('gold', 6)).rect(a, y, a + 1, y + 1, ('gold', 8)).rect(b - 1, y, b, y + 1, ('gold', 4))
d = socketed('creative_generator', 'gold', ('facing4', 'active'), '_on')
lit = dark(22, 22).paste(bolt, 0, 0)
for i in range(7): lit.rect(1 + i * 3, 18, 3 + i * 3, 21, ('gold', 1)).rect(1 + i * 3, 18, 3 + i * 3, 19, ('gold', 2))
d.window('north', 2.5, 2.5, 13.5, 13.5, 1.2, dark(22, 22), None, ('graphite', 4, 2), on=lit)       # switched off it is black
d.part('bolt', [nbox(2.5, 2.5, 13.5, 13.5, 1.1, 1.15, bolt)], show='run', light={'by': 'run', 'glow': 1})
for i in range(7):      # LV, MV, HV, EV, IV, LuV, ZPMV
    lamp = Sheet(2, 3, ('gold', 6)).rect(0, 0, 2, 1, ('gold', 8))
    d.part(f'volts_{i}', [nbox(3 + i * 1.5, 11.5, 4 + i * 1.5, 13, 1.1, 1.15, lamp)], show='level', light={'by': 'level', 'glow': 1, 'from': (i + .3) / 7, 'to': (i + .6) / 7, 'ramp': ['2c2c2c', 'ffffff']})


def endless(n=16):
    """The band and the light on it, n moments; after the last the first comes again."""
    spots = [(10.5 + 9 * math.cos(t) / (1 + math.sin(t) ** 2), 10.5 + 15 * math.sin(t) * math.cos(t) / (1 + math.sin(t) ** 2), t / math.tau) for t in (math.tau * i / 720 for i in range(720))]
    near = {(x, y): min((math.hypot(x - u, y - v), p) for u, v, p in spots) for x in range(22) for y in range(22)}
    return [Sheet(32, 32).paste(disc(22, lambda r, a, x, y: None if near[x, y][0] >= 1.75 else ('super', int(4 + 4.4 * ((near[x, y][1] * 2 - i / n) % 1)) if near[x, y][0] < 1.1 else 3)), 0, 0) for i in range(n)]


d = socketed('unlimit_generator', 'super', ('facing4',), '')
view(d, 2.5, 2.5, 13.5, 13.5, 1.2, rim=('graphite', 4, 2))
d.part('band', [nbox(2.5, 2.5, 13.5, 13.5, .7, .75, Anim('endless', endless(), 2).cut(22, 22, 0, 0))], light={'by': 'run', 'glow': 1})
