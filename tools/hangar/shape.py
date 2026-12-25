# SPDX-License-Identifier: Apache-2.0
"""Boxes with painted faces: from one description come the block model JSON, the texture sheet and the Blockbench file.

A part is a list of boxes in block pixels. Each visible face gets its own rectangle on the sheet of the part, one texel a
pixel, painted by its material (paint.py). Faces that lie wholly inside another box of the part are left out, and faces that
come out the same share one rectangle.
"""
from __future__ import annotations
import base64
import hashlib
import io
import json
import math
import uuid
from dataclasses import dataclass, field

import numpy as np
from PIL import Image

import paint

SIDES = {'down': (0, -1, 0), 'up': (0, 1, 0), 'north': (0, 0, -1), 'south': (0, 0, 1), 'west': (-1, 0, 0), 'east': (1, 0, 0)}
# Corners of a face as fractions of the box, from the top left of its texture, down, right, up (the order of FaceBakery).
CORNERS = {
    'down': ((0, 0, 1), (0, 0, 0), (1, 0, 0), (1, 0, 1)), 'up': ((0, 1, 0), (0, 1, 1), (1, 1, 1), (1, 1, 0)),
    'north': ((1, 1, 0), (1, 0, 0), (0, 0, 0), (0, 1, 0)), 'south': ((0, 1, 1), (0, 0, 1), (1, 0, 1), (1, 1, 1)),
    'west': ((0, 1, 0), (0, 0, 0), (0, 0, 1), (0, 1, 1)), 'east': ((1, 1, 1), (1, 0, 1), (1, 0, 0), (1, 1, 0)),
}


@dataclass
class Box:
    a: tuple
    b: tuple
    mat: str
    faces: dict = field(default_factory=dict)   # side: material, or None to leave the face out
    turn: tuple | None = None                   # axis, angle, origin
    name: str = 'box'
    glow: bool = False
    seed: int = 0
    detail: dict = field(default_factory=dict)
    uv: dict = field(default_factory=dict)      # side: (x, y, w, h) on the sheet, once packed

    def size(self, side):
        x, y, z = (self.b[i] - self.a[i] for i in range(3))
        return (x, z) if side in ('down', 'up') else (x, y) if side in ('north', 'south') else (z, y)

    def matrix(self):
        if not self.turn:
            return np.eye(3), np.zeros(3)
        axis, angle, origin = self.turn
        r, o = rotation(axis, angle), np.array(origin, float)
        return r, o - r @ o

    def corners(self, side):
        m, t = self.matrix()
        a, b = np.array(self.a, float), np.array(self.b, float)
        return [m @ (a + (b - a) * np.array(c)) + t for c in CORNERS[side]]

    def normal(self, side):
        return self.matrix()[0] @ np.array(SIDES[side], float)


def rotation(axis, degrees):
    c, s = math.cos(math.radians(degrees)), math.sin(math.radians(degrees))
    return np.array({'x': [[1, 0, 0], [0, c, -s], [0, s, c]], 'y': [[c, 0, s], [0, 1, 0], [-s, 0, c]], 'z': [[c, -s, 0], [s, c, 0], [0, 0, 1]]}[axis], float)


