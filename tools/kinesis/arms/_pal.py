"""Colours that only the things in the hand need, added to the ramps of block.py. Dark to light, six steps."""
import numpy as np
import block
from block import cube

NEW = {
    'iridium': '333c49 556272 8191a1 aebdc9 d3dee6 f6fbfd',      # a cold white alloy: cutters and hulls of the best tools
    'copper':  '37160a 612c14 92491f c0703a e09a63 f6c99a',      # what carries heat away, and what listens
    'teal':    '08201f 103533 1b514b 2b7168 479488 7dc2b3',      # the paint of the survey instruments
    'plate':   '14181d 20262d 323a43 49535e 667280 8d9aa7',      # armour steel, blued
    'glass':   '071820 0e2d3a 1a4a5c 317088 5fa3b8 a6d8e4',
    'ice':     '1d6f95 35a8cf 74d4ef b4eefb e0fbff ffffff',      # glow: superconducting coil
    'ruby':    '7a0d12 b31a1c ea3327 ff6a4a ffab8c ffe4d6',      # glow: pumped crystal
    'amber':   '7a3a04 bd6a0c f09a1e ffc14d ffe08f fff6d2',      # glow: readout
    'night':   '000000 000000 010102 010102 030306 06060c',      # no light comes back from it, whatever shines on it
    'bronze':  '3d1d0b 66340f 96541a c67a2c e59a46 f4b76c',      # cast, for what is swung by hand
    'haft':    '2a1a0d 46301b 644727 826037 a27d4c c19d6a',      # ash wood, oiled: no grain, the grain is smaller than a pixel
    'hide':    '20100a 381d10 52301b 6c4226 885937 a5744c',      # leather round a grip
    'gem':     '0a4a4c 158083 2cb9b4 6ce4d8 b6f7ee ffffff',      # cut diamond: it mirrors, it does not glow
    'resin':   '4a2206 7c400b ad6512 d98d22 f2b84c fbe09a',      # what runs out of a rubber tree
}
GLOWS = {'ice', 'ruby', 'amber', 'night'}
block.PAL.update({k: np.array([[int(c[i:i + 2], 16) for i in (0, 2, 4)] for c in v.split()], np.uint8) for k, v in NEW.items()})
block.GLOW.update(GLOWS)
block.MATS.update({k: block.Look(k in GLOWS) for k in NEW})
block.LETTER.update({'j': ('amber', 1), 'J': ('amber', 3)})


def lit(q, k=1):
    """The game lights what looks to the side at half strength: those faces start a step or two higher."""
    for f in q:
        if abs(f.normal[0]) > .9:
            f.tone += k
    return q


def cols(h, s, top=None, foot=None):
    """A picture of h rows that are all alike: one letter for each column; another first and last row."""
    r = [s] * h
    if top:
        r[0] = top
    if foot:
        r[-1] = foot
    return r


def sides(h, s, top=None, foot=None):
    """The same picture for both sides of a thing in the plane of y and z; s runs from the front (+z) to the back."""
    o = lambda t: t and t[::-1]
    return dict(left=cols(h, s, top, foot), right=cols(h, o(s), o(top), o(foot)))


def calm(q, most=6):
    """Small faces without the slanting mirror: a lit top, a dark foot, two flanks. On a face of a few pixels the slant reads as noise."""
    from paint import Tile
    for f in q:
        n = f.normal
        if f.art or f.plain or abs(n[1]) > .5 or f.mat in block.GLOW:
            continue
        t = Tile(f, 1)
        if 3 <= min(t.W, t.H) <= most:
            d = lambda k: str(max(0, min(5, f.tone + k)))
            e = t.W >= 4
            mid = (d(1) + d(0) * (t.W - 2) + d(1)) if e else d(0) * t.W
            f.art = [(d(1) + d(2) * (t.W - 2) + d(1)) if e else d(2) * t.W] + [mid] * (t.H - 2) + [d(-1) * t.W]
    return q


def done(a, most=5):
    """The last step of every one of them: small faces calmed, the other side mirrored."""
    for p in a.parts:
        calm(p.faces, most)
    a.shy = True                                         # what opens takes its glow with it: no part is stained by the light of another
    return a.mirror()


def haft(z0, z1, wrap=None, r=1, mat='haft'):
    """A wooden haft along z. wrap: from where to where it is bound with leather."""
    q = cube(-r, -r - .25, z0, r, r + .25, z1, mat, base=3)
    if wrap:
        q += cube(-r - .25, -r - .5, wrap[0], r + .25, r + .5, wrap[1], 'hide', base=3)
    return q
