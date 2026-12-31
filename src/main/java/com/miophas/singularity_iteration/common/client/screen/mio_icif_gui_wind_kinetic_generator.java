package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.PowerRigs;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.Bay;
import com.miophas.singularity_iteration.common.client.screen.control.Pointer;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.client.screen.widget.SiButton;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.WindPhysics;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Wind_Kinetic_Generator;
import com.miophas.singularity_iteration.common.client.suit.FcsDraw;
import com.miophas.singularity_iteration.common.menu.generator.WindKineticGeneratorMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.core.api.item.IKineticRotor;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import java.util.function.DoubleUnaryOperator;

/**
 * Wind kinetic generator screen. 0.1.11.9: 248 x 204 with the two charts a wind engineer reads: the wind rose (where
 * the wind came from lately and how strong, the rotor's facing against the wind's bearing now) and this rotor's power
 * curve (cut-in, cut-out, the current operating point; above cut-out the curve drops to 0 with storm protection, or
 * keeps rising in red while the rotor wears). Under them the wind and its factors (facing, wake, obstruction), the
 * output and the state; under the window the storm protection switch and the rotor's health.
 *
 * <p>0.1.11.181: the vanilla 176 wide, merged (docs/gui_processing_machines.md, "合并布局"): the turbine drawn on the left
 * with the rotor slot at its hub, the blades turning round it while it makes KU, the kinetic coupling at the foot of the
 * mast; the rose and the power curve on paper beside it.
 */
@OnlyIn(Dist.CLIENT)
public class mio_icif_gui_wind_kinetic_generator extends MimicScreen<WindKineticGeneratorMenu> {

    private static final int STORM_W = 88, STRIP_X = 8, ROSE_X = 73, ROSE_Y = 46, CURVE_X = 105;
    private static final String K = "gui.mio_icif.wind.";

