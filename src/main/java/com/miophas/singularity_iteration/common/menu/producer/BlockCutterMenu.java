package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_block_cutter;
import com.miophas.singularity_iteration.common.menu.MergedSlots;
import com.miophas.singularity_iteration.common.menu.base.ProcessingMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** The block cutter. */
public class BlockCutterMenu extends ProcessingMenu<mio_icif_block_cutter> {
    public static final int BLADE_SLOT = 1;

    public final Value materialHardness = value(mio_icif_block_cutter::materialHardness), power = power(), energyPermille = energyPermille();

    public BlockCutterMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public BlockCutterMenu(int id, Inventory inventory, @Nullable mio_icif_block_cutter machine) {
        super(mio_icif_menus.BLOCK_CUTTER_MENU_TYPE.get(), id, inventory, machine, 8, mio_icif_block_cutter::processStatus);
        input(0, MergedSlots.Cutter.IN_X, MergedSlots.Cutter.IN_Y);
        input(BLADE_SLOT, MergedSlots.Cutter.BLADE_X, MergedSlots.Cutter.BLADE_Y);
        output(2, MergedSlots.Cutter.OUT_X, MergedSlots.Cutter.OUT_Y);
        battery(3);
        upgrades(4, 4);
        player(inventory);
    }
}
