package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.HeatRigs;
import com.miophas.singularity_iteration.common.client.rig.Bay;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.menu.producer.FermenterElcMenu;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** The fermenter: heat over the vat of biomass, the biogas it gives, the fertilizer that is left. */
@OnlyIn(Dist.CLIENT)
public class FermenterScreen extends WorkshopScreen<FermenterElcMenu> {

    public FermenterScreen(FermenterElcMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, HEIGHT + 20);
        hover(20, 22, 18, 18, this::heat);
        work(56, 42, 14, 26, menu.progress, menu.maxProgress);
        hover(41, 24, 44, 52, () -> List.of(mio_icif_fluids.BIOMASS.get().getFluidType().getDescription(), amount(menu.biomassAmount.get(), menu.biomassCapacity.get(), "mB")));
        hover(101, 24, 43, 72, () -> List.of(mio_icif_fluids.BIOGAS.get().getFluidType().getDescription(), amount(menu.biogasAmount.get(), menu.biogasCapacity.get(), "mB")));
        wants(1, "mio_icif:cell/item_cell_empty");
        wants(2, "mio_icif:cell/item_cell_empty");
    }

    private List<Component> heat() {
        return List.of(Component.translatable("gui.mio_icif.gauge.heat", Quantity.exact(menu.heat.get()), Quantity.exact(menu.maxHeat.get())));
    }

    @Override protected Bay.Era era() { return Bay.Era.FORGE; }
    @Override protected int roomHeight() { return 87; }
    @Override protected boolean working() { return menu.working.on(); }
    @Override protected double done() { return share(menu.heat, menu.maxHeat); }

    @Override
    protected void machine(Rig r, Motion m) {
        HeatRigs.digester(r, m, share(menu.biomassAmount, menu.biomassCapacity), share(menu.biogasAmount, menu.biogasCapacity), done(), working());
    }

    @Override protected Component headline() { return Component.literal(percent(done())); }
    @Override protected Component figures() { return amount(menu.heat.get(), menu.maxHeat.get(), "HU"); }
}
