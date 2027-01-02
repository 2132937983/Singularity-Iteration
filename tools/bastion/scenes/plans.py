"""PROJECT BASTION III: the buildings a player can build, as the mod has them (common/bastion/build/Plans.java), with the modules, the lamps and the light of the mod.
python3 tools/bastion/scenes/plans.py NAME [views...] [--wake 0..1] [--size W H]"""
import json, math, os, subprocess, sys
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..'))
from show import *

SUITS = ('quantum', 'nano', 'eclipse')


def plan(name):
    o = subprocess.run(['sh', os.path.join(HERE, 'run.sh'), 'java', 'PlanShow', name], cwd=ROOT, check=True, capture_output=True, text=True).stdout
    return json.loads(o[o.index('{'):])


def building(name, w=960, h=600, day=1.0, suits=True, ss=2, land=None, ground='grass_block_top'):
    """land: (x0, z0, x1, z1) of the ground round it."""
    p = plan(name); lo, size = p['low'], p['size']
    a = land or (lo[0] - 8, lo[2] - 8, lo[0] + size[0] + 8, lo[2] + size[2] + 14)
    s = Live([a[0], lo[1] - 3, a[1]], [a[2], lo[1] + size[1] + 6, a[3]], w, h, day=day, ss=ss)
    s.fill(a[0], lo[1] - 3, a[1], a[2], lo[1] + 1, a[3], ground)
    for b in p['blocks']: s.d['blocks'].append(b)
    for m in p['modules']:                                       # where a module stands there is no ground
        for c in p['cells'].get('%s/%d' % (m[0], m[4]), []): s.fill(m[1] + c[0], m[2] + c[1], m[3] + c[2], m[1] + c[0] + 1, m[2] + c[1] + 1, m[3] + c[2] + 1)
    s.d['modules'] = p['modules']; s.p = p; k = 0
    for m in p['modules']:
        if m[0] not in p['bays']: continue
        b = p['bays'][m[0]]; a = math.radians(45 * m[4]); w_ = b['w'] / 2
        if m[0] == 'magazine':
            for i in range(6): t = a + math.radians(60 * i); s.suit(SUITS[i % 3], (m[1] + w_ + 1.45 * math.sin(t), m[2] + .45, m[3] + w_ + 1.45 * math.cos(t)), math.degrees(t))
        elif suits: s.suit(SUITS[k % 3], (m[1] + w_, m[2] + b.get('up', .45), m[3] + w_), 45 * m[4]); k += 1
        if m[0] == 'dock': s.thing('dock', (m[1] + w_, m[2], m[3] + w_), 45 * m[4], only='move_y,move_l,move_r')      # what holds him, shut
    return s


VIEWS = {
    'bastion_hall': dict(hall=([1.5, 2.62, -2.5], [1.5, 5, -12], 92), top=([1.5, 9.2, -3.4], [1.5, 1, -11], 84)),
    'bastion_flagship': dict(
        hall=([0, 2.62, -2.2], [0, 8.4, -20], 88), out=([44, 34, 46], [0, 9, -14], 48), up=([0, 2.6, -6], [1, 20, -17], 92), walk=([8.6, 10.62, -5.6], [-5, 7, -22], 84), command=([0, 10.62, -36.5], [0, 9.2, -20], 84),
        lock=([0, 2.62, 13.4], [0, 4, 0], 80), plant=([-13, 2.62, -36], [4, 3.4, -30], 84), bay=([-3.4, 2.5, -17.5], [-8.2, 2.3, -22.3], 66), dock=([-5.0, 15.1, -18.6], [-8.7, 14.7, -22.4], 54), dockside=([-9.6, 14.9, -18.4], [-8.5, 14.9, -22.5], 62)),
    'bastion_chamber': dict(
        hall=([0, 1.0 + 1.62, -3.2], [0, 6.2, -20], 84), out=([30, 22, 34], [0, 8, -14], 52), up=([0, 2.6, -6], [1, 14, -16], 88), walk=([11, 10.6, -6], [-5, 3, -20], 78)),
}

if __name__ == '__main__':
    a = [x for x in sys.argv[1:]]; burns = float(a.pop(a.index('--burns') + 1)) if '--burns' in a else 1; a = [x for x in a if x != '--burns']
    name = a.pop(0); s = building(name); s.d['burns'] = burns; out = name if burns == 1 else '%s_%d' % (name, burns * 100)
    print('size', s.p['size'], 'low', s.p['low'], len(s.p['modules']), 'modules', len(s.p['blocks']), 'blocks')
    for v, (eye, at, fov) in VIEWS[name].items():
        if not a or v in a: s.shot('%s_%s' % (out, v), eye, at, fov)
    print(s.draw(out))
