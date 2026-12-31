// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.PowerRigs;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.energy.StirlingPhysics;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Stirling_Kinetic_Generator;
import com.miophas.singularity_iteration.common.menu.generator.StirlingKineticGeneratorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * 0.1.11.17: the Stirling kinetic generator's mimic: heat in, the engine cooled by its water (the water tank in, the hot
 * water tank out), the flywheel with its speed, and the KU leaving on the front. Values as in
 * {@link StirlingKineticGeneratorMenu}.
 *
 * <p>0.1.11.181 (176 wide, merged): the four container slots over and under their tanks' fillers, drawn on the panel; the thermometers went (the readouts give both temperatures).
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class StirlingKineticScreen extends MimicScreen<StirlingKineticGeneratorMenu> {
    private static final String K = StirlingScreen.K;

    public StirlingKineticScreen(StirlingKineticGeneratorMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
    }

    @Override protected boolean working() { return menu.rpm.get() > 0; }
    @Override protected double load() { return Math.min(1, menu.rpm.get() / (double) mio_icif_Stirling_Kinetic_Generator.RATED_RPM); }

    @Override
    protected void machine(Rig r, Motion m) {
        double cap = Math.max(1, menu.capacity.get());
        PowerRigs.stirlingKinetic(r, m, menu.hot.get() / 10.0, menu.cold.get() / 10.0, menu.water.get() / cap, menu.hotWater.get() / cap,
            menu.flow.get() >= 5 && menu.water.get() > 0);
    }

    @Override
    protected void instruments(GuiGraphics g) {
        plate(g, Component.literal(menu.rpm.get() + " rpm"), 87, 67, menu.overspeed.on() ? 0xFFA08C : 0xCFE3F2);
    }

    @Override
    protected void readings() {
        double hot = menu.hot.get() / 10.0, cold = menu.cold.get() / 10.0, factor = menu.factor.get() / 1000.0, flow = menu.flow.get() / 10.0;
        int cap = Math.max(1, menu.capacity.get());
        Component cooling = Component.translatable(K + "water");
        line(0, Component.translatable(K + "temps", Math.round(hot), Math.round(cold), cooling,
            Quantity.percent(StirlingPhysics.carnot(hot, cold)), Quantity.percent(factor)), SiGuiTheme.INK);
        line(1, Component.translatable(K + "kinetic_flow", Math.round(flow), f("%.2f", 3 * factor), menu.output.get(), f("%,d", menu.water.get())), SiGuiTheme.DIM);
        String state; int colour = SiGuiTheme.WARN;
        if (menu.overspeed.on()) state = "state.overspeed";
        else if (menu.water.get() <= 0) state = "state.no_water";
        else if (menu.hotWater.get() >= cap) state = "state.hot_full";
        else if (flow < 0.5) state = menu.flywheel.get() > 0 ? "state.coasting" : "state.no_heat";
        else if (hot < 400) state = "state.warming";
        else { state = "state.running"; colour = SiGuiTheme.GOOD; }
        headline(Component.literal(Quantity.exact(menu.output.get()) + " KU/t"), Component.translatable(K + state), colour);   // 0.1.11.145: the output leads, the state beside it
    }

    @Override
    protected void drawStrip(GuiGraphics g, int x, int y) {
        bar(g, x, y, Component.translatable(K + "flywheel"), menu.flywheel.get() / (double) mio_icif_Stirling_Kinetic_Generator.FLYWHEEL_CAPACITY,
            Component.literal(f("%,d / %,d KU", menu.flywheel.get(), mio_icif_Stirling_Kinetic_Generator.FLYWHEEL_CAPACITY)));
    }

}
