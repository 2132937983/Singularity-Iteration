"""What makes electricity, heat and rotation. The way from the source to the wire can be seen in each (docs/design/industry.md, chapter 7)."""
from stock import *


def generator(id, hull='basic', states=None, on='_on', **body): return machine(id, hull, states, on, 'generator/block_', **body)


# ------------------------------------------------------------------------------------------------ geothermal: lava stands in three tubes, thermocouples between
d = generator('geo_generator', up=3, down=6, warm=8, cool=18)
for i, u in enumerate((2.5, 6.5, 10.5)):
    view(d, u, 2.5, u + 3, 13.5, 2.5, capsule(6, 22))
    d.fix(nbar(u + 1.25, 2.5, u + 1.75, 13.5, 1.6, 2.1, 'graphite', 5, sides=('north', 'west', 'east')))
    d.part(f'lava_{i}', [nbox(u, 2.5, u + 3, 13.5, 1.2, 1.3, pool('lava', 32, 16).anim.cut(6, 16, i * 8, 0))], show='run', light={'by': 'heat', 'ramp': ['7a3a2a', 'd08060', 'ffffff'], 'glow': 1})
louvres(d); louvres(d, 'west'); louvres(d, 'east')

# ------------------------------------------------------------------------------------------------ semifluid: two cylinders


def engine(d, us, wide, v0, v1, rate, stroke=2, m='steel', flash=True, z=3, side='north', late=0):
    """Cylinders side by side: a piston in each, the flash over it; ``late`` is the share of a turn this bank runs behind."""
    for i, u in enumerate(us):
        ph = i / len(us) + late
        tag = '' if side == 'north' else '_rear'
        d.part(f'piston_{i}{tag}', on_side(side, [nbar(u + .5, v0 + 3.4, u + wide - .5, v0 + 5.4, .8, z, m, 6, gloss=.6, sides=('north', 'up', 'down')), nbar(u + .5, v0 + 4, u + wide - .5, v0 + 4.5, .78, .8, 'graphite', 2, sides=('north',)),
                               nbar(u + wide / 2 - .5, v0 + 5.4, u + wide / 2 + .5, v1 + 2, 1.4, 2.4, m, 4, sides=('north', 'west', 'east'))]), side=side, moves=[{**slide('y', 'sine', stroke / 2, rate), 'phase': ph}])
        if flash:
            d.part(f'flash_{i}{tag}', on_side(side, [nbox(u + .5, v0, u + wide - .5, v0 + 2.4, z - .3, z - .2, Sheet(int(wide * 2) - 2, 5, W).rect(0, 4, int(wide * 2) - 2, 5, 'd0d0d0'))]), side=side, show='run', still=False,
                   light={'by': 'speed', 'ramp': ['5a1408', 'f0701e', 'ffe9b0'], 'glow': 1, 'beat': rate, 'curve': 'pulse', 'floor': .08})


def banks(d, late):
    """
    The two sides of a flat engine, one row of cylinders on the front and one on the back: the screen shows both (0.1.11.460). The back
    gets the plain panel of the front round its window, and fires between the strokes of the front.
    """
    d.face('south', HULLS[d.hull]['front']())
    return ('north', 0), ('south', late)


d = generator('semifluid_generator', up=1, down=2.4)
for q, late in banks(d, .25):
    for u in (3, 9): view(d, u, 3, u + 4, 12, 3.4, side=q)
    engine(d, (3, 9), 4, 3, 12, .9, side=q, late=late)
pills(d, 'west', real('b08a34')); pills(d, 'east', real('b08a34'))
flue(d, 8, 1.5, 'graphite', 4, puff='soot', rate=3, plain=False)

d = generator('advanced_semifluid_generator', 'advanced', up=.8, down=2)
for q, late in banks(d, 1 / 6):
    view(d, 2.5, 3, 13.5, 12.5, 3.6, side=q)
    d.fix(*on_side(q, [nbar(2.5, 3, 13.5, 4, .4, 3.6, 'copper', 4, sides=('north', 'down')), *[nbar(u, 4, u + .5, 12.5, .6, 3.6, 'graphite', 4, sides=('north', 'west', 'east')) for u in (6, 9.5)]]), side=q)
    engine(d, (2.6, 6.4, 9.9), 3.5, 4, 12.5, 1.1, side=q, late=late)
