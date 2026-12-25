# SPDX-License-Identifier: Apache-2.0
"""Pictures of the Armory's window, drawn by the classes the game draws it with (Window.java), with the letters of the game's font and
the real suits. No game.

python tools/hangar/window.py [--lang zh_cn en_us ja_jp ru_ru] [--scenes view charge out empty modify compare nothing settings] [--out DIR] [--suits]
The suits are drawn once and kept in DIR/parts; --suits draws them again. The letters come from the client jar and the assets that Gradle
already fetched for the build.
"""
from __future__ import annotations
import argparse
import io
import json
import math
import os
import re
import subprocess
import tempfile
import zipfile
from pathlib import Path

import numpy as np
from PIL import Image

from scene import ASSETS, ROOT, Scene

JAVA = 'src/main/java/com/miophas/singularity_iteration/common/'
CACHE = Path(os.path.expanduser('~/.gradle/caches/neoformruntime'))
SCENES = ['view', 'charge', 'out', 'empty', 'modify', 'compare', 'nothing', 'settings']
SUITS = {'nano': ('nano', None), 'quantum': ('quantum', None), 'propulsion': ('advanced', 'propulsion'), 'graviton': ('advanced', 'gravity'), 'solar': ('quantum', 'solar')}
S, FINE = 3, 2      # as Window.S; the suits are drawn finer and made smaller


