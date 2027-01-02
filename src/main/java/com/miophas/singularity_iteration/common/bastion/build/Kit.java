// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.build;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 0.1.11.470 (BASTION): what a base is built of. A module is set down as one thing and takes up cells of the world; each cell is an ordinary block that draws its own piece
 * ({@link Slices}), so a wall costs what any block costs, is lit where it stands and disappears with its own section.
 *
 * <p>A module stands in one of eight turns, a column in one of sixteen. Walls turn by 45 degrees: along a diagonal three cells are as long as four along an axis (4.24), so a
 * wall is stretched by a sixteenth there and eight sides close without a gap. Columns turn by 22.5 degrees, because one of them stands between a straight side and a slanted one.
 *
 * <p>Space of a module, in blocks: x along it, y up, z out of its front; 0 0 0 is the middle of its foot. Boxes and lamps are given in pixels, 16 to a block.
 */
public final class Kit {
    private Kit() { }

    /** The sides of a cell, in the order of the game: down, up, north, south, west, east. */
    public static final int DOWN = 1, UP = 2, NORTH = 4, SOUTH = 8, WEST = 16, EAST = 32, ALL = 63;

    /** What a module does to the light that goes from cell to cell. */
    public enum Shut {
        /** Nothing: it goes through. */
        OPEN,
        /** It comes in at the front and does not leave at the back. */
        BACK,
        /** A roof: it comes in from below and does not leave above. */
        TOP,
        /** The middle of the column does not let it through. */
        CORE
    }

    /** What may stand next to what ({@link Stand}). */
    public enum Family { WALL, WALK, WALK_TURN, COLUMN, ROOF, SMALL }

    /**
     * @param step   degrees of one turn
     * @param light  the block light its lamps give, for the game and for what does not belong to a base; 0: no lamp
     * @param power  how bright its lamps are for the modules around ({@link Gleam})
     * @param colour of its lamps, 0xRRGGBB
     * @param boxes  what one bumps into: x0 y0 z0 x1 y1 z1; with a seventh number: what one can only point at, or what is there only while it is shut
     * @param lamps  a point of each cell that holds a lamp: x y z
     */
    public record Kind(String name, Family family, int w, int h, int d, float step, Shut shut, int light, float power, int colour, float[][] boxes, float[][] lamps) {
        public int turns() { return Math.round(360 / step); }
        public float yaw(int turn) { return turn * step; }
        /** Aslant a wall takes a row of cells like stairs. What is as deep as it is wide stays in its square and only turns in it. */
        public boolean slanted(int turn) { return step == 45 && family != Family.SMALL && (turn & 1) != 0; }
        /** How many parts it has at most, over all turns. */
        public int parts() {
            int n = 0;
            for (int i = 0; i < turns(); i++) n = Math.max(n, layout(this, i).cells.length);
            return n;
        }
        /** How large one block of it is when all of it fills the slot of an item. */
        public float slot() {
            float w = 0, h = 0;
            for (float[] b : boxes) { w = Math.max(w, (Math.max(-b[0], b[3]) + Math.max(-b[2], b[5])) / 8); h = Math.max(h, b[4] / 16); }
            return 1.44F / Math.max(w * .707F, w * .354F + h * .866F);
        }
        @Override public String toString() { return name; }
        @Override public boolean equals(Object o) { return this == o; }
        @Override public int hashCode() { return name.hashCode(); }
    }

    /**
     * The cells of a module in one turn: part number to x y z, counted from the lowest corner of its box. cx, cz: where the middle of its foot is; stretch: along it.
     */
    public record Layout(Kind kind, int turn, int[][] cells, float cx, float cz, float stretch, int wide, int deep) {
        public int part(int x, int y, int z) {
            for (int i = 0; i < cells.length; i++) if (cells[i][0] == x && cells[i][1] == y && cells[i][2] == z) return i;
            return -1;
        }

