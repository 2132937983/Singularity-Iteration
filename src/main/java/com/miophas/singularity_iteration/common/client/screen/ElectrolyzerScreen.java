package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.menu.producer.ElectrolyzerElcMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** The electrolyzer: it stores the energy of the grid in cells (charging) and gives it back. */
@OnlyIn(Dist.CLIENT)
public class ElectrolyzerScreen extends CalmScreen<ElectrolyzerElcMenu> {

    public ElectrolyzerScreen(ElectrolyzerElcMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 166);
        bar(75, 38, 33, 10, VanillaFrame.BOLT, () -> share(menu.energy, menu.maxEnergy), energyTip(menu.energy, menu.maxEnergy));
    }

    @Override
    protected void drawParts(GuiGraphics g, int x, int y) {
        int status = menu.status.get();
        centred(g, Component.translatable("gui.mio_icif.electrolyzer.state." + (status == 1 ? "run" : status == 2 ? "supply" : "idle")),
            x + 91, y + 58, 160, status == 0 ? MUTED : SiGuiTheme.GOOD);
        centred(g, amount(menu.energy.get(), menu.maxEnergy.get(), "EU"), x + 91, y + 22, 160, MUTED);
    }
}
