// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.cube;

/**
 * 0.1.11.488 (BASTION IV): a part of a wall, a floor or a ceiling that opens: a rectangle of whole blocks. The blocks of a base are hollow, with a skin of three pixels. When an opening
 * opens, its own skin is cut into plates; each sinks into the wall to a depth of its own and slides into the blocks beside. So nothing is folded away that has no place to go to, and
 * how wide an opening may be follows from how many blocks stand beside it.
 *
 * <p>One plan for a door a block wide and for a roof sixteen blocks wide. Both faces of the wall have plates of their own.
 *
 * @param normal the axis it is looked through, 0 to 2
 * @param axis   the axis the plates go along
 * @param wide   blocks along it
 * @param high   blocks along the third axis
 * @param plates how many lie behind each other on one side when it is open
 * @param ends   3: half goes to each side; 1: all of it to the lower end, 2: to the upper
 */
public record Opening(int x, int y, int z, int normal, int axis, int wide, int high, int plates, int ends) {
    /** The widest there is, how many blocks a plate may go into the wall, how many plates lie on each other. */
    public static final int WIDEST = 16, DEEPEST = 3, MOST = 3;
    /** Pixels: how thick a plate is, how deep the first one sinks, and the next ones below it. */
    public static final float THICK = 1.5F, FIRST = 3.25F;

    public int across() { return 3 - normal - axis; }

    public int cell(int a, int b, int of) { return (of == 0 ? x : of == 1 ? y : z) + (of == axis ? a : of == normal ? 0 : b); }

    public boolean holds(int px, int py, int pz) {
        int a = (axis == 0 ? px - x : axis == 1 ? py - y : pz - z), c = across(), b = c == 0 ? px - x : c == 1 ? py - y : pz - z, n = normal == 0 ? px - x : normal == 1 ? py - y : pz - z;
        return n == 0 && a >= 0 && a < wide && b >= 0 && b < high;
    }

    /** One plate, pixels. */
    public float width() { return wide * (ends == 3 ? 8F : 16F) / plates; }

    /** 0.1.11.491: both have a block in common. */
    public boolean meets(Opening o) {
        for (int i = 0; i < 3; i++) if (cell(0, 0, i) > o.cell(o.wide - 1, o.high - 1, i) || o.cell(0, 0, i) > cell(wide - 1, high - 1, i)) return false;
        return true;
    }

    /** How far the plate in the middle goes, pixels. */
    public float way() { return width() * plates; }

    /** How long it takes, ticks: a small door is quick, a large one has weight. */
    public float ticks() { return 9 + .16F * way(); }

    /** The plan for these blocks; null if the blocks beside have no room: {@link #lacks} says how many are missing. */
    public static Opening plan(Field f, int x, int y, int z, int normal, int axis, int wide, int high) {
        int low = room(f, x, y, z, normal, axis, wide, high, -1), up = room(f, x, y, z, normal, axis, wide, high, 1), least = Math.min(low, up), most = Math.max(low, up);
        int k = least == 0 ? MOST + 1 : (wide * 8 + least - 1) / least;
        if (k <= MOST) return new Opening(x, y, z, normal, axis, wide, high, k, 3);
        k = most == 0 ? MOST + 1 : (wide * 16 + most - 1) / most;
        return k <= MOST ? new Opening(x, y, z, normal, axis, wide, high, k, up == most ? 2 : 1) : null;
    }

    /** How many more blocks on each side it would need. */
    public static int lacks(Field f, int x, int y, int z, int normal, int axis, int wide, int high) {
        int need = (wide * 8 + MOST - 1) / MOST, have = Math.min(room(f, x, y, z, normal, axis, wide, high, -1), room(f, x, y, z, normal, axis, wide, high, 1));
        return Math.max(0, (need - have + 15) / 16);
    }

