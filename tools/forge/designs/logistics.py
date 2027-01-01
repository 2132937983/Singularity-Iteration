"""What moves goods and fluids, what tends the fields, benches and hulls. Water and what goes in is blue, what goes out is green
(fluids); goods go in through a red mouth and out through a yellow one, as they always did."""
from stock import *

def mouth(d, side, m, n=8, depth=3, inside='graphite', k=5):
    """A round pipe end in the colour of what it is for."""
    a = 8 - n / 2
    view(d, a, a, 16 - a, 16 - a, depth, round_(n * 2), side=side, rim=(m, k, 2))
    return d


def valve(d, side='north', r=2.6, turn=True):
    cross = disc(int(r * 4), lambda q, a, x, y: None if q > 1 else ('steel', 6 if x + y < r * 4 else 4) if abs(x - r * 2 + .5) < 1.1 or abs(y - r * 2 + .5) < 1.1 or q > .84 else None)
    if turn: d.turn('valve', on_side(side, [nbox(8 - r, 8 - r, 8 + r, 8 + r, 1.2, 1.3, cross)]), on_side(side, (8, 8, 1.2)), AXIS[side][0], .4, same=4, side=side)
    else: d.fix(*on_side(side, [nbox(8 - r, 8 - r, 8 + r, 8 + r, 1.2, 1.3, cross)]), side=side)


# ------------------------------------------------------------------------------------------------ fluids
for id, hull in (('fluid_distributor_elc', 'basic'), ('weighted_fluid_distributor_elc', 'advanced')):
    d = machine(id, hull, up=.5, down=1)
    for s in FACES:
        if s in SIDES: d.draw(s).a[:] = HULLS[hull]['front']().a
        mouth(d, s, 'blue' if s == 'north' else 'green')
        if s != 'north': d.fix(*on_side(s, [nbar(4.5, 7.6, 11.5, 8.4, .8, 1.4, 'steel', 5, sides=('north', 'up', 'down'))]), side=s)
        if hull == 'advanced' and s != 'north':     # the share of each way out is set: a scale round the mouth
            f = d.draw(s)
            for i in range(8):
                f.rect(9 + i * 2 - 1, 28, 9 + i * 2, 29, ('graphite', 2))
    d.part('water', [nbox(4, 4, 12, 12, 2.6, 2.7, pool('clear', 16, 16))], show='run', goods=real('4a92e6'))
    valve(d, r=3)

d = machine('fluid_regulator_elc', up=.6, down=1)
dial(d, 4.5, 2, 7, 'flow', zones=((1, ('blue', 3)),))
view(d, 2.5, 10.5, 13.5, 13.5, 2, oct_(22, 6, 2))
d.part('flow', [nbox(2.5, 10.5, 13.5, 13.5, 1.2, 1.3, pool('clear', 22, 6))], show='run', goods=real('4a92e6'))
d.fix(*[nbar(u, 10.5, u + .7, 13.5, .3, .9, 'steel', 5, sides=('north', 'west', 'east')) for u in (5.5, 9.8)])
for s in ('west', 'east'): mouth(d, s, 'blue')
wheel_ = disc(16, lambda r, a, x, y: None if r > 1 else ('red', 5 if x + y < 15 else 3) if r > .76 else ('steel', 6) if r < .22 else ('red', 4) if abs((a * 4) % 1 - .5) < .1 else None)
rotor(d, 'handwheel', 8, 8, 4, -.45, lambda r, a, x, y: tuple(['red', 5 if x + y < 15 else 3]) if .76 < r <= 1 else ('steel', 6) if r < .22 else ('red', 4) if r <= 1 and abs((a * 4) % 1 - .5) < .1 else None, .15, 4, side='up')