def letters(used, out):
    """The glyphs of the letters in ``used``: the bitmap fonts first, unifont for the rest, as the game's default font has them."""
    jar = zipfile.ZipFile(CACHE / 'artifacts/minecraft_1.21.1_client.jar')
    rows, done = ['32 4 1 7 1 0'], {32}
    for p in json.loads(jar.read('assets/minecraft/font/include/default.json'))['providers']:
        if p['type'] != 'bitmap':
            continue
        im = np.array(Image.open(io.BytesIO(jar.read('assets/minecraft/textures/' + p['file'].split(':')[1]))).convert('RGBA'))[..., 3] > 0
        w, h = im.shape[1] // len(p['chars'][0]), im.shape[0] // len(p['chars'])
        for j, line in enumerate(p['chars']):
            for i, ch in enumerate(line):
                if ord(ch) in done or ch == '\0' or ch not in used:
                    continue
                cell = im[j * h:(j + 1) * h, i * w:(i + 1) * w]
                wide = int(np.flatnonzero(cell.any(0)).max()) + 1 if cell.any() else 0
                bits = [int(''.join('1' if b else '0' for b in r), 2) for r in cell]
                rows.append(f'{ord(ch)} {wide + 1} 1 {p["ascent"]} {w} ' + ','.join(f'{b:x}' for b in bits))
                done.add(ord(ch))
    index = json.loads((CACHE / 'assets/indexes/17.json').read_text())['objects']['minecraft/font/unifont.zip']['hash']
    with zipfile.ZipFile(CACHE / 'assets/objects' / index[:2] / index) as z:
        for line in z.read(next(n for n in z.namelist() if n.endswith('.hex'))).decode().splitlines():
            cp, data = line.split(':')
            cp = int(cp, 16)
            if cp in done or chr(cp) not in used:
                continue
            w = len(data) * 4 // 16
            bits = [int(data[k * w // 4:(k + 1) * w // 4], 16) for k in range(16)]
            left, right = 0, 15
            if not (0x3001 <= cp <= 0x30FF or 0x3200 <= cp <= 0x9FFF or 0xFF01 <= cp <= 0xFF5E):
                all_ = 0
                for b in bits:
                    all_ |= b
                on = [k for k in range(w) if all_ >> w - 1 - k & 1] or [0]
                left, right = on[0], on[-1]
            right = min(right, w - 1)
            bits = [b >> w - 1 - right & (1 << right - left + 1) - 1 for b in bits]
            rows.append(f'{cp} {(right - left + 1) // 2 + 1} 2 7 {right - left + 1} ' + ','.join(f'{b:x}' for b in bits))
            done.add(cp)
    missing = {ch for ch in used if ord(ch) not in done}
    assert not missing, missing
    (out / 'glyphs.txt').write_text('\n'.join(rows), encoding='utf-8')


def suits(out):
    """Every suit in both sizes: before black and before white, which gives its transparency."""
    for size, (w, h, feet, scale) in {'small': (34, 46, 45, 16.5), 'large': (94, 104, 101, 37)}.items():
        s, shots = Scene(), []
        k, t, y = .9375 / scale, math.radians(10), math.radians(20)
        for tier, core in SUITS.values():
            for sky in ([0, 0, 0], [1, 1, 1]):
                for only in ([len(shots)]):
                    s.shot = only
                    s.suit(tier, np.eye(4), core)
                up = (feet - h / 2) * k / math.cos(t)
                shots.append({'eye': [4 * math.sin(y) * math.cos(t), up + 4 * math.sin(t), -4 * math.cos(y) * math.cos(t)], 'at': [0, up, 0], 'ortho': h * k, 'sky': sky})
        s.draw('suits_' + size, shots, 2, (w * S * FINE, h * S * FINE), out)
        sheet = np.asarray(Image.open(out / f'suits_{size}.png').convert('RGB'), float) / 255
        cw, ch = w * S * FINE, h * S * FINE
        for i, name in enumerate(SUITS):
            black, white = (sheet[i * ch:(i + 1) * ch, j * cw:(j + 1) * cw] for j in (0, 1))
            alpha = 1 - (white - black).mean(2)
            rgb = np.where(alpha[..., None] > .02, black / np.maximum(alpha[..., None], .02), 0)
            rgba = np.dstack([rgb, alpha]).clip(0, 1)
            Image.fromarray((rgba * 255).round().astype(np.uint8), 'RGBA').resize((w * S, h * S), Image.BOX).save(out / f'{name}_{size}.png')


def items(out):
    base = ROOT / ASSETS / 'textures/item'
    part = {'head': 'helmet', 'chest': 'chestplate', 'legs': 'leggings', 'feet': 'boots'}
    for look in SUITS:
        kind = 'nano' if look == 'nano' else 'quantum'
        for slot, name in part.items():
            Image.open(base / f'armor/item_armor_{kind}_{name}.png').convert('RGBA').save(out / f'item_{look}_{slot}.png')
        Image.open(base / 'weapon/nanosaber.png').convert('RGBA').save(out / f'item_{look}_mainhand.png')


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--lang', nargs='+', default=['zh_cn'])
    ap.add_argument('--scenes', nargs='+', default=SCENES)
    ap.add_argument('--out', type=Path, default=Path(__file__).resolve().parent / 'out/window')
    ap.add_argument('--suits', action='store_true')
    a = ap.parse_args()
    parts = a.out.resolve() / 'parts'
    parts.mkdir(parents=True, exist_ok=True)
    used = set(map(chr, range(33, 127))) | set('…·—×✔')
    for lang in a.lang:
        said = json.loads((ROOT / ASSETS / f'lang/{lang}.json').read_text(encoding='utf-8'))
        keep = {k: v.replace('\n', ' ') for k, v in said.items() if re.match(r'(gui\.mio_icif\.(armory|station)|hud\.mio_icif\.hangar|core\.mio_icif|module\.mio_icif\.[a-z_]+$|message\.mio_icif\.(armory|hangar|wingman)|block\.mio_icif\.producer\.block_armory$)', k)}
        for v in keep.values():
            used |= set(v)
        (parts / f'{lang}.txt').write_text('\n'.join(f'{k}\t{v}' for k, v in keep.items()), encoding='utf-8')
    letters(used - {' ', '\n'}, parts)
    if a.suits or not (parts / 'solar_large.png').exists():
        suits(parts)
    items(parts)
    Image.open(ROOT / ASSETS / 'textures/gui/armory/window.png').convert('RGBA').save(parts / 'window.png')
    with tempfile.TemporaryDirectory() as out:
        notes = next((Path(os.path.expanduser('~/.gradle/caches/modules-2/files-2.1/org.jetbrains/annotations'))).glob('*/*/annotations-*[0-9].jar'))
        subprocess.run(['javac', '-encoding', 'UTF-8', '-proc:none', '-cp', str(notes), '-d', out, *(str(ROOT / (JAVA + p)) for p in (
            'armory/ArmoryLayout.java', 'armory/HangarMotion.java', 'client/armory/ArmoryAdvice.java', 'client/armory/ArmoryPanel.java')),
            str(ROOT / 'tools/hangar/Window.java')], check=True)
        for lang in a.lang:
            subprocess.run(['java', '-Djava.awt.headless=true', '-Dstdout.encoding=UTF-8', '-cp', out, 'Window', str(parts), str(a.out.resolve()), lang, *a.scenes], check=True)
    print(a.out)


if __name__ == '__main__':
    main()
