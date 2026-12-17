package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.menu.tool.mio_icif_toolbox_menu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** A toolbox: a row of tool slots, three in the advanced one. */
@OnlyIn(Dist.CLIENT)
public class ToolboxScreen extends CalmScreen<mio_icif_toolbox_menu> {

    public ToolboxScreen(mio_icif_toolbox_menu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 166 + mio_icif_toolbox_menu.extraRowsHeight(menu.getInventorySize()));
    }
}
