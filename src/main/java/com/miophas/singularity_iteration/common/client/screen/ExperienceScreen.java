// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.PowerRigs;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.Bay;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.menu.generator.ExperienceGeneratorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * 0.1.11.19: the experience generators' recorder: the output of the last 12 seconds with a mark where orbs were taken,
 * the experience stocked and the range.
 *
 * <p>0.1.11.181 (176 wide): the record fills the drawing; the figures beside it went (they are in the readouts).
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class ExperienceScreen extends MimicScreen<ExperienceGeneratorMenu> {
    static final String K = "gui.mio_icif.experience.";

    public ExperienceScreen(ExperienceGeneratorMenu menu, Inventory inv, Component title) { super(menu, inv, title); }

    @Override protected Bay.Era era() { return Bay.Era.AUTOMATION; }
    @Override protected boolean working() { return menu.working.on(); }
    @Override protected void machine(Rig r, Motion m) { PowerRigs.orbs(r, m, Math.min(1, menu.stock.get() / 200.0)); }

    @Override
    protected void instruments(GuiGraphics g) {
        int production = Math.max(1, menu.production.get());
        ChartView.draw(g, 66, 19, 100, 54, menu.chart::get, production * 1.25, 0xFF4FA35A, new int[]{0xFF7FD15C},
            new ChartView.Ref(production, SiGuiTheme.GOOD, Component.literal(String.valueOf(production))));
    }

    @Override
    protected void readings() {
        int production = Math.max(1, menu.production.get());
        line(0, Component.translatable(K + "line_rate", menu.output.get(), production), SiGuiTheme.INK);
        line(1, Component.translatable(K + "line_stock", f("%,d", menu.stock.get()), f("%,d", (long) menu.stock.get() * production), menu.range.get()), SiGuiTheme.DIM);
        String state; int colour = SiGuiTheme.WARN;
        if (menu.maxEnergy.get() > 0 && menu.energy.get() >= menu.maxEnergy.get()) state = "state.full";
        else if (menu.working.on()) { state = "state.running"; colour = SiGuiTheme.GOOD; }
        else state = "state.no_xp";
        headline(Component.literal(Quantity.exact(menu.output.get()) + " EU/t"), Component.translatable(K + state), colour);   // 0.1.11.145: the output leads, the state beside it
    }

    @Override
    protected void drawStrip(GuiGraphics g, int x, int y) {
        energyBar(g, x, y, K + "stored", menu);
    }

}
