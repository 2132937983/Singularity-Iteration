// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.api.lattice;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.Test;

/** 0.1.11.482: in what order a block is asked. Only the classes are used here; a real block needs the game. */
class LatticeRegistryTest {
    private abstract static class Machine extends BlockEntity { Machine(BlockEntityType<?> t, BlockPos p, BlockState s) { super(t, p, s); } }
    private abstract static class Furnace extends Machine { Furnace(BlockEntityType<?> t, BlockPos p, BlockState s) { super(t, p, s); } }
    private abstract static class Blast extends Furnace { Blast(BlockEntityType<?> t, BlockPos p, BlockState s) { super(t, p, s); } }
    private abstract static class Chest extends BlockEntity { Chest(BlockEntityType<?> t, BlockPos p, BlockState s) { super(t, p, s); } }

    @Test
    void theGeneralProbeSpeaksFirstWhateverTheOrderOfRegistration() {
        LatticeProbe<BlockEntity> blast = (b, r, p) -> { }, any = (b, r, p) -> { }, furnace = (b, r, p) -> { }, again = (b, r, p) -> { };
        LatticeRegistry.register(Blast.class, LatticeCategory.PRODUCTION, blast);
        LatticeRegistry.register(Machine.class, LatticeCategory.OTHER, any);
        assertEquals(List.of(any), probes(Furnace.class), "an entry that comes later counts as well");
        LatticeRegistry.register(Furnace.class, LatticeCategory.ENERGY, furnace);
        LatticeRegistry.register(Machine.class, LatticeCategory.OTHER, again);
        assertEquals(List.of(any, again, furnace, blast), probes(Blast.class));
        assertEquals(List.of(any, again, furnace), probes(Furnace.class));
        assertEquals(LatticeCategory.PRODUCTION, LatticeRegistry.fitting(Blast.class).getLast().category());
        assertTrue(probes(Chest.class).isEmpty(), "a block that nobody registered stays silent");
    }

    private static List<LatticeProbe<?>> probes(Class<?> type) {
        List<LatticeProbe<?>> out = new java.util.ArrayList<>();
        for (var e : LatticeRegistry.fitting(type)) out.add(e.probe());
        return out;
    }
}
