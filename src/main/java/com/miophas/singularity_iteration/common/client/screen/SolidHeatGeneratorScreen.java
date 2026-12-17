package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.menu.huentity.SolidHeatGeneratorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** The solid fuel heat generator: the fuel under its flame, the ash, the heat it gives. */
@OnlyIn(Dist.CLIENT)
public class SolidHeatGeneratorScreen extends CalmScreen<SolidHeatGeneratorMenu> {

    public SolidHeatGeneratorScreen(SolidHeatGeneratorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 166);
        flame(81, 28, () -> menu.working.on() ? 1 - menu.getBurnProgress() / 100.0 : 0);
        wants(0, "minecraft:coal");
    }

    @Override
    protected void drawParts(GuiGraphics g, int x, int y) {
        bigCentred(g, Component.literal((menu.working.on() ? 20 : 0) + " HU/t"), x + 88, y + 66, TITLE);
    }
}
