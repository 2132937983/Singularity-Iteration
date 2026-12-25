package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.menu.huentity.FluidHeatGeneratorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import java.util.List;

/** The liquid fuel heat generator: its tank, the heat that goes out and the most this fuel gives, the millibucket at work. */
@OnlyIn(Dist.CLIENT)
public class FluidHeatGeneratorScreen extends CalmScreen<FluidHeatGeneratorMenu> {

    private static final int TEXT_X = 98;

    public FluidHeatGeneratorScreen(FluidHeatGeneratorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 166);
        tank(70, 20, 20, 52, menu.fuel);
        wants(FluidHeatGeneratorMenu.FUEL_BUCKET_SLOT, "mio_icif:cell/item_cell_biogas");
        wants(FluidHeatGeneratorMenu.EMPTY_BUCKET_SLOT, "mio_icif:cell/item_cell_empty");
        hover(TEXT_X, 56, 70, 7, () -> List.of(Component.translatable("gui.mio_icif.gauge.fuel", percent(fuelLeft()))));
    }

    /** What is left of the millibucket that burns now. */
    private double fuelLeft() { return menu.burnTime.get() > 0 ? 1 - Math.min(100, menu.getBurnProgress()) / 100.0 : 0; }

    @Override
    protected void drawParts(GuiGraphics g, int x, int y) {
        VanillaFrame.bigText(g, Component.literal(Quantity.exact(menu.transmitHeat.get()) + " HU/t"), x + TEXT_X, y + 22, TITLE);
        drawFitted(g, font, Component.translatable("gui.mio_icif.max").append(" " + Quantity.exact(menu.maxHeatOutput.get()) + " HU/t"), x + TEXT_X, y + 42, 70, MUTED, false);
        VanillaFrame.flatBar(g, x + TEXT_X, y + 56, 70, fuelLeft());
    }
}
