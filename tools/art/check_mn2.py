#!/usr/bin/env python3
"""Check batch MN2 (the parts of the advanced miner), docs/art/batches/MN2.md. All sizes come from docs/art/mn2/spec.json.

Usage, from the folder that holds docs/ and tools/:
  python3 tools/art/check_mn2.py
Checks all parts of the chosen variant b. Prints OK, or one line per problem and exits 1. Needs Pillow.
"""
import argparse
import json
import math
import os
import sys

from PIL import Image

import mn2_common as m

EPS = 1e-4


def overlap(e, at, box_from, box_to):
    """Whether the bounds of an element, moved by at, reach into a box (a turned element counts with its whole bounds)."""
    pts = [[p[i] + at[i] for i in range(3)] for p in m.corners(e)]
    return all(min(p[i] for p in pts) < box_to[i] - EPS and max(p[i] for p in pts) > box_from[i] + EPS for i in range(3))


def check_part(variant, part, info):
    where = f"{variant}/{part}"
    try:
        model = m.load(variant, part)
    except FileNotFoundError:
        return [f"{where}: missing"], None
    except ValueError as e:
        return [f"{where}: not valid JSON ({e})"], None
    out, found = [], m.elements(model)
    if not found:
        return [f"{where}: no elements"], None
    if len(found) > info["elements"]:
        out.append(f"{where}: {len(found)} elements, at most {info['elements']}")
    if "particle" not in model.get("textures", {}):
        out.append(f"{where}: no particle texture")
    for e, textures in found:
        name = f"{where} '{e.get('name', '?')}'"
        a, b = e["from"], e["to"]
        size = [b[i] - a[i] for i in range(3)]
        if any(s < 0 for s in size):
            out.append(f"{name}: from is larger than to")
            continue
        if any(v < -16 or v > 32 for v in a + b):
            out.append(f"{name}: coordinates must be -16 to 32")
        if 0 not in size and min(size) < 1:
            out.append(f"{name}: thinner than 1 unit {size}")
        rot = e.get("rotation")
        if rot and (rot.get("angle") not in (-45, -22.5, 0, 22.5, 45) or rot.get("axis") not in m.AXES):
            out.append(f"{name}: a block model turns around one axis by -45, -22.5, 0, 22.5 or 45 degrees, not {rot}")
            continue
        for p in m.corners(e):
            if any(p[i] < info["from"][i] - EPS or p[i] > info["to"][i] + EPS for i in range(3)):
                out.append(f"{name}: reaches out of {info['from']}..{info['to']}")
                break
        ring = info.get("ring")
        if ring:
            # rings turn every way around the middle of their file, so only the distance from it counts
            far, near = max(math.dist(p, (8, 8, 8)) for p in m.corners(e)), m.nearest(e, (0, 0, 0), (8, 8, 8))
            if far > ring["outer"] + EPS or near < ring["inner"] - EPS:
                out.append(f"{name}: {near:.2f} to {far:.2f} from (8, 8, 8), must be {ring['inner']} to {ring['outer']}")
        core = m.SPEC["core"]
        if part in core["clear_parts"]:
            near = m.nearest(e, info["at"], core["raised"]["center"])
            if near < core["clear"] - EPS:
                out.append(f"{name}: {near:.2f} from the middle of the core, at least {core['clear']}")
        shaft = m.SPEC["shaft"]
        if part in shaft["parts"] and overlap(e, info["at"], shaft["from"], shaft["to"]):
            out.append(f"{name}: in the way of the light of the core ({shaft['from']}..{shaft['to']} assembled stays free)")
        for face, data in e.get("faces", {}).items():
            if face not in m.FACES:
                out.append(f"{name}: unknown face {face}")
                continue
            ref = m.resolve(data.get("texture", ""), textures)
            if not ref.startswith(m.SPEC["texture_prefix"]):
                out.append(f"{name} {face}: texture '{data.get('texture')}' is '{ref}', expected {m.SPEC['texture_prefix']}...")
                continue
            if not os.path.exists(m.texture_path(variant, ref)):
                out.append(f"{name} {face}: {os.path.relpath(m.texture_path(variant, ref), m.ROOT)} is missing")
                continue
            # one texture pixel for each unit
            w, h = m.image(variant, ref).size
            uv = data.get("uv") or m.default_uv(face, a, b)
            if any(v < -EPS or v > 16 + EPS for v in uv):
                out.append(f"{name} {face}: uv {list(uv)} leaves 0 to 16 (give the face its own uv)")
                continue
            pixels = (abs(uv[2] - uv[0]) * w / 16, abs(uv[3] - uv[1]) * h / 16)
            if data.get("rotation", 0) in (90, 270):
                pixels = pixels[::-1]
            want = m.face_size(face, a, b)
            # the pieces of a ring have odd sizes
            if 0 not in want and any(abs(pixels[i] - want[i]) > (0.6 if ring else 0.01) for i in (0, 1)):
                out.append(f"{name} {face}: {want[0]:g} x {want[1]:g} units show {pixels[0]:g} x {pixels[1]:g} pixels, should be the same")
    return out, found


