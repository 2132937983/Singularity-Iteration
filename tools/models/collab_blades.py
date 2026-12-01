#!/usr/bin/env python3
"""Generates the models and textures of the SlashBlade collab blades (0.1.11.245, the appearance rework).

    python3 tools/models/collab_blades.py quantum
    python3 tools/art/check_sb1.py quantum

Writes model.obj, texture.png and idle.png under assets/mio_icif/model/slashblade/<blade>/ (charge.png is drawn by hand).
SlashBlade's axes: the grip is at the origin, the tip points to -X and the edge to +Y.

How SlashBlade draws a part decides how it is built:
- the plain parts are culled: a face shows from its front only (counter-clockwise), so a hollow part needs faces inside;
- a "_luminous" part is drawn on both sides and added to what is behind it: on bright steel it would not show, so the
  texture is dark under it. While no art is played the game draws it with idle.png, where the glow is weaker.
All parts share their vertices (check_sb1.py counts each once, at most 3000 in all and 1200 for the item parts). The
quantum art draws eight echoes of the wielder with the blade, its sheath and the armour, 18000 faces in all: keep "blade" and
"sheath" together under ECHO_FACES, and leave out faces that nothing can see.
Needs Pillow.
"""
import math
import sys
from pathlib import Path

from PIL import Image, ImageColor, ImageDraw

ASSETS = Path(__file__).resolve().parents[2] / "src/main/resources/assets/mio_icif/model/slashblade"
W, H = 128, 256
ECHO_FACES = 1500
GRIP = 41.74
ONE = (120, 250, 126, 255)      # plain glow


def lerp(a, b, t): return a + (b - a) * t
def steps(a, b, n): return [lerp(a, b, i / n) for i in range(n + 1)]
def whole(r): return [(r[0], r[2])] * 8
def region(r): return [(r[0], r[1]), (r[2], r[1]), (r[2], r[3]), (r[0], r[3])]


def cross(o, a, b):
    u, v = [a[i] - o[i] for i in range(3)], [b[i] - o[i] for i in range(3)]
    return (u[1] * v[2] - u[2] * v[1], u[2] * v[0] - u[0] * v[2], u[0] * v[1] - u[1] * v[0])


class Mesh:
    """Flat convex polygons: (corners, texture pixels, normal)."""

    def __init__(self): self.faces = []

    def poly(self, points, uv, away, both=False):
        """`away`: a point the front of the face looks away from; `both`: also seen from behind."""
        n = [0, 0, 0]
        for i in range(1, len(points) - 1):
            n = [a + b for a, b in zip(n, cross(points[0], points[i], points[i + 1]))]
        size = math.sqrt(sum(k * k for k in n))
        if size < 1e-6:
            return
        n = [k / size for k in n]
        middle = [sum(p[k] for p in points) / len(points) - away[k] for k in range(3)]
        points, uv = list(points), list(uv)
        if sum(a * b for a, b in zip(n, middle)) < 0:
            points, uv, n = points[::-1], uv[::-1], [-k for k in n]
        self.faces.append((points, uv, n))
        if both:
            self.faces.append((points[::-1], uv[::-1], [-k for k in n]))

    def add(self, other, move=lambda p: p):
        for points, uv, _ in other.faces:
            q = [move(p) for p in points]
            n = [sum(k) for k in zip(*(cross(q[0], q[i], q[i + 1]) for i in range(1, len(q) - 1)))]
            size = math.sqrt(sum(k * k for k in n))
            if size > 1e-6:
                self.faces.append((q, uv, [k / size for k in n]))
        return self

    def prism(self, outline, x0, x1, face, rim=None, ends=True, hidden=()):
        """A convex (y, z) outline from x0 to x1; hidden: the sides that touch another part."""
        ys, zs = [p[0] for p in outline], [p[1] for p in outline]
        middle = ((x0 + x1) / 2, sum(ys) / len(ys), sum(zs) / len(zs))

        def uv(p):
            return (lerp(face[0], face[2], (p[1] - min(zs)) / (max(zs) - min(zs))),
                    lerp(face[3], face[1], (p[0] - min(ys)) / (max(ys) - min(ys))))
        for x in (x0, x1) if ends else ():
            self.poly([(x, *p) for p in outline], [uv(p) for p in outline], middle)
        for i, (a, b) in enumerate(zip(outline, outline[1:] + outline[:1])):
            if i in hidden:
                continue
            self.poly([(x0, *a), (x1, *a), (x1, *b), (x0, *b)], region(rim or face), middle)

    def loft(self, stations, sides, rows, caps=None):
        """stations: (x, outline[, slant]); sides: the texture columns of each side; rows: the texture row of each station;
        caps: the texture of the two ends."""
        rings = []
        for x, outline, *slant in stations:
            k, y0 = slant[0] if slant else 0, sum(p[0] for p in outline) / len(outline)
            rings.append([(x + k * (y - y0), y, z) for y, z in outline])
        n = len(rings[0])
        centre = lambda r: [sum(p[k] for p in r) / n for k in range(3)]
        for a, b, v0, v1 in zip(rings, rings[1:], rows, rows[1:]):
            middle = [(p + q) / 2 for p, q in zip(centre(a), centre(b))]
            for j, (u0, u1) in enumerate(sides):
                k = (j + 1) % n
                self.poly([a[j], a[k], b[k], b[j]], [(u0, v0), (u1, v0), (u1, v1), (u0, v1)], middle)
        if caps:
            for end, inner in ((rings[0], rings[1]), (rings[-1], rings[-2])):
                ys, zs = [p[1] for p in end], [p[2] for p in end]
                self.poly(end, [(lerp(caps[0], caps[2], (p[2] - min(zs)) / (max(zs) - min(zs) or 1)),
                                 lerp(caps[1], caps[3], (p[1] - min(ys)) / (max(ys) - min(ys) or 1))) for p in end], centre(inner))


