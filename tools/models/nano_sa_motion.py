#!/usr/bin/env python3
"""Motion of the nano blade's slash art (0.1.11.239, R1): writes the two VMD files SlashBlade plays.

    python3 tools/models/nano_sa_motion.py

assets/mio_icif/combostate/nano_cut.vmd     the blade (hardpointA) and the sheath (hardpointB)
assets/mio_icif/combostate/nano_cut_pl.vmd  the player's body (needs Player Animator)

Every key is computed here from the poses below; no motion of SlashBlade is used. Space of the blade file: 1 unit = 1/8
block, x to the player's left, y up from the feet, z to the back. The blade model's grip is the origin, its tip points
along the first axis of the rotation and its edge along the second. SlashBlade plays 30 frames a second (1.5 a tick).

A bone a file leaves out keeps the pose of the motion played before it, so both files write all their bones. Every frame
has a key: SlashBlade interpolates linearly and the cut takes 3 frames.
"""
import math
import pathlib
import struct

OUT = pathlib.Path(__file__).resolve().parents[2] / "src/main/resources/assets/mio_icif/combostate"
# ticks: ready at 0, cut 5 to 7, still until 17, sheathed (the click) at 24, held until 32, back to rest at 42
CUT, STILL, SHEATHE, CLICK, HELD, END = 5, 7, 17, 24, 32, 42
# pixels from the shoulder to the palm
PALM = 9.6


def add(a, b, k=1.0): return tuple(x + y * k for x, y in zip(a, b))
def dot(a, b): return sum(x * y for x, y in zip(a, b))
def norm(a):
    n = math.sqrt(dot(a, a))
    return tuple(x / n for x in a)
def cross(a, b): return (a[1]*b[2]-a[2]*b[1], a[2]*b[0]-a[0]*b[2], a[0]*b[1]-a[1]*b[0])


def quat(c0, c1, c2):
    """The quaternion (x, y, z, w) of the rotation with these columns."""
    m = [[c0[i], c1[i], c2[i]] for i in range(3)]
    t = m[0][0] + m[1][1] + m[2][2]
    if t > 0:
        s = math.sqrt(t + 1) * 2
        return ((m[2][1]-m[1][2])/s, (m[0][2]-m[2][0])/s, (m[1][0]-m[0][1])/s, s/4)
    i = max(range(3), key=lambda k: m[k][k])
    j, k = (i+1) % 3, (i+2) % 3
    s = math.sqrt(1 + m[i][i] - m[j][j] - m[k][k]) * 2
    q = [0.0]*4
    q[i], q[j], q[k], q[3] = s/4, (m[j][i]+m[i][j])/s, (m[k][i]+m[i][k])/s, (m[k][j]-m[j][k])/s
    return tuple(q)


def look(tip, edge):
    x = norm(tip)
    y = norm(add(edge, x, -dot(edge, x)))
    return quat(x, y, cross(x, y))


def axis(i, a):
    q = [0.0, 0.0, 0.0, math.cos(a/2)]
    q[i] = math.sin(a/2)
    return tuple(q)


def mul(a, b):
    ax, ay, az, aw = a
    bx, by, bz, bw = b
    return (aw*bx+ax*bw+ay*bz-az*by, aw*by-ax*bz+ay*bw+az*bx, aw*bz+ax*by-ay*bx+az*bw, aw*bw-ax*bx-ay*by-az*bz)


def slerp(a, b, k):
    d = sum(x*y for x, y in zip(a, b))
    if d < 0:
        b, d = tuple(-x for x in b), -d
    if d > 0.9995:
        q = tuple(x + (y-x)*k for x, y in zip(a, b))
    else:
        t = math.acos(d)
        q = tuple((math.sin((1-k)*t)*x + math.sin(k*t)*y)/math.sin(t) for x, y in zip(a, b))
    n = math.sqrt(sum(x*x for x in q))
    return tuple(x/n for x in q)


def part(x, y, z):
    """A model part's angles (as ModelPart.xRot, yRot, zRot) as the quaternion Player Animator's bridge reads back."""
    return mul(mul(axis(2, -z), axis(1, y)), axis(0, -x))


