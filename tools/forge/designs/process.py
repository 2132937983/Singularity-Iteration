"""Processing. Each machine has one window, and in it the thing that does the work (docs/design/industry.md, chapter 6)."""
from stock import *


def teeth(s, k, step=5):
    """The knives of a shredder shaft."""
    for x in range(s.w):
        on = (x // step * 2 + k) % 4
        if x % step == step - 1:
            s.rect(x, 0, x + 1, s.h, ('graphite', 0))
        else:
            s.rect(x, 0, x + 1, s.h, ('steel', 7 if on == 0 else 3 if on == 1 else 2)).put(x, s.h - 1, ('steel', 4 if on == 0 else 1))


# ------------------------------------------------------------------------------------------------ extractor: a screw press
d = machine('extractor_elc', up=1.2, down=2)
view(d, 5, 2, 11, 9.5, 4, arch(12, 15, 5))


def worm(s, k):
    for y in range(s.h):
        q = (y / s.h * 3 + k / 8) % 1
        s.rect(0, y, s.w, y + 1, ('steel', 7 if q < .3 else 5 if q < .42 else 2 if q < .55 else 1))


d.turn('worm', roller(6.6, 14, (8, 2.3), 1.9, axis='y', paint=worm), (8, 10, 2.3), 'y', .7)
d.fix(nbar(5, 8.6, 11, 9.5, .4, 3.8, 'iron', 4, sides=('north', 'up')))
view(d, 3.5, 11, 12.5, 13.5, 3)
d.fix(nbar(7, 9.6, 9, 11.8, 1.4, 3, 'iron', 4, sides=('north', 'down')))
d.fix(nbar(3.5, 12.6, 12.5, 13.5, 1.6, 3, 'iron', 3, sides=('north',)))
d.part('juice', [nbox(3.5, 12.1, 12.5, 13.5, 1.0, 1.1, {'north': Sheet(18, 3, ('plain', 5)).rect(0, 0, 18, 1, ('plain', 8))})], show='run', goods=real('4fb286', 'product'))
d.part('drop', [nbox(7.75, 11.6, 8.25, 12.4, 1.8, 2.2, {'north': solid(('plain', 7))})], show='run', still=False, moves=[slide('y', 'saw', -1.0, 1.2)], goods=real('4fb286', 'product'))
pills(d, 'west', real('4fb286', 'product')); pills(d, 'east', real('4fb286', 'product'))
louvres(d)

# ------------------------------------------------------------------------------------------------ recycler: two shafts full of knives
d = machine('recycler_elc', up=1, down=2.2)
view(d, 2.5, 2.5, 13.5, 8.5, 5)
for name, v, z, way in (('upper', 4.0, 3.2, 1), ('lower', 7.0, 2.4, -1)):
    d.turn(name, roller(2.6, 13.4, (16 - v, z), 1.75, paint=lambda s, k, w=way: teeth(s, k * w)), (8, 16 - v, z), 'x', .5 * way, same=2)
heat_guard(d, 'north', 3, 11, 13, 13.5, ramp_=None)
d.part('shreds', [nbox(3, 11.4, 13, 13.5, .9, 1, ore.cut(20, 4))], show='run', still=False, goods=real('8f6a37', 'piece'))
throat(d)
d.part('feed', on_side('up', [nbox(4, 4, 12, 12, 1.6, 1.7, ore.cut(16, 16))]), show='run', still=False, side='up', goods=real('8f6a37', 'piece'))
louvres(d)

# ------------------------------------------------------------------------------------------------ canning machine: tins go round below a nozzle
d = machine('canner_elc', states=('facing4', 'lit'), up=.8, down=1.2)
view(d, 2.5, 2.5, 13.5, 11.5, 9)
tin = Sheet(5, 6).plate(0, 0, 5, 6, 'steel', 6)
label = Sheet(5, 2, ('plain', 7)).rect(0, 0, 1, 2, ('plain', 8)).rect(4, 0, 5, 2, ('plain', 5))
lid_ = Sheet(5, 5, ('steel', 4)).rect(1, 1, 4, 4, ('steel', 7))
d.part('tins', [nbox(8 + x - 1.25, 7.5, 8 + x + 1.25, 10.5, z - 1.25, z + 1.25, {**{s: tin for s in SIDES}, 'up': lid_}) for x, z in ((0, 1.7), (2.9, 4.6), (0, 7.5), (-2.9, 4.6))],
       pivot=(8, 7, 4.6), moves=[{'do': 'spin', 'axis': 'y', 'curve': 'index', 'amount': .25, 'rate': .6}])
d.part('labels', [nbox(8 + x - 1.27, 8.5, 8 + x + 1.27, 9.5, z - 1.27, z + 1.27, {s: label for s in SIDES}) for x, z in ((0, 1.7), (2.9, 4.6), (0, 7.5), (-2.9, 4.6))],
       pivot=(8, 7, 4.6), moves=[{'do': 'spin', 'axis': 'y', 'curve': 'index', 'amount': .25, 'rate': .6}], goods=real('c42c2c', 'piece'))
d.fix(nbar(2.5, 10.5, 13.5, 11.5, .3, 8.9, 'graphite', 4, sides=('north', 'up')), nbar(6.4, 2.5, 9.6, 4, .5, 2.9, 'iron', 5, sides=('north', 'down', 'west', 'east')))
d.part('nozzle', [nbar(7.25, 3, 8.75, 5.2, .9, 2.5, 'brass', 5, sides=('north', 'west', 'east')), nbar(7.5, 5.2, 8.5, 6, 1.2, 2.2, 'brass', 3, sides=('north', 'down', 'west', 'east'))], moves=[slide('y', 'dip', -1.4, .6)])
pills(d, 'west', 'water', (7,)); pills(d, 'east', 'steel', (7,), b=5)

# ------------------------------------------------------------------------------------------------ metal former: a sheet between two rolls
d = former = machine('metal_former', states=('facing4', 'lit'), up=1, down=1.8)
view(d, 2.5, 2.5, 13.5, 11.5, 5)


def polished(s, k):
    s.rect(0, 0, 1, s.h, ('graphite', 3)).rect(s.w - 1, 0, s.w, s.h, ('graphite', 3)).rect(1, 0, 2, s.h, ('steel', 2)).rect(s.w - 2, 0, s.w - 1, s.h, ('steel', 2))


def mill(d, rows, z, rate, m='steel', x0=2.7, x1=13.3):
    for i, (v, r, way) in enumerate(rows):
        d.turn(f'roll_{i}', roller(x0, x1, (16 - v, z), r, m, paint=polished), (8, 16 - v, z), 'x', rate * way, same=2)


mill(d, ((4.7, 2.0, -1), (9.3, 2.0, 1)), 2.9, .6)
d.part('sheet', [nbar(4, 6.7, 12, 7.3, .2, 5, 'plain', 6, sides=('north', 'up', 'down'))], show='run', still=False, goods=real('d58a5a', 'work'))
louvres(d)


def shear(d, v1, rate, m):
    """Cutting: a slanted blade comes down between two posts onto the sheet on the table. v1: the foot of the window."""
    d.fix(nbar(2.5, v1 - 1.7, 13.5, v1, .3, 4.8, 'steel', 3, sides=('north', 'up')),
          *[nbar(u, 2.5, u + 1.2, v1 - 1.7, 2.6, 3.8, 'steel', 6, gloss=.6, sides=('north', 'west', 'east')) for u in (2.8, 12)])
    d.part('sheet', [nbar(4.2, v1 - 2.3, 11.8, v1 - 1.7, .4, 4.6, 'plain', 6, sides=('north', 'up'))], show='run', still=False, goods=real('d58a5a', 'work'))
    blade = Sheet(16, 5)
    for x in range(16):
        edge = 4 - x // 5
        for y in range(edge + 1): blade.put(x, y, ('steel', 8 if y == edge else 7 if y == edge - 1 else 5))
    d.part('blade', [nbar(2.7, 3.2, 13.3, 4.8, 1.6, 4.2, m, 5, sides=('north', 'up', 'down')), nbox(4, 4.8, 12, 7.3, 2.0, 2.1, blade), nbar(7, 1, 9, 3.2, 2.4, 3.6, 'steel', 7, sides=('north', 'west', 'east'))],
           moves=[slide('y', 'press', -(v1 - 2 - 7.1), rate)])


def extruder(d, v0, v1, rate, m):
    """Extruding: a ram pushes the hot billet through a die, a wire comes out."""
    c = (v0 + v1) / 2
    d.fix(*[nbar(2.5, v, 8.6, v + 1.1, .8, 4.6, 'steel', k, sides=('north', 'up', 'down')) for v, k in ((c - 3, 3), (c + 1.9, 2))],
          nbar(8.6, c - 3.8, 10.2, c + 3.8, .5, 4.8, m, 5, sides=('north', 'up', 'west', 'east')), nbox(9, c - 1, 9.8, c + 1, .44, .46, solid(('graphite', 2))))
    d.part('billet', [nbar(4.4, c - 1.9, 7.6, c + 1.9, 1.5, 4, 'plain', 6, sides=('north', 'up', 'east'))], show='run', still=False, goods=real('ffb648', 'work', 'hot'), moves=[slide('x', 'press', -2.6, rate)])     # goes into the die in front of the ram
    d.part('wire', [nbar(10.2, c - .7, 14.5, c + .7, 1.6, 3, 'plain', 6, sides=('north', 'up', 'down'))], show='run', still=False, goods=real('ffb648', 'work', 'hot'))
    d.part('ram', [nbar(.05, c - 1, 3.4, c + 1, 1.6, 3.4, 'steel', 7, gloss=.6, sides=('north', 'up', 'down')), nbar(3.4, c - 1.85, 4.4, c + 1.85, 1.3, 4, 'steel', 6, sides=('north', 'up', 'down', 'east'))], moves=[slide('x', 'press', -2.6, rate)])


for mode, tool in (('cutting', lambda d: shear(d, 11.5, .6, 'iron')), ('extruding', lambda d: extruder(d, 2.5, 11.5, .5, 'iron'))):
    d = machine('metal_former_' + mode, up=1, down=1.8)
    view(d, 2.5, 2.5, 13.5, 11.5, 5)
    tool(d)
    louvres(d)
former.mode('mode', 'rolling', former, 'cutting', Device.all['producer/block_metal_former_cutting'], 'extruding', Device.all['producer/block_metal_former_extruding'])

# ------------------------------------------------------------------------------------------------ ore washing plant: a drum half in water
d = machine('washer_elc', up=1.4, down=2.6)
view(d, 2.5, 2.5, 13.5, 12, 4.5, oct_(22, 19, 5))
sieve = disc(17, lambda r, a, x, y: None if r > 1 else ('steel', 6 if x + y < 16 else 4) if r > .84 else ('graphite', 1) if x % 3 == 1 and y % 3 == 1 and r > .3 else ('steel', 5) if abs((a * 3) % 1 - .5) < .08 else ('steel', 3) if r > .24 else ('brass', 5))
d.turn('drum', [nbox(3.75, 3, 12.25, 11.5, 3.6, 3.7, sieve)], (8, 8.75, 3.6), 'z', .5, same=3)
wave = Sheet(28, 10)
for x in range(28):
    t = (1, 0, 0, 1, 2, 2)[x % 6]
    for y in range(t, 10):
        wave.put(x, y, ('water', 7 if y == t else 6 if y == t + 1 else 5 if (x + y * 3) % 9 else 4))
d.part('water', [nbox(1, 7.2, 15, 12.2, 2.0, 2.1, wave)], show='run', moves=[slide('x', 'wave', 1, .55), slide('y', 'sine', .6, 1.1)])
d.part('ore', [], show='run', still=False, moves=[slide('y', 'sine', .7, .8), slide('x', 'wave', 1.2, .4)], goods=lies(8, 7.6, 2.9, (1.15, 1, .35)))
pills(d, 'west', 'water'); pills(d, 'east', 'water')

# ------------------------------------------------------------------------------------------------ thermal centrifuge: six tubes behind armoured glass
d = machine('centrifuge_elc', 'advanced', up=3.5, down=6, warm=8, cool=16)
view(d, 2.5, 2.5, 13.5, 13.5, 4, port(22))


def tubes(r, a, x, y):
    k = (a * 6) % 1
    if r > .97: return None
    if r < .16: return ('steel', 7)
    if r < .3: return ('brass', 5 if x + y < 20 else 3)
    if abs(k - .5) < (.2 if r > .56 else .1):
        return ('copper', 6 if r > .84 else 5 if r > .7 else 3) if r > .56 else ('steel', 6)
    return ('graphite', 3) if r < .48 else None


tb = disc(20, tubes)
d.turn('rotor', [nbox(3, 3, 13, 13, 1.8, 1.9, tb)], (8, 8, 1.8), 'z', 2.6, same=6, blur=[nbox(3, 3, 13, 13, 1.8, 1.9, smear(tb))], flat=True)
d.part('load', [nbox(3, 3, 13, 13, 1.75, 1.78, disc(20, lambda r, a, x, y: ('plain', 7 if x + y < 19 else 5) if .74 < r <= .96 else None))], show='fast', still=False, goods=real('d58a5a', 'work'))
d.part('heat', [nbox(2.5, 2.5, 13.5, 13.5, 3.8, 3.9, disc(22, lambda r, a, x, y: 'ffffff' if r < .4 else 'c0c0c0' if r < .8 else '808080'))], show='hot', light={'by': 'heat', 'ramp': GRATE})
heat_guard(d, 'west', 5, 5, 11, 11); heat_guard(d, 'east', 5, 5, 11, 11)
throat(d, hot=True, r=3)

# ------------------------------------------------------------------------------------------------ fermenter: a kettle with a stirrer
d = machine('fermenter_elc', up=2, down=3)
view(d, 4, 2, 12, 12.5, 4.5, arch(16, 21, 7.6))
d.part('mash', [nbox(4, 5.5, 12, 12.5, 3.0, 3.1, pool('clear', 16, 14))], goods=real('3aa676'))
d.turn('paddle', [nbar(7.6, 2, 8.4, 12, 1.8, 2.4, 'steel', 6, sides=('north', 'west', 'east')), nbar(5.2, 7.4, 10.8, 8.6, 1.9, 2.3, 'steel', 5), nbar(5.2, 10, 10.8, 11.2, 1.9, 2.3, 'steel', 5)], (8, 8, 2.1), 'y', .35, same=2)
heat_guard(d, 'west', 5, 5, 11, 11); heat_guard(d, 'east', 5, 5, 11, 11)
view(d, 5, 5, 11, 11, 2, port(12), side='up')

# ------------------------------------------------------------------------------------------------ electrolyzer: two cells, two poles
d = machine('electrolyzer_elc', states=('facing4', 'charging', 'discharging'), up=.5, down=.8)
for u, m in ((3, 'copper'), (9.5, 'steel')):
    view(d, u, 2.5, u + 3.5, 13, 3.5, arch(7, 21, 3.4))
    d.fix(nbox(u, 5.5, u + 3.5, 13, 2.2, 2.3, pool('water', 7, 15)), nbar(u + 1.25, 2.5, u + 2.25, 11.5, 1.4, 2, m, 5, sides=('north', 'west', 'east')))
d.part('gas', [nbox(u + .5, 5, u + 3, 11.5, 1.9, 1.95, text(5, 13, 'w...w\n.....\n.w...\n...w.\nw....\n....w\n..w..\nw...w\n.....\n.w.w.\n....w\nw....\n..w..', w=('water', 8))) for u in (3, 9.5)], show='run', still=False,
       moves=[slide('y', 'saw', 1.4, 1.1)], light={'by': 'run', 'glow': .5})
pills(d, 'west', 'water', (7,)); pills(d, 'east', 'water', (7,))

# ------------------------------------------------------------------------------------------------ pump: an impeller behind the suction grille
d = machine('pump_elc', up=.8, down=2)
view(d, 3, 3, 13, 13, 4.5, port(20))
d.part('water', [nbox(3, 3, 13, 13, 3.6, 3.7, pool('clear', 20, 16))], show='run', goods=real('4a92e6'))
imp = disc(18, lambda r, a, x, y: None if r > 1 else ('brass', 6 if x + y < 17 else 4) if r < .26 else ('brass', 5) if (a * 5 + r * .7) % 1 < .3 else ('brass', 3) if (a * 5 + r * .7) % 1 < .42 else None)
d.turn('impeller', [nbox(3.5, 3.5, 12.5, 12.5, 2.4, 2.5, imp)], (8, 8, 2.4), 'z', 1.4, same=5, blur=[nbox(6.75, 6.75, 9.25, 9.25, 2.4, 2.5, disc(5, lambda r, a, x, y: None if r > 1 else ('brass', 6 if x + y < 4 else 5)))], flat=True)
d.part('swirl', [nbox(3.5, 3.5, 12.5, 12.5, 2.6, 2.7, disc(18, lambda r, a, x, y: None if r > 1 else ('clear', 8 if (a * 5 + r * .7) % 1 < .3 else 5 if (a * 5 + r * .7) % 1 < .55 else 2)))], pivot=(8, 8, 2.6), show='fast', still=False,
       moves=[{'do': 'spin', 'axis': 'z', 'rate': .175}], goods=real('4a92e6'))
d.fix(*[nbar(3, v, 13, v + .8, .3, .8, 'graphite', 4, sides=('north', 'up')) for v in (5.1, 7.6, 10.1)], *[nbar(u, 3, u + .8, 13, .25, .3, 'graphite', 4, sides=('north',)) for u in (5.1, 7.6, 10.1)])
pills(d, 'west', real('4a92e6')); pills(d, 'east', real('4a92e6'))
view(d, 4.5, 4.5, 11.5, 11.5, 3, port(14), side='up')
louvres(d)

# ------------------------------------------------------------------------------------------------ condenser: a fan above cold fins
d = machine('condenser', up=1, down=2.4)
view(d, 4, 1.5, 12, 9.5, 3, port(16))
blades = disc(15, lambda r, a, x, y: None if r > 1 else ('steel', 6) if r < .24 else ('steel', 5) if (a * 5 + r * .5) % 1 < .42 else ('steel', 3) if (a * 5 + r * .5) % 1 < .56 else None)
d.turn('fan', [nbox(4.25, 1.75, 11.75, 9.25, 1.5, 1.6, blades)], (8, 10.5, 1.5), 'z', 2, same=5, blur=[nbox(4.25, 1.75, 11.75, 9.25, 1.5, 1.6, smear(blades))], flat=True)
view(d, 2.5, 11, 13.5, 14, 2.5)
d.fix(*[nbar(u, 11, u + .5, 14, .2, 2.4, 'copper', 5, sides=('north', 'west', 'east')) for u in np.arange(3, 13.4, 1.25)])
d.puff('drip', (4, 2.4, -.2), (12, 2.4, -.2), way=(0, -1, 0), rate=2)
pills(d, 'west', 'water', (7,)); pills(d, 'east', 'water', (7,))
slits(d.draw('up'), 9, 23, (11, 14, 17, 20))


# ------------------------------------------------------------------------------------------------ block cutting machine: half a blade above the table
def saw(r, a, x, y):
    k = (a * 16) % 1
    if r > (1 if k < .5 else .88): return None
    if r < .14: return ('graphite', 1)
    if r < .3: return ('brass', 5 if x + y < 17 else 3)
    if r > .8: return ('steel', 8 if k < .5 else 4)
    return ('steel', 5 if (a * 4) % 1 < .5 else 6)


d = machine('block_cutter', 'advanced', up=.7, down=2.2)
view(d, 2.5, 2.5, 13.5, 12, 5)
blade = disc(18, saw)
d.turn('blade', [nbox(3.5, 3.4, 12.5, 12.4, 2.4, 2.5, blade)], (8, 8.1, 2.4), 'z', 2.2, same=4, blur=[nbox(3.5, 3.4, 12.5, 12.4, 2.4, 2.5, smear(blade))], flat=True)
d.fix(nbar(2.5, 9, 13.5, 12, .4, 2.1, 'iron', 4, sides=('north', 'up')), nbar(2.5, 9, 13.5, 12, 2.9, 5, 'iron', 4, sides=('up',)))
d.part('work', [], show='run', still=False, moves=[slide('x', 'cut', 1.4, .4)], goods=lies(8, 7, 1.3, (1.3, .6, .4)))
d.puff('spark', (6, 7.6, 0), (10, 8, 0), way=(0, 0, -1), rate=2, by='speed', beat=.4, at=.35)
louvres(d, y=4)

# ------------------------------------------------------------------------------------------------ lathe: chuck, work, tool
d = machine('lathe', up=.9, down=1.8)
view(d, 1.5, 3, 14.5, 11.5, 5)
d.fix(nbar(1.5, 3, 4.5, 11.5, .8, 5, 'iron', 4, sides=('north', 'west', 'east')), nbar(1.5, 10.4, 14.5, 11.5, .4, 4.9, 'graphite', 4, sides=('north', 'up')))


def jaws(s, k):
    if k % 2 == 0: s.rect(0, 0, s.w, s.h, ('steel', 7)).rect(0, 0, 1, s.h, ('steel', 3))


d.turn('chuck', roller(9.7, 11.5, (9.2, 2.9), 2.5, ks=(3, 2, 3, 2, 3, 2, 3, 2), paint=jaws), (8, 9.2, 2.9), 'x', 1.5, same=2)
d.turn('bar', roller(3, 9.7, (9.2, 2.9), 1.1, 'plain', ks=(5, 6, 8, 7, 5, 6, 8, 7)), (8, 9.2, 2.9), 'x', 1.5, same=2, goods=real('d58a5a', 'piece'))
d.part('tool', [nbar(11, 8.1, 13.2, 10.4, .8, 2.8, 'steel', 4, sides=('north', 'up', 'west')), nbar(11, 7.3, 11.8, 8.3, 1.2, 2.4, 'brass', 6, sides=('north', 'up', 'west'))], moves=[slide('x', 'cut', 3.6, .3)])
d.puff('spark', (5, 8.2, .8), (9, 8.6, .8), way=(0, 0, -1), rate=1.5, by='speed', beat=.3, at=.3)
louvres(d)

# ------------------------------------------------------------------------------------------------ advanced compressor: four rams on one die
d = machine('compressor_advanced_elc', 'advanced', up=.6, down=1.2)
view(d, 2.5, 2.5, 13.5, 13.5, 4.5, oct_(22, 22, 5))
for name, b, axis, amount, side in (('top', (6, 2.5, 10, 5.4), 'y', -1.3, 'down'), ('low', (6, 10.6, 10, 13.5), 'y', 1.3, 'up'), ('left', (2.5, 6, 5.4, 10), 'x', -1.3, 'west'), ('right', (10.6, 6, 13.5, 10), 'x', 1.3, 'east')):
    u0, v0, u1, v1 = b
    out = {'top': (0, -2), 'low': (0, 2), 'left': (-2, 0), 'right': (2, 0)}[name]
    c = {'top': (6.6, 5.4, 9.4, 6.1), 'low': (6.6, 9.9, 9.4, 10.6), 'left': (5.4, 6.6, 6.1, 9.4), 'right': (9.9, 6.6, 10.6, 9.4)}[name]
    d.part('ram_' + name, [nbar(min(u0, u0 + out[0]), min(v0, v0 + out[1]), max(u1, u1 + out[0]), max(v1, v1 + out[1]), 1.2, 3.6, 'steel', 5, gloss=.6, sides=('north', side)),
                           nbar(*c, 1.4, 3.4, 'steel', 7, sides=('north', side))], moves=[slide(axis, 'press', amount, .6)])
d.part('core', [], show='run', still=False, goods=lies(8, 7.1, 2.4, (.55, .55, .5)))
louvres(d, y=6)

# ------------------------------------------------------------------------------------------------ advanced metal former: four rolls, hot strip
d = former = machine('metal_former_advanced', 'advanced', states=('facing4', 'lit'), up=1, down=2.2)
view(d, 2.5, 2, 13.5, 13, 5)
for name, v, r, way, m in (('big_a', 3.7, 1.7, 1, 'steel'), ('fine_a', 6.3, .9, -1, 'brass'), ('fine_b', 8.7, .9, 1, 'brass'), ('big_b', 11.3, 1.7, -1, 'steel')):
    d.turn(name, roller(2.7, 13.3, (16 - v, 2.8), r, m, paint=polished), (8, 16 - v, 2.8), 'x', .5 * way * (2 if r < 1 else 1), same=2)
d.part('sheet', [nbox(3, 7.2, 13, 7.8, .2, 5, {'north': solid(W), 'up': solid(W), 'down': solid(W)})], show='run', still=False, goods=real('ffb648', 'work', 'hot'))
louvres(d, y=6)
for mode, tool in (('cutting', lambda d: shear(d, 13, .9, 'alloy')), ('extruding', lambda d: extruder(d, 2, 13, .8, 'alloy'))):
    d = machine('metal_former_advanced_' + mode, 'advanced', up=1, down=2.2)
    view(d, 2.5, 2, 13.5, 13, 5)
    tool(d)
    louvres(d, y=6)
former.mode('mode', 'rolling', former, 'cutting', Device.all['producer/block_metal_former_advanced_cutting'], 'extruding', Device.all['producer/block_metal_former_advanced_extruding'])

# ------------------------------------------------------------------------------------------------ induction furnace: a billet in a copper coil
d = machine('induction_elc', 'advanced', up=.6, down=1, warm=4, cool=12)
view(d, 3, 2, 13, 13.5, 5, arch(20, 23, 7))
d.part('billet', [nbox(6, 3.4, 10, 12.4, 2.4, 4, {'north': Sheet(8, 18, 'e8e8e8').rect(1, 0, 3, 18, W).rect(6, 0, 8, 18, 'b4b4b4'), 'up': solid('f4f4f4')})], show='run', still=False, goods=real('ff8a1c', 'work', 'hot'))
d.part('halo', [nbox(3, 2, 13, 13.5, 4.8, 4.9, disc(23, lambda r, a, x, y: 'ffffff' if r < .45 else 'c0c0c0' if r < .75 else '808080').sub(1, 0, 21, 23))], show='hot', light={'by': 'heat', 'ramp': GRATE})
d.fix(*[nbar(4, v, 12, v + 1.1, .9, 1.9, 'copper', 5, sides=('north', 'up', 'down')) for v in (4, 6.1, 8.2, 10.3)], *[nbar(u, 2, u + 1, 13.5, 1.9, 2.9, 'copper', 3, sides=('north',)) for u in (3.6, 11.4)])
heat_guard(d, 'west', 5, 5, 11, 11); heat_guard(d, 'east', 5, 5, 11, 11)


# ------------------------------------------------------------------------------------------------ blast furnaces
def iron_bath(d, u0, u1, v, z0=.6, z1=4.4):
    n = int((u1 - u0) * 2)
    s, t = Sheet(n, 2, W), Sheet(n, 6, W)
    for x in range(n):
        s.put(x, 1, 'dcdcdc' if x % 3 else 'ffffff')
        for y in range(6):
            t.put(x, y, 'ffffff' if (x * 2 + y * 3) % 7 < 4 else 'd8d8d8')
    d.part('iron', [nbox(u0, v, u1, v + 1, z0, z1, {'north': s, 'up': t})], show='hot', light={'by': 'heat', 'ramp': ['2b1211', '8e1d12', 'f0701e', 'ffc655', 'fff0b8'], 'glow': 1})


def charge(d, y, z):
    """What was thrown in: it stands in the bath, glows and goes down in it."""
    d.part('charge', [], show='run', still=False, goods=lies(8, y - .2, z, (1.5, .9, .4), 'piece', 'melt'))


d = machine('blast_furnace', up=2.5, down=5, warm=9, cool=20)
view(d, 3, 2, 13, 14, 5, arch(20, 24, 9.6), bricks(20, 24, 2), ('graphite', 3, 2))
d.fix(nbar(3, 13, 13, 14, .3, 4.9, 'graphite', 3, sides=('north', 'up')))
d.part('fire', [nbox(3, 6, 13, 13.4, 4.4, 4.5, fire_back.cut(20, 15)), nbox(4, 8, 12, 13.2, 2.8, 2.9, fire.cut(16, 10, 8))], show='run', light={'glow': 1})
iron_bath(d, 3.6, 12.4, 12)
charge(d, 4, 1.7)
flue(d, 8, 4, plain=False, puff='smoke', rate=5)
heat_guard(d, 'west', 5, 5, 11, 11); heat_guard(d, 'east', 5, 5, 11, 11)

d = machine('blast_furnace_advanced', 'advanced', up=2, down=4.5, warm=7, cool=18)
view(d, 3, 2, 13, 13.5, 5, port(20) if False else arch(20, 23, 9.6), bricks(20, 23, 2), ('graphite', 3, 2))
for u0, u1 in ((3, 5.4), (10.6, 13)):       # the hot blast comes in from both sides
    d.fix(nbar(u0, 7, u1, 8.6, 1.4, 3, 'copper', 5, sides=('north', 'up', 'west', 'east')))
d.fix(nbar(3, 12.6, 13, 13.5, .3, 4.9, 'graphite', 3, sides=('north', 'up')))
d.part('fire', [nbox(3, 4.5, 13, 13, 4.4, 4.5, fire_back.cut(20, 16)), nbox(4, 7, 12, 12.8, 3.2, 3.3, fire.cut(16, 11, 8))], show='run', light={'glow': 1})
iron_bath(d, 3.6, 12.4, 11.6)
charge(d, 4.4, 1.7)
flue(d, 8, 4, plain=False, puff='smoke', rate=3)
heat_guard(d, 'west', 5, 5, 11, 11); heat_guard(d, 'east', 5, 5, 11, 11)

d = machine('blast_furnace_elc', 'advanced', up=.8, down=1.4, warm=4, cool=14)
view(d, 2.5, 2, 13.5, 13.5, 5, None, bricks(22, 23, 1))
for i, u in enumerate((4, 7.25, 10.5)):
    d.part(f'pole_{i}', [nbar(u, 1, u + 1.5, 8, 1.8, 3.3, 'graphite', 4, sides=('north', 'down', 'west', 'east')), nbox(u, 7.4, u + 1.5, 8, 1.78, 1.79, Sheet(3, 1, ('heat', 7)))], moves=[{**slide('y', 'sine', -.5, .5), 'phase': i / 3}])
    d.part(f'arc_{i}', [nbox(u + .25, 8, u + 1.25, 10.4, 2.4, 2.5, text(2, 5, 'a.\n.a\na.\nb.\n.b', a='ffffff', b='a8e0ff'))], show='run', still=False, light={'glow': 1, 'beat': 2 + i * .5, 'floor': .15})
d.fix(nbar(2.5, 2, 13.5, 3.2, .8, 4.6, 'copper', 4, sides=('north', 'down')), nbar(2.5, 10.2, 3.6, 13.5, .6, 4.8, 'graphite', 4, sides=('north', 'up', 'west', 'east')), nbar(12.4, 10.2, 13.5, 13.5, .6, 4.8, 'graphite', 4, sides=('north', 'up', 'west', 'east')),
      nbar(3.6, 11.6, 12.4, 13.5, .6, 4.8, 'graphite', 3, sides=('north',)))
iron_bath(d, 3.6, 12.4, 10.6, .8, 4.8)
charge(d, 5.4, 1.7)
d.puff('spark', (5, 6, 1), (11, 6, 1), way=(0, .6, -1), rate=2, by='speed')
heat_guard(d, 'west', 5, 5, 11, 11); heat_guard(d, 'east', 5, 5, 11, 11)

# ------------------------------------------------------------------------------------------------ oil refinery: a column and its fractions
d = machine('oil_refinery_elc', up=2, down=3, warm=6)
view(d, 3, 2, 8, 14, 3.5, arch(10, 24, 4.8))
col = Sheet(10, 24)
for y in range(24):
    m, b = (('plain', 7), ('plain', 5), ('plain', 4), ('plain', 2))[y // 6]
    for x in range(10):
        col.put(x, y, (m, b + (1 if x < 2 else -1 if x > 7 else 0)))
d.part('fractions', [nbox(3, 3, 8, 14, 2.4, 2.5, col.sub(0, 2, 10, 24))], show='run', goods=real('b08a34'))
d.fix(*[nbar(3, v, 8, v + .6, .8, 2.4, 'steel', 5, sides=('north', 'up', 'down')) for v in (4.9, 7.9, 10.9)])
for i, v in enumerate((4.2, 7.2, 10.2)):     # the taps of the three fractions
    d.fix(nbar(8.8, v, 12, v + 1, -.5, 0, 'copper', 5, sides=('north', 'up', 'down')), nbar(12, v - .5, 13.2, v + 1.5, -.7, 0, 'brass', 5))
flue(d, 8, 2, 'copper', 4, puff='steam', rate=2)
pills(d, 'west', real('b08a34')); pills(d, 'east', real('b08a34'))

# ------------------------------------------------------------------------------------------------ steam: boiler, engine, repressurizer
d = machine('steam_generator', up=2, down=4, warm=6)
view(d, 2.5, 3.5, 11.5, 12.5, 3.5, port(18), rim=('copper', 4, 2))
d.fix(nbox(2.5, 7, 11.5, 12.5, 2.4, 2.5, pool('water', 18, 11)))
d.part('boil', [nbox(3, 6.4, 11, 7.6, 2.2, 2.3, text(16, 3, '..w...ww...w..ww\nw.ww.w..www.ww..\n.w..w.ww..w..w.w', w=('water', 8)))], show='run', still=False, moves=[slide('y', 'sine', .5, 1.6)])
dial(d, 11.75, 2, 3, 'heat')
flue(d, 8, 2.5, 'copper', 4, puff='steam', rate=5)
heat_guard(d, 'west', 5, 9, 11, 13); heat_guard(d, 'east', 5, 9, 11, 13)

# The turbine of its slot behind a copper collar, and in the middle the shaft: this is the side that gives the turning on, as on the other machines that do.
d = machine('steam_kinetic_generator', up=2.2, down=5)
view(d, 2.5, 2.5, 13.5, 13.5, 4, round_(22), rim=('copper', 4, 2))
rotor(d, 'wheel', 8, 8, 5.4, 2.6, lambda r, a, x, y: None if r > 1 else ('steel', 2) if r < .62 else ('steel', 7) if (a * 14 + r * 2.2) % 1 < .3 else ('steel', 4) if (a * 14 + r * 2.2) % 1 < .55 else None, .5, 14)
d.turn('shaft', [nbox(5, 5, 11, 11, .9, 1, flange(12))], (8, 8, 1), 'z', .5, same=2)
flue(d, 8, 2.5, 'copper', 4, puff='steam', rate=4)

# A jet compressor: a nozzle and a widening tube, cut open. Nothing in it is driven, for the machine takes heat and steam, no EU and no turning.
d = machine('steam_repressurizer', up=1, down=2)
view(d, 2.5, 7.5, 13.5, 13, 4.5)
dial(d, 5.5, 1.75, 5)
tube, jet = Sheet(22, 11), Sheet(26, 9)
half = lambda x: 4.4 - x * .45 if x < 6 else 1.4 if x < 9 else 1.4 + (x - 9) * .24
for x in range(22):
    for y in range(11):
        away = abs(y - 5) - half(x)
        if away > 0: tube.put(x, y, ('brass', 7 if away <= 1 and y < 5 else 3 if away <= 1 else 5 if y < 5 else 4))
for y, at, long in ((0, 1, 3), (1, 4, 2), (2, 2, 4), (3, 5, 3), (4, 0, 5), (5, 3, 4), (6, 1, 2), (7, 4, 3), (8, 2, 2)):      # every sixth texel alike: it runs on without a seam
    for x in range(26):
        if (x - at) % 6 < long and (y % 2 == 0 or long < 4): jet.put(x, y, 'ffffff' if y % 2 == 0 else '9aa6ac')
d.fix(nbox(2.5, 7.5, 13.5, 13, .7, .8, tube))
d.part('jet', [nbox(0, 8.25, 13, 12.75, 2.2, 2.3, jet)], show='run', still=False, moves=[slide('x', 'saw', -3, 1.6)])
heat_guard(d, 'west', 5, 9, 11, 13); heat_guard(d, 'east', 5, 9, 11, 13)
flue(d, 8, 2.5, 'copper', 4, puff='steam', rate=3)
