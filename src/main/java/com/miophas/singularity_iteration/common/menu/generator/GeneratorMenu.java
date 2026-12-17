package com.miophas.singularity_iteration.common.menu.generator;

import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.core.api.energy.IEnergyStorageAccess;
import java.util.function.Function;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidUtil;
import java.util.function.Predicate;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/** A generator: the EU it has stored, and the player's inventory where the generator screens have it. */
public abstract class GeneratorMenu<E extends BlockEntity> extends MachineMenu<E> {
    public final Value energy, maxEnergy;

    /** @see MachineMenu#MachineMenu */
    protected GeneratorMenu(MenuType<?> type, int id, Inventory inventory, @Nullable E machine, @Nullable Function<E, IItemHandler> items, int size,
                            Function<E, IEnergyStorageAccess> storage) {
        super(type, id, inventory, machine, items, size);
        energy = value(m -> storage.apply(m).getAmount());
        maxEnergy = value(m -> storage.apply(m).getCapacity());
    }

    /** A generator without slots. */
    protected GeneratorMenu(MenuType<?> type, int id, Inventory inventory, @Nullable E machine, Function<E, IEnergyStorageAccess> storage) {
        this(type, id, inventory, machine, null, 0, storage);
    }

    /** Whether an item holds a fluid that {@code fluid} agrees with: a bucket, a cell, any mod's container. */
    protected static boolean holds(ItemStack stack, Predicate<Fluid> fluid) {
        return FluidUtil.getFluidContained(stack).filter(held -> fluid.test(held.getFluid())).isPresent();
    }

    /** The player's inventory; after the machine's slots. */
    protected final void player(Inventory inventory) { player(inventory, 162, 220); }
}
