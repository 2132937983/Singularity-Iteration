// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.cube;

/**
 * 0.1.11.488 (BASTION IV): what stands in one cell, as far as a base is concerned, in one number: what it is, where it looks, and what it is doing if it is part of a leaf.
 *
 * <p>A base is made of whole blocks. Four of them are its body: the white shell, which may open; the dark frame, which never moves; the deck one walks on; the window. The others do
 * something. What a block looks like and what it does follows from the blocks beside it ({@link Skin}, {@link Opening}), and from nothing else.
 */
public final class Cell {
    private Cell() { }

    /** Nothing; something that hides nothing; a whole block of anybody. */
    public static final int AIR = 0, SOFT = 1, WALL = 2;
    public static final int SHELL = 3, FRAME = 4, DECK = 5, GLASS = 6, LAMP = 7, DRIVE = 8, BAY = 9, RACK = 10, UNIT = 11, CORE = 12;

    /** A cell of a leaf: no leaf; shut; on its way, still a wall; out of the way. */
    public static final int PLAIN = 0, SHUT = 1, MOVES = 2, OPEN = 3;

    /** A lamp at rest. */
    public static int rests(int lamp) { return what(lamp) == LAMP ? lamp | SHUT << 7 : lamp; }

    /** The sides in the order of the game: down, up, north, south, west, east. */
    public static final int DOWN = 0, UP = 1, NORTH = 2, SOUTH = 3, WEST = 4, EAST = 5;
    static final int[][] STEP = {{0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}};

    public static int of(int what) { return what; }
    public static int of(int what, int face) { return what | face << 4; }

    /** axis: the way its plates go, 0 to 2. */
    public static int of(int what, int face, int gap, int axis) { return what | face << 4 | gap << 7 | axis << 9; }

    public static int what(int cell) { return cell & 15; }
    public static int face(int cell) { return cell >> 4 & 7; }
    public static int gap(int cell) { return cell >> 7 & 3; }
    public static int axis(int cell) { return cell >> 9 & 3; }

    public static int axisOf(int side) { return side < 2 ? 1 : side < 4 ? 2 : 0; }
    public static int step(int side, int axis) { return STEP[side][axis]; }
    /** The side that looks along an axis. */
    public static int side(int axis, boolean up) { return (axis == 1 ? 0 : axis == 2 ? 2 : 4) + (up ? 1 : 0); }

    /** Built of the blocks of a base. */
    public static boolean base(int cell) { return what(cell) >= SHELL; }

    /** It is hollow and has walls of its own: plates of a neighbour find room in it. */
    public static boolean hollow(int cell) { int w = what(cell); return (w == SHELL || w == FRAME || w == DECK || w == LAMP || w == DRIVE) && (gap(cell) == PLAIN || w == LAMP); }

    /** It may be cut into plates. */
    public static boolean leaf(int cell) { int w = what(cell); return w == SHELL || w == DECK; }

    /** Nobody sees what is behind it. */
    public static boolean hides(int cell) { int w = what(cell); return w == WALL || w >= SHELL && w != GLASS && (gap(cell) < MOVES || !leaf(cell)); }

    /** The same plates run over it: shell, and the plain sides of what is built in a shell. */
    static boolean white(int cell, int side) {
        return switch (what(cell)) {
            case SHELL -> true;
            case LAMP, RACK, BAY -> face(cell) != side;
            default -> false;
        };
    }

    // ------------------------------------------------------------------ an opening in the state of a block: 0, or 1 + 3 * (2 * normal + which of the other two axes) + how - 1
    public static final int MARKS = 18;
    public static int mark(int normal, int axis, int how) { return how == PLAIN ? 0 : 1 + 3 * (2 * normal + (axis == (normal == 0 ? 1 : 0) ? 0 : 1)) + how - 1; }
    public static int markHow(int m) { return m == 0 ? PLAIN : 1 + (m - 1) % 3; }
    public static int markNormal(int m) { return (m - 1) / 6; }
    public static int markAxis(int m) { int n = markNormal(m); return (m - 1) / 3 % 2 == 0 ? n == 0 ? 1 : 0 : n == 2 ? 1 : 2; }
}