# ------------------------------------------------------------------------------------------------ goods
d = machine('item_distributor_elc', 'basic', ('facing4',), '')
for s in FACES:
    if s in SIDES: d.draw(s).a[:] = HULLS['advanced']['front']().a
    m = 'red' if s == 'north' else 'yellow'
    view(d, 3.5, 3.5, 12.5, 12.5, 4, None, side=s, rim=(m, 4, 2))
    belt = Sheet(18, 8, ('graphite', 2))
    for y in range(8): belt.rect(0, y, 18, y + 1, ('graphite', 4 if y % 3 == 0 else 2)).rect(0, y, 1, y + 1, ('steel', 4)).rect(17, y, 18, y + 1, ('steel', 3))
    d.fix(*on_side(s, [nbox(3.5, 9.6, 12.5, 11, .6, 4, {'north': Sheet(18, 3, ('graphite', 3)).rect(0, 0, 18, 1, ('graphite', 5)), 'up': belt}), nbar(3.5, 11, 12.5, 12.5, 1.2, 4, 'steel', 3, sides=('north',))]), side=s)
d.part('load', [], show='level', still=False, goods=lies(8, 6.4, 2.3, (1, 1, .9), 'piece'))     # what waits in it, or what it has just passed on

d = machine('item_buffer_elc', states=('facing4', 'lit'), up=.4, down=.6)
for s in SIDES:
    d.draw(s).a[:] = HULLS['basic']['front']().a
    view(d, 2.5, 2.5, 13.5, 13.5, 2.5, side=s)     # no deeper: behind the corner begins the next window
    d.fix(*on_side(s, [nbar(2.5, 7.6, 13.5, 8.4, .2, 2.5, 'steel', 5, sides=('north', 'up', 'down')), nbar(7.7, 2.5, 8.3, 13.5, .3, 2.5, 'steel', 4, sides=('north', 'west', 'east'))]), side=s)
    for i, (x, y) in enumerate(((5.1, 8.4), (10.9, 8.4), (5.1, 2.5), (10.9, 2.5))): cell(d, s, i, x, y, 1.35, .8, 1.1, .6, show='level')     # the first four kinds that it holds
throat(d)

d = machine('sorter_elc', states=(), on='')
for s in FACES:
    if s in SIDES: d.draw(s).a[:] = HULLS['basic']['front']().a
    view(d, 3, 3, 13, 13, 3, side=s)
    flap = Sheet(9, 9)
    for y in range(9):
        for x in range(9):
            if x + y <= 9: flap.put(x, y, ('yellow', 5 if (x + y) % 2 else 4) if x + y > 7 else ('steel', 6 if x == 0 or y == 0 else 4))
    b = []
    for i in range(4):
        q = Sheet(9, 9)
        q.a = np.rot90(flap.a, -i).copy()
        u, v = ((3, 3), (8.5, 3), (8.5, 8.5), (3, 8.5))[i]
        b.append(nbox(u, v, u + 4.5, v + 4.5, .8, .9, q))
    d.fix(*on_side(s, b), side=s)

# ------------------------------------------------------------------------------------------------ coolant for a reactor: four cartridges, four needles
for id, m in (('lapis_reactor_coolant_injector', 'blue'), ('redstone_reactor_coolant_injector', 'red')):
    d = machine(id, 'basic', ('facing6', 'active'), up=.6, down=1)
    for i, (u, v) in enumerate(((2.5, 2.5), (9, 2.5), (2.5, 9), (9, 9))):
        view(d, u, v, u + 4.5, v + 4.5, 3, round_(9), rim=('graphite', 4, 1))
        d.fix(nbox(u + .5, v + .5, u + 4, v + 4, 1.6, 1.7, disc(7, lambda r, a, x, y: None if r > 1.05 else (m, 5 if x + y < 6 else 3))))
        d.part(f'needle_{i}', [nbar(u + 1.75, v + 1.75, u + 2.75, v + 2.75, -.2, 1.6, 'steel', 7, sides=('north', 'up', 'down', 'west', 'east'))], moves=[{**slide('z', 'dip', .9, .8), 'phase': i / 4}])
    louvres(d)

# ------------------------------------------------------------------------------------------------ fields
LEAF = text(20, 9, """
....J.......I.......
...JI...J...HI...J..
.J..H..JI..IH...JI..
.HI.HIJH...HJI..H...
..HH.HH..I.HH.I.HI..
...HHH...HHHH.HHH...
....HG....GH...HG...
....GH....HG...GH...
....HG....GH...HG...""", J=('uranium', 7), I=('uranium', 6), H=('uranium', 4), G=('uranium', 3))


