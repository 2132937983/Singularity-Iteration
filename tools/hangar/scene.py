# SPDX-License-Identifier: Apache-2.0
"""Puts shipped block models and the real armour into one scene and draws it in a browser without a window. No game.

python tools/hangar/scene.py NAME --shots '[{"eye":[9,5,-9],"at":[0,2,1]}]'
Block faces get the fixed shades of the game, armour gets its two entity lights; there is no shadow and no glow unless a
shot asks for the light pass, so a picture shows what the shape and the paint can do alone.
"""
from __future__ import annotations
import argparse
import base64
import json
import math
import subprocess
import sys
import types
from functools import lru_cache
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
sys.path.insert(0, str(HERE))
sys.path.insert(0, str(ROOT / 'tools/atelier'))
sys.modules.setdefault('moderngl', types.ModuleType('moderngl'))   # only its drawing needs it, not the assembly of a suit
import hall     # noqa: E402
import shape    # noqa: E402

ASSETS = 'src/main/resources/assets/mio_icif'
EDGE = 'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe'


def rot_y(degrees):
    """Clockwise seen from above, as the y of a block state: 90 turns north to east."""
    m = np.eye(4)
    m[:3, :3] = shape.rotation('y', -degrees)
    return m


def move(x, y, z):
    m = np.eye(4)
    m[:3, 3] = (x, y, z)
    return m


