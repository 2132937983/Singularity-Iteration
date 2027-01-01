"""The soft suit under every armour: the body of the player itself, a dark weave, cut at elbow, knee and waist so that it can bend."""
from hard import *
from block import cube


def lining(a, mat='weave'):
    L = lambda n, bone, *b: a.part('lining_' + n, bone, kind='lining', level=0).add(*b)
    L('head', 'head', cube(-4, 24, -4, 4, 32, 4, mat))
    L('chest', 'chest', cube(-4, 12, -2, 4, 24, 2, mat))
    L('upperarm_l', 'upperarm_l', cube(4, 17, -2, 8, 24, 2, mat))
    L('forearm_l', 'forearm_l', cube(4.05, 12, -1.95, 7.95, 18.5, 1.95, mat))
    L('thigh_l', 'thigh_l', cube(.02, 5, -2, 4, 12, 2, mat))
    L('shin_l', 'shin_l', cube(.04, 0, -1.95, 3.95, 6.5, 1.95, mat))
