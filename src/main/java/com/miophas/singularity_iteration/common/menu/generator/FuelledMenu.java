package com.miophas.singularity_iteration.common.menu.generator;

import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractGeneratorBlockEntity;
import java.util.function.Predicate;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

/** A generator that burns a fluid: the container in over the tank, the empty one out, the battery at the end of the cable. */
public abstract class FuelledMenu<E extends AbstractGeneratorBlockEntity> extends GeneratorMenu<E> {
    public static final int SLOT_X = 10, FUEL_Y = 17, EMPTY_Y = 47, BATTERY_X = 150, BATTERY_Y = 58;

    protected FuelledMenu(MenuType<?> type, int id, Inventory inventory, @Nullable E machine, Predicate<Fluid> fuel) {
        super(type, id, inventory, machine, machine == null ? null : machine.getItemHandlerCapability(null), 3, m -> m.getEnergyStorage());
        slot(0, SLOT_X, FUEL_Y, stack -> holds(stack, fuel));
        output(1, SLOT_X, EMPTY_Y);
        charged(2, BATTERY_X, BATTERY_Y);
        player(inventory);
    }
}
