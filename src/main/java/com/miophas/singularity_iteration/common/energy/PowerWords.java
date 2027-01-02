// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.energy;

import com.miophas.singularity_iteration.common.util.Quantity;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jetbrains.annotations.Nullable;

/** 0.1.11.482: the words of a {@link PowerDiagnosis.Result}, without colours, for both sides. */
public final class PowerWords {
    private PowerWords() {}

    private static final String K = "gui.mio_icif.power.";

    /** The one-line answer ("Not enough power", "Line open: breaker tripped"). */
    public static MutableComponent headline(PowerDiagnosis.Result r) {
        String key = K + "reason." + r.reason().name().toLowerCase(Locale.ROOT);
        if (r.reason() == PowerDiagnosis.Reason.LINE_OPEN) return Component.translatable(key, Component.translatable(K + "open." + r.detail()));
        return Component.translatable(key);
    }

    /** The headline with the numbers when they say something ("Not enough power · 2.1 / 6 EU/t"). */
    public static MutableComponent line(PowerDiagnosis.Result r) {
        MutableComponent c = headline(r);
        if (r.reason().severity == PowerDiagnosis.Severity.SHORT && r.reason() != PowerDiagnosis.Reason.SOURCES_IDLE && r.wanted() > 0)
            c = c.copy().append(" · " + eu(r.got()) + " / " + eu(r.wanted()) + " EU/t");
        return c;
    }

    /** What to do about it, or null when nothing is wrong. */
    public static @Nullable Component hint(PowerDiagnosis.Result r) {
        var reason = r.reason();
        String hint = switch (reason) {
            case OK -> null;
            case LINE_OPEN -> "hint.line_open." + r.detail();
            case SOURCES_IDLE -> r.off() > 0 ? "hint.sources_off" : "hint.sources_idle";
            default -> "hint." + reason.name().toLowerCase(Locale.ROOT);
        };
        if (hint == null) return null;
        return reason == PowerDiagnosis.Reason.OUTRANKED
                ? Component.translatable(K + hint, Component.translatable("gui.mio_icif.grid_panel.priority." + Math.max(0, Math.min(2, r.detail()))))
                : Component.translatable(K + hint);
    }

    /** EU/t with one decimal below 100, whole above. */
    public static String eu(double v) {
        return Quantity.exact(Math.max(0, v), v < 100 ? 1 : 0);
    }
}
