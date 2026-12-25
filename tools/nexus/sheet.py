#!/usr/bin/env python3
"""Puts pictures of build/ui-preview side by side: sheet.py <out.png> <columns> <picture or folder>... [--crop WxH] [--half]"""
import os
import sys
from PIL import Image, ImageDraw

args = sys.argv[1:]
crop = None
shrink = 1
if '--half' in args:
    args.remove('--half')
    shrink = 2
if '--crop' in args:
    at = args.index('--crop')
    crop = tuple(int(v) for v in args[at + 1].split('x'))
    del args[at:at + 2]
out, columns, files = args[0], int(args[1]), []
for name in args[2:]:
    files += sorted(os.path.join(name, f) for f in os.listdir(name) if f.endswith('.png')) if os.path.isdir(name) else [name]
pictures = []
for name in files:
    picture = Image.open(name).convert('RGB')
    if crop:
        w, h = picture.size
        picture = picture.crop(((w - crop[0]) // 2, (h - crop[1]) // 2, (w + crop[0]) // 2, (h + crop[1]) // 2))
    if shrink > 1:
        picture = picture.resize((picture.size[0] // shrink, picture.size[1] // shrink), Image.LANCZOS)
    pictures.append((os.path.basename(name)[:-4], picture))
w, h = max(p.size[0] for _, p in pictures), max(p.size[1] for _, p in pictures) + 12
sheet = Image.new('RGB', (columns * w, -(-len(pictures) // columns) * h), (24, 26, 28))
draw = ImageDraw.Draw(sheet)
for i, (name, picture) in enumerate(pictures):
    x, y = i % columns * w, i // columns * h
    draw.text((x + 3, y), name, fill=(220, 220, 220))
    sheet.paste(picture, (x, y + 12))
sheet.save(out)
print(out, sheet.size, len(pictures))
