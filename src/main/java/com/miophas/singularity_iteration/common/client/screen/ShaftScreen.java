// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.PowerRigs;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;

import com.miophas.singularity_iteration.common.menu.generator.KineticGeneratorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * 0.1.11.17: the mimic of the kinetic generators (kinetic, turbo, twin turbo): the KU source on the front, the shaft and
 * its coupling turning at the source's speed, the generator and the EU out. Values as in
 * {@link com.miophas.singularity_iteration.common.menu.generator.KineticGeneratorMenu}.
 *
 * <p>0.1.11.181 (176 wide, merged): drawn on the panel; the load is a bar under the generator.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class ShaftScreen extends MimicScreen<KineticGeneratorMenu<?>> {
    private static final String K = "gui.mio_icif.shaft.";
    private final boolean turbo;

    public ShaftScreen(KineticGeneratorMenu<?> menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.turbo = menu.getType() != mio_icif_menus.KINETIC_GENERATOR_MENU_TYPE.get();
    }

    @Override protected boolean working() { return menu.input.get() > 0; }
    @Override protected double load() { return Math.min(1, menu.input.get() / (double) Math.max(1, menu.maxInput.get())); }

    /** The shaft's speed: its drive's, or what the load of the generator says when the drive gives none. */
    private double rpm() {
        return menu.sourceKind() == 0 ? 0 : menu.sourceRpm() > 0 ? menu.sourceRpm() : 1500 * Math.sqrt(load());
    }

    @Override protected void machine(Rig r, Motion m) { PowerRigs.shaftSet(r, m, menu.sourceKind() != 0, turbo); }

    @Override
    protected void instruments(GuiGraphics g) {
        plate(g, Component.literal(Math.round(rpm()) + " rpm"), 57, 66, 0xCFE3F2);
    }

    @Override
    protected void readings() {
        int kuIn = menu.input.get(), eu = menu.output.get(), kind = menu.sourceKind(), max = Math.max(1, menu.maxInput.get());
        double load = load();
        line(0, Component.translatable(K + "in", kuIn, f("%,d", max), Quantity.percent(load)), SiGuiTheme.INK);
        Component ratio = Component.translatable(K + (turbo ? (kind == 2 ? "ratio_other" : "ratio_natural") : "ratio"), f("%.2f", menu.euPerKu.get() / 1000.0));
        line(1, ratio.copy().append(" → ").append(Component.literal(Quantity.exact(eu) + " EU/t")), SiGuiTheme.DIM);
        String state; int colour = SiGuiTheme.WARN;
        if (menu.maxEnergy.get() > 0 && menu.energy.get() >= menu.maxEnergy.get()) state = "state.full";
        else if (kind == 0) state = "state.no_source";
        else if (kuIn <= 0) state = "state.idle";
        else { state = "state.running"; colour = SiGuiTheme.GOOD; }
        headline(Component.literal(Quantity.exact(eu) + " EU/t"), Component.translatable(K + state), colour);   // 0.1.11.145: the output leads, the state beside it
    }

    @Override
    protected void drawStrip(GuiGraphics g, int x, int y) {
        energyBar(g, x, y, K + "stored", menu);
    }

}
