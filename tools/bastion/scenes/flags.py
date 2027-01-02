"""
PROJECT LATTICE: the five films. One base: the flagship of the mod with its plant, its yard and its people. The building, the machines, the cables, the suits and the tools are the files of the
mod; the lattice is its shader, its lines (Ink, AheadInk, GridInk), its timing (Entry), its places for words (TagLayout) and its own sentences (zh_cn.json); what flows through the cables is
settled by its engine. The numbers of the machines are set for the film, the camera is free, the letters are not those of the game. It is no picture of the game.

python3 tools/bastion/scenes/flags.py NAME [--at SECONDS ...] [--pair SECONDS ...] [--draft] [--from S] [--to S] [--wide 1920]        NAME: enter grid base gear whole
"""
import numpy as np
from plans import *
from grid import row, cables

HERE_ = os.path.dirname(os.path.abspath(__file__))
WORDS = json.load(open(os.path.join(ROOT, 'src/main/resources/assets/mio_icif/lang/zh_cn.json'), encoding='utf-8'))
def L(key, *a):
    """A sentence of the mod."""
    s = WORDS[key if key in WORDS else 'lattice.mio_icif.' + key]
    for i, x in enumerate(a): s = s.replace('%%%d$s' % (i + 1), str(x))
    for x in a: s = s.replace('%s', str(x), 1)
    return s.replace('%%', '%')
NOTE = '离线画面 · 正式模型、着色器、画线与文字 · 不是游戏录像'
glide = lambda x: go(x, 0, 1)
up_ = lambda q, d=.9: [q[0], q[1] + d, q[2]]


def fly(t, *keys):
    """((time, value), ...): through the values without stopping; still at the first and at the last."""
    if t <= keys[0][0]: return list(keys[0][1])
    if t >= keys[-1][0]: return list(keys[-1][1])
    T = [k[0] for k in keys]; P = [np.array(k[1], float) for k in keys]; n = len(keys)
    i = max(j for j in range(n - 1) if T[j] <= t)
    def slope(j): return np.zeros_like(P[0]) if j in (0, n - 1) else ((P[j + 1] - P[j]) / (T[j + 1] - T[j]) + (P[j] - P[j - 1]) / (T[j] - T[j - 1])) / 2
    h = T[i + 1] - T[i]; x = (t - T[i]) / h; a, b = P[i], P[i + 1]; m, q = slope(i) * h, slope(i + 1) * h
    return list(map(float, (2 * x ** 3 - 3 * x ** 2 + 1) * a + (x ** 3 - 2 * x ** 2 + x) * m + (3 * x ** 2 - 2 * x ** 3) * b + (x ** 3 - x ** 2) * q))


# ------------------------------------------------------------------------------------------------ the place
s = building('bastion_flagship', 1280, 720, suits=False, land=(-96, -100, 90, 100), ground='grass_block_top#8DB360')
s.fill(-43, 0, -36, -16, 1, -12, 'smooth_stone'); s.fill(-6, 0, 15, 6, 1, 100, 'smooth_stone'); s.fill(-43, 0, 20, -6, 1, 26, 'smooth_stone'); s.fill(-43, 0, -12, -37, 1, 20, 'smooth_stone')
s.d['note'] = NOTE
for x in range(-14, 14, 4): s.d['modules'].append(['beam_lit', x, 5, -37, 0])      # light for the plant
for x in range(-13, 14, 2): s.light(x, 3, -34, 14)      # blocks of light, as one puts them into a building of his own
P = 'mio_icif:block/'
p = s.p
BAYS = []
for m in p['modules']:
    if m[0] in ('cradle', 'dock'): a = math.radians(45 * m[4]); w = p['bays'][m[0]]['w'] / 2; BAYS.append((m[0], (m[1] + w, m[2] + .45, m[3] + w), 45 * m[4]))
CRADLES, DOCKS = [b for b in BAYS if b[0] == 'cradle'], [b for b in BAYS if b[0] == 'dock']
SUIT = {'quantum': '量子套装', 'nano': '纳米套装', 'eclipse': '日蚀套装'}
WEARS = [SUITS[i % 3] for i in range(len(BAYS))]
MODS = lambda k: [m for m in p['modules'] if m[0] == k]
def mid(m): c = p['mids']['%s/%d' % (m[0], m[4])]; return [m[1] + c[0], m[2], m[3] + c[1]], c[2]
SKY, GATES, DOORS, LANDS = MODS('sky'), MODS('gate'), MODS('door'), MODS('landing')
INNER, OUTER = [m for m in GATES if m[3] == 0][0], [m for m in GATES if m[3] == 14][0]
LIFT = mid(LANDS[0])[0]

ROW = ['furnace_elc', 'compressor_elc', 'extractor_elc', 'metal_former', 'recycler_elc', 'centrifuge_elc', 'washer_elc', 'induction_elc']
NAMES = ['电炉', '压缩机', '提取机', '金属成型机', '回收机', '热能离心机', '洗矿机', '感应炉']
T = {   # what stands in the plant: model without _on, its block, where its front looks, its name
    'g1': ('generator/block_nuclear_reactor_generator', (-13, 1, -36), 0, '核反应堆发电机'), 'g2': ('generator/block_geo_generator', (-11, 1, -36), 0, '地热发电机'), 'mfsu': ('wiring/block_mfsu', (-9, 1, -36), 0, 'MFSU'),
    't1': ('wiring/transformer_lv_mv', (-6, 1, -36), 90, '低压–中压变压器'), 't2': ('wiring/transformer_lv_mv', (-6, 1, -35), 90, '低压–中压变压器'), 'armory': ('producer/block_armory', (0, 1, -28), 0, '武装库')}
for i, (r, n) in enumerate(zip(ROW, NAMES)): T['m%d' % i] = ('producer/block_' + r, (-3 + 2 * i, 1, -36), 0, n)
def there(k): return os.path.exists(os.path.join(ROOT, 'src/main/resources/assets/mio_icif/models/block', k + '.json'))
def known_mesh(ref): s.machine(P + ref, (0, -99, 0)); s.d['machines'].pop(); s.d['solid'].pop()
for k, (ref, at, yaw, n) in T.items():
    known_mesh(ref)
    if there(ref + '_on'): known_mesh(ref + '_on')
    s.d['solid'].append(list(map(float, at)))
def stands(k, on=True): ref, at, yaw, _ = T[k]; return [P + ref + ('_on' if on and there(ref + '_on') else ''), at[0] + .5, at[1], at[2] + .5, yaw + 180]

def way(*legs): return list(dict.fromkeys(c for l in legs for c in row(*l)))
ROWS = (-30, -26, -22, -18)
yard = [[(-38, 0, z), (-24, 0, z)] for z in ROWS] + [[(-24, 0, -30), (-24, 0, -18)], [(-24, 0, -24), (-17, 0, -24), (-17, -1, -24), (-17, -1, -36), (-14, -1, -36), (-14, 4, -36)]]
MAIN = way(*yard, [(-14, 4, -36), (-7, 4, -36), (-7, -1, -36), (-7, -1, -30), (0, -1, -30), (0, -1, -28), (0, 0, -28)], [(-13, 4, -36), (-13, 2, -36)], [(-11, 4, -36), (-11, 2, -36)], [(-9, 4, -36), (-9, 2, -36)], [(-7, 1, -36), (-7, 1, -35)])
LOW = way([(-5, 1, -35), (-5, 1, -36), (-4, 1, -36), (-4, 2, -36), (11, 2, -36)])
taken = {v[1] for v in T.values()}
cables(s, 'block_iron_cable_3', [c for c in MAIN if c[1] > 0], taken | {(-7, 0, -36), (-14, 0, -36)})
cables(s, 'block_cable_1', LOW, taken)
PANELS = [(x, 1, z) for z in ROWS for x in range(-38, -26)]
for q in PANELS: s.machine(P + 'generator/block_quantum_solar_panel', q)
STORES = [(-21, 1, z) for z in (-25, -23)]
for q in STORES: s.machine(P + 'wiring/block_mfsu', q, 90)
for x in (-2, -1, 0, 1): s.machine(P + ('wiring/block_energy_terminal' if x in (-1, 0) else 'producer/block_trade_terminal'), (x, 9, -31), 180)      # the desk of the command room
SIDE = [[-21, 0, -24, 900, 0, 1, 0]]

