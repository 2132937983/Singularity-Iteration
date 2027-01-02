// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.build;

import com.miophas.singularity_iteration.common.bastion.cube.Cell;
import com.miophas.singularity_iteration.common.bastion.cube.Finder;
import com.miophas.singularity_iteration.common.bastion.cube.Opening;
import com.miophas.singularity_iteration.common.bastion.cube.Works;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 0.1.11.488 (BASTION IV): the buildings of {@link Works} as blocks by name, for a blueprint. They take the place of the four of {@link Plans}; those are still known by their names, so
 * that a builder that was told to put one up goes on with it, but nobody is offered them any more.
 */
public final class Drafts {
    private Drafts() { }

    public static final String PREFIX = "arsenal_", ARMORY = "producer/block_armory";
    /** What the buildings before these were called. */
    public static final Set<String> RETIRED = Plans.all().keySet();
    private static final String[] SIDES = {"down", "up", "north", "south", "west", "east"};
    private static final int SEES = 4;

    /** A block of one cell of a plan. */
    public record Piece(String block, Map<String, String> state) {
        private static Piece of(String block) { return new Piece("bastion/" + block, Map.of()); }
        private static Piece of(String block, String what, String is) { return new Piece("bastion/" + block, Map.of(what, is)); }
    }

    public static String name(String plan) { return PREFIX + plan; }
    public static List<String> all() { return Works.ALL; }

    /** Null: nothing stands here, or whatever is there may stay. */
    public static Piece piece(Works.Plan p, int x, int y, int z) {
        int c = p.at(x, y, z);
        String side = SIDES[Cell.face(c)];
        return switch (Cell.what(c)) {
            case Cell.SHELL -> Piece.of("hull_light");
            case Cell.FRAME -> Piece.of("hull_dark");
            case Cell.DECK -> Piece.of("deck_light");
            case Cell.GLASS -> Piece.of("pane");
            case Cell.UNIT -> Piece.of("units");
            case Cell.LAMP -> Piece.of("light", "facing", side);
            case Cell.DRIVE -> Piece.of("drive", "facing", side);
            case Cell.RACK -> Piece.of("rack", "facing", side);
            case Cell.BAY -> Piece.of("bay", "place", Cell.face(c) == Cell.UP ? "floor_" + SIDES[front(p, x, y + 1, z)] : side);
            case Cell.CORE -> new Piece(ARMORY, Map.of("facing", side));
            default -> null;
        };
    }

    /** Where a suit in a floor looks: to where there is most room for who steps up to it, through a wall that opens if there is one; if that is the same, to the middle of the building. */
    static int front(Works.Plan p, int x, int y, int z) {
        int best = Cell.SOUTH;
        float most = -1;
        List<Opening> open = openings(p);
        for (int s : new int[]{Cell.SOUTH, Cell.EAST, Cell.WEST, Cell.NORTH}) {
            int dx = Cell.step(s, 0), dz = Cell.step(s, 2), n = 0;
            while (n < SEES && free(p, open, x + dx * (n + 1), y, z + dz * (n + 1)) && Cell.what(p.at(x + dx * (n + 1), y - 1, z + dz * (n + 1))) != Cell.BAY) n++;      // nor does it look at another one's back
            float to = n + .9F * Math.max(0, dx * (p.wide() / 2F - x - .5F) + dz * (p.deep() / 2F - z - .5F)) / Math.max(p.wide(), p.deep());      // the same room: to the middle
            if (to > most + 1e-4F) { most = to; best = s; }
        }
        return best;
    }

    /** What the drives of a plan open. */
    static List<Opening> openings(Works.Plan p) {
        List<Opening> out = new ArrayList<>();
        for (int[] d : Works.find(p, Cell.DRIVE)) { Opening o = Finder.of(p, d[0], d[1], d[2]).opening(); if (o != null) out.add(o); }
        return out;
    }

    static boolean free(Works.Plan p, List<Opening> open, int x, int y, int z) {
        for (int h = y; h < y + 2; h++) {
            int at = h;
            if (z >= p.deep() && x >= 0 && x < p.wide()) continue;      // in front of the building
            if (x < 0 || z < 0 || x >= p.wide() || p.at(x, h, z) != Cell.AIR && open.stream().noneMatch(o -> o.holds(x, at, z))) return false;
        }
        return true;
    }
}
