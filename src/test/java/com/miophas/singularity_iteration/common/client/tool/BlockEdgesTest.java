// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.tool;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** 0.1.11.464: the line round the blocks that an area tool takes. */
class BlockEdgesTest {
    private static int edges(BlockPos... blocks) { return BlockEdges.of(List.of(blocks), BlockPos.ZERO).length / 6; }

    @Test
    void aFlatPlateHasOnlyItsRim() {
        List<BlockPos> plate = new ArrayList<>();
        for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) plate.add(new BlockPos(100 + x, 64 + y, -30));
        // two squares of 3 by 3 and four edges between them
        assertEquals(2 * 12 + 4, BlockEdges.of(plate, plate.get(0)).length / 6);
    }

    @Test
    void oneBlockKeepsTheLineOfTheGame() { assertEquals(0, edges(BlockPos.ZERO)); }

    @Test
    void aRowIsOneBar() { assertEquals(4 + 4 + 4 * 2, edges(BlockPos.ZERO, new BlockPos(1, 0, 0))); }

    @Test
    void aHoleHasARimOfItsOwn() {
        List<BlockPos> ring = new ArrayList<>();
        for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++) if (x != 1 || z != 1) ring.add(new BlockPos(x, 0, z));
        assertEquals(2 * 12 + 4 + 2 * 4 + 4, BlockEdges.of(ring, BlockPos.ZERO).length / 6);
    }

    @Test
    void blocksThatOnlyTouchAtAnEdgeBothShowIt() { assertEquals(12 + 12 - 1, edges(BlockPos.ZERO, new BlockPos(1, 1, 0))); }
}
