package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.HeatRigs;
import com.miophas.singularity_iteration.common.client.rig.Bay;
import com.miophas.singularity_iteration.common.menu.producer.ElectrolyzerElcMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** The electrolyzer: it stores the energy of the grid in cells (charging) and gives it back. */
@OnlyIn(Dist.CLIENT)
public class ElectrolyzerScreen extends WorkshopScreen<ElectrolyzerElcMenu> {

    public ElectrolyzerScreen(ElectrolyzerElcMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, HEIGHT);
        energyHover(12, 22, 28, 54, menu.energy, menu.maxEnergy);
        energyHover(74, 20, 34, 54, menu.energy, menu.maxEnergy);
    }

    @Override protected Bay.Era era() { return Bay.Era.ELECTRIC; }
    @Override protected boolean working() { return menu.status.get() != 0; }
    @Override protected double share() { return share(menu.energy, menu.maxEnergy); }
    @Override protected void machine(Rig r, Motion m) { HeatRigs.cell(r, m, share(), menu.status.get()); }
    @Override protected Component headline() { return Component.literal(percent(share())); }

    @Override
    protected Component status() {
        int status = menu.status.get();
        return Component.translatable("gui.mio_icif.electrolyzer.state." + (status == 1 ? "run" : status == 2 ? "supply" : "idle"));
    }

    @Override protected Component detail() { return amount(menu.energy.get(), menu.maxEnergy.get(), "EU"); }
}
