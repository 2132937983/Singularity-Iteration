package com.miophas.singularity_iteration.core.prefab.blockentity;

import com.miophas.singularity_iteration.core.api.event.MachineWorkCompleteEvent;
import com.miophas.singularity_iteration.core.api.event.MachineWorkStartEvent;
import com.miophas.singularity_iteration.core.api.upgrade.tile.CycleDecision;
import com.miophas.singularity_iteration.core.api.upgrade.tile.IWorkCycleUpgrade;
import com.miophas.singularity_iteration.core.api.upgrade.tile.WorkCycleContext;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.runtime.EventAudience;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

/**
 * The work cycle of a processing machine: one operation from its start to its output. The work cycle upgrades and
 * {@link MachineWorkStartEvent} can hold the start or change the length and the energy of the cycle; both are told of the end.
 */
final class WorkCycle {
    private static final EventAudience STARTED = new EventAudience(MachineWorkStartEvent.class);
    private static final EventAudience COMPLETED = new EventAudience(MachineWorkCompleteEvent.class);
    private final AbstractProcessingMachineBlockEntity machine;
    /** True between the start and the end (saved only when the cycle has factors; else a reload sees the progress). */
    boolean open;
    /** True while an upgrade or a listener holds the start: the machine does not sleep then. */
    boolean held;
    /** Operations that made their output so far, and the game time of the last one (not saved). */
    int finished;
    private long finishedAt = Long.MIN_VALUE / 2;
    /** Factors of the open cycle (1 = none). */
    float duration = 1, energy = 1;
    /** maxProgress before the duration factor (-1 = not recorded). */
    private int unscaled = -1;
    /** What an upgrade saw at the start, for the call at the end (-1: not taken). */
    private @Nullable ResourceLocation recipe;
    private boolean recipeKnown;
    private int baseTicks = -1;
    private long baseEnergy = -1;

    WorkCycle(AbstractProcessingMachineBlockEntity machine) { this.machine = machine; }

    /** The default schedule: one tick of a machine whose operation takes a tick or longer. */
    void tick() {
        if (machine.canWork()) {
            if (!open && machine.progress == 0 && !begin()) {   // a hold is the same as a wait for energy
                machine.stopWork();
                machine.updateProgress();
                return;
            }
            int before = finished, progress = machine.progress;
            machine.doWork();
            if (finished != before) {
                complete(finished - before);
                // the next cycle starts in this tick when the machine goes on working
                if (machine.isWorking && machine.progress == 0 && !begin()) machine.stopWork();
            } else if (open && progress > 0 && machine.progress == 0) {
                // 0.1.11.3: an operation that ended without finishWork() or countFinishedOperation() (an addon machine)
                // still ends the cycle; the upgrades are not told, since nothing says an output was made
                close();
            }
        } else {
            if (machine.shouldResetProgress()) machine.progress = 0;
            machine.stopWork();
            held = false;   // 0.1.11.3: a hold ends with the work, so the idle machine can sleep again
            if (machine.progress == 0) close();
        }
        machine.updateProgress();
    }

    void noteTime() {
        if (machine.getLevel() != null) finishedAt = machine.getLevel().getGameTime();
    }

    /** True in the tick of the last finished operation and in the one after it. */
    boolean justFinished() { return machine.getLevel() != null && machine.getLevel().getGameTime() - finishedAt <= 1; }

    int unscaledTicks() { return unscaled >= 0 ? unscaled : machine.maxProgress; }

    /** {@code ticks} with the duration factor; records {@code ticks} as the unscaled length. */
    int scaledTicks(int ticks) {
        unscaled = duration == 1 ? -1 : ticks;
        return duration == 1 ? ticks : (int) Math.clamp(Math.round((double) ticks * duration), 1L, Integer.MAX_VALUE);
    }

    long scaledEnergy(long euPerTick) {
        if (energy == 1 || euPerTick <= 0) return euPerTick;
        return Math.max(1L, Math.round((double) euPerTick * energy));   // Math.round stops at the long limit
    }