def octagon(y, height, depth, a=.55, b=.5):
    """Half height and half depth; a, b: how long its upright and its flat sides are."""
    return [(y + height, b * depth), (y + height * a, depth), (y - height * a, depth), (y - height, b * depth),
            (y - height, -b * depth), (y - height * a, -depth), (y + height * a, -depth), (y + height, -b * depth)]


class Curve:
    """A blade's shape: its centre line falls from the guard to the tip, more and more."""
    ROOT = -36.0

    def __init__(self, tip, y, drop, power, width, thick, point, taper):
        self.tip, self.y, self.drop, self.power = tip, y, drop, power
        self.width, self.thick, self.point, self.taper = width, thick, point, taper
        self.length = self.ROOT - tip

    def at(self, x): return (self.ROOT - x) / self.length
    def centre(self, x): return self.y - self.drop * max(0, self.at(x)) ** self.power

    def span(self, x):
        """The back, the edge and the half thickness."""
        s, c = self.at(x), self.centre(x)
        w, t = lerp(*self.width, s), lerp(*self.thick, s)
        low, high = c - w / 2, c + w / 2
        if s > self.point:
            f = self.taper((s - self.point) / (1 - self.point))
            high, t = low + w * f, t * f ** .6
        return low, high, t

    def section(self, x):
        low, high, t = self.span(x)
        h = high - low
        return [(high, 0), (low + .38 * h, t), (low + .06 * h, .72 * t), (low, 0), (low + .06 * h, -.72 * t), (low + .38 * h, -t)]

    def stations(self, part, broken_at, lite, middle, point):
        """Where the blade has its outlines: "full", up to the break ("root"), or from it ("tip")."""
        xs = steps(self.ROOT + 2, self.ROOT - self.length * self.point, 9 if lite else middle)
        xs += [self.ROOT - self.length * lerp(self.point, 1, k) for k in ((.4, .75, .995) if lite else point)]
        if part == "root":
            return [x for x in xs if x > broken_at + 8] + [broken_at]
        return [broken_at] + [x for x in xs if x < broken_at - 8] if part == "tip" else xs

    def row(self, x):
        """The row of the texture."""
        return max(0, min(246, 246 * (self.ROOT + 2 - x) / (self.ROOT + 2 - self.tip)))

    def surface(self, x, y, off):
        """z of the blade's side at height y."""
        low, high, t = self.span(x)
        ridge = low + .38 * (high - low)
        return max(0, t * (high - y) / (high - ridge) if y >= ridge else lerp(.72 * t, t, (y - low) / (ridge - low))) + off


class Texture:
    def __init__(self):
        self.image = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        self.pixels = self.image.load()

    def rect(self, r, colour): ImageDraw.Draw(self.image).rectangle((r[0], r[1], r[2] - 1, r[3] - 1), fill=colour)

    def dot(self, x, y, colour):
        if 0 <= x < W and 0 <= y < H:
            self.pixels[int(x), int(y)] = tuple(int(colour[i:i + 2], 16) for i in (1, 3, 5)) + (255,)

    def metal(self, r, base, light, dark):
        self.rect(r, base)
        self.rect((r[0], r[1], r[2], r[1] + 1), light)
        self.rect((r[0], r[3] - 1, r[2], r[3]), dark)


