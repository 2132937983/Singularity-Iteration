// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.client.suit.FcsDraw;

import com.miophas.singularity_iteration.common.menu.generator.SteamKineticGeneratorMenu;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * 0.1.11.16: the steam kinetic generator's mimic: the steam tank and inlet, the turbine with its wear, the shaft to the
 * kinetic output on the front, the condensate (distilled water) tank, and the exhaust to a condenser or a vent.
 *
 * <p>0.1.11.181 (176 wide, merged): the turbine slot in the turbine casing (its wear shows on the item), drawn on the panel.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class SteamKineticScreen extends MimicScreen<SteamKineticGeneratorMenu> {
    private static final String K = "gui.mio_icif.steam.";

    public SteamKineticScreen(SteamKineticGeneratorMenu menu, Inventory inv, Component title) { super(menu, inv, title); }

    @Override
    protected void drawMachine(GuiGraphics g, int x, int y, double time) {
        boolean hot = menu.hot.on(), hasSteam = !menu.steam.fluid().isEmpty();
        int inlet = hasSteam ? (hot ? MachineArt.HOT_STEAM : MachineArt.STEAM) : 0;
        double flow = menu.output.get() > 0 ? Math.min(1.5, menu.output.get() / 1000.0) : 0;
        int tx = SteamKineticGeneratorMenu.TURBINE_X - 19;
        // 0.1.11.181: the steam tank, the turbine casing with the turbine slot in it (its wear is the item's own bar), the shaft
        // to the kinetic coupling; the exhaust down to the condenser (or the vent stack) and the condensate tank
        MachineArt.level(g, x + 12, y + 19, 8, 40, menu.steam.capacity() > 0 ? menu.steam.amount() / (double) menu.steam.capacity() : 0, hasSteam ? inlet : MachineArt.STEAM);
        MachineArt.pipe(g, x + 22, x + tx, y + 32, flow > 0 ? inlet : 0, MachineArt.phase(time, flow));
        MachineArt.turbine(g, x + tx, y + 17, 54, 40, flow > 0 ? time : -1);
        MachineArt.shaft(g, x + tx + 54, x + 116, y + 37);
        MachineArt.coupling(g, x + 116, y + 28, 22, 18);
        MachineArt.level(g, x + 100, y + 52, 6, 14, menu.water.capacity() > 0 ? menu.water.amount() / (double) menu.water.capacity() : 0, MachineArt.DISTILLED);
        boolean condensed = menu.condensed.on();
        int exhaust = flow > 0 ? (condensed ? MachineArt.DISTILLED : MachineArt.STEAM) : 0;
        MachineArt.pipeDown(g, x + 74, y + 57, y + 72, exhaust, MachineArt.phase(time, flow));
        MachineArt.pipe(g, x + 72, x + 140, y + 70, exhaust, MachineArt.phase(time, flow));
        if (condensed) {
            MachineArt.steel(g, x + 140, y + 60, 24, 16);
            MachineArt.sunk(g, x + 143, y + 63, 18, 10, 0xFFDBE6EF);
        } else {
            MachineArt.steel(g, x + 146, y + 50, 6, 26);
            if (menu.venting.on()) for (int k = 0; k < 3; k++) {
                double t = (time / 10 + k / 3.0) % 1;
                FcsDraw.disc(g, x + 149 + (float) Math.sin(t * 6 + k) * 2, y + 48 - (float) (t * 10), 1.2F + (float) t * 2, 0x80FFFFFF);
            }
        }
        float life = menu.life.get() / 1000F;

        Component fluid = hasSteam ? menu.steam.fluid().getFluid().getFluidType().getDescription() : Component.translatable(K + "no_steam");

        line(g, x, y, 0, Component.translatable(K + "kinetic_inlet", fluid, f("%,d", menu.steam.amount()), f("%,d", menu.steam.capacity()), f("%.2f", menu.kuPerMb.get() / 100.0)), SiGuiTheme.INK);
        double quality = menu.quality.get() / 1000.0;
        line(g, x, y, 1, Component.translatable(K + "kinetic_expansion", condensed ? "0.1" : "1.0", Quantity.percent(quality),
            Quantity.percent(life), menu.water.amount(), menu.water.capacity()), quality < 0.88 ? SiGuiTheme.BAD : SiGuiTheme.DIM);
        String state = !menu.turbine.on() ? "state.no_turbine" : menu.waterlogged.on() ? "state.waterlogged" : menu.venting.on() ? "state.venting"
            : menu.throttled.on() ? "state.throttled" : menu.working.on() ? "state.running" : "state.idle";
        int colour = menu.working.on() && !menu.waterlogged.on() && !menu.venting.on() ? SiGuiTheme.GOOD : SiGuiTheme.WARN;
        headline(Component.literal(f("%,d KU/t", menu.output.get())), Component.translatable(K + state), colour);   // 0.1.11.145: the output leads, the state beside it
    }

    @Override
    protected void drawStrip(GuiGraphics g, int x, int y) {
        bar(g, x, y, Component.translatable(K + "steam"), menu.steam.capacity() > 0 ? menu.steam.amount() / (double) menu.steam.capacity() : 0, Component.literal(f("%,d / %,d mB", menu.steam.amount(), menu.steam.capacity())));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int rx = mouseX - leftPos, ry = mouseY - topPos;
        // EXPLAIN_TIP_HIDDEN (0.1.11.182): the drawing's how-it-works text, hidden for now
        // if (overMachine(rx, ry))
        //     g.renderComponentTooltip(this.font, List.of(Component.translatable(K + "tip.kinetic1"), Component.translatable(K + "tip.kinetic2"),
        //         Component.translatable(K + "tip.turbine3")), mouseX, mouseY);
    }
}
