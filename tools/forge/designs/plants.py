"""Parts of large plants: the reactor's vessel, the great stores and fabricators, the oil rig; and the skins of blocks that keep a shape
of their own (solar panels, the grid interface)."""
from stock import *

MAT['lead'] = ramp('1B1E23 30353C 474E57 5E6670 747D88 8B949E A3ABB4 BDC4CA DADFE3')


def heavy(m='lead', b=4, bolts=True):
    """A thick plate that is bolted on: the wall of anything nuclear."""
    s = Sheet(32, 32, (m, 1)).bevel(0, 0, 32, 32, m, b - 1)
    s.rect(2, 2, 30, 30, (m, 1)).plate(3, 3, 29, 29, m, b, .3, gloss=.5)
    s.rect(7, 7, 25, 25, (m, 2)).rect(7, 24, 25, 25, (m, b + 2)).rect(24, 7, 25, 25, (m, b + 1)).plate(8, 8, 24, 24, m, b, .35, gloss=.5)
    if bolts:
        for x in (4, 14, 24):
            for y in (4, 14, 24):
                if (x, y) != (14, 14):
                    s.rect(x, y, x + 3, y + 3, (m, 1)).rect(x, y, x + 2, y + 2, (m, b + 3)).put(x + 1, y + 1, (m, b + 1))
    return s


HULLS['lead'] = dict.fromkeys(('side', 'top', 'bottom', 'front'), heavy)
RIM['lead'] = ('lead', 3, 2)

# ------------------------------------------------------------------------------------------------ reactor
machine('reactor_vessel', 'lead', (), '', 'reactor/block_')
d = machine('reactor_access_hatch', 'lead', (), '', 'reactor/block_')
for s in FACES:
    view(d, 3.5, 3.5, 12.5, 12.5, .8, round_(18), side=s)
    d.fix(*on_side(s, [nbox(3.5, 3.5, 12.5, 12.5, .3, .4, disc(17, lambda r, a, x, y: None if r > 1 else ('lead', 6 if x + y < 16 else 3) if r > .86 else ('lead', 5 if x + y < 16 else 4))),
                       nbox(5, 5, 11, 11, -.3, -.2, disc(12, lambda r, a, x, y: ('steel', 7 if x + y < 11 else 4) if .74 < r <= 1 else ('steel', 5) if r < .2 or r <= 1 and abs((a * 4) % 1 - .5) < .1 else None))]), side=s)
d = machine('reactor_fluid_port', 'lead', (), '', 'reactor/block_')
for s in FACES:
    for u, m in ((2.5, 'red'), (8.5, 'blue')):
        view(d, u, 5.5, u + 5, 10.5, 2, round_(10), side=s, rim=(m, 4, 1))
d = machine('reactor_redstone_port', 'lead', (), '', 'reactor/block_')
for s in FACES:
    view(d, 4, 4, 12, 12, 1, oct_(16, 16, 3), side=s)
    d.fix(*on_side(s, [nbox(5, 5, 11, 11, .4, .5, disc(12, lambda r, a, x, y: None if r > 1 else ('red', 7) if x + y < 8 and r > .5 else ('red', 5) if r < .75 else ('red', 3)))]), side=s)
for id, hull in (('reactor_chamber', 'basic'), ('steam_reactor_chamber', 'advanced')):
    d = machine(id, hull, (), '', 'reactor/block_')
    for s in SIDES:
        d.draw(s).a[:] = HULLS[hull]['front']().a
        trefoil(d, s, 6)
    if hull == 'advanced':
        flue(d, 8, 2.5, 'copper', 4, plain=False, puff=None)

# ------------------------------------------------------------------------------------------------ great stores of energy
def store(id): return machine(id, 'advanced', ('facing6',), '', 'wiring/block_')


big = Sheet(20, 20)
for y in range(20):
    for x in range(20):
        big.put(x, y, ('violet', 3 + (1 if (x + y) % 9 < 3 else 0) + (2 if (x + y) % 9 == 0 else 0) - (1 if x + y > 26 else 0) + (1 if x + y < 9 else 0)))


def crystal_wall(d, s, a=3):
    d.draw(s).a[:] = HULLS['advanced']['front']().a
    n = int((16 - 2 * a) * 2)
    view(d, a, a, 16 - a, 16 - a, 1.4, side=s, rim=('graphite', 4, 2))
    d.fix(*on_side(s, [nbox(a, a, 16 - a, 16 - a, .9, 1, big.sub(0, 0, n, n))]), side=s)


d = store('gesu_core')
for s in FACES: crystal_wall(d, s)