def write(name, parts, texture, dim):
    """dim: (region, brightness or colour) of the glow while no art is played."""
    folder = ASSETS / name
    texture.image.save(folder / "texture.png")
    idle = texture.image.copy()
    pixels = idle.load()
    for (x0, y0, x1, y1), k in dim:
        for x in range(x0, x1):
            for y in range(y0, y1):
                r, g, b, a = pixels[x, y]
                if a:
                    pixels[x, y] = ImageColor.getrgb(k) + (a,) if isinstance(k, str) else (int(r * k), int(g * k), int(b * k), a)
    idle.save(folder / "idle.png")
    lines, seen = [f"# {name}: made by tools/models/collab_blades.py"], {"v": {}, "vt": {}, "vn": {}}

    def index(kind, values):
        line = kind + " " + " ".join(f"{round(v, 4) + 0.0:g}" if abs(v) < 1 else f"{v:.4f}".rstrip("0").rstrip(".") for v in values)
        if line not in seen[kind]:
            seen[kind][line] = len(seen[kind]) + 1
            lines.append(line)
        return seen[kind][line]
    for part, mesh in parts.items():
        lines.append(f"o {part}")
        for points, uv, normal in mesh.faces:
            n = index("vn", normal)
            corners = [f"{index('v', p)}/{index('vt', (t[0] / W, 1 - t[1] / H))}/{n}" for p, t in zip(points, uv)]
            for i in range(1, len(corners) - 1):
                if len({corners[k].split("/")[0] for k in (0, i, i + 1)}) == 3:
                    lines.append("f " + " ".join((corners[0], corners[i], corners[i + 1])))
    echo = sum(len(points) - 2 for part in ("blade", "sheath") for points, _, _ in parts[part].faces)
    print(f"{name}: blade and sheath {echo} faces (at most {ECHO_FACES})")
    if echo > ECHO_FACES:
        sys.exit("too many faces")
    (folder / "model.obj").write_text("\n".join(lines) + "\n")


# ------------------------------------------------------------------------------------------ what the blades have in common
def collar(c, end, look):
    """The collar (habaki) at the root of the blade, which fits the mouth of the sheath."""
    mesh, rings = Mesh(), []
    for x in (c.ROOT + 3, end):
        low, high, t = c.span(x)
        rings.append((x, octagon((low + high) / 2, (high - low) / 2 + .5, t + .5, .5, .4)))
    mesh.loft(rings, whole(look), [look[1], look[3]], look)
    return mesh


def grip(height, depth, wrap, end, lite):
    mesh = Mesh()
    xs = steps(-28, 34, 2 if lite else 4)
    waist = lambda x: 1 - .12 * math.sin(math.pi * (x + 28) / 62)
    u, n = wrap[0], wrap[2] - wrap[0]
    columns = [(u, u + n * .18), (u + n * .18, u + n * .82), (u + n * .82, u + n), (u, u + n * .18)] * 2
    mesh.loft([(x, octagon(1.5, height * waist(x), depth * waist(x))) for x in xs], columns,
              [lerp(wrap[1], wrap[3], (x + 28) / 62) for x in xs], end)
    return mesh


def shell(c, xs, height, depth, last, drop):
    """The charge shell round the sheath (at most 60 vertices); last, drop: the height and the fall of its end."""
    mesh, rings = Mesh(), []
    for i, x in enumerate(xs):
        end = i == len(xs) - 1
        rings.append((x, octagon(c.centre(max(x, c.tip - 8)) - drop * end, last if end else height, depth, .62, .34)))
    rows = [W * (xs[0] - x) / 64 for x in xs]
    for (x0, a), (x1, b), u0, u1 in zip(rings, rings[1:], rows, rows[1:]):
        for j in range(8):
            i = (j + 1) % 8
            mesh.poly([(x0, *a[j]), (x0, *a[i]), (x1, *b[i]), (x1, *b[j])],
                      [(u0, H * j / 8), (u0, H * (j + 1) / 8), (u1, H * (j + 1) / 8), (u1, H * j / 8)], (x0, c.centre(x0), 0))
    return mesh


def crossed(c, mouth, tail, places):
    """Puts a point of the item models on the slot: the sheath lies behind, the blade crosses it in front. places: the
    ends of the sheath and of the blade, whole and broken."""
    def move(p, scabbard, broken):
        x, y, z = p
        start, end = places[scabbard][broken]
        if scabbard:
            s = (x - mouth) / (tail - mouth)
            offset, depth = (y - lerp(c.centre(mouth - .6), c.centre(c.tip - 8), s)) * 1.02, 9.8 + z * .83
        else:
            s = (x - GRIP) / (c.tip - GRIP)
            offset, depth = (y - lerp(1, c.centre(c.tip), s)) * 1.19, (19.85 if broken else 21.65) + z * .76
        dx, dy = end[0] - start[0], end[1] - start[1]
        size = math.hypot(dx, dy)
        return start[0] + dx * s + dy / size * offset, start[1] + dy * s - dx / size * offset, depth
    return move


def assemble(blade, sheath, effect, move):
    """All the parts. blade(part, lite) and sheath(lite) give a body and its glow; lite: the coarser item models."""
    parts = {}
    for name, part in (("blade", "full"), ("blade_damaged", "root"), ("blade_fragment", "tip")):
        parts[name], parts[name + "_luminous"] = blade(part, False)
    parts["sheath"], parts["sheath_luminous"] = sheath(False)
    parts["effect"] = effect
    for name in ("item_blade", "item_damaged", "item_bladens"):
        broken = name == "item_damaged"
        for source, scabbard, suffix in zip(blade("root" if broken else "full", True), sheath(True), ("", "_luminous")):
            mesh = Mesh().add(source, lambda p: move(p, False, broken))
            if name != "item_bladens":
                mesh.add(scabbard, lambda p: move(p, True, broken))
            parts[name + suffix] = mesh
    return parts