# ---- poses: hilt, tip and edge of the blade; sheath; torso turn (to the left), lean, crouch (pixels), stride; left hand
REST = dict(h=(4.17, 6.36, -4.37), tip=(-0.27, -0.06, 0.96), edge=(0.04, -1, -0.05), s=(4.17, 6.36, -4.37),
            stip=(-0.27, -0.06, 0.96), turn=0, lean=0, crouch=0, stride=0, hands=0, head=0)
SHEATH, STIP = (1.6, 7.2, -3.6), norm((0.5, -0.22, 0.85))
READY = dict(h=SHEATH, tip=STIP, edge=(0.1, -1, -0.3), s=SHEATH, stip=STIP, turn=0.75, lean=0.34, crouch=2.2, stride=0.62, hands=1, head=0.1)
DRAWN = dict(READY, h=(0.8, 8.6, -6.0), tip=(0.95, 0.12, -0.3), edge=(-0.3, 0.1, -0.95), turn=0.4)
AHEAD = dict(READY, h=(-2.2, 9.4, -6.2), tip=(-0.05, 0.1, -1), edge=(-1, 0.15, 0.05), turn=-0.05, lean=0.26)
CUTEND = dict(READY, h=(-7.2, 9.5, -1.6), tip=(-0.93, 0.22, 0.3), edge=(0.3, 0.1, 0.95), turn=-0.7, lean=0.22, stride=0.7, head=-0.1)
TURN = dict(READY, h=(-3.4, 9.6, -5.2), tip=(0.25, 0.95, -0.1), edge=(0.2, -0.1, -1), turn=0.05, lean=0.16, crouch=1.4, stride=0.45, head=-0.05)
PULLED = add(SHEATH, STIP, 1.2)
MOUTH = dict(READY, h=add(PULLED, STIP, -2.9), tip=STIP, s=PULLED, turn=0.55, lean=0.14, crouch=1.2, stride=0.4, head=0)
LAST = dict(MOUTH, h=add(SHEATH, STIP, -1.1), s=SHEATH, turn=0.6)
SHUT = dict(MOUTH, h=SHEATH, s=SHEATH, turn=0.68, lean=0.17)

out = lambda x: 1 - (1-x)**3
into = lambda x: x**3
smooth = lambda x: x*x*(3-2*x)
line = lambda x: x



def pose(t, keys=None):
    keys = keys or KEYS
    for (t0, a, _), (t1, b, ease) in zip(keys, keys[1:]):
        if t <= t1:
            k = ease(max(0.0, (t-t0)/(t1-t0)))
            p = {}
            for n in a:
                if isinstance(a[n], tuple):
                    if n in ("h", "s"):
                        p[n] = add(a[n], add(b[n], a[n], -1), k)
                else:
                    p[n] = a[n] + (b[n]-a[n])*k
            p["q"] = slerp(look(a["tip"], a["edge"]), look(b["tip"], b["edge"]), k)
            p["sq"] = slerp(look(a["stip"], READY["edge"]), look(b["stip"], READY["edge"]), k)
            return p
    return pose(keys[-1][0], keys)


def model(p):
    """From the blade file's space to the player model's: pixels, x left, y down from the neck, z to the back."""
    return (p[0]*2, 24 - p[1]*2, p[2]*2)


def arm(shoulder, hand):
    d = norm(add(hand, shoulder, -1))
    ex = -math.acos(max(-1.0, min(1.0, d[1])))
    ey = math.atan2(-d[0], -d[2])
    return ex, ey, 0.0


def trunk(p):
    """Where the hips and the neck are, in pixels."""
    turn, lean, crouch = p["turn"], p["lean"], p["crouch"]
    # the torso turns about the neck; its hips swing back as it leans and the legs follow them
    hips = (0, 12*math.cos(lean) + crouch, 12*math.sin(lean)*math.cos(turn))
    ahead = (0, 0, -hips[2]*0.6)   # the neck goes forward, so the weight stays over the feet
    return hips, ahead, add((0, crouch, 0), ahead)


