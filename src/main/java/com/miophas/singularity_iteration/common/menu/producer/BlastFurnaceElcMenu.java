package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_blast_furnace_elc;
import com.miophas.singularity_iteration.common.menu.base.ElectricMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** The electric blast furnace. */
public class BlastFurnaceElcMenu extends ElectricMenu<mio_icif_blast_furnace_elc> {

    public final Value progress = progress(), maxProgress = maxProgress();

    public BlastFurnaceElcMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public BlastFurnaceElcMenu(int id, Inventory inventory, @Nullable mio_icif_blast_furnace_elc machine) {
        super(mio_icif_menus.BLAST_FURNACE_ELC_MENU_TYPE.get(), id, inventory, machine, 7);
        input(0, 55, 35);
        battery(2, 17, 58);
        output(1, 115, 35);
        upgrades(3, 4);
        player(inventory, 126, 184);
    }
}
