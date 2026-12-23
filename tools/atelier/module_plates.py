#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
"""Render installed panel comparisons from each baked suit. Run after bake.py."""
from __future__ import annotations

import argparse
from functools import lru_cache
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

import panel_state
import preview as p


# One representative socket per unit and suit. Multi-panel mechanisms share
# their pose and field of view. All the other armour on the piece stays in place.
NANO = (
    ('头盔与感知', 'head:recon_cloud head:jammer head:toxin_filter head:blast_warning head:solar_skin'),
    ('热控与隐蔽', 'chest:thermoregulator chest:heat_sink_fins chest:optical_camo chest:thermal_camo head:micro_capacitor'),
    ('肩甲与前臂', 'chest:threat_sensor chest:kinetic_mesh chest:emp_emitter chest:self_repair'),
    ('腿部与足底', 'legs:myofiber legs:kinetic_generator feet:gecko_setae feet:shock_gel legs:hydrophobic'),
)
QUANTUM = (
    ('瞄准与追踪', 'head:ballistic head:smart_guidance head:entity_esp head:behavior_predictor head:holomap'),
    ('预警与防护', 'head:grid_telemetry head:blast_warning head:toxin_filter chest:threat_sensor chest:deflector'),
    ('相位与通信', 'chest:phase_modulator chest:compute_core chest:entanglement_relay chest:hydrophobic head:self_repair'),
    ('腿部与扩展槽', 'legs:phase_jump_drive legs:coherence_capacitor legs:ore_scanner legs:resonance_field legs:kinetic_generator chest:quantum_bay_expander'),
)
PALETTES = {'nano': ('墨脉', '纳米装甲', '#20654c', '#dcf1e2'),
            'quantum': ('白弧', '量子装甲', '#175986', '#daeaf5'),
            'advanced': ('日蚀', '高级量子装甲', '#50457e', '#e9e4f4')}
SLOTS = {'head': '头盔', 'chest': '胸甲', 'legs': '护腿', 'feet': '战靴'}
SURFACE = {'north': '前侧', 'south': '后侧', 'east': '外侧', 'up': '顶部', 'down': '底面'}
PART = {'left_arm': '左臂', 'right_arm': '右臂', 'left_leg': '左腿', 'right_leg': '右腿'}
LANG = p.load(p.ASSETS / 'lang/zh_cn.json')
BAY = 'quantum_bay_expander'
WIDTH, ROW, TOP = 2736, 474, 199
INK, GREY, LINE = '#172e37', '#506470', '#c3d1d8'


@lru_cache(None)
def font(size, bold):
    for name in (('msyhbd.ttc' if bold else 'msyh.ttc'), 'NotoSansCJK-Regular.ttc',
                 '/System/Library/Fonts/PingFang.ttc', 'SourceHanSansSC-Regular.otf'):
        try:
            return ImageFont.truetype(name, size)
        except OSError:
            pass
    raise FileNotFoundError('Install a Simplified Chinese font for the detail plates')


def put(img, x, y, text, size, color=INK, bold=False, anchor='lm', width=None):
    d = ImageDraw.Draw(img)
    while width and d.textlength(text, font=font(size, bold)) > width:
        size -= 1
    d.text((x, y), text, font=font(size, bold), fill=color, anchor=anchor)


def panels(tier, slot, key):
    piece = p.load(p.MODELS / (p.piece(tier, slot) + '.json'))
    records = [r for r in piece['panels'] if r['id'] == key]
    if not records:
        raise KeyError((tier, slot, key))
    # Frame a single side of bilateral mechanisms at the same scale as other units.
    side = records[0]['side']
    if key in ('ballistic','smart_guidance'):return [r for r in records if r['face']=='east']
    return [r for r in records if r['side'] == side]


def focus(records):
    points = []
    for r in records:
        for i, g in enumerate(r['groups']):
            if g.get('pair') and not g['pair'].startswith('!'):
                continue
            for travel in ((0., 1.) if 'move' in g or 'turn' in g else (0,)):
                faces = panel_state.pose(g, travel)[int(i == 0):]
                if faces:
                    points.append(p.batch(faces)[:, :3] + p.PIVOT[r['part']])
    return np.concatenate(points)