def check_flush(variant, part, found):
    """Cables meet the body in the middle of its sides, so these must lie on the block's edge."""
    rule, out = m.SPEC["flush"], []
    (lo, hi), (bottom, top) = rule["span"], rule["height"]
    for face in rule["faces"]:
        axis, side = {"west": (0, 0), "east": (0, 1), "south": (2, 1)}[face]
        across = 2 - axis
        missing = 0
        for s in range(lo, hi):
            for y in range(bottom, top):
                missing += not any(face in e.get("faces", {}) and not (e.get("rotation") or {}).get("angle")
                                   and (e["to"][axis] == 16 if side else e["from"][axis] == 0)
                                   and e["from"][across] <= s and e["to"][across] >= s + 1 and e["from"][1] <= y and e["to"][1] >= y + 1
                                   for e, _ in found)
        if missing:
            out.append(f"{variant}/{part}: {face} side: {missing} of {(hi - lo) * (top - bottom)} cells of {lo}..{hi} x y {bottom}..{top} are not on the block's edge")
    return out


def check_png(path):
    rel, out = os.path.relpath(path, m.ROOT), []
    im = Image.open(path)
    if im.mode != "RGBA" or im.info.get("interlace"):
        out.append(f"{rel}: must be 8-bit RGBA, not interlaced (is {im.mode})")
    if any(s % 16 or s > 64 for s in im.size):
        out.append(f"{rel}: {im.size[0]} x {im.size[1]}, sides must be 16, 32, 48 or 64")
    glass = "glass" in os.path.basename(path)
    colours = set(im.convert("RGBA").getdata())
    if not glass and any(0 < c[3] < 255 for c in colours):
        out.append(f"{rel}: half transparent pixels (only in a file with 'glass' in its name)")
    if any(c[3] and c[:3] == (0, 0, 0) for c in colours):
        out.append(f"{rel}: pure black")
    return out


def check_project(variant, part):
    path = os.path.join(m.PROJECTS, part + ".bbmodel")
    rel = os.path.relpath(path, m.ROOT)
    if not os.path.exists(path):
        return [f"{rel}: missing"]
    try:
        project = json.load(open(path, encoding="utf-8"))
    except ValueError as e:
        return [f"{rel}: not valid JSON ({e})"]
    out = []
    if project.get("meta", {}).get("model_format") != "java_block":
        out.append(f"{rel}: model_format must be java_block")
    if not project.get("textures") or any(not str(t.get("source", "")).startswith("data:image/png;base64,") for t in project["textures"]):
        out.append(f"{rel}: the textures must be embedded")
    try:
        boxes = sorted((e["from"], e["to"]) for e, _ in m.elements(m.load(variant, part)))
        if boxes != sorted((e["from"], e["to"]) for e in project.get("elements", [])):
            out.append(f"{rel}: its boxes differ from models/{part}.json")
    except (OSError, ValueError, KeyError):
        pass   # reported elsewhere, or an element without from / to
    return out


def check_variant(variant, stage):
    out, models, faces = [], {}, 0
    for part, info in m.SPEC["parts"].items():
        if info["stage"] > stage or info.get("optional") and not os.path.exists(m.part_path(variant, part)):
            continue
        problems, found = check_part(variant, part, info)
        out += problems + check_project(variant, part)
        if found:
            models[part] = found
            if "raised" in info.get("states", []):
                faces += sum(len(e.get("faces", {})) for e, _ in found)
    if faces > m.SPEC["max_faces_raised"]:
        out.append(f"{variant}: {faces} faces when raised, at most {m.SPEC['max_faces_raised']}")
    for part in m.SPEC["flush"]["parts"]:
        if part in models:
            out += check_flush(variant, part, models[part])
    if "body" in models and "body_on" in models:
        shape = lambda p: sorted(str((e.get("name"), e["from"], e["to"], e.get("rotation"))) for e, _ in models[p])
        if shape("body") != shape("body_on"):
            out.append(f"{variant}: body and body_on must have the same elements (only textures and light differ)")
    # these are drawn in the colour of the machine's state, so they must be light and without a colour of their own
    for part, info in m.SPEC["parts"].items():
        if not info.get("tinted"):
            continue
        for ref in sorted({m.resolve(f.get("texture", ""), t) for e, t in models.get(part, []) for f in e.get("faces", {}).values()}):
            try:
                colours = {c[:3] for c in m.image(variant, ref).getdata() if c[3]}
            except (OSError, IndexError):
                continue   # reported above
            if any(max(c) - min(c) > 8 or min(c) < 160 for c in colours):
                out.append(f"{variant}/{part}: the texture {ref} must be white to light grey only (the game gives it its colour)")
    try:
        if not json.load(open(os.path.join(m.BASE, "variant.json"), encoding="utf-8")).get("name"):
            raise ValueError
    except (OSError, ValueError):
        out.append(f"{variant}/variant.json: needs a \"name\"")
    folder = m.TEXTURES
    names = sorted(os.listdir(folder)) if os.path.isdir(folder) else []
    for name in names:
        if name.endswith(".png"):
            out += check_png(os.path.join(folder, name))
        if name.lower() != name or " " in name:
            out.append(f"{variant}/textures/{name}: lower case and underscores only")
    print(f"{variant}: {len(models)} parts, {faces} faces when raised, {len(out)} problem(s)")
    return out


def main():
    args = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    args.add_argument("variants", nargs="*")
    args.add_argument("--stage", type=int, choices=(1, 2), default=2)
    args = args.parse_args()
    names = args.variants or m.variants()
    problems = [p for v in names for p in check_variant(v, args.stage)]
    if not names:
        problems.append("nothing to check: no folder of docs/art/mn2 has models/")
    print("\n".join(problems) if problems else "OK")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