def grid(t, low, feeds=1, dim=(), quiet=1):
    """What flows now: the engine of the mod settles it. low: EU a tick that each machine of the row asks for."""
    need = [[T['m%d' % i][1][0], 2, -36, q, 0, -1, 0] for i, q in enumerate(low) if q > 0]
    took = min(128 * feeds, sum(low)) + .01
    main = dict(packet=512, cables=MAIN, sources=[[x, 0, z, 64 if quiet else 64, 0, 1, 0] for x, _, z in PANELS[::3]] + [[-13, 2, -36, 512, 0, -1, 0], [-11, 2, -36, 160, 0, -1, 0]],
        loads=[[-9, 2, -36, 420, 0, -1, 0], [0, 0, -28, 512, 0, 1, 0], [-7, 1, -36, took / feeds, 1, 0, 0]] + ([[-7, 1, -35, took / feeds, 1, 0, 0]] if feeds > 1 else []))
    lv = dict(packet=32, cables=LOW, sources=[[-5, 1, -36, 128, -1, 0, 0]] + ([[-5, 1, -35, 128, -1, 0, 0]] if feeds > 1 else []), loads=need)
    return dict(clock=t, quiet=1, lines=[{**l, **(dict(dim=1) if i in dim else {})} for i, l in enumerate((main, lv))])


# ------------------------------------------------------------------------------------------------ what stands still, and what may move
def leaves(sky=0, inner=0, outer=0, doors=(0, 0, 0, 0)):
    l = [(m, sky) for m in SKY] + [(INNER, inner), (OUTER, outer)] + list(zip(DOORS, doors))
    return [dict(k=m[0], at=mid(m)[0], yaw=mid(m)[1], open=o) for m, o in l]
def deck(y): return dict(k='landing', at=[LIFT[0], y - 1, LIFT[2]], yaw=mid(LANDS[0])[1], only='move_p', lit=[LIFT[0], y + .5, LIFT[2]])
def dock(i, yoke=1.0, jaws=0.0, into=None):
    _, at, yaw = DOCKS[i]
    s.thing('dock', (at[0], at[1] - .45, at[2]), yaw, {'move_y': [0, 0, yoke * 4.5], 'move_l': [-jaws * 4, 0, 0], 'move_r': [jaws * 4, 0, 0]}, into=into, only='move_y,move_l,move_r')

def gaze(t, a, b):
    """He looks at it from a to b: how far the words are open, how long he still has to look for more, and how far what belongs to it has come out."""
    if not a <= t < b: return None
    return dict(on=1, open=min(1, (t - a) / .2), dwell=(t - a) / 1.5 if t - a < 1.5 else 1, deep=glide((t - a - 1.5) / .5), stage=2 if t - a > 1.5 else 1 if t - a > .45 else 0)
def plate(at, words, lo=(-.5, 0, -.5), hi=(.5, 1, .5), **k): return dict(at=list(at), lo=list(lo), hi=list(hi), words=words, **k)
def block(k, *words, **q): x, y, z = T[k][1]; return plate([x + .5, y, z + .5], [T[k][3], *words], key=k, **q)
def own(i, state, **q):
    kind, at, yaw = BAYS[i]
    return dict(at=list(at), turn=yaw, lo=[-.52, 0, -.34], hi=[.52, 1.95, .34], words=[SUIT[WEARS[i]], state], key='bay%d' % i, **q)
def spot(key, at, *words, **q): return dict(key=key, at=list(at), lo=[-.1, 0, -.1], hi=[.1, .1, .1], crowd=1, words=list(words), **q)
def centre(k): x, y, z = T[k][1]; return [x + .5, y + .5, z + .5]
mids = lambda c: [[x + .5, y + .5, z + .5] for x, y, z in c]

KNOWN = []
def box(a, b, keep=1, stop=0): return [*map(float, a), *map(float, b), keep, stop]
for b in BAYS: KNOWN.append(box([b[1][0] - 1.5, b[1][1] - .45, b[1][2] - 1.5], [b[1][0] + 1.5, b[1][1] + 2.55, b[1][2] + 1.5]))
for m in MODS('gear_wall'): c = mid(m)[0]; KNOWN.append(box([c[0] - 2, 1, c[2] - 2] if m[4] % 2 else [c[0] - .5, 1, c[2] - 2], [c[0] + 2, 5, c[2] + 2] if m[4] % 2 else [c[0] + .5, 5, c[2] + 2]))
for q in PANELS + STORES: KNOWN.append(box(q, [q[0] + 1, q[1] + 1, q[2] + 1]))
def known(stop=(), no=()): return KNOWN + [box(v[1], [v[1][0] + 1, v[1][1] + 1, v[1][2] + 1], 1, 1 if k in stop else 0) for k, v in T.items() if k not in no]


WALLS = [mid(m) for m in MODS('gear_wall')]
GEAR = [['electric_rifle:rifle', 'nano_saber:saber', 'iridium_drill:drill'], ['nano_saber:saber', 'quantum_saber:saber', 'tactical_rifle:rifle'], ['bow:bow', 'wrench:wrench', 'chainsaw:chainsaw'], ['advanced_rifle:rifle', 'quantum_saber:saber', 'plasma_gun:rifle']]
def walls(t, near=(), jobs=None, gone=()):
    """near: {wall: (from, to)}: somebody stands before it then, and its shutters are up. jobs: {wall: what is handed over}."""
    out = []
    for i, (c, yaw) in enumerate(WALLS):
        a, b = dict(near).get(i, (1e9, 1e9)); o = clip((t - a) / .6) - clip((t - b) / .6)
        g = [None if (i, k) in gone else n for k, n in enumerate(GEAR[i])]
        d = dict(at=[c[0], 1, c[2]], yaw=yaw, open=max(0, o), gear=g)
        if jobs and i in jobs: d['job'] = jobs[i]
        out.append(d)
    return out

def person(into, kind, at, yaw, arm=0, lean=0, head=0, turn=None, **k):
    """Somebody in a suit. arm: how far the right one is raised, degrees."""
    body = dict(upperarm_r=[-arm * .62, 0, 0], forearm_r=[-arm * .5, 0, 0], upperarm_l=[-4, 0, -5], forearm_l=[-10, 0, 0], head=[0, head, 0], chest=[lean, 0, 0])
    more = [round(float(c), 2) for c in turn] if turn else None
    w = s.thing('player', at, yaw, into=into, size=S, free=1, body=body, **(dict(turn=more) if turn else {}))
    o = s.thing('suit_' + kind, at, yaw, into=into, size=S, free=1, body=body, **k)
    if turn: o['turn'] = more
    return o

def along(points, k):
    """A place on a smooth way, and where it leads; k 0..1."""
    q = lambda x: np.array(fly(x, *[(i / (len(points) - 1), p) for i, p in enumerate(points)]))
    a, b = q(clip(k - .004)), q(clip(k + .004)); return q(clip(k)), (b - a) / (np.linalg.norm(b - a) or 1)

def flies(into, i, points, k, upright):
    """A Wingman on his way: he leans into it. upright 0..1: as he stands in his dock."""
    at, d = along(points, k); _, _, yaw = BAYS[i]; w = glide(upright)
    flat = math.hypot(d[0], d[2]); to = math.degrees(math.atan2(d[0], d[2])) if flat > .05 else yaw
    to = yaw + ((to - yaw + 180) % 360 - 180) * (1 - w)
    person(into, WEARS[i], at, to, turn=[(1 - w) * min(62, 75 * flat), to, 0])
    return at


