// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.build;

import com.miophas.singularity_iteration.common.bastion.build.Kit.Family;
import com.miophas.singularity_iteration.common.bastion.build.Kit.Kind;
import com.miophas.singularity_iteration.common.bastion.build.Kit.Layout;
import java.util.Optional;

/**
 * 0.1.11.470 (BASTION): where a module comes to stand: its kind, its turn and the lowest corner of its box. Whoever builds does not count cells. On plain ground a module looks
 * at its builder; held against a wall it looks away from that wall; and on a module that stands already it goes on from there: on top, past its end, round a column, in front.
 */
public record Stand(Kind kind, int turn, int x, int y, int z) {
    /** The sides of a block in the order of the game. */
    private static final int DOWN = 0, UP = 1;
    private static final int[] FACING = {0, 0, 180, 0, 270, 90};      // the yaw of what looks out of a side

    public Layout layout() { return Kit.layout(kind, turn); }

    private static Stand about(Kind k, int turn, double mx, int y, double mz) {
        Layout l = Kit.layout(k, turn);
        double x = mx - l.cx(), z = mz - l.cz();
        return new Stand(k, Math.floorMod(turn, k.turns()), (int) Math.round(x), y, (int) Math.round(z));
    }

    public double mx() { return x + layout().cx(); }
    public double mz() { return z + layout().cz(); }

    /** Nothing to go on from. p: the cell it is put into; face: the side of the block that was pointed at; yaw: where the builder looks; hx, hz: the place pointed at. */
    public static Stand free(Kind k, int px, int py, int pz, int face, float yaw, double hx, double hz) {
        float a = face > UP && k.family() != Family.COLUMN && k.family() != Family.WALK_TURN ? FACING[face] : 180 - yaw;
        int turn = Math.floorMod(Math.round(a / k.step()), k.turns()), y = face == DOWN ? py - k.h() + 1 : py;
        Layout l = Kit.layout(k, turn);
        Stand best = null;
        double near = Double.MAX_VALUE, b = Math.toRadians(k.yaw(turn));
        boolean hung = Kit.hangs(k) && face > UP;
        for (int[] c : l.cells()) {
            if (c[1] != 0) break;
            if (hung && (c[0] + .5 - l.cx()) * Math.sin(b) + (c[2] + .5 - l.cz()) * Math.cos(b) > .6 - k.d() / 2.) continue;      // its back is what touches the wall
            Stand s = new Stand(k, turn, px - c[0], y, pz - c[2]);
            double dx = s.mx() - hx, dz = s.mz() - hz, d = dx * dx + dz * dz;
            if (d < near - 1e-6) { near = d; best = s; }
        }
        return best;
    }

    /**
     * To go on from a module. h: the place pointed at; cell: the height of the cell pointed at; straight: a column keeps the line of the wall instead of starting a corner.
     * Empty: these two have nothing to do with each other.
     */
    public static Optional<Stand> next(Kind k, Stand on, int face, double hx, double hz, int cell, boolean straight) {
        Kind o = on.kind;
        if (Kit.hangs(k)) return o.family() == Family.WALL && face > UP ? hung(k, on, hx, hz, cell) : Optional.empty();
        if (face <= UP) {
            if (k.d() != o.d() || k.step() != o.step() || k.w() != o.w() && (k.family() != Family.WALL || o.family() != Family.WALL)) return Optional.empty();
            int y = face == UP ? on.y + o.h() : on.y - k.h();
            if (k.w() == o.w()) return Optional.of(new Stand(k, on.turn, on.x, y, on.z));
            // of another width: one of its ends over an end of the other, on the side that was pointed at
            double b = Math.toRadians(o.yaw(on.turn)), cos = Math.cos(b), sin = Math.sin(b), more = (wide(k, on.turn) - wide(o, on.turn)) / 2 * ((hx - on.mx()) * cos - (hz - on.mz()) * sin < 0 ? -1 : 1);
            if (k.w() < o.w()) more = -more;
            return Optional.of(about(k, on.turn, on.mx() + cos * more, y, on.mz() - sin * more));
        }
        double a = Math.toRadians(o.yaw(on.turn)), ux = Math.cos(a), uz = -Math.sin(a), dx = hx - on.mx(), dz = hz - on.mz(), s = dx * ux + dz * uz, t = -dx * uz + dz * ux;
        int side = s < 0 ? -1 : 1;
        boolean line = o.family() == Family.WALL || o.family() == Family.WALK || o.family() == Family.ROOF;
        if (line) {
            boolean end = Math.abs(s) > o.w() / 2. * on.layout().stretch() - .4;
            if (k.family() == o.family()) return end ? Optional.of(along(k, on.turn, on, side, wide(k, on.turn) / 2, 0)) : Optional.empty();
            boolean corner = k.family() == Family.COLUMN && o.family() == Family.WALL || k.family() == Family.WALK_TURN && o.family() == Family.WALK;
            if (corner && end) return Optional.of(along(k, on.turn * 2 - (straight ? 0 : side), on, side, past(k, o.slanted(on.turn)), k.family() == Family.WALK_TURN ? .5 : 0));
            if (k.w() == o.w() && o.family() == Family.WALL && k.step() == o.step() && t > 0) return Optional.of(front(k, on, cell));
            return Optional.empty();
        }
        boolean goes = o.family() == Family.COLUMN && k.family() == Family.WALL || o.family() == Family.WALK_TURN && k.family() == Family.WALK;
        if (!goes) return Optional.empty();
        int turn = (on.turn & 1) != 0 ? (on.turn - side) / 2 : on.turn / 2;      // the column stands between two turns, or in a row
        Stand next = new Stand(k, Math.floorMod(turn, 8), 0, on.y, 0);
        double b = Math.toRadians(k.yaw(turn)), vx = Math.cos(b), vz = -Math.sin(b);
        boolean walk = k.family() == Family.WALK, slant = k.slanted(turn);
        double len = wide(k, turn) / 2 + past(o, slant), back = walk && !slant ? .5 : 0;
        return Optional.of(about(k, next.turn, on.mx() + vx * len * side - Math.sin(b) * back, on.y, on.mz() + vz * len * side - Math.cos(b) * back));
    }

