// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.PowerRigs;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.util.Quantity;

import com.miophas.singularity_iteration.common.menu.generator.SteamKineticGeneratorMenu;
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

    @Override protected boolean working() { return menu.output.get() > 0; }
    @Override protected double load() { return Math.min(1, Math.sqrt(menu.output.get() / 1000.0)); }

    @Override
    protected void machine(Rig r, Motion m) {
        PowerRigs.steamWheel(r, m, menu.steam.share(),
            menu.steam.empty() ? 0 : PowerRigs.vapour(menu.hot.on() ? 420 : 160), menu.turbine.on(), menu.condensed.on(),
            menu.water.share(), menu.venting.on());
    }

    @Override
    protected void readings() {
        boolean hasSteam = !menu.steam.empty(), condensed = menu.condensed.on();
        float life = menu.life.get() / 1000F;

        Component fluid = hasSteam ? menu.steam.name() : Component.translatable(K + "no_steam");

        line(0, Component.translatable(K + "kinetic_inlet", fluid, f("%,d", menu.steam.amount()), f("%,d", menu.steam.capacity()), f("%.2f", menu.kuPerMb.get() / 100.0)), SiGuiTheme.INK);
        double quality = menu.quality.get() / 1000.0;
        line(1, Component.translatable(K + "kinetic_expansion", condensed ? "0.1" : "1.0", Quantity.percent(quality),
            Quantity.percent(life), menu.water.amount(), menu.water.capacity()), quality < 0.88 ? SiGuiTheme.BAD : SiGuiTheme.DIM);
        String state = !menu.turbine.on() ? "state.no_turbine" : menu.waterlogged.on() ? "state.waterlogged" : menu.venting.on() ? "state.venting"
            : menu.throttled.on() ? "state.throttled" : menu.working.on() ? "state.running" : "state.idle";
        int colour = menu.working.on() && !menu.waterlogged.on() && !menu.venting.on() ? SiGuiTheme.GOOD : SiGuiTheme.WARN;
        headline(Component.literal(f("%,d KU/t", menu.output.get())), Component.translatable(K + state), colour);   // 0.1.11.145: the output leads, the state beside it
    }

    @Override
    protected void drawStrip(GuiGraphics g, int x, int y) {
        bar(g, x, y, Component.translatable(K + "steam"), menu.steam.share(), Component.literal(f("%,d / %,d mB", menu.steam.amount(), menu.steam.capacity())));
    }

}
