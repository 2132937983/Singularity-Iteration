package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.menu.producer.MagnetizerMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** The magnetizer: its energy, and the four pieces of armour the player wears. */
@OnlyIn(Dist.CLIENT)
public class MagnetizerScreen extends CalmScreen<MagnetizerMenu> {

    public MagnetizerScreen(MagnetizerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 166);
        energy(12, 29, menu.energy, menu.maxEnergy);
        hover(70, 24, 76, 40, energyTip(menu.energy, menu.maxEnergy));
    }

    @Override
    protected void drawParts(GuiGraphics g, int x, int y) {
        VanillaFrame.bigText(g, Component.literal(percent(share(menu.energy, menu.maxEnergy))), x + 70, y + 25, TITLE);
        drawFitted(g, font, amount(menu.energy.get(), menu.maxEnergy.get(), "EU"), x + 70, y + 44, 76, MUTED, false);
        drawFitted(g, font, state(menu.working.on(), menu.energy), x + 70, y + 55, 76, menu.working.on() ? SiGuiTheme.GOOD : MUTED, false);
    }
}
