# SPDX-License-Identifier: Apache-2.0
"""Compares two sets of preview pictures (visual regression).

    python tools/nexus/compare.py <before> <after> [--sheet out.png] [--limit 0.002] [--only text]

<before> and <after> are folders of runUiPreview (build/ui-preview/<out>). The list gives each picture that changed with the
share of its pixels that differ, and the rectangle round them. --sheet draws before and after side by side for those pictures.
The exit code is 1 when a picture changed by more than --limit, or is missing.
"""
import argparse
import pathlib
import sys

from PIL import Image, ImageChops, ImageDraw


def main():
    p = argparse.ArgumentParser()
    p.add_argument("before", type=pathlib.Path)
    p.add_argument("after", type=pathlib.Path)
    p.add_argument("--sheet", type=pathlib.Path)
    p.add_argument("--limit", type=float, default=0.0)
    p.add_argument("--only", default="")
    a = p.parse_args()
    old = {f.relative_to(a.before).as_posix(): f for f in a.before.rglob("*.png")}
    new = {f.relative_to(a.after).as_posix(): f for f in a.after.rglob("*.png")}
    changed, bad = [], 0
    for name in sorted(old.keys() | new.keys()):
        if a.only not in name:
            continue
        if name not in old or name not in new:
            print("only in", "after" if name in new else "before", name)
            bad += name not in new
            continue
        x, y = Image.open(old[name]).convert("RGB"), Image.open(new[name]).convert("RGB")
        if x.size != y.size:
            print("size", x.size, y.size, name)
            changed.append((1.0, name, x, y, None))
            continue
        d = ImageChops.difference(x, y).convert("L").point(lambda v: 255 if v > 8 else 0)
        box = d.getbbox()
        if box is None:
            continue
        share = d.histogram()[255] / (d.width * d.height)
        changed.append((share, name, x, y, box))
    changed.sort(key=lambda c: -c[0])
    for share, name, _, _, box in changed:
        print(f"{share:7.3%}  {name}  {box}")
        bad += share > a.limit
    print(len(changed), "changed of", len(old.keys() & new.keys()))
    if a.sheet and changed:
        # the part that changed, with some of what is round it
        rows = []
        for share, name, x, y, box in changed[:40]:
            l, t, r, b = box or (0, 0, *x.size)
            part = (max(0, l - 60), max(0, t - 30), min(x.width, r + 60), min(x.height, b + 30))
            rows.append((name, x.crop(part), y.crop(part)))
        width, height = max(2 * r[1].width + 12 for r in rows), sum(r[1].height + 18 for r in rows)
        sheet = Image.new("RGB", (width, height), (24, 26, 30))
        draw, at = ImageDraw.Draw(sheet), 0
        for name, x, y in rows:
            draw.text((4, at + 3), name, fill=(220, 220, 220))
            sheet.paste(x, (0, at + 18))
            sheet.paste(y, (x.width + 12, at + 18))
            at += x.height + 18
        sheet.save(a.sheet)
        print(a.sheet, sheet.size)
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