def states(records):
    groups = [g for r in records for g in r['groups']]
    upgrade = any(g.get('mk') == 2 for g in groups)
    motion = any('move' in g or 'turn' in g for g in groups)
    states = [('原甲片', 0, 0.), ('Mk.I' if upgrade else '装配后', 1, 0.)]
    if upgrade:
        states.append(('Mk.II', 2, 0.))
    if motion:
        states.append(('Mk.II 工作态' if upgrade else '工作态', states[-1][1], 1.))
    return states


def views(r, key):
    if key == 'gecko_setae':
        return [(a, e) for a in (-14, 10) for e in (-48, -56, -64)]
    yaw, pitch = {'north': (0, 0), 'south': (180, 0), 'east': (r['side']*90, 0),
                  'up': (0, 70), 'down': (0, -70)}[r['face']]
    if key == 'heat_sink_fins':
        return [(yaw+a, e) for a in (-29, 24) for e in (15, -18, 30)]
    return [(yaw+a, pitch+e) for a, e in ((16, 9), (-16, 9), (9, -9), (-10, -7), (23, 12), (-23, 12))]


def render(studio, tier, slot, key, state, angle, size, origin, span, aa):
    _, grade, travel = state
    loadout = ((slot, key, grade),) if grade else ()
    return studio.render(tier, size, *angle, part=p.SLOTS[slot], origin=origin,
                         span=span, aa=aa, loadout=loadout, travel=travel)


def camera(studio, tier, slot, key, records, steps, ratio):
    """Score visible changes, including small secondary fittings and moving shutters."""
    xyz = focus(records)
    best = None
    for angle in views(records[0], key):
        view = p.view_matrix(*angle)
        q = xyz @ view.T
        center = (q.min(0) + q.max(0)) / 2
        origin = view.T @ center
        width, height, _ = np.ptp(q, axis=0)
        span = max(2.55, width / ratio, height) * 1.38
        size = (round(110*ratio), 110)
        frames = [np.asarray(render(studio, tier, slot, key, step, angle, size, origin, span, 1),
                             dtype=np.int16) for step in steps]
        changes = [np.mean(np.max(np.abs(a-b), axis=2) > 24) for a, b in zip(frames, frames[1:])]
        score = sum(np.log(.002 + v) for v in changes)
        if best is None or score > best[0]:
            best = score, angle, origin, span, changes
    score, angle, origin, span, changes = best
    if min(changes) < .00075:
        print(f'Inspect {tier}/{slot}/{key}: changes {changes}')
    return angle, origin, span


