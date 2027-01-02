"""PROJECT BASTION IV: scenes of whole blocks. The names of Cell.java; what they look like comes from Skin.java."""
import os, sys
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..'))
from scene import Scene, S

AIR, SOFT, WALL, SHELL, FRAME, DECK, GLASS, LAMP, DRIVE, BAY, RACK, UNIT, CORE = range(13)
DOWN, UP, NORTH, SOUTH, WEST, EAST = range(6)
GRASS = 'grass_block_side|grass_block_top#91BD59|dirt'


def cell(what, face=0, gap=0, axis=0):
    return what | face << 4 | gap << 7 | axis << 9


class Yard(Scene):
    def cube(self, what, x, y, z, face=0):
        return self.cubes(what, x, y, z, x + 1, y + 1, z + 1, face)

    def cubes(self, what, x0, y0, z0, x1, y1, z1, face=0):
        self.d.setdefault('cubes', []).append([x0, y0, z0, x1, y1, z1, cell(what, face)])
        return self
