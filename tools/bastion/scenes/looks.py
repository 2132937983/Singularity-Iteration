"""PROJECT LATTICE: the same workshop in the trial looks.   python3 tools/bastion/scenes/looks.py [a b c d e ...]"""
import sys
from grid import *
s.d['frames'] = []
KNOWN = [[x, y, z, x + 1, y + 1, z + 1, 1, 1 if k == 'ext' else 0] for k, (m, (x, y, z), yaw) in things.items()]
for k in sys.argv[1:] or 'abcde':
    if k == 'now':      # the shader of the mod itself
        for i, f in enumerate([5, 9, 1e6]): s.shot('look_now%d' % i, EYE, AT, 78, '')['sight'] = dict(front=f, marks=[], known=KNOWN)
        continue
    for i, f in enumerate([1e6] if k != 'e' else [5, 9, 1e6]):
        s.shot('look_%s%s' % (k, i or ''), EYE, AT, 78, '')['sight'] = dict(front=f, marks=[], look=k, **(dict(known=KNOWN) if k == 'e' else {}))
if __name__ == '__main__': print(s.draw('looks'))
