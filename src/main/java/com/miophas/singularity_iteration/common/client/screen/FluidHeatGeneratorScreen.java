package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.Stuff;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.HeatRigs;
import com.miophas.singularity_iteration.common.client.rig.Bay;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.menu.huentity.FluidHeatGeneratorMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import java.util.List;

/** The liquid fuel heat generator: its tank, the heat that goes out and the most this fuel gives, the millibucket at work. */
@OnlyIn(Dist.CLIENT)
public class FluidHeatGeneratorScreen extends WorkshopScreen<FluidHeatGeneratorMenu> {

    public FluidHeatGeneratorScreen(FluidHeatGeneratorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, HEIGHT);
        tankHover(52, 20, 14, 54, menu.fuel);
        wants(FluidHeatGeneratorMenu.FUEL_BUCKET_SLOT, "mio_icif:cell/item_cell_biogas");
        wants(FluidHeatGeneratorMenu.EMPTY_BUCKET_SLOT, "mio_icif:cell/item_cell_empty");
        hover(88, 30, 70, 38, () -> List.of(Component.translatable("gui.mio_icif.gauge.fuel", percent(fuelLeft()))));
    }

    /** What is left of the millibucket that burns now. */
    private double fuelLeft() { return menu.burnTime.get() > 0 ? 1 - Math.min(100, menu.getBurnProgress()) / 100.0 : 0; }

    @Override protected Bay.Era era() { return Bay.Era.PLANT; }
    @Override protected boolean working() { return menu.burnTime.get() > 0; }
    @Override protected double share() { return share(menu.transmitHeat, menu.maxHeatOutput); }
    @Override protected void machine(Rig r, Motion m) { HeatRigs.burner(r, m, menu.fuel.share(), Stuff.fluid(menu.fuel.path(), 0xFF9AA3A1)); }
    @Override protected Component headline() { return Component.literal(Quantity.exact(menu.transmitHeat.get()) + " HU/t"); }
    @Override protected Component figures() { return amount(menu.transmitHeat.get(), menu.maxHeatOutput.get(), "HU/t"); }

    @Override
    protected Component detail() {
        return menu.fuel.empty() ? null : menu.fuel.name().copy().append(" " + Quantity.exactOf(menu.fuel.amount(), menu.fuel.capacity(), "mB"));
    }
}
