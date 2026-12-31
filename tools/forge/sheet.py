"""Contact sheets of the devices as they are: iso view, front off, front on, side, top and back of each block.

usage: sheet.py <out.png> [--px 3] [--cols 4] [--match text] [blocks...]
"""
import argparse
import json

import numpy as np
from PIL import Image, ImageDraw, ImageFont

import assets as A
import raster as R

FACE = {'front': (0, 0), 'east': (90, 0), 'top': (0, 90), 'back': (180, 0), 'west': (270, 0), 'bottom': (0, -90)}
RUN = {'lit': 'true', 'active': 'true', 'working': 'true', 'running': 'true', 'powered': 'true'}


def flat(block, face, px, want=None):
    yaw, pitch = FACE[face]
    v = R.View(16 * px, 16 * px, yaw, pitch, 16 * px)
    q = R.block_quads(block, want)
    for x in q:
        x.shade = False
    return Image.fromarray(v.draw(q).out())


def iso(block, size, want=None, yaw=30, pitch=30, scale=None):
    v = R.View(size, size, yaw, pitch, scale or size / 1.75)
    return Image.fromarray(v.draw(R.block_quads(block, want)).out())


def props(block):
    d = json.load(open(A.blockstates()[block], encoding='utf-8-sig'))
    out = set()
    for k in d.get('variants', {}):
        out |= {p.split('=')[0] for p in k.split(',') if '=' in p}
    return out


def off_on(block):
    p = props(block) & set(RUN)
    base = {'facing': 'north'}
    return {**base, **{k: 'false' for k in p}}, ({**base, **{k: 'true' for k in p}} if p else None)


def sheet(blocks, px=3, cols=4, faces=('front', 'on', 'east', 'top', 'back'), bg=(112, 116, 122)):
    s = 16 * px
    cw, ch = s * (len(faces) + 1) + 6 * (len(faces) + 1) + 12, s + 22
    rows = (len(blocks) + cols - 1) // cols
    im = Image.new('RGB', (cw * cols, ch * rows), bg)
    d = ImageDraw.Draw(im)
    font = ImageFont.load_default(11)
    for i, b in enumerate(blocks):
        x, y = (i % cols) * cw + 6, (i // cols) * ch + 4
        off, on = off_on(b)
        t = iso(b, s, off)
        im.paste(t, (x, y + 12), t)
        for j, f in enumerate(faces):
            if f == 'on' and on is None:
                continue
            t = flat(b, 'front' if f == 'on' else f, px, on if f == 'on' else off)
            im.paste(t, (x + (s + 6) * (j + 1), y + 12), t)
        d.text((x, y - 2), b.split('/', 1)[-1].replace('block_', ''), fill=(255, 255, 255), font=font)
    return im


if __name__ == '__main__':
    p = argparse.ArgumentParser()
    p.add_argument('out'); p.add_argument('blocks', nargs='*')
    p.add_argument('--px', type=int, default=3); p.add_argument('--cols', type=int, default=4); p.add_argument('--match', default='')
    a = p.parse_args()
    bs = a.blocks or [b for b in A.blockstates() if any(b.startswith(m) for m in a.match.split(','))]
    sheet(bs, a.px, a.cols).save(a.out)
    print(len(bs), 'blocks')