def field(d, side):
    d.draw(side).a[:] = HULLS[d.hull]['front']().a
    view(d, 3, 3, 13, 12.5, 5, side=side)
    soil = Sheet(20, 4, ('oak', 3)).rect(0, 0, 20, 1, ('oak', 5))
    for x in range(20): soil.put(x, 1 + x * 7 % 3, ('oak', 1 + x % 2))
    d.fix(*on_side(side, [nbox(3, 10.5, 13, 12.5, 1, 5, {'north': soil, 'up': Sheet(20, 8, ('oak', 4))}), nbox(3, 6, 13, 10.5, 2.4, 2.5, LEAF), nbox(3, 5.4, 13, 9.9, 3.8, 3.9, LEAF)]), side=side)


d = machine('matron_elc', states=('facing4', 'working'), up=.8, down=1.4)
field(d, 'north')
d.part('sprinkler', [nbar(6.5, 3, 9.5, 4, 1.2, 3.2, 'brass', 5, sides=('north', 'down', 'west', 'east')), nbar(7.4, 4, 8.6, 4.8, 1.6, 2.8, 'steel', 6, sides=('north', 'down', 'west', 'east'))], moves=[slide('x', 'sine', 2.8, .3)])
d.puff('drip', (4, 11.6, 1), (12, 11.6, 3), way=(0, -1, 0), rate=3)
pills(d, 'west', 'water'); pills(d, 'east', 'water')
louvres(d)

d = machine('harvest_elc', states=('working',), up=.7, down=1.2)
for s in SIDES:
    field(d, s)
    rotor(d, 'sickle_' + s, 8, 7.4, 3.6, 1, lambda r, a, x, y: None if r > 1 or .22 < r < .5 else ('graphite', 4) if r <= .22 else (('steel', 8 if r > .84 else 5) if (a * 3) % 1 < .55 else None), .8, 3, side=s)
throat(d)

# the planet that a terraformer has in mind
rng = np.random.default_rng(5)
MAP = np.zeros((16, 48), int)
for cx, cy, r in ((7, 6, 4.4), (13, 10, 3.6), (26, 7, 5), (33, 11, 3.2), (42, 4, 3)):
    for y in range(16):
        for x in range(48):
            dx = min(abs(x - cx), 48 - abs(x - cx))
            if (dx * dx + (y - cy) ** 2) ** .5 < r + ((x * 7 + y * 5) % 3) * .5: MAP[y, x] = 1


def planet():
    out = []
    for f in range(24):
        s = Sheet(16, 16)
        for y in range(16):
            for x in range(16):
                X, Y = (x - 7.5) / 7.8, (y - 7.5) / 7.8
                q = X * X + Y * Y
                if q > 1: continue
                lon = math.asin(max(-1, min(1, X / max(.05, math.sqrt(1 - Y * Y))))) / math.pi * 24
                land = MAP[y, int(lon + 12 + f * 2) % 48]
                k = 5 - (X + Y > .5) - (X + Y > 1) + (X + Y < -.7)
                s.put(x, y, ('steel', 8) if abs(Y) > .9 else ('uranium' if land else 'water', k))
        out.append(s)
    return out


globe = Anim('planet', planet(), 4)
d = machine('terra_elc', up=2, down=4)
view(d, 2.5, 2, 13.5, 13, 4.5, round_(22))
d.part('globe', [nbox(4, 3.5, 12, 11.5, 2.4, 2.5, globe.cut(16, 16))], show='run', light={'by': 'speed', 'glow': .8, 'floor': .6})
d.part('globe_off', [nbox(4, 3.5, 12, 11.5, 2.6, 2.7, planet()[3])])
d.fix(nbox(3.4, 2.9, 12.6, 12.1, 1.8, 1.9, disc(18, lambda r, a, x, y: ('brass', 6 if x + y < 17 else 4) if .9 < r <= 1 and not .05 < a < .2 else None)), nbar(6.5, 11.6, 9.5, 13, 1.4, 3.6, 'brass', 4, sides=('north', 'up', 'west', 'east')))
throat(d, r=3)
louvres(d)

