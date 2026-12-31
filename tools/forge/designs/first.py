"""The six machines the whole works is judged by, and the first of the advanced hull (docs/design/industry.md, chapters 4 and 5)."""
from stock import *

# ------------------------------------------------------------------------------------------------ macerator: a hammer mill
# The shaft lies from side to side behind the slot, the feed falls on it from the roof, the flour through the sieve into the drawer.
# The motor lies behind and below it; its belt runs in the left wall.
m = Device('producer/block_powder_elc').body(1.6, 3.2)
f = m.draw()
drawer(f, 8, 17, 24, 27)
m.window('north', 4, 2.5, 12, 6, 4.5, dark(16, 7))


def hammers(k, n=15):
    """One of the eight sides of the rotor: four of them carry a row of flint."""
    s = Sheet(n, 4)
    for x in range(n):
        head = k % 2 == 0 and (x + k) % 4 < 3
        gap = k % 2 == 0 and not head
        for y in range(4):
            s.put(x, y, ('steel', (7, 5, 4, 2)[y]) if head else ('graphite', 0 if gap else (5, 4, 3, 2)[y]))
    return s


sides = [hammers(k + 1) for k in range(8)]
blur = Sheet(15, 4)
for x in range(15):
    for y in range(4):
        blur.put(x, y, ('steel', (4, 3, 2, 1)[y]) if x % 4 != 3 else ('graphite', 3))
C = (11.75, 3.5)
m.turn('rotor', drum(4.25, 11.75, C, 2.3, sides, 'x'), (8, *C), 'x', 1.1, same=4, blur=drum(4.25, 11.75, C, 2.3, blur, 'x'))
u = m.draw('up')
m.window('up', 4, 4, 12, 12, 3, dark(16, 16), round_(16))
for a, b in (((7.25, 14.6, 4), (8.75, 15.5, 12)), ((4, 14.6, 7.25), (12, 15.5, 8.75))):
    m.fix(bar(a, b, 'iron', 4, sides=('up', 'north', 'south', 'west', 'east')), side='up')
w = m.draw('west')     # the belt guard: the rotor's pulley in front, the motor's behind and below, one cover over both
w.a[:] = front(rivets=((27, 3), (3, 27)), b=6, tilt=.4).a
guard_ = lambda g: lambda x, y: 3 - g <= x < 25 + g and 5 - g <= y < 27 + g and abs((x - 13.5) - (y - 15.5)) < 13.2 + g and abs((x - 13.5) + (y - 15.5)) < 19.2 + g
shape(w, guard_(1), 'iron', 3, .3, gloss=0)
shape(w, guard_(0), 'iron', 6, .3)
for x, y in ((6, 8), (20, 22)):
    w.rivet(x, y, 'iron', 4)
slits(m.draw('south'), 9, 23, (18, 21, 24))

# ------------------------------------------------------------------------------------------------ compressor: a four-column press
c = Device('producer/block_compressor_elc').body(.8, 1.4)
f = c.draw()
c.window('north', 3, 2.5, 13, 12, 6, dark(20, 19))
c.fix(*[bar((x, 4, z), (x + 1, 13.5, z + 1), 'steel', b, sides=('north', 'west', 'east')) for z, b in ((1.1, 6), (4.7, 3)) for x in (3.5, 11.5)])
c.fix(bar((3, 4, .6), (13, 5.4, 6), 'iron', 4, sides=('north', 'up')), bar((5.5, 5.4, 1.4), (10.5, 6, 5), 'steel', 5, sides=('north', 'up', 'west', 'east')))
c.part('ram', [bar((3.2, 9.4, .7), (12.8, 11.2, 5.8), 'iron', 5, sides=('north', 'down'), gloss=.8),
               bar((5.8, 8.8, 1.5), (10.2, 9.4, 4.9), 'steel', 4, sides=('north', 'down', 'west', 'east')),
               bar((6.5, 11.2, 2.4), (9.5, 15.2, 5.4), 'steel', 7, sides=('north', 'west', 'east'), tilt=.1)], pivot=(8, 11, 3),
       moves=[{'do': 'slide', 'axis': 'y', 'curve': 'press', 'amount': -2.0, 'rate': .5}])
