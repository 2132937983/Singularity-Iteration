"""PROJECT BASTION: a building is written down as blocks, modules, suits and tools; tools/bastion/src/Hall.java draws it. Places are in blocks."""
import json, math, os, subprocess, sys, zlib
HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, '..', '..'))
OUT = os.path.join(ROOT, 'build/bastion')
S = .9375                                                       # a player, and what he wears


def turned(v, yaw):
    a = math.radians(yaw)
    return [v[0] * math.cos(a) + v[2] * math.sin(a), v[1], -v[0] * math.sin(a) + v[2] * math.cos(a)]


class Scene:
    def __init__(self, lo, hi, w=1280, h=720, day=1.0, ss=3):
        self.d = dict(lo=lo, hi=hi, w=w, h=h, day=day, ss=ss, blocks=[], solid=[], lights=[], things=[], glows=[], frames=[])
        self.data = {}

    def fill(self, x0, y0, z0, x1, y1, z1, what='air'):
        self.d['blocks'].append([x0, y0, z0, x1, y1, z1, what])
        return self

    def room(self, x0, y0, z0, x1, y1, z1, wall, floor=None, top=None):
        """The air inside is x0..x1; the walls stand round it."""
        self.fill(x0 - 1, y0 - 1, z0 - 1, x1 + 1, y1 + 1, z1 + 1, wall)
        if floor: self.fill(x0, y0 - 1, z0, x1, y0, z1, floor)
        if top: self.fill(x0, y1, z0, x1, y1 + 1, z1, top)
        return self.fill(x0, y0, z0, x1, y1, z1)

    def thing(self, m, at, yaw=0, pose=None, into=None, lit=True, **k):
        o = dict(m=m, at=[round(float(c), 4) for c in at], yaw=yaw, **k)
        if pose: o['pose'] = {a: ([round(float(c), 3) for c in b] if hasattr(b, '__len__') else b) for a, b in pose.items()}
        (self.d['things'] if into is None else into).append(o)
        if into is None:
            if m not in self.data:
                f = os.path.join(OUT, 'assets', m + '.json')
                self.data[m] = json.load(open(f)) if os.path.exists(f) else {}
            l = self.data[m].get('light', [])
            for i in range(0, len(l) if lit is not False else 0, 4):
                v = turned(l[i:i + 3], yaw)
                self.d['lights'].append([at[0] + v[0], at[1] + v[1] + .01, at[2] + v[2], l[i + 3]] + ([] if lit is True else [lit]))
        return o

    def put(self, m, x, y, z, yaw=0, pose=None, **k):
        """In the block x y z."""
        return self.thing(m, (x + .5, y, z + .5), yaw, pose, **k)

    def suit(self, kind, at, yaw=0, into=None, person=False, **k):
        for m in (['player'] if person else []) + ['suit_' + kind]:
            self.thing(m, at, yaw, into=into, size=S, free=1, **k)

    def light(self, x, y, z, v=15, group=-1):
        self.d['lights'].append([x + .5, y + .5, z + .5, v, group])

    def shot(self, name, eye, at, fov=70, label=None, cut=None, things=None, glows=None, **k):
        cam = dict(eye=eye, at=at, fov=fov, **k)
        if label: cam['label'] = label
        f = dict(name=name, cam=cam)
        if cut: f['cut'] = cut
        if things: f['things'] = things
        if glows: f['glows'] = glows
        self.d['frames'].append(f)
        return f

    def machine(self, ref, at, yaw=0):
        """A block model of the mod as the game has it (front to -z in its file; here yaw 0 looks to +z). at: the block."""
        sys.path.insert(0, os.path.join(ROOT, 'tools/forge'))
        import raster, assets as A
        from PIL import Image
        m = self.d.setdefault('meshes', {})
        if ref not in m:
            tex = {}
            for q in raster.model_quads(ref):
                if not isinstance(q.tex, str):
                    name = 'm_%08x' % (zlib.crc32(q.tex.tobytes()) & 0xffffffff); f = os.path.join(OUT, 'assets', name + '.png')
                    if not os.path.exists(f): Image.fromarray(q.tex).save(f + '.%d' % os.getpid(), 'PNG'); os.replace(f + '.%d' % os.getpid(), f)      # whole or not at all: others read it
                p = q.p / 16 if abs(q.p).max() > 2.5 else q.p
                l = tex.setdefault(name, [])
                l.append([*(float(c) for v in p for c in v), *(float(c) for v in q.uv for c in v), *map(float, q.n), float(q.glow)])
            m[ref] = tex
        self.d.setdefault('machines', []).append([ref, at[0] + .5, at[1], at[2] + .5, yaw + 180])
        self.d['solid'].append([float(c) for c in at])

    def draw(self, name, out=None):
        os.makedirs(os.path.join(OUT, 'scenes'), exist_ok=True)
        p = os.path.join(OUT, 'scenes', name + '.json')
        json.dump(self.d, open(p, 'w'))
        o = out or os.path.join(OUT, 'show')
        subprocess.run(['sh', os.path.join(HERE, 'run.sh'), 'java', 'Hall', p, o], cwd=ROOT, check=True)
        return o


