// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.plan;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/**
 * 0.1.11.470 (BASTION): the opening a gate has to close. The gate head hangs anywhere in the top row; from there the free cells are walked, inside the largest gate that is
 * allowed and no further. Any rectangle will do, and if it is not one, the answer says where.
 */
public final class Opening {
    public static final int WIDE = 16, HIGH = 12;

    public enum State { FINE, BLOCKED, TOO_LARGE, NOT_SQUARE }

    /** u0..u1, v0..v1: both included, v upwards. at: the cell that spoils it. */
    public record Found(State state, int u0, int v0, int u1, int v1, int atU, int atV) {
        public int wide() { return u1 - u0 + 1; }
        public int high() { return v1 - v0 + 1; }
    }

    @FunctionalInterface
    public interface Free { boolean at(int u, int v); }

    public static Found find(Free free, int u, int v) {
        if (!free.at(u, v)) return new Found(State.BLOCKED, u, v, u, v, u, v);
        int u0 = u, u1 = u, v0 = v, v1 = v;
        Set<Long> in = new HashSet<>();
        ArrayDeque<int[]> next = new ArrayDeque<>();
        next.add(new int[]{u, v});
        in.add(key(u, v));
        while (!next.isEmpty()) {
            int[] p = next.poll();
            u0 = Math.min(u0, p[0]); u1 = Math.max(u1, p[0]); v0 = Math.min(v0, p[1]); v1 = Math.max(v1, p[1]);
            if (u1 - u0 >= WIDE || v1 - v0 >= HIGH) return new Found(State.TOO_LARGE, u0, v0, u1, v1, p[0], p[1]);
            for (int k = 0; k < 4; k++) {
                int a = p[0] + (k == 0 ? 1 : k == 1 ? -1 : 0), b = p[1] + (k == 2 ? 1 : k == 3 ? -1 : 0);
                if (!in.contains(key(a, b)) && free.at(a, b)) { in.add(key(a, b)); next.add(new int[]{a, b}); }
            }
        }
        for (int b = v1; b >= v0; b--) for (int a = u0; a <= u1; a++) if (!in.contains(key(a, b))) return new Found(State.NOT_SQUARE, u0, v0, u1, v1, a, b);
        return new Found(State.FINE, u0, v0, u1, v1, u, v);
    }

    private static long key(int u, int v) { return (long) u << 32 | v & 0xFFFFFFFFL; }

    private Opening() { }
}
