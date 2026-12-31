// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.PowerRigs;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.Bay;
import com.miophas.singularity_iteration.common.util.Quantity;

import com.miophas.singularity_iteration.common.menu.generator.WaterGeneratorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * 0.1.11.18: the water generator: the block of water in front (moving, still or none) with its speed, the tank and the
 * small turbine, and the two outputs. Values as in {@link WaterGeneratorMenu}.
 *
 * <p>0.1.11.181 (176 wide, merged): the bucket slot over the tank's filler, the battery at the end of the output cable, drawn on the panel.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class WaterGeneratorScreen extends MimicScreen<WaterGeneratorMenu> {
    private static final String K = WaterRotorScreen.K;

    public WaterGeneratorScreen(WaterGeneratorMenu menu, Inventory inv, Component title) { super(menu, inv, title); }

    @Override protected Bay.Era era() { return Bay.Era.FIELD; }
    @Override protected boolean working() { return menu.output.get() > 0; }

    @Override
    protected void machine(Rig r, Motion m) {
        PowerRigs.hydro(r, m, menu.maxWater.get() > 0 ? menu.water.get() / (double) menu.maxWater.get() : 0,
            menu.water.get() > 0 && menu.output.get() > menu.faceOutput.get(), menu.inFront.on(), menu.faceSpeed.get() / 1000.0);
    }

    @Override
    protected void instruments(GuiGraphics g) {
        plate(g, Component.literal(f("%.1f m/s", menu.faceSpeed.get() / 1000.0)), 113, 66, 0xCFE3F2);
    }

    @Override
    protected void readings() {
        boolean front = menu.inFront.on();
        double speed = menu.faceSpeed.get() / 1000.0;
        int face = menu.faceOutput.get(), eu = menu.output.get(), source = menu.source.get();
        Component src = Component.translatable(K + WaterRotorScreen.sourceKey(front ? source : 0));
        line(0, Component.translatable(K + "gen_front", src, f("%.2f", speed), face), SiGuiTheme.INK);
        line(1, Component.translatable(K + "gen_tank", f("%,d", menu.water.get()), f("%,d", menu.maxWater.get())), SiGuiTheme.DIM);
        String state; int colour = SiGuiTheme.WARN;
        if (menu.maxEnergy.get() > 0 && menu.energy.get() >= menu.maxEnergy.get()) state = "state.full";
        else if (eu > 0) { state = "state.running"; colour = SiGuiTheme.GOOD; }
        else if (!front) state = "state.not_in_water";
        else state = "state.still";
        headline(Component.literal(Quantity.exact(eu) + " EU/t"), Component.translatable(K + state), colour);   // 0.1.11.145: the output leads, the state beside it
    }

    @Override
    protected void drawStrip(GuiGraphics g, int x, int y) {
        energyBar(g, x, y, K + "stored", menu);
    }

}
