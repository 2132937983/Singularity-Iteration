package com.miophas.singularity_iteration.common.client.screen;

import java.util.List;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator.mio_icif_solid_heat_generator;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.HeatRigs;
import com.miophas.singularity_iteration.common.client.rig.Bay;
import com.miophas.singularity_iteration.common.menu.huentity.SolidHeatGeneratorMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** The solid fuel heat generator: the fuel under its flame, the ash, the heat it gives. */
@OnlyIn(Dist.CLIENT)
public class SolidHeatGeneratorScreen extends WorkshopScreen<SolidHeatGeneratorMenu> {

    public SolidHeatGeneratorScreen(SolidHeatGeneratorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, HEIGHT);
        hover(66, 26, 44, 17, () -> List.of(Component.translatable("gui.mio_icif.gauge.fuel", percent(share()))));
        wants(0, "minecraft:coal");
    }

    @Override protected Bay.Era era() { return Bay.Era.FORGE; }
    @Override protected boolean working() { return menu.working.on(); }
    /** What is left of the piece that burns now. */
    @Override protected double share() { return working() ? 1 - menu.getBurnProgress() / 100.0 : 0; }
    @Override protected void machine(Rig r, Motion m) { HeatRigs.stove(r, m, share()); }
    @Override protected Component headline() { return Component.literal((working() ? mio_icif_solid_heat_generator.HEAT_GENERATION_RATE : 0) + " HU/t"); }

    @Override
    protected Component figures() {
        return working() ? Component.translatable("gui.mio_icif.run.fuel", Quantity.duration(menu.burnTime.get() / 20.0)) : Component.empty();
    }
}
