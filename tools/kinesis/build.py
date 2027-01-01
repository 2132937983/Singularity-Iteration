"""
python3 -B tools/kinesis/build.py [name ...]: builds the prototypes of the personal equipment (all, or those named; quantum:abc builds the directions a, b and c).
Everything goes to build/kinesis/assets; what a player can wear or hold also goes to the resources of the mod.
"""
import importlib, os, shutil, sys, time
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path[:0] = [HERE, os.path.join(HERE, 'suits'), os.path.join(HERE, 'arms')]
import numpy as np
import asset, block

OUT = os.path.join(asset.ROOT, 'build/kinesis/assets')
LAB = ('player', 'ref_')                                                          # not equipment: it stays in the workshop


def far(a, small):
    """The same thing for who stands far off: without the blocks that are thinner than that both ways. What was behind them is baked anew, so nothing is open."""
    a.name += '_far%d' % round(small * 10)
    for p in a.parts:
        keep = [p.faces[k:k + 6] for k in range(0, len(p.faces), 6)]
        size = [sorted(np.ptp(np.concatenate([[f.v.min(0), f.v.max(0)] for f in six]), axis=0)) for six in keep]
        p.faces[:] = [f for six, z in zip(keep, size) if z[1] >= small or six[0].mat in block.GLOW for f in six]
    return a


def main(names):
    rows = []
    for d in ('suits', 'arms'):
        for f in sorted(os.listdir(os.path.join(HERE, d))):
            n = f[:-3]
            ask = [q for q in names if q.split(':')[0] == n]
            if not f.endswith('.py') or f.startswith('_') or names and not ask:
                continue
            m = importlib.import_module(n)
            made = [m.make(v) for v in ask[0].split(':')[1]] if ask and ':' in ask[0] else m.make()
            for a in made if isinstance(made, list) else [made]:
                r = block.build(a, out=OUT)
                r['ships'] = not n.startswith(LAB) and not (ask and ':' in ask[0] and a.name[-2] == '_')
                rows.append(r)
                if '--far' in sys.argv and a.name.startswith('suit_') and r['ships']:
                    for small in (1.6, 2.6):
                        rows.append(dict(block.build(far(m.make(), small), out=OUT), ships=False))
                if r['ships']:
                    os.makedirs(asset.OUT, exist_ok=True)
                    for e in ('.arms', '.png'):
                        shutil.copyfile(os.path.join(OUT, a.name + e), os.path.join(asset.OUT, a.name + e))
    return rows


if __name__ == '__main__':
    t = time.time()
    rows = main([n for n in sys.argv[1:] if n[0] != '-'])
    print('%d assets, %d bytes shipped, %.1f s' % (len(rows), sum(os.path.getsize(os.path.join(asset.OUT, r['name'] + e)) for r in rows if r['ships'] for e in ('.arms', '.png')), time.time() - t))
