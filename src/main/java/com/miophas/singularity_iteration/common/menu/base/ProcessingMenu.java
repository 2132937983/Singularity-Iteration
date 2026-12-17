package com.miophas.singularity_iteration.common.menu.base;

import com.miophas.singularity_iteration.common.menu.MergedSlots;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import java.util.function.ToLongFunction;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.391: the menu of a processing machine: what {@code ProcessInstrumentScreen} shows of every one, and the layout of
 * that screen (docs/gui_processing_machines.md). The slots sit in the machine's drawing ({@link MergedSlots}).
 */
public abstract class ProcessingMenu<E extends AbstractProcessingMachineBlockEntity> extends MachineMenu<E> {

    public final Value progress, maxProgress, working = flag(AbstractProcessingMachineBlockEntity::isWorking),
        energy = value(m -> m.getEnergyStorage().getAmount()), maxEnergy = value(m -> m.getEnergyStorage().getCapacity());
    /** The {@code ProcessStatus} of the machine. */
    public final Value status;
    /** 0.1.11.286: operations a second at the current speed while the machine runs parallel (else 0), and those of the last tick. */
    public final Value parallelPerSecond = value(m -> m.runsParallel() ? Math.round(Math.min(64, m.operationsPerTick()) * 20) : 0),
        parallelLastTick = value(m -> m.runsParallel() ? m.getLastTickOperations() : 0);

    /** @param status the machine's {@code processStatus()} */
    protected ProcessingMenu(MenuType<?> type, int id, Inventory inventory, @Nullable E machine, int size, ToLongFunction<E> status) {
        this(type, id, inventory, machine, size, status, AbstractProcessingMachineBlockEntity::getDisplayProgress, AbstractProcessingMachineBlockEntity::getMaxProgress);
    }

    /**
     * 0.1.10.6: an overclocked machine can finish an operation in the tick it starts it, so its own progress is 0 at every
     * sync; the displayed one is full right after an operation.
     */
    protected ProcessingMenu(MenuType<?> type, int id, Inventory inventory, @Nullable E machine, int size, ToLongFunction<E> status,
                             ToLongFunction<E> progress, ToLongFunction<E> maxProgress) {
        super(type, id, inventory, machine, machine == null ? null : machine.getItemHandler(), size);
        this.progress = value(progress);
        this.maxProgress = value(maxProgress);
        this.status = value(status);
    }

    /** The stored energy in thousandths of the buffer. */
    protected final Value energyPermille() {
        return value(m -> Math.round(1000.0 * m.getEnergyStorage().getAmount() / Math.max(1, m.getEnergyStorage().getCapacity())));
    }

    /** The EU a tick the machine takes while it works. */
    protected final Value power() { return value(AbstractProcessingMachineBlockEntity::getEffectiveEnergyPerTick); }

    protected final void battery(int index) { battery(index, MergedSlots.BATTERY_X, MergedSlots.BATTERY_Y); }

    protected final void player(Inventory inventory) { player(inventory, 160, 218); }
}
