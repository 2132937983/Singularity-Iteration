// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.cube;

import java.util.HashMap;
import java.util.Map;

/**
 * 0.1.11.488 (BASTION IV): where a plan is drawn. Everything is said as somebody sees it who stands before a wall: x to the right, y up, z towards him; the wall itself is at z 0 and what
 * is behind it below 0. {@link #at} turns that to any side. y 0 is where feet are; the floor is at -1.
 */
final class Site {
    private final Map<Long, Integer> cells;
    private final int ox, oy, oz, turn;

    Site() { this(new HashMap<>(), 0, 0, 0, 0); }
    private Site(Map<Long, Integer> cells, int ox, int oy, int oz, int turn) { this.cells = cells; this.ox = ox; this.oy = oy; this.oz = oz; this.turn = turn; }

    /** A wall that looks to this side; its origin in the coordinates of this site. */
    Site at(int side, int x, int y, int z) { int[] p = put(x, y, z); return new Site(cells, p[0], p[1], p[2], (turn + quarters(side)) % 4); }

    private static int quarters(int side) { return side == Cell.SOUTH ? 0 : side == Cell.EAST ? 1 : side == Cell.NORTH ? 2 : 3; }
    private static final int[] ROUND = {Cell.SOUTH, Cell.EAST, Cell.NORTH, Cell.WEST};

    private int[] put(int x, int y, int z) {
        return switch (turn) { case 0 -> new int[]{ox + x, oy + y, oz + z}; case 1 -> new int[]{ox + z, oy + y, oz - x}; case 2 -> new int[]{ox - x, oy + y, oz - z}; default -> new int[]{ox - z, oy + y, oz + x}; };
    }

    private int turned(int cell) {
        int face = Cell.face(cell);
        return face < 2 || Cell.what(cell) < Cell.LAMP ? cell : Cell.of(Cell.what(cell), ROUND[(quarters(face) + turn) % 4]);
    }