pills(d, 'west', real('b08a34')); pills(d, 'east', real('b08a34'))
flue(d, 8, 1.5, 'graphite', 4, puff='soot', rate=4, plain=False)

# ------------------------------------------------------------------------------------------------ diesel: three cylinders on one crankshaft
d = generator('diesel_generator', 'advanced', up=.9, down=2.6)
for q, late in banks(d, 1 / 6):
    view(d, 2.5, 2.5, 13.5, 13, 4, side=q)
    engine(d, (2.6, 6.25, 9.9), 3.5, 2.5, 9, 1.2, stroke=1.8, z=3.4, side=q, late=late)
    d.fix(*on_side(q, [*[nbar(u, 2.5, u + .5, 9.6, .5, 3.8, 'iron', 3, sides=('north', 'west', 'east')) for u in (5.9, 9.55)], nbar(2.5, 9.4, 13.5, 10.2, .4, 3.8, 'iron', 4, sides=('north', 'up'))]), side=q)
    d.turn('crank' + ('' if q == 'north' else '_rear'), on_side(q, roller(2.7, 13.3, (4.4, 2), .7, 'steel') + [nbar(u, 10.6, u + .8, 12.6, 1.2, 2.8, 'graphite', 4, sides=('north', 'up', 'down', 'west', 'east')) for u in (3.6, 7.3, 11)]), on_side(q, (8, 4.4, 2)), 'x', 1.2, side=q)
flue(d, 8, 1.5, 'graphite', 4, puff='soot', rate=4, plain=False)
pills(d, 'west', real('b08a34'), (7,)); pills(d, 'east', real('b08a34'), (7,))

# ------------------------------------------------------------------------------------------------ stirling: heat in at the front, the engine behind
flywheel = lambda r, a, x, y: None if r > 1 else ('steel', 6 if x + y < 14 else 4) if r > .78 else ('steel', 2) if r > .68 else ('brass', 5) if r < .22 else ('iron', 4) if abs((a * 4) % 1 - .5) < .14 else None


def stirling(d, rate=.7, both=1):
    view(d, 2.5, 3.5, 13.5, 12.5, 4, side='south')
    rotor(d, 'flywheel', 9.6, 8, 3.6, 2.6, flywheel, rate, side='south')
    s = [nbar(2.5, 6.3, 5.2, 9.7, .9, 3.8, 'copper', 5, sides=('north', 'up', 'down', 'west', 'east'))]
    d.fix(*on_side('south', s), side='south')
    b = on_side('south', [nbar(4, 7.5, 9.2, 8.5, 1.6, 2.4, 'steel', 7, sides=('north', 'up', 'down'))])
    d.part('rod', b, side='south', moves=[{**slide('x', 'sine', -.9, rate), 'phase': .25}])
    heat_guard(d, 'up', 5, 5, 11, 11, ramp_=None)
    return d


stirling(contact(generator('stirling_generator', states=('facing6', 'active'), up=1.6, down=3.4, warm=5, cool=12)))
d = stirling(contact(generator('advanced_stirling_generator', 'advanced', states=('facing6', 'active'), up=1.2, down=3, warm=4, cool=10), big=True), .9)

# ------------------------------------------------------------------------------------------------ kinetic: rotation in at the front, a rotor in its windings on the sides


def windings(d, side, rate):
    """The generator itself: copper coils in a ring of iron, the magnet turns between them."""
    view(d, 3, 3, 13, 13, 2.5, round_(20), side=side)
    st = disc(20, lambda r, a, x, y: None if r > 1 or r < .6 else ('copper', 6 if (a * 24) % 1 < .5 else 4) if .68 < r < .92 and (a * 6 + .15) % 1 < .7 else ('graphite', 4 if r > .92 else 3))
    d.fix(*on_side(side, [nbox(3, 3, 13, 13, 1.2, 1.3, st)]), side=side)
    rotor(d, 'magnet_' + side, 8, 8, 2.8, 1.6, lambda r, a, x, y: None if r > 1 else ('steel', 7) if r < .3 else ('red' if int(a * 4) % 2 else 'steel', 5) if r < .92 else ('steel', 3), rate, 2, side=side)


