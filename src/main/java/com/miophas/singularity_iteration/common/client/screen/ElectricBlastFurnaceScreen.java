package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.HeatRigs;
import com.miophas.singularity_iteration.common.client.rig.Bay;
import com.miophas.singularity_iteration.common.menu.producer.BlastFurnaceElcMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** The electric blast furnace. */
@OnlyIn(Dist.CLIENT)
public class ElectricBlastFurnaceScreen extends WorkshopScreen<BlastFurnaceElcMenu> {

    public ElectricBlastFurnaceScreen(BlastFurnaceElcMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, HEIGHT);
        energyHover(10, 22, 30, 30, menu.energy, menu.maxEnergy);
        work(76, 20, 32, 48, menu.progress, menu.maxProgress);
    }

    @Override protected Bay.Era era() { return Bay.Era.AUTOMATION; }
    @Override protected boolean working() { return menu.working.on(); }
    @Override protected double done() { return share(menu.progress, menu.maxProgress); }
    @Override protected void machine(Rig r, Motion m) { HeatRigs.arc(r, m, done(), share(menu.energy, menu.maxEnergy)); }
    @Override protected Component headline() { return Component.literal(percent(done())); }
}
