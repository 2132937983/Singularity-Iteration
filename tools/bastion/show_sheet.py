"""Puts pictures of build/bastion/show on one sheet:   python3 tools/bastion/show_sheet.py OUT COLUMNS WIDTH name..."""
import os, sys
from PIL import Image
D = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../build/bastion/show')
out, cols, wide, names = sys.argv[1], int(sys.argv[2]), int(sys.argv[3]), sys.argv[4:]
ims = [Image.open(os.path.join(D, n + '.png')).convert('RGB') for n in names]
ims = [i.resize((wide, i.height * wide // i.width), Image.LANCZOS) for i in ims]
tall = max(i.height for i in ims); rows = -(-len(ims) // cols)
im = Image.new('RGB', (wide * cols + 8 * (cols - 1), tall * rows + 8 * (rows - 1)))
for k, i in enumerate(ims): im.paste(i, (k % cols * (wide + 8), k // cols * (tall + 8)))
im.save(os.path.join(D, out + ('' if '.' in out else '.png')), quality=90)
