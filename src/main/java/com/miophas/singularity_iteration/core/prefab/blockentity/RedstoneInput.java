package com.miophas.singularity_iteration.core.prefab.blockentity;

import com.miophas.singularity_iteration.core.api.machine.INeighbourSignalTracking;
import com.miophas.singularity_iteration.core.runtime.PerfCounters;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 0.1.11.439: whether a neighbour powers a machine. On a block that reports neighbour changes ({@link INeighbourSignalTracking})
 * the answer is kept from those reports; to ask the world costs six neighbour signals, and up to 42 block reads.
 */
final class RedstoneInput {
    /** Ticks after which a kept answer is read again anyway (mods that skip neighbour updates). */
    private static final int REFRESH = 20;
    private boolean known, powered;
    private long readAt;

    boolean powered(Level level, BlockPos pos, BlockState state) {
        long now = level.getGameTime();
        if (!known || now - readAt >= REFRESH || !(state.getBlock() instanceof INeighbourSignalTracking)) {
            read(level, pos);
            PerfCounters.add(PerfCounters.Kind.REDSTONE_READS);
        }
        return powered;
    }

    /** A neighbour changed: reads the input now; true when it is another one than before. */
    boolean neighbourChanged(Level level, BlockPos pos) {
        boolean first = !known, before = powered;
        read(level, pos);
        return first || powered != before;
    }

    private void read(Level level, BlockPos pos) {
        powered = level.hasNeighborSignal(pos);
        known = true;
        readAt = level.getGameTime();
    }
}