    /** From a corner to another, both of them too. */
    Site fill(int cell, int x0, int y0, int z0, int x1, int y1, int z1) {
        for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) set(cell, x, y, z);
        return this;
    }

    Site set(int cell, int x, int y, int z) { int[] p = put(x, y, z); cells.put(Works.key(p[0], p[1], p[2]), turned(cell)); return this; }
    int get(int x, int y, int z) { int[] p = put(x, y, z); return cells.getOrDefault(Works.key(p[0], p[1], p[2]), Works.KEEP); }

    Map<Long, Integer> cells() { return cells; }

    // ------------------------------------------------------------------ rooms
    /** A room: the numbers are those of its inside. Walls, a floor and a ceiling one block thick. */
    Site room(int x0, int z0, int x1, int z1, int high) {
        fill(Cell.SHELL, x0 - 1, 0, z0 - 1, x1 + 1, high - 1, z1 + 1).fill(Cell.DECK, x0 - 1, -1, z0 - 1, x1 + 1, -1, z1 + 1).fill(Cell.SHELL, x0 - 1, high, z0 - 1, x1 + 1, high, z1 + 1);
        return fill(Cell.AIR, x0, 0, z0, x1, high - 1, z1);
    }

    /** What carries it: a post in each corner from the floor to the ceiling, and a beam around its top. */
    Site bones(int x0, int z0, int x1, int z1, int high) {
        for (int i = 0; i < 4; i++) fill(Cell.FRAME, i % 2 == 0 ? x0 - 1 : x1 + 1, -1, i < 2 ? z0 - 1 : z1 + 1, i % 2 == 0 ? x0 - 1 : x1 + 1, high, i < 2 ? z0 - 1 : z1 + 1);
        return edge(Cell.FRAME, x0 - 1, high, z0 - 1, x1 + 1, z1 + 1);
    }

    /** The edge of a rectangle that lies flat. */
    Site edge(int cell, int x0, int y, int z0, int x1, int z1) { return fill(cell, x0, y, z0, x1, y, z0).fill(cell, x0, y, z1, x1, y, z1).fill(cell, x0, y, z0, x0, y, z1).fill(cell, x1, y, z0, x1, y, z1); }

    Site lamps(int x0, int y, int z0, int x1, int z1) { return fill(Cell.of(Cell.LAMP, Cell.DOWN), x0, y, z0, x1, y, z1); }
    /** A line of light in the floor that leads somewhere. */
    Site line(int x0, int z0, int x1, int z1) { return fill(Cell.of(Cell.LAMP, Cell.UP), x0, -1, z0, x1, -1, z1); }

    // ------------------------------------------------------------------ what stands in a wall. All of it at the wall of this site
    /** A door in a frame: w wide, h high, its left edge at x. */
    Site gate(int x, int w, int h) {
        fill(Cell.FRAME, x - 1, 0, 0, x + w, h, 0).fill(Cell.SHELL, x, 0, 0, x + w - 1, h - 1, 0).fill(Cell.DECK, x, -1, 0, x + w - 1, -1, 0);
        return set(Cell.of(Cell.DRIVE, Cell.EAST), x - 1, 1, 0);
    }

    /** A room that nobody sees behind the wall: w wide, three high, two deep; a bay in its floor if it is to have one. */
    Site niche(int x, int w, boolean bay, boolean racks) {
        fill(Cell.SHELL, x - 1, 0, -3, x + w, 3, 0).fill(Cell.DECK, x - 1, -1, -3, x + w, -1, 0).fill(Cell.AIR, x, 0, -2, x + w - 1, 2, -1).fill(Cell.of(Cell.LAMP, Cell.DOWN), x, 3, -2, x + w - 1, 3, -2);
        for (int i = 1; i < w - 1; i++) set(Cell.of(Cell.DRIVE, Cell.SOUTH), x + i, 3, -1);
        int m = x + w / 2;
        if (bay) set(Cell.of(Cell.BAY, Cell.UP), m, -1, -1);
        if (racks) for (int i = 0; i < w; i++) if (!bay || x + i != m) fill(Cell.of(Cell.RACK, Cell.SOUTH), x + i, 1, -3, x + i, 2, -3);
        return this;
    }

    Site racks(int x, int y, int w, int h) { return fill(Cell.of(Cell.RACK, Cell.SOUTH), x, y, 0, x + w - 1, y + h - 1, 0); }
    Site dock(int x, int y) { return set(Cell.of(Cell.BAY, Cell.SOUTH), x, y, 0); }
    Site glass(int x, int y, int w, int h) { return fill(Cell.FRAME, x - 1, y - 1, 0, x + w, y + h, 0).fill(Cell.GLASS, x, y, 0, x + w - 1, y + h - 1, 0); }

    /** The Armory in a recess between units. */
    Site vault(int x) {
        fill(Cell.FRAME, x - 2, 0, -1, x + 2, 3, 0).fill(Cell.DECK, x - 2, -1, -1, x + 2, -1, 0).fill(Cell.AIR, x - 1, 0, 0, x + 1, 2, 0);
        fill(Cell.UNIT, x - 1, 0, -1, x + 1, 2, -1);
        return set(Cell.of(Cell.LAMP, Cell.DOWN), x, 3, 0).set(Cell.of(Cell.CORE, Cell.SOUTH), x, 0, 0);
    }

    // ------------------------------------------------------------------ what lies in a floor or a roof: w by w around the middle x z
    Site hatch(int cell, int x, int y, int z, int half) {
        edge(Cell.FRAME, x - half - 1, y, z - half - 1, x + half + 1, z + half + 1).fill(cell, x - half, y, z - half, x + half, y, z + half);
        return set(Cell.of(Cell.DRIVE, Cell.SOUTH), x, y, z - half - 1);
    }

    /** What is under a deck when it is away. */
    Site pit(int x, int y, int z, int half) { return fill(Cell.FRAME, x - half - 1, y, z - half - 1, x + half + 1, y, z + half + 1); }

    /** Four posts at the corners of a hatch, from y0 to y1: what the deck runs on. */
    Site rails(int x, int y0, int z, int y1, int half) {
        for (int i = 0; i < 4; i++) fill(Cell.FRAME, x + (i % 2 == 0 ? -1 : 1) * (half + 1), y0, z + (i < 2 ? -1 : 1) * (half + 1), x + (i % 2 == 0 ? -1 : 1) * (half + 1), y1, z + (i < 2 ? -1 : 1) * (half + 1));
        return this;
    }
}
