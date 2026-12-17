package com.miophas.singularity_iteration.common.menu.base;

import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * The overclock state of a machine: installed overclockers, throttle (percent), active overclockers, progress per tick, ticks
 * per operation, EU per tick; then the machine without them, for what the slider would give (0.1.11.287).
 */
public record OverclockInfo(int installed, int throttle, int active, int progressPerTick, int ticksPerOperation, int energyPerTick,
                            int baseMilliTicks, int baseEnergyPerTick, int baseTier, int transformers) {
    static final int NUMBERS = 10;

    /** The numbers as they are sent; all 0 for a machine without an overclocker. */
    static int[] read(BlockEntity machine) {
        if (!(machine instanceof AbstractProcessingMachineBlockEntity m) || m.getInstalledOverclockers() <= 0) return new int[NUMBERS];
        return new int[] {m.getInstalledOverclockers(), m.getOverclockThrottle(), m.getActiveOverclockers(), m.getDisplayProgressPerTick(), m.getTicksPerOperation(),
            whole(m.getDisplayedEnergyPerTick()), whole(m.baseOperationTicks() * 1000), whole(m.baseEnergyPerTick()), m.baseCableTierIndex(), m.getTransformerUpgrades()};
    }

    @Nullable
    static OverclockInfo of(MachineMenu.Values sent) {
        return sent.get(0) <= 0 ? null : new OverclockInfo(sent.get(0), sent.get(1), sent.get(2), sent.get(3), sent.get(4), sent.get(5),
            sent.get(6), sent.get(7), sent.get(8), sent.get(9));
    }

    private static int whole(double number) { return (int) Math.min(Integer.MAX_VALUE, Math.round(number)); }
}