for id, hull, rate in (('kinetic_generator', 'basic', .8), ('turbo_kinetic_generator', 'advanced', 1.1), ('twin_turbo_kinetic_generator', 'advanced', 1.4)):
    d = coupling(generator(id, hull, states=('facing6', 'active'), up=1.4, down=4), rate / 2)
    windings(d, 'west', rate); windings(d, 'east', rate)
    if id.startswith('kinetic'):
        slits(d.draw('up'), 9, 23, (11, 14, 17, 20))
    elif id.startswith('turbo'):    # one blower
        view(d, 3.5, 3.5, 12.5, 12.5, 2.5, round_(18), side='up')
        rotor(d, 'blower', 8, 8, 4.2, 1.4, fan(8, 'brass', 1.1, .5, 'steel'), rate, 8, blur=('brass', 2), side='up')
    else:                           # two blowers, one behind the other
        for i, v in enumerate((4.5, 11.5)):
            view(d, 5, v - 3, 11, v + 3, 2.5, round_(12), side='up')
            rotor(d, f'blower_{i}', 8, v, 2.75, 1.4, fan(6, 'cyan', 1.1, .5, 'steel'), rate * (1 if i else -1), 6, blur=('steel', 2), side='up')
    louvres(d, y=5)

# ------------------------------------------------------------------------------------------------ water and wind mill: small, always at work
d = generator('water_generator', states=('facing4',), on='')
view(d, 3, 3, 13, 13, 3.5, round_(20))
d.fix(nbox(3, 8, 13, 13, 2.8, 2.9, pool('water', 20, 10)), nbox(3.75, 3.75, 12.25, 12.25, 1.6, 1.7, disc(17, lambda r, a, x, y: None if r > 1 else ('steel', 5 if x + y < 16 else 3) if .56 < r < .68 or r < .2 else ('oak', 6 if (a * 8) % 1 < .16 else 4) if r > .4 and (a * 8) % 1 < .3 else ('steel', 4) if (a * 8) % 1 < .16 else None)))
for s in ('west', 'east'):
    view(d, 5, 5, 11, 11, 1.5, round_(12), side=s)
    d.fix(*on_side(s, [nbox(5, 5, 11, 11, 1, 1.1, pool('water', 12, 12)), *[nbar(5, v, 11, v + .7, .2, .6, 'graphite', 4, sides=('north', 'up')) for v in (6.2, 7.7, 9.2)]]), side=s)

d = generator('wind_generator', states=('facing4',), on='')
view(d, 2.5, 2.5, 13.5, 13.5, 3, round_(22))
d.fix(nbox(3, 3, 13, 13, 1.4, 1.5, disc(20, lambda r, a, x, y: None if r > 1 else ('steel', 7 if x + y < 19 else 5) if r < .2 else ('steel', 7 if (a * 4 + r * .5) % 1 < .16 else 5) if (a * 4 + r * .5) % 1 < .34 else None)),
      nbar(2.5, 7.6, 13.5, 8.4, 2.2, 2.8, 'graphite', 3, sides=('north', 'up')), nbar(7.6, 2.5, 8.4, 13.5, 2.2, 2.8, 'graphite', 3, sides=('north', 'west', 'east')))
louvres(d); louvres(d, 'west'); louvres(d, 'east')

# ------------------------------------------------------------------------------------------------ the burners of loose things and of experience
for id, hull in (('drop_generator', 'basic'), ('advanced_drop_generator', 'advanced')):
    d = generator(id, hull, up=1.5, down=3.4, warm=4, cool=10)
    view(d, 3, 4, 13, 13.5, 4.5, arch(20, 19, 7.6), bricks(20, 19, 1), ('graphite', 3, 2))
    d.fix(nbar(3, 12.6, 13, 13.5, .3, 4.4, 'graphite', 3, sides=('north', 'up')), *[nbar(u, 6 if hull == 'basic' else 5, u + .5, 13, .4, .9, 'graphite', 5, sides=('north', 'west', 'east')) for u in ((5, 7.75, 10.5) if hull == 'basic' else (4.5, 6.6, 8.9, 11))])
    d.part('fire', [nbox(3, 6, 13, 13, 3.8, 3.9, blue_fire.cut(20, 14))] + ([nbox(4, 8, 12, 13, 3.3, 3.4, blue_fire.cut(16, 10, 8))] if hull == 'advanced' else []), show='run', light={'glow': 1})
    d.part('fuel', [], show='run', still=False, goods=lies(8, 3.4, 2.9, (1.2, 1.2, .5), 'piece', 'melt'))
    throat(d, r=4 if hull == 'basic' else 5)
    d.puff('smoke', (6, 16.2, 6), (10, 16.2, 10), rate=2.5)       # what falls in burns openly: the smoke comes out where it went in
    louvres(d, y=5)