    /** Asks the upgrades and the listeners; false when one of them holds (the machine asks again in the next tick). */
    boolean begin() {
        Level level = machine.getLevel();
        if (level == null || level.isClientSide) return true;
        List<ItemStack> upgrades = upgrades();
        double time = 1, power = 1;
        ResourceLocation id = null;
        int ticks = machine.workCycleBaseTicks();
        long eu = machine.getEffectiveEnergyPerTick();
        if (!upgrades.isEmpty()) {
            id = machine.currentRecipeId();
            var context = new WorkCycleContext(level, machine.getBlockPos(), id, ticks, eu, machine);
            for (ItemStack stack : upgrades) {
                CycleDecision decision = ((IWorkCycleUpgrade) stack.getItem()).onCycleStart(stack, context);
                if (decision == null) continue;
                if (decision.isHold()) {
                    held = true;
                    return false;
                }
                time *= decision.durationFactor();
                power *= decision.energyFactor();
            }
        }
        if (STARTED.any() && NeoForge.EVENT_BUS.post(new MachineWorkStartEvent(level, machine.getBlockPos(), machine)).isCanceled()) {
            held = true;
            return false;
        }
        held = false;
        open = true;
        recipe = id;
        recipeKnown = !upgrades.isEmpty();
        baseTicks = ticks;
        baseEnergy = eu;
        factors(CycleDecision.clamp((float) time), CycleDecision.clamp((float) power));
        return true;
    }

    void close() {
        open = false;
        held = false;
        forget();
        factors(1, 1);
    }

    private void forget() {
        recipe = null;
        recipeKnown = false;
        baseTicks = -1;
        baseEnergy = -1;
    }

    private void factors(float time, float power) {
        energy = power;
        if (time == duration) return;
        int ticks = unscaledTicks();
        duration = time;
        machine.maxProgress = scaledTicks(ticks);
        machine.progress = Math.min(machine.progress, machine.maxProgress);
    }

    /** {@code operations} operations made their output: tells the upgrades and the listeners of each, then closes. */
    void complete(int operations) {
        Level level = machine.getLevel();
        if (level != null && !level.isClientSide && operations > 0) {
            List<ItemStack> upgrades = upgrades();
            WorkCycleContext context = upgrades.isEmpty() ? null : new WorkCycleContext(level, machine.getBlockPos(),
                recipeKnown ? recipe : machine.currentRecipeId(), baseTicks >= 0 ? baseTicks : machine.workCycleBaseTicks(),
                baseEnergy >= 0 ? baseEnergy : Math.round(machine.getEffectiveEnergyPerTick() / (double) energy), machine);
            boolean heard = COMPLETED.any();   // 0.1.11.437: up to 64 events a tick, and mostly nobody listens
            for (int i = 0; i < operations && (heard || context != null); i++) {
                for (ItemStack stack : upgrades)
                    ((IWorkCycleUpgrade) stack.getItem()).onCycleComplete(stack, context, machine::addBonusOutput);
                if (heard) NeoForge.EVENT_BUS.post(new MachineWorkCompleteEvent(level, machine.getBlockPos(), machine, ItemStack.EMPTY));
            }
        }
        close();
    }

    /** The recipe the machine uses now becomes the recipe of the open cycle, when an upgrade asked for one. */
    void refreshRecipe() {
        if (!open || !recipeKnown || machine.getLevel() == null || machine.getLevel().isClientSide) return;
        ResourceLocation now = machine.currentRecipeId();
        if (now != null) recipe = now;
    }

    /** The work cycle upgrades in the upgrade slots. */
    private List<ItemStack> upgrades() {
        List<ItemStack> found = List.of();
        int start = Math.max(0, machine.getUpgradeSlotStart());
        int end = Math.min(machine.itemHandler.getSlots(), start + Math.max(0, machine.getUpgradeSlotCount()));
        for (int slot = start; slot < end; slot++) {
            ItemStack stack = machine.itemHandler.getStackInSlot(slot);
            if (!(stack.getItem() instanceof IWorkCycleUpgrade)) continue;
            if (found.isEmpty()) found = new ArrayList<>(2);
            found.add(stack);
        }
        return found;
    }

    /** Saves the factors of an open cycle, only when it has some; the unscaled length follows from the machine's values. */
    void state(StateIO s) {
        if (s.loading()) {
            CompoundTag tag = s.tag().getCompound("scex_work_cycle");
            open = !tag.isEmpty();
            duration = open ? CycleDecision.clamp(tag.getFloat("duration")) : 1;
            energy = open ? CycleDecision.clamp(tag.getFloat("energy")) : 1;
            unscaled = -1;
            forget();
        } else if (open && (duration != 1 || energy != 1)) {
            CompoundTag tag = new CompoundTag();
            tag.putFloat("duration", duration);
            tag.putFloat("energy", energy);
            s.part("scex_work_cycle", () -> tag, t -> { }, StateIO.PLACE);
        }
    }
}