class Part:
    """One block model. Coordinates are block pixels; north is the side that looks into the hall."""

    def __init__(self, name, sheet, about=''):
        self.name, self.sheet, self.about, self.boxes = name, sheet, about, []

    def box(self, a, b, mat, turn=None, name=None, glow=False, seed=None, **more):
        """more: a face name with a material (or None), or a detail of the material."""
        a, b = tuple(map(float, a)), tuple(map(float, b))
        assert all(p < q for p, q in zip(a, b)), (self.name, name, a, b)
        assert all(-16 <= v <= 32 for v in a + b), (self.name, name, a, b)
        faces = {k: v for k, v in more.items() if k in SIDES}
        detail = {k: v for k, v in more.items() if k not in SIDES}
        self.boxes.append(Box(a, b, mat, faces, turn, name or mat, glow, len(self.boxes) if seed is None else seed, detail))
        return self

    def pair(self, a, b, mat, turn=None, **more):
        """The box and its mirror image across x = 8. The mirrored box keeps the paint of the first."""
        seed = len(self.boxes)
        self.box(a, b, mat, turn, seed=seed, **more)
        other = None
        if turn:
            axis, angle, (ox, oy, oz) = turn
            other = (axis, angle if axis == 'x' else -angle, (16 - ox, oy, oz))
        swap = {'east': 'west', 'west': 'east'}
        more = {swap.get(k, k): v for k, v in more.items()}
        return self.box((16 - b[0], a[1], a[2]), (16 - a[0], b[1], b[2]), mat, other, seed=seed, **more)

    def octagon(self, x0, x1, z0, z1, cut, y0, y1, mat, name='slab', **more):
        """An upright prism with its four corners cut off by `cut` pixels, out of four boxes. The later ones end a hair lower."""
        cx, cz = (x0 + x1) / 2, (z0 + z1) / 2
        ends = more.pop('ends', {})
        self.box((x0, y0, z0 + cut), (x1, y1, z1 - cut), mat, name=name, open='udlr', **ends, **more)
        self.box((x0 + cut, y0 + .02, z0), (x1 - cut, y1 - .02, z1), mat, name=name, open='udlr', **ends, **more)
        far = ((cx - x0 - cut) + (cz - z0)) / math.sqrt(2)
        half = cut / math.sqrt(2)
        for i, angle in enumerate((45, -45)):
            d = .04 + .02 * i
            self.box((cx - far, y0 + d, cz - half), (cx + far, y1 - d, cz + half), mat, turn=('y', angle, (cx, 8, cz)), name=name + '_cut', open='udlr',
                     north=None, south=None, **ends, **more)
        return self

    def hidden(self, box, side):
        """Whether a face lies inside other boxes: a grid of points just above it."""
        m, t = box.matrix()
        a, b, n = np.array(box.a), np.array(box.b), np.array(SIDES[side])
        axis = int(np.flatnonzero(n)[0])
        u, v = [i for i in range(3) if i != axis]
        g = np.linspace(0.02, 0.98, 9)
        p = np.empty((81, 3))
        p[:, u] = np.repeat(a[u] + (b[u] - a[u]) * g, 9)
        p[:, v] = np.tile(a[v] + (b[v] - a[v]) * g, 9)
        p[:, axis] = (b if n[axis] > 0 else a)[axis] + n[axis] * 0.01
        p = p @ m.T + t
        left = np.ones(81, bool)
        for o in self.boxes:
            if o is box or o.glow:
                continue
            r, w = o.matrix()
            q = (p - w) @ r
            left &= ~np.all((q > np.array(o.a) - 1e-4) & (q < np.array(o.b) + 1e-4), axis=1)
            if not left.any():
                return True
        return False

    def visible(self):
        for box in self.boxes:
            for side in SIDES:
                if box.faces.get(side, box.mat) is not None and not self.hidden(box, side):
                    yield box, side