for id, hull in (('experience_generator', 'basic'), ('advanced_experience_generator', 'advanced')):
    d = generator(id, hull, up=1.2, down=3)
    view(d, 3, 2.5, 13, 12.5, 4.5, round_(20))
    orb = disc(12, lambda r, a, x, y: None if r > 1 else 'ffffff' if (x - 4) ** 2 + (y - 4) ** 2 < 5 else 'd8d8d8' if r < .6 else 'b0b0b0' if r < .86 else '8c8c8c')
    d.fix(nbar(4.5, 11, 11.5, 12.5, 1, 4.4, 'graphite', 4, sides=('north', 'up')))
    if hull == 'advanced':
        rotor(d, 'ring', 8, 7.5, 4.4, 2, lambda r, a, x, y: None if r > 1 or r < .84 or (a * 3) % 1 > .72 else ('brass', 6 if x + y < 17 else 4), .4, 3)
    d.part('orb', [nbox(5, 4.5, 11, 10.5, 2.4, 2.5, orb)], light={'by': 'speed', 'ramp': ['46521f', '9ac12c', 'eaff7a'], 'glow': 1, 'beat': .6, 'floor': .75}, moves=[slide('y', 'sine', .3, .3)])
    pills(d, 'west', 'yellow'); pills(d, 'east', 'yellow')

# ------------------------------------------------------------------------------------------------ radioisotope: six pellets, fins, the sign


def pellets(d, side='north'):
    n = int(11 * 2)
    view(d, 2.5, 3.5, 13.5, 12.5, 2.5, oct_(22, 18, 4), side=side)
    for i in range(6):
        u, v = 3.4 + i % 3 * 3.3, 4.2 + i // 3 * 4.1
        d.fix(*on_side(side, [nbox(u, v, u + 3, v + 3.4, 1.8, 1.9, disc(6, lambda r, a, x, y: ('graphite', 5 if x + y < 5 else 3)).sub(0, 0, 6, 6))]), side=side)
        d.part(f'pellet_{side}_{i}', on_side(side, [nbox(u + .5, v + .6, u + 2.5, v + 2.8, 1.5, 1.6, Sheet(4, 4, W).rect(0, 3, 4, 4, 'c8c8c8').rect(3, 0, 4, 4, 'd0d0d0'))]), side=side, light={'by': 'heat', 'ramp': ['5a3028', 'b03a10', 'f58a2c', 'ffcf70'], 'glow': .9})


d = generator('rt_generator', up=4, down=8, warm=6, cool=20)
pellets(d)
trefoil(d, 'west'); trefoil(d, 'east')
throat(d, hot=True)
louvres(d)

# ------------------------------------------------------------------------------------------------ reactors: rods in shining water behind thick frames
RIB = ('graphite', 5, 2)


def reactor(d, medium, sides=('north', 'south', 'west', 'east'), rods=4):
    for s in sides:
        view(d, 2.5, 6, 13.5, 13.5, 3, oct_(22, 15, 3), side=s, rim=RIB)
        rod = Sheet(3, 15, ('graphite', 3)).rect(0, 0, 1, 15, ('graphite', 5))
        d.fix(*on_side(s, [nbox(3.5 + i * 2.5, 6, 5 + i * 2.5, 13.5, 1.9, 2, rod) for i in range(rods)]), side=s)
        d.part('glow_' + s, on_side(s, [nbox(2.5, 6, 13.5, 13.5, 2.5, 2.6, pool(medium, 22, 15))]), show='run', side=s, light={'by': 'speed', 'glow': 1, 'floor': .7})
        hot = Sheet(3, 15, (medium, 7)).rect(1, 0, 2, 15, (medium, 8))
        d.part('rods_' + s, on_side(s, [nbox(3.5 + i * 2.5, 6.5, 5 + i * 2.5, 13, 1.7, 1.8, hot.sub(0, 0, 3, 13)) for i in range(rods)]), show='run', side=s, light={'by': 'speed', 'glow': 1, 'floor': .5, 'beat': .25})
    trefoil(d, 'up', 6)
    return d


reactor(generator('nuclear_reactor_generator', 'advanced', up=5, down=8, warm=10, cool=20), 'uranium')
reactor(generator('steam_reactor', 'advanced', up=5, down=8, warm=10, cool=20), 'cyan')