    /** How long a straight thing is in one of its turns, blocks. */
    private static double wide(Kind k, int turn) { return k.slanted(turn) ? Kit.cells(k) * Math.sqrt(2) : k.w(); }

    /** From the end of a straight thing to the middle of what goes round its corner. */
    private static double past(Kind k, boolean slant) { return k.family() == Family.WALK_TURN ? slant ? Math.sqrt(.5) : 1.5 : slant ? 1.5 * Math.sqrt(2) : 1.5; }

    /** Past an end of a straight thing: half of it, and some more; fore: how far to the front, where the line is not slanted. */
    private static Stand along(Kind k, int turn, Stand on, int side, double more, double fore) {
        double a = Math.toRadians(on.kind.yaw(on.turn));
        double len = wide(on.kind, on.turn) / 2 + more, f = on.kind.slanted(on.turn) ? 0 : fore;
        return about(k, turn, on.mx() + Math.cos(a) * len * side + Math.sin(a) * f, on.y, on.mz() - Math.sin(a) * len * side + Math.cos(a) * f);
    }

    /**
     * Against the front of a wall, where one points: as near to that place as the cells allow, and never further from the wall than it has to be. Where two slanted walls meet, that
     * is right between them.
     */
    private static Optional<Stand> hung(Kind k, Stand on, double hx, double hz, int cell) {
        double a = Math.toRadians(on.kind.yaw(on.turn)), nx = Math.sin(a), nz = Math.cos(a), dx = hx - on.mx(), dz = hz - on.mz();
        if (dx * nx + dz * nz <= 0) return Optional.empty();
        boolean slant = on.kind.slanted(on.turn);
        double off = slant ? 1.5 * Math.sqrt(2) : (on.kind.d() + k.d()) / 2., s = dx * nz - dz * nx;
        Stand about = about(k, on.turn, on.mx() + nx * off + nz * s, cell, on.mz() + nz * off - nx * s), best = null;
        double near = Double.MAX_VALUE;
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            Stand t = new Stand(k, about.turn, about.x + x, cell, about.z + z);
            double tx = t.mx() - on.mx(), tz = t.mz() - on.mz(), d = Math.abs(tx * nz - tz * nx - s);
            if (Math.abs(tx * nx + tz * nz - off) < .01 && d < near) { near = d; best = t; }
        }
        return Optional.ofNullable(best);
    }

    /** In front of a wall, in line with it: a walk, a beam. */
    private static Stand front(Kind k, Stand on, int cell) {
        double a = Math.toRadians(on.kind.yaw(on.turn)), len = on.kind.slanted(on.turn) ? Math.sqrt(2) * Math.max(1, Math.round((on.kind.d() + k.d()) / 2. / Math.sqrt(2))) : (on.kind.d() + k.d()) / 2.;
        return about(k, on.turn, on.mx() + Math.sin(a) * len, cell, on.mz() + Math.cos(a) * len);
    }
}
