// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.menu.generator.ExperienceGeneratorMenu;
import java.util.List;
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

    @Override
    protected void drawMachine(GuiGraphics g, int x, int y, double time) {
        int production = Math.max(1, menu.production.get());
        // 0.1.11.181: the record across the drawing (the output, stock and range are in the readouts)
        ChartView.draw(g, x + 10, y + 18, 156, 56, menu.chart::get, production * 1.25, 0xFF4FA35A, new int[]{0xFF7FD15C},
            new ChartView.Ref(production, SiGuiTheme.GOOD, Component.literal(String.valueOf(production))));

        line(g, x, y, 0, Component.translatable(K + "line_rate", menu.output.get(), production), SiGuiTheme.INK);
        line(g, x, y, 1, Component.translatable(K + "line_stock", f("%,d", menu.stock.get()), f("%,d", (long) menu.stock.get() * production), menu.range.get()), SiGuiTheme.DIM);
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

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int rx = mouseX - leftPos, ry = mouseY - topPos;
        // EXPLAIN_TIP_HIDDEN (0.1.11.182): the drawing's how-it-works text, hidden for now
        // if (overMachine(rx, ry))
        //     g.renderComponentTooltip(this.font, List.of(Component.translatable(K + "tip1")), mouseX, mouseY);
    }

    /** 0.1.11.119: the window is a chart: kept as it was (not pixel art). */
    @Override
    protected boolean pixelArt() { return false; }
}
