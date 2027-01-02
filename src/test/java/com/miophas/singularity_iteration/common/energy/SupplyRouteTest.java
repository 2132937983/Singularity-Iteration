// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.energy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.common.energy.SupplyChain.Block;
import com.miophas.singularity_iteration.common.energy.SupplyChain.Run;
import com.miophas.singularity_iteration.common.energy.SupplyChain.Type;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** 0.1.11.482: the way to the reason, on networks that are only runs and blocks. */
class SupplyRouteTest {
    private static final long MACHINE = 99;
    private final Map<Long, List<Run>> behind = new HashMap<>();

    private void transformer(long at, Run in, Run out, double sent, double limit) {
        out.blocks.add(new Block(at, at, Type.TRANSFORMER, "", true, sent <= 0, false, false, sent, limit, 0));
        in.blocks.add(new Block(at, at, Type.TRANSFORMER, "", false, sent <= 0, false, false, sent, limit, 0));
        behind.put(at, List.of(in));
    }

    private static Block source(long at, double sent) { return new Block(at, at, Type.GENERATOR, "sun", true, sent <= 0, false, false, sent, 0, 0); }

    private List<SupplyRoute.Hop> way(Run start, long target) { return SupplyRoute.find(MACHINE, List.of(start), b -> behind.getOrDefault(b.at(), List.of()), target); }

    @Test
    void theWayGoesThroughEveryTransformerToTheOneThatIsFull() {
        Run high = new Run(), middle = new Run(), low = new Run();
        high.blocks.add(source(1, 8192));
        transformer(20, high, middle, 2048, 2048);
        transformer(10, middle, low, 500, 2048);
        var way = way(low, 20);
        assertEquals(List.of(10L, 20L), way.stream().map(SupplyRoute.Hop::to).toList());
        assertEquals(List.of(MACHINE, 10L), way.stream().map(SupplyRoute.Hop::from).toList());
        assertSame(low, way.getFirst().run());
        assertSame(middle, way.getLast().run());
        // without a reason the way leads on to the source
        assertEquals(List.of(10L, 20L, 1L), way(low, SupplyChain.NOWHERE).stream().map(SupplyRoute.Hop::to).toList());
    }

    @Test
    void theStrongestSourceIsTheEnd() {
        Run run = new Run();
        run.blocks.add(source(1, 30));
        run.blocks.add(source(2, 300));
        run.blocks.add(source(3, 0));
        var way = way(run, SupplyChain.NOWHERE);
        assertEquals(1, way.size());
        assertEquals(2, way.getFirst().to());
    }

    @Test
    void anOpenBreakerBehindATransformerIsFound() {
        Run high = new Run(), low = new Run();
        high.open = 77;
        transformer(10, high, low, 0, 2048);
        var way = way(low, 77);
        assertEquals(List.of(10L, 77L), way.stream().map(SupplyRoute.Hop::to).toList());
        assertNull(way.getLast().block());
    }

    @Test
    void itNeverGoesAgainstTheCurrentAndNeverRoundInCircles() {
        Run a = new Run(), b = new Run();
        transformer(10, a, b, 1, 2);
        transformer(11, b, a, 1, 2);
        assertTrue(way(b, 5).isEmpty());
        // a source on the output side of a transformer is no source for its input side
        Run lonely = new Run(), rich = new Run();
        rich.blocks.add(source(1, 100));
        behind.clear();
        transformer(12, lonely, rich, 0, 2);
        assertTrue(way(lonely, SupplyChain.NOWHERE).isEmpty());
    }

    @Test
    void theWayOverCablesKeepsOnlyItsCorners() {
        var cables = new LongOpenHashSet();
        for (int x = 1; x <= 40; x++) cables.add(BlockPos.asLong(x, 64, 0));
        for (int z = 1; z <= 9; z++) cables.add(BlockPos.asLong(40, 64, z));
        var way = SupplyRoute.way(cables, BlockPos.asLong(0, 64, 0), BlockPos.asLong(40, 64, 10));
        assertEquals(List.of(new BlockPos(0, 64, 0), new BlockPos(40, 64, 0), new BlockPos(40, 64, 10)), way);
        assertTrue(SupplyRoute.way(cables, BlockPos.asLong(0, 64, 0), BlockPos.asLong(0, 70, 0)).isEmpty());
    }

    @Test
    void negativePlacesMakeNoFalseCorners() {
        var cables = new LongOpenHashSet();
        for (int x = -5; x <= 5; x++) for (int y = -3; y <= 3; y++) if (x == 0 || y == 0) cables.add(BlockPos.asLong(x, y, -7));
        var way = SupplyRoute.way(cables, BlockPos.asLong(-6, 0, -7), BlockPos.asLong(0, -4, -7));
        assertEquals(List.of(new BlockPos(-6, 0, -7), new BlockPos(0, 0, -7), new BlockPos(0, -4, -7)), way);
    }

    @Test
    void aHugeFieldOfCablesEndsTheSearch() {
        var cables = new LongOpenHashSet();
        for (int x = 0; x < 200; x++) for (int z = 0; z < 200; z++) cables.add(BlockPos.asLong(x, 0, z));
        assertTrue(SupplyRoute.way(cables, BlockPos.asLong(-1, 0, 0), BlockPos.asLong(200, 0, 199)).isEmpty());
    }
}
