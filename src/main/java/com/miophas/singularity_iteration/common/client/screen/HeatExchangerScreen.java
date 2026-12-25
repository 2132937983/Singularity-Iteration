package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.menu.huentity.HeatSourceFluidMenu;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** The fluid heat exchanger: hot fluid on the left, cooled fluid on the right, the heat conductors and the heat between them. */
@OnlyIn(Dist.CLIENT)
public class HeatExchangerScreen extends CalmScreen<HeatSourceFluidMenu> {

    public HeatExchangerScreen(HeatSourceFluidMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 204);
        tank(16, 41, 18, 54, menu.inputFluid);
        tank(142, 41, 18, 54, menu.outputFluid);
        bar(43, 88, 90, 7, MachineArt.GLOW, () -> share(menu.heatStored, menu.heatCapacity), () -> List.of(Component.translatable("gui.mio_icif.gauge.heat",
            Quantity.exact(menu.heatStored.get()), Quantity.exact(menu.heatCapacity.get()))));
        wants(4, 10, ProcessInstrumentScreen.itemOf("mio_icif:resource/item_heatconductor"), () -> Component.translatable("item.mio_icif.resource.item_heatconductor"));
    }

    @Override
    protected void drawParts(GuiGraphics g, int x, int y) {
        bigCentred(g, Component.literal(Quantity.exact(menu.transmitHeat.get()) + " HU/t"), x + 88, y + 18, TITLE);
        centred(g, Component.translatable("gui.mio_icif.max").append(" " + Quantity.exact(menu.maxHeatOutput.get()) + " HU/t"), x + 88, y + 37, 100, MUTED);
    }
}
