// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_geo_generator;
import com.miophas.singularity_iteration.common.client.rig.PowerRigs;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.Bay;
import com.miophas.singularity_iteration.common.client.suit.FcsDraw;
import com.miophas.singularity_iteration.common.energy.GeoPhysics;
import com.miophas.singularity_iteration.common.menu.generator.GeoGeneratorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * 0.1.11.19: the geothermal generator's recorder: a borehole log (the depth factor from Y 100 down to Y -64, the machine
 * marked at its height), the lava around it as a sum (sources, flowing, times the depth = EU/t), and the tank. Values
 * as in {@link GeoGeneratorMenu}.
 *
 * <p>0.1.11.181 (176 wide, merged): the lava bucket over the tank's filler and the empty one under it, the tank, the heat exchanger with its generator under the lava around it (a square a block), the borehole log, the output cable to the battery. The sum went (the readouts say it).
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class GeoScreen extends MimicScreen<GeoGeneratorMenu> {
    static final String K = "gui.mio_icif.geo.";
    static final int LAVA = 0xFFD9531E, FLOW = 0xFFF0913A;

    public GeoScreen(GeoGeneratorMenu menu, Inventory inv, Component title) { super(menu, inv, title); }

    @Override protected Bay.Era era() { return Bay.Era.FORGE; }
    @Override protected boolean working() { return menu.burning.on() || menu.worldHeat.get() > 0; }

    @Override
    protected void machine(Rig r, Motion m) {
        PowerRigs.geothermal(r, m, menu.maxLava.get() > 0 ? menu.lava.get() / (double) menu.maxLava.get() : 0, menu.burning.on(), working());
    }

    @Override
    protected void instruments(GuiGraphics g) {
        boolean nether = menu.nether.on();
        int sources = menu.sources.get(), flowing = menu.flowing.get();
        double factor = menu.depthFactor.get() / 1000.0;
        // the lava around it: a square a source block (dark) or flowing block (light), up to 18
        for (int i = 0; i < 18; i++) {
            int bx = 53 + i % 6 * 6, by = 18 + i / 6 * 7;
            FcsDraw.fill(g, bx, by, bx + 5, by + 6, i < sources ? LAVA : i < sources + flowing ? FLOW : 0xFF262C31);
            if (i < sources + flowing) FcsDraw.fill(g, bx, by, bx + 5, by + 1, 0xFFFFC27A);
        }
        // the borehole log: the depth factor (1 to 2 across) from Y 100 at the top down to Y -64, the machine at its height
        float bx = 98, by = 18, bw = 40, bh = 36;
        for (int yy : new int[]{64, 0, -64}) FcsDraw.fill(g, bx, (int) (by + bh * (100 - yy) / 164F), bx + bw, (int) (by + bh * (100 - yy) / 164F) + 1, 0xFFE4DECB);
        float px = 0, py = 0;
        for (int k = 0; k <= 41; k++) {
            int yy = 100 - k * 4;
            double f = nether ? GeoPhysics.NETHER : GeoPhysics.depth(yy);
            float nx = bx + bw * (float) (f - 1), ny = by + bh * (100 - yy) / 164F;
            if (k > 0) FcsDraw.line(g, px, py, nx, ny, 1.1F, LAVA);
            px = nx;
            py = ny;
        }
        int mx = (int) (bx + bw * (factor - 1)), my = (int) (by + bh * (100 - Math.clamp(menu.height.get(), -64, 100)) / 164F);
        FcsDraw.fill(g, mx - 2, my - 2, mx + 3, my + 3, 0xFF33393A);
        FcsDraw.fill(g, mx - 1, my - 1, mx + 2, my + 2, 0xFFFFC27A);
        Component depth = nether ? Component.translatable(K + "nether") : Component.translatable(K + "depth").append(f("%.2f", factor));
        centred(g, PumpCrossSection.width(depth, 1F) <= 54 ? depth : Component.literal(f("×%.2f", nether ? GeoPhysics.NETHER : factor)), 118, 58, 0xF0E9DA);
    }

    @Override
    protected void readings() {
        int sources = menu.sources.get(), flowing = menu.flowing.get();
        double world = menu.worldHeat.get() / 100.0;
        line(0, Component.translatable(K + "line_world", sources, flowing, f("%.1f", world), f("%.0f", GeoPhysics.CAP)), SiGuiTheme.INK);
        line(1, Component.translatable(K + "line_tank", f("%,d", menu.lava.get()), f("%,d", menu.maxLava.get()), f("%,d", menu.energy.get()), f("%,d", menu.maxEnergy.get())), SiGuiTheme.DIM);
        String state; int colour = SiGuiTheme.WARN;
        if (menu.maxEnergy.get() > 0 && menu.energy.get() >= menu.maxEnergy.get()) state = "state.full";
        else if (menu.burning.on() || world > 0) { state = "state.running"; colour = SiGuiTheme.GOOD; }
        else state = "state.no_lava";
        headline(Component.literal(f("%.1f EU/t", world + (menu.burning.on() ? mio_icif_geo_generator.ENERGY_GENERATION_RATE : 0))), Component.translatable(K + state), colour);   // 0.1.11.145: the output leads, the state beside it
    }

    @Override
    protected void drawStrip(GuiGraphics g, int x, int y) {
        bar(g, x, y, Component.translatable(K + "tank"), menu.maxLava.get() > 0 ? menu.lava.get() / (double) menu.maxLava.get() : 0, Component.literal(f("%,d / %,d mB", menu.lava.get(), menu.maxLava.get())));
    }

}