c.part('work', [bar((6.5, 6, 1.9), (9.5, 6.8, 4.6), 'copper', 5, sides=('north', 'up', 'west', 'east'))], show='run', still=False)
u = c.draw('up')       # the crown of the main cylinder stands over the ram, the pump breathes behind it
u.a[:] = front(rivets=((4, 26), (26, 26)), b=6, tilt=.3).a
ring(u, 16, 8, 0, 6.6, 'iron', 2)
ring(u, 16, 8, 0, 5.8, 'iron', 6)
ring(u, 16, 8, 0, 3.2, 'iron', 2)
ring(u, 16, 8, 0, 2.5, 'steel', 7)
for k in range(6):
    u.put(int(16 + 4.4 * math.cos(k * math.pi / 3)), int(8 + 4.4 * math.sin(k * math.pi / 3)), ('iron', 2))
slits(u, 8, 24, (18, 21, 24))
slits(c.draw('south'), 9, 23, (18, 21, 24))

# ------------------------------------------------------------------------------------------------ electric furnace: a lined muffle, two banks of wire
e = Device('producer/block_furnace_elc').body(1, 1, 5, 14)
f = e.draw()
e.window('north', 3.5, 2.5, 12.5, 9, 5, bricks(18, 13), arch(18, 13, 8.6), ('graphite', 3, 2))


e.part('lining', [nbox(3.5, 2.5, 12.5, 9, 4.9, 4.98, Sheet(18, 13, W).paste(Sheet(18, 13, W), 0, 0))], show='hot', still=False, light={'by': 'heat', 'ramp': LINING, 'glow': .75})
q = e.parts[-1].boxes[0].tex['north']
for y in range(13):
    for x in range(18):
        row = y // 3
        q.put(x, y, 'b0b0b0' if y % 3 == 2 or (x + row % 2 * 3) % 6 == 5 else 'e4e4e4' if min(x, 17 - x, y) < 2 else 'ffffff')
