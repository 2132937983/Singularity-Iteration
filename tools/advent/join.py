#!/usr/bin/env python3
"""0.1.11.463: puts pictures of build/advent under each other: join.py OUT A B ..."""
import os, sys
from PIL import Image
D = os.path.join(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))), 'build/advent')
a = [Image.open(os.path.join(D, n + '.jpg')) for n in sys.argv[2:]]
o = Image.new('RGB', (max(i.width for i in a), sum(i.height for i in a)))
y = 0
for i in a:
    o.paste(i, (0, y))
    y += i.height
o.save(os.path.join(D, sys.argv[1] + '.jpg'), quality=86)