# ------------------------------------------------------------------------------------------------ steam turbine: a rotor behind its casing, copper steam pipes
d = generator('steam_turbine', up=4, down=9)
view(d, 2.5, 2.5, 13.5, 13.5, 4, round_(22), rim=('copper', 4, 2))
rotor(d, 'rotor', 8, 8, 5.2, 2.2, fan(12, 'steel', .8, .55, 'brass'), .8, 12)
d.fix(nbox(2.5, 2.5, 13.5, 13.5, 1.0, 1.1, disc(22, lambda r, a, x, y: None if r > 1 or r < .86 else ('steel', 4 if x + y < 21 else 3))))
flue(d, 8, 2.5, 'copper', 4, puff='steam', rate=3, plain=False)
louvres(d); pills(d, 'west', 'steel', (7,)); pills(d, 'east', 'steel', (7,))

# ------------------------------------------------------------------------------------------------ geomagnetic: a coil that hears the field, its mast and its base
d = generator('geomagnetic_generator', 'advanced', up=2.5, down=5)
view(d, 2.5, 2.5, 13.5, 13.5, 4.5, round_(22))
d.fix(nbox(3, 3, 13, 13, 2.6, 2.7, disc(20, lambda r, a, x, y: None if r > 1 or r < .5 else ('copper', 6 if int(r * 20) % 2 else 3) if (a * 4 + .08) % 1 > .16 else ('graphite', 5))))
d.part('field', [nbox(5.6, 5.6, 10.4, 10.4, 2.2, 2.3, disc(10, lambda r, a, x, y: None if r > 1 else ('cyan', 7) if r < .35 else ('cyan', 5) if r < .7 else ('cyan', 3)))], show='run', light={'by': 'speed', 'glow': 1, 'beat': .5, 'floor': .6})
rotor(d, 'needle', 8, 8, 2.8, 1.6, lambda r, a, x, y: None if abs(x - 5) > (1.6 if abs(y - 5) < 3 else .8) or r > 1 else ('red', 5) if y < 5 else ('steel', 7), .25, 1)
for s in ('west', 'east', 'south'):
    d.draw(s)
    contact_ = view(d, 5, 5, 11, 11, 1, side=s)
    d.fix(*on_side(s, [nbar(5, v, 11, v + .9, .2, .8, 'copper', 5, sides=('north', 'up', 'down')) for v in (5.4, 7, 8.6, 10)]), side=s)
d = generator('geomagnetic_antenna', 'advanced', states=(), on='')
for s in FACES:
    view(d, 3, 3, 13, 13, 1.2, round_(20), side=s)
    d.fix(*on_side(s, [nbox(3, 3, 13, 13, .8, .9, disc(20, lambda r, a, x, y: ('copper', 6 if int(r * 20) % 4 == 0 else 5 if int(r * 20) % 4 == 1 else 3) if .32 < r < .96 and int(r * 20) % 4 < 2 else ('steel', 6) if r < .22 else None)),
                       nbar(7.4, 3, 8.6, 13, .3, .7, 'steel', 6, sides=('north', 'west', 'east')), nbar(3, 7.4, 13, 8.6, .35, .7, 'steel', 6, sides=('north', 'up', 'down'))]), side=s)
d = generator('geomagnetic_pedestal', 'advanced', states=(), on='')
for s in FACES:
    f = d.draw(s)
    f.rect(6, 6, 26, 26, ('graphite', 2)).plate(7, 7, 25, 25, 'graphite', 4, .3)
    for x in (9, 20):
        for y in (9, 20): f.rivet(x, y, 'graphite', 4)

# ------------------------------------------------------------------------------------------------ heat
def heater(id, states=('facing6', 'active'), **body): return contact(machine(id, 'basic', states, '_on', 'hugenerator/block_', **{**dict(up=1, down=2, warm=5, cool=12), **body}))


d = heater('solid_heat_generator')
view(d, 3, 4.5, 13, 13.5, 4.5, arch(20, 18, 7.4), bricks(20, 18, 1), ('graphite', 3, 2), side='south')
d.fix(*on_side('south', [nbar(3, 12.6, 13, 13.5, .3, 4.4, 'graphite', 3, sides=('north', 'up'))] + [nbar(u, 6, u + .5, 13, .4, .9, 'graphite', 5, sides=('north', 'west', 'east')) for u in (5, 7.75, 10.5)]), side='south')
d.part('fuel', [], side='south', show='run', still=False, goods=lies(8, 3.4, 13.1, (-1.2, 1, -.4), 'piece', 'melt'))
d.part('fire', on_side('south', [nbox(3, 6, 13, 13, 3.8, 3.9, fire_back.cut(20, 14)), nbox(4, 8.6, 12, 13, 3.3, 3.4, fire.cut(16, 9, 8))]), side='south', show='run', light={'glow': 1})
louvres(d, 'west'); louvres(d, 'east')
flue(d, 8, 2.5, plain=False, rate=4)

