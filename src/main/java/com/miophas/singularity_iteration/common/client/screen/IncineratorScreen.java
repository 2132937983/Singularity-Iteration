// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.PowerRigs;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.Bay;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.energy.IncineratorPhysics;
import com.miophas.singularity_iteration.common.menu.generator.DropGeneratorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * 0.1.11.19: the item generators' recorder: the chamber temperature of the last 12 seconds with the design (850 °C) and
 * ignition (300 °C) lines, a mark for every item that went in (orange burning, grey not burning); the temperature, the
 * efficiency and the output beside it; the ash pit under it.
 *
 * <p>0.1.11.181 (176 wide, merged): the furnace on the left with the ash slot as the drawer under its grate, the record beside it; the figures beside the record went (they are in the readouts).
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class IncineratorScreen extends MimicScreen<DropGeneratorMenu> {
    static final String K = "gui.mio_icif.incinerator.";

    public IncineratorScreen(DropGeneratorMenu menu, Inventory inv, Component title) { super(menu, inv, title); }

    @Override protected Bay.Era era() { return Bay.Era.FORGE; }
    @Override protected boolean working() { return menu.working.on(); }

    @Override
    protected void machine(Rig r, Motion m) { PowerRigs.incinerator(r, m, menu.chamber.get(), menu.working.on(), menu.ash.get() / (double) IncineratorPhysics.ASH_CAPACITY); }

    @Override
    protected void instruments(GuiGraphics g) {
        ChartView.draw(g, 70, 19, 96, 54, menu.chart::get, 1100, 0xFFD9531E, new int[]{0xFFF0913A, 0xFF8D8F92},
            new ChartView.Ref(IncineratorPhysics.DESIGN, SiGuiTheme.GOOD, Component.literal("850")),
            new ChartView.Ref(IncineratorPhysics.IGNITION, SiGuiTheme.BAD, Component.literal("300")));
    }

    @Override
    protected void readings() {
        int chamber = menu.chamber.get();
        line(0, Component.translatable(K + "line_chamber", chamber, Math.round(menu.efficiency.get() / 10.0) + "%"), SiGuiTheme.INK);
        line(1, Component.translatable(K + "line_burn", menu.production.get(), Math.round(menu.production.get() * 1.5F), menu.range.get()), SiGuiTheme.DIM);
        String state; int colour = SiGuiTheme.WARN;
        if (menu.ash.get() >= IncineratorPhysics.ASH_CAPACITY - 1) { state = "state.ash_full"; colour = SiGuiTheme.BAD; }
        else if (menu.maxEnergy.get() > 0 && menu.energy.get() >= menu.maxEnergy.get()) state = "state.full";
        else if (!menu.working.on()) state = "state.no_fuel";
        else if (chamber < IncineratorPhysics.IGNITION) state = "state.igniting";
        else if (chamber < IncineratorPhysics.DESIGN) state = "state.warming";
        else { state = "state.running"; colour = SiGuiTheme.GOOD; }
        headline(Component.literal(Quantity.exact(menu.output.get()) + " EU/t"), Component.translatable(K + state), colour);   // 0.1.11.145: the output leads, the state beside it
    }

    @Override
    protected void drawStrip(GuiGraphics g, int x, int y) {
        energyBar(g, x, y, K + "stored", menu);
    }

}
