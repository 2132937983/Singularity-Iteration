package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.PowerRigs;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.Bay;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.client.suit.FcsDraw;
import com.miophas.singularity_iteration.common.menu.generator.WindGeneratorMenu;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import java.util.function.DoubleUnaryOperator;

/**
 * Wind generator screen. 0.1.11.9: 248 x 204. The wind rose of the dimension's wind field (this small turbine turns
 * with the wind, so no facing needle), and its output against its effective height (height minus the obstacles around
 * it) with the current point; under them the wind, the height and obstacles, the output and the state; under the
 * window the stored energy.
 *
 * <p>0.1.11.181: the vanilla 176 wide, merged (docs/gui_processing_machines.md, "合并布局"): the little turbine drawn on the
 * left, its blades turning while it makes power, the battery at the foot of its mast; the rose and the curve on paper beside
 * it (the curve 58 wide, its height axis named in the tooltip).
 */
@OnlyIn(Dist.CLIENT)
public class mio_icif_gui_wind_generator extends MimicScreen<WindGeneratorMenu> {

    private static final int ROSE_X = 66, ROSE_Y = 46, CURVE_X = 100;
    private static final String K = "gui.mio_icif.wind.";

    public mio_icif_gui_wind_generator(WindGeneratorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override protected Bay.Era era() { return Bay.Era.FIELD; }
    @Override protected boolean working() { return menu.generating.on(); }

    @Override
    protected void machine(Rig r, Motion m) {
        r.cable(m.on, m.turn * 20, WindGeneratorMenu.SLOT_X + 8, 40, WindGeneratorMenu.SLOT_X + 8, WindGeneratorMenu.SLOT_Y - 2);
        PowerRigs.windmill(r, m, WindGeneratorMenu.SLOT_X + 8, 29, 12.5, WindGeneratorMenu.SLOT_Y - 1, true, false);
        PowerRigs.recorder(r, m, ROSE_X - 28, 18, 56, 56);
        PowerRigs.recorder(r, m, CURVE_X + 2, 18, 66, 56);
    }

    @Override
    protected void instruments(GuiGraphics g) {
        WindRoseView.rose(g, ROSE_X, ROSE_Y, 19, WindRoseView.bytes(menu.rose::get, 0), WindRoseView.bytes(menu.rose::get, 4), -1, menu.bearing.get());
        curve(g, CURVE_X + 6, 26, 58, 34);
    }

    @Override
    protected void readings() {
        double weather = menu.weather.get() / 100.0;
        ReadoutPanel.add(0, Component.translatable(K + "base_wind", menu.wind.get(), String.format(Locale.ROOT, "×%.2f", weather)).append(" · ")
            .append(WindRoseView.bearing(menu.bearing.get())), SiGuiTheme.INK);
        ReadoutPanel.add(1, Component.translatable(K + "height_line", menu.height.get(), menu.obstacles.get(), menu.baseHeight.get()), SiGuiTheme.DIM);
        boolean generating = menu.generating.on();
        String state = generating ? "state.run" : menu.output.get() > 0 ? "state.full" : menu.height.get() <= menu.baseHeight.get() ? "state.too_low" : "state.weak";
        // 0.1.11.145: the output leads, the state beside it
        headline(Component.literal(Quantity.exact(generating ? menu.output.get() : 0) + " EU/t"), Component.translatable(K + state), generating ? SiGuiTheme.GOOD : SiGuiTheme.DIM);
    }

    @Override
    protected void drawStrip(GuiGraphics g, int x, int y) { energyBar(g, x, y, K + "stored", menu); }

    /** The height range of the curve. */
    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int rx = mouseX - leftPos, ry = mouseY - topPos;
        if (hoveredSlot == null && rx >= CURVE_X && rx < 168 && ry >= 16 && ry < 76)
            g.renderComponentTooltip(this.font, List.of(Component.translatable(K + "axis_height", menu.baseHeight.get(), menu.baseHeight.get() + 192)), mouseX, mouseY);
    }

    /** Output against effective height: p = weather x wind x (h - base) / 750, up to base + 192. */
    private void curve(GuiGraphics g, float px, float py, float pw, float ph) {
        float u = WindRoseView.u();
        FcsDraw.line(g, px, py + ph, px + pw, py + ph, 0.5F, SiGuiTheme.DIM);
        FcsDraw.line(g, px, py, px, py + ph, 0.5F, SiGuiTheme.DIM);
        int base = menu.baseHeight.get();
        double k = menu.weather.get() / 100.0 * menu.wind.get() / 750.0;
        double pmax = Math.max(1, k * 192 * 1.1);
        DoubleUnaryOperator X = h -> px + (h - base) / 192 * pw;
        DoubleUnaryOperator Y = p -> py + ph - p / pmax * ph;
        FcsDraw.line(g, px, (float) Y.applyAsDouble(0), px + pw, (float) Y.applyAsDouble(k * 192), 0.9F, 0xFF23454A);
        int h = Math.max(base, Math.min(base + 192, menu.height.get()));
        FcsDraw.disc(g, (float) X.applyAsDouble(h), (float) Y.applyAsDouble(k * (h - base)), 1.8F, SiGuiTheme.BAD);
        PumpCrossSection.text(g, Component.translatable(K + "axis_eu"), px + 2, py - 1, SiGuiTheme.DIM, u);
        Component a = Component.literal("Y" + base + "–" + (base + 192));   // 0.1.11.181: the axis named in the tooltip
        PumpCrossSection.text(g, a, px + pw - PumpCrossSection.width(a, u), py + ph + 1, SiGuiTheme.DIM, u);
    }

}