class Sheet:
    """A texture that several parts share."""

    def __init__(self, name, width, height):
        self.name, self.w, self.h = name, width, height
        self.parts = []
        self.image = None

    def part(self, name, about=''):
        p = Part(name, self, about)
        self.parts.append(p)
        return p

    def pack(self):
        """Paints every face, shares equal ones and lays them out in rows with a rim of one texel."""
        wanted, places = {}, []
        for part in self.parts:
            for box, side in part.visible():
                w, h = box.size(side)
                tw, th = max(1, math.ceil(w - 1e-6)), max(1, math.ceil(h - 1e-6))
                art = paint.face(box.faces.get(side, box.mat), tw, th, side, box.seed, box.detail)
                key = (tw, th, hashlib.md5(art.tobytes()).hexdigest())
                wanted.setdefault(key, art)
                places.append((box, side, key, w, h))
        order = sorted(wanted, key=lambda k: (-k[1], -k[0], k[2]))
        sheet, taken = np.zeros((self.h, self.w, 4), np.uint8), np.zeros((self.h, self.w), bool)
        at, shelves, foot = {}, [], 0
        for key in order:
            w, h = key[0] + 2, key[1] + 2
            shelf = next((s for s in shelves if s[2] >= h and self.w - s[1] >= w and s[2] - h <= max(2, h // 3)), None)
            if shelf is None:
                if foot + h > self.h:
                    shelf = next((s for s in shelves if s[2] >= h and self.w - s[1] >= w), None)
                    if shelf is None:
                        raise SystemExit(f'{self.name}: the sheet is full at {key[:2]}')
                else:
                    shelf = [foot, 0, h]
                    shelves.append(shelf)
                    foot += h
            x, y = shelf[1] + 1, shelf[0] + 1
            shelf[1] += w
            art = np.pad(wanted[key], ((1, 1), (1, 1), (0, 0)), 'edge')
            sheet[y - 1:y + key[1] + 1, x - 1:x + key[0] + 1] = art
            taken[y - 1:y + key[1] + 1, x - 1:x + key[0] + 1] = True
            at[key] = (x, y)
        for box, side, key, w, h in places:
            box.uv[side] = (*at[key], w, h)
        sheet[~taken] = (*paint.PALETTE['graphite'][2], 255)
        self.image = Image.fromarray(sheet, 'RGBA')
        self.fill = taken.mean()
        return self

    def model(self, part, texture, parent=None, turn=0, extra=None):
        """The block model JSON. turn: a turn of the whole part about its middle (NeoForge root transform), degrees."""
        out = {'credit': 'Singularity Iteration, tools/hangar'}
        if turn:
            half = math.radians(turn) / 2
            out['loader'] = 'neoforge:elements'
            out['transform'] = {'rotation': [0, round(math.sin(half), 6), 0, round(math.cos(half), 6)], 'origin': 'center'}
        else:
            out['parent'] = parent or 'minecraft:block/block'
        out.update(extra or {})
        out['ambientocclusion'] = False
        out['textures'] = {'sheet': texture, 'particle': texture}
        elements = []
        for box in part.boxes:
            faces = {}
            for side, (x, y, w, h) in box.uv.items():
                faces[side] = {'uv': [round(x * 16 / self.w, 5), round(y * 16 / self.h, 5), round((x + w) * 16 / self.w, 5), round((y + h) * 16 / self.h, 5)], 'texture': '#sheet'}
            if not faces:
                continue
            e = {'name': box.name, 'from': tidy(box.a), 'to': tidy(box.b)}
            if box.turn:
                e['rotation'] = {'angle': box.turn[1], 'axis': box.turn[0], 'origin': tidy(box.turn[2])}
            e['faces'] = faces
            if box.glow:
                e['neoforge_data'] = {'block_light': 15, 'sky_light': 15}
                e['shade'] = False
            elements.append(e)
        out['elements'] = elements
        return out

    def blockbench(self, part):
        """The same part for Blockbench (free model with the sheet inside)."""
        raw = io.BytesIO()
        self.image.save(raw, 'PNG')
        elements = []
        for i, box in enumerate(part.boxes):
            if not box.uv:
                continue
            e = {'name': box.name, 'type': 'cube', 'uuid': ident(part.name, i), 'from': tidy(box.a), 'to': tidy(box.b), 'autouv': 0, 'color': i % 8,
                 'origin': tidy(box.turn[2]) if box.turn else [8, 8, 8], 'faces': {s: {'uv': [0, 0, 0, 0], 'texture': None} for s in SIDES}}
            if box.turn:
                e['rotation'] = [box.turn[1] if box.turn[0] == k else 0 for k in 'xyz']
            for side, (x, y, w, h) in box.uv.items():
                e['faces'][side] = {'uv': [x, y, x + w, y + h], 'texture': 0}
            elements.append(e)
        return {'meta': {'format_version': '4.10', 'model_format': 'free', 'box_uv': False}, 'name': part.name, 'resolution': {'width': self.w, 'height': self.h},
                'elements': elements, 'outliner': [e['uuid'] for e in elements],
                'textures': [{'name': self.name + '.png', 'id': '0', 'uuid': ident(self.name, 0), 'mode': 'bitmap', 'saved': False,
                              'source': 'data:image/png;base64,' + base64.b64encode(raw.getvalue()).decode()}]}


def tidy(v):
    return [int(x) if float(x).is_integer() else round(float(x), 4) for x in v]


def ident(name, i):
    return str(uuid.uuid5(uuid.NAMESPACE_URL, f'mio_icif/hangar/{name}/{i}'))
