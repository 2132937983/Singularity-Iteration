// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.energy;

import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Unit;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** 0.1.11.482: the words of a {@link MachineProblem}, without colours, for both sides: the machine windows, Jade and the lattice view say the same. */
public final class ProblemWords {
    private ProblemWords() {}

    private static final String K = "gui.mio_icif.why.";

    private static String key(Cause cause) { return K + cause.name().toLowerCase(Locale.ROOT); }

    /** "Output full" */
    public static MutableComponent title(Cause cause) { return Component.translatable(key(cause)); }

    /** What to do about it. */
    public static MutableComponent hint(Cause cause) { return Component.translatable(key(cause) + ".hint"); }

    /** "Not enough fluid: Water · 200 / 1,000 mB" */
    public static MutableComponent line(MachineProblem p) {
        MutableComponent text = p.named() ? Component.translatable(K + "about", title(p.cause()), p.about()) : title(p.cause());
        String amount = amount(p);
        return amount.isEmpty() ? text : text.append(" · " + amount);
    }

    /** "200 / 1,000 mB"; empty when the problem has no numbers. */
    public static String amount(MachineProblem p) {
        if (p.need() <= 0 && p.unit() != Unit.PERCENT) return "";
        return switch (p.unit()) {
            case SECONDS -> Quantity.duration(p.need() - p.have());
            case PERCENT -> Quantity.percent(p.need() > 0 ? p.have() / p.need() : p.have());
            default -> Quantity.exact(p.have(), decimals(p.have())) + " / " + Quantity.exact(p.need(), decimals(p.need())) + unit(p.unit());
        };
    }

    private static int decimals(double v) { return Math.abs(v) < 100 && v != Math.rint(v) ? 1 : 0; }

    private static String unit(Unit unit) {
        return switch (unit) {
            case NONE, ITEMS, SECONDS, PERCENT -> "";
            case MILLIBUCKETS -> " mB";
            case MILLIBUCKETS_PER_TICK -> " mB/t";
            case EU -> " EU";
            case EU_PER_TICK -> " EU/t";
            case HU -> " HU";
            case HU_PER_TICK -> " HU/t";
            case KU -> " KU";
            case KU_PER_TICK -> " KU/t";
            case CELSIUS -> " °C";
            case BLOCKS -> " m";
            case BAR -> " bar";
        };
    }
}