        /** The part to which a place belongs, also one that lies a little beyond the cells. */
        public int near(double x, double y, double z) {
            int best = 0;
            double least = Double.MAX_VALUE;
            for (int i = 0; i < cells.length; i++) {
                int[] c = cells[i];
                double dx = Math.max(0, Math.abs(x - c[0] - .5) - .5), dy = Math.max(0, Math.abs(y - c[1] - .5) - .5), dz = Math.max(0, Math.abs(z - c[2] - .5) - .5), q = dx * dx + dy * dy * 4 + dz * dz;
                if (q < least) { least = q; best = i; }
            }
            return best;
        }

        /** Which sides of a part do not let light through. */
        public int shut(int part) {
            int[] c = cells[part];
            switch (kind.shut) {
                case BACK -> {
                    double a = Math.toRadians(kind.yaw(turn)), bx = -Math.sin(a), bz = -Math.cos(a);
                    return (bx > .1 ? EAST : 0) | (bx < -.1 ? WEST : 0) | (bz > .1 ? SOUTH : 0) | (bz < -.1 ? NORTH : 0);
                }
                case TOP -> { return UP; }
                case CORE -> { return Math.abs(c[0] + .5F - cx) < .6F && Math.abs(c[2] + .5F - cz) < .6F ? ALL : 0; }
                default -> { return 0; }
            }
        }

        /**
         * The part that this one becomes when the world is turned by quarters (clockwise, seen from above) after it was mirrored (x: 1 or -1, z: 1 or -1).
         * It belongs to the layout of {@link Kit#turned}. -1: none. Two blocks deep and aslant, a module takes the cells at one of its ends only, so that the next one finds
         * room; in a mirror that is the other end, and one column of it has no place. So it is with a turn of the walk, which fills what those leave.
         */
        public int moved(int part, int x, int z, int quarters) {
            double dx = (cells[part][0] + .5 - cx) * x, dz = (cells[part][2] + .5 - cz) * z;
            for (int i = 0; i < (quarters & 3); i++) { double q = dx; dx = -dz; dz = q; }
            Layout to = layout(kind, turned(kind, turn, x, z, quarters));
            return to.part((int) Math.floor(to.cx + dx), cells[part][1], (int) Math.floor(to.cz + dz));
        }

        /** True when a lamp of the module lies in this part. */
        public boolean lit(int part) {
            for (float[] l : kind.lamps) {
                double a = Math.toRadians(kind.yaw(turn)), c = Math.cos(a), s = Math.sin(a), lx = l[0] / 16 * stretch, lz = l[2] / 16;
                if (part == near(cx + lx * c + lz * s, l[1] / 16, cz - lx * s + lz * c)) return true;
            }
            return false;
        }

        /** What one can point at inside of a part: boxes x0 y0 z0 x1 y1 z1 in pixels of its cell. A slanted one is made of steps of a quarter block. */
        public List<float[]> solid(int part) { return solid(part, true); }

        /** The same; all: also what one walks through. */
        public List<float[]> solid(int part, boolean all) { return solid(part, all, kind.boxes); }

        /** The same of other boxes that go with the module. */
        public List<float[]> solid(int part, boolean all, float[]... boxes) {
            List<float[]> out = new ArrayList<>();
            int[] at = cells[part];
            double a = Math.toRadians(kind.yaw(turn)), c = Math.cos(a), s = Math.sin(a);
            for (float[] b : boxes) {
                if (b.length > 6 && !all) continue;
                float y0 = Math.max(0, b[1] - at[1] * 16), y1 = Math.min(16, b[4] - at[1] * 16);
                if (y1 <= y0) continue;
                if (Math.abs(Math.sin(a * 2)) < 1e-4) {
                    double ax = b[0] * c + b[2] * s, bx = b[3] * c + b[5] * s, az = -b[0] * s + b[2] * c, bz = -b[3] * s + b[5] * c, ox = (cx - at[0]) * 16, oz = (cz - at[2]) * 16;
                    float x0 = clip(Math.min(ax, bx) + ox), x1 = clip(Math.max(ax, bx) + ox), z0 = clip(Math.min(az, bz) + oz), z1 = clip(Math.max(az, bz) + oz);
                    if (x1 - x0 > .01F && z1 - z0 > .01F) out.add(new float[]{x0, y0, z0, x1, y1, z1});
                    continue;
                }
                for (int z = 0; z < 16; z += 4) {
                    int run = -1;
                    for (int x = 0; x <= 16; x += 4) {
                        double wx = at[0] * 16 + x + 2 - cx * 16, wz = at[2] * 16 + z + 2 - cz * 16, lx = (wx * c - wz * s) / stretch, lz = wx * s + wz * c;
                        boolean in = x < 16 && lx > b[0] && lx < b[3] && lz > b[2] && lz < b[5];
                        if (in && run < 0) run = x;
                        if (!in && run >= 0) { out.add(new float[]{run, y0, z, x, y1, z + 4}); run = -1; }
                    }
                }
            }
            return out;
        }

