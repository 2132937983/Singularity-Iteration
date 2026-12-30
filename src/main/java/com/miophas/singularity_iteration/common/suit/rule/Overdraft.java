// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit.rule;

/**
 * Paying more than there is (0.1.11.447). An action that the suit cannot pay is not refused without a way out: the first press
 * warns, a second press of the same action within {@link #WINDOW} ticks fires it and the suit pays with an overheat or a
 * decoherence. One instance per wearer.
 */
public final class Overdraft {
    /** Ticks in which the second press counts. */
    public static final int WINDOW = 20;

    public enum Verdict { PAY, WARN, OVERDRAW }

    private String armed = "";
    private long at = Long.MIN_VALUE / 2;

    /** @param allowed false when this action cannot run on credit (a toggle would fall at once) */
    public Verdict press(String action, boolean affordable, boolean allowed, long now) {
        if (affordable) { armed = ""; return Verdict.PAY; }
        if (allowed && armed.equals(action) && now - at >= 0 && now - at <= WINDOW) {
            armed = "";
            return Verdict.OVERDRAW;
        }
        armed = allowed ? action : "";
        at = now;
        return Verdict.WARN;
    }

    /** The wearer said beforehand that it may cost more than there is: the next press of {@code action} counts as the second one. */
    public void arm(String action, long now) {
        armed = action;
        at = now;
    }

    /** True when the coherence pays {@code cost} and something stays: a core at 0 decoheres, so the last point is a debt already. */
    public static boolean covers(float held, float cost) { return cost <= 0 || held - cost > 0.001F; }

    /** Ticks of the lock after an overdraft: the base, and two for each point that was missing. Waiting is always cheaper. */
    public static int lock(int base, float missing) { return base + Math.max(0, Math.round(missing * 2)); }
}
