// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import java.util.ArrayList;
import java.util.List;

/**
 * 0.1.11.445: the plan of the full-size hangar (the hall): half an octagon round the pad, open to the front. Seven ribs carry a
 * ring over the pad; between them there is room for six bays, each with one suit at full size. Pure (java.* only), so that the
 * unit tests and the drawing tools can use it.
 *
 * <p>Coordinates: the pad is the origin, x east, y up, z south, and the hall opens to the north. {@code turn} counts quarter
 * turns clockwise seen from above (0 north, 1 east, 2 south, 3 west) and tells where a part looks; {@code slant} adds half a
 * quarter to it. The same list exists in {@code tools/hangar/hall.py}, which makes the models; a unit test compares the two.
 */
public final class HangarHall {
    private HangarHall() {}

    public enum Kind { PAD, DECK, FRAME, BAY }

    /** One block. {@code part}: its part of the frame or the bay; {@code number}: of the tile or the frame block (1..), or of the bay (1..6). */
    public record Cell(Kind kind, String part, int number, int x, int y, int z, int turn, boolean slant) {}

    /** The place of a bay: its column, where it looks. */
    public record Bay(int x, int z, int turn, boolean slant) {
        /** Angle of the way it looks, in degrees clockwise from north. */
        public float degrees() { return turn * 90F + (slant ? 45F : 0F); }
    }

    public static final int BAYS = 6, HEIGHT = 6, TILES = 38, FRAMES = 44;
    private static final Bay[] BAY = {
        new Bay(-4, 0, 1, false), new Bay(-3, 2, 0, true), new Bay(-1, 3, 0, false),
        new Bay(1, 3, 0, false), new Bay(3, 2, 3, true), new Bay(4, 0, 3, false)};
    private static final Bay[] RIB = {
        new Bay(-4, -1, 1, false), new Bay(-4, 1, 1, false), new Bay(-2, 3, 0, true), new Bay(0, 3, 0, false),
        new Bay(2, 3, 3, true), new Bay(4, 1, 3, false), new Bay(4, -1, 3, false)};
    private static final String[] COLUMN = {"rib_foot", "rib_shaft", "rib_head"}, BAY_PARTS = {"low", "middle", "high"};

    /** A suit stands this far over the floor of its bay, and this far in front of the middle of its cell (blocks). */
    public static final double SUIT_UP = 4 / 16.0, SUIT_FORWARD = 5 / 16.0;
    /** A piece leaves its bay level until it is this far in front of its cell, clear of the brow and the heads. */
    public static final double MOUTH = 1.1;

    private static final List<Cell> CELLS = plan();
    /** The floor, the frame and the bays, each in the order of its numbers (a bay has three cells, from the floor up). */
    public static final List<Cell> DECK = of(Kind.DECK), FRAME = of(Kind.FRAME), BAY_CELLS = of(Kind.BAY);

    /** Everything, the pad first. */
    public static List<Cell> cells() { return CELLS; }

    private static List<Cell> of(Kind kind) { return CELLS.stream().filter(c -> c.kind == kind).toList(); }

    /** The place of bay {@code i} (0..5). */
    public static Bay bay(int i) { return BAY[i]; }

    private static List<Cell> plan() {
        List<Cell> out = new ArrayList<>();
        out.add(new Cell(Kind.PAD, "pad", 0, 0, 0, 0, 0, false));
        int tile = 0, beam = 0;
        for (int z = -1; z <= 3; z++)
            for (int x = -4; x <= 4; x++)
                if (floor(x, z)) out.add(new Cell(Kind.DECK, "deck", ++tile, x, 0, z, 0, false));
        for (Bay r : RIB) {
            for (int i = 0; i < 3; i++) out.add(new Cell(Kind.FRAME, COLUMN[i], ++beam, r.x, 1 + i, r.z, r.turn, r.slant));
            boolean side = Math.abs(r.x) == 4;
            out.add(new Cell(Kind.FRAME, side ? "strut" : "strut_back", ++beam, r.x, 4, r.z, r.turn, r.slant));
            if (side) out.add(new Cell(Kind.FRAME, "strut_end", ++beam, r.x - Integer.signum(r.x), 5, r.z, r.turn, false));
        }
        for (int turn = 0; turn < 4; turn++) {
            int[] at = turned(0, 2, turn), left = turned(1, 0, turn);
            out.add(new Cell(Kind.FRAME, "ring_side", ++beam, at[0], 5, at[1], turn, false));
            out.add(new Cell(Kind.FRAME, "ring_left", ++beam, at[0] + left[0], 5, at[1] + left[1], turn, false));
            out.add(new Cell(Kind.FRAME, "ring_right", ++beam, at[0] - left[0], 5, at[1] - left[1], turn, false));
        }
        for (int i = 0; i < BAYS; i++)
            for (int y = 0; y < 3; y++) out.add(new Cell(Kind.BAY, BAY_PARTS[y], i + 1, BAY[i].x, 1 + y, BAY[i].z, BAY[i].turn, BAY[i].slant));
        return List.copyOf(out);
    }

    /** Whether the floor has a tile at (x, z): the room inside, and one under each rib and bay. */
    private static boolean floor(int x, int z) {
        if (x == 0 && z == 0) return false;
        if (z <= 1) return Math.abs(x) <= 4;
        return z == 2 ? Math.abs(x) <= 3 : Math.abs(x) <= 2;
    }

    /** (x, z) after {@code turn} quarter turns clockwise. */
    public static int[] turned(int x, int z, int turn) {
        return switch (turn & 3) {
            case 1 -> new int[]{-z, x};
            case 2 -> new int[]{-x, -z};
            case 3 -> new int[]{z, -x};
            default -> new int[]{x, z};
        };
    }

    /** The way a bay looks as a unit vector {x, z}, before the hall is turned. */
    public static double[] look(Bay bay) {
        double a = Math.toRadians(bay.degrees());
        return new double[]{Math.sin(a), -Math.cos(a)};
    }

    /** Where suit {@code i} stands: {x, y, z} from the middle of the pad's underside, before the hall is turned. */
    public static double[] stand(int i) { return before(i, SUIT_FORWARD, 1 + SUIT_UP); }

    /** The point {@code ahead} blocks in front of the middle of bay {@code i}, {@code y} over the underside of the pad. */
    public static double[] before(int i, double ahead, double y) {
        double[] d = look(BAY[i]);
        return new double[]{BAY[i].x + d[0] * ahead, y, BAY[i].z + d[1] * ahead};
    }
}
