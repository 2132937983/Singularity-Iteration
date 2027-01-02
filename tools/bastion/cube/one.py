"""The first picture of BASTION IV: one block, and what becomes of it beside others."""
from yard import *


def parade():
    """Each block by itself, by day, seen from two corners."""
    s = Yard((-2, -1, -8), (30, 12, 10), 1600, 900)
    s.fill(-2, -1, -8, 30, 0, 10, GRASS)
    row = [(SHELL, 0), (FRAME, 0), (DECK, 0), (GLASS, 0), (LAMP, SOUTH), (DRIVE, SOUTH), (BAY, UP), (RACK, SOUTH), (UNIT, 0), (CORE, SOUTH)]
    for i, (w, f) in enumerate(row): s.cube(w, 2 + i * 2, 0, 0, f)
    s.shot('one_a', (7, 2.6, 6.2), (6.6, .5, .5), 50)
    s.shot('one_b', (16.5, 2.6, 6.2), (16.5, .5, .5), 50)
    s.shot('one_c', (21.5, 2.3, 3.4), (20.4, .6, .4), 42)
    s.shot('one_d', (1.2, 2.0, 3.2), (2.6, .5, .5), 42)
    s.draw('one')


def groups():
    """Two, a square, nine, a wall, a corner, a beam, a door frame."""
    s = Yard((-4, -1, -14), (44, 14, 12), 1600, 900)
    s.fill(-4, -1, -14, 44, 0, 12, GRASS)
    s.cubes(SHELL, 0, 0, 0, 2, 1, 1)
    s.cubes(SHELL, 4, 0, 0, 6, 2, 1)
    s.cubes(SHELL, 8, 0, 0, 11, 3, 1)
    s.cubes(SHELL, 14, 0, 0, 23, 5, 1).cubes(SHELL, 22, 0, 1, 23, 5, 6)
    s.cubes(FRAME, 14, 5, 0, 23, 6, 1).cubes(FRAME, 22, 5, 1, 23, 6, 6).cubes(FRAME, 13, 0, 0, 14, 6, 1).cubes(FRAME, 22, 0, 6, 23, 6, 7)
    s.cubes(DECK, 14, -1, 1, 22, 0, 8)
    s.cubes(GLASS, 16, 2, 0, 19, 4, 1)
    s.cubes(FRAME, 26, 0, 0, 27, 5, 1).cubes(FRAME, 31, 0, 0, 32, 5, 1).cubes(FRAME, 27, 4, 0, 31, 5, 1)
    s.cubes(LAMP, 35, 1, 0, 39, 2, 1, SOUTH).cubes(SHELL, 35, 0, 0, 39, 1, 1).cubes(SHELL, 35, 2, 0, 39, 3, 1)
    s.shot('grp_a', (5.5, 3.6, 10), (5.5, 1.2, .5), 55)
    s.shot('grp_b', (15, 3.4, 10.5), (18.6, 2.4, .5), 60)
    s.shot('grp_c', (30.5, 3.4, 9), (32, 1.9, .5), 55)
    s.shot('grp_d', (12, 7.5, -9), (19, 2, 1), 55)
    s.draw('groups')


if __name__ == '__main__':
    for n in sys.argv[1:] or ('parade', 'groups'): globals()[n]()
