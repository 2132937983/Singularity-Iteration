package com.miophas.singularity_iteration.common.client.screen;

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
public class mio_icif_gui_wind_generator extends mio_icif_screen<WindGeneratorMenu> {

    private static final int STRIP_Y = 145, READ_Y = 80, READ_H = 62, ROSE_X = 64, ROSE_Y = 46, CURVE_X = 98;
    private List<Component> cutLines = List.of();
    private static final String K = "gui.mio_icif.wind.";

    public mio_icif_gui_wind_generator(WindGeneratorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 244;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        VanillaFrame.panel(g, x, y, imageWidth, imageHeight);
        turbine(g, x, y, PlantMimic.time(partialTick));
        for (var slot : menu.slots) {
            if (slot.x < 0 || slot.x > imageWidth) continue;
            VanillaFrame.slot(g, x + slot.x - 1, y + slot.y - 1);
        }
        // 0.1.11.181: the rose and the curve on paper beside the turbine
        MachineArt.sunk(g, x + ROSE_X - 30, y + 16, 60, 60, SiGuiTheme.PAPER);
        WindRoseView.rose(g, x + ROSE_X, y + ROSE_Y, 21, WindRoseView.bytes(menu.rose::get, 0), WindRoseView.bytes(menu.rose::get, 4), -1, menu.bearing.get());
        MachineArt.sunk(g, x + CURVE_X, y + 16, 168 - CURVE_X, 60, SiGuiTheme.PAPER);
        curve(g, x + CURVE_X + 6, y + 24, 58, 36);
        ReadoutPanel.begin();   // 0.1.11.121: the reading lines in the vanilla font
        double weather = menu.weather.get() / 100.0;
        ReadoutPanel.add(0, Component.translatable(K + "base_wind", menu.wind.get(), String.format(Locale.ROOT, "×%.2f", weather)).append(" · ")
            .append(WindRoseView.bearing(menu.bearing.get())), SiGuiTheme.INK);
        ReadoutPanel.add(1, Component.translatable(K + "height_line", menu.height.get(), menu.obstacles.get(), menu.baseHeight.get()), SiGuiTheme.DIM);
        boolean generating = menu.generating.on();
        String state = generating ? "state.run" : menu.output.get() > 0 ? "state.full" : menu.height.get() <= menu.baseHeight.get() ? "state.too_low" : "state.weak";
        // 0.1.11.145: the output leads, the state beside it
        headline(Component.literal(Quantity.exact(generating ? menu.output.get() : 0) + " EU/t"), Component.translatable(K + state), generating ? SiGuiTheme.GOOD : SiGuiTheme.DIM);
        cutLines = ReadoutPanel.end(g, x + 7, y + READ_Y, 162, READ_H);

        // strip: stored energy (0.1.11.121: vanilla font, furnace-style bar)
        long e = menu.energy.get(), cap = Math.max(1, menu.maxEnergy.get());
        VanillaFrame.labelledBar(g, x + 8, y + STRIP_Y, 160, Component.translatable(K + "stored"), Math.min(1.0, e / (double) cap),
            Component.literal(Quantity.exactOf(e, cap, "EU")));
    }

    /** 0.1.11.181: the turbine on its mast, the blades turning while it makes power; the cable down the mast to the battery. */
    private void turbine(GuiGraphics g, int x, int y, double time) {
        boolean on = menu.generating.on();
        int hx = WindGeneratorMenu.SLOT_X + 8, hy = 26;
        MachineArt.steel(g, x + hx - 2, y + hy + 4, 5, WindGeneratorMenu.SLOT_Y - hy - 5);
        MachineArt.euCable(g, on, time, x + hx, y + hy + 5, x + hx, y + WindGeneratorMenu.SLOT_Y - 2);
        double a = on ? time * 0.25 : 0.4;
        for (int k = 0; k < 3; k++) {
            double b = a + k * 2 * Math.PI / 3;
            FcsDraw.line(g, x + hx, y + hy, x + hx + (float) Math.cos(b) * 11, y + hy + (float) Math.sin(b) * 11, 2F, MachineArt.STEEL_LIGHT);
        }
        MachineArt.steel(g, x + hx - 4, y + hy - 3, 9, 7);
        FcsDraw.disc(g, x + hx, y + hy, 2F, MachineArt.STEEL_DARK);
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

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int rx = mouseX - leftPos, ry = mouseY - topPos;
        if (hoveredSlot != null) return;   // 0.1.11.181: a slot shows its own tooltip only
        // EXPLAIN_TIP_HIDDEN (0.1.11.182): the rose's and the curve's how-it-works texts are hidden for now (the height range stays)
        if (rx >= ROSE_X - 30 && rx < ROSE_X + 30 && ry >= 16 && ry < 76) {
            // g.renderComponentTooltip(this.font, List.of(Component.translatable(K + "tip.rose"), Component.translatable(K + "tip.omni")), mouseX, mouseY);
        } else if (rx >= CURVE_X && rx < 168 && ry >= 16 && ry < 76) {
            // g.renderComponentTooltip(this.font, List.of(Component.translatable(K + "tip.height"),
            //     Component.translatable(K + "axis_height", menu.baseHeight.get(), menu.baseHeight.get() + 192)), mouseX, mouseY);
            g.renderComponentTooltip(this.font, List.of(Component.translatable(K + "axis_height", menu.baseHeight.get(), menu.baseHeight.get() + 192)), mouseX, mouseY);
        } else if (!cutLines.isEmpty() && rx >= 8 && rx < 168 && ry >= READ_Y && ry < READ_Y + READ_H) {
            g.renderComponentTooltip(this.font, cutLines, mouseX, mouseY);
        }
    }

    /** 0.1.11.144: the calm chrome (title on the left, no lamp or upgrade hint). */
    @Override
    protected boolean calmChrome() { return true; }
}
