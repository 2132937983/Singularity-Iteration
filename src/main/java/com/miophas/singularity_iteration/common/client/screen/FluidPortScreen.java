package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.menu.generator.ReactorFluidPortMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** A fluid port: the one upgrade that says which way it works. */
@OnlyIn(Dist.CLIENT)
public class FluidPortScreen extends CalmScreen<ReactorFluidPortMenu> {

    public FluidPortScreen(ReactorFluidPortMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 166);
    }
}
