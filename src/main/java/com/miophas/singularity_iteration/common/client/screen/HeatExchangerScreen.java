package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.Stuff;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.HeatRigs;
import com.miophas.singularity_iteration.common.client.rig.Bay;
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
public class HeatExchangerScreen extends WorkshopScreen<HeatSourceFluidMenu> {

    public HeatExchangerScreen(HeatSourceFluidMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 235);
        tankHover(14, 37, 18, 56, menu.inputFluid);
        tankHover(144, 37, 18, 56, menu.outputFluid);
        hover(42, 35, 92, 7, () -> List.of(Component.translatable("gui.mio_icif.gauge.heat",
            Quantity.exact(menu.heatStored.get()), Quantity.exact(menu.heatCapacity.get()))));
        wants(4, 10, ProcessInstrumentScreen.itemOf("mio_icif:resource/item_heatconductor"), () -> Component.translatable("item.mio_icif.resource.item_heatconductor"));
    }

    @Override protected Bay.Era era() { return Bay.Era.PLANT; }
    @Override protected int roomHeight() { return 106; }
    @Override protected boolean working() { return menu.transmitHeat.get() > 0; }
    @Override protected double share() { return share(menu.transmitHeat, menu.maxHeatOutput); }

    @Override
    protected void machine(Rig r, Motion m) {
        HeatRigs.exchanger(r, m, menu.inputFluid.share(), Stuff.fluid(menu.inputFluid.path(), 0xFFC4542E), menu.outputFluid.share(), Stuff.fluid(menu.outputFluid.path(), 0xFF3E9A8A),
            share(menu.heatStored, menu.heatCapacity), share());
    }

    @Override
    protected void instruments(GuiGraphics g) {
        Component most = Component.translatable("gui.mio_icif.max").append(" " + Quantity.exact(menu.maxHeatOutput.get()) + " HU/t");
        PumpCrossSection.text(g, most, 88 - PumpCrossSection.width(most, 1F) / 2, 22, 0xD9E2E6, 1F);
    }

    @Override protected Component headline() { return Component.literal(Quantity.exact(menu.transmitHeat.get()) + " HU/t"); }
    @Override protected Component figures() { return amount(menu.transmitHeat.get(), menu.maxHeatOutput.get(), "HU/t"); }
}