# ------------------------------------------------------------------------------------------------ the arm finds its way
A, B, HAND, SHOULDER = 20 / 16, 18 / 16, 11 / 16, 13 / 16          # the links of modules.arm, blocks
BOUNDS = ((-105, 105), (-15, 150), (-120, 120))


def reach(foot, yaw, to, aim=(0, -1, 0), jaws=0.0, hang=False, roll=0.0, dim=None):
    """The pose of an arm that stands at foot: its jaws are at 'to' and point along 'aim'. Closed form; None: out of reach."""
    A, B, HAND, SHOULDER = (dim[k] for k in ('A', 'B', 'HAND', 'SHOULDER')) if dim else (20 / 16, 18 / 16, 11 / 16, 13 / 16)
    d = turned([to[i] - foot[i] for i in range(3)], -yaw)
    u = turned(aim, -yaw)
    if hang: d, u = [-d[0], -d[1], d[2]], [-u[0], -u[1], u[2]]      # it hangs from the ceiling: turned over about z
    l = math.sqrt(sum(c * c for c in u)); u = [c / l for c in u]
    w = [d[i] - u[i] * HAND for i in range(3)]                     # the wrist
    turn = math.atan2(w[0], w[2])
    r, y = math.hypot(w[0], w[2]), w[1] - SHOULDER
    q = math.hypot(r, y)
    if q > A + B - .01 or q < abs(A - B) + .01: return None
    e = math.acos(max(-1, min(1, (A * A + B * B - q * q) / (2 * A * B))))
    s = math.acos(max(-1, min(1, (A * A + q * q - B * B) / (2 * A * q))))
    up = math.atan2(r, y) - s                                      # from upright, forward
    fore = math.pi - e
    ahead = u[0] * math.sin(turn) + u[2] * math.cos(turn)
    hand = math.atan2(ahead, u[1]) - up - fore
    hand = (hand + math.pi) % (2 * math.pi) - math.pi
    D = math.degrees
    return {'turret': [0, 0, 0, 0, D(turn), 0], 'upper': [0, 0, 0, D(up), 0, 0], 'fore': [0, 0, 0, D(fore), 0, 0], 'wrist': [0, 0, 0, D(hand), 0, 0], 'tool': [0, 0, 0, 0, roll, 0],
            'jaw_l': [jaws, 0, 0], 'jaw_r': [-jaws, 0, 0]}


REST = {'turret': [0, 0, 0, 0, 0, 0], 'upper': [0, 0, 0, -12, 0, 0], 'fore': [0, 0, 0, 150, 0, 0], 'wrist': [0, 0, 0, -48, 0, 0]}
