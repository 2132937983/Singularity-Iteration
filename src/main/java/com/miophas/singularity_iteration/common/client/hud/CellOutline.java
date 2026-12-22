// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.hud;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.List;

/**
 * The outline of blocks that lie together (0.1.11.444): a vein is one body, not a heap of cubes. An edge between two blocks of one
 * kind is left out where the surface runs straight on, and edges in one line become one.
 */
public final class CellOutline {
    private CellOutline() {}

    /** From (x, y, z) {@code length} blocks along the axis (0 x, 1 y, 2 z); {@code kind} as given. */
    public record Edge(int x, int y, int z, int axis, int length, int kind) { }

    private static final int BITS = 21, MASK = (1 << BITS) - 1;

    /** Coordinates relative to the first cell; that is enough for any scanner. */
    private static long key(int x, int y, int z) { return (long) (x & MASK) << 2 * BITS | (long) (y & MASK) << BITS | z & MASK; }

    /** @param cells x, y, z, kind of each block; kinds are not negative */
    public static List<Edge> of(int[] cells) {
        int n = cells.length / 4;
        List<Edge> out = new ArrayList<>();
        if (n == 0) return out;
        int ox = cells[0], oy = cells[1], oz = cells[2];
        Long2IntOpenHashMap at = new Long2IntOpenHashMap(n);
        at.defaultReturnValue(-1);
        for (int i = 0; i < n; i++) at.put(key(cells[i * 4] - ox, cells[i * 4 + 1] - oy, cells[i * 4 + 2] - oz), cells[i * 4 + 3]);
        LongOpenHashSet[] seen = {new LongOpenHashSet(), new LongOpenHashSet(), new LongOpenHashSet()};
        for (int i = 0; i < n; i++) {
            int x = cells[i * 4] - ox, y = cells[i * 4 + 1] - oy, z = cells[i * 4 + 2] - oz, kind = cells[i * 4 + 3];
            for (int axis = 0; axis < 3; axis++) for (int c = 0; c < 4; c++) {
                int u = c & 1, v = c >> 1;
                int ex = x + (axis == 0 ? 0 : u), ey = y + (axis == 1 ? 0 : axis == 0 ? u : v), ez = z + (axis == 2 ? 0 : v);
                if (!edge(at, ex, ey, ez, axis, kind)) continue;
                // back to where this line begins, then along it to its end
                int from = 0, to = 1;
                while (edge(at, ex, ey, ez, axis, kind, from - 1)) from--;
                int sx = ex + (axis == 0 ? from : 0), sy = ey + (axis == 1 ? from : 0), sz = ez + (axis == 2 ? from : 0);
                // two kinds may share an edge: each draws its own
                if (!seen[axis].add(key(sx, sy, sz) ^ (long) (kind + 1) * 0x9E3779B97F4A7C15L)) continue;
                while (edge(at, ex, ey, ez, axis, kind, to)) to++;
                out.add(new Edge(sx + ox, sy + oy, sz + oz, axis, to - from, kind));
            }
        }
        return out;
    }

    private static boolean edge(Long2IntOpenHashMap at, int x, int y, int z, int axis, int kind, int along) {
        return edge(at, x + (axis == 0 ? along : 0), y + (axis == 1 ? along : 0), z + (axis == 2 ? along : 0), axis, kind);
    }

    /** Whether the surface of {@code kind} bends at the edge that begins at a corner. */
    private static boolean edge(Long2IntOpenHashMap at, int x, int y, int z, int axis, int kind) {
        int mask = 0;
        for (int c = 0; c < 4; c++) {
            int u = -(c & 1), v = -(c >> 1);
            if (at.get(key(x + (axis == 0 ? 0 : u), y + (axis == 1 ? 0 : axis == 0 ? u : v), z + (axis == 2 ? 0 : v))) == kind) mask |= 1 << c;
        }
        // one or three of the four round it: a corner; two across: two corners; two side by side: flat; none or all: nothing
        return switch (Integer.bitCount(mask)) {
            case 1, 3 -> true;
            case 2 -> mask == 0b1001 || mask == 0b0110;
            default -> false;
        };
    }
}
