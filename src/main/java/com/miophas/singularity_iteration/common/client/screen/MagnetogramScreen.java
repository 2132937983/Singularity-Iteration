// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.PowerRigs;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.Bay;
import com.miophas.singularity_iteration.common.client.suit.FcsDraw;
import com.miophas.singularity_iteration.common.energy.GeomagPhysics;
import com.miophas.singularity_iteration.common.menu.generator.GeomagneticGeneratorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * 0.1.11.20: the geomagnetic generator's magnetogram: the field's disturbance over the last three days, Kp every three
 * hours under it (red in a storm), the time now at the right edge; the output, Kp and the site ratio beside it. Values
 * as in {@link GeomagneticGeneratorMenu}.
 *
 * <p>0.1.11.181 (176 wide, merged): the record on the left, the pickup coil on the right with the battery under it; the figures beside the record went (they are in the readouts).
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class MagnetogramScreen extends MimicScreen<GeomagneticGeneratorMenu> {
    static final String K = "gui.mio_icif.geomag.";
    static final int PEN = 0xFF5A3FA8;

    public MagnetogramScreen(GeomagneticGeneratorMenu menu, Inventory inv, Component title) { super(menu, inv, title); }

    @Override protected Bay.Era era() { return Bay.Era.AUTOMATION; }
    @Override protected boolean working() { return menu.output.get() > 0; }
    @Override protected void machine(Rig r, Motion m) { PowerRigs.magnetograph(r, m, menu.disturbance.get() / 1000.0); }

    @Override
    protected void instruments(GuiGraphics g) {
        float cx = 10, cy = 18, cw = 124, ch = 36;
        FcsDraw.fill(g, (int) cx - 1, (int) cy - 1, (int) (cx + cw) + 1, (int) (cy + ch + 18) + 1, 0xFFB8C0C2);
        FcsDraw.fill(g, (int) cx, (int) cy, (int) (cx + cw), (int) (cy + ch + 18), 0xFFFBFCFC);
        // day boundaries: the trace ends now, three days long
        int now = menu.end.get();
        for (int d = 0; d <= 3; d++) {
            float bx = cx + cw * (1 - (now + d * (float) GeomagPhysics.DAY) / GeomagneticGeneratorMenu.SPAN);
            if (bx > cx && bx < cx + cw) FcsDraw.fill(g, (int) bx, (int) cy, (int) bx + 1, (int) (cy + ch + 18), 0xFFE2E5EC);
        }
        float px = 0, py = 0;
        for (int i = 0; i < GeomagneticGeneratorMenu.TRACE; i++) {
            double dv = menu.trace(i) / 1000.0;
            float nx = cx + cw * (i + 1) / GeomagneticGeneratorMenu.TRACE, ny = (float) (cy + ch - ch * Math.min(1, dv / GeomagPhysics.MAX));
            if (i > 0) FcsDraw.line(g, px, py, nx, ny, 1.1F, PEN);
            px = nx;
            py = ny;
        }
        for (int i = 0; i < GeomagneticGeneratorMenu.KP; i++) {
            double kp = menu.kpBar(i) / 10.0;
            float bx = cx + cw * i / GeomagneticGeneratorMenu.KP, bh = (float) (16 * Math.min(9, kp) / 9);
            int c = kp >= 5 ? SiGuiTheme.BAD : kp >= 4 ? 0xFFD9A32B : 0xFF7FB08A;
            WindRoseView.fill(g, bx + 1, cy + ch + 18 - bh, cw / GeomagneticGeneratorMenu.KP - 2, bh, c);
        }
        FcsDraw.fill(g, (int) (cx + cw) - 1, (int) cy, (int) (cx + cw), (int) (cy + ch + 18), SiGuiTheme.BAD);
    }

    @Override
    protected void readings() {
        double kp = menu.kp.get() / 10.0, dist = menu.disturbance.get() / 1000.0, site = menu.site.get() / 1000.0;
        boolean storm = kp >= 5;
        line(0, Component.translatable(K + "line_field", f("%.2f", dist), f("%.1f", kp),
            Component.translatable(K + (storm ? "storm" : "quiet"))), SiGuiTheme.INK);
        line(1, Component.translatable(K + "line_output", f("%,d", menu.output.get()), f("%.2f", site), f("%.2f", dist)), SiGuiTheme.DIM);
        String state; int colour = SiGuiTheme.WARN;
        if (!menu.complete.on()) state = "state.structure";
        else if (menu.maxEnergy.get() > 0 && menu.energy.get() >= menu.maxEnergy.get()) state = "state.full";
        else if (site * 6 < 1) state = "state.weak";
        else if (storm) { state = "state.storm"; colour = SiGuiTheme.BAD; }
        else { state = "state.quiet"; colour = SiGuiTheme.GOOD; }
        headline(Component.literal(f("%,d EU/t", menu.output.get())), Component.translatable(K + state), colour);   // 0.1.11.145: the output leads, the state beside it
    }

    @Override
    protected void drawStrip(GuiGraphics g, int x, int y) {
        energyBar(g, x, y, K + "stored", menu);
    }

}
