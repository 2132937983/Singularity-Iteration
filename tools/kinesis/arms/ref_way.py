"""Not equipment: what one climbs, rides, rows and sleeps on. Sizes as in the game, in the pixels of a body."""
from hard import *
from block import cube


def make():
    a = Asset('ref_ladder', 1, '梯子')                                             # its face is where the game keeps the middle of a climber off: 4.9 pixels
    p = a.part('ladder')
    for y in range(0, 17, 4):
        p.add(cube(-7, y + 1, 5.1, 7, y + 2.6, 6.2, 'wood'))
    p.add(cube(-6.5, 0, 5.4, -4.5, 17.07, 6.6, 'bark'), cube(4.5, 0, 5.4, 6.5, 17.07, 6.6, 'bark'), cube(-8.5, 0, 8.2, 8.5, 17.07, 25, 'stone'))
    h = Asset('ref_horse', 1, '马')
    h.part('horse').add(cube(-5.3, -5, -15, 5.3, 6, 8, 'bark'), cube(-2.2, 2, 7, 2.2, 15, 14, 'bark'), cube(-3.2, 12, 8, 3.2, 17.5, 20, 'bark'),
                        *[cube(x, -17, z, x + 4.2, -5, z + 4.2, 'bark') for x in (-5.2, 1) for z in (-14, 3)])
    b = Asset('ref_boat', 1, '船')
    b.part('boat').add(cube(-8.5, 5, -16, 8.5, 8, 15, 'wood'), cube(-10.6, 7, -16, -8.5, 13, 15, 'wood'), cube(8.5, 7, -16, 10.6, 13, 15, 'wood'), cube(-8.5, 7, 15, 8.5, 13, 17, 'wood'), cube(-8.5, 7, -18, 8.5, 13, -16, 'wood'))
    s = Asset('ref_bed', 1, '床')
    s.part('bed').add(cube(-8.5, -1, -11.4, 8.5, 33, -2.2, 'wood'), cube(-8.4, -1, -2.2, 8.4, 33, -2.15, 'stone'))
    return [a, h, b, s]
