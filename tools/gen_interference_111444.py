#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
"""0.1.11.444: textures/effect/interference.png, the pattern of five waves for the first-person arms.

The world draws this pattern in a shader (shaders/field/field.glsl, quasi). The arm in first person is drawn after the level by
vanilla render types and needs it as a texture. Five waves at 36 degrees never repeat; whole-numbered wave vectors close to them do,
so the texture tiles. Usage: python3 tools/gen_interference_111444.py [repo]
"""
import math
import sys
from pathlib import Path

from PIL import Image

SIZE = 256
WAVES = [(30, 0), (24, 18), (9, 29), (-9, 29), (-24, 18)]


def light(u, v):
    q = sum(math.cos(2 * math.pi * (a * u + b * v)) for a, b in WAVES) / len(WAVES)
    # thin lines where the sum passes one height, small dots where all five crests meet
    line = math.exp(-((q - 0.36) / 0.075) ** 2)
    node = max(0.0, (q - 0.55) / 0.45)
    return min(1.0, 0.85 * line + node)


def main():
    root = Path(sys.argv[1] if len(sys.argv) > 1 else '.')
    im = Image.new('L', (SIZE, SIZE))
    im.putdata([round(255 * light((x + 0.5) / SIZE, (y + 0.5) / SIZE)) for y in range(SIZE) for x in range(SIZE)])
    im.save(root / 'src/main/resources/assets/mio_icif/textures/effect/interference.png', optimize=True)


if __name__ == '__main__':
    main()