# ---------------------------------------------------------------------------------------------------- the quantum blade
# A double slit. Two grooves at the root (a real pair of grooves, futasuji-hi) glow; the sheath has two openings over them,
# so they shine through while the blade is sheathed and are empty when it is drawn. The guard is three pierced plates with
# light between them: two lines of light from any side. The temper line is the intensity behind a double slit.
GROOVE = (-64, -150)
BREAK = -160
STEEL, GRAPHITE, RIM, DARK, BRIGHT, WHITE, WRAP, SNAP = \
    ((0, 10), (10, 15), (15, 16)), (44, 0, 60, 16), (62, 0, 70, 16), (72, 0, 80, 8), (82, 0, 90, 16), (92, 0, 104, 16), (44, 20, 64, 84), (72, 20, 88, 36)
WHITE_FACE, GRAPHITE_FACE = (94, 4, 102, 12), (46, 4, 58, 12)


def intensity(row):
    """cos^2 fringes under a sinc^2 envelope; three groups behind the grooves, closer together toward the tip."""
    best = 0
    for middle, reach in ((131, 29), (184, 24), (224, 17)):
        q = (row - middle) / reach
        if abs(q) < 1:
            s = 1 if abs(q) < 1e-6 else math.sin(math.pi * q) / (math.pi * q)
            best = max(best, s * s * math.cos(math.pi * (row - middle) / (reach * .285)) ** 2)
    return best