class Scene:
    def __init__(self, tree=ROOT):
        self.tree, self.batches, self.shot = Path(tree), {}, None      # shot: what is put from now on is only in this one

    def put(self, texture, data):
        """data: n x 10 (position, normal, uv, light 0..1, kind: 0 block, 1 armour, 2 light, 3 its own colour, 4 added light)."""
        self.batches.setdefault((texture, self.shot), []).append(np.asarray(data, np.float32))

    def find(self, path):
        for base in (self.tree, ROOT):
            if (base / path).exists():
                return base / path
        raise FileNotFoundError(path)

    def model(self, name, m, light=0.0, colour=None):
        """A block model of the mod by its path below models/, set with a matrix whose unit is the block."""
        obj = json.loads(self.find(f'{ASSETS}/models/{name}.json').read_text(encoding='utf-8'))
        root = np.eye(4)
        if 'transform' in obj:
            x, y, z, w = obj['transform']['rotation']
            root = move(.5, .5, .5) @ rot_y(-math.degrees(2 * math.atan2(y, w))) @ move(-.5, -.5, -.5)
        while 'elements' not in obj:
            parent = obj['parent'].split(':')[1]
            up = json.loads(self.find(f'{ASSETS}/models/{parent}.json').read_text(encoding='utf-8'))
            obj = {**up, **{k: v for k, v in obj.items() if k != 'textures'}, 'textures': {**up.get('textures', {}), **obj.get('textures', {})}}
            obj['parent'] = up.get('parent')
        textures = obj['textures']
        m = m @ root
        for e in obj['elements']:
            r = e.get('rotation')
            turn = (r['axis'], r['angle'], r['origin']) if r and r['angle'] else None
            box = shape.Box(tuple(e['from']), tuple(e['to']), '', turn=turn)
            for side, face in e['faces'].items():
                t = face['texture']
                while t.startswith('#'):
                    t = textures[t[1:]]
                p = np.array(box.corners(side)) / 16
                n = m[:3, :3] @ box.normal(side)
                u0, v0, u1, v1 = (c / 16 for c in face['uv'])
                uv = np.roll([(u0, v0), (u0, v1), (u1, v1), (u1, v0)], -(face.get('rotation', 0) // 90), axis=0)
                p = p @ m[:3, :3].T + m[:3, 3]
                quad = np.zeros((4, 10), np.float32)
                quad[:, :3], quad[:, 3:6], quad[:, 6:8], quad[:, 8] = p, n / np.linalg.norm(n), uv, light
                quad[:, 9] = 2 if light else 0
                if colour is not None:
                    quad[:, 3:6], quad[:, 9] = colour, 3
                self.put(f'{ASSETS}/textures/{t.split(":")[-1]}.png', quad[[0, 1, 2, 0, 2, 3]])

    def suit(self, tier, m, core=None, pose='idle', only=None, body=False):
        """A real suit, feet at the origin of m, looking north. tier: nano, quantum, advanced (日蚀)."""
        import preview
        body = [] if only or not body else [('#20242a', b, v) for _, b, v in preview.mannequin(pose, 'steve')]
        for name, bone, verts in body + preview.suit(tier, pose, core):
            if only and not any(name.endswith(o) for o in only):
                continue
            v = verts.reshape(-1, 4, 8)
            p = v[:, :, :3] * [-1, -1, 1] + [0, 24, 0]      # model space has y down; the player looks along -z after the flip
            p = p * (0.9375 / 16)
            n = v[:, :, 5:8] * [-1, -1, 1]
            quad = np.zeros((len(v), 4, 10), np.float32)
            quad[..., :3], quad[..., 3:6], quad[..., 6:8] = p @ m[:3, :3].T + m[:3, 3], n @ m[:3, :3].T, v[:, :, 3:5]
            quad[..., 9] = 1
            self.put(name if name[0] == '#' else f'{ASSETS}/textures/models/armor/{name}.png', quad[:, [0, 1, 2, 0, 2, 3]].reshape(-1, 10))

    def block(self, a, b, colour, kind=0):
        """A plain box in blocks, for the ground and for people."""
        box = shape.Box(tuple(a), tuple(b), '')
        for side in shape.SIDES:
            quad = np.zeros((4, 10), np.float32)
            quad[:, :3], quad[:, 3:6], quad[:, 9] = box.corners(side), shape.SIDES[side], kind
            self.put(colour, quad[[0, 1, 2, 0, 2, 3]])

    def person(self, x, y, z, yaw=0):
        """A player in plain grey, for the scale."""
        m = move(x, y, z) @ rot_y(yaw)
        for a, b in (((-4, 0, -2), (4, 12, 2)), ((-4, 12, -2), (4, 24, 2)), ((-8, 12, -2), (-4, 24, 2)), ((4, 12, -2), (8, 24, 2)), ((-4, 24, -4), (4, 32, 4))):
            box = shape.Box(a, b, '')
            for side in shape.SIDES:
                quad = np.zeros((4, 10), np.float32)
                quad[:, :3] = np.array(box.corners(side)) * 0.9375 / 16 @ m[:3, :3].T + m[:3, 3]
                quad[:, 3:6], quad[:, 9] = m[:3, :3] @ np.array(shape.SIDES[side], float), 1
                self.put('#6f7f95' if b[1] > 24 else '#58677c', quad[[0, 1, 2, 0, 2, 3]])

    def ground(self, y=0.0, size=14, colour='#6d7563'):
        for x in range(-size, size):
            for z in range(-size, size):
                self.block((x, y - 1, z), (x + 1, y, z + 1), colour if (x + z) % 2 else '#68705f')

    # ------------------------------------------------------------------ the hall
    def hall(self, skip=(), bays=range(1, 7), lit=False):
        for kind, part, x, y, z, facing, slant in hall.layout():
            if kind in skip or (kind == 'bay' and self.bay_at(x, z) not in bays):
                continue
            m = move(x, y, z) @ rot_y(hall.TURNS[facing]) @ move(-.5, 0, -.5)
            name = 'block/producer/armory/hall/' + ('floor/' + part if kind == 'deck' else part + ('_slant' if slant else ''))
            if kind == 'pad':
                name = 'block/producer/armory/hall/floor/pad'
            self.model(name, m)
            if kind == 'bay' and slant:
                self.model(f'block/producer/armory/hall/screen_{part[4:]}_slant', m)
            if part == 'bay_high' and lit:
                self.model('block/producer/armory/hall/crown_light' + ('_slant' if slant else ''), m, light=1.0)
            if part == 'bay_high':
                self.model(f'block/producer/armory/hall/number_{self.bay_at(x, z)}' + ('_slant' if slant else ''), m)

    @staticmethod
    def bay_at(x, z):
        return next((i for i, b in enumerate(hall.BAYS, 1) if b[:2] == (x, z)), 0)

    @staticmethod
    def bay(n):
        """The frame of bay n (1..6): x and z in the middle of its cell, y at its floor, north into the hall."""
        x, z, facing, slant = hall.BAYS[n - 1]
        return move(x, 1, z) @ rot_y(hall.TURNS[facing] + (45 if slant else 0))

    def stand(self, n, tier, core=None, lift=0.0, pose='idle'):
        self.suit(tier, self.bay(n) @ move(0, (hall.SUIT_Y + lift) / 16, (hall.SUIT_Z - 8) / 16), core, pose)

    def heads(self, n, left, right=None, glow=0.0, swing=0.0, out=0.0, colours=None):
        """The two phase heads of bay n at their heights (block pixels over the floor of the bay)."""
        right = left if right is None else right
        for side, h in ((-1, left), (1, right)):
            m = self.bay(n) @ move(0, 0, (hall.SUIT_Z - 8) / 16)
            m = m @ move(side * (hall.HEAD_X + out) / 16, (h - 8) / 16, 0) @ rot_y(0 if side < 0 else 180)
            if side > 0:   # the carriage stays behind: a mirror image, not a turn
                m = self.bay(n) @ move(0, 0, (hall.SUIT_Z - 8) / 16) @ np.diag([-1., 1, 1, 1]) @ move(-(hall.HEAD_X + out) / 16, (h - 8) / 16, 0)
            m = m @ rot_y(swing) @ move(-.5, 0, -.5)
            self.model('block/producer/armory/hall/phase_head', m)
            if glow:
                self.model('block/producer/armory/hall/phase_glow', m, light=glow, colour=colours and np.array(colours[side > 0]) * glow)

    def light(self, values):
        """Quads of added light: x y z r g b a for each corner."""
        v = np.array(values, np.float32).reshape(-1, 4, 7)[:, [0, 1, 2, 0, 2, 3]].reshape(-1, 7)
        data = np.zeros((len(v), 10), np.float32)
        data[:, :3], data[:, 3:6], data[:, 8], data[:, 9] = v[:, :3], v[:, 3:6], v[:, 6], 4
        self.put('#light', data)

    # ------------------------------------------------------------------ out
    def draw(self, name, shots, columns=2, size=(960, 600), folder=None):
        folder = Path(folder or HERE / 'out').resolve()
        folder.mkdir(parents=True, exist_ok=True)
        out = []
        for (texture, only), parts in self.batches.items():
            data = np.concatenate(parts)
            source = {'flat': texture}
            if not texture.startswith('#'):
                with Image.open(self.find(texture)) as im:
                    source = {'w': im.width, 'h': im.height, 'rgba': base64.b64encode(im.convert('RGBA').tobytes()).decode()}
            out.append({'texture': source, 'only': only, 'data': base64.b64encode(data.tobytes()).decode(), 'n': len(data)})
        page = (HERE / 'studio.html').read_text(encoding='utf-8')
        page = page.replace('/*DATA*/', 'const BATCHES=' + json.dumps(out) + ',SHOTS=' + json.dumps(shots, ensure_ascii=False)
                            + f',COLUMNS={columns},CELL={list(size)};')
        html, png = folder / (name + '.html'), folder / (name + '.png')
        html.write_text(page, encoding='utf-8')
        rows = math.ceil(len(shots) / columns)
        png.unlink(missing_ok=True)
        subprocess.run([EDGE, '--headless=new', '--disable-gpu-sandbox', '--use-angle=d3d11', '--hide-scrollbars', f'--user-data-dir={folder / "edge"}',
                        f'--screenshot={png}', f'--window-size={size[0] * columns},{size[1] * rows}', '--virtual-time-budget=6000', html.as_uri()],
                       stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=90)
        print(png if png.exists() else 'no picture', sum(b['n'] for b in out) // 6, 'quads')


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('name')
    ap.add_argument('--tree', type=Path, default=ROOT)
    ap.add_argument('--shots')
    ap.add_argument('--out', type=Path)
    a = ap.parse_args()
    s = Scene(a.tree)
    s.ground(0.0)
    s.hall()
    for n, (tier, core) in enumerate([('nano', None), ('quantum', None), ('advanced', 'propulsion'), ('advanced', 'gravity'), ('quantum', 'solar'), ('nano', None)], 1):
        s.stand(n, tier, core)
        s.heads(n, 26)
    s.person(0.2, 1, -0.4, 180)
    s.draw(a.name, json.loads(a.shots), folder=a.out)


if __name__ == '__main__':
    main()
