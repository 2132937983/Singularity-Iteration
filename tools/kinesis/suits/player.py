"""Not equipment: somebody to wear it. Drawn here; not a picture out of the game."""
from hard import *
from block import cube


def make():
    a = Asset('player', 1, '玩家')
    L = lambda n, bone, *b: a.part(n, bone, kind='player', level=0).add(*b)
    face = ['hhhhhhhh', 'hhhhhhhh', 'h444444h', '44444444', '4w1441w4', '44433444', '44222244', '44444444']
    L('head', 'head', cube(-3.95, 24, -3.95, 3.95, 31.9, 3.95, 'skin', base=3, front=face, left=['hhhhhhhh'] * 3 + ['333hhhhh', '3333hhhh', '33333hhh', '33333333', '33333333'], right=['hhhhhhhh'] * 3 + ['hhhhh333', 'hhhh3333', 'hhh33333', '33333333', '33333333'],
                           back=['hhhhhhhh'] * 7 + ['33333333'], top=['hhhhhhhh'] * 8))
    L('chest', 'chest', cube(-3.95, 12, -1.95, 3.95, 23.95, 1.95, 'shirt', base=3))
    L('upperarm_l', 'upperarm_l', cube(4.05, 17, -1.95, 7.95, 23.95, 1.95, 'shirt', base=3))
    L('forearm_l', 'forearm_l', cube(4.1, 12.05, -1.9, 7.9, 18.4, 1.9, 'skin', base=3))
    L('thigh_l', 'thigh_l', cube(.05, 5, -1.95, 3.95, 11.95, 1.95, 'jean', base=3))
    L('shin_l', 'shin_l', cube(.08, 0.02, -1.9, 3.9, 6.4, 1.9, 'jean', base=3))
    return a.mirror()
