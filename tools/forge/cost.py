"""What the machines cost: quads in the chunk mesh, moving quads, texture bytes and pixels, and the time of the moving parts.

usage: cost.py [--base <folder of an older tree>]      the older tree is only counted, not timed"""
import glob
import json
import os
import statistics
import subprocess
import sys
import zlib

import assets as A
import motion

RES = 'src/main/resources/assets/mio_icif'


def quads(ref):
    _, els, _ = A.model(ref)
    return sum(len(e.get('faces', {})) for e in els or [])


def tree(root):
    """bytes, bytes when packed, number of files below models/block, blockstates and textures/block"""
    n = raw = packed = 0
    for part in ('models/block', 'blockstates', 'textures/block', 'textures/gui/storage'):
        for f in glob.glob(os.path.join(root, RES, part, '**/*'), recursive=True):
            if os.path.isfile(f):
                b = open(f, 'rb').read()
                n, raw, packed = n + 1, raw + len(b), packed + len(zlib.compress(b, 9)) + 100
    return n, raw, packed


def main():
    import build
    names = list(build.designs())
    still = [quads('mio_icif:block/' + n) for n in names]
    rest = [sum(len(e['faces']) for p in (A.machine('mio_icif:block/' + n) or ({'parts': []},))[0].get('parts', []) if p.get('still', True) for e in p.get('elements', [])) for n in names]
    whole = [a + b for a, b in zip(still, rest)]
    print(f'{len(names)} machines; quads in the chunk mesh at rest: median {statistics.median(whole)}, mean {statistics.mean(whole):.0f}, most {max(whole)} ({names[whole.index(max(whole))]})')
    for r in [A.ROOT] + ([sys.argv[sys.argv.index('--base') + 1]] if '--base' in sys.argv else []):
        n, raw, packed = tree(r)
        print(f'{os.path.relpath(r, A.ROOT) if r != A.ROOT else "this tree"}: {n} files, {raw / 1024:.0f} KiB, about {packed / 1024:.0f} KiB in the JAR')
    motion.lab()        # compiles the classes
    subprocess.run(['javac', '-nowarn', '-cp', motion.gson() + os.pathsep + motion.OUT, '-d', motion.OUT, os.path.join(motion.HERE, 'RigBench.java')], check=True)
    subprocess.run(['java', '-Xmx256m', '-cp', motion.gson() + os.pathsep + motion.OUT, 'RigBench', os.path.join(A.ROOT, RES, 'models/block'), '10', '100', '160', '500', '640'], check=True)


if __name__ == '__main__':
    main()