e.part('coils', [nbox(4, v, 12, v + 1.5, 4.4, 4.5, wire(16)) for v in (3.4, 5.4)], light={'by': 'heat', 'ramp': COIL})
e.fix(bar((3.5, 7, .3), (12.5, 7.7, 5), 'brick', 5, sides=('north', 'up')))
e.part('work', [bar((6.6, 7.7, 1.6), (9.4, 9.4, 3.8), 'steel', 7, sides=('north', 'up', 'west', 'east'))], show='run', still=False, light={'by': 'heat', 'ramp': ['b0b4b8', 'c0653c', 'ea6a24', 'ffa640'], 'glow': .7})
f = e.draw()            # the lower bank warms the hearth from below; one sees it through the punched guard
f.rect(5, 21, 27, 28, ('iron', 2)).rect(5, 27, 27, 28, ('iron', 8))
e.window('north', 3, 11, 13, 13.5, 1.2, dark(20, 5), rim=None)
e.part('bank', [nbox(3, 11, 13, 13.5, 1, 1.1, Sheet(20, 5, W))], show='hot', still=False, light={'by': 'heat', 'ramp': ['2a0d08', '7c1c0a', 'd2430d', 'f58a2c']})
g = Sheet(20, 5)
for y in range(5):
    for x in range(20):
        if (x // 2 + y // 2) % 2 == 1 or y == 4:
            g.put(x, y, ('iron', 6 if y % 2 == 0 else 4))
e.fix(nbox(3, 11, 13, 13.5, .15, .2, g))
slits(e.draw('south'), 9, 23, (18, 21, 24))

# ------------------------------------------------------------------------------------------------ generator: a hand fired boiler and one upright cylinder
g = Device('generator/block_thermal_generator').body(1.5, 3, 5, 12)
f = g.draw()
g.window('north', 4, 1.5, 12, 6, 3, dark(16, 9), arch(16, 9, 7.6), ('graphite', 3, 1))


def wheel(r, a, x, y):
    if r > 1: return None
    if r > .8: return ('steel', 7 if x + y < 11 else 5)
    if r < .3: return ('steel', 7 if r < .2 else 3)
    hole = math.hypot((x - 5.5) / 6 - .53 * math.cos((int(a * 4) + .5) * math.tau / 4), (y - 5.5) / 6 - .53 * math.sin((int(a * 4) + .5) * math.tau / 4)) < .24
    return ('graphite', 0) if hole else ('iron', 4 if x + y < 11 else 3)


wd = disc(12, wheel)
g.turn('wheel', [nbox(5, 1.3, 11, 7.3, 1.4, 1.5, wd)], (8, 11.7, 1.45), 'z', 1.0, same=4)
f = g.draw()
f.rect(3, 29, 29, 32, ('graphite', 2)).rect(3, 29, 29, 30, ('graphite', 5)).rect(3, 31, 29, 32, ('graphite', 0))
g.window('north', 2.5, 8, 13.5, 14.5, 5, bricks(22, 13, 1), arch(22, 13, 10.5), ('graphite', 3, 2))
g.fix(nbar(2.5, 13.7, 13.5, 14.5, .3, 5, 'graphite', 3, sides=('north', 'up'), up=Sheet(22, 9).paste(Sheet(22, 9, ('graphite', 0)), 0, 0)))
grate = g.extra[-1][0].tex['up']
for x in range(22):
    for y in range(9):
        grate.put(x, y, ('graphite', 4 if x % 3 else 0))
coal = Sheet(20, 3)
rng = np.random.default_rng(5)
for x in range(20):
    t = int(rng.integers(0, 2))
    for y in range(3):
        if y >= t:
            coal.put(x, y, 'ffffff' if (x * 3 + y) % 4 else '9a9a9a')
ember = {'by': 'heat', 'ramp': ['1d2023', '4a1408', 'b03a10', 'f58a2c', 'ffcf70']}
g.part('coal', [nbox(3, 12.3, 13, 13.8, z, z + .1, coal) for z in (1.6, 3.2)], light=ember)
g.part('fire', [nbox(2.5, 8, 13.5, 14, 4.5, 4.6, fire_back.cut(22, 12)), nbox(3, 8.5, 13, 14, 2.4, 2.5, fire.cut(20, 11, 6))], show='run', light={'glow': 1})
g.fix(*[nbar(u, 8, u + .8, 14, .35, 1, 'graphite', 4, sides=('north', 'west', 'east')) for u in (5, 7.6, 10.2)])
u = g.draw('up')
u.a[:] = front(rivets=((4, 4), (26, 4)), b=6, tilt=.3).a
g.window('up', 5, 8, 11, 14, 4, dark(12, 12), round_(12), ('graphite', 4, 2))
g.puff('soot', (6.5, 16.2, 9.5), (9.5, 16.2, 12.5), rate=4)
slits(g.draw('south'), 9, 23, (6, 9, 12))
drawer(g.draw('south'), 9, 20, 23, 27)     # the ash pan is drawn from behind


# ------------------------------------------------------------------------------------------------ MFSU: six lapotron crystals round one core
def bank(top, edges):
    """The shared casing of a bank: one skin, an edge only where it ends."""
    s = Sheet(32, 32).plate(0, 0, 32, 32, 'alloy', 6, .25, edge=0, gloss=.8)
    up, right, low, left = (bool(edges & b) for b in (1, 2, 4, 8))
    if up: s.rect(0, 0, 32, 1, ('alloy', 8)).rect(0, 1, 32, 2, ('alloy', 5))
    if left: s.rect(0, 0, 1, 32, ('alloy', 7)).rect(1, 1 if up else 0, 2, 32, ('alloy', 5))
    if low: s.rect(0, 31, 32, 32, ('alloy', 3)).rect(1 if left else 0, 30, 32, 31, ('alloy', 5))
    if right: s.rect(31, 0, 32, 32, ('alloy', 4)).rect(30, 1 if up else 0, 31, 31 if low else 32, ('alloy', 5))
    return s


JOINTS['mfsu'] = bank
s = Device('wiring/block_mfsu', on='', states=('facing6',)).body(.6, .9)
s.joint = 'mfsu'
crystal = Sheet(6, 6, ('red', 3))
crystal.rect(0, 0, 6, 1, ('red', 4)).rect(0, 5, 6, 6, ('red', 1)).rect(1, 1, 3, 2, ('red', 5)).rect(4, 2, 6, 4, ('red', 2))
bright = Sheet(6, 6, 'e8382f').rect(0, 0, 6, 1, 'ff9a86').rect(0, 5, 6, 6, 'b01f20').rect(1, 1, 3, 2, 'ffd9cc').rect(3, 1, 5, 2, 'ff6a58')
ROWS = (2, 6.5, 11)
level = {y: [] for y in ROWS}
for side in SIDES:
    f = s.draw(side)
    f.a[:] = bank(False, 15).a
    for x in (1.5, 11.5):
        for y in ROWS:
            X, Y = int(x * 2), int(y * 2)
            f.rect(X - 1, Y - 1, X + 7, Y + 7, ('alloy', 3)).rect(X - 1, Y + 6, X + 7, Y + 7, ('alloy', 8)).rect(X + 6, Y - 1, X + 7, Y + 7, ('alloy', 7))
            f.rect(X, Y, X + 6, Y + 6, ('red', 0))
    for x in (1, 11):
        s.inset(side, x, ROWS[0] - .5, x + 4, ROWS[-1] + 3.5)
    for x in (1.5, 11.5):
        for y in ROWS:
            s.recess(side, x, y, x + 3, y + 3, .9)
            s.fix(*on_side(side, [nbox(x, y, x + 3, y + 3, .6, .7, crystal)]), side=side)
            level[y] += on_side(side, [nbox(x, y, x + 3, y + 3, .5, .55, bright)])
for i, y in enumerate(reversed(ROWS)):     # they fill from below
    s.part(f'level_{i}', level[y], light={'by': 'level', 'glow': 1, 'from': i / 3, 'to': (i + 1) / 3, 'ramp': ['4a0c10', '8c1a1c', 'ffffff']}, show='level', side='none')


def contact(f, r, out=False):
    """The outlet stands in a black insulator; the inlets are plain sockets."""
    if out:
        ring(f, 16, 16, 0, r, 'graphite', 3)
        ring(f, 16, 16, 0, r - 1.2, 'graphite', 1)
    else:
        ring(f, 16, 16, 0, r, 'alloy', 4)
        ring(f, 16, 16, 0, r - 1, 'graphite', 2)
    return f


f = contact(s.draw('north'), 5.2, True)
s.inset('north', 5, 5, 11, 11)
knob = Sheet(6, 6)
ring(knob, 3, 3, 0, 3.4, 'brass', 5)
s.fix(nbox(6.5, 6.5, 9.5, 9.5, -.5, 0, {'north': knob}), nbar(7, 6.5, 9, 9.5, -.5, 0, 'brass', 5, sides=('up', 'down', 'west', 'east')), nbar(6.5, 7, 9.5, 9, -.5, 0, 'brass', 5, sides=('up', 'down', 'west', 'east')))
for side in ('south', 'west', 'east'):
    contact(s.draw(side), 3.6)
    s.inset(side, 6, 6, 10, 10)
for side in ('up', 'down'):
    f = s.draw(side)
    f.a[:] = bank(True, 0).a
    f.rect(6, 6, 26, 26, ('red', 1)).rect(7, 7, 25, 25, ('red', 4)).rect(6, 6, 26, 7, ('red', 6)).plate(9, 9, 23, 23, 'alloy', 6, .3)
    contact(f, 3.6)
    s.inset(side, 3, 3, 13, 13)

# ------------------------------------------------------------------------------------------------ advanced macerator: a ring mill with its sifter
a = Device('producer/block_powder_advanced_elc', 'advanced').body(1.8, 3.4)
f = a.draw()
back = dark(18, 18)
ring(back, 9, 9, 6.2, 8.4, 'steel', 4)
ring(back, 9, 9, 7.4, 8.4, 'steel', 2)
a.window('north', 3.5, 2, 12.5, 11, 3.6, back, round_(18), ('alloy', 4, 2))


def roller(r, an, x, y):
    if r > 1: return None
    return ('graphite', 1) if r < .3 else ('steel', 7 if x + y < 6 else 5) if r > .62 else ('steel', 3)


rl = disc(6, roller)
Q = (8, 9.5)
boxes = []
for k in range(3):
    an = k * math.tau / 3 + .52
    cx, cy = 8 - 2.35 * math.cos(an), 9.5 - 2.35 * math.sin(an)
    boxes.append(Box((cx - 1.5, cy - 1.5, 1.8), (cx + 1.5, cy + 1.5, 2.2), {'north': rl}))
hub = disc(5, lambda r, an, x, y: None if r > 1 else ('graphite', 5) if r > .5 else ('brass', 5))
boxes.append(Box((6.75, 8.25, 1.7), (9.25, 10.75, 1.75), {'north': hub}))
a.turn('rollers', boxes, (*Q, 2), 'z', .8, same=3)
f = a.draw()
f.rect(9, 25, 23, 29, ('alloy', 2)).rect(9, 28, 23, 29, ('alloy', 8)).rect(10, 26, 22, 28, ('graphite', 2))
u = a.draw('up')
a.window('up', 4, 4, 12, 12, 3, dark(16, 16), round_(16), ('alloy', 4, 2))


def vanes(r, an, x, y):
    if r > 1: return None
    return ('steel', 6) if r < .3 else ('steel', 5) if (an * 8 + r * .3) % 1 < .45 else ('graphite', 2) if r > .85 else None


vd = disc(15, vanes)
a.turn('sifter', on_side('up', [nbox(4.25, 4.25, 11.75, 11.75, 1, 1.1, vd)]), (8, 15, 8), 'y', 1.6, same=8, blur=on_side('up', [nbox(4.25, 4.25, 11.75, 11.75, 1, 1.1, smear(vd))]), side='up', flat=True)
