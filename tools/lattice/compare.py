#!/usr/bin/env python3
"""PROJECT BASTION II: pictures of the same place side by side. compare.py OUT.jpg "title=first.png,second.png" ...: one column for each title.
Where a picture has words of its own: "words@file.png"; they stand in its lower left corner."""
import sys
from PIL import Image, ImageDraw, ImageFont
W, H, G = 720, 450, 10
cols = [a.split('=', 1) for a in sys.argv[2:]]; rows = max(len(c[1].split(',')) for c in cols)
font = next(ImageFont.truetype(p, 26) for p in ('/System/Library/Fonts/PingFang.ttc', '/System/Library/Fonts/Hiragino Sans GB.ttc', '/System/Library/Fonts/STHeiti Medium.ttc') if __import__('os').path.exists(p))
im = Image.new('RGB', ((W + G) * len(cols) + G, (H + G) * rows + 54), (18, 20, 22)); d = ImageDraw.Draw(im)
for c, (title, files) in enumerate(cols):
    d.text((G + c * (W + G), 11), title, font=font, fill=(230, 236, 240))
    for r, f in enumerate(files.split(',')):
        words, _, f = f.rpartition('@'); x, y = G + c * (W + G), 52 + r * (H + G)
        im.paste(Image.open(f).convert('RGB').resize((W, H), Image.LANCZOS), (x, y))
        if words: d.rectangle((x, y + H - 44, x + 24 + d.textlength(words, font=font), y + H), fill=(18, 20, 22)); d.text((x + 12, y + H - 38), words, font=font, fill=(230, 236, 240))
im.save(sys.argv[1], quality=86)