def locator(img, studio, tier, slot, key, angle, state, records, cx, cy, accent):
    """A small view of the complete host with the detail area marked."""
    outfit = ((slot, key, state[1]),)
    view = p.view_matrix(*angle)
    full = [v[:, :3] for name, _, v in p.suit(tier, 'idle', None, None, outfit, state[2], True)
            if name.endswith('_' + p.SLOTS[slot])]
    projected = np.concatenate(full) @ view.T
    mid = (projected.min(0) + projected.max(0)) / 2
    span = max(np.ptp(projected, axis=0)[:2]) * 1.22
    size = 278
    im = render(studio, tier, slot, key, state, angle, (size, size), view.T @ mid, span, 2)
    img.paste(im, (cx - size//2, cy - size//2), im)
    box = (focus(records) @ view.T - mid)[:, :2] * size/span + (cx, cy)
    start = box.min(0) - 7
    end = box.max(0) + 7
    draw = ImageDraw.Draw(img)
    for color, stroke in (('white', 7), (accent, 3)):
        draw.rectangle(tuple(start)+tuple(end), outline=color, width=stroke)


def row(img, studio, tier, idx, spec, y):
    slot, key = spec.split(':')
    _, _, accent, wash = PALETTES[tier]
    records = panels(tier, slot, key)
    r = records[0]
    steps = states(records)
    width, height = (WIDTH - 654)//len(steps) - 22, 370
    angle, origin, span = camera(studio, tier, slot, key, records, steps, width/height)
    title = LANG['item.mio_icif.module.' + ('item_' if key == BAY else 'item_module_') + key]
    part = PART.get(r['part'], SLOTS[slot])
    face = SURFACE[r['face']]
    if part == '头盔' and r['face'] == 'east':
        face = '左侧' if r['side'] == 1 else '右侧'
    if key == 'gecko_setae':
        part, face = '战靴', '鞋底与鞋尖'
    d = ImageDraw.Draw(img)
    d.line((58, y, WIDTH-58, y), fill=LINE, width=2)
    d.rectangle((60, y+31, 120, y+77), fill=wash)
    put(img, 90, y+53, f'{idx:02}', 24, accent, True, 'mm')
    put(img, 138, y+54, title, 36, bold=True, width=442)
    put(img, 139, y+111, f'{part} · {face}', 27, GREY)
    locator(img, studio, tier, slot, key, angle, steps[-1], records, 314, y+285, accent)
    for j, step in enumerate(steps):
        x = 610 + j*(width+22)
        cut = render(studio, tier, slot, key, step, angle, (width, height), origin, span, 2)
        d.rectangle((x, y+70, x+width-1, y+69+height), fill='#dce3e7')
        img.paste(cut, (x, y+70), cut)
        put(img, x+width//2, y+36, step[0], 27, accent if j else GREY, bool(j), 'mm')


def pages():
    entries = []
    ids = set()
    for tier in PALETTES:
        offset = 1
        expected = {r['id'] for slot in SLOTS
                    for r in p.load(p.MODELS / (p.piece(tier, slot) + '.json'))['panels']}
        for title, rows in NANO if tier == 'nano' else QUANTUM:
            specs = rows.split()
            for spec in specs:
                key = spec.split(':')[1]
                expected.remove(key)
                ids.add(key)
            entries.append((tier, title, offset, specs))
            offset += len(specs)
        assert not expected, expected
    assert len(ids - {BAY}) == 33
    return entries


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--out', type=Path, default=Path('../panel-details'))
    parser.add_argument('--page', type=int, nargs='+', help='One-based page numbers')
    args = parser.parse_args()
    args.out.mkdir(parents=True, exist_ok=True)
    studio = p.Studio()
    catalogue = pages()
    for page, (tier, title, offset, specs) in enumerate(catalogue, 1):
        if args.page and page not in args.page:
            continue
        name, suit, accent, wash = PALETTES[tier]
        img = Image.new('RGB', (WIDTH, TOP+ROW*len(specs)+84), '#f8fafb')
        d = ImageDraw.Draw(img)
        d.rectangle((0, 0, WIDTH, 10), fill=accent)
        put(img, 60, 62, f'奇点迭代     /     {suit}     /     单元改装', 27, accent, True)
        put(img, 56, 132, f'{name}   ·   {title}', 57, bold=True)
        put(img, WIDTH-64, 66, f'{page:02}    /    {len(catalogue):02}', 32, accent, True, 'rm')
        put(img, WIDTH-64, 137, '框内为改装区域，同一行按相同视角和比例对照。', 27, GREY, anchor='rm')
        for i, spec in enumerate(specs):
            row(img, studio, tier, offset+i, spec, TOP+ROW*i)
        y = img.height-54
        d.line((58, y-28, WIDTH-58, y-28), fill=LINE, width=2)
        put(img, 62, y+9, '每种单元选取一处安装位。工作态展示机构行程，未叠加游戏内光效。', 25, GREY)
        put(img, WIDTH-62, y+9, name+'    /    '+suit, 25, accent, True, 'rm')
        dest = args.out / f'{page:02}-{tier}.png'
        img.save(dest)
        print(dest, flush=True)


if __name__ == '__main__':
    main()
