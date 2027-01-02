"""PROJECT BASTION II: every model that the studio shows in one picture and one file of bytes. python3 tools/lattice/pack.py"""
import io, json, os, sys
import numpy as np
from PIL import Image
HERE = os.path.dirname(os.path.abspath(__file__)); ROOT = os.path.join(HERE, '..', '..')
OWN, GEAR, OUT = os.path.join(ROOT, 'build/lattice/assets'), os.path.join(ROOT, 'build/kinesis/assets'), os.path.join(ROOT, 'build/lattice/web')
WEAR = 'player suit_quantum suit_nano suit_eclipse electric_rifle plasma_gun laser quantum_saber nano_saber drill wrench hand_wrench scanner meter air_cannon launcher tactical_rifle shield bow'.split()


def ground(name):
    """Rock and turf of our own, in the manner of the game: sixteen texels, a few tones, clumps."""
    r = np.random.default_rng(sum(map(ord, name)))
    def clumps(tones, n=3):
        a = r.random((16, 16))
        for _ in range(n): a = (a + np.roll(a, 1, 1) * .9 + np.roll(a, 1, 0) * .35) / 2.25
        q = np.argsort(np.argsort(a.ravel())).reshape(16, 16) / 256
        return np.array(tones, np.uint8)[(q * len(tones)).astype(int)]
    T = {'rock': [(66, 67, 72), (78, 79, 84), (88, 90, 95), (96, 98, 103), (106, 108, 113)], 'deep': [(38, 39, 44), (48, 49, 54), (57, 58, 64), (66, 68, 74), (78, 80, 86)],
         'dirt': [(92, 66, 46), (110, 80, 56), (126, 92, 65), (140, 104, 74)], 'turf': [(76, 112, 56), (88, 128, 62), (98, 142, 70), (112, 156, 80)], 'snow': [(222, 230, 238), (232, 238, 244), (241, 246, 250), (250, 252, 254)],
         'shell': [(58, 62, 67), (62, 66, 71), (64, 68, 73), (67, 71, 76)], 'pale': [(150, 156, 162), (158, 164, 170), (164, 170, 176), (170, 176, 182)]}
    if name == 'turf_side':
        a = clumps(T['dirt']); g = clumps(T['turf'])
        for x in range(16): a[:3 + (x * 7 + 3) % 4 % 3, x] = g[:3 + (x * 7 + 3) % 4 % 3, x]
        return a
    return clumps(T[name], 1 if name in ('shell', 'pale', 'snow') else 3)


def main():
    pics, files = {}, {}
    for n in ['rock', 'deep', 'dirt', 'turf', 'turf_side', 'snow', 'shell', 'pale']: pics['#' + n] = ground(n)
    for f in sorted(os.listdir(OWN)):
        if f.endswith('.arms'): files[f[:-5]] = OWN
    for n in WEAR:
        if os.path.exists(os.path.join(GEAR, n + '.arms')): files[n] = GEAR
    for n, d in files.items(): pics[n] = np.array(Image.open(os.path.join(d, n + '.png')).convert('RGB'))
    W, at, sky = 2048, {}, np.zeros(2048, int)
    for n in sorted(pics, key=lambda n: (-pics[n].shape[0], -pics[n].shape[1])):
        h, w = pics[n].shape[:2]; w8, h8 = (w + 7) // 8 * 8, (h + 7) // 8 * 8
        top = np.lib.stride_tricks.sliding_window_view(sky, w8)[::8].max(1); i = int(top.argmin())
        at[n] = (i * 8, int(top[i])); sky[i * 8:i * 8 + w8] = top[i] + h8
    H = int(2 ** np.ceil(np.log2(sky.max())))
    o = np.zeros((H, W, 3), np.uint8)
    for n, (x, y) in at.items(): o[y:y + pics[n].shape[0], x:x + pics[n].shape[1]] = pics[n]
    os.makedirs(OUT, exist_ok=True)
    Image.fromarray(o).save(os.path.join(OUT, 'atlas.png'), optimize=True)
    b, idx = io.BytesIO(), {}
    for n, d in files.items():
        a = open(os.path.join(d, n + '.arms'), 'rb').read(); p = os.path.join(d, n + '.open'); q = open(p, 'rb').read() if os.path.exists(p) else b''
        idx[n] = dict(at=b.tell(), len=len(a), open=len(q), x=at[n][0], y=at[n][1]); b.write(a); b.write(q)
    open(os.path.join(OUT, 'pack.bin'), 'wb').write(b.getvalue())
    json.dump(dict(w=W, h=H, models=idx, tiles={n[1:]: at[n] for n in pics if n[0] == '#'}), open(os.path.join(OUT, 'pack.json'), 'w'))
    print(len(files), 'models, sheet', W, H, 'bytes', b.tell(), os.path.getsize(os.path.join(OUT, 'atlas.png')))


main()
