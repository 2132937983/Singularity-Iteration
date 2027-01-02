"""python3 tools/bastion/scenes/sheet.py OUT.jpg COLUMNS WIDTH name=label ... : pictures of build/bastion/show side by side, each with a line of text under it."""
import os, sys
from PIL import Image, ImageDraw, ImageFont
out, cols, W = sys.argv[1], int(sys.argv[2]), int(sys.argv[3]); pairs = [a.split('=', 1) for a in sys.argv[4:]]
font = next(f for f in ('/System/Library/Fonts/PingFang.ttc', '/System/Library/Fonts/Hiragino Sans GB.ttc', '/System/Library/Fonts/STHeiti Medium.ttc') if os.path.exists(f)); F = ImageFont.truetype(font, W // 37)
ims = [Image.open('build/bastion/show/%s.png' % n).convert('RGB') for n, _ in pairs]; H = [int(i.height * W / i.width) for i in ims]; bar = W // 22; h = max(H) + bar
s = Image.new('RGB', (W * cols, h * -(-len(ims) // cols)), (16, 18, 21)); d = ImageDraw.Draw(s)
for k, (i, (n, t)) in enumerate(zip(ims, pairs)):
    x, y = (k % cols) * W, (k // cols) * h; s.paste(i.resize((W, H[k]), Image.LANCZOS), (x, y)); d.text((x + W // 60, y + max(H) + bar // 7), t, font=F, fill=(225, 232, 238))
s.save(out, quality=86); print(out, s.size)
