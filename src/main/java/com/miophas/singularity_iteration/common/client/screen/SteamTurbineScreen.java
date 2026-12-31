// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.PowerRigs;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.menu.generator.SteamTurbineMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * 0.1.11.16: the steam turbine's mimic: the steam tank, the inlet pipe (coloured by the steam's temperature), the
 * turbine, the generator, and the exhaust going down to a condenser or out of a vent stack; under it the inlet state,
 * the expansion (back pressure, exhaust quality, enthalpy drop, EU per mB) and the output.
 *
 * <p>0.1.11.181 (176 wide, merged): the steam container slots at the tank's filler, the battery at the end of the output cable, drawn on the panel.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class SteamTurbineScreen extends MimicScreen<SteamTurbineMenu> {
    private static final String K = "gui.mio_icif.steam.";

    public SteamTurbineScreen(SteamTurbineMenu menu, Inventory inv, Component title) { super(menu, inv, title); }

    @Override protected boolean working() { return menu.output.get() > 0; }

    @Override
    protected void machine(Rig r, Motion m) {
        boolean steam = !menu.steam.empty();
        PowerRigs.turbine(r, m, steam ? menu.inletTemperature.get() : 20, menu.steam.share(),
            steam, menu.condensing.on(), menu.vented.get() > 0);
    }

    @Override
    protected void readings() {
        boolean hasSteam = !menu.steam.empty(), condensing = menu.condensing.on();
        Component fluid = hasSteam ? menu.steam.name() : Component.translatable(K + "no_steam");

        line(0, Component.translatable(K + "inlet", fluid, f("%.0f", menu.inletPressure.get() / 10.0), menu.inletTemperature.get(), f("%,d", menu.steam.amount()), f("%,d", menu.steam.capacity())), SiGuiTheme.INK);
        double quality = menu.quality.get() / 1000.0;
        line(1, Component.translatable(K + "expansion", f("%.1f", menu.backPressure.get() / 100.0), Quantity.percent(quality), menu.work.get(), f("%.2f", menu.euPerMb.get() / 1000.0)),
            quality < 0.88 ? SiGuiTheme.BAD : SiGuiTheme.DIM);
        Component exhaustLine = condensing ? Component.translatable(K + "to_condenser", menu.condensed.get()) : Component.translatable(K + "vented", menu.vented.get());
        // 0.1.11.145: the output leads; the exhaust goes on its own line
        ReadoutPanel.headline(Component.literal(f("%.1f EU/t", menu.output.get() / 100.0)), null, 0);
        line(2, exhaustLine, SiGuiTheme.DIM);
    }

    @Override
    protected void drawStrip(GuiGraphics g, int x, int y) {
        energyBar(g, x, y, K + "stored", menu);
    }

}
