// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.PowerRigs;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.energy.RtgPhysics;
import com.miophas.singularity_iteration.common.menu.generator.RTGeneratorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * 0.1.11.20: the RTG's recorder: the hot junctions' and the cold side's thermometers with the difference between them,
 * the output of the last 12 seconds against the pellet table, and the cold side's factor. Values as in
 * {@link RTGeneratorMenu}.
 *
 * <p>0.1.11.181 (176 wide, merged): the six pellet slots in a lead container, three by two, the hot and cold junctions' thermometers, the record; the figures beside it went (they are in the readouts).
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class RtgScreen extends MimicScreen<RTGeneratorMenu> {
    static final String K = "gui.mio_icif.rtg.";

    public RtgScreen(RTGeneratorMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
    }

    static String coldKey(int kind) {
        return switch (kind) {
            case RtgPhysics.HOT_BIOME -> "cold.hot";
            case RtgPhysics.NETHER_AIR -> "cold.nether";
            case RtgPhysics.WATER_SIDE -> "cold.water";
            case RtgPhysics.ICE_SIDE -> "cold.ice";
            default -> "cold.air";
        };
    }

    @Override protected boolean working() { return menu.output.get() > 0; }

    private double cold() { return menu.cold.get() / 10.0; }
    private double hot() { return RtgPhysics.hot(cold(), menu.pellets.get()); }

    @Override
    protected void machine(Rig r, Motion m) {
        PowerRigs.isotope(r, m, menu.pellets.get(), hot(), true);
        r.gauge(91, 20, 4, 50, cold() / 700, Rig.WATER_LIGHT);
        PowerRigs.recorder(r, m, 103, 18, 64, 52);
    }

    @Override
    protected void instruments(GuiGraphics g) {
        int base = menu.base.get();
        ChartView.draw(g, 104, 19, 62, 50, menu.chart::get, Math.max(10, base * 13.0), 0xFFD9531E, new int[0],
            new ChartView.Ref(base * 10.0, SiGuiTheme.DIM, Component.literal(String.valueOf(base))));
    }

    @Override
    protected void readings() {
        int pellets = menu.pellets.get(), base = menu.base.get();
        double cold = cold(), hot = hot(), factor = menu.coldFactor.get() / 1000.0, eu = menu.output.get() / 100.0;
        line(0, Component.translatable(K + "line_table", pellets, base, Component.translatable(K + coldKey(menu.coldKind.get())), f("%.2f", factor)), SiGuiTheme.INK);
        line(1, Component.translatable(K + "line_temps", Math.round(hot), f("%.0f", cold), Math.round(hot - cold)), SiGuiTheme.DIM);
        String state; int colour = SiGuiTheme.WARN;
        if (pellets == 0) state = "state.no_pellets";
        else if (menu.maxEnergy.get() > 0 && menu.energy.get() >= menu.maxEnergy.get()) state = "state.full";
        else if (menu.lava.on()) state = "state.lava";
        else { state = "state.running"; colour = SiGuiTheme.GOOD; }
        headline(Component.literal(f("%.1f EU/t", eu)), Component.translatable(K + state), colour);   // 0.1.11.145: the output leads, the state beside it
    }

    @Override
    protected void drawStrip(GuiGraphics g, int x, int y) {
        energyBar(g, x, y, K + "stored", menu);
    }

}
