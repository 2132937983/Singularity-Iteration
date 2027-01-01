// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.tool;

import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.List;
import net.minecraft.core.BlockPos;

/** 0.1.11.464: the line round a heap of blocks. */
final class BlockEdges {
    private BlockEdges() {}

    /**
     * The edges of a heap of blocks, as x y z x y z from {@code from}. Round each edge there are four places: it is one of the heap when one or
     * three of them are filled, or two that only touch there; two side by side make a flat face.
     */
    static float[] of(List<BlockPos> blocks, BlockPos from) {
        if (blocks.size() < 2) return new float[0];
        LongOpenHashSet filled = new LongOpenHashSet(), done = new LongOpenHashSet();
        for (BlockPos p : blocks) filled.add(p.asLong());
        FloatArrayList out = new FloatArrayList();
        for (int axis = 0; axis < 3; axis++) {
            done.clear();
            for (BlockPos p : blocks) for (int a = 0; a <= 1; a++) for (int b = 0; b <= 1; b++) {
                // the edge runs along the axis from its corner; the four places round it are at 0 or -1 on the two other axes
                int x = p.getX() + (axis == 0 ? 0 : a), y = p.getY() + (axis == 0 ? a : axis == 1 ? 0 : b), z = p.getZ() + (axis == 2 ? 0 : b);
                if (!done.add(BlockPos.asLong(x, y, z))) continue;
                int there = 0;
                for (int i = 0; i < 4; i++) {
                    int u = -(i & 1), v = -(i >> 1);
                    if (filled.contains(BlockPos.asLong(x + (axis == 0 ? 0 : u), y + (axis == 0 ? u : axis == 1 ? 0 : v), z + (axis == 2 ? 0 : v)))) there |= 1 << i;
                }
                int n = Integer.bitCount(there);
                if (n == 1 || n == 3 || there == 0b1001 || there == 0b0110) {
                    float ox = x - from.getX(), oy = y - from.getY(), oz = z - from.getZ();
                    out.addElements(out.size(), new float[]{ox, oy, oz, ox + (axis == 0 ? 1 : 0), oy + (axis == 1 ? 1 : 0), oz + (axis == 2 ? 1 : 0)});
                }
            }
        }
        return out.toFloatArray();
    }
}
