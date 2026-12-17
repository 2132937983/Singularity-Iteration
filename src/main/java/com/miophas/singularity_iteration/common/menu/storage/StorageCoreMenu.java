package com.miophas.singularity_iteration.common.menu.storage;

import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.core.prefab.blockentity.MultiblockEnergyCore;
import com.miophas.singularity_iteration.core.runtime.energy.DirectItemCharging;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import org.jetbrains.annotations.Nullable;

/** The core of a large storage (GESU, TESU) in the window of the old battery box: charge, discharge, armour. */
public abstract class StorageCoreMenu<E extends MultiblockEnergyCore & Container> extends MachineMenu<E> {
    public final Wide energy = wide(E::getStoredEnergy), maxEnergy = wide(E::getEnergyCapacity);

    protected StorageCoreMenu(MenuType<?> type, int id, Inventory inventory, @Nullable E machine, int charge, int discharge) {
        super(type, id, inventory, machine, InvWrapper::new, 2);
        charge(charge, 56, 17, DirectItemCharging::canCharge);
        battery(discharge, 56, 53, DirectItemCharging::canDischarge);
        armour(inventory, 8, 84);
        player(inventory, 114, 172);
    }
}