def rings(f, n, out):
    for i in range(n):
        q = 3.4 + (n - i) * 1.4
        ring(f, 16, 16, 0, q, 'graphite', 5 if i % 2 == 0 else 2)
    ring(f, 16, 16, 0, 3.6, 'graphite', 1)
    ring(f, 16, 16, 0, 2.8, 'brass' if out else 'steel', 5 if out else 3)


for id, n, out in (('gesu_input_iv', 4, False), ('gesu_output_iv', 4, True), ('gesu_output_luv', 5, True)):
    d = store(id)
    for s in FACES:
        f = d.draw(s)
        f.a[:] = HULLS['advanced']['front']().a
        for x, y in ((4, 4), (23, 4), (4, 23), (23, 23)):
            slot_(f, x, y, 5, 5, 'alloy', ('violet', 3))
            f.rect(x, y, x + 5, y + 1, ('violet', 5)).rect(x + 1, y + 1, x + 3, y + 2, ('violet', 7)).rect(x, y + 4, x + 5, y + 5, ('violet', 1))
        rings(f, n, out)
d = store('gesu_induction_port')
for s in FACES:
    d.draw(s).a[:] = HULLS['advanced']['front']().a
    view(d, 3, 3, 13, 13, 1.6, round_(20), side=s)
    d.fix(*on_side(s, [nbox(3, 3, 13, 13, 1, 1.1, disc(20, lambda r, a, x, y: None if r > 1 else ('copper', 6 if int(r * 10) % 2 else 3) if r > .48 else ('green', 7) if r < .22 else ('green', 5)))]), side=s)

# ------------------------------------------------------------------------------------------------ large matter fabricator
def fab(id): return machine(id, 'advanced', (), '')


d = fab('large_fabricator_core')
for s in FACES:
    d.draw(s).a[:] = HULLS['advanced']['front']().a
    view(d, 3, 3, 13, 13, 2.4, round_(20), side=s)
    d.fix(*on_side(s, [nbox(3, 3, 13, 13, 1.8, 1.9, disc(20, lambda r, a, x, y: ('violet', 8) if r < .2 else ('violet', 6) if r < .42 else ('violet', 4) if r < .64 else ('violet', 2))),
                       nbox(3, 3, 13, 13, .8, .9, disc(20, lambda r, a, x, y: ('steel', 6 if x + y < 19 else 4) if .8 < r <= 1 and (a * 6) % 1 < .7 else None))]), side=s)
d = fab('large_fabricator_input_iv')
for s in FACES:
    d.draw(s).a[:] = HULLS['advanced']['front']().a
    rings(d.draw(s), 4, False)