class Film:
    """frame(t): dict(eye, at, fov, label, suits: {bay: None or (at, yaw, more)}, on: {machine: bool}, no: machines that are not there, leaves, lift, sight, things(put list), docks, gear)."""
    def __init__(self, name, secs, frame): self.name, self.secs, self.frame = name, secs, frame

    def one(self, name, t, plain=False):
        q = self.frame(t); l = []
        if plain: q.pop('sight', 0); q.pop('label', 0)
        moved = q.get('suits', {})
        for i, (kind, at, yaw) in enumerate(BAYS):
            if moved.get(i, 0) is None: continue
            s.suit(WEARS[i], at, yaw, into=l)
        for i in range(4): dock(i, *q.get('docks', {}).get(i, (1, 0)), into=l)
        if 'things' in q: n = len(l); q['things'](l); own_ = l[n:]
        else: own_ = []
        cam = dict(eye=list(map(float, q['eye'])), at=list(map(float, q['at'])), fov=q.get('fov', 72), top='6f9fe0', low='c9dbf2')
        if q.get('label'): cam['label'] = q['label']
        f = dict(name=name, cam=cam, things=l, leaves=leaves(**q.get('leaves', {})), parts=[deck(q.get('lift', 1))], machines=[stands(k, q.get('on', {}).get(k, True)) for k in T if k not in q.get('no', ('t2',))])
        f['gear'] = q.get('gear') or walls(t)
        if q.get('held'): f['held'] = q['held']
        if q.get('sight'):
            f['sight'] = dict(dict(marks=[], time=t), **q['sight'])
            if q.get('coloured') and own_ + q.get('held', []): f['sight']['colour'] = own_ + q.get('held', [])      # a Wingman keeps his colours wherever he is
        return f

    def stills(self, times, w=960, h=540):
        s.d.update(frames=[self.one('%s_%05.1f' % (self.name, t), t) for t in times], w=w, h=h, ss=2); s.d.pop('film', 0)
        return s.draw(self.name, os.path.join(OUT, 'show', 'flags'))

    def pairs(self, times, w=1600, h=900):
        """The same moment twice: as it is, and in the lattice."""
        s.d.update(frames=[self.one('pair_%s_%04.1f_%s' % (self.name, t, 'ab'[i]), t, i == 0) for t in times for i in (0, 1)], w=w, h=h, ss=2); s.d.pop('film', 0)
        return s.draw(self.name + '_pairs', os.path.join(OUT, 'show', 'flags'))

    def film(self, rate, w, h, a=0, b=None, ss=2, lead=45, piece=150):
        """In pieces: a long film does not fit the memory at once. Each one lays out the words of a second and a half before it, so that they stand where they stood."""
        d = os.path.join(OUT, 'films', self.name); shutil.rmtree(d, ignore_errors=True); os.makedirs(d)
        n0, n = int(a * rate), int(round((b or self.secs) * rate))
        for x in range(n0, n, piece):
            k = min(lead, x)
            s.d.update(frames=[self.one('%05d' % i, i / rate) for i in range(x - k, min(n, x + piece))], w=w, h=h, ss=ss, film=1, rate=rate, lead=k)
            s.draw(self.name, d)
        return d


# ------------------------------------------------------------------------------------------------ 1  into the digital world
SLOW = 4.0
def enter(t):
    eye = fly(t, (0, (-.6, 2.62, -.4)), (3, (-.5, 2.62, -2.2)), (14.5, (-1.2, 2.62, -5.4)), (17, (-2.6, 2.62, -19.6)), (18.6, (-5.7, 2.62, -23.6)), (20, (-10.2, 2.62, -28.2)), (21.6, (-6.5, 2.62, -31.0)), (23.2, (-.6, 2.62, -32.0)), (27.5, (.4, 2.62, -32.4)), (31, (-1.2, 2.62, -30.6)))
    at = fly(t, (0, (0, 8.2, -20)), (3, (0, 8.0, -20)), (14.5, (-.4, 6.6, -22)), (17, (-8.6, 2.6, -25.8)), (18.6, (-11, 2.5, -29)), (20, (-5.4, 2.6, -35)), (21.6, (-4.6, 2.4, -36.5)), (23.2, (3.2, 1.7, -36)), (27.5, (3.4, 1.7, -36)), (31, (1, 2.6, -36.5)))
    fov = fly(t, (0, (84,)), (14.5, (84,)), (20, (76,)), (23.2, (62,)), (27.5, (62,)), (31, (76,)))[0]
    OPEN, SHUT, AGAIN, END, LAST = 2.4, 6.4, 7.6, 7.6 + 1.9 * SLOW, 28.3
    clock = None
    if OPEN <= t < AGAIN: clock = dict(t=(t - OPEN) * 1000, first=1, shut=(SHUT - OPEN) * 1000)
    elif AGAIN <= t < END: clock = dict(t=(t - AGAIN) * 1000 / SLOW, first=1)
    elif t >= END: clock = dict(t=1900 + (t - END) * 1000, first=1, shut=1900 + (LAST - END) * 1000)
    label = '平时：一座普通的基地' if t < OPEN else '晶格视界：第一次打开用 1.6 秒，从眼睛向外扫过整座基地' if t < SHUT else '关上：0.32 秒，世界原样回来' if t < AGAIN else '放慢 4 倍：每个方块先报出坐标，再立起轮廓' if t < END \
        else '认得的东西保留颜色，写着名字和状态' if t < 17.2 else '墙里和地下的线路也看得见' if t < 22.6 else '看着一台机器：先是读数，再是原因和能做的事' if t < 25.9 else '右键：让它工作' if t < LAST else '关上：机器还在转，世界是原来的样子'
    work = t >= 26.0; g = gaze(t, 22.9, LAST)
    low = [32, 32, 32, 32 if work else 0, 32, 0, 0, 0]
    on = {'m%d' % i: q > 0 for i, q in enumerate(low)}
    marks = [own(i, '待命') for i in range(len(BAYS))] + [block('armory', '储电 62M / 100M EU', rank=2, charge=.62)]
    marks += [block('m%d' % i, L('state.running' if q > 0 else 'state.off'), rank=40 + i) for i, q in enumerate(low) if not (g and i == 3)]
    marks += [block('g1', L('state.running'), rank=30), block('mfsu', L('grid.fill', 63), rank=31, charge=.63), block('t1', L('state.passes'), rank=33)]
    if g:
        rows = [] if g['stage'] < 1 else [[L('progress'), '%d%%  ·  %d s' % (min(99, (t - 26) * 12), max(1, 9 - (t - 26))), 'text', clip((t - 26) * .12)], ['这条线路', L('line.fine', 5)]] if work else [['这条线路', L('line.fine', 4)], [L('row.task'), '铁锭 → 铁板']]
        if g['stage'] == 2: rows.append([L('act.use', L('act.off' if work else 'act.on')), None, 'white'])
        points = mids([(3, 2, -36), (-4, 2, -36), (-4, 1, -36)])
        marks.append(block('m3', L('act.did.on') if 0 <= t - 26 < 1.2 else L('state.running' if work else 'state.off'), *rows, rank=-1, **{k: g[k] for k in ('on', 'open', 'dwell')}))
        if g['deep'] > 0: marks.append(dict(at=centre('m3'), lo=[0, 0, 0], hi=[0, 0, 0], crowd=1, k=g['deep'], ties=[dict(points=[centre('m3')] + points + [centre('t1')], fed=1)]))
    door = track(t, (16.0, 0), (16.6, 1), (19.6, 1), (20.2, 0))
    sight = None if clock is None else dict(clock=clock, known=known(no=('t2',)), marks=marks, grid=grid(t, low), ahead=[dict(leaves=[DOORS[0][0], *DOORS[0][1:5]], gone=door, opens=t < 17)] if 16 < t < 16.6 or 19.6 < t < 20.2 else [])
    return dict(eye=eye, at=at, fov=fov, label=label, on=on, sight=sight, leaves=dict(doors=(door, 0, 0, 0), sky=.0))