def shoulder_of(p, neck, side):
    # positive turn is to the player's left: the right shoulder comes forward (-z)
    x, z = 5*side*math.cos(p["turn"]), 5*side*math.sin(p["turn"])
    return add(neck, (x, 2*math.cos(p["lean"]), z + 2*math.sin(p["lean"])))


def held(p):
    """The pose with the hilt moved along the arm to where the right palm is."""
    shoulder = shoulder_of(p, trunk(p)[2], -1)
    palm = add(shoulder, norm(add(model(p["h"]), shoulder, -1)), PALM)
    return dict(p, h=(palm[0]/2, (24-palm[1])/2, palm[2]/2))


def body(p):
    """Name -> (offset in pixels, angles)."""
    turn, lean = p["turn"], p["lean"]
    hips, ahead, neck = trunk(p)
    r = {"torso": (neck, (lean, -turn, 0)), "head": (neck, (p["head"], 0, 0))}
    for name, side in (("right arm", -1), ("left arm", 1)):
        base = (5*side, 2, 0)
        shoulder = shoulder_of(p, neck, side)
        hand = model(p["h"]) if side < 0 else model(p["s"])
        aim = arm(shoulder, hand)
        k = p["hands"]
        r[name] = (add(shoulder, base, -1), tuple(a*k for a in aim))
    spread = max(p["stride"], math.acos(max(-1.0, min(1.0, (12 - max(0, hips[1]-12))/12))))
    for name, side in (("right leg", 1), ("left leg", -1)):
        r[name] = ((0, hips[1]-12, hips[2]+ahead[2]), (-side*spread*(1 if p["stride"] > 1e-6 else 0), 0, 0))
    return r


KEYS = [(0, REST, line), (3, READY, out), (CUT-0.4, READY, line), (CUT+0.3, held(DRAWN), line), (CUT+0.95, held(AHEAD), line),
        (STILL-0.2, held(CUTEND), out), (SHEATHE, held(CUTEND), line), (SHEATHE+1.6, held(TURN), smooth), (SHEATHE+3, MOUTH, smooth),
        (CLICK-0.7, LAST, out), (CLICK, SHUT, into), (HELD, SHUT, line), (END, REST, smooth)]


def write(path, title, bones):
    frames = []
    for name, keys in bones.items():
        for f, (pos, rot) in enumerate(keys):
            frames.append(name.encode("cp932").ljust(15, b"\0") + struct.pack("<I7f", f, *pos, *rot) + bytes([20]*8 + [107]*8)*4)
    data = b"Vocaloid Motion Data 0002".ljust(30, b"\0") + title.encode("cp932")[:19].ljust(20, b"\0")   # the title has 20 bytes
    data += struct.pack("<I", len(frames)) + b"".join(frames) + struct.pack("<IIII", 0, 0, 0, 0)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(data)
    print(path.name, len(frames), "keys,", len(data), "bytes")


def generate(name, keys):
    """Writes both files of a motion (also used by the other blades' scripts)."""
    n = int(keys[-1][0]*1.5) + 1
    still = ((0, 0, 0), (0, 0, 0, 1))
    blade = {b: [still]*n for b in ("センター", "JointA1", "JointA2", "JointA3", "JointB1", "JointB2", "JointB3")}
    blade["hardpointA"], blade["hardpointB"] = [], []
    people = {b: [still]*n for b in ("全ての親", "body")}
    for f in range(n):
        p = pose(f/1.5, keys)
        blade["hardpointA"].append((p["h"], p["q"]))
        blade["hardpointB"].append((p["s"], p["sq"]))
        for bone, (off, ang) in body(p).items():
            people.setdefault(bone, []).append(((off[0]/2, -off[1]/2, off[2]/2), part(*ang)))
    write(OUT / f"{name}.vmd", name, blade)
    write(OUT / f"{name}_pl.vmd", f"{name}_pl", people)


def main():
    generate("nano_cut", KEYS)


if __name__ == "__main__":
    main()
