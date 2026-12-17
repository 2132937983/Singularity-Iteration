package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.menu.producer.HarvestElcMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** The harvester: its store, the crop analyzer and the battery. */
@OnlyIn(Dist.CLIENT)
public class HarvesterScreen extends CalmScreen<HarvestElcMenu> {

    public HarvesterScreen(HarvestElcMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 192);
        energy(156, 43, menu.energy, menu.maxEnergy);
        wants(15, "mio_icif:normal/item_crop_analyzer");
    }

    @Override
    protected void drawParts(GuiGraphics g, int x, int y) {
        boolean full = menu.pendingDrops.get() > 0;   // drops wait for a free slot
        boolean running = menu.energy.get() > 0;
        centred(g, full ? Component.translatable("gui.mio_icif.harvest.storage_full") : state(running, menu.energy),
            x + 89, y + 88, 160, full ? SiGuiTheme.BAD : running ? SiGuiTheme.GOOD : MUTED);
    }
}
