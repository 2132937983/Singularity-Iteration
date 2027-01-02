"""
PROJECT BASTION IV: the one picture of the base. 256 x 256, two texels to a pixel of a block, the places as in Paint.java. Three sheets that run on over many blocks and plain
colours; the form does the rest.  python3 tools/bastion/paint.py
"""
import os
import numpy as np
from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), '../../src/main/resources/assets/mio_icif/textures/block/bastion/cube.png')
rgb = lambda h: np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], float)
rng = np.random.default_rng(488)


def run(n, colours, slope, parts, streak):
    """A sheet that closes on itself: long slanting steps of light, and strokes of the roller along it. parts: how much of it each step takes, one after the other."""
    a = np.zeros((n, n, 3))
    edge = np.cumsum(parts) / sum(parts)
    lines = rng.integers(0, len(streak), n * 2)
    for y in range(n):
        for x in range(n):
            t = ((x * slope[0] + y * slope[1]) % n) / n
            k = int(np.searchsorted(edge, t, 'right'))
            a[y, x] = rgb(colours[min(k, len(colours) - 1)]) + streak[lines[y * 2 + (1 if (x + lines[y] * 37) % n > n // 2 else 0)]]
    return a


def deck(n):
    """Trodden steel: one tone, and short ridges that lie across each other."""
    a = np.zeros((n, n, 3)) + rgb('7C858D')
    for y in range(n):
        for x in range(n):
            i, j = x // 8, y // 8
            u, v = x % 8, y % 8
            if (i + j) % 2: u, v = v, u
            if 2 <= u < 6 and v == 3: a[y, x] = rgb('8E979F')
            if 2 <= u < 6 and v == 4: a[y, x] = rgb('6A737B')
    return a


def units():
    """Sixteen units and the gaps between them, seen from the front."""
    a = np.zeros((32, 32, 3)) + rgb('0F1214')
    for i in range(4):
        for j in range(4):
            x, y = i * 8 + 1, j * 8 + 1
            a[y:y + 6, x:x + 6] = rgb('5A646C')
            a[y, x:x + 6] = rgb('8E99A2'); a[y:y + 6, x] = rgb('7A858E'); a[y + 5, x:x + 6] = rgb('363E44'); a[y:y + 6, x + 5] = rgb('434C53')
            a[y + 2:y + 4, x + 2:x + 4] = rgb('20262A')
    return a


SWATCH = '''F8FAFB EEF2F5 CBD3D9 B3BDC5  6B767E 14181B BFC8CE 9AA5AD
            6E7880 565F66 2C3237 1E2327  101315 23292D 5F6970 8A959D
            A3ACB3 929BA3 636C74 525A61  343A40 C27243 E8A26E 6A3419
            A9C4D0 F6FBFF 8C98A0 9FE8FF  A8B3BB 626D76 D6DEE4 BFD0DC
            C9D6E0 D9D2E8 8E99A2 4A545B  8FDBF5 C0603A'''.split()


def main():
    a = np.zeros((256, 256, 3))
    a[0:128, 0:128] = run(128, ['EDF1F4', 'F1F4F6', 'F4F7F8', 'F1F4F6'], (1, 2), [5, 3, 5, 3], [0, 0, 0, -1, 1, -2])
    a[0:128, 128:256] = deck(128)
    a[128:192, 0:64] = run(64, ['3A4147', '3F474D', '444C53', '3F474D'], (1, 2), [5, 3, 5, 3], [0, 0, 0, -1, 1])
    a[128:160, 64:96] = np.roll(units(), (4, 4), (0, 1))
    a[128:160, 96:128] = run(32, ['7A838B', '808991', '868F97', '808991'], (1, 2), [5, 3, 5, 3], [0, 0, 0, -1, 1])
    for i, c in enumerate(SWATCH):
        x, y = 128 + i % 8 * 16, 128 + i // 8 * 16
        a[y:y + 16, x:x + 16] = rgb(c)
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    im = Image.fromarray(np.clip(a, 0, 255).round().astype('uint8'))
    im.save(OUT, optimize=True)
    print(OUT, os.path.getsize(OUT))


main()
