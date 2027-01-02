package com.miophas.singularity_iteration.common.menu.base;

import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import org.jetbrains.annotations.Nullable;

/** 0.1.11.392: the menu of a machine that runs on EU: what its buffer holds and whether it works. */
public abstract class ElectricMenu<E extends AbstractProcessingMachineBlockEntity> extends MachineMenu<E> {

    public final Value working = flag(AbstractProcessingMachineBlockEntity::isWorking);
    public final Wide energy = wide(m -> m.getEnergyStorage().getAmount()), maxEnergy = wide(m -> m.getEnergyStorage().getCapacity());

    protected ElectricMenu(MenuType<?> type, int id, Inventory inventory, @Nullable E machine, int size) {
        super(type, id, inventory, machine, AbstractProcessingMachineBlockEntity::getItemHandler, size);
    }

    /**
     * 0.1.10.6: an overclocked machine can finish an operation in the tick it starts it, so its own progress is 0 at every
     * sync; the displayed one is full right after an operation.
     */
    protected final Value progress() { return value(AbstractProcessingMachineBlockEntity::getDisplayProgress); }
    protected final Value maxProgress() { return value(AbstractProcessingMachineBlockEntity::getMaxProgress); }

    /** The stored energy in thousandths of the buffer. */
    protected final Value energyPermille() {
        return value(m -> Math.round(1000.0 * m.getEnergyStorage().getAmount() / Math.max(1, m.getEnergyStorage().getCapacity())));
    }

    /** The EU a tick the machine takes while it works. */
    protected final Value power() { return value(AbstractProcessingMachineBlockEntity::getEffectiveEnergyPerTick); }
}