# ------------------------------------------------------------------------------------------------ 2  why three machines stand still
ASK = [32, 32, 32, 24, 24, 32, 0, 0]                            # EU a tick; 176 together, one transformer passes 128
def power(t):
    OPEN, LOOK, TURN, PUT, AGAIN, LAST = 4.0, 7.2, 13.0, 18.0, 20.6, 25.6
    fixed = t >= PUT
    back = lambda i: PUT + .5 + .28 * i                          # they start again one after the other
    got = 128 / sum(ASK) if not fixed else 1
    SHORT = (0, 2, 5)                                            # which of them stand just now: each waits until it has enough
    stop = [i for i in SHORT if not fixed or t < back(SHORT.index(i))]
    on = {'m%d' % i: q > 0 and i not in stop for i, q in enumerate(ASK)}
    eye = fly(t, (0, (3.6, 2.62, -29.2)), (4, (3.0, 2.62, -29.9)), (7, (2.6, 2.62, -30.6)), (9, (1.6, 2.5, -32.2)), (11.4, (1.0, 2.5, -32.2)), (13.2, (-1.4, 2.55, -32.2)), (15.2, (-3.0, 2.6, -32.2)), (19.4, (-3.4, 2.7, -31.6)), (21.6, (.6, 2.62, -30.6)), (27.5, (2.6, 2.62, -29.6)))
    at = fly(t, (0, (2.0, 2.0, -36.5)), (4, (1.4, 2.1, -36.5)), (7, (1.0, 2.1, -36.5)), (9, (1.3, 1.6, -36)), (11.4, (.6, 1.65, -36)), (13.2, (-3.6, 1.6, -36)), (15.2, (-5.2, 1.5, -35.6)), (19.4, (-4.8, 1.5, -35.6)), (21.6, (.8, 2.0, -36.4)), (27.5, (1.6, 2.1, -36.5)))
    fov = fly(t, (0, (70,)), (7, (70,)), (9, (60,)), (19.4, (60,)), (21.6, (70,)), (27.5, (70,)))[0]
    label = '平时：同一排机器，有三台停着' if t < OPEN else '打开晶格：红框是停住的，橙框是已经满载的' if t < LOOK else '看着停住的提取机：先说量到了什么' if t < LOOK + 1.9 else '再往上追：电从哪条路来，卡在哪里' if t < TURN \
        else '原因在这里：变压器满载，它后面的机器都在等' if t < PUT else '在旁边并一台：电流重新分配' if t < AGAIN else '都够用了' if t < LAST else '关上：三台机器都在转'
    clock = dict(t=(t - OPEN) * 1000, shut=(LAST - OPEN) * 1000) if t >= OPEN else None
    a, b, c = gaze(t, LOOK, TURN), gaze(t, TURN + .5, PUT + 1.2), gaze(t, AGAIN + .8, LAST)
    eu = lambda v: ('%.1f' % v).rstrip('0').rstrip('.')
    marks = [block('m%d' % i, L('state.running' if on['m%d' % i] else 'state.blocked' if q else 'state.off'), rank=40 + i if i not in stop else 10 + i, **(dict(stop=1) if i in stop else {})) for i, q in enumerate(ASK) if not ((a and i == 2) or (c and i == 2))]
    full = not fixed
    if not b: marks.append(block('t1', L('grid.full') if full else L('state.passes'), rank=8, **(dict(narrow=1) if full else {})))
    if fixed: marks.append(block('t2', L('state.passes'), rank=9))
    marks.append(block('mfsu', L('grid.fill', 63), rank=60, charge=.63))
    if a:
        short = L('power.short', eu(32 * got), 32)
        rows = [] if a['stage'] < 1 else [['这条线路', L('line.short', 6, eu(sum(ASK) - 128))]]
        if a['stage'] == 2: rows += [[L('sure.confirmed') + '  ' + short, None, 'stop'], [L('sure.inferred') + '  ' + L('gui.mio_icif.power.reason.transformer_full'), None, 'stop'], [L('gui.mio_icif.power.hint.transformer_full'), None, 'quiet', -1, 8], [L('sure.confirmed') + '  ' + L('power.also', 2), None, 'text']]
        marks.append(block('m2', short if a['stage'] < 2 else L('state.blocked'), *rows, rank=-1, stop=1, **{k: a[k] for k in ('on', 'open', 'dwell')}))
        if a['deep'] > 0:
            k = a['deep']
            marks.append(dict(at=centre('m2'), lo=[0, 0, 0], hi=[0, 0, 0], crowd=1, k=k, ties=[dict(points=[centre('m2')] + mids([(1, 2, -36), (-4, 2, -36), (-4, 1, -36)]) + [centre('t1')], fed=1, blocked=1)]))
            marks.append(dict(at=centre('m2'), lo=[0, 0, 0], hi=[0, 0, 0], crowd=1, k=glide((t - LOOK - 2.1) / .5), ties=[dict(points=[centre('t1')] + mids([(-7, 1, -36), (-7, 4, -36), (-11, 4, -36), (-11, 2, -36)]) + [centre('g2')], fed=1)]))
            marks.append(dict(block('t1', L('cause')), key='cause', rank=1, on=1, narrow=1, open=k, outside=1))
    if b:
        load = 128 if full else sum(ASK) / 2
        rows = [] if b['stage'] < 1 else [[L('row.passes'), '%s / 128 EU/t' % eu(load), 'text', load / 128]]
        if b['stage'] == 2 and full: rows += [[L('sure.inferred') + '  ' + L('power.waiting', 3), None, 'stop'], [L('power.near.hint'), None, 'quiet', -1, 8]]
        marks.append(block('t1', L('state.passes'), *rows, rank=-1, **(dict(stop=1) if full else {}), **{k: b[k] for k in ('on', 'open', 'dwell')}))
    if c:
        rows = [] if c['stage'] < 1 else [[L('progress'), '%d%%  ·  %d s' % (20 + (t - AGAIN) * 11, 9 - (t - AGAIN)), 'text', .2 + (t - AGAIN) * .11], ['这条线路', L('line.fine', 6)]]
        marks.append(block('m2', L('state.running'), *rows, rank=-1, **{k: c[k] for k in ('on', 'open', 'dwell')}))
    sight = None if clock is None else dict(clock=clock, known=known(['m%d' % i for i in stop], no=() if fixed else ('t2',)), marks=marks, grid=grid(t, ASK, 2 if fixed else 1))
    return dict(eye=eye, at=at, fov=fov, label=label, on=on, sight=sight, no=() if fixed else ('t2',))



# ------------------------------------------------------------------------------------------------ 3  the base
OUT_ = 8                                                        # the Wingman who goes out and comes home: the dock at the front left
def sky_open(t, a, b): return clip((t - a) / 2.8) - clip((t - b) / 2.8)
def home_way(i):
    """Out of his dock and through the roof, and the way back."""
    f = BAYS[i][1]; y = math.radians(BAYS[i][2]); x, z = math.sin(y), math.cos(y); q = lambda d, u: [f[0] + d * x, f[1] + u, f[2] + d * z]
    return [list(f), q(1.5, .1), q(4.2, 2.6), [-.9, 21, -13.0], [.2, 28, -14.4], [3, 46, -14]], [[16, 46, -30], [5, 34, -19], [0, 26.5, -14.5], [-2.0, 20, -12.6], q(3.4, 1.8), q(1.3, .1), list(f)]
