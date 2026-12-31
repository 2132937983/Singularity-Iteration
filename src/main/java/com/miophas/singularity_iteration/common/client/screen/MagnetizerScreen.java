package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.HeatRigs;
import com.miophas.singularity_iteration.common.client.rig.Bay;
import com.miophas.singularity_iteration.common.menu.producer.MagnetizerMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** The magnetizer: its energy, and the four pieces of armour the player wears. */
@OnlyIn(Dist.CLIENT)
public class MagnetizerScreen extends WorkshopScreen<MagnetizerMenu> {

    public MagnetizerScreen(MagnetizerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, HEIGHT);
        energyHover(30, 20, 11, 54, menu.energy, menu.maxEnergy);
        energyHover(68, 24, 74, 52, menu.energy, menu.maxEnergy);
    }

    @Override protected Bay.Era era() { return Bay.Era.ELECTRIC; }
    @Override protected boolean working() { return menu.working.on(); }
    @Override protected double share() { return share(menu.energy, menu.maxEnergy); }
    @Override protected void machine(Rig r, Motion m) { HeatRigs.yoke(r, m, share()); }
    @Override protected Component headline() { return Component.literal(percent(share())); }
    @Override protected Component figures() { return amount(menu.energy.get(), menu.maxEnergy.get(), "EU"); }
}
