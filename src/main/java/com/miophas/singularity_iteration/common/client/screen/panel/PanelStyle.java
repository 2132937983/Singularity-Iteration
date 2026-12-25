// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen.panel;

import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.client.screen.DspUi;
import java.util.Locale;

/**
 * 0.1.10.33: the colours and number formats of the data panels without any Minecraft type (moved out of {@link PanelCharts},
 * which keeps its methods), so that the exchange panel's pages ({@link FuturePanel}) run in the offline layout harness.
 */
public final class PanelStyle {
    private PanelStyle() {}

    /** 0.1.11.398: the colours of a dark screen ({@link DspUi}); {@code ShellUi} draws them as ink where they lie on the light shell. */
    public static final int TEXT = DspUi.TEXT, DIM = DspUi.TEXT_DIM, ACCENT = DspUi.CYAN, WARN = DspUi.ORANGE, GOOD = DspUi.GREEN, BAD = DspUi.RED,
        PANEL_LINE = DspUi.FRAME;
    public static boolean colourBlind;

    /** The colours of a rising and a falling price (charts and market prices; a state is {@link #GOOD} or {@link #BAD}). */
    public static int up() { return colourBlind ? 0xFF4F8DFF : 0xFF2EC4A6; }

    public static int down() { return colourBlind ? 0xFFFF9F43 : 0xFFFF6B6B; }

    /** A price or an amount: in full below ten million, then the short form ({@link Quantity#compact(long)}). */
    public static String number(long value) { return Quantity.compact(value, 10_000_000L); }

    /** +1.2 % from permille. */
    public static String percent(int permille) {
        return String.format(Locale.ROOT, "%+.1f%%", permille / 10.0);
    }

    /** The scale of candles and their overlays: {min, max}. */
    public static long[] scale(long[] low, long[] high, long overlayLow, long overlayHigh) {
        long min = Long.MAX_VALUE, max = Long.MIN_VALUE;
        for (int i = 0; i < low.length; i++) { min = Math.min(min, low[i]); max = Math.max(max, high[i]); }
        if (overlayLow > 0) min = Math.min(min, overlayLow);
        if (overlayHigh > 0) max = Math.max(max, overlayHigh);
        if (low.length == 0) { min = 0; max = 1; }
        if (max == min) { max++; min = Math.max(0, min - 1); }
        return new long[] {min, max};
    }
}
