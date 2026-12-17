package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_recycler_elc;
import com.miophas.singularity_iteration.common.menu.MergedSlots;
import com.miophas.singularity_iteration.common.menu.base.ProcessingMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** The recycler. */
public class RecyclerElcMenu extends ProcessingMenu<mio_icif_recycler_elc> {
    public static final int INPUT_SLOT = 0;

    /** The share of a product an input gives, and what is carried towards the next one, in thousandths. */
    public final Value yieldPermille = value(m -> Math.round(1000 * m.yieldShare())), carryPermille = value(m -> Math.round(1000 * m.yieldCarry()));
    public final Value power = power(), energyPermille = energyPermille();

    public RecyclerElcMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public RecyclerElcMenu(int id, Inventory inventory, @Nullable mio_icif_recycler_elc machine) {
        super(mio_icif_menus.RECYCLER_ELC_MENU_TYPE.get(), id, inventory, machine, 7, mio_icif_recycler_elc::processStatus);
        input(INPUT_SLOT, MergedSlots.Shredder.IN_X, MergedSlots.Shredder.IN_Y);
        battery(1);
        output(2, MergedSlots.Shredder.OUT_X, MergedSlots.Shredder.OUT_Y);
        upgrades(3, 4);
        player(inventory);
    }
}
