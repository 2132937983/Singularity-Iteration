"""
The bay of each piece, seen from outside: what runs in it is a slit of light in a plate that was there before. Nothing runs: nothing is drawn, and the suit is as it was built.
As many slits as the piece has room: on the spine of the nano chestplate they are its six dark gaps. A nano slit has two halves, because a denser lattice has the finer grid.
"""
from hard import *

OUT = .18                                                                      # over the hair that the blocks of a bone are larger by


class Bays:
    def __init__(self, suit, mat):
        self.a, self.mat, self.n = Asset('bays_' + suit, 1, '舱位'), mat, {}

    def slit(self, slot, bone, x, y, z, side=1, like=None):
        """One of x, y, z is a plane and the sign of the way it looks; side -1: the same on the other half of the body. like: pivot and drives of the plate it is on."""
        at = [x, y, z]
        k = next(i for i, v in enumerate(at) if isinstance(v[1], str))
        plane, s = at[k][0] + (OUT if at[k][1] == '+' else -OUT), 1 if at[k][1] == '+' else -1
        u, w = (k + 1) % 3, (k + 2) % 3
        v = np.zeros((4, 3))
        v[:, k] = plane
        v[:, u] = [at[u][0], at[u][1], at[u][1], at[u][0]]
        v[:, w] = [at[w][0], at[w][0], at[w][1], at[w][1]]
        f = [Face(v if s > 0 else v[::-1], self.mat)]
        pivot, drives = like or ((0, 0, 0), [])
        if side < 0:
            f, bone, pivot = flip(f), bone[:-2] + '_r' if bone.endswith('_l') else bone, (-pivot[0],) + tuple(pivot[1:])
            drives = [(c, h, tuple(q * e for q, e in zip(ax, (-1, 1, 1) if h == 'move' else (1, -1, -1))), v) for c, h, ax, v in drives]
        i = self.n.setdefault(slot, 0)
        self.n[slot] += 1
        p = self.a.part('%s%02d' % (slot, i), bone, level=1, pivot=pivot)
        for q in f:
            q.art, q.tone, q.plain = None, 3, True
        p.add(f)
        for c, h, ax, v in drives:
            p.drive(c, h, ax, v)

    def halves(self, slot, bone, x, y, z, side=1, like=None):
        """Cut across its length."""
        at = [x, y, z]
        k = max((i for i in range(3) if not isinstance(at[i][1], str)), key=lambda i: at[i][1] - at[i][0])
        m = sum(at[k]) / 2
        for r in ((m, at[k][1]), (at[k][0], m)):
            self.slit(slot, bone, *[r if i == k else at[i] for i in range(3)], side, like)


def nano():
    b = Bays('nano', 'green')
    for y in (30.5, 28.75, 27, 25.25):                                             # the spine goes on over the back of the head, between the halves of a solar panel
        b.halves('head', 'head', (-1, 1), (y, y + 1), (-5.5, '-'))
    h = 11.5 / 12
    for k in range(6):
        b.halves('chest', 'chest', (-1, 1), (25 - h * (2 * k + 2), 25 - h * (2 * k + 1)), (-4, '-'))
    for y in (9.5, 7.75):
        for s in (1, -1):
            b.halves('legs', 'thigh_l', (1.125, 3.125), (y, y + 1), (-2.75, '-'), s)
    for z in (.1, -1.6):
        for s in (1, -1):
            b.halves('feet', 'shin_l', (5, '+'), (3.6, 6.2), (z, z + 1), s)
    return b.a


def quantum():
    b = Bays('quantum', 'cyan')
    for z in (2, .5):
        for s in (1, -1):
            b.slit('head', 'head', (5.5, '+'), (25.75, 27.25), (z, z + .9), s)
    b.slit('head', 'head', (-.5, .5), (26, 29), (-5.75, '-'))
    for y in (22.5, 19.75, 17, 14.25):
        b.slit('chest', 'chest', (-.5, .5), (y, y + 2), (-4, '-'))
    for x in (.75, -1.75, -.5):
        b.slit('legs', 'pelvis', (x, x + 1), (11, 12.5), (-4, '-'))
    for s in (1, -1):
        b.slit('feet', 'shin_l', (5, '+'), (4, 6), (-.5, .5), s)
    b.slit('feet', 'shin_l', (1.6, 2.6), (3, 5), (-2.5, '-'))
    return b.a


def eclipse():
    b = Bays('eclipse', 'corona')
    for z in (-1, -2.75):
        for s in (1, -1):
            b.slit('head', 'head', (6.25, '+'), (28, 31), (z, z + 1), s)
    b.slit('head', 'head', (-.5, .5), (26, 29), (-6, '-'))
    for y in (23.25, 15.5):
        for s in (1, -1):
            b.slit('chest', 'chest', (2.75, 3.75), (y, y + 1.25), (-4, '-'), s)
    for s in (1, -1):
        b.slit('legs', 'hip_l', (6.5, '+'), (9, 12), (-.5, .5), s, ((5, 12.5, 0), [('POWER', 'move', (1, 0, 0), 1.5)]))
    b.slit('legs', 'pelvis', (-.5, .5), (11, 12.5), (-4, '-'))
    for s in (1, -1):
        b.slit('feet', 'shin_l', (6.25, '+'), (3, 6), (-.5, .5), s)
    b.slit('feet', 'shin_l', (1.5, 2.5), (3, 5.5), (-4, '-'))
    return b.a


def make(v='a'):
    return [nano(), quantum(), eclipse()]