        private static float clip(double v) { return (float) Math.max(0, Math.min(16, Math.round(v * 100) / 100.)); }
    }

    private static final Map<String, Kind> KINDS = new LinkedHashMap<>();
    private static final Map<Kind, Layout[]> LAYOUTS = new ConcurrentHashMap<>();
    /** Lamps: the light a man works by, and the light along the columns. */
    public static final int DAY = 0xEDF7FF, WARM = 0xFFEFD8;
    private static final float[][] NONE = {};

    private static float[][] box(float... b) {
        float[][] out = new float[b.length / 6][6];
        for (int i = 0; i < b.length; i++) out[i / 6][i % 6] = b[i];
        return out;
    }

    /** Points: every x with every y. */
    private static float[][] points(float[] xs, float[] ys, float... zs) {
        List<float[]> out = new ArrayList<>();
        for (float x : xs) for (float y : ys) for (float z : zs) out.add(new float[]{x, y, z});
        return out.toArray(new float[0][]);
    }

    /** The last box is what goes away when it opens. */
    private static float[][] away(float[][] frame, float... leaf) {
        float[][] out = Arrays.copyOf(frame, frame.length + 1);
        out[frame.length] = Arrays.copyOf(leaf, 7);
        out[frame.length][6] = 1;
        return out;
    }

