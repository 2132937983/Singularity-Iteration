package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.Stuff;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.HeatRigs;
import com.miophas.singularity_iteration.common.client.rig.Bay;
import com.miophas.singularity_iteration.common.menu.producer.OilRefineryElcMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** The oil refinery: crude oil on the left, what it becomes on the right. */
@OnlyIn(Dist.CLIENT)
public class OilRefineryScreen extends WorkshopScreen<OilRefineryElcMenu> {

    public OilRefineryScreen(OilRefineryElcMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, HEIGHT);
        tankHover(48, 17, 12, 50, menu.inputFluid);
        tankHover(108, 17, 12, 50, menu.outputFluid);
        work(75, 16, 19, 44, menu.progress, menu.maxProgress);
        wants(2, "mio_icif:cell/item_cell_empty");
    }

    @Override protected Bay.Era era() { return Bay.Era.PLANT; }
    @Override protected boolean working() { return menu.working.on(); }
    @Override protected double done() { return share(menu.progress, menu.maxProgress); }

    @Override
    protected void machine(Rig r, Motion m) {
        HeatRigs.column(r, m, menu.inputFluid.share(), Stuff.fluid(menu.inputFluid.path(), 0xFF4A382B), menu.outputFluid.share(), Stuff.fluid(menu.outputFluid.path(), 0xFFC9A227));
    }

    @Override protected Component headline() { return Component.literal(percent(done())); }
}
