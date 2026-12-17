package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_item_distributor_elc;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** The item distributor: its buffer; the screen reads the directions from the block. */
public class ItemDistributorElcMenu extends MachineMenu<mio_icif_item_distributor_elc> {


    /** Where the machine is; the screen asks before the first numbers arrive. */
    public final BlockPos blockPos;

    public ItemDistributorElcMenu(int id, Inventory inventory, FriendlyByteBuf opened) { this(id, inventory, null, opened.readBlockPos()); }

    public ItemDistributorElcMenu(int id, Inventory inventory, mio_icif_item_distributor_elc machine) { this(id, inventory, machine, machine.getBlockPos()); }

    private ItemDistributorElcMenu(int id, Inventory inventory, @Nullable mio_icif_item_distributor_elc machine, BlockPos pos) {
        super(mio_icif_menus.ITEM_DISTRIBUTOR_ELC_MENU_TYPE.get(), id, inventory, machine, machine == null ? null : machine.getItemHandler(), 9);
        blockPos = pos;
        for (int i = 0; i < 9; i++) input(i, 8 + i * 18, 108);
        player(inventory, 129, 187);
    }
}
