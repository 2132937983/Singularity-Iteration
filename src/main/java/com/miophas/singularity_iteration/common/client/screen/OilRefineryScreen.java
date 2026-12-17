package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.menu.producer.OilRefineryElcMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** The oil refinery: crude oil on the left, what it becomes on the right. */
@OnlyIn(Dist.CLIENT)
public class OilRefineryScreen extends CalmScreen<OilRefineryElcMenu> {

    public OilRefineryScreen(OilRefineryElcMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 166);
        tank(47, 16, 18, 50, menu.inputFluid);
        tank(104, 16, 18, 50, menu.outputFluid);
        progress(73, 24, menu.progress, menu.maxProgress);
        energy(80, 47, menu.energy, menu.maxEnergy);
        wants(2, "mio_icif:cell/item_cell_empty");
    }

    @Override
    protected void drawParts(GuiGraphics g, int x, int y) {
        boolean running = menu.working.on();
        drawFitted(g, font, running ? Component.literal(percent(share(menu.progress, menu.maxProgress))) : state(false, menu.energy),
            x + 98, y + 70, 70, running ? SiGuiTheme.GOOD : MUTED, false);
    }
}
