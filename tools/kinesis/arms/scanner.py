"""The ore scanner. A horn sends, an array listens: two panels lie folded against the body on each side, their copper elements face to face; they
unfold to a hollow mirror that looks where the horn looks. The display lies flat on the back and stands up for the one who holds it."""
from hard import *
from block import cube
from _pal import done

P, D, T, C, E, F = 'teal', 'dark', 'titan', 'copper', 'amber', 'steel'
PIC = ['kkkkkk', 'kkkkJk', 'kJkkJk', 'JJkJJk', 'jJjJJj']


def make():
    a = Asset('scanner', 1, 'OV扫描器')
    b = a.part('body', pivot=(0, 0, 0))
    b.add(cube(-2, -.75, -5.5, 2, 3, 5.5, D, base=3), cube(-2.5, 0, -7, 2.5, 3.75, -4, P, base=3), cube(-2.75, -1.25, 4, 2.75, 4.25, 6.5, P, base=3), cube(-2, 3, -3.5, 2, 5, 2.5, P, base=3))
    g = a.part('grip', parent='body', level=2, pivot=(0, 0, -2))
    g.add(rot(cube(-1, -5.5, -3.5, 1, .5, -1.25, D, base=3) + cube(-1.5, -7.25, -4, 1.5, -5.25, -.5, P, base=3) + cube(-.75, -2, -1.25, .75, -.75, -.25, T, base=3), 'x', 22.5, (0, 0, -2)))
    h = a.part('horn', parent='body', level=2, pivot=(0, 1.5, 7))                   # a mouth stepped down to a black floor
    h.add(cube(-3, -1, 6.5, 3, 4, 7.5, T, base=3), cube(-2.75, .25, 7.5, 2.75, 2.75, 7.75, 'void', plain=True))
    for y in (-1.25, 2.75):
        h.add(cube(-4, y, 7.25, 4, y + 1.5, 9.5, T, base=4))
    for x in (-4, 2.5):
        h.add(cube(x, .25, 7.25, x + 1.5, 2.75, 9.5, T, base=3))
    m = a.part('sender', parent='horn', level=2, pivot=(0, 1.5, 7))                  # a bar across the mouth
    m.add(cube(-2, 1, 7.25, 2, 2, 8.5, E))
    m.drive('OPEN', 'move', (0, 0, 1), 2, .5, 1, 'glide')
    p = a.part('panel_l', parent='body', level=2, pivot=(2.75, 0, 4))
    p.add(cube(2.75, -2, -3.5, 3.5, 5.5, 1.25, P, base=3, left=['ppppp'] * 8), cube(2.75, -1, 1.25, 3.5, 4.5, 4, P, base=3, left=['ppp'] * 6), *[cube(3.5, y, -3, 4, y + 1, 3.5, C, base=4) for y in (-1, 1.25, 3.5)])
    p.drive('OPEN', 'turn', (0, 1, 0), -112.5, 0, .7, 'glide')
    q = a.part('leaf_l', parent='panel_l', level=2, pivot=(4, 0, -3.5))
    q.add(cube(4.25, -1.75, -3.5, 5, 5.25, 1.25, P, base=3, right=['ppppp'] * 7), cube(4.25, -.75, 1.25, 5, 4.25, 4, P, base=3, right=['ppp'] * 5), *[cube(3.75, y, -3, 4.25, y + 1, 3.5, C, base=4) for y in (.25, 2.5)])
    q.drive('OPEN', 'turn', (0, 1, 0), -157.5, .3, 1, 'glide')
    s = a.part('display', parent='body', level=2, pivot=(0, 5.5, 1.5))
    s.add(rot(cube(-4, 5.5, 1.5, 4, 11.5, 2.25, D, base=3) + cube(-3, 6, 1.25, 3, 11, 1.5, E, back=PIC), 'x', -90, (0, 5.5, 1.5)))
    s.drive('OPEN', 'turn', (1, 0, 0), 67.5, .2, 1, 'glide')
    a.socket('grip_r', 'grip', (0, -2.5, -3.25))
    a.socket('grip_l', 'body', (0, -1.25, 5.25))
    a.socket('tip', 'horn', (0, 1.5, 9.5))
    return done(a)
