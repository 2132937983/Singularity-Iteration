// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.runtime.machine.RunReport;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.455 (PROJECT DYNAMO): the running figures of a machine, the same in every window: a power meter (what it gets of what it
 * could use, or what it sends of what it can make), the ember line of its continuous work under it, one line with the time left
 * and the energy of an operation, and everything else in the tooltip of the meter. All of it is the server's {@link RunReport}.
 */
public final class RunPanel {
    private RunPanel() { }

    private static final String K = "gui.mio_icif.run.";
    public static final int H = 9;
    private static final int TRACK = 0xFF4A4E52, DARK = 0xFF6A6F74, LIT = 0xFFE3A634, LIT_TOP = 0xFFF7D079, HELD = 0xFFC46A2A, HELD_TOP = 0xFFE89A5A, EMBER = 0xFFD2481E, ASH = 0xFF5C4038;

    /** The share that the meter shows: what a machine gets, what a source sends of what it can make. */
    public static double share(RunReport run) {
        return Math.clamp(switch (run.kind()) {
            case USES -> run.load();
            case MAKES -> run.rated() > 0 ? run.power() / run.rated() : 0;
            case STORES -> run.progress();
        }, 0, 1);
    }

    /**
     * The meter at (x, y), {@code w} wide with its figures at the right end.
     *
     * @param shown the smoothed share (it glides between two answers of the server), negative before the first answer
     */
    public static void meter(GuiGraphics g, Font font, int x, int y, int w, double shown, double warm, @Nullable RunReport run) {
        meter(g, font, x, y, w, shown, warm, run == null ? null : figures(run), run != null && run.limited());
    }

    /** The meter with any figures; {@code held}: it turns to the warning colour, the supply holds the machine back. */
    public static void meter(GuiGraphics g, Font font, int x, int y, int w, double shown, double warm, @Nullable Component figures, boolean held) {
        int text = figures == null ? 0 : font.width(figures) + 5, bar = (w - text) / 4 * 4 + 1;
        g.fill(x, y, x + bar, y + H - 1, VanillaFrame.SLOT_DARK);
        g.fill(x + 1, y + 1, x + bar, y + H, VanillaFrame.LIGHT);
        g.fill(x + 1, y + 1, x + bar - 1, y + H - 1, TRACK);
        int cells = (bar - 1) / 4, on = (int) Math.round(cells * Math.max(0, shown));
        for (int k = 0; k < cells; k++) {
            int cx = x + 1 + k * 4;
            g.fill(cx, y + 1, cx + 3, y + 6, k < on ? held ? HELD : LIT : DARK);
            if (k < on) g.fill(cx, y + 1, cx + 3, y + 2, held ? HELD_TOP : LIT_TOP);
        }
        int glow = (int) Math.round((bar - 2) * Math.clamp(warm, 0, 1));
        g.fill(x + 1, y + 7, x + bar - 1, y + 8, ASH);
        if (glow > 0) g.fill(x + 1, y + 7, x + 1 + glow, y + 8, EMBER);
        if (figures != null) g.drawString(font, figures, x + w - font.width(figures), y, held ? SiGuiTheme.WARN & 0xFFFFFF : ReadoutPanel.TEXT, false);
    }

    private static String power(double eu) { return eu >= 10_000 ? Quantity.compact(eu) : Quantity.exact(eu, eu < 100 && eu != Math.rint(eu) ? 1 : 0); }

    /** "72 / 100 EU/t": what a machine gets, what a source makes, what a store gains or loses, of its rating. */
    public static Component figures(RunReport run) {
        double net = run.power() - run.delivered();
        String now = run.kind() != RunReport.Kind.STORES ? power(run.power()) : (net > 0.005 ? "+" : net < -0.005 ? "-" : "") + power(Math.abs(net));
        return Component.translatable(K + "power", now, power(run.rated()));
    }

    /** "12.4 s left · 600 EU each · 41 / min", what of it there is and fits in {@code w}; null for nothing. */
    public static @Nullable Component line(RunReport run, Font font, int w) {
        List<String> parts = new ArrayList<>();
        if (run.secondsLeft() >= 0) parts.add(Component.translatable(K + (run.kind() == RunReport.Kind.USES ? "left" : run.kind() == RunReport.Kind.MAKES ? "fuel" : run.power() >= run.delivered() ? "until_full" : "until_empty"),
            Quantity.duration(run.secondsLeft())).getString());
        if (run.kind() == RunReport.Kind.USES && run.perOperation() > 0) parts.add(Component.translatable(K + "each", power(run.perOperation())).getString());
        if (run.kind() == RunReport.Kind.USES && run.perMinute() > 0) parts.add(Component.translatable(K + "rate", Quantity.exact(run.perMinute(), run.perMinute() < 10 ? 1 : 0)).getString());
        while (parts.size() > 1 && font.width(String.join(" · ", parts)) > w) parts.removeLast();
        return parts.isEmpty() ? null : Component.literal(String.join(" · ", parts));
    }

    /** All in one line for a reading without a window: "72 / 100 EU/t · 12.4 s left · 600 EU each"; null while it stands. */
    public static @Nullable Component brief(RunReport run, Font font) {
        if (run.power() < 0.005 && run.delivered() < 0.005) return null;
        var line = line(run, font, Integer.MAX_VALUE);
        var out = figures(run).copy();
        return line == null ? out : out.append(" · ").append(line);
    }

    /** The third level: every figure of the report with its name, the limit that the server gives on top. */
    public static List<Component> details(RunReport run, @Nullable Component limit) {
        List<Component> out = new ArrayList<>();
        boolean uses = run.kind() == RunReport.Kind.USES, makes = run.kind() == RunReport.Kind.MAKES;
        if (!uses || run.rated() > 0) out.add(row(uses ? "load" : makes ? "output" : "fill", Quantity.percent(share(run))));
        if (run.rated() > 0) out.add(row(uses ? "input" : makes ? "made" : "net", uses || makes ? power(run.power()) + " EU/t" : Quantity.signed(run.power() - run.delivered()) + " EU/t"));
        if (run.rated() > 0) out.add(row("rated", power(run.rated()) + " EU/t"));
        if (makes) out.add(row("delivered", power(run.delivered()) + " EU/t"));
        if (limit != null) out.add(Component.translatable(K + "limit", limit).withStyle(ChatFormatting.GOLD));
        if (run.secondsLeft() >= 0) out.add(row(uses ? "time" : makes ? "fuel_time" : run.power() >= run.delivered() ? "full_time" : "empty_time", Quantity.duration(run.secondsLeft())));
        if (uses && run.perOperation() > 0) out.add(row("per_operation", Quantity.exact(run.perOperation(), run.perOperation() < 100 ? 1 : 0) + " EU"));
        if (uses && run.perMinute() > 0) out.add(row("per_minute", Quantity.exact(run.perMinute(), run.perMinute() < 100 ? 1 : 0)));
        if (run.momentum() > 0.004) {
            out.add(row("momentum", "+" + Quantity.finePercent(run.bonus(), 1) + " / +" + Quantity.percent(run.bonus() / run.momentum())));
            out.add(Component.translatable(K + "momentum.more").withStyle(ChatFormatting.DARK_GRAY));
        }
        if (run.operations() > 0) out.add(row("operations", Quantity.compact(run.operations())));
        if (run.total() > 0) out.add(row("total", Quantity.compact(run.total()) + " EU"));
        return out;
    }

    private static Component row(String key, String value) {
        return Component.translatable(K + "row", Component.translatable(K + key), Component.literal(value).withStyle(ChatFormatting.WHITE)).withStyle(ChatFormatting.GRAY);
    }
}
