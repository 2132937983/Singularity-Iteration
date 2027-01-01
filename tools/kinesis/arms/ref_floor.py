"""Not equipment: ground to stand on."""
from hard import *
from block import cube


def make():
    out = []
    for n, m in (('grass', 'grass'), ('stone', 'stone')):
        a = Asset('floor_' + n, 1, '地面')
        g = a.part('floor')
        for x in range(-6, 6):
            for z in range(-6, 6):
                g.add(cube(x * 16, -16, z * 16, x * 16 + 16, 0, z * 16 + 16, m)[4:5])
        out.append(a)
    return out
