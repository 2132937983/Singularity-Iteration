# SPDX-License-Identifier: Apache-2.0
"""Bake free-format Blockbench cubes into the suit renderer's bone-local quads.

The closest section__bone__lock group names the output stream. A display-hidden
core or unit still exports. Disable export on a cube or group to omit it.
"""
import json
import math
from pathlib import Path
import sys

# Same per-face convention as the existing Gecko importer. This also works when
# running bake.py outside the checkout's working directory.
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
try:
    from gen_suit_armor import PIVOT, apply, gecko_quads, rot_matrix
finally:
    sys.path.pop(0)


def _rotation(item):
    angles = item.get("rotation") or (0, 0, 0)
    if not any(angles):
        return ()
    matrix = rot_matrix(*angles)
    origin = item.get("origin") or (0, 0, 0)
    offset = [a - b for a, b in zip(origin, apply(matrix, origin), strict=True)]
    return ((matrix, offset),)


def _quad(corners, normal, transforms, pivot, lock):
    # BB north is -Z. The wearer's right is +X in free format, -X in MC.
    # Turning by pi about Z preserves handedness. Keep UVs on their corners.
    px, py, pz = pivot
    vertices = []
    for point, u, v in corners:
        for matrix, offset in transforms:
            point = [a + b for a, b in zip(apply(matrix, point), offset, strict=True)]
        x, y, z = point
        vertices.append((-x - px, 24 - y - py, z - pz, u, v))
    for matrix, _ in transforms:
        normal = apply(matrix, normal)
    outward = (-normal[0], -normal[1], normal[2])

    a, b, c, d = vertices
    ux, uy, uz = (b[i] - a[i] for i in range(3))
    vx, vy, vz = (d[i] - a[i] for i in range(3))
    cross = (uy * vz - uz * vy, uz * vx - ux * vz, ux * vy - uy * vx)
    dot = sum(cross[i] * outward[i] for i in range(3))
    if abs(dot) < 1e-9:
        return None  # edge of a zero-thickness cube
    if dot < 0:
        vertices = (a, d, c, b)
    row = {"v": [round(value, 6) for vertex in vertices for value in vertex],
           "n": [round(value, 6) for value in outward]}
    if not all(map(math.isfinite, row["v"] + row["n"])):
        raise ValueError("Non-finite cube coordinates, rotation or UV")
    if lock:
        row["seg"] = lock
    return row


def read(path):
    """Return {full_group_name: [quad, ...]} from a saved .bbmodel, in outliner order."""
    path = Path(path)
    model = json.loads(path.read_bytes())
    width, height = (model["resolution"][axis] for axis in ("width", "height"))
    if min(width, height) <= 0:
        raise ValueError(f"{path}: invalid atlas resolution")
    groups = {g["uuid"]: g for g in model.get("groups", [])}
    elements = {e["uuid"]: e for e in model["elements"]}
    parts = {}
    seen = set()

    def visit(nodes, section=None, parents=()):
        for node in nodes:
            if isinstance(node, dict):
                # Blockbench 5 stores groups separately; older saves inline them.
                group = groups.get(node["uuid"], node)
                if group.get("export") is False:
                    continue
                name = group.get("name", "")
                owner = section
                if "__" in name:
                    fields = name.split("__")
                    if (len(fields) != 3 or not fields[0] or fields[1] not in PIVOT
                            or fields[2] not in ("0", "1", "2")):
                        raise ValueError(f"{path}: expected section__bone__lock, got {name!r}")
                    owner = (name, PIVOT[fields[1]], int(fields[2]))
                visit(node.get("children", []), owner, _rotation(group) + parents)
                continue

            cube = elements[node]
            if cube.get("export") is False:
                continue
            if node in seen:
                raise ValueError(f"{path}: duplicate cube in outliner: {node}")
            seen.add(node)
            if cube.get("type", "cube") != "cube" or cube.get("box_uv"):
                raise ValueError(f"{path}: expected per-face UV cube: {cube.get('name', node)}")
            if section is None:
                raise ValueError(f"{path}: unbound cube: {cube.get('name', node)}")
            key, pivot, lock = section
            transforms = _rotation(cube) + parents
            for corners, normal in gecko_quads(cube, width, height):
                face = _quad(corners, normal, transforms, pivot, lock)
                if face is not None:
                    parts.setdefault(key, []).append(face)

    visit(model["outliner"])
    return parts


if __name__ == "__main__":
    for filename in sys.argv[1:]:
        streams = read(filename)
        print(filename, len(streams), "streams,", sum(map(len, streams.values())), "quads")