def quantum_texture():
    t = Texture()
    line = [1.2 + 5.4 * intensity(y) ** .8 for y in range(249)]
    for y in range(248):
        for x in range(16):
            if x < 10:
                colour = ("#f2f6fa" if x >= 8 else "#dbe4ed") if x > line[y] + 1 else "#ffffff"
            else:
                colour = "#93a7bd" if x < 13 else "#7b8fa6"
            t.dot(x, y, colour)
        t.dot(10, y, "#fff8ee")
        t.dot(15, y, "#46566a")
    for y0, n in ((78, 22), (150, 15), (224, 10)):      # sky in the polish
        for y in range(n):
            for x in (11, 12):
                t.dot(x + (y > n // 2), y0 + y, "#c3d3e4")
    for y in range(248):                                # the glow, and the dark teal under it
        low, high = sorted((int(line[y]), int(line[y + 1])))
        for x in range(low, high + 1):
            t.dot(x, y, "#2c7184")
            t.dot(108 + x, y, "#4de6ff")
        t.dot(0, y, "#5b8fa3")
        t.dot(108, y, "#9fe9f7")
    for x in range(16):                                 # yokote, where the point begins
        t.dot(x, 231 + x // 5, "#ffffff")
    for y in range(248):                                # white lacquer
        for x in range(24):
            t.dot(18 + x, y, "#eef0ec" if x < 14 else "#dcdfdc" if x < 19 else "#b9bfc0")
        t.dot(18, y, "#ffffff")
        t.dot(41, y, "#98a1a6")
    t.metal(GRAPHITE, "#2b3643", "#5f6e80", "#171f29")
    t.metal(RIM, "#46566a", "#8fa3ba", "#222c38")
    t.rect(DARK, "#141b24")
    t.metal(BRIGHT, "#cdd7e1", "#ffffff", "#8796a8")
    t.metal(WHITE, "#eef0ec", "#ffffff", "#b9bfc0")
    t.rect(WRAP, "#2b3643")
    for y in range(20, 84):
        for x in range(44, 64):
            d = abs(x - 53.5) + abs((y - 20) % 16 - 7.5) * 1.05
            if d < 5:
                t.dot(x, y, "#eceee9" if d < 4 else "#b9bfc0")
            elif (x + y) % 5 == 0:
                t.dot(x, y, "#3d4b5c")
    t.rect(SNAP, "#dfe6ee")                             # the break: bright steel round a dark core
    for x in range(SNAP[0], SNAP[2]):
        for y, colour in ((26, "#a9b6c5"), (27, "#46566a"), (28, "#2b3643"), (29, "#8796a8")):
            t.dot(x, y + (x % 5 == 0), colour)
    t.rect(ONE, "#62ebff")
    return t


def quantum():
    c = Curve(-308, 2.4, 20.2, 1.82, (9.8, 8.4), (.66, .56), .94, lambda u: max(.03, (1 - u) ** .62))
    row = c.row
    sides = [*STEEL, *[s[::-1] for s in STEEL[::-1]]]

    def steel(part, lite):
        """The bare blade and its temper line's glow."""
        xs = c.stations(part, BREAK, lite, 17, (.2, .45, .7, .88, .995))
        body, glow = Mesh(), Mesh()
        body.loft([(x, c.section(x), .55 if x == BREAK and part != "full" else 0) for x in xs], sides, [row(x) for x in xs],
                  caps=None if part == "full" else SNAP)
        for x0, x1 in zip(xs, xs[1:]):
            if x1 > -46 or part == "root" or x0 == BREAK and part == "tip":
                continue        # the broken blade's temper line is dead up to the break
            for k in (1, -1):
                points, uv = [], []
                for x, j in ((x0, 0), (x1, 0), (x1, 1), (x0, 1)):
                    low, high, _ = c.span(x)
                    y = high if j == 0 else low + .38 * (high - low)
                    points.append((x, y, k * c.surface(x, y, .12)))
                    uv.append((108 + 10 * j, row(x)))
                glow.poly(points, uv, (x0, points[0][1], -50 * k))
        return body, glow

    def groove(lite):
        body, glow = Mesh(), Mesh()
        xs = steps(*GROOVE, 5 if lite else 7)
        for mesh, r, off, wide, end in ((body, DARK, .1, 1.05, .25), (glow, ONE, .22, .78, .12)):
            for y in (1.75, -1.75):
                for k in (1, -1):
                    for x0, x1 in zip(xs, xs[1:]):
                        points = []
                        for x, d in ((x0, 1), (x1, 1), (x1, -1), (x0, -1)):
                            h = c.centre(x) + y + d * (end if x in GROOVE else wide)
                            points.append((x, h, k * c.surface(x, h, off)))
                        mesh.poly(points, region(r), (x0, points[0][1], -50 * k))
        return body, glow

    def guard(lite):
        body, glow = Mesh(), Mesh()
        y0, inner, outer, slit = 1.2, 1.9, 4.0, 9.2

        def plate(mesh, x0, x1, k, face, rim, ends=True, pierced=not lite):
            y, z, cut = 14.4 * k, 10.2 * k, 3.3 * k
            if not pierced:
                mesh.prism([(y0 + y - cut, z), (y0 + y, z - cut), (y0 + y, cut - z), (y0 + y - cut, -z), (y0 + cut - y, -z),
                            (y0 - y, cut - z), (y0 - y, z - cut), (y0 + cut - y, z)], x0, x1, face, rim, ends)
                return
            for q in (1, -1):
                mesh.prism([(y0 + y - cut, q * z), (y0 + y, q * (z - cut)), (y0 + y, q * outer), (y0 - y, q * outer),
                            (y0 - y, q * (z - cut)), (y0 + cut - y, q * z)], x0, x1, face, rim, ends)
                for e in (1, -1):
                    mesh.prism([(y0 + e * y, q * outer), (y0 + e * y, q * inner), (y0 + e * slit, q * inner),
                                (y0 + e * slit, q * outer)], x0, x1, face, rim, ends, (1, 3))
            mesh.prism([(y0 + y, -inner), (y0 + y, inner), (y0 - y, inner), (y0 - y, -inner)], x0, x1, face, rim, ends)
        plate(body, -38.9, -37.7, .92, WHITE_FACE, WHITE)
        plate(body, -36.2, -34.3, 1, GRAPHITE_FACE, WHITE)
        plate(body, -32.8, -31.6, .92, WHITE_FACE, WHITE)
        for x0, x1 in ((-37.7, -36.2), (-34.3, -32.8)):
            if not lite:
                plate(body, x0, x1, .78, DARK, DARK, False)      # the plates cover its ends
            plate(glow, (x0 + x1) / 2 - .45, (x0 + x1) / 2 + .45, .84, ONE, ONE, False, False)
        if lite:                # turned to the viewer in the inventory: the slits are drawn on
            for z in (-2.95, 2.95):
                points = [(-39.1, y0 + y, z + d) for y, d in ((9, 1.2), (9, -1.2), (-9, -1.2), (-9, 1.2))]
                body.poly([(p[0] + .1, *p[1:]) for p in points], region(DARK), (0, y0, z))
                glow.poly(points, region(ONE), (0, y0, z))
        return body, glow

    def hilt(lite):
        body, glow = Mesh(), Mesh()
        body.add(collar(c, -46, BRIGHT)).add(grip(5.1, 3.5, WRAP, DARK, lite))
        body.loft([(-31.6, octagon(1.5, 5.6, 3.9)), (-27.5, octagon(1.5, 5.6, 3.9))], whole(GRAPHITE), [1, 15], GRAPHITE)
        body.loft([(34, octagon(1.5, 5.3, 3.6)), (37.5, octagon(1.5, 5.3, 3.6)), (GRIP, octagon(2.8, 2.7, 2.2))],
                  whole(BRIGHT), [0, 8, 15], GRAPHITE)
        for k in (1, -1):
            points = [(x, y, 3.72 * k) for x, y in ((35.2, 4), (36, 4), (36, -1), (35.2, -1))]
            glow.poly(points, region(ONE), (35.6, 1.5, 0))
        return body, glow

    def sheath(lite):
        body, glow = Mesh(), Mesh()
        high, deep = (lambda x: lerp(6.35, 5.55, c.at(x))), (lambda x: lerp(3.0, 2.5, c.at(x)))
        ring = lambda x, k=0: octagon(c.centre(x), high(x) + k, deep(x) + k, .62, .34)
        lacquer = [(19, 32), (32, 37), (37, 41), (32, 37), (19, 32), (22, 30), (18, 20), (22, 30)]
        v = lambda x: max(0, min(247, (c.ROOT - x) * .85))
        first, last = GROOVE
        body.loft([(-40.4, ring(-41, .35)), (-52, ring(-52, .35))], whole(GRAPHITE), [1, 15], DARK)
        body.loft([(-52, ring(-52)), (first, ring(first))], lacquer, [v(-52), v(first)])
        # the pierced part. Its shell is also seen from inside, through the openings of the other side
        near, far = .9, 2.6
        xs = steps(first, last, 3 if lite else 5)
        for x0, x1 in zip(xs, xs[1:]):
            middle = ((x0 + x1) / 2, (c.centre(x0) + c.centre(x1)) / 2, 0)

            def strip(top, bottom, u, inside=True):
                points = [(x, c.centre(x) + e(x)[0], e(x)[1]) for x, e in ((x0, top), (x1, top), (x1, bottom), (x0, bottom))]
                body.poly(points, [(u[0], v(x0)), (u[0], v(x1)), (u[1], v(x1)), (u[1], v(x0))], middle, inside)
            for k in (1, -1):
                side = lambda y: lambda x: (y, k * deep(x))
                shoulder = lambda q: lambda x: (q * .62 * high(x), k * deep(x))
                crown = lambda q: lambda x: (q * high(x), k * .34 * deep(x))
                strip(shoulder(1), side(far), (22, 26))
                strip(side(near), side(-near), (23, 27))
                strip(side(-far), shoulder(-1), (27, 31))
                strip(crown(1), shoulder(1), (18, 21), False)
                strip(shoulder(-1), crown(-1), (33, 40), False)
                if not lite:
                    for y, behind in ((far, far + 1), (near, 0), (-near, 0), (-far, -far - 1)):     # the openings' walls
                        points = [(x, c.centre(x) + y, k * (deep(x) - d)) for x, d in ((x0, 0), (x1, 0), (x1, 1.4), (x0, 1.4))]
                        body.poly(points, region(GRAPHITE_FACE), (middle[0], middle[1] + behind, points[0][2]))
            for q, u in ((1, (18, 20)), (-1, (37, 41))):
                strip(lambda x: (q * high(x), .34 * deep(x)), lambda x: (q * high(x), -.34 * deep(x)), u, False)
        for x in GROOVE:            # bands; their ends also close the hollow part, so one cannot look along the sheath
            body.loft([(x + 1.1, ring(x, .3)), (x - 1.1, ring(x, .3))], whole(GRAPHITE), [1, 15], DARK)
        xs = steps(last, -304, 4 if lite else 9)
        body.loft([(x, ring(x)) for x in xs], lacquer, [v(x) for x in xs])
        xs = steps(last - 3, -286, 3 if lite else 6)            # two dark inlays run on from the openings and meet
        for x0, x1 in zip(xs, xs[1:]):
            for k in (1, -1):
                for e in (1, -1):
                    points = []
                    for x, d in ((x0, 1), (x1, 1), (x1, -1), (x0, -1)):
                        s = (x - xs[0]) / (xs[-1] - xs[0])
                        points.append((x, c.centre(x) + e * 1.75 * (1 - s) + d * lerp(.62, .2, s), k * (deep(x) + .12)))
                    body.poly(points, region(GRAPHITE_FACE), (x0, points[0][1], -50 * k))
        tail = octagon(c.centre(-316) - 1, 5, 2.5, .62, .34)
        body.loft([(-303, ring(-303, .35)), (-311, ring(-311, .35)), (-321, tail, 1.5)], whole(GRAPHITE), [1, 8, 15], BRIGHT)
        glow.loft([(-307.4, ring(-307, .5)), (-308.6, ring(-308.6, .5))], whole(ONE), [250, 255])
        return body, glow

    def blade(part, lite):
        body, glow = steel(part, lite)
        if part != "tip":
            for b, g in (groove(lite), hilt(lite)):
                body.add(b)
                glow.add(g)
            b, g = guard(lite)
            turn = lambda p: p
            if lite:                                            # its face to the viewer
                cos, sin = math.cos(1.05), math.sin(1.05)
                turn = lambda p: (-35.2 + (p[0] + 35.2) * cos + p[2] * sin, p[1], p[2] * cos - (p[0] + 35.2) * sin)
            body.add(b, turn)
            glow.add(g, turn)
        return body, glow

    places = {False: [((-80, -66), (66, 73)), ((-66, -75), (66, 73))], True: [((54, -62), (-80, 42)), ((54, -71), (-66, 44))]}
    parts = assemble(blade, sheath, shell(c, [-39, -90, -140, -190, -240, -290, -330], 8.4, 4.8, 6.6, 3), crossed(c, -40.4, -321, places))
    # while no art is played the temper line is faint
    write("quantum", parts, quantum_texture(), [((108, 0, 118, 248), .42), (ONE, .88)])


# ------------------------------------------------------------------------------------------------------- the nano blade
# One thread. The nanotube drawn out of the tip is the real edge, so this is the thinnest and plainest blade: twill of
# carbon, nearly black, with one fine line of light. The tip ends in a spinneret (while the art is played the client draws
# the thread from it). The sheath is as slim as the blade and cut through once, slantwise: the monomolecular fault. Round its
# mouth lie the turns of the thread.
NANO_BREAK = -156
NANO_CUT, NANO_SLANT = -206, 1.15
CARBON, METAL, BLACK, PALE, CORD, LAYERS = (44, 0, 60, 16), (62, 0, 70, 16), (72, 0, 80, 8), (82, 0, 90, 16), (44, 20, 64, 84), (72, 20, 88, 36)
EDGE, TIP, FAULT, TURNS = (64, 250, 70, 255), (72, 250, 78, 255), (80, 250, 86, 255), (88, 250, 94, 255)


def nano_texture():
    t = Texture()
    for y in range(248):
        for x in range(16):
            t.dot(x, y, "#1b1e22" if (x + y) % 4 < 2 else "#24282d")
        # dark under the thread; the polished bevel beside it shows the edge of a blade without EU
        for x, colour in ((0, "#120d0a"), (1, "#a3adb8"), (2, "#4d565f"), (9, "#4a525b"), (10, "#14161a"), (15, "#363c44")):
            t.dot(x, y, colour)
    for y in range(231, 248):                           # the hardened point
        for x in range(1, 16):
            t.dot(x, y, "#f2f5f8" if x == 1 else "#d3dae1" if x == 8 else "#a4aeb9" if x < 9 else "#717b87")
    for x in range(16):
        t.dot(x, 230, "#0c0e10")
    for y in range(248):                                # the sheath: matt, with a light back
        for x in range(24):
            t.dot(18 + x, y, "#1e2125" if (x + y) % 4 < 2 else "#25292e")
        for x, colour in ((0, "#7d8894"), (1, "#454c55"), (5, "#4f5861"), (18, "#131518"), (19, "#181b1f"), (23, "#0f1113")):
            t.dot(18 + x, y, colour)
    t.metal(CARBON, "#31363d", "#66707b", "#171a1e")
    t.metal(METAL, "#454d57", "#8a95a1", "#20252a")
    t.rect(BLACK, "#0b0c0e")
    t.metal(PALE, "#99a3ae", "#e8edf2", "#56606a")
    for y in range(CORD[1], CORD[3]):
        for x in range(CORD[0], CORD[2]):
            t.dot(x, y, "#181b1e" if (x + y) % 2 else "#1f2327")
        for k, colour in ((0, "#59636e"), (1, "#3a4149"), (2, "#101214")):      # one cord, wound once
            t.dot(CORD[0] + (y + k) % 20, y, colour)
    for y in range(LAYERS[1], LAYERS[3]):               # the break: sheets of graphene
        for x in range(LAYERS[0], LAYERS[2]):
            t.dot(x, y, ("#5f6974", "#23272c", "#121417")[(y + (x // 6)) % 3])
    for r, colour in ((EDGE, "#ff9a3c"), (TIP, "#ffc877"), (FAULT, "#ff8e34"), (TURNS, "#ff8e34")):
        t.rect(r, colour)
    return t


def nano():
    c = Curve(-298, 2.6, 26.5, 1.9, (8.3, 7.15), (.6, .5), .925,
              lambda u: lerp(1, .62, u / .35) if u < .35 else lerp(.62, .03, (u - .35) / .65))
    sides = [(0, 9), (9, 15), (15, 16), (16, 15), (15, 9), (9, 0)]

    def blade(part, lite):
        body, glow = Mesh(), Mesh()
        xs = c.stations(part, NANO_BREAK, lite, 20, (.18, .35, .55, .78, .995))
        body.loft([(x, c.section(x), .7 if x == NANO_BREAK and part != "full" else 0) for x in xs], sides, [c.row(x) for x in xs],
                  caps=None if part == "full" else LAYERS)
        if part != "tip":
            body.add(collar(c, -44, PALE)).add(grip(4.9, 3.2, CORD, BLACK, lite))
            plate = lambda top, bottom, z, cut: [(top - cut, -z), (top, cut - z), (top, z - cut), (top - cut, z), (bottom + cut, z),
                                                 (bottom, z - cut), (bottom, cut - z), (bottom + cut, -z)]
            body.prism(plate(15, -11, 5.2, 2.2), -36.4, -34.4, CARBON, METAL)
            body.prism(plate(12, -8, 4.3, 2), -34.4, -30.4, CARBON, METAL)
            body.loft([(-30.6, octagon(1.5, 5.3, 3.5)), (-27.5, octagon(1.5, 5.3, 3.5))], whole(METAL), [1, 15], BLACK)
            body.loft([(34, octagon(1.5, 5, 3.4)), (38, octagon(1.5, 5, 3.4)), (GRIP, octagon(2.6, 2.6, 2))],
                      whole(METAL), [0, 8, 15], BLACK)
        # the thread along the edge; the dead part of a broken blade has none
        wide = 1.5 if lite else .95
        for x0, x1 in zip(xs, xs[1:]):
            if x1 > -44 or part == "tip" or x1 == NANO_BREAK:
                continue
            for k in (1, -1):
                points = []
                for x, d in ((x0, .12), (x1, .12), (x1, -wide), (x0, -wide)):
                    low, high, _ = c.span(x)
                    d = max(d, (low - high) * .8)
                    points.append((x, high + d, k * c.surface(x, min(high, high + d), .12)))
                glow.poly(points, region(EDGE), (x0, points[0][1], -50 * k))
        if part != "root":                              # the spinneret
            low = c.span(c.tip + 1.5)[0]
            size = .75 if lite else .42
            glow.prism([(low + 2 * size, -size), (low + 2 * size, size), (low, size), (low, -size)], c.tip - .6, c.tip + 2.2, TIP)
        return body, glow

    def sheath(lite):
        body, glow = Mesh(), Mesh()
        high, deep = (lambda x: lerp(5.75, 5.0, c.at(x))), (lambda x: lerp(2.75, 2.15, c.at(x)))
        ring = lambda x, k=0: octagon(c.centre(x), high(x) + k, deep(x) + k, .5, .3)
        columns = [(23, 36), (36, 40), (40, 42), (36, 40), (23, 36), (19, 23), (18, 19), (19, 23)]
        v = lambda x: max(0, min(247, (c.ROOT - x) * .86))
        gap = 2.2 if lite else 1.5
        front = [-56, *steps(-70, NANO_CUT + 9, 2 if lite else 7), NANO_CUT + gap]
        back = [NANO_CUT - gap, *steps(NANO_CUT - 9, -298, 2 if lite else 6)]
        for xs, edge in ((front, NANO_CUT + gap), (back, NANO_CUT - gap)):
            body.loft([(x, ring(x), NANO_SLANT if x == edge else 0) for x in xs], columns, [v(x) for x in xs], BLACK)
        # inside the cut: a dark core, and the light
        body.loft([(NANO_CUT + 2 * gap, ring(NANO_CUT, -.75), NANO_SLANT), (NANO_CUT - 2 * gap, ring(NANO_CUT, -.75), NANO_SLANT)],
                  whole(BLACK), [0, 8])
        glow.loft([(NANO_CUT + gap * .6, ring(NANO_CUT, -.35), NANO_SLANT), (NANO_CUT - gap * .6, ring(NANO_CUT, -.35), NANO_SLANT)],
                  whole(FAULT), [250, 255])
        y = c.centre(-298)                              # a long needle
        needle = [(-298, ring(-298)), (-304, octagon(y - 1.7, 4.5, 2, .5, .3)), (-312, octagon(y - 4.4, 3, 1.6, .5, .3)),
                  (-324, octagon(y - 8.6, 1.45, .95, .5, .3)), (-338, octagon(y - 13.6, .2, .15, .5, .3))]
        needle = needle[::2] if lite else needle
        body.loft(needle, whole(METAL), [1, 15, 1] if lite else [2, 5, 8, 11, 14])
        # the mouth: four turns of the thread between plain bands
        body.loft([(-38, ring(-40, .55)), (-41.5, ring(-41, .55))], whole(PALE), [1, 15], BLACK)
        body.loft([(-41.5, ring(-42, -.55)), (-56, ring(-56, -.55))], whole(BLACK), [0, 8])
        for i in range(4):
            x = -43.4 - i * 3.1
            if not lite:
                body.loft([(x, ring(x)), (x - 1.6, ring(x))], columns, [v(x), v(x - 1.6)], BLACK)
            glow.loft([(x - 1.9, ring(x, -.3)), (x - 2.8, ring(x, -.3))], whole(TURNS), [250, 255])
        body.loft([(-55.6, ring(-56, .3)), (-57.2, ring(-57, .3))], whole(PALE), [1, 15], BLACK)
        return body, glow

    places = {False: [((-80, -66), (66, 73)), ((-66, -75), (66, 73))], True: [((54, -62), (-79, 48)), ((54, -71), (-65, 50))]}
    parts = assemble(blade, sheath, shell(c, [-37, -90, -140, -190, -240, -290, -343], 7.6, 4.4, 5, 13), crossed(c, -38, -338, places))
    # at rest the thread is a faint warm white; it turns orange in the art
    write("nano", parts, nano_texture(), [(EDGE, "#a8957f"), (TIP, "#c4a988"), (FAULT, "#b5703f"), (TURNS, "#5a3a22")])


BLADES = {"nano": nano, "quantum": quantum}

if __name__ == "__main__":
    for blade_name in sys.argv[1:] or BLADES:
        BLADES[blade_name]()
        print("wrote", blade_name)
