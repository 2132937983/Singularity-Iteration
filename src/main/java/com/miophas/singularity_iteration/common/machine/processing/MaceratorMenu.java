package com.miophas.singularity_iteration.common.machine.processing;

import com.miophas.singularity_iteration.common.menu.MergedSlots;
import com.miophas.singularity_iteration.common.menu.base.ProcessingMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** The macerator. */
public class MaceratorMenu extends ProcessingMenu<MaceratorBlockEntity> {
    public static final int INPUT_SLOT = 0;

    public final Value energyPerOperation = value(m -> m.processCost().energy()), workIndexTenths = value(MaceratorBlockEntity::workIndexTenths);

    public MaceratorMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public MaceratorMenu(int id, Inventory inventory, @Nullable MaceratorBlockEntity machine) {
        super(mio_icif_menus.POWDER_ELC_MENU_TYPE.get(), id, inventory, machine, 7, MaceratorBlockEntity::processStatus);
        input(INPUT_SLOT, MergedSlots.Mill.IN_X, MergedSlots.Mill.IN_Y);
        battery(1);
        output(2, MergedSlots.Mill.OUT_X, MergedSlots.Mill.OUT_Y);
        upgrades(3, 4);
        player(inventory);
    }
}
