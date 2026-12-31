// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.PowerRigs;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.menu.producer.SteamRepressurizerMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * 0.1.11.16: the steam repressurizer's mimic: steam in, the vessel heated from the sides (HU), low-pressure steam out.
 * Superheated steam expands into twice its mass of ordinary steam; ordinary steam passes through unchanged.
 *
 * <p>0.1.11.181 (176 wide, merged): drawn on the panel, the vessel heated from below.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class RepressurizerScreen extends MimicScreen<SteamRepressurizerMenu> {
    private static final String K = "gui.mio_icif.steam.";

    public RepressurizerScreen(SteamRepressurizerMenu menu, Inventory inv, Component title) { super(menu, inv, title); }

    @Override protected boolean working() { return menu.input.amount() >= 10 && menu.heat.get() > 0 && menu.output.amount() < menu.output.capacity(); }

    private boolean superheated() {
        return menu.input.path().contains("superheated");
    }

    @Override
    protected void machine(Rig r, Motion m) {
        PowerRigs.repressurizer(r, m, menu.input.share(),
            menu.output.share(), superheated() ? 420 : 120, menu.heat.get() > 0, menu.input.amount() > 0);
    }

    @Override
    protected void readings() {
        Component inName = menu.input.empty() ? Component.translatable(K + "no_steam") : menu.input.name();
        line(0, Component.translatable(K + "repress_in", inName, f("%,d", menu.input.amount()), f("%,d", menu.input.capacity())), SiGuiTheme.INK);
        line(1, Component.translatable(K + "repress_rule"), SiGuiTheme.DIM);
        // 0.1.11.145: the steam made leads (the line said the same)
        ReadoutPanel.headline(Component.literal(f("%,d mB", menu.output.amount())), Component.literal(f("/ %,d mB", menu.output.capacity())), SiGuiTheme.DIM);
    }

    @Override
    protected void drawStrip(GuiGraphics g, int x, int y) {
        bar(g, x, y, Component.translatable(K + "heat"), menu.maxHeat.get() > 0 ? menu.heat.get() / (double) menu.maxHeat.get() : 0,
            Component.literal(f("%,d / %,d HU", menu.heat.get(), menu.maxHeat.get())));
    }

}
