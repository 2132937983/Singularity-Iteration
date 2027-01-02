"""The field between two coils, as it is: two equal loops of current about one axis (Biot and Savart). Used to draw its lines; nothing here is made up."""
import math
import numpy as np

N = 48
A = (np.arange(N) + .5) * 2 * math.pi / N
CA, SA = np.cos(A), np.sin(A)


def field(r, y, loops):
    """(towards the outside, upwards) at the distances r from the axis and the heights y; loops: (radius, height, current)."""
    r, y = np.asarray(r, float)[..., None], np.asarray(y, float)[..., None]
    br = bz = 0
    for R, h, i in loops:
        dx, dz = r - R * CA, y - h
        d3 = (dx * dx + (R * SA) ** 2 + dz * dz + .4) ** 1.5
        br = br + i * (R * CA * dz / d3).sum(-1)
        bz = bz + i * (R * (R - r * CA) / d3).sum(-1)
    return br, bz


def lines(starts, loops, y0, y1, steps=26):
    """The lines that leave the height y0 at the distances 'starts', followed up to y1: rows of distances, one for each height."""
    ys = np.linspace(y0, y1, steps + 1)
    r = np.asarray(starts, float)
    out = [r]
    for a, b in zip(ys, ys[1:]):
        u, v = field(r, np.full_like(r, a), loops)
        mid = r + np.clip(u / v, -2.5, 2.5) * (b - a) / 2
        u, v = field(mid, np.full_like(r, (a + b) / 2), loops)
        r = r + np.clip(u / v, -2.5, 2.5) * (b - a)
        out.append(r)
    return ys, np.array(out)


def trace(r, y, loops, length, steps=16):
    """One line followed along itself from (r, y): it may turn and come down again, as the lines of a single coil do. Rows of (r, y)."""
    h, out = length / steps, [(r, y)]
    def way(r, y):
        u, v = field([r], [y], loops); l = math.hypot(u[0], v[0]) or 1
        return u[0] / l, v[0] / l
    for _ in range(steps):
        a, b = way(r, y); u, v = way(r + a * h / 2, y + b * h / 2)
        r, y = r + u * h, y + v * h; out.append((r, y))
    return out
