"""Pictures below textures/block that no model, no Java class, no manual page and no other resource names. usage: unused.py [--delete list.txt]"""
import json
import os
import re
import sys

import assets as A

OUT = os.path.join(A.ROOT, 'src/main/resources/assets/mio_icif')
TEXT = ('.json', '.mcmeta', '.md', '.java', '.fsh', '.vsh', '.toml')
PLACES = ('src/main/resources', 'src/generated/resources', 'src/main/java', 'src/addonExample', 'src/contentTest', 'src/ae2GameTest', 'src/test')


def named():
    """Every word that could be the name of a picture; pieces of names count, since Java puts some together."""
    words, joined = set(), set()
    for place in PLACES:
        for base, _, files in os.walk(os.path.join(A.ROOT, place)):
            for f in files:
                if f.endswith(TEXT):
                    s = open(os.path.join(base, f), encoding='utf-8', errors='ignore').read()
                    words.update(re.findall(r'block/[a-z0-9_/.-]+', s))
                    if f.endswith('.java'):
                        joined.update(re.findall(r'"([a-z0-9_/.-]{4,})"', s))
    return words, joined


def main():
    words, joined = named()
    words = {w[:-4] if w.endswith('.png') else w for w in words}
    out = []
    for base, _, files in os.walk(os.path.join(OUT, 'textures/block')):
        for f in files:
            if f.endswith('.png'):
                ref = os.path.relpath(os.path.join(base, f), os.path.join(OUT, 'textures'))[:-4]
                if ref in words or 'block/works/' in ref: continue
                sure = not any(j in ref for j in joined if len(j) > 8 and '/' not in j or '/' in j and ref.startswith(j))
                out.append((ref, os.path.getsize(os.path.join(base, f)), sure))
    for ref, size, sure in sorted(out): print('' if sure else '? ', ref, size)
    print(len(out), 'pictures', sum(s for _, s, _ in out), 'bytes')


if __name__ == '__main__':
    main()
