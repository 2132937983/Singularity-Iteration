"""Redraws textures drawn on an old casing onto the new one: every pixel equal to the old base becomes the new base's
pixel; what was drawn over the base stays. usage:
  rebase.py preview <assets/ns> <rows json> <out png> old=path new=path ...   (pairs: base name -> old path, new path)
  rebase.py apply <assets/ns> <rows json> <min same> <backup dir> old=path new=path ...
pairs are given as  <name>:<old png>:<new png>"""
import json
import os
import shutil
import sys

from PIL import Image, ImageDraw


def rebased(tex, old, new):
    t, o, n = (list(Image.open(p).convert('RGBA').get_flattened_data()) for p in (tex, old, new))
    out = [n[i] if t[i] == o[i] else t[i] for i in range(256)]
    img = Image.new('RGBA', (16, 16))
    img.putdata(out)
    return img


def main():
    mode, A, rows_path = sys.argv[1], sys.argv[2], sys.argv[3]
    rows = json.load(open(rows_path, encoding='utf-8'))
    if mode == 'preview':
        out, pairs = sys.argv[4], dict((a.split('|')[0], a.split('|')[1:3]) for a in sys.argv[5:])
        picks = [r for r in rows if r['base'] in pairs and r['same'] >= 96]
        step = max(1, len(picks) // 32)
        picks = picks[::step][:32]
        tile = 80
        sheet = Image.new('RGBA', (8 * (2 * tile + 14), ((len(picks) + 7) // 8) * (tile + 18)), (40, 40, 48, 255))
        d = ImageDraw.Draw(sheet)
        for i, r in enumerate(picks):
            tex = os.path.join(A, 'textures', r['texture'] + '.png')
            old, new = pairs[r['base']]
            x, y = (i % 8) * (2 * tile + 14) + 4, (i // 8) * (tile + 18)
            sheet.alpha_composite(Image.open(tex).convert('RGBA').resize((tile, tile), Image.NEAREST), (x, y + 16))
            sheet.alpha_composite(rebased(tex, old, new).resize((tile, tile), Image.NEAREST), (x + tile + 2, y + 16))
            d.text((x, y + 3), r['texture'].split('/')[-1][:26], fill=(255, 255, 255, 255))
        sheet.save(out)
        print(len(picks), 'shown')
        return
    min_same, backup = int(sys.argv[4]), os.path.abspath(sys.argv[5])
    pairs = dict((a.split('|')[0], a.split('|')[1:3]) for a in sys.argv[6:])
    manifest = {'assets': os.path.abspath(A), 'created': [], 'changed': [], 'removed': []}
    n = 0
    for r in rows:
        if r['base'] not in pairs or r['same'] < min_same:
            continue
        rel = 'textures/' + r['texture'] + '.png'
        tex = os.path.join(A, rel)
        old, new = pairs[r['base']]
        img = rebased(tex, old, new)
        if list(img.get_flattened_data()) == list(Image.open(tex).convert('RGBA').get_flattened_data()):
            continue
        dst = os.path.join(backup, 'files', rel)
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        shutil.copy2(tex, dst)
        manifest['changed'].append(rel)
        img.save(tex)
        n += 1
    os.makedirs(backup, exist_ok=True)
    json.dump(manifest, open(os.path.join(backup, 'manifest.json'), 'w', encoding='utf-8'), indent=1)
    print('redrawn', n, 'textures; backup', backup)


if __name__ == '__main__':
    main()