def base(t):
    foot = BAYS[OUT_][1]; gone, come = home_way(OUT_)
    CUT, GO, HOME = 39.0, (41.2, 44.0), (47.2, 51.0)
    FREE, SKY1, SKY2 = 40.4, 39.2, 52.2
    leaf = dict(outer=clip((t - 5.0) / 1.7) - clip((t - 11.2) / 1.7), inner=clip((t - 7.6) / 1.7) - clip((t - 14) / 1.7), doors=(0, 0, 0, clip((t - 22.4) / .6) - clip((t - 25.0) / .6)), sky=sky_open(t, SKY1, SKY2))
    high = track(t, (16.9, 1), (18.35, 9)) if t < 30 else 1
    if t < 29:
        ride = (8.9, high + 1.62, -13.6)
        eye = fly(t, (0, (30, 17, 46)), (4, (9, 6.5, 30)), (6.6, (.4, 2.9, 19.5)), (9.2, (0, 2.62, 8.5)), (11.6, (0, 2.62, -2.6)), (14.0, (1.6, 2.62, -6.5)), (16.6, (8.9, 2.62, -13.6))) if t < 16.6 else ride if t < 18.8 \
            else fly(t, (18.8, (8.9, 10.62, -13.6)), (20.0, (12.7, 10.62, -15.0)), (21.2, (12.3, 10.62, -19.6)), (22.6, (7.9, 10.62, -24.6)), (23.3, (8.9, 10.62, -25.9)), (24.3, (10.0, 10.62, -28.2)), (25.6, (7.4, 10.62, -32.6)), (27.2, (1.6, 10.62, -34.8)), (29, (0, 10.62, -34.0)))
        at = fly(t, (0, (0, 10, -10)), (4, (0, 6, 0)), (6.6, (0, 3.4, 6)), (9.2, (0, 3.6, -8)), (11.6, (0, 8.5, -20)), (14.0, (-1, 15, -17)), (16.6, (-3, 6.4, -18))) if t < 16.6 \
            else fly(t, (16.6, (-3, 6.4, -18)), (18.8, (-4, 9.2, -18)), (20.0, (6, 9.6, -28)), (21.2, (4, 10.0, -31)), (22.6, (13, 10.4, -31)), (23.3, (13.2, 10.4, -31.5)), (24.3, (7, 10.3, -37)), (25.6, (-4, 10.2, -33)), (27.2, (-.6, 9.8, -24)), (29, (0, 8.8, -18)))
        fov = fly(t, (0, (52,)), (4, (60,)), (9.2, (74,)), (11.6, (88,)), (18.8, (84,)), (29, (74,)))[0]
    elif t < 34:
        eye = fly(t, (29, (-7.6, 2.62, -12.2)), (34, (-10.9, 2.5, -15.7))); at = fly(t, (29, (-14.5, 2.9, -15.2)), (34, (-14.5, 2.55, -16.0))); fov = 62
    elif t < CUT:
        eye = fly(t, (34, (3.6, 2.62, -2.4)), (CUT, (2.4, 2.62, -4.6))); at = fly(t, (34, (-1.5, 7.4, -19)), (CUT, (-1.8, 8.4, -18))); fov = 86
    else:
        eye = fly(t, (CUT, (-.6, 10.62, -1.5)), (44, (.2, 10.62, -2.2)), (56, (.4, 10.62, -2.0)))
        at = fly(t, (CUT, (-8.3, 14.6, -5.6)), (41.4, (-7.6, 14.9, -6.2)), (42.6, (-4.0, 18.6, -9.5)), (44, (-.4, 27, -13.5)), (47.4, (-1.0, 23.5, -12.6)), (49.4, (-5.2, 16.6, -8.0)), (51.0, (-8.0, 14.3, -5.9)), (52.8, (-7.6, 14.0, -6.4)), (56, (-1.6, 9.0, -18))); fov = fly(t, (CUT, (62,)), (41.4, (62,)), (44, (78,)), (47.4, (78,)), (51, (62,)), (52.8, (64,)), (56, (84,)))[0]
    windows = ((34.8, 38.4, 0), (45.4, 53.0, 0))
    label = '外面：带天门的圆塔和长入口' if t < 5 else '主闸门认得主人，走近就开' if t < 9 else '穿过前厅，进到大厅' if t < 12.4 else '中央部署区，正上方就是天门' if t < 15.6 else '升降台：1.5 秒到栈桥' if t < 19 else '高层栈桥绕大厅一圈' if t < 23 else '指挥室：隔着观察窗看整座大厅' if t < 29 \
        else '器械壁：有人走近，卷帘就升起来' if t < 34 else '打开晶格：谁能出动，谁在充电，还要多久' if t < CUT else '出击：天门先开，僚机再离开停靠位' if t < 45 else '返航：路线、时间和落点提前画出来' if t < 51 else '落位：锁住，接着充电和修理' if t < 53 else '关上晶格'
    clock = next((dict(t=(t - a) * 1000, shut=(b - a) * 1000) for a, b, _ in windows if a <= t < b + .4), None)
    docks = {OUT_ - 6: (1 - clip((t - FREE) / .45), clip((t - FREE) / .45)) if t < HOME[1] else (clip((t - HOME[1] - .27) / .45), 1 - clip((t - HOME[1]) / .45))}
    def things(l):
        if GO[0] <= t < GO[1]: flies(l, OUT_, gone, ((t - GO[0]) / (GO[1] - GO[0])) ** 1.7, 1 - clip((t - GO[0] - .2) / .7))
        elif HOME[0] <= t < HOME[1]: k = (t - HOME[0]) / (HOME[1] - HOME[0]); flies(l, OUT_, come, 1 - (1 - k) ** 1.7, clip((k - .5) / .3))
        elif t < GO[0] or t >= HOME[1]: person(l, WEARS[OUT_], foot, BAYS[OUT_][2])
    sight = None
    if clock:
        sec = lambda v: '%d s' % max(1, math.ceil(v))
        S_ = lambda k: WORDS['armory.mio_icif.status.' + k]
        marks, ahead = [], []
        for i in range(len(BAYS)):
            if i == OUT_: continue
            left = {0: 46, 3: 78}.get(i, 0)
            marks.append(own(i, S_('charging') + ' · ' + sec(left - (t - 34.8)) if left else S_('ready'), charge=.62 + .006 * (t - 34.8) if i == 0 else .35 + .004 * (t - 34.8) if i == 3 else 1, rank=10 + i, **(dict(home=[.5, 1, -27.5], busy=(t * .5) % 1) if left else {})))
        marks.append(block('armory', L('sight.power', '62M', '100M'), rank=3, charge=.62))
        if t < GO[0]: marks.append(own(OUT_, S_('ready'), rank=2, charge=1))
        elif HOME[0] <= t < HOME[1]:
            k = 1 - (1 - (t - HOME[0]) / (HOME[1] - HOME[0])) ** 1.7; q = along(come, k)[0]
            marks.append(dict(at=list(q), lo=[-.5, 0, -.5], hi=[.5, 2, .5], words=[SUIT[WEARS[OUT_]], S_('going_home') + ' · ' + sec(HOME[1] - t)], key='out', rank=1))
            ahead.append(dict(way=[up_(along(come, k + (1 - k) * x / 16)[0]) for x in range(17)], stands=[*foot, -BAYS[OUT_][2]]))
        elif t >= HOME[1]: marks.append(own(OUT_, S_('charging') + ' · ' + sec(38 - (t - HOME[1])), rank=1, charge=.41 + .01 * (t - HOME[1])))
        if t >= SKY2: marks.append(spot('sky', up_(mid(SKY[1])[0], 1), '天门', L('ahead.shuts', sec(SKY2 + 2.8 - t)), rank=3)); ahead += [dict(leaves=m, gone=leaf['sky'], opens=False) for m in SKY]
        sight = dict(clock=clock, known=known(no=('t2',)), marks=marks, ahead=ahead)
    return dict(eye=eye, at=at, fov=fov, label=label, sight=sight, leaves=leaf, lift=high, suits={OUT_: None}, docks=docks, things=things, coloured=1, gear=walls(t, {1: (30.2, 99), 0: (30.0, 99)}))


