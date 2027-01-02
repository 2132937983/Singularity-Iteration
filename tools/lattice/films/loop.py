"""python3 loop.py DIR OUT.webp RATE [QUALITY]: the PNG files of clip.swift as one animated WebP."""
import glob, sys
from PIL import Image
f = [Image.open(p).convert('RGB') for p in sorted(glob.glob(sys.argv[1] + '/*.png'))]
f[0].save(sys.argv[2], save_all=True, append_images=f[1:], duration=round(1000 / float(sys.argv[3])), loop=0, quality=int(sys.argv[4]) if len(sys.argv) > 4 else 62, method=4)
print(sys.argv[2], len(f), 'frames')
