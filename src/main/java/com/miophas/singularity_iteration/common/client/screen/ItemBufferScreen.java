package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.menu.producer.ItemBufferMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** The item buffer: two rooms of 24, under each the upgrade that empties it. */
@OnlyIn(Dist.CLIENT)
public class ItemBufferScreen extends CalmScreen<ItemBufferMenu> {

    public ItemBufferScreen(ItemBufferMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 232);
    }
}
