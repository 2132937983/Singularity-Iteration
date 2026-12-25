package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.menu.producer.BlastFurnaceElcMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** The electric blast furnace. */
@OnlyIn(Dist.CLIENT)
public class ElectricBlastFurnaceScreen extends CalmScreen<BlastFurnaceElcMenu> {

    public ElectricBlastFurnaceScreen(BlastFurnaceElcMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 166);
        energy(21, 42, menu.energy, menu.maxEnergy);
        progress(82, 36, menu.progress, menu.maxProgress);
    }

    @Override
    protected void drawParts(GuiGraphics g, int x, int y) {
        boolean running = menu.working.on();   // 0.1.11.446: a job that stands still half way tells why
        drawFitted(g, font, running ? Component.literal(percent(share(menu.progress, menu.maxProgress))) : state(false),
            x + 42, y + 63, 126, running ? SiGuiTheme.GOOD : MUTED, false);
    }
}