# ------------------------------------------------------------------------------------------------ 4  one sword, from the day it is written down to the day another suit wants it
STAR = '晨星'
def palm(at, yaw, arm):
    """Where the right hand of somebody is whose arm is so far up: person(arm=...)."""
    y = math.radians(yaw); f, r = (math.sin(y), math.cos(y)), (-math.cos(y), math.sin(y)); a = math.radians(.62 * arm); b = a + math.radians(.5 * arm); k = S / 16
    ahead, up = 4 * math.sin(a) + 6.2 * math.sin(b), 22 - 4 * math.cos(a) - 6.2 * math.cos(b)
    return [at[0] + (f[0] * ahead + r[0] * 5.6) * k, at[1] + up * k, at[2] + (f[1] * ahead + r[1] * 5.6) * k]
def shelf(w, p, name, state, *rows, **q):
    """One place of a wall: what lies there."""
    c, yaw = WALLS[w]
    return dict(at=[c[0], 1 + 7 / 16 + p * 19 / 16, c[2]], turn=yaw, lo=[-1.5, 0, .05], hi=[1.5, .85, .5], words=[name, state, *rows], key='shelf%d%d' % (w, p), **q)
def lying(w, p, out=.9, shift=-.45):
    """Where a thing floats just before its place: x y z yaw pitch."""
    c, yaw = WALLS[w]; y = math.radians(yaw); f, r = (math.sin(y), math.cos(y)), (math.cos(y), -math.sin(y))
    return [c[0] + f[0] * out + r[0] * -shift, 1 + 7 / 16 + p * 19 / 16 + .3, c[2] + f[1] * out + r[1] * -shift, yaw + 90, 0]
def sails(points, k, a, b):
    """A thing by itself from a to b (x y z yaw pitch), its point ahead on the way."""
    at, d = along(points, k); to = math.degrees(math.atan2(-d[0], -d[2])); up = math.degrees(math.asin(max(-1, min(1, d[1])))); out = []
    near, far = 1 - glide(k / .3), glide((k - .62) / .38)
    for i, v in ((3, to), (4, up)):
        q = v + ((a[i] - v + 180) % 360 - 180) * near; q += ((b[i] - q + 180) % 360 - 180) * far; out.append(q)
    return [*map(float, at), *map(float, out)]
