package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.PowerRigs;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.energy.Recorder;
import com.miophas.singularity_iteration.common.client.suit.FcsDraw;
import com.miophas.singularity_iteration.common.energy.EngineGovernor;
import com.miophas.singularity_iteration.common.menu.generator.EngineMenu;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * 0.1.11.15: the engine screen (semifluid, advanced semifluid and diesel generators), 248 x 204, an engine room monitor:
 * an exhaust gas temperature bar per cylinder, the tachometer, the coolant and the fuel tank, the readings beside them; a
 * record strip of the load (blue) and exhaust temperature (rust) over the last ~48 s; the output, fuel use, efficiency and
 * state below; the stored energy under the window with the restart (60 %) and stop (98 %) marks.
 *
 * <p>0.1.11.181: the vanilla 176 wide, merged (docs/gui_processing_machines.md, "合并布局"): the engine drawn on the panel
 * (x 8..168, y 15..77). The fuel container over the tank's filler and the empty one under it, the fuel tank, the engine block
 * with a window per cylinder showing its exhaust temperature, the crank turning while it fires, the generator with the
 * tachometer over it, the coolant thermometer, the output cable down to the battery; the record strip under the engine.
 * The readings beside the gauges went into the drawing's tooltip; the readouts' full text shows when a line did not fit.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class EngineScreen extends MimicScreen<EngineMenu<?>> {

    /** The tank, the engine and its dials (the tooltip), the strip of the load recorder. */
    private static final int TANK_X = 35, REC_X = 49, REC_Y = 61, REC_W = 94, REC_H = 14;
    private static final int RUST = 0xFFB4471F, BLUE = SiGuiTheme.ACCENT, GREEN = SiGuiTheme.GOOD, GRID = 0xFFD9DED9;
    private static final String K = "gui.mio_icif.engine.";

    public EngineScreen(EngineMenu<?> menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override protected boolean working() { return firing(); }
    @Override protected double load() { return Math.min(1, menu.rpm.get() / 1500.0); }

    @Override
    protected void machine(Rig r, Motion m) {
        PowerRigs.engine(r, m, menu.cylinders.get(), menu.fuel.share(), fuelColour(), firing(),
            EngineGovernor.exhaust(load0(), coolant(), firing()), coolant(), menu.rpm.get());
    }

    @Override
    protected void instruments(GuiGraphics g) { record(g, REC_X, REC_Y, REC_W, REC_H); }

    @Override
    protected void drawStrip(GuiGraphics g, int x, int sy) {
        // the governor's start and stop marks in blue
        long e = menu.energy.get(), cap = Math.max(1, menu.maxEnergy.get());
        int[] bar = bar(g, x, sy, Component.translatable(K + "stored"), e / (double) cap, Component.literal(String.format(Locale.ROOT, "%,d / %,d EU", e, cap)));
        for (double mark : new double[]{EngineGovernor.START_BELOW, EngineGovernor.STOP_AT}) {
            int m = (int) (bar[0] + bar[1] * mark);
            if (bar[1] > 0) g.fill(m, sy + 1, m + 1, sy + 10, BLUE);
        }
    }

    /** The gauges' figures over the engine. */
    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int rx = mouseX - leftPos, ry = mouseY - topPos;
        if (hoveredSlot == null && rx >= TANK_X - 2 && rx < 168 && ry >= 15 && ry < REC_Y - 2) g.renderComponentTooltip(this.font, engineTip(), mouseX, mouseY);
    }

    private boolean firing() { return menu.state.get() >= EngineGovernor.WARMING; }

    private double load0() { return menu.load.get() / 1000.0; }

    private double coolant() { return menu.coolant.get() / 10.0; }

    private int fuelColour() {
        if (menu.fuel.empty()) return 0xFF9AA3A1;
        String path = menu.fuel.path();
        if (path.contains("diesel")) return 0xFFC9A227;
        if (path.contains("biogas")) return 0xFF7A9A3A;
        if (path.contains("crude")) return 0xFF3B2E25;
        if (path.contains("biomass")) return 0xFF5E7A2E;
        return 0xFF8A8F94;
    }

    // ---- the record strip --------------------------------------------------------------------------------------------

    private void record(GuiGraphics g, float x, float y, float w, float h) {
        FcsDraw.fill(g, x, y, x + w, y + h, 0xFFF7F4E8);
        for (int k = 1; k < 4; k++) FcsDraw.line(g, x, y + h * k / 4, x + w, y + h * k / 4, 0.3F, GRID);
        int n = EngineGovernor.SAMPLES, head = menu.recordHead.get();
        int[] load = Recorder.unpack(menu.record::get, n, 0), egt = Recorder.unpack(menu.record::get, n, 1);
        float[] pl = null, pe = null;
        for (int k = 0; k < n; k++) {
            int i = (head + k) % n;
            if (load[i] == 0) { pl = pe = null; continue; }
            float px = x + w * k / (n - 1);
            float[] ql = {px, y + h - h * (load[i] - 1) / 254F}, qe = {px, y + h - h * (egt[i] - 1) / 254F};
            if (pl != null) {
                FcsDraw.line(g, pe[0], pe[1], qe[0], qe[1], 0.7F, RUST);
                FcsDraw.line(g, pl[0], pl[1], ql[0], ql[1], 0.7F, BLUE);
            }
            pl = ql; pe = qe;
        }
    }

    // ---- readings ----------------------------------------------------------------------------------------------------

    private static String f1(double v) { return String.format(Locale.ROOT, "%.1f", v); }

    @Override
    protected void readings() {
        Component fuel = menu.fuel.empty() ? Component.translatable(K + "no_fuel") : menu.fuel.name();
        boolean stopped = menu.state.get() <= EngineGovernor.STOPPED_FUEL;   // no efficiency to show while stopped
        line(0, fuel.copy().append(String.format(Locale.ROOT, " %,d / %,d mB", menu.fuel.amount(), menu.fuel.capacity())), SiGuiTheme.INK);
        line(1, Component.translatable(K + "use", String.format(Locale.ROOT, "%.2f", menu.fuelFlow.get() / 1000.0)).append(" · ")
            .append(Component.translatable(K + "fuel_line", stopped ? "—" : Math.round(menu.efficiency.get() / 10.0) + "%", stopped ? "—" : f1(menu.euPerMb.get() / 10.0))), SiGuiTheme.DIM);
        String state; int colour;
        switch (menu.state.get()) {
            case EngineGovernor.STOPPED_FULL -> { state = "state.stopped_full"; colour = BLUE; }
            case EngineGovernor.STOPPED_FUEL -> { state = "state.stopped_fuel"; colour = SiGuiTheme.DIM; }
            case EngineGovernor.WARMING -> { state = "state.warming"; colour = SiGuiTheme.WARN; }
            case EngineGovernor.LOW_LOAD -> { state = "state.low_load"; colour = SiGuiTheme.WARN; }
            default -> { state = "state.running"; colour = GREEN; }
        }
        // 0.1.11.145: the output leads, the state beside it
        headline(Component.literal(f1(menu.output.get() / 100.0) + " EU/t"), Component.translatable(K + state), colour & 0xFFFFFF);
    }

    /** 0.1.11.181: the gauges' figures (they were written beside the gauges), then what the drawing shows. */
    private List<Component> engineTip() {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(String.format(Locale.ROOT, "%d rpm · ", menu.rpm.get())).append(Component.translatable(K + "load", Quantity.percent(load0())))
            .append(" · ").append(Component.translatable(K + "egt_value", Math.round(EngineGovernor.exhaust(load0(), coolant(), firing()))))
            .append(" · ").append(Component.translatable(K + "coolant", String.format(Locale.ROOT, "%.0f", coolant()))));
        // EXPLAIN_TIP_HIDDEN (0.1.11.182): only the gauges' figures; the drawing's how-it-works lines are hidden for now
        // lines.add(Component.translatable(K + "tip.1"));
        // lines.add(Component.translatable(K + "tip.2"));
        return lines;
    }

}
