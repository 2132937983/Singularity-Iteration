"""
PROJECT BASTION II: a base on the grid of the game, for the offline light of the game (tools/bastion/src/Hall.java).
python3 tools/lattice/plan.py OUT.json [plain] [open]

The chamber: eight sides. Straight walls stand in the row 14, slanted ones on x + z = 20, columns at 5.5 / 14.5: the ends of the walls meet the columns to the pixel.
"""
import json, math, sys

R2 = math.sqrt(2)
SIZE = dict(walk=(4, 2, 2), walk_lit=(4, 2, 2), walk_turn=(1, 2, 1), spot=(1, 1, 1), cradle=(3, 4, 3), beam=(4, 1, 1), beam_lit=(4, 1, 1), corner_base=(3, 2, 3), corner_mid=(3, 4, 3), corner_lit=(3, 4, 3), anchor=(1, 1, 1))
FINE = {'cradle', 'walk_turn', 'corner_base', 'corner_mid', 'corner_lit', 'anchor'}


def foot(name, turn):
    """Where the middle of the foot lies in the box of the module (Kit.layout)."""
    w, h, d = SIZE.get(name, (4, 4, 1))
    if name in FINE: return w / 2, d / 2
    if turn % 2 == 0: return (d / 2, w / 2) if turn % 4 == 2 else (w / 2, d / 2)
    n = max(1, round(w / R2)); return n / 2 + d // 2, n / 2 + d // 2


def chamber(top=22, roof=True):
    mods, things, blocks, lights = [], [], [], [[.5, .5, .5, 13], [-.5, .5, -.5, 13]]
    def put(name, cx, y, cz, turn):
        fx, fz = foot(name, turn); x, z = cx - fx, cz - fz
        assert abs(x - round(x)) < 1e-6 and abs(z - round(z)) < 1e-6, (name, cx, cz, turn)
        mods.append([name, round(x), y, round(z), turn])
    def spin(k, x, z):                                           # the plan is drawn for the side +z and the corner next to it, then turned by quarters
        for _ in range(k): x, z = z, -x
        return x, z
    def inside(x, z): a, b = abs(x + .5), abs(z + .5); return a < 15 and b < 15 and a + b < 20.5
    for x in range(-18, 18):                                     # plain blocks behind, runs along z
        run = None
        for z in range(-18, 19):
            full = z < 18 and not inside(x, z)
            if full and run is None: run = z
            if not full and run is not None: blocks.append([x, 0, run, x + 1, top, z, 'stone']); run = None
    for q in range(4):
        for c in ((5.5, 14.5), (14.5, 5.5)): x, z = spin(q, *c); blocks.append([int(x - 1.5), 0, int(z - 1.5), int(x + 1.5), top, int(z + 1.5), 'air'])
    blocks.append([-18, -2, -18, 18, 0, 18, '~deck_light'])
    if roof: blocks.append([-18, top, -18, 18, top + 1, 18, '~hull_dark'])
    for x in range(-10, 10):
        for z in range(-10, 10):
            if math.hypot(x + .5, z + .5) < 9.4: blocks.append([x, -2, z, x + 1, 0, z + 1, 'air'])
    blocks.append([-18, -6, -18, 18, -5, 18, '~hull_dark'])
    for x in range(-18, 18):
        for z in range(-18, 18):
            if math.hypot(x + .5, z + .5) >= 9.4: blocks.append([x, -5, z, x + 1, -2, z + 1, '~hull_dark'])
    for q in range(4):
        t = q * 2
        for side in (0, 1):                                      # straight, then slanted
            for u in (0, 1):
                n = q * 4 + side * 2 + u
                x, z = ((-2, 2)[u], 14.5) if not side else ((8.5, 11.5)[u], (11.5, 8.5)[u])
                x, z = spin(q, x, z); turn = (4 + t + side) % 8
                low = 'wall_b' if side else 'wall_a'
                for y, m in ((0, 'wall_a'), (4, 'cells' if not side and q % 2 else low), (8, 'beam')): put(m, x, y, z, turn)
                for i in range(3): put('wall_r%d' % (-n % 4), x, 9 + i * 4, z, turn)
                put('beam', x, 21, z, turn)
                x, z = ((-2, 2)[u], 13) if not side else ((7.5, 10.5)[u], (10.5, 7.5)[u])
                x, z = spin(q, x, z); put('walk_lit', x, 8, z, turn)
                if roof:
                    x, z = ((-2.5, 2.5)[u], 10.5) if not side else ((6.5, 8.5)[u], (8.5, 6.5)[u])
                    x, z = spin(q, x, z); put('spot', x, 21, z, turn - turn % 2)
        for c in (0, 1):                                         # two columns for each quarter: at 22.5 and at 67.5
            x, z = spin(q, *((5.5, 14.5), (14.5, 5.5))[c]); turn = (q * 4 + 9 + c * 2) % 16
            for y, m in ((0, 'corner_base'), (2, 'corner_lit'), (6, 'corner_mid'), (10, 'corner_mid'), (14, 'corner_mid'), (18, 'corner_mid')): put(m, x, y, z, turn)
            x, z = spin(q, *((5.5, 12.5), (12.5, 5.5))[c]); put('walk_turn', x, 8, z, (q * 4 + 9 + c * 2) % 16)
    for k in range(8):
        a = k * 45; things.append(dict(m='drum', at=[0, 0, 0], yaw=a, fixed=1))
        if k not in (3, 4, 5):
            x, z = [math.floor(v * (7.5 if k % 2 == 0 else 8)) + .5 for v in (math.sin(math.radians(a)) + 1e-9, math.cos(math.radians(a)) + 1e-9)]; p = [x, 0, z]
            put('cradle', x, 0, z, (k + 4) % 8); things.append(dict(m=('suit_quantum', 'suit_nano')[k % 2], at=[p[0], .45, p[2]], yaw=a + 180, size=.9375))
    things.append(dict(m='lift', at=[0, .12, 0], fixed=1, lamp=[6, .86, .94, 1])); things.append(dict(m='ram', at=[0, 0, 0]))
    for a in range(16): things.append(dict(m='parapet', at=[math.sin(math.radians(a * 22.5)) * 9.72, -1.06, math.cos(math.radians(a * 22.5)) * 9.72], yaw=a * 22.5 + 180, size=.98, fixed=1))
    return mods, things, blocks, lights


CAMS = [
    dict(name='a', eye=[-5.2, 1.62, -12.2], at=[3.2, 3.4, 9], fov=70),
    dict(name='b', eye=[5.6, 1.62, 11.2], at=[11.5, 3.2, 6.2], fov=70),
    dict(name='c', eye=[0, 10.7, -12.4], at=[1.5, 6.5, 8], fov=78),
    dict(name='d', eye=[-1.2, 1.7, 2.2], at=[3.6, 1.9, 8.2], fov=62),
]

if __name__ == '__main__':
    mods, things, blocks, lights = chamber(roof='open' not in sys.argv)
    s = dict(w=960, h=600, ss=2, lo=[-19, -7, -19], hi=[19, 26, 19], day=1, blocks=blocks, modules=mods, things=things, lights=lights, frames=[dict(cam=c, name=c['name']) for c in CAMS])
    if 'plain' in sys.argv: s['plain'] = 1
    json.dump(s, open(sys.argv[1], 'w'))
    print(len(mods), 'modules')
