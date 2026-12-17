package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.menu.producer.FermenterElcMenu;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.fluids.FluidStack;

/** The fermenter: heat over the vat of biomass, the biogas it gives, the fertilizer that is left. */
@OnlyIn(Dist.CLIENT)
public class FermenterScreen extends CalmScreen<FermenterElcMenu> {

    public FermenterScreen(FermenterElcMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 184);
        bar(37, 38, 50, 8, MachineArt.GLOW, () -> share(menu.heat, menu.maxHeat),
            () -> List.of(Component.translatable("gui.mio_icif.gauge.heat", String.format("%,d", menu.heat.get()), String.format("%,d", menu.maxHeat.get()))));
        tank(37, 48, 50, 32, () -> new FluidStack(mio_icif_fluids.BIOMASS.get(), menu.biomassAmount.get()), menu.biomassCapacity::get,
            mio_icif_fluids.BIOMASS.get().getFluidType().getDescription());
        tank(126, 24, 18, 54, () -> new FluidStack(mio_icif_fluids.BIOGAS.get(), menu.biogasAmount.get()), menu.biogasCapacity::get,
            mio_icif_fluids.BIOGAS.get().getFluidType().getDescription());
        progress(60, 84, menu.progress, menu.maxProgress);
        wants(1, "mio_icif:cell/item_cell_empty");
        wants(2, "mio_icif:cell/item_cell_empty");
    }

    @Override
    protected void drawMachine(GuiGraphics g, int x, int y) {
        boolean on = menu.working.on();
        MachineArt.pipe(g, x + 87, x + 126, y + 56, menu.biogasAmount.get() > 0 || on ? 0xFFB7C47A : 0, MachineArt.phase(Util.getMillis() / 50.0, on ? 1 : 0));
    }

    @Override
    protected void drawParts(GuiGraphics g, int x, int y) {
        boolean on = menu.working.on();
        Component state = Component.translatable(on ? "gui.mio_icif.process.status.running" : menu.biomassAmount.get() <= 0 ? "gui.mio_icif.process.status.no_input"
            : menu.heat.get() <= 0 ? "gui.mio_icif.blast_furnace.no_heat" : "gui.mio_icif.gauge.idle");
        centred(g, state, x + 62, y + 26, 100, on ? SiGuiTheme.GOOD : MUTED);
    }
}
