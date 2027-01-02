"""
PROJECT GRID: the grid view over a small workshop. The blocks are the models of the mod, the marks are drawn by GridInk, and the flow is settled by the engine of the mod (GridShow). It is no
picture of the game.   python3 tools/bastion/scenes/grid.py
"""
import json, math, os, sys, zlib
HERE = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, os.path.dirname(HERE)); sys.path.insert(0, os.path.join(HERE, '../../forge'))
import numpy as np
from PIL import Image
from scene import *
import raster
D = {(0, 0, -1): (0, 0), (0, 0, 1): (0, 180), (1, 0, 0): (0, 90), (-1, 0, 0): (0, 270), (0, 1, 0): (270, 0), (0, -1, 0): (90, 0)}

def row(*points):
    """Cables along a way with corners."""
    out = [tuple(points[0])]
    for a, b in zip(points, points[1:]):
        s = [int(np.sign(q - p)) for p, q in zip(a, b)]
        while out[-1] != tuple(b): out.append(tuple(p + d for p, d in zip(out[-1], s)))
    return out

def cables(scene, kind, line, ends):
    """The cable models of a line in one mesh; ends: what they touch besides each other."""
    have, mesh = set(line), {}
    def put(ref, at, x=0, y=0):
        ax, ay = math.radians(-x), math.radians(-y)
        rx = np.array([[1, 0, 0], [0, math.cos(ax), -math.sin(ax)], [0, math.sin(ax), math.cos(ax)]]); ry = np.array([[math.cos(ay), 0, math.sin(ay)], [0, 1, 0], [-math.sin(ay), 0, math.cos(ay)]])
        for q in raster.model_quads(ref):
            name = 'm_%08x' % (zlib.crc32(q.tex.tobytes()) & 0xffffffff); f = os.path.join(OUT, 'assets', name + '.png')
            if not os.path.exists(f): os.makedirs(os.path.dirname(f), exist_ok=True); Image.fromarray(q.tex).save(f)
            p = (q.p / 16 if abs(q.p).max() > 2.5 else q.p) - .5
            p = p @ rx.T @ ry.T + .5 + np.array(at); n = np.array(q.n) @ rx.T @ ry.T
            mesh.setdefault(name, []).append([*map(float, p.ravel()), *map(float, np.ravel(q.uv)), *map(float, n), float(q.glow)])
    for c in line:
        put('mio_icif:block/wiring/cable/' + kind, c)
        for d, (x, y) in D.items():
            o = tuple(p + q for p, q in zip(c, d))
            if o in have or o in ends: put('mio_icif:block/wiring/cable/' + kind + '_side', c, x, y)
    name = 'cables%d' % len(scene.d.setdefault('meshes', {}))
    scene.d['meshes'][name] = mesh
    scene.d.setdefault('machines', []).append([name, .5, 0, .5, 0])

s = Scene((-10, 0, -3), (19, 8, 16), w=1600, h=900, day=.25, ss=2)
s.room(0, 1, 0, 16, 6, 14, 'minecraft:smooth_stone' if 0 else 'smooth_stone', 'polished_andesite', 'smooth_stone')
s.room(-9, 1, 0, -2, 6, 6, 'smooth_stone', 'polished_andesite', 'smooth_stone')
for x in (3, 8, 13):
    for z in (3, 9): s.fill(x, 6, z, x + 1, 7, z + 1, 'sea_lantern'); s.light(x, 5, z)
s.light(-5, 5, 3)
P = 'mio_icif:block/'
high = row((-6, 1, 1), (-6, 4, 1), (3, 4, 1), (3, 1, 1)); middle = row((5, 1, 1), (10, 1, 1)) + row((7, 2, 1), (7, 4, 1), (11, 4, 1)); low = row((12, 1, 1), (14, 1, 1), (14, 1, 8)); spare = row((1, 5, 5), (12, 5, 5))
things = {   # name, model, place, where its front looks (0: to the viewer), how it is
    'gen': ('generator/block_nuclear_reactor_generator_on', (-7, 1, 1), 0), 'mfe': ('wiring/block_mfe', (2, 1, 1), 0), 't1': ('wiring/transformer_mv_hv', (4, 1, 1), 90), 't2': ('wiring/transformer_lv_mv', (11, 1, 1), 90),
    'ind': ('producer/block_induction_elc_on', (6, 1, 2), 0), 'com': ('producer/block_compressor_advanced_elc_on', (9, 1, 2), 0), 'cen': ('producer/block_centrifuge_elc_on', (12, 4, 1), 0),
    'mac': ('producer/block_recycler_elc_on', (15, 1, 2), 270), 'fur': ('producer/block_furnace_elc_on', (15, 1, 4), 270), 'ext': ('producer/block_extractor_elc', (15, 1, 6), 270), 'cut': ('producer/block_metal_former_on', (15, 1, 8), 270)}
