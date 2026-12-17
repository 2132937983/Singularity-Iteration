package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_harvest_elc;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

public class HarvestElcMenu extends MachineMenu<mio_icif_harvest_elc> {
    private static final int STORAGE = 15;
    /** The last one: the stacks that wait for a free slot. */
    public final Value energy = value(m -> m.getEnergyStorage().getAmount()), maxEnergy = value(m -> m.getEnergyStorage().getCapacity()),
        pendingDrops = value(mio_icif_harvest_elc::getPendingDropCount);

    public HarvestElcMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public HarvestElcMenu(int id, Inventory inventory, @Nullable mio_icif_harvest_elc machine) {
        super(mio_icif_menus.HARVEST_ELC_MENU_TYPE.get(), id, inventory, machine, mio_icif_harvest_elc::getItemHandler, STORAGE + 3);
        for (int i = 0; i < STORAGE; i++) input(i, 44 + i % 5 * 18, 22 + i / 5 * 18);
        input(STORAGE, 15, 40);   // the crop analyzer
        battery(STORAGE + 1, 152, 58);
        upgrades(STORAGE + 2, 1);
        player(inventory, 110, 168);
        prefer(STORAGE, STORAGE + 1);   // the analyzer is a battery too
    }
}