# ------------------------------------------------------------------------------------------------ the ticker
d = machine('future_elc', states=('facing4',), on='')
view(d, 2, 2.5, 14, 10, 1, rim=('graphite', 4, 2))
pic = text(24, 15, """
........................
.g.gg..g.g.gg.....r.rr..
........................
------------------------
....................g...
...................ggg..
-------------g----gg.g--
............ggg..gg.....
.......g...gg.ggg.......
------ggg-gg------------
.....gg.ggg.............
....gg..................
-ggg--------------------
.g......................
........................""", **{'g': ('green', 6), 'r': ('red', 5), '-': ('green', 1)})
d.fix(nbox(2, 2.5, 14, 10, .7, .8, Sheet(24, 15, ('green', 0)).paste(pic, 0, 0)))
f = d.draw()
for i in range(3):
    f.rect(6 + i * 4, 23, 9 + i * 4, 26, ('graphite', 2)).rect(6 + i * 4, 23, 8 + i * 4, 25, ('graphite', 6))
f.rect(20, 23, 27, 26, ('graphite', 1)).rect(20, 26, 27, 27, ('iron', 8))
louvres(d)

# ------------------------------------------------------------------------------------------------ hulls
for id, hull in (('machine_hull_basic', 'basic'), ('machine_hull_advanced', 'advanced')):
    d = machine(id, hull, (), '')
    d.draw('north').a[:] = d.faces['south'].a if 'south' in d.faces else HULLS[hull]['side']().a

# ------------------------------------------------------------------------------------------------ magnetizer: a yoke, two poles, copper round it
d = machine('magnetizer', states=('facing4',), on='')
for s in SIDES:
    d.draw(s).a[:] = HULLS['basic']['front']().a
    view(d, 3, 2.5, 13, 13.5, 3, side=s)
    d.fix(*on_side(s, [nbar(3.8, 3.2, 12.2, 5.8, .8, 3, 'red', 4, sides=('north', 'up', 'down'), gloss=.5), nbar(3.8, 5.8, 6, 10, .8, 3, 'red', 4, sides=('north', 'east', 'west')), nbar(10, 5.8, 12.2, 10, .8, 3, 'red', 4, sides=('north', 'east', 'west')),
                       nbar(3.8, 10, 6, 12.8, .8, 3, 'steel', 6, sides=('north', 'east', 'west', 'down')), nbar(10, 10, 12.2, 12.8, .8, 3, 'steel', 6, sides=('north', 'east', 'west', 'down'))] +
                   [nbar(u - .2, v, u + 2.4, v + .8, .5, 3, 'copper', 5, sides=('north', 'up', 'down')) for u in (3.8, 10) for v in (6.4, 7.6, 8.8)]), side=s)
view(d, 5, 5, 11, 11, 1.5, round_(12), side='up')

# ------------------------------------------------------------------------------------------------ benches
d = machine('industrial_workbench', states=(), on='')
u = d.draw('up')
u.rect(3, 3, 29, 29, ('iron', 2))
for y in range(4, 28):
    for x in range(4, 28):
        u.put(x, y, ('oak', 5 + (1 if (y - 4) % 8 == 0 else 0) - (2 if (y - 4) % 8 == 7 else 0) - (1 if (x * 7 + y * 3) % 11 == 0 else 0)))
for i in (4, 12, 20, 27): u.rect(4, i, 28, i + 1, ('graphite', 3)).rect(i, 4, i + 1, 28, ('graphite', 3))
view(d, 2, 2, 14, 7, 3)
d.fix(nbar(3, 3, 4, 6.5, 1.4, 2.2, 'red', 4, sides=('north', 'west', 'east')), nbar(3.25, 2, 3.75, 3, 1.6, 2, 'steel', 6, sides=('north',)), nbar(5.2, 3, 8.2, 4, 1.4, 2.4, 'steel', 6, sides=('north', 'up', 'west', 'east')), nbar(6.2, 4, 7.2, 6.6, 1.6, 2.2, 'oak', 5, sides=('north',)),
      nbar(9.4, 2.4, 10.2, 6.4, 1.4, 2, 'steel', 5, sides=('north', 'east')), nbar(11.6, 2.4, 12.6, 6.4, 1.4, 2.2, 'brass', 5, sides=('north', 'east', 'west')))
f = d.draw()
for y in (17, 23): drawer(f, 4, y, 28, y + 5)
f = d.draw('south')
drawer(f, 6, 8, 26, 24)