    /** Room beyond one end, over its whole height, pixels. What lies between two openings belongs to both of them by halves. */
    private static int room(Field f, int x, int y, int z, int normal, int axis, int wide, int high, int sign) {
        Opening o = new Opening(x, y, z, normal, axis, wide, high, 1, 3);
        boolean shared = false;
        int n = 0;
        for (; n < 2 * DEEPEST && !shared; n++) {
            boolean ends = false;
            for (int b = 0; b < high; b++) {
                int a = sign < 0 ? -1 - n : wide + n, px = o.cell(a, b, 0), py = o.cell(a, b, 1), pz = o.cell(a, b, 2), c = f.at(px, py, pz);
                if (Cell.leaf(c) && Cell.gap(c) != Cell.PLAIN) { ends = true; shared |= Cell.axisOf(Cell.face(c)) == normal && Cell.axis(c) == axis; }
                else if (!Cell.hollow(c) || n < DEEPEST && crossed(f, px, py, pz, normal)) ends = true;
            }
            if (ends) break;
        }
        return Math.min(DEEPEST * 16, shared ? n * 8 : n * 16);
    }

    /** In a corner the plates of the other wall come the other way. */
    private static boolean crossed(Field f, int x, int y, int z, int normal) {
        for (int s = -1; s < 2; s += 2) for (int k = 1; k <= DEEPEST; k++) {
            int c = f.at(x + (normal == 0 ? s * k : 0), y + (normal == 1 ? s * k : 0), z + (normal == 2 ? s * k : 0));
            if (Cell.leaf(c) && Cell.gap(c) != Cell.PLAIN) { if (Cell.axis(c) == normal) return true; break; }
            if (!Cell.hollow(c)) break;
        }
        return false;
    }

    /** The opening that a block belongs to: read from the blocks themselves. null: none that works. */
    public static Opening of(Field f, int x, int y, int z) {
        int c = f.at(x, y, z);
        if (Cell.gap(c) == Cell.PLAIN) return null;
        int axis = Cell.axis(c), normal = Cell.axisOf(Cell.face(c)), across = 3 - axis - normal;
        if (axis == normal) return null;
        int[] p = {x, y, z};
        int a0 = walk(f, p, c, axis, -1), a1 = walk(f, p, c, axis, 1), b0 = walk(f, p, c, across, -1), b1 = walk(f, p, c, across, 1);
        p[axis] -= a0; p[across] -= b0;
        return plan(f, p[0], p[1], p[2], normal, axis, a0 + 1 + a1, b0 + 1 + b1);
    }

    private static int walk(Field f, int[] p, int like, int axis, int sign) {
        int n = 0;
        int[] q = p.clone();
        while (n < WIDEST) { q[axis] += sign; int c = f.at(q[0], q[1], q[2]); if (Cell.gap(c) == Cell.PLAIN || Cell.axis(c) != Cell.axis(like) || Cell.axisOf(Cell.face(c)) != Cell.axisOf(Cell.face(like))) break; n++; }
        return n;
    }

    /** Borders of the plates, pixels from the lower end. */
    public float[] parts() {
        int n = ends == 3 ? 2 * plates : plates;
        float[] out = new float[n + 1];
        for (int i = 0; i <= n; i++) out[i] = i * width();
        return out;
    }

    // ------------------------------------------------------------------ how it moves
    /** Of its time: until it lies deep enough, and when it begins to slide. */
    public static final float SUNK = .24F, GOES = .26F;

    /** Which plate it is of its stack, 0 next to the wall it goes into. part: from the lower end. */
    public int order(int part) { return ends == 1 ? part : ends == 2 ? plates - 1 - part : part < plates ? part : 2 * plates - 1 - part; }
    /** -1: it goes to the lower end. */
    public int way(int part) { return ends == 1 || ends == 3 && part < plates ? -1 : 1; }

    /** How deep a plate lies, pixels from the face of the wall to its own. q: how far all of it is, 0 shut, 1 open. */
    public float deep(int order, float q) { return (FIRST + THICK * order) * ease(q / SUNK); }

    /** How far it has gone, pixels. The one in the middle goes first and takes the others with it, one after the other. */
    public float gone(int order, float q) {
        float lead = way() * ease((q - GOES) / (1 - GOES));
        return Math.max(0, lead - (plates - 1 - order) * width());
    }

    /** One may go through. */
    public static final float PASS = .62F;

    static float ease(float t) { t = Math.max(0, Math.min(1, t)); return t * t * t * (t * (t * 6 - 15) + 10); }
}
