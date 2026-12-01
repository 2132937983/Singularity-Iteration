"""Shared by check_mn1.py and preview_mn1.py: reads the parts of batch MN1 (docs/art/batches/MN1.md).

Variant a was chosen and is part of the mod since 0.1.11.254: its files are read where the game has them.
"""
import json
import math
import os

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
BASE = os.path.join(ROOT, "docs/art/mn1")
BLOCK = os.path.join(ROOT, "src/main/resources/assets/mio_icif/models/block/producer")
TEXTURES = os.path.join(ROOT, "src/main/resources/assets/mio_icif/textures/block/producer/miner")
PROJECTS = os.path.join(ROOT, "tools/models/miner")
SPEC = json.load(open(os.path.join(BASE, "spec.json"), encoding="utf-8"))
AXES = {"x": 0, "y": 1, "z": 2}
# corners of each face as (x, y, z) picks of from (0) / to (1): top left, top right, bottom right, bottom left,
# as the texture's own corners lie on the face in Minecraft
FACES = {
    "north": ((1, 1, 0), (0, 1, 0), (0, 0, 0), (1, 0, 0)), "south": ((0, 1, 1), (1, 1, 1), (1, 0, 1), (0, 0, 1)),
    "west": ((0, 1, 0), (0, 1, 1), (0, 0, 1), (0, 0, 0)), "east": ((1, 1, 1), (1, 1, 0), (1, 0, 0), (1, 0, 1)),
    "up": ((0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1)), "down": ((0, 0, 1), (1, 0, 1), (1, 0, 0), (0, 0, 0)),
}
NORMALS = {"north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0), "up": (0, 1, 0), "down": (0, -1, 0)}


def part_path(variant, part):
    if part.startswith("body"):
        return os.path.join(BLOCK, part.replace("body", "block_miner_elc") + ".json")
    return os.path.join(BLOCK, "miner", part + ".json")


def texture_path(variant, ref):
    return os.path.join(TEXTURES, ref[len(SPEC["texture_prefix"]):] + ".png")


def load(variant, part):
    with open(part_path(variant, part), encoding="utf-8") as f:
        return json.load(f)


def elements(model):
    """A plain model, or all children of a neoforge:composite one, with the textures each of them sees."""
    out = [(e, model.get("textures", {})) for e in model.get("elements", [])]
    for child in model.get("children", {}).values():
        seen = {**model.get("textures", {}), **child.get("textures", {})}
        out += [(e, seen) for e in child.get("elements", [])]
    return out


def resolve(ref, textures):
    for _ in range(8):
        if not ref.startswith("#"):
            return ref
        ref = textures.get(ref[1:], "")
    return ""


def rotate(p, rot):
    """A point turned by an element's rotation."""
    if not rot or not rot.get("angle"):
        return tuple(p)
    a, axis = math.radians(rot["angle"]), AXES[rot["axis"]]
    o = rot.get("origin", [8, 8, 8])
    q = [p[i] - o[i] for i in range(3)]
    i, j = (axis + 1) % 3, (axis + 2) % 3
    u, v = q[i], q[j]
    q[i], q[j] = u * math.cos(a) - v * math.sin(a), u * math.sin(a) + v * math.cos(a)
    if rot.get("rescale"):
        k = 1 / math.cos(a)
        q[i] *= k
        q[j] *= k
    return tuple(q[n] + o[n] for n in range(3))


def corners(e):
    ends = (e["from"], e["to"])
    return [rotate((ends[a][0], ends[b][1], ends[c][2]), e.get("rotation")) for a in (0, 1) for b in (0, 1) for c in (0, 1)]


def default_uv(face, a, b):
    return {"north": (16 - b[0], 16 - b[1], 16 - a[0], 16 - a[1]), "south": (a[0], 16 - b[1], b[0], 16 - a[1]),
            "west": (a[2], 16 - b[1], b[2], 16 - a[1]), "east": (16 - b[2], 16 - b[1], 16 - a[2], 16 - a[1]),
            "up": (a[0], a[2], b[0], b[2]), "down": (a[0], 16 - b[2], b[0], 16 - a[2])}[face]


def face_size(face, a, b):
    d = [b[i] - a[i] for i in range(3)]
    return {"north": (d[0], d[1]), "south": (d[0], d[1]), "west": (d[2], d[1]), "east": (d[2], d[1]),
            "up": (d[0], d[2]), "down": (d[0], d[2])}[face]


_images = {}


def image(variant, ref):
    path = texture_path(variant, ref)
    if path not in _images:
        _images[path] = Image.open(path).convert("RGBA")
    return _images[path]


def variants():
    return ["a"]