d = fab('large_fabricator_scrap')
for s in FACES:
    d.draw(s).a[:] = HULLS['advanced']['front']().a
    view(d, 3, 4, 13, 12, 3, side=s)
    for v, k in ((4.4, 0), (8.2, 1)):
        t = Sheet(20, 7)
        for x in range(20):
            on = (x // 4 + k) % 2
            t.rect(x, 0, x + 1, 7, ('steel', 6 if on else 3) if x % 4 != 3 else ('graphite', 0)).put(x, 0, ('steel', 8 if on else 5) if x % 4 != 3 else ('graphite', 0)).put(x, 6, ('steel', 2))
        d.fix(*on_side(s, [nbox(3, v, 13, v + 3.4, 1.4 + k * .4, 3, {'north': t, 'up': solid(('steel', 6)), 'down': solid(('steel', 2))})]), side=s)
d = fab('large_fabricator_tank')
for s in FACES:
    d.draw(s).a[:] = HULLS['advanced']['front']().a
    view(d, 4.5, 2.5, 11.5, 13.5, 2, capsule(14, 22, 4), side=s)
    d.fix(*on_side(s, [nbox(4.5, 5.5, 11.5, 13.5, 1.2, 1.3, pool('violet', 14, 16)), *[nbar(9.5, v, 11.5, v + .5, .6, .8, 'steel', 6, sides=('north',)) for v in (4.5, 6.5, 8.5, 10.5)]]), side=s)

# ------------------------------------------------------------------------------------------------ oil rig
def rig(id, hull='basic', states=('facing6',), on=''): return machine(id, hull, states, on, 'oilrig/block_')


d = rig('oil_rig_base', states=())
for s in FACES:
    f = d.draw(s)
    f.a[:] = quarters('steel', 3).a
for id, hull, m in (('oil_rig_core', 'basic', 'steel'), ('dimension_oil_rig_core', 'advanced', 'violet')):
    d = rig(id, hull)
    for s in FACES:
        d.draw(s).a[:] = HULLS[hull]['front']().a
        view(d, 3, 3, 13, 13, 3, round_(20), side=s)
        d.fix(*on_side(s, [nbox(3, 3, 13, 13, 1.6, 1.7, disc(20, lambda r, a, x, y: (m, 7) if r < .16 else ('graphite', 1) if r < .26 else (m, 6 if (a * 3 + r * .8) % 1 < .24 else 4) if (a * 3 + r * .8) % 1 < .5 else (m, 2) if r > .9 else ('graphite', 1)))]), side=s)
d = rig('oil_rig_input')
for s in FACES:
    d.draw(s).a[:] = HULLS['basic']['front']().a
    rings(d.draw(s), 3, False)
d = rig('oil_rig_output')
for s in SIDES:
    d.draw(s).a[:] = HULLS['basic']['front']().a
    view(d, 4.5, 2.5, 11.5, 13.5, 2, capsule(14, 22, 4), side=s)
    d.fix(*on_side(s, [nbox(4.5, 6, 11.5, 13.5, 1.2, 1.3, pool('oil', 14, 15)), *[nbar(9.5, v, 11.5, v + .5, .6, .8, 'steel', 6, sides=('north',)) for v in (4.5, 6.5, 8.5, 10.5)]]), side=s)
d = rig('oil_rig_panel', states=('facing4', 'lit'), on='_on')
for s in SIDES:
    for up in (False, True):
        f = d.draw(s) if not up else d.on.setdefault(s, d.faces[s].copy())
        f.a[:] = HULLS['basic']['front']().a
        f.rect(4, 4, 28, 18, ('graphite', 3)).rect(4, 17, 28, 18, ('iron', 8)).rect(5, 5, 27, 17, ('green', 0))
        for x in range(5, 27):
            h = 3 + (x * 5 + x * x) % 7
            f.rect(x, 17 - (h if up else 1), x + 1, 17, ('green', 4 if up else 1)).put(x, 17 - (h if up else 1), ('green', 7 if up else 2))
        for i in range(4):
            f.rect(5 + i * 6, 21, 9 + i * 6, 25, ('graphite', 2)).rect(5 + i * 6, 21, 8 + i * 6, 24, ('red' if i == 0 and not up else 'green' if i == 0 else 'graphite', 5))

# ------------------------------------------------------------------------------------------------ trade terminal, wireless node
d = machine('trade_terminal', 'basic', ('facing4',), '')
view(d, 2, 2.5, 14, 10, 1, rim=('graphite', 4, 2))
rows = Sheet(24, 15, ('cyan', 0))
for i in range(4):
    rows.rect(2, 2 + i * 3, 4, 4 + i * 3, ('cyan', 5)).rect(6, 2 + i * 3, 14 - i % 2 * 3, 3 + i * 3, ('cyan', 4)).rect(17, 2 + i * 3, 22, 3 + i * 3, ('green', 5) if i % 3 else ('red', 5))
d.fix(nbox(2, 2.5, 14, 10, .7, .8, rows))
f = d.draw()
f.rect(6, 23, 18, 25, ('graphite', 1)).rect(6, 25, 18, 26, ('iron', 8))
for i in range(2): f.rect(21 + i * 3, 22, 23 + i * 3, 25, ('graphite', 2)).rect(21 + i * 3, 22, 22 + i * 3, 24, ('graphite', 6))
louvres(d)

d = machine('wireless_power_transmission_node', 'advanced', ('facing4', 'lit'), '_on', 'wiring/block_')
for s in FACES:
    if s in SIDES: d.draw(s).a[:] = HULLS['advanced']['front']().a
    view(d, 3, 3, 13, 13, 1.6, round_(20), side=s)
    f = d.draw(s)
    for up in (False, True):
        m = 'cyan' if up else 'copper'
        p = disc(18, lambda r, a, x, y: None if r > 1 else (m, 6 if int(r * 10) % 2 else 3) if r > .48 else ('cyan', 7) if up and r < .3 else ('steel', 6 if r < .22 else 3))
        q = f if not up else d.on.setdefault(s, f.copy())
        q.paste(p, 7, 7)

# ------------------------------------------------------------------------------------------------ skins
G = 'block/generator/'


def panel_side(m, k, foot, low=True):
    """The base of a solar panel: 32 texels wide, `foot` rows of plate, below them the plain metal of the rails."""
    s = Sheet(32, 32, ('steel', 5))
    for y in range(foot, 32): s.rect(0, y, 32, y + 1, ('steel', (7, 6, 5, 3)[(y - foot) % 4]))
    s.bevel(0, 0, 32, foot, 'iron', 3).rect(1, 1, 31, foot - 1, ('iron', 2)).plate(2, 2, 30, foot - 2, 'iron', 6, .25, gloss=.8)
    c = foot // 2
    for x in (5, 24):
        s.rect(x - 1, 5, x + 4, foot - 5, ('iron', 3)).rect(x - 1, foot - 6, x + 4, foot - 5, ('iron', 8)).rect(x, 6, x + 3, foot - 6, (m, k))
        for y in range(7, foot - 6, 2): s.rect(x, y, x + 3, y + 1, (m, k - 2))
        s.rect(x, 6, x + 1, foot - 6, (m, k + 1))
    ring(s, 16, c, 0, 5, 'graphite', 3)
    ring(s, 16, c, 0, 3.8, 'graphite', 1)
    ring(s, 16, c, 0, 2.6, 'brass', 5)
    return s


def metal_strip(m='steel', b=5):
    """Any part of it looks like a rolled bar."""
    s = Sheet(32, 32)
    for y in range(32):
        for x in range(32):
            s.put(x, y, (m, b + (1 if (x + y) % 4 == 0 else 0) - (1 if (x + y) % 4 == 3 else 0)))
    return s


SKINS['block/casing/generator_bottom'] = lid()
for n, m, k, foot in (('block_solar_generator_side', 'graphite', 4, 32), ('solar_side_red', 'red', 5, 24), ('solar_side_yellow', 'yellow', 5, 24), ('block_hybrid_solar_panel_west_east', 'yellow', 5, 24),
                      ('block_photon_resonance_solar_generator_north_south', 'yellow', 5, 24), ('block_ultimate_hybrid_solar_panel_side', 'cyan', 5, 28), ('block_ultimate_hybrid_solar_panel_west_east', 'cyan', 5, 28),
                      ('block_ultimate_photon_resonance_solar_generator_north_south', 'cyan', 5, 28), ('block_ultimate_photon_resonance_solar_generator_west_east', 'cyan', 5, 28)):
    s = panel_side(m, k, foot)
    if foot == 32:      # this one is shown from its fifth row
        s = Sheet(32, 32, ('steel', 5)).paste(panel_side(m, k, 28).sub(0, 0, 32, 28), 0, 4)
    SKINS[G + n] = s
for n in ('block_solar_generator_up_2', 'solar_panel_end', 'hybrid_solar_end'):
    SKINS[G + n] = quarters('graphite', 4)
for n in ('block_solar_generator_side_2', 'block_advanced_solar_panel_except_up', 'block_hybrid_solar_panel_all', 'block_mets_advanced_solar_generator_all', 'photon_resonance_trim', 'block_ultimate_hybrid_solar_panel_all'):
    SKINS[G + n] = metal_strip()

# the interface to other grids: copper where the foreign cable is, brass where power leaves; the bars tell the limit
E = 'block/energy_converter/energy_converter_'
LIMIT = {0: 'graphite', 1: 'red', 2: 'yellow', 3: 'cyan'}


def interface(front_, limit, out):
    s = front()
    m = LIMIT[limit]
    for x0, y0, x1, y1 in ((10, 4, 22, 7), (10, 25, 22, 28), (4, 10, 7, 22), (25, 10, 28, 22)):
        s.rect(x0 - 1, y0 - 1, x1 + 1, y1 + 1, ('iron', 3)).rect(x0 - 1, y1, x1 + 1, y1 + 1, ('iron', 8)).rect(x0, y0, x1, y1, (m, 5 if out else 2)).rect(x0, y0, x1, y0 + 1, (m, 7 if out else 3))
    if front_:
        s.rect(9, 9, 23, 23, ('graphite', 2)).rect(9, 22, 23, 23, ('iron', 8)).plate(11, 11, 21, 21, 'copper', 5, .3)
    else:
        ring(s, 16, 16, 0, 6, 'graphite', 3)
    ring(s, 16, 16, 0, 4.4, 'graphite', 1)
    ring(s, 16, 16, 0, 3, 'brass' if out else 'steel', 5 if out else 3)
    return s


for i in range(4):
    SKINS[E + ('north' if i == 3 else f'fe_eu_{i}_north')] = interface(True, i, True)
    SKINS[E + f'fe_to_eu_{i}_north'] = interface(True, i, False)
    SKINS[E + f'fe_eu_{i}_except_north'] = interface(False, i, True)
    if i: SKINS[E + ('except_north' if i == 3 else f'eu_to_fe_{i}_except_north')] = interface(False, i, False)
