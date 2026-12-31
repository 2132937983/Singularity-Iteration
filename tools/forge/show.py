"""Devices large, at rest and at work, from the files the game loads.

usage: show.py <out.png> [--t 3.2] [--load 1] [--size 220] [--cols 2] [--top] <block or text> [...]"""
import argparse

from PIL import Image, ImageDraw

import assets as A
import motion
import raster as R
import sheet

FRONT, LEFT, RIGHT, TOP = (0, 0), (32, 28), (-32, 28), (0, 90)


def frame_of(block, want, t=3.2, load=1.0, id=5, **state):
    """The parts of a block that has worked for t seconds."""
    m = A.machine(A.state_models(block, want)[0][0])
    if not m:
        return None
    return motion.play(m[0], [(0, {'run': False}), (0.01, {'run': True, 'load': load, 'level': 0.7, **state})], [0, t], id)[1]


def image(block, want, view, size, frame=None, scale=None, tick=0):
    yaw, pitch = view
    v = R.View(size, size, yaw, pitch, scale or (size if yaw % 90 == 0 and pitch % 90 == 0 else size / 1.72))
    q = R.block_quads(block, want, pick=(lambda ref: at_tick(ref, tick)) if tick else None, frame=frame)
    if view in (FRONT, TOP):
        v.light = 1.18   # the picture of the face as it was drawn
    return Image.fromarray(v.draw(q).out())


def at_tick(ref, tick):
    if A.raw('textures', ref, '.png') is None:
        return None
    fr = A.frames(ref)
    tick %= sum(t for _, t in fr)
    for f, t in fr:
        if tick < t:
            return f
        tick -= t


def card(b, size=220, t=3.2, load=1.0, top=False, **state):
    off, on = sheet.off_on(b)
    f = frame_of(b, on or off, t, load, **state)
    s = size * 3 // 4
    ims = [image(b, off, FRONT, s // 16 * 16), image(b, on or off, FRONT, s // 16 * 16, f, tick=7), image(b, off, LEFT, size), image(b, on or off, RIGHT, size, f, tick=7)]
    if top:
        ims.append(image(b, off, TOP, s // 16 * 16))
    w = sum(i.width for i in ims) + 8 * (len(ims) + 1)
    im = Image.new('RGB', (w, size + 6), (112, 128, 146))
    x = 8
    for i in ims:
        im.paste(i, (x, (size - i.height) // 2 + 3), i)
        x += i.width + 8
    ImageDraw.Draw(im).text((6, 1), b.split('/')[-1].replace('block_', ''), fill=(235, 240, 245))
    return im


def grid(cards, cols):
    im = Image.new('RGB', (cards[0].width * cols, cards[0].height * ((len(cards) + cols - 1) // cols)), (112, 128, 146))
    for i, c in enumerate(cards):
        im.paste(c, ((i % cols) * cards[0].width, (i // cols) * c.height))
    return im


if __name__ == '__main__':
    p = argparse.ArgumentParser()
    p.add_argument('out'); p.add_argument('blocks', nargs='+'); p.add_argument('--t', type=float, default=3.2); p.add_argument('--load', type=float, default=1)
    p.add_argument('--size', type=int, default=220); p.add_argument('--cols', type=int, default=2); p.add_argument('--top', action='store_true')
    a = p.parse_args()
    names = [b for w in a.blocks for b in ([w] if w in A.blockstates() else [b for b in A.blockstates() if w in b])]
    grid([card(b, a.size, a.t, a.load, a.top) for b in names], a.cols).save(a.out)