def gear(t):
    SWORD, PLAIN = 'quantum_saber:saber', 'nano_saber:saber'
    PUT, CARD, JOIN, FULL, SHUT1 = 3.0, 6.4, 11.4, 15.0, 17.6
    CALL, THERE = 19.6, 21.5
    YARD, AWAY, SEAT = 23.2, 26.4, 30.4
    WANT, LOOK2, SENT, LAST = 35.0, 38.6, 42.2, 46.4
    windows = ((CARD, SHUT1), (AWAY + .3, LAST))
    clock = next((dict(t=(t - a) * 1000, shut=(b - a) * 1000) for a, b in windows if a <= t < b + .4), None)
    label = '一把有名字的量子剑，主人把它交给器械壁' if t < PUT else '储存：小立方接住剑的八个角，送到架上（放慢 2 倍）' if t < PUT + 2.2 else '登记：它有了编号，这一格从此只等它' if t < 8.6 else '充电和修理：在原地进行，不用搬（时间加快）' if t < JOIN else '关联：潜行点一下，它就跟着“量子套装”走' if t < FULL else '整备完毕' if t < 18.0 \
        else '调取：人在大厅中央，剑自己飞过来' if t < THERE + .4 else '部署：带着它出门' if t < YARD + 3.2 and t >= YARD - .6 else '调取：到手' if t < YARD else '回来：那一格一直替它留着' if t < SEAT else '回收：点一下，回到原来那一格' if t < SEAT + 1.3 else '重新整备：补上用掉的电' if t < WANT \
        else '另一套战甲缺剑：系统只找普通的来顶' if t < LOOK2 else '有名字的这把更好，但它是珍贵的，不会被擅自拿走' if t < SENT else '送来的是普通的纳米剑，“%s”留在原位' % STAR if t < LAST else '关上晶格'
    W, Q = 1, 1; near = {}; jobs = {}; gone = set(); held = []; suits = {0: None}; people = []
    home = lying(W, Q)
    # where he stands, and what he sees
    if t < SHUT1 + .4:
        me, face = (-11.9, 1, -16.35), -90; arm = track(t, (PUT - 1.0, 42), (PUT - .2, 66), (PUT + 1.5, 66), (PUT + 2.6, 6))
        h = palm(me, face, arm); hand = [*h, face + 180, 62 - .8 * (arm - 42) if arm > 42 else 62]
        near[W] = (1.0, 99)
        if t < PUT: held.append(dict(what=SWORD, hand=hand)); gone.add((W, Q))
        elif t < PUT + 3.8: jobs[W] = dict(take=0, ticks=22, place=Q, t=(t - PUT) * 10, what=SWORD, hand=hand)
        third = t < CARD - .5
        if third: people.append(('quantum', me, face, arm))
        eye = fly(t, (0, (-9.2, 3.0, -21.4)), (5.9, (-10.6, 2.8, -20.3))) if third else fly(t, (5.9, (-10.6, 2.62, -15.4)), (18, (-10.9, 2.62, -15.8)))
        at = fly(t, (0, (-12.6, 2.1, -16.4)), (5.9, (-13.3, 2.2, -16.2))) if third else fly(t, (5.9, (-14.5, 2.2, -16.0)), (18, (-14.5, 2.1, -16.1))); fov = 60 if third else 66
    elif t < YARD:
        me, face = (1.6, 1, -12.6), -112; arm = track(t, (CALL - .2, 8), (CALL + 1.2, 62), (THERE, 62), (YARD, 46)); h = palm(me, face, arm); hand = [*h, face + 180, 50]
        way = [home[:3], [-12.2, 3.0, -16.3], [-7.4, 3.9, -15.4], [-2.2, 3.1, -13.6], h]
        near[W] = (CALL - .7, CALL + 1.0); gone.add((W, Q)) if t >= CALL else None
        if t >= CALL: held.append(dict(what=SWORD, hand=sails(way, glide((t - CALL) / (THERE - CALL)), home, hand) if t < THERE else hand))
        people.append(('quantum', me, face, arm)); eye = fly(t, (18, (-5.2, 2.9, -20.2)), (CALL, (-4.8, 2.9, -19.6)), (THERE + .3, (-2.0, 2.6, -16.8)), (YARD, (-1.6, 2.5, -16.4))); at = fly(t, (18, (-11.6, 2.7, -15.6)), (CALL + .5, (-9.0, 2.9, -15.0)), (CALL + 1.15, (-2.6, 2.7, -13.4)), (THERE, (.8, 2.2, -12.9)), (YARD, (1.2, 2.1, -12.8))); fov = 62
    elif t < AWAY:
        k = (t - YARD) / (AWAY - YARD); me, face = (0, 1, 15.5 + 5.6 * k), 0; step = math.sin(k * 15) * 24
        arm = 30; h = palm(me, face, arm); held.append(dict(what=SWORD, hand=[*h, 180, 34])); gone.add((W, Q))
        people.append(('quantum', me, face, arm, step)); eye = fly(t, (YARD, (-3.6, 2.0, 22.4)), (AWAY, (-3.0, 2.2, 25.0))); at = fly(t, (YARD, (-.2, 2.5, 15.5)), (AWAY, (-.1, 2.1, 21.2))); fov = 60
    else:
        eye = fly(t, (AWAY, (-10.2, 2.62, -14.6)), (WANT - .6, (-10.4, 2.62, -15.2)), (WANT + 1.0, (-9.0, 2.62, -15.8)), (LOOK2 - .4, (-9.0, 2.62, -16.0)), (LOOK2 + .7, (-10.2, 2.62, -15.5)), (49, (-10.0, 2.62, -15.2)))
        at = fly(t, (AWAY, (-14.5, 2.25, -15.9)), (WANT - .6, (-14.5, 2.15, -16.1)), (WANT + 1.0, (-8.4, 2.5, -21.2)), (LOOK2 - .4, (-8.4, 2.5, -21.2)), (LOOK2 + .7, (-14.5, 2.1, -16.1)), (49, (-14.5, 2.1, -16.0))); fov = 66
        near[W] = (AWAY - 1, 99)
        mine = [eye[0] - 1.0, eye[1] - .52, eye[2] - .62, 90, 26]      # the hand of who looks
        if t < SEAT: gone.add((W, Q))
        if t < SEAT: held.append(dict(what=SWORD, hand=mine))
        elif t < SEAT + 1.9: jobs[W] = dict(take=0, ticks=22, place=Q, t=(t - SEAT) * 20, what=SWORD, hand=mine)
        if SENT <= t < SENT + 1.7: jobs[W] = dict(take=1, ticks=18, place=0, t=(t - SENT) * 20, what=PLAIN, hand=mine)
        elif t >= SENT: gone.add((W, 0)); held.append(dict(what=PLAIN, hand=mine))
    def things(l):
        for kind, at_, yaw, a, *step in people:
            o = person(l, kind, at_, yaw, a)
            if step: v = step[0]; o['body'].update(thigh_r=[v, 0, 0], thigh_l=[-v, 0, 0], shin_r=[max(0, -v) * .9 + 6, 0, 0], shin_l=[max(0, v) * .9 + 6, 0, 0], upperarm_l=[v * .8, 0, -5])
    sight = None
    if clock:
        sec = lambda v: '%d s' % max(1, math.ceil(v)); G = lambda k, *a: L('sight.gear.' + k, *a); marks = []
        wall = '器械壁'; a = gaze(t, CARD + .8, SHUT1); pct = lambda c: L('charge', round(100 * c)) + ' · ' + L('sight.whole', 100)
        other = lambda p, n, c=1, **q: shelf(W, p, n, wall, charge=c, **q)
        tie = dict(home=[.5, 1, -27.5])
        if t < SHUT1 + .4:
            c = min(1, .34 + .66 * clip((t - CARD - .6) / (FULL - CARD - .6))); w = min(100, round(92 + 8 * clip((t - CARD - .6) / 4))); busy = round(100 * c) < 100
            rows = [] if not a or a['stage'] < 1 else [L('charge', round(100 * c)) + ' · ' + L('sight.whole', w) + (' · ' + G('ready_in', sec(96 * (1 - c))) if busy else '')]
            if a and a['stage'] >= 1:
                if t >= JOIN: rows += [G('suits', SUIT['quantum']), G('swap.this')]
                rows += [G('safe')]
                if t >= JOIN: rows += [[G('bring'), None, 'white'], G('step.leave', SUIT['quantum'])]
                else: rows += [[G('bring'), None, 'white'], G('step.join', SUIT['quantum'])]
            marks.append(shelf(W, Q, STAR, wall, *rows, rank=-1, charge=c, **(tie if busy else {}), **(dict(busy=(t * .4) % 1) if busy else {}), **({k: a[k] for k in ('on', 'open', 'dwell')} if a else {})))
        else:
            b = gaze(t, AWAY + .9, SEAT + .2) or gaze(t, SEAT + .7, WANT); d = gaze(t, WANT + 1.0, LOOK2 - .2); e = gaze(t, LOOK2 + .7, LAST); back = t >= SEAT + .9
            c = min(1, .58 + .30 * clip((t - SEAT - .9) / (WANT - SEAT - .9)) + .12 * clip((t - WANT) / 4)); busy = back and round(100 * c) < 100
            if not back:
                rows = [] if not b or b['stage'] < 1 else [G('with_you'), G('suits', SUIT['quantum']), G('swap.this'), [G('home'), None, 'white']]
                marks.append(shelf(W, Q, STAR, G('kept'), *rows, rank=-1, charge=.58, **({k: b[k] for k in ('on', 'open', 'dwell')} if b else {})))
            else:
                g = b or e; rows = [] if not g or g['stage'] < 1 else [L('charge', round(100 * c)) + ' · ' + L('sight.whole', 100) + (' · ' + G('ready_in', sec(96 * (1 - c))) if busy else ''), G('suits', SUIT['quantum']), [G('safe'), None, 'white' if e else 'quiet']]
                marks.append(shelf(W, Q, STAR, wall, *rows, rank=-1, charge=c, **(dict(tie, busy=(t * .4) % 1) if busy else {}), **({k: g[k] for k in ('on', 'open', 'dwell')} if g else {})))
            if t >= WANT:
                rows = [] if not d or d['stage'] < 1 else [L('charge', 100) + ' · ' + L('sight.whole', 100), L('sight.along', L('message.mio_icif.gear_wall.stands', '纳米剑', '量子剑')), [L('sight.call'), None, 'white']]
                marks.append(dict(own(2, WORDS['armory.mio_icif.status.ready'], charge=1, rank=1, **({k: d[k] for k in ('on', 'open', 'dwell')} if d else {})), **(dict(words=[SUIT['eclipse'], WORDS['armory.mio_icif.status.ready'], *rows]) if rows else {})))
        if t < SENT: marks.append(other(0, '纳米剑', rank=5))
        else: marks.append(shelf(W, 0, '纳米剑', G('kept'), rank=5))
        marks.append(other(2, WORDS['item.mio_icif.item_tool_tactical_laser_rifle'], rank=6))
        sight = dict(clock=clock, known=known(no=('t2',)), marks=marks)
    return dict(eye=eye, at=at, fov=fov, label=label, sight=sight, things=things, suits=suits, coloured=1, held=held, leaves=dict(outer=1 if YARD <= t < AWAY else 0), gear=walls(t, near, jobs, gone))


