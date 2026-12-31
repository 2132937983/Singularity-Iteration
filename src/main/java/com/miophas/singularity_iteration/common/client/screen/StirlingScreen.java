// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.PowerRigs;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.energy.StirlingPhysics;
import com.miophas.singularity_iteration.common.menu.generator.StirlingGeneratorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * 0.1.11.17: the mimic of the Stirling generator and the advanced Stirling generator: heat in, the engine (heater head,
 * pistons, cooler), the flywheel, the generator and the EU out, with thermometers of the heater and the cooler. Values
 * as in {@link com.miophas.singularity_iteration.common.menu.generator.StirlingGeneratorMenu}.
 *
 * <p>0.1.11.181 (176 wide, merged): drawn on the panel; the engine is a pixel part ({@link #engine}).
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class StirlingScreen extends MimicScreen<StirlingGeneratorMenu<?>> {
    static final String K = "gui.mio_icif.stirling.";

    public StirlingScreen(StirlingGeneratorMenu<?> menu, Inventory inv, Component title) { super(menu, inv, title); }

    @Override protected boolean working() { return flow() > 0.5; }
    @Override protected double load() { return Math.min(1, flow() / Math.max(1, menu.ratedHeat.get())); }
    private double flow() { return menu.flow.get() / 10.0; }

    @Override
    protected void machine(Rig r, Motion m) {
        PowerRigs.stirling(r, m, menu.hot.get() / 10.0, menu.cold.get() / 10.0, menu.water.on(), flow() > 0.5);
        r.fill(150, 20 + Math.round(29 * (1 - StirlingPhysics.DESIGN_HOT / 800)), 152, 21 + Math.round(29 * (1 - StirlingPhysics.DESIGN_HOT / 800)), 0xFF2B4E8C);
    }

    @Override
    protected void readings() {
        double hot = menu.hot.get() / 10.0, cold = menu.cold.get() / 10.0, factor = menu.factor.get() / 1000.0, flow = flow();
        boolean water = menu.water.on();
        int eu = (int) Math.round(flow * menu.ratio.get() / 1000.0);   // smoothed: the heat flow times the ratio
        lines(hot, cold, factor, water, menu.ambient.get() / 10.0);
        line(1, Component.translatable(K + "flow", Math.round(flow), menu.ratedHeat.get(), eu, f("%.2f", menu.ratio.get() / 1000.0)), SiGuiTheme.DIM);
        String state; int colour = SiGuiTheme.WARN;
        if (menu.maxEnergy.get() > 0 && menu.energy.get() >= menu.maxEnergy.get()) state = "state.full";
        else if (flow < 0.5) state = "state.no_heat";
        else if (hot < 400) state = "state.warming";
        else { state = "state.running"; colour = SiGuiTheme.GOOD; }
        headline(Component.literal(Quantity.exact(eu) + " EU/t"), Component.translatable(K + state), colour);   // 0.1.11.145: the output leads, the state beside it
    }

    /** Line 0: the heater, the cooler and the efficiency against the design point. */
    private void lines(double hot, double cold, double factor, boolean water, double ambient) {
        Component cooling = water ? Component.translatable(K + "water") : Component.translatable(K + "air", Math.round(ambient));
        line(0, Component.translatable(K + "temps", Math.round(hot), Math.round(cold), cooling,
            Quantity.percent(StirlingPhysics.carnot(hot, cold)), Quantity.percent(factor)), SiGuiTheme.INK);
    }

    @Override
    protected void drawStrip(GuiGraphics g, int x, int y) {
        energyBar(g, x, y, K + "stored", menu);
    }

}