    public mio_icif_gui_wind_kinetic_generator(WindKineticGeneratorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override protected Bay.Era era() { return Bay.Era.FIELD; }
    @Override protected boolean working() { return menu.output.get() > 0; }

    /** The wind against the most that the rotor stands. */
    @Override
    protected double load() {
        if (!menu.getSlot(0).hasItem()) return 0;
        ItemStack rotor = menu.getSlot(0).getItem();
        return rotor.getItem() instanceof IKineticRotor kind ? Math.min(1, menu.wind.get() / (double) Math.max(1, kind.getMaxWindStrength(rotor))) : 0;
    }

    @Override
    protected void machine(Rig r, Motion m) {
        int hx = WindKineticGeneratorMenu.SLOT_X + 8, hy = WindKineticGeneratorMenu.SLOT_Y + 8;
        r.shadow(hx - 12, 74, 24);
        PowerRigs.windmill(r, m, hx, hy, 19, 62, menu.getSlot(0).hasItem(), true);
        r.casting(hx - 11, 60, 22, 14, 3, Rig.OCHRE);
        r.disc(hx, 67, 4.6, Rig.HOLE); r.gear(hx, 67, 3, 8, m.angle(0.7), Rig.STEEL);
        PowerRigs.recorder(r, m, ROSE_X - 27, 18, 54, 56);
        PowerRigs.recorder(r, m, CURVE_X + 2, 18, 63, 56);
    }

    @Override
    protected void instruments(GuiGraphics g) {
        WindRoseView.rose(g, ROSE_X, ROSE_Y, 18, WindRoseView.bytes(menu.rose::get, 0), WindRoseView.bytes(menu.rose::get, 4), menu.facing.get(), menu.bearing.get());
        curve(g, CURVE_X + 5, 26, 56, 34);
    }

    @Override
    protected void readings() {
        ReadoutPanel.add(0, Component.translatable(K + "wind_line", menu.wind.get(), menu.worldWind.get()).append(" · ").append(WindRoseView.bearing(menu.bearing.get())), SiGuiTheme.INK);
        ReadoutPanel.add(1, Component.translatable(K + "factors", WindRoseView.factor(menu.facingFactor.get()), WindRoseView.factor(menu.wakeFactor.get()), WindRoseView.factor(menu.openFactor.get())),
            SiGuiTheme.DIM);
        int status = menu.status.get();
        String key = switch (status) {
            case mio_icif_Wind_Kinetic_Generator.STATUS_MISSING_ROTOR -> "state.no_rotor";
            case mio_icif_Wind_Kinetic_Generator.STATUS_BLOCKED_ROTOR -> "state.blocked";
            case mio_icif_Wind_Kinetic_Generator.STATUS_WEAK_WIND -> "state.weak";
            case mio_icif_Wind_Kinetic_Generator.STATUS_FEATHERED -> "state.feathered";
            case mio_icif_Wind_Kinetic_Generator.STATUS_OVERLOAD -> "state.overload";
            default -> "state.run";
        };
        int col = status == mio_icif_Wind_Kinetic_Generator.STATUS_OVERLOAD || status == mio_icif_Wind_Kinetic_Generator.STATUS_BLOCKED_ROTOR
            ? SiGuiTheme.BAD : status == mio_icif_Wind_Kinetic_Generator.STATUS_GENERATING ? SiGuiTheme.GOOD : SiGuiTheme.DIM;
        // 0.1.11.145: the output leads, the state beside it
        headline(Component.literal(Quantity.exact(menu.output.get()) + " KU/t"), Component.translatable(K + key), col);
    }

    private int[] mouse = {0, 0};

    /** The storm protection's button and the rotor's health. */
    @Override
    protected void drawStrip(GuiGraphics g, int x, int sy) {
        int mouseX = mouse[0], mouseY = mouse[1];
        int bx = x + STRIP_X;
        boolean hover = mouseX >= bx && mouseX < bx + STORM_W && mouseY >= sy && mouseY < sy + 12;
        boolean storm = menu.stormProtection.on();
        SiButton.draw(g, bx, sy, STORM_W, 12, Component.translatable(K + (storm ? "storm.on" : "storm.off")), storm, hover, true);
        int health = menu.rotorHealth.get();
        VanillaFrame.labelledBar(g, bx + STORM_W + 6, sy, 168 - STRIP_X - STORM_W - 6, Component.translatable(K + "rotor_health"), health / 100.0,
            Component.literal(health + "%"));
    }

    /** The rotor's power curve in (px, py, pw, ph) with the operating point. */
    private void curve(GuiGraphics g, float px, float py, float pw, float ph) {
        float u = WindRoseView.u();
        FcsDraw.line(g, px, py + ph, px + pw, py + ph, 0.5F, SiGuiTheme.DIM);
        FcsDraw.line(g, px, py, px, py + ph, 0.5F, SiGuiTheme.DIM);
        ItemStack rotorStack = menu.getSlot(0).hasItem() ? menu.getSlot(0).getItem() : null;
        if (rotorStack == null || !(rotorStack.getItem() instanceof IKineticRotor rotor)) {
            Component c = Component.translatable(K + "insert_rotor");
            if (PumpCrossSection.width(c, u) <= pw - 4)   // 0.1.11.183: only when it fits the narrow curve (the state says it too)
                PumpCrossSection.text(g, c, px + pw / 2 - PumpCrossSection.width(c, u) / 2, py + ph / 2 - 4 * u, SiGuiTheme.DIM, u);
            return;
        }
        int min = rotor.getMinWindStrength(rotorStack), max = rotor.getMaxWindStrength(rotorStack);
        float eff = rotor.getEfficiency(rotorStack);
        boolean storm = menu.stormProtection.on();
        float vmax = max * 1.4F, pmax = vmax * eff * WindPhysics.OUTPUT_MODIFIER * 1.05F;
        DoubleUnaryOperator X = w -> px + w / vmax * pw;
        DoubleUnaryOperator Y = p -> py + ph - p / pmax * ph;
        for (int[] mark : new int[][]{{min, 0}, {max, 1}}) {
            float mx = (float) X.applyAsDouble(mark[0]);
            FcsDraw.line(g, mx, py, mx, py + ph, 0.35F, 0xFFB6BFBE);
            Component c = Component.translatable(K + (mark[1] == 0 ? "cut_in" : "cut_out"), mark[0]);
            PumpCrossSection.text(g, c, mx - PumpCrossSection.width(c, u) / 2, py + ph + 1, SiGuiTheme.DIM, u);
        }
        int ink = 0xFF23454A;
        float pMin = min * eff * WindPhysics.OUTPUT_MODIFIER, pMax = max * eff * WindPhysics.OUTPUT_MODIFIER;
        FcsDraw.line(g, px, (float) Y.applyAsDouble(0), (float) X.applyAsDouble(min), (float) Y.applyAsDouble(0), 0.9F, ink);
        FcsDraw.line(g, (float) X.applyAsDouble(min), (float) Y.applyAsDouble(0), (float) X.applyAsDouble(min), (float) Y.applyAsDouble(pMin), 0.9F, ink);
        FcsDraw.line(g, (float) X.applyAsDouble(min), (float) Y.applyAsDouble(pMin), (float) X.applyAsDouble(max), (float) Y.applyAsDouble(pMax), 0.9F, ink);
        if (storm) {
            FcsDraw.line(g, (float) X.applyAsDouble(max), (float) Y.applyAsDouble(pMax), (float) X.applyAsDouble(max), (float) Y.applyAsDouble(0), 0.9F, ink);
            FcsDraw.line(g, (float) X.applyAsDouble(max), (float) Y.applyAsDouble(0), px + pw, (float) Y.applyAsDouble(0), 0.9F, ink);
        } else {
            WindRoseView.dashed(g, (float) X.applyAsDouble(max), (float) Y.applyAsDouble(pMax), px + pw,
                (float) Y.applyAsDouble(vmax * eff * WindPhysics.OUTPUT_MODIFIER), SiGuiTheme.BAD);
        }
        float wind = Math.min(vmax, menu.wind.get());
        FcsDraw.disc(g, (float) X.applyAsDouble(wind), (float) Y.applyAsDouble(menu.output.get()), 1.8F, SiGuiTheme.BAD);
        PumpCrossSection.text(g, Component.translatable(K + "axis_ku"), px + 2, py - 1, SiGuiTheme.DIM, u);
    }

    @Override
    public void spots(Pointer.Spots out) {
        super.spots(out);
        out.add(STRIP_X, STRIP_Y, STORM_W, 12);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int bx = leftPos + STRIP_X, by = topPos + STRIP_Y;
        if (button == 0 && mouseX >= bx && mouseX < bx + STORM_W && mouseY >= by && mouseY < by + 12) {
            Minecraft.getInstance().gameMode.handleInventoryButtonClick(menu.containerId, 0);
            UiSound.play(mio_icif_sounds.UI_TOGGLE);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        mouse = new int[] {mouseX, mouseY};
        super.render(g, mouseX, mouseY, partialTick);
        int rx = mouseX - leftPos, ry = mouseY - topPos;
        if (hoveredSlot == null && rx >= STRIP_X && rx < STRIP_X + STORM_W && ry >= STRIP_Y && ry < STRIP_Y + 12)
            g.renderComponentTooltip(this.font, List.of(Component.translatable(K + "tip.storm"), Component.translatable(K + "tip.storm2")), mouseX, mouseY);
    }

}