    /** In the floor: a line along each of eight sides, far from the middle, and four marks nearer to it. */
    private static float[][] eight(float far, float[] along, float[] wide, float... marks) {
        List<float[]> out = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            double a = Math.PI / 4 * i, s = Math.sin(a), c = Math.cos(a);
            for (float t : along) out.add(new float[]{(float) (far * s + t * c), 16.1F, (float) (far * c - t * s)});
            if (i % 2 == 0) for (float m : marks) for (float w : wide) out.add(new float[]{(float) (m * s + w * c), 16.1F, (float) (m * c - w * s)});
        }
        return out.toArray(new float[0][]);
    }

    private static float[][] both(float[][] a, float[][] b) {
        float[][] out = Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, out, a.length, b.length);
        return out;
    }

    /** Close enough to each other that a slanted one misses no cell. */
    private static float[] steps(float from, float to) {
        float[] out = new float[(int) ((to - from) / 4) + 1];
        for (int i = 0; i < out.length; i++) out[i] = from + i * 4;
        return out;
    }

    /** The deck of a lift that stands at a landing. */
    public static final float[] PLATE = {-36, 8, -32, 36, 16, 32};

    private static final float[] ALONG = {-24, -8, 8, 24}, UPWARDS = {12, 24, 40, 56};

    private static void wall(String name, int light, float power, float[]... lamps) {
        add(new Kind(name, Family.WALL, 4, 4, 1, 45, Shut.BACK, light, power, DAY, box(-32, 0, -8, 32, 64, 6), lamps));
    }

    private static void add(Kind k) { KINDS.put(k.name, k); }

    static {
        wall("wall_a", 0, 0);
        wall("wall_b", 0, 0);
        wall("wall_g", 0, 0);
        wall("wall_c", 9, 5, points(new float[]{-.7F, .7F}, UPWARDS, 1));
        for (int i = 0; i < 4; i++) {      // the rifling: four short lines, each a quarter of a block higher than the one before
            List<float[]> at = new ArrayList<>();
            for (int k = 0; k < 4; k++) at.add(new float[]{ALONG[k], i * 16 + k * 4 + 5, 5});
            wall("wall_r" + i, 7, 7, at.toArray(new float[0][]));
        }
        wall("cells", 0, 0);
        wall("gear_wall", 9, 4, points(ALONG, new float[]{20.5F, 39.5F, 58.5F}, -4.2F));
        // ways through: their leaves are there only while they are shut
        add(new Kind("door", Family.WALL, 4, 4, 1, 45, Shut.BACK, 9, 6, WARM, away(box(-32, 0, -8, -22.5F, 64, 7.4F, 22.5F, 0, -8, 32, 64, 7.4F, -22.5F, 54, -8, 22.5F, 64, 7.4F), -22.5F, 0, -4.4F, 22.5F, 54, 4.2F),
            points(new float[]{-24.9F, 24.9F}, new float[]{12, 24, 40, 50}, 8.3F)));
        add(new Kind("gate", Family.WALL, 8, 8, 1, 45, Shut.BACK, 11, 9, WARM, away(box(-64, 0, -8, -45, 128, 8, 45, 0, -8, 64, 128, 8, -45, 112, -8, 45, 128, 8), -45, 0, -4.4F, 45, 112, 4.2F),
            both(points(new float[]{-50.3F, 50.3F}, new float[]{12, 24, 40, 56, 72, 88, 104}, 9), points(steps(-39, 39), new float[]{110.5F}, 6.1F))));
        add(new Kind("sky", Family.ROOF, 4, 1, 12, 90, Shut.TOP, 10, 9, WARM, away(box(-32, 0, -96, 32, 16, -64, -32, 0, 64, 32, 16, 96), -32, 4, -64, 32, 12, 64),
            points(ALONG, new float[]{0}, -68.5F, 68.5F)));
        // where a lift stops: in the floor, its cover a step lower; what stands on it when the lift is there is PLATE
        add(new Kind("landing", Family.ROOF, 6, 1, 6, 90, Shut.TOP, 8, 5, WARM, away(box(-48, 0, -48, -36, 16, 48, 36, 0, -48, 48, 16, 48, -36, 0, -48, 36, 16, -32, -36, 0, 32, 36, 16, 48), -36, 2, -32, 36, 8, 32),
            points(new float[]{-20, -8, 8, 20}, new float[]{16}, -40.5F, 40.5F)));
        add(new Kind("window", Family.WALL, 4, 3, 1, 45, Shut.OPEN, 0, 0, 0, box(-32, 0, -4, 32, 48, 6), NONE));
        add(new Kind("parapet", Family.WALL, 4, 1, 1, 45, Shut.OPEN, 0, 0, 0, box(-32, 0, -7, 32, 16, 5), NONE));
        add(new Kind("beam", Family.WALL, 4, 1, 1, 45, Shut.OPEN, 0, 0, 0, box(-32, 0, -8, 32, 16, 8), NONE));
        add(new Kind("beam_lit", Family.WALL, 4, 1, 1, 45, Shut.OPEN, 10, 9, WARM, box(-32, 0, -8, 32, 16, 8), points(ALONG, new float[]{0}, 3)));
        float[][] walk = box(-32, 8, -16, 32, 16, 16, -32, 16, 12, 32, 32, 16);
        add(new Kind("walk", Family.WALK, 4, 2, 2, 45, Shut.OPEN, 0, 0, 0, walk, NONE));
        add(new Kind("walk_lit", Family.WALK, 4, 2, 2, 45, Shut.OPEN, 12, 15, DAY, walk, points(new float[]{-28, -24, -20, -16, -12, -8, -4, 0, 4, 8, 12, 16, 20, 24, 28}, new float[]{6.5F}, 8.2F, 10, 11.8F)));
        add(new Kind("walk_open", Family.WALK, 4, 2, 2, 45, Shut.OPEN, 0, 0, 0, box(-32, 8, -16, 32, 16, 16, -32, 16, 12, -16, 32, 16, 16, 16, 12, 32, 32, 16), NONE));      // a lift stops before it
        add(new Kind("walk_turn", Family.WALK_TURN, 1, 2, 1, 22.5F, Shut.OPEN, 0, 0, 0, box(-19, 8, -17, 19, 16, 16, -19, 16, 12, 19, 32, 16), NONE));
        for (String n : new String[]{"corner", "col"}) {
            float[][] shaft = box(-20, 0, -20, 20, 64, 20);
            add(new Kind(n + "_base", Family.COLUMN, 3, 2, 3, 22.5F, Shut.CORE, 0, 0, 0, box(-24, 0, -24, 24, 24, 24, -20, 24, -20, 20, 32, 20), NONE));
            add(new Kind(n + "_mid", Family.COLUMN, 3, 4, 3, 22.5F, Shut.CORE, 0, 0, 0, shaft, NONE));
            add(new Kind(n + "_lit", Family.COLUMN, 3, 4, 3, 22.5F, Shut.CORE, 9, 8, WARM, shaft, points(new float[]{0}, UPWARDS, -15.2F, 15.2F)));
        }
        add(new Kind("spot", Family.SMALL, 1, 1, 1, 45, Shut.OPEN, 12, 16, DAY, box(-8, 1, -8, 8, 16, 8), points(new float[]{0}, new float[]{.6F}, 0)));
        // where a suit hangs: a foot, a spine, a lamp that reaches over it; the suit itself is no wall
        float[][] cradle = Arrays.copyOf(box(-20, 0, -20, 20, 7, 20, -16, 7, -24, 16, 48, -12, -10, 48, -24, 10, 54, 10), 4);
        cradle[3] = new float[]{-5.6F, 7, -5.6F, 5.6F, 38, 5.6F, 1};
        add(new Kind("magazine", Family.SMALL, 5, 4, 5, 45, Shut.OPEN, 11, 11, DAY, box(-38, 0, -38, 38, 7, 38, -32, 7, -32, 32, 48, 32, -13, 48, -13, 13, 58, 13, -8, 51, 13, 8, 57, 34),
            points(new float[]{-5.5F, 0, 5.5F}, new float[]{50.8F}, 16, 24, 32)));
        add(new Kind("cradle", Family.SMALL, 3, 4, 3, 45, Shut.OPEN, 11, 11, DAY, cradle, points(new float[]{-7.5F, 0, 7.5F}, new float[]{49}, -3.5F, 2, 7.5F)));
        // 0.1.11.483: the same high on a wall, for a Wingman: a spine, a step; and the place in the middle of a hall, which lies in its floor
        float[][] dock = Arrays.copyOf(box(-15, 0, -24, 15, 62, -11, -12, 0, -16, 12, 7, 9), 3);
        dock[2] = new float[]{-5.6F, 7, -5.6F, 5.6F, 38, 5.6F, 1};
        add(new Kind("dock", Family.SMALL, 3, 4, 3, 45, Shut.OPEN, 9, 6, DAY, dock, both(points(new float[]{-13, 13}, new float[]{12, 24, 40, 50}, -11.4F), points(new float[]{0}, new float[]{57.5F}, -13))));
        add(new Kind("dais", Family.SMALL, 8, 1, 8, 90, Shut.OPEN, 8, 5, DAY, box(-64, 0, -64, 64, 16, 64), eight(50.5F, steps(-20, 20), new float[]{-1, 1}, 20, 27, 34)));
    }

    /** How high a suit hangs in its bay, blocks over the floor; how far it hangs from the axis of a magazine. */
    public static final float HANGS = .45F, DRUM = 1.45F;
    /** Places on the drum of a magazine: the suits of an Armory. */
    public static final int PLACES = 6;

    /** It is held against a wall, its back to it, and not put on the ground. */
    public static boolean hangs(Kind k) { return k.name().equals("dock"); }

    /** From the middle of the foot of a module to the suit that one can get at. */
    public static float front(Kind k) { return k.name().equals("magazine") ? DRUM : 0; }

    public static Kind of(String name) {
        Kind k = KINDS.get(name);
        if (k == null) throw new IllegalArgumentException("no module " + name);
        return k;
    }

    public static Collection<Kind> all() { return Collections.unmodifiableCollection(KINDS.values()); }

    public static Layout layout(Kind k, int turn) {
        return LAYOUTS.computeIfAbsent(k, q -> { Layout[] l = new Layout[q.turns()]; for (int i = 0; i < l.length; i++) l[i] = lay(q, i); return l; })[turn & k.turns() - 1];
    }

    /** The turn of a module after the world was mirrored and turned. */
    public static int turned(Kind k, int turn, int x, int z, int quarters) {
        float a = k.yaw(turn);
        if (x < 0) a = -a;
        if (z < 0) a = 180 - a;
        return Math.floorMod(Math.round((a - 90 * quarters) / k.step), k.turns());
    }

    /** All cells it stands in; those in which there is nothing of it stay free. */
    private static Layout lay(Kind k, int turn) {
        Layout all = box(k, turn);
        List<int[]> out = new ArrayList<>();
        for (int i = 0; i < all.cells.length; i++) if (!all.solid(i).isEmpty()) out.add(all.cells[i]);
        return new Layout(k, turn, out.toArray(new int[0][]), all.cx, all.cz, all.stretch, all.wide, all.deep);
    }

    /**
     * The cells of a turn of the walk, from its middle, for its first four turns; the others are these a quarter round. It takes what the walks on both sides and the column behind it
     * leave free of its floor and its rail: else one would fall through what looks like a floor.
     */
    private static final int[][][] BEND = {{{0, 0}, {-1, 0}, {1, 0}, {-1, 1}, {0, 1}, {1, 1}}, {{0, 0}, {1, 0}, {1, 1}}, {{0, 0}, {1, 0}, {1, 1}}, {{0, 0}, {0, -1}, {1, 0}, {0, 1}, {1, 1}}};

    private static Layout box(Kind k, int turn) {
        List<int[]> out = new ArrayList<>();
        if (k.family() == Family.WALK_TURN) {
            for (int y = 0; y < k.h; y++) for (int[] c : BEND[turn % 4]) {
                int x = c[0], z = c[1];
                for (int q = turn / 4; q > 0; q--) { int n = x; x = z; z = -n; }
                out.add(new int[]{1 + x, y, 1 + z});
            }
            return new Layout(k, turn, out.toArray(new int[0][]), 1.5F, 1.5F, 1, 3, 3);
        }
        if (!k.slanted(turn)) {
            boolean side = k.step >= 45 && Math.abs(Math.sin(Math.toRadians(k.yaw(turn)))) > .9;
            int w = side ? k.d : k.w, d = side ? k.w : k.d;
            for (int y = 0; y < k.h; y++) for (int z = 0; z < d; z++) for (int x = 0; x < w; x++) out.add(new int[]{x, y, z});
            return new Layout(k, turn, out.toArray(new int[0][]), w / 2F, d / 2F, 1, w, d);
        }
        int n = cells(k);
        double a = Math.toRadians(k.yaw(turn)), ux = Math.cos(a), uz = -Math.sin(a), half = n * Math.sqrt(2) / 2;      // along it
        int lo = -k.d / 2, hi = n + k.d / 2;
        for (int y = 0; y < k.h; y++) for (int z = lo; z < hi; z++) for (int x = lo; x < hi; x++) {
            double dx = x + .5 - n / 2., dz = z + .5 - n / 2., s = dx * ux + dz * uz, t = -dx * uz + dz * ux;
            if (s >= -half + 1e-4 && s < half + 1e-4 && Math.abs(t) <= k.d / 2. + 1e-4) out.add(new int[]{x - lo, y, z - lo});
        }
        return new Layout(k, turn, out.toArray(new int[0][]), n / 2F - lo, n / 2F - lo, k.w > 1 ? (float) (n * Math.sqrt(2) / k.w) : 1, hi - lo, hi - lo);
    }

    /** How many cells it is long on a diagonal. */
    static int cells(Kind k) { return Math.max(1, Math.round(k.w / (float) Math.sqrt(2))); }
}
