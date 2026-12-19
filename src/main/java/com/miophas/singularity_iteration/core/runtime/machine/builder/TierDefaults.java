package com.miophas.singularity_iteration.core.runtime.machine.builder;

import com.miophas.singularity_iteration.core.api.energy.ICableTier;
import com.miophas.singularity_iteration.core.api.machine.builder.IMachineBuilderAPI.IMachineDefaults;

/** The usual values of a machine of one cable tier, LV (0) to MAX (13); an unknown tier gets those of LV. */
record TierDefaults(ICableTier tier) implements IMachineDefaults {
    private static final int[] PROCESS_TIME = {400, 300, 200, 100, 50, 25, 12, 10, 10, 10, 10, 10, 10, 10};
    private static final int[] UPGRADE_SLOTS = {4, 4, 6, 6, 8, 8, 10, 10, 12, 12, 12, 12, 12, 12};

    private int level() {
        int level = tier.getTier();
        return level < 0 || level >= PROCESS_TIME.length ? 0 : level;
    }

    /** 10,000, 50,000 and 200,000, then 1 million at EV; from LuV on four times more per tier. */
    @Override
    public long getDefaultCapacity() {
        return switch (level()) {
            case 0 -> 10_000;
            case 1 -> 50_000;
            case 2 -> 200_000;
            case 3 -> 1_000_000;
            case 4 -> 5_000_000;
            default -> 20_000_000L << 2 * (level() - 5);
        };
    }

    /** 10 and 50, then four times more per tier. */
    @Override public long getDefaultEnergyPerTick() { return level() == 0 ? 10 : 50L << 2 * (level() - 1); }
    @Override public long getDefaultMaxReceive() { return tier.getPowerRating(); }
    @Override public long getDefaultMaxExtract() { return tier.getPowerRating(); }
    @Override public int getDefaultProcessTime() { return PROCESS_TIME[level()]; }
    @Override public int getDefaultUpgradeSlots() { return UPGRADE_SLOTS[level()]; }
}
