"""The ore scanner. A horn sends, an array listens: four panels lie folded against the body, two on each side, their copper elements face to face; they
unfold to a hollow mirror that looks where the horn looks. The display lies flat on the back and stands up for the one who holds it."""
from hard import *
from block import cube
from _pal import done

P, D, T, C, E, F = 'teal', 'dark', 'titan', 'copper', 'amber', 'steel'
PIC = ['kkkkkkkkkk', 'kkkkkkkJkk', 'kkJkkkkJkk', 'kkJJkkJJkk', 'kJJJkkJJJk', 'jJJJjjJJJj', 'jjjjjjjjjj', 'jjjjjjjjjj']


def make():
    a = Asset('scanner', 1, 'OV扫描器')
    b = a.part('body', pivot=(0, 0, 0))
    b.add(cube(-3, -1, -9, 3, 4.5, 9, D, base=3), cube(-3.5, 0, -11, 3.5, 5.5, -7, P, base=3), cube(-4, -1.75, 7, 4, 6.5, 11, P, base=3), cube(-3, 4.5, -5.5, 3, 8, 3.5, P, base=3))
    g = a.part('grip', parent='body', level=2, pivot=(0, 0, -4))
    g.add(rot(cube(-1.5, -9, -6, 1.5, .5, -2.5, D, base=3) + cube(-2.25, -12, -7, 2.25, -8.5, -1, P, base=3) + cube(-1, -3, -2.5, 1, -1, -1.25, T, base=3), 'x', 22.5, (0, 0, -4)))
    h = a.part('horn', parent='body', level=2, pivot=(0, 2.25, 11))                 # a mouth as wide as the folded panels, stepped down to a black floor
    h.add(cube(-4.75, -1.75, 11, 4.75, 6.25, 13, T, base=3), cube(-4.5, 0, 13, 4.5, 4.5, 13.25, 'void', plain=True))
    for y in (-2, 4.5):
        h.add(cube(-6.5, y, 12.5, 6.5, y + 2, 16, T, base=4))
    for y in (0, 3.75):
        h.add(cube(-4.5, y, 13.25, 4.5, y + .75, 14.5, D, base=4))
    for x in (-6.5, 4.5):
        h.add(cube(x, 0, 12.5, x + 2, 4.5, 16, T, base=3))
    m = a.part('sender', parent='horn', level=2, pivot=(0, 2.25, 13))                # a bar across the mouth
    m.add(cube(-3.5, 1.5, 12, 3.5, 3, 13.75, C, base=3), cube(-3, 1.75, 13, 3, 2.75, 14.5, E))
    m.drive('OPEN', 'move', (0, 0, 1), 3, .5, 1, 'glide')
    p = a.part('panel_l', parent='body', level=2, pivot=(4, 0, 7))
    p.add(cube(3.5, -3.5, -5, 4.5, 8.5, 2, P, base=3, left=['ppppppp'] * 12), cube(3.5, -2, 2, 4.5, 7, 7, P, base=3, left=['ppppp'] * 9), *[cube(4.5, y, -4, 5, y + 1.5, 6, C, base=4) for y in (-2, 1.75, 5.5)])
    p.drive('OPEN', 'turn', (0, 1, 0), -112.5, 0, .7, 'glide')
    q = a.part('leaf_l', parent='panel_l', level=2, pivot=(5, 0, -5))
    q.add(cube(5.5, -3.25, -5, 6.5, 8.25, 2, P, base=3, right=['ppppppp'] * 12), cube(5.5, -1.75, 2, 6.5, 6.75, 7, P, base=3, right=['ppppp'] * 8), *[cube(5, y, -4, 5.5, y + 1.5, 6, C, base=4) for y in (-.25, 3.75)])
    q.drive('OPEN', 'turn', (0, 1, 0), -157.5, .3, 1, 'glide')
    s = a.part('display', parent='body', level=2, pivot=(0, 9, 2))
    pic = cube(-6.5, 9, 2, 6.5, 18, 3, D, base=3) + cube(-4.5, 10, 3, 4.5, 17, 3.75, P, base=3) + cube(-5, 9.5, 1.75, 5, 17.5, 2, E, back=PIC)
    s.add(rot(pic, 'x', -90, (0, 9, 2)))
    s.drive('OPEN', 'turn', (1, 0, 0), 67.5, .2, 1, 'glide')
    a.socket('grip_r', 'grip', (0, -4, -6))
    a.socket('grip_l', 'body', (0, -2, 9))
    a.socket('tip', 'horn', (0, 2.25, 16))
    return done(a)
