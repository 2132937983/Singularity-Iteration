// SPDX-License-Identifier: Apache-2.0
// SCEX: discrete processing for basic machines, validated against ordinary IC2 game observations.
package com.miophas.singularity_iteration.core.prefab.blockentity;

import com.miophas.singularity_iteration.core.platform.neoforge.LegacyNbt;

import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.runtime.upgrade.StandardProcessingTiming;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public abstract class AbstractStandardMachineBlockEntity extends AbstractProcessingMachineBlockEntity {
    private StandardProcessingTiming timing;
    private int previousOverclockers = -1;
    /** 0.1.11.107: the cost the timing was made for (a machine whose cost depends on its input recomputes on a change). */
    private com.miophas.singularity_iteration.core.api.machine.ProcessCost timedCost;
    private boolean paidForThisTick;
    /** 0.1.11.286: ticks of one operation with the overclock, before the cycle factor (not rounded). */
    private double operationTicks = 1;

    protected AbstractStandardMachineBlockEntity(BlockPos pos, BlockState state, BlockEntityType<?> type,
            long capacity, long maxReceive, long maxExtract, int duration, SlotLayout layout,
            long energyPerTick, CableTier tier) {
        super(pos, state, type, capacity, maxReceive, maxExtract, duration, layout, energyPerTick, tier);
    }

    /**
     * 0.1.11.107 (processing overhaul M0): the cost of one operation before upgrades. The default is the fixed time and
     * EU/t the machine was built with; a machine whose cost depends on its input (its material) overrides it, and the
     * timing follows when it changes. The power stays the machine's draw; the energy sets the time.
     */
    protected com.miophas.singularity_iteration.core.api.machine.ProcessCost processCost() {
        return com.miophas.singularity_iteration.core.api.machine.ProcessCost.fixed(baseMaxProgress, energyPerTick);
    }

    @Override
    protected void updateProcessingParameters() {
        int count = upgradeStats.getOverclockerCount();
        var cost = processCost();
        if (timing != null && previousOverclockers == count && cost.equals(timedCost)) return;
        timedCost = cost;
        timing = StandardProcessingTiming.calculate(cost.ticks(), cost.power(),
            upgradeStats.getProcessTimeMultiplier(), upgradeStats.getEnergyUsageMultiplier());
        operationTicks = Math.max(1, cost.ticks()) * upgradeStats.getProcessTimeMultiplier();
        previousOverclockers = count;
        int previousLength = maxProgress;
        maxProgress = cycleScaledTicks(timing.ticks());   // 0.1.11.2: with the duration factor of an open work cycle
        if (previousLength > 0 && previousLength != maxProgress)
            progress = (int) Math.min(maxProgress - 1L, (long) ((double) progress * maxProgress / previousLength));
    }

    @Override
    protected void tickProduction() {
        // 0.1.11.107: a cost that follows the input (its material) retimes the operation when the input changes
        if (timing != null && !processCost().equals(timedCost)) updateProcessingParameters();
        // 0.1.11.286: an operation shorter than a tick: the exact number of operations this tick (it rounded up to a batch)
        if (runsParallel()) { tickParallel(); return; }
        // Validate the input/output even during a power outage. A blocked recipe
        // clears progress, while a valid recipe waiting for power keeps progress.
        boolean available;
        paidForThisTick = true;
        try { available = canWork(); } finally { paidForThisTick = false; }
        if (!available) {
            boolean changed = progress != 0 || isWorking;
            progress = 0;
            stopWork();
            closeWorkCycle();   // 0.1.11.2
            if (changed) setChanged();
            return;
        }
        if (!hasEnoughEnergy()) {
            boolean changed = isWorking;
            stopWork();
            if (changed) setChanged();
            return;
        }
        // 0.1.11.2: work cycle upgrades and MachineWorkStartEvent; a hold is the same as the wait for energy above.
        if (progress == 0 && !isWorkCycleOpen() && !beginWorkCycle()) {
            boolean changed = isWorking;
            stopWork();
            if (changed) setChanged();
            return;
        }
        // 0.1.11.109: a machine running below full speed (a rotor spinning up) sits out some ticks; it stays working
        if (!advanceThisTick()) { isWorking = true; return; }
        if (!consumeEnergy()) { stopWork(); return; }
        isWorking = true;
        if (++progress < maxProgress) return;
        // Pay once per active world tick. Each operation still rechecks the real recipe,
        // input quantity and output space through the existing machine implementation.
        paidForThisTick = true;
        refreshCycleRecipe();   // 0.1.11.3: an input swapped mid-cycle for another valid recipe reports the new recipe
        int finished = finishedOperations();
        try {
            for (int i=0; i<timing.operations() && canWork(); i++) {
                progress = maxProgress;
                doWork();
            }
        } finally {
            paidForThisTick = false;
            progress = 0;
            isWorking = true;
            setChanged();
        }
        completeWorkCycles(finishedOperations() - finished);   // 0.1.11.2: also closes the cycle
    }

    /**
     * 0.1.11.109: whether this tick pays and advances the operation. A machine that runs at a fraction of its speed
     * (the cyclone macerator's rotor) returns true on that fraction of the ticks, so its mean power and its speed scale
     * together and the energy per operation does not change. Default: every tick.
     */
    protected boolean advanceThisTick() {
        return true;
    }

    /** 0.1.11.286: the standard machines all run several operations a tick past one tick. */
    @Override
    protected boolean parallelCapable() {
        return true;
    }

    /** 0.1.11.286: from the unrounded operation length (the timing rounds the ticks of a cycle). */
    @Override
    protected double overclockOperationsPerTick() {
        if (timing == null) return super.overclockOperationsPerTick();
        return 1.0 / Math.max(1e-300, operationTicks * getCycleDurationFactor());   // 0.1.11.294: no clamp at 10^12 (it broke the frozen energy)
    }

    /**
     * 0.1.11.112: the operation length already has the overclock in it (the timing scales the ticks), so the ticks per
     * operation are just that length; the base computation divided it by the overclock speed a second time.
     */
    @Override
    public int getTicksPerOperation() {
        recalculateUpgradeStats();
        return Math.max(1, maxProgress);
    }

    @Override
    protected int workCycleBaseTicks() {
        return timing == null ? Math.max(1, maxProgress) : timing.ticks();
    }

    @Override
    protected boolean consumeEnergy() { return paidForThisTick || super.consumeEnergy(); }

    @Override
    protected boolean hasEnoughEnergy() { return paidForThisTick || super.hasEnoughEnergy(); }

    @Override
    protected void checkInputChanged() {
        // A replacement that still has a valid recipe retains the elapsed progress.
        // Invalid input and a blocked output are handled by tickProduction above.
    }

    /** 0.1.11.294: the cost's power with no overclocker. */
    @Override
    protected long unclockedEnergyPerTick() {
        return cycleScaledEnergy(processCost().power());
    }

    @Override
    public long getEffectiveEnergyPerTick() {
        return cycleScaledEnergy(timing == null ? energyPerTick : timing.energyPerTick());   // 0.1.11.2: cycle energy factor
    }

    @Override
    protected long getProcessingCapacity() {
        if (timing == null) return baseCapacity;
        if (pastOneTick()) return parallelCapacity();   // 0.1.11.294: one tick of operations, not the 1.6^n EU/t of the overclock
        return timing.bufferWithStorage(baseCapacity, upgradeStats.getEnergyStorageCount());
    }

    @Override
    public long getEffectiveCapacity() { return getProcessingCapacity(); }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("scex_operation_ticks", maxProgress);
    }

    private void restoreTaggedProgress(CompoundTag tag) {
        if (LegacyNbt.hasInt(tag, "scex_operation_ticks")) {
            int savedDuration = Math.max(1, tag.getIntOr("scex_operation_ticks", 0));
            long scaled = (long) Math.max(0, tag.getIntOr("progress", 0)) * maxProgress / savedDuration;
            progress = (int) Math.min(maxProgress - 1L, scaled);
        }
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        // Unmarked upstream saves use the old base-duration progress scale.
        // New saves explicitly retain the duration that their progress belongs to.
        restoreTaggedProgress(tag);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putInt("scex_operation_ticks", maxProgress);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.handleUpdateTag(tag, registries);
        recalculateUpgradeStats();
        restoreTaggedProgress(tag);
        if (LegacyNbt.hasAnyNumeric(tag, "energy")) apiSetEnergy(tag.getLongOr("energy", 0L));
    }
}
