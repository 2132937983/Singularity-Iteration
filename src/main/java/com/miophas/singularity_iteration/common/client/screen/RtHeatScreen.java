// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator.mio_icif_rt_heat_generator;
import com.miophas.singularity_iteration.common.client.rig.PowerRigs;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.menu.huentity.RTHeatGeneratorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** 0.1.11.20: the RT heat generator's recorder: the heat offered over the last 12 seconds and the pellets. *
 * <p>0.1.11.181 (176 wide, merged): the six pellet slots in a lead container, three by two, the heat pipe out to the record.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class RtHeatScreen extends MimicScreen<RTHeatGeneratorMenu> {
    static final String K = "gui.mio_icif.rtg.";

    public RtHeatScreen(RTHeatGeneratorMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
    }

    @Override protected boolean working() { return menu.output.get() > 0; }
    @Override protected double load() { return Math.min(1, menu.output.get() / (double) mio_icif_rt_heat_generator.MAX_EXTRACT); }
    @Override protected Component meterText() { return Component.literal(menu.output.get() + " / " + mio_icif_rt_heat_generator.MAX_EXTRACT + " HU/t"); }

    @Override
    protected void machine(Rig r, Motion m) {
        PowerRigs.isotope(r, m, menu.pellets.get(), menu.pellets.get() * 90, false);
        r.sight(menu.pellets.get() > 0 ? 0xFFE07A2C : 0, m.time * 14, 77, 40, 86, 40);
        PowerRigs.recorder(r, m, 92, 18, 75, 54);
    }

    @Override
    protected void instruments(GuiGraphics g) {
        ChartView.draw(g, 93, 19, 73, 52, menu.chart::get, mio_icif_rt_heat_generator.MAX_EXTRACT * 1.1, 0xFFD9531E, new int[0],
            new ChartView.Ref(mio_icif_rt_heat_generator.MAX_EXTRACT, SiGuiTheme.DIM, Component.literal(String.valueOf(mio_icif_rt_heat_generator.MAX_EXTRACT))));
    }

    @Override
    protected void readings() {
        int rate = menu.output.get(), pellets = menu.pellets.get();
        line(0, Component.translatable(K + "heat_line", pellets, rate), SiGuiTheme.INK);
        line(1, Component.translatable(K + "heat_front"), SiGuiTheme.DIM);
        headline(Component.literal(Quantity.exact(rate) + " HU/t"), Component.translatable(K + (pellets > 0 ? "state.running" : "state.no_pellets")),
            pellets > 0 ? SiGuiTheme.GOOD : SiGuiTheme.WARN);   // 0.1.11.145: the output leads, the state beside it
    }

    @Override
    protected void drawStrip(GuiGraphics g, int x, int y) {
        bar(g, x, y, Component.translatable(K + "heat"), menu.maxHeat.get() > 0 ? menu.heat.get() / (double) menu.maxHeat.get() : 0, Component.literal(Quantity.exactOf(menu.heat.get(), menu.maxHeat.get(), "HU")));
    }

}