for m, at, yaw in things.values():
    if os.path.exists(os.path.join(ROOT, 'src/main/resources/assets/mio_icif/models/block', m + '.json')): s.machine(P + m, at, yaw)
    else: print('no model', m)
taken = {v[1] for v in things.values()}
for kind, line in (('block_iron_cable_3', high), ('block_gold_cable_2', middle), ('block_cable_1', low), ('block_cable_1', spare)): cables(s, kind, line, taken)
grid = [
    dict(packet=512, cables=high, sources=[[-6, 1, 1, 1100, -1, 0, 0]], loads=[[3, 1, 1, 330, -1, 0, 0], [3, 1, 1, 512, 1, 0, 0]]),
    dict(packet=128, cables=middle, sources=[[5, 1, 1, 512, -1, 0, 0]], loads=[[6, 1, 1, 128, 0, 0, 1], [9, 1, 1, 96, 0, 0, 1], [11, 4, 1, 48, 1, 0, 0], [10, 1, 1, 128, 1, 0, 0]]),
    dict(packet=32, cables=low, sources=[[12, 1, 1, 128, -1, 0, 0]], loads=[[14, 1, 2, 32, 1, 0, 0], [14, 1, 4, 48, 1, 0, 0], [14, 1, 6, 1, 1, 0, 0], [14, 1, 8, 64, 1, 0, 0]]),
    dict(packet=0, cables=spare, sources=[], loads=[])]
def mark(k, **q): x, y, z = things[k][1]; return dict(at=[x + .5, y, z + .5], lo=[-.5, 0, -.5], hi=[.5, 1, .5], **q)
base = dict(gen={}, mfe=dict(charge=.63), t1={}, t2=dict(narrow=1), ind={}, com={}, cen={}, mac={}, fur={}, ext=dict(stop=1), cut={})
def view(on=None, words=(), dim=(), t=.62, **more):
    marks = [mark(k, **v, **(dict(on=1, words=list(words), **more) if k == on else {})) for k, v in base.items()]
    if on and on not in base: x, y, z = on; marks.append(dict(at=[x + .5, y, z + .5], lo=[-.02, .48, -.02], hi=[.02, .52, .02], on=1, words=list(words)))
    return dict(front=1e6, marks=marks, grid=dict(clock=t, lines=[{**l, **(dict(dim=1) if i in dim else {})} for i, l in enumerate(grid)]))
EYE, AT = (7.2, 3.4, 9.4), (7.9, 2.2, 1)
s.shot('grid_plain', EYE, AT, 78, '平时：世界原来的样子')
s.shot('grid_all', EYE, AT, 78, '电网视图：颜色是电压，粗细是流量，亮点往哪儿跑，电就往哪儿去')['sight'] = view()
s.shot('grid_cable', EYE, AT, 78, '看着一根导线：这条线路留在前面，别的退后')['sight'] = view((8, 4, 1), ['MV 线路 · 13 根导线', '这里流过 48 EU/t', '整条线路送到 400 EU/t，路上损失 <1%', '最大一包 128 EU，导线能承受 128 EU', '供电 1 · 用电 4 · 储能 0'], dim=(0, 2, 3))
s.shot('grid_narrow', (9.4, 2.7, 6.6), (13.2, 1.5, 1.6), 74, '看着满载的变压器：橙色是这里太窄')['sight'] = view('t2', ['LV/MV 变压器', '已经满载，后面还想要更多', '通过 128 EU/t', '最多能送 128 EU/t，用了 100%'], dim=(0, 3))
if __name__ == '__main__': print(s.draw('grid'))