d = heater('heat_generator_elc')
for s in ('west', 'east', 'south', 'up'): heat_guard(d, s, 5, 5, 11, 11)

d = heater('fluid_heat_generator')
for u in (3, 9): view(d, u, 3, u + 4, 13, 2.5, capsule(8, 20), side='south')
d.part('fuel', on_side('south', [nbox(u, 3, u + 4, 13, 1.6, 1.7, pool('clear', 8, 16)) for u in (3, 9)]), side='south', show='run', goods=real('b08a34'))
pills(d, 'west', real('b08a34')); pills(d, 'east', real('b08a34'))
heat_guard(d, 'up', 5, 5, 11, 11)
d.puff('soot', (6, 16.2, 6), (10, 16.2, 10), rate=3)

d = heater('rt_heat_generator', up=4, down=8, warm=6, cool=20)
pellets(d, 'south')
trefoil(d, 'west'); trefoil(d, 'east')
throat(d, hot=True)

d = heater('heat_source_fluid')
for i, u in enumerate((2.5, 6.5, 10.5)):
    view(d, u, 2.5, u + 3, 13.5, 2.5, capsule(6, 22), side='south')
    d.part(f'pipe_{i}', on_side('south', [nbox(u, 2.5, u + 3, 13.5, 1.6, 1.7, pool('clear', 32, 16).anim.cut(6, 16, i * 8, 0))]), side='south', show='run', goods=real('e8641c'))
pills(d, 'west', real('e8641c')); pills(d, 'east', real('e8641c'))

# ------------------------------------------------------------------------------------------------ rotation
def turner(id, states=('facing6',), on='', rate=0, **body): return coupling(machine(id, 'basic', states, on, 'kugenerator/block_', **body), rate)


d = turner('kinetic_generator_elc')
for s in ('west', 'east', 'up'): heat_guard(d, s, 5, 5, 11, 11, ramp_=None)
view(d, 3, 3, 13, 13, 2.5, round_(20), side='south')
d.fix(*on_side('south', [nbox(3, 3, 13, 13, 1.2, 1.3, disc(20, lambda r, a, x, y: ('steel', 6) if r < .2 else ('steel', 3) if r < .54 else ('graphite', 1) if r < .6 else ('copper', 6 if (a * 24) % 1 < .5 else 4) if .68 < r < .92 and (a * 6 + .15) % 1 < .7 else ('graphite', 4)))]), side='south')

d = turner('manual_kinetic_generator')
for s in ('west', 'east'):
    view(d, 5, 5, 11, 11, .8, round_(12), side=s)
    d.fix(*on_side(s, [nbox(6, 6, 10, 10, .3, .4, disc(8, lambda r, a, x, y: None if r > 1 else ('steel', 6 if x + y < 7 else 4))), nbar(7.4, 7.4, 8.6, 13.4, -.4, .2, 'steel', 5, gloss=.5), nbar(6.8, 12, 9.2, 13.6, -.85, -.4, 'oak', 5)]), side=s)
louvres(d)

d = turner('stirling_kinetic_generator', states=('facing6', 'active'), on='_on', rate=.7, up=1.6, down=3.4, warm=5, cool=12)
for s in ('west', 'east', 'up', 'down', 'south'): contact(d, s)

d = socket(turner('water_kinetic_generator'))
for s in ('west', 'east', 'up'):
    view(d, 5, 5, 11, 11, 1.5, round_(12), side=s)
    d.fix(*on_side(s, [nbox(5, 5, 11, 11, 1, 1.1, pool('water', 12, 12)), *[nbar(5, v, 11, v + .7, .2, .6, 'graphite', 4, sides=('north', 'up')) for v in (6.2, 7.7, 9.2)]]), side=s)
d = socket(turner('wind_kinetic_generator'))
louvres(d, 'west', y=6.5); louvres(d, 'east', y=6.5)
