#!/usr/bin/env python3
"""Puts the parts of a batch MN1 variant together (docs/art/mn1/spec.json) and draws them: raised, working and folded, each
from four sides, to one scale, with a block's outline for comparison. Only to judge shapes and textures; the game lights
the machine differently and moves the parts.

Usage, from the folder that holds docs/ and tools/:  python3 tools/art/preview_mn1.py [variant ...]
Writes docs/art/previews/MN1-<variant>.png. Needs Pillow.
"""
import math
import os
import sys

from PIL import Image, ImageDraw

import mn1_common as m

STATES = ("raised", "working", "folded")
# name, turn around y, tilt down (degrees)
VIEWS = (("front 3/4", 35, 25), ("front", 0, 0), ("side", 90, 0), ("back 3/4", 215, 25))
SCALE, CELL_W, CELL_H = 7, 250, 440
SHADE = {"up": 1.0, "north": 0.82, "south": 0.82, "west": 0.66, "east": 0.66, "down": 0.5}


def quads(variant, state):
    """Each texture pixel of each face as (four corners, colour, normal) in assembled coordinates."""
    out = []
    for part, info in m.SPEC["parts"].items():
        name = "body_on" if part == "body" and state == "working" else part
        if state not in info.get("states", []) or not os.path.exists(m.part_path(variant, name)):
            continue
        for e, textures in m.elements(m.load(variant, name)):
            a, b, ends = e["from"], e["to"], (e["from"], e["to"])
            for face, data in e.get("faces", {}).items():
                ref = m.resolve(data.get("texture", ""), textures)
                try:
                    im = m.image(variant, ref)
                except (OSError, IndexError):
                    continue
                uv = data.get("uv") or m.default_uv(face, a, b)
                tl, tr, br, bl = [[ends[k][i] for i, k in enumerate(c)] for c in m.FACES[face]]
                turn = data.get("rotation", 0) // 90 % 4
                size = m.face_size(face, a, b)
                cols, rows = max(1, round(size[0])), max(1, round(size[1]))
                if 0 in size:
                    continue
                glow = "block_light" in (data.get("neoforge_data") or {}) or "block_light" in (e.get("neoforge_data") or {})
                normal = [x - y for x, y in zip(m.rotate(m.NORMALS[face], {**(e.get("rotation") or {}), "origin": [0, 0, 0], "rescale": False}), (0, 0, 0))]

                def point(s, t):
                    p = [(tl[i] * (1 - s) + tr[i] * s) * (1 - t) + (bl[i] * (1 - s) + br[i] * s) * t for i in range(3)]
                    return [v + info["at"][i] for i, v in enumerate(m.rotate(p, e.get("rotation")))]

                for j in range(rows):
                    for i in range(cols):
                        s, t = (i + .5) / cols, (j + .5) / rows
                        for _ in range(turn):
                            s, t = t, 1 - s
                        px = min(im.width - 1, max(0, int((uv[0] + (uv[2] - uv[0]) * s) * im.width / 16)))
                        py = min(im.height - 1, max(0, int((uv[1] + (uv[3] - uv[1]) * t) * im.height / 16)))
                        colour = im.getpixel((px, py))
                        if colour[3] == 0:
                            continue
                        k = 1.0 if glow else SHADE[face]
                        out.append(([point(x / cols, y / rows) for x, y in ((i, j), (i + 1, j), (i + 1, j + 1), (i, j + 1))],
                                    tuple(int(c * k) for c in colour[:3]) + (colour[3],), normal))
    return out


def view(p, yaw, pitch):
    """Screen x, screen y and depth (larger is farther) of a point; yaw 0 looks at the north side."""
    x, y, z = p[0] - 8, p[1], p[2] - 8
    a, b = math.radians(yaw), math.radians(pitch)
    right = -x * math.cos(a) + z * math.sin(a)
    depth = x * math.sin(a) + z * math.cos(a)
    return right, y * math.cos(b) + depth * math.sin(b), depth * math.cos(b) - y * math.sin(b)


def draw(variant):
    sheet = Image.new("RGB", (CELL_W * len(VIEWS), CELL_H * len(STATES)), (94, 104, 112))
    for row, state in enumerate(STATES):
        faces = quads(variant, state)
        for col, (label, yaw, pitch) in enumerate(VIEWS):
            big = Image.new("RGBA", (CELL_W, CELL_H), (94, 104, 112, 255))
            cx, base = CELL_W // 2, CELL_H - 62
            screen = lambda p: (cx + p[0] * SCALE, base - p[1] * SCALE)
            frame = ImageDraw.Draw(big)
            box = [(x, y, z) for x in (0, 16) for y in (0, 16) for z in (0, 16)]
            for i, p in enumerate(box):
                for q in box[i + 1:]:
                    if sum(u != v for u, v in zip(p, q)) == 1:
                        frame.line([screen(view(p, yaw, pitch)), screen(view(q, yaw, pitch))], fill=(130, 142, 150, 255))
            shown = []
            for pts, colour, normal in faces:
                n = view([normal[0] + 8, normal[1], normal[2] + 8], yaw, pitch)
                if n[2] > -1e-6:
                    continue   # faces away
                seen = [view(p, yaw, pitch) for p in pts]
                shown.append((sum(p[2] for p in seen) / 4, seen, colour))
            for _, seen, colour in sorted(shown, key=lambda f: -f[0]):
                if colour[3] == 255:
                    ImageDraw.Draw(big).polygon([screen(p) for p in seen], fill=colour)
                else:
                    layer = Image.new("RGBA", big.size, (0, 0, 0, 0))
                    ImageDraw.Draw(layer).polygon([screen(p) for p in seen], fill=colour)
                    big.alpha_composite(layer)
            ImageDraw.Draw(big).text((8, 8), f"{variant.upper()}  {state}  {label}", fill=(240, 244, 246, 255))
            sheet.paste(big.convert("RGB"), (col * CELL_W, row * CELL_H))
    folder = os.path.join(m.ROOT, "docs/art/previews")
    os.makedirs(folder, exist_ok=True)
    path = os.path.join(folder, f"MN1-{variant}.png")
    sheet.save(path)
    print(os.path.relpath(path, m.ROOT))


if __name__ == "__main__":
    names = sys.argv[1:] or m.variants()
    if not names:
        sys.exit("nothing to draw: no folder of docs/art/mn1 has models/")
    for name in names:
        draw(name)