d = machine('batch_crafter', 'advanced', ('lit',), up=.5, down=.9)
for s in ('north', 'south'):
    d.draw(s).a[:] = HULLS['advanced']['front']().a
    view(d, 3, 3, 13, 13, 3, side=s)
    q = [(3.6 + i % 3 * 3.1, 3.6 + i // 3 * 3.1) for i in range(9)]
    nest = Sheet(5, 5, ('graphite', 4)).rect(0, 0, 5, 1, ('graphite', 1)).rect(0, 0, 1, 5, ('graphite', 2)).rect(0, 4, 5, 5, ('steel', 5))
    d.fix(*on_side(s, [nbox(x, y, x + 2.5, y + 2.5, 2.9, 3, nest) for x, y in q]), side=s)
    for i, (x, y) in enumerate(q): cell(d, s, i, x + 1.25, 16 - y - 2.3, 2.45, .48, .5)     # the grid as it is laid out in the window of the workbench
    d.part('press_' + s, on_side(s, [nbar(x + .1, y - .5, x + 2.4, y + .1, 1.7, 2.9, 'steel', 7, sides=('north', 'up', 'down', 'west', 'east')) for x, y in q]), moves=[slide('y', 'press', -.8, .8)], side=s)
u = d.draw('up')
for i in range(9):
    x, y = 8 + i % 3 * 6, 8 + i // 3 * 6
    u.rect(x, y, x + 4, y + 4, ('graphite', 2)).rect(x, y + 4, x + 4, y + 5, ('alloy', 8))

# ------------------------------------------------------------------------------------------------ where a network of another kind takes hold; the builder
for id, hull, m in (('material_interface', 'basic', 'cyan'), ('infinite_material_interface', 'advanced', 'violet')):
    d = machine(id, hull, (), '')
    plug = Sheet(18, 18, (m, 0))
    for x0, y0, x1, y1 in ((2, 7, 7, 11), (6, 3, 8, 15), (11, 7, 16, 11), (10, 3, 12, 15)):      # two halves of a plug
        plug.rect(x0, y0, x1, y1, (m, 4)).rect(x0, y0, x1, y0 + 1, (m, 6)).rect(x0, y1 - 1, x1, y1, (m, 2))
    for s in FACES:
        d.draw(s).a[:] = HULLS[hull]['front']().a
        view(d, 3.5, 3.5, 12.5, 12.5, 1.2, side=s, rim=('graphite', 4, 2))
        d.fix(*on_side(s, [nbox(3.5, 3.5, 12.5, 12.5, .8, .9, plug)]), side=s)

d = machine('blueprint_builder', 'advanced', ('facing4',), '')
view(d, 2.5, 2.5, 13.5, 13.5, 1.2, rim=('graphite', 4, 2))
plan = Sheet(22, 22, ('blue', 1))
for i in range(1, 22, 4): plan.rect(i, 0, i + 1, 22, ('blue', 3)).rect(0, i, 22, i + 1, ('blue', 3))
for x0, y0, x1, y1 in ((3, 9, 19, 10), (3, 18, 19, 19), (3, 9, 4, 19), (18, 9, 19, 19), (3, 8, 11, 9), (10, 3, 12, 4), (6, 6, 8, 7), (8, 4, 10, 6), (14, 6, 16, 7), (12, 4, 14, 6), (16, 7, 19, 9), (3, 7, 6, 9), (9, 13, 13, 19)):
    plan.rect(x0, y0, x1, y1, ('blue', 7))      # a house, drawn
plan.rect(10, 14, 12, 19, ('blue', 1))
d.fix(nbox(2.5, 2.5, 13.5, 13.5, .8, .9, plan))
f = d.draw('up')      # where its drone lands
f.rect(4, 4, 28, 28, ('graphite', 1)).plate(5, 5, 27, 27, 'graphite', 4, .3)
for x0, y0, x1, y1 in ((11, 9, 14, 23), (18, 9, 21, 23), (14, 14, 18, 17)): f.rect(x0, y0, x1, y1, ('steel', 7)).rect(x0, y1 - 1, x1, y1, ('steel', 4))
louvres(d)
