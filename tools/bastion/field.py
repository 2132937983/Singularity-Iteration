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