# ------------------------------------------------------------------------------------------------ 5  all of it, and one thing done in it
CALLED = 6                                                      # the Wingman who is called home: the dock at the back left
BUSY = [32, 32, 32, 24, 24, 32, 24, 24]
def whole(t):
    OPEN, LAST, IN, HALL = 5.0, 42.6, 12.6, 24.6
    LOOK, CALL, SKY1, HOME, SKY2 = 29.4, 32.4, 32.6, (34.8, 39.0), 40.0
    foot = BAYS[CALLED][1]; _, come = home_way(CALLED)
    leaf = dict(doors=(0, track(t, (20.4, 0), (21.0, 1), (23.8, 1), (24.4, 0)), 0, 0), sky=sky_open(t, SKY1, SKY2) if t < 46 else 0)
    if t < IN:
        eye = fly(t, (0, (-66, 25, 32)), (5, (-57, 19, 14)), (9, (-45, 11.5, -4)), (IN, (-31, 6.0, -13.5))); at = fly(t, (0, (-12, 7, -14)), (5, (-18, 5, -17)), (9, (-26, 1.5, -22)), (IN, (-17, .6, -29))); fov = fly(t, (0, (56,)), (IN, (68,)))[0]
    elif t < LAST + 3.0:
        eye = fly(t, (IN, (-12.4, 2.7, -30.4)), (16, (-6.2, 2.7, -31.0)), (19, (3.0, 2.62, -31.0)), (20.6, (8.0, 2.62, -30.2)), (21.8, (10.2, 2.62, -28.3)), (23.0, (6.4, 2.62, -24.0)), (24.6, (3.2, 2.62, -17.4)), (27.4, (3.4, 2.62, -6.6)), (LOOK, (3.0, 2.62, -6.4)), (HOME[0], (2.6, 2.62, -6.8)), (HOME[1], (1.6, 2.62, -8.0)), (LAST + 3.0, (3.2, 2.62, -4.0)))
        at = fly(t, (IN, (-11.2, 2.3, -36)), (16, (-5.0, 2.1, -36)), (19, (6.0, 1.9, -36.2)), (20.6, (10.6, 2.3, -31.5)), (21.8, (7.0, 2.5, -24.0)), (23.0, (-.5, 3.2, -17.0)), (24.6, (-4.0, 5.0, -11.0)), (27.4, (-1.0, 7.6, -20)), (LOOK, (-7.0, 13.0, -21.2)), (CALL, (-7.0, 13.2, -21.2)), (HOME[0], (-2.4, 20.5, -15.6)), (36.4, (-2.0, 20.0, -15.8)), (HOME[1], (-7.2, 13.6, -21.4)), (41, (-6.6, 12.6, -21.0)), (LAST + 3.0, (-.6, 8.0, -20)))
        fov = fly(t, (IN, (72,)), (19, (72,)), (23, (80,)), (27.4, (86,)), (LOOK, (52,)), (CALL, (52,)), (HOME[0], (80,)), (36.4, (80,)), (HOME[1], (56,)), (41, (58,)), (LAST + 3.0, (86,)))[0]
    else:
        eye = fly(t, (LAST + 3.0, (-52, 15, 16)), (52, (-68, 26, 34))); at = fly(t, (LAST + 3.0, (-15, 7, -15)), (52, (-12, 7, -14))); fov = 56
    label = '同一座基地：发电场、生产区、武装基地' if t < OPEN else '打开晶格：地下的线路先显出来' if t < 9.4 else '沿着线路走：电从发电场到厂房' if t < IN else '电力设施：发电、储能、变压' if t < 15.8 else '自动化生产区：八台机器，电都够用' if t < 20.4 else '穿过门，进到武装基地' if t < 24.4 else '六套战甲、四架僚机，都和武装库连着' if t < LOOK - .4 \
        else '聚焦一件事：这架僚机还在外面' if t < CALL else '召回：天门打开，路线和时间画出来' if t < HOME[1] else '落位，接着充电；天门关上' if t < LAST else '恢复正常：世界原样回来' if t < LAST + 3.0 else '一切照常运转'
    clock = dict(t=(t - OPEN) * 1000, first=1, shut=(LAST - OPEN) * 1000) if OPEN <= t < LAST + .4 else None
    docks = {CALLED - 6: (0, 1) if t < HOME[1] else (clip((t - HOME[1] - .27) / .45), 1 - clip((t - HOME[1]) / .45))}
    def things(l):
        if HOME[0] <= t < HOME[1]: k = (t - HOME[0]) / (HOME[1] - HOME[0]); flies(l, CALLED, come, 1 - (1 - k) ** 1.7, clip((k - .5) / .3))
        elif t >= HOME[1]: person(l, WEARS[CALLED], foot, BAYS[CALLED][2])
    sight = None
    if clock:
        sec = lambda v: '%d s' % max(1, math.ceil(v)); S_ = lambda k: WORDS['armory.mio_icif.status.' + k]; marks, ahead = [], []
        g = gaze(t, LOOK, CALL + 1.1)
        if t < IN:
            marks.append(spot('yard', (-32, 2.2, -24), L('group.energy', len(PANELS)), L('state.passes'), rank=1))
            marks += [plate([q[0] + .5, 1, q[2] + .5], ['MFSU', L('grid.fill', 71 + i * 3)], key='store%d' % i, rank=2 + i, charge=.71 + i * .03) for i, q in enumerate(STORES)]
        elif t < 23.4:
            marks += [block('g1', L('state.running'), rank=2), block('g2', L('state.running'), rank=3), block('mfsu', L('grid.fill', 63), rank=4, charge=.63), block('t1', L('state.passes'), rank=5), block('t2', L('state.passes'), rank=6)]
            marks += [block('m%d' % i, L('state.running'), rank=10 + i) for i in range(8)]
        if t > 22.5:
            for i in range(len(BAYS)):
                if i == CALLED: continue
                left = {0: 52, 3: 84, 5: 30}.get(i, 0)
                marks.append(own(i, S_('charging') + ' · ' + sec(left - (t - 22)) if left else S_('ready'), charge={0: .62, 3: .35, 5: .8}.get(i, 1), rank=20 + i, k=clip((t - 22.5) / .6), **(dict(home=[.5, 1, -27.5], busy=(t * .4 + i * .3) % 1) if left else dict(home=[.5, 1, -27.5]) if i < 6 else {})))
            marks.append(dict(block('armory', L('sight.power', '62M', '100M'), rank=8, charge=.62), k=min(clip((t - 22.5) / .6), 1 - clip((t - 38) / .5))))      # later it would lie under the note in the corner
            if t < HOME[0]:
                state = S_('serving') if t < CALL else S_('going_home') + ' · ' + sec(HOME[1] - t)
                rows = [] if not g or g['stage'] < 1 else [L('sight.career', 12, 37)] + ([[L('sight.recall'), None, 'white']] if t < CALL else [])
                marks.append(dict(own(CALLED, state, rank=-1, k=clip((t - 22.5) / .6), **({k: g[k] for k in ('on', 'open', 'dwell')} if g else {})), words=[SUIT[WEARS[CALLED]], state, *rows]))
            elif t < HOME[1]:
                k = 1 - (1 - (t - HOME[0]) / (HOME[1] - HOME[0])) ** 1.7; q = list(map(float, along(come, k)[0]))
                marks.append(dict(at=list(q), lo=[-.5, 0, -.5], hi=[.5, 2, .5], words=[SUIT[WEARS[CALLED]], S_('going_home') + ' · ' + sec(HOME[1] - t)], key='out', rank=-1))
            else: marks.append(own(CALLED, S_('charging') + ' · ' + sec(44 - (t - HOME[1])), rank=-1, charge=.37 + .01 * (t - HOME[1])))
            if CALL + .2 <= t < HOME[1]:
                k = 0 if t < HOME[0] else 1 - (1 - (t - HOME[0]) / (HOME[1] - HOME[0])) ** 1.7
                ahead.append(dict(way=[list(map(float, up_(along(come, k + (1 - k) * x / 16)[0]))) for x in range(17)], stands=[*foot, -BAYS[CALLED][2]]))
            for a, b, o in ((SKY1, SKY1 + 2.8, True), (SKY2, SKY2 + 2.8, False)):
                if a <= t < b: marks.append(spot('sky', up_(mid(SKY[1])[0], 1), '天门', L('ahead.opens' if o else 'ahead.shuts', sec(b - t)), rank=3)); ahead += [dict(leaves=m, gone=leaf['sky'], opens=o) for m in SKY]
        sight = dict(clock=clock, known=known(), marks=marks, ahead=ahead, grid=grid(t, BUSY, 2))
    return dict(eye=eye, at=at, fov=fov, label=label, sight=sight, leaves=leaf, suits={CALLED: None}, docks=docks, things=things, coloured=1, no=(), on={})


FILMS = dict(enter=Film('enter', 30.5, enter), grid=Film('grid', 28.0, power), base=Film('base', 55.5, base), gear=Film('gear', 48.0, gear), whole=Film('whole', 51.5, whole))

if __name__ == '__main__':
    a = sys.argv[1:]; f = FILMS[a.pop(0)]
    num = lambda k, d=None: float(a[a.index(k) + 1]) if k in a else d
    if '--at' in a: print(f.stills([float(x) for x in a[a.index('--at') + 1:]]))
    elif '--pair' in a: print(f.pairs([float(x) for x in a[a.index('--pair') + 1:]]))
    elif '--draft' in a: d = f.film(10, 640, 360, num('--from', 0), num('--to'), ss=1, lead=15); print(film('flags_' + f.name + '_draft', d, rate=10))
    else: d = f.film(30, int(num('--wide', 1920)), int(num('--wide', 1920) * 9 / 16), num('--from', 0), num('--to')); print(film('flags_' + f.name, d))
