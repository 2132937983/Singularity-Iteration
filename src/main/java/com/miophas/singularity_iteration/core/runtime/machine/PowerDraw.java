// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.machine;

/**
 * 0.1.11.455 (PROJECT DYNAMO): what a machine takes in one working tick, and how much work that pays for.
 *
 * <p>The rule is one line: <b>work follows the energy that was paid</b>. A machine that wants {@code need} EU for a full tick
 * and pays {@code p} does {@code p / need} of a tick's work. So an operation costs the same energy at every speed, a change
 * of the supply neither gives nor takes work, and every EU in the buffer is worth the same.
 *
 * <p>With enough energy it pays the full tick. Once the buffer held less than a tick, the machine runs by its supply: it pays
 * a quarter of what is stored, so with a steady supply {@code s} the buffer settles at {@code 4 s} and the machine takes
 * exactly {@code s} a tick, without standing and starting. It leaves that mode when the buffer holds four full ticks.
 */
public final class PowerDraw {
    /** Full ticks in the buffer that end the slow run, and the share of the buffer that a slow tick takes (1 / CUSHION). */
    public static final int CUSHION = 4;

    private boolean scarce;
    private double share = 1;

    /** The EU to pay now (0: nothing there), at most {@code need}; {@link #share} says what it is worth. */
    public long pay(long stored, long need, long capacity) {
        if (need <= 0) { share = 1; return 0; }
        if (stored <= 0) { scarce = true; share = 0; return 0; }
        // A buffer that cannot hold four ticks fills up long before that: half of it counts then.
        double cushion = Math.clamp(capacity / (2.0 * need), 1.0, CUSHION);
        if (stored < need) scarce = true;
        else if (stored >= need * cushion) scarce = false;
        long paid = scarce ? Math.clamp((long) Math.ceil(stored / cushion), 1L, need) : need;
        share = (double) paid / need;
        return paid;
    }

    /** The share of a full tick that the last payment was worth, 0..1. */
    public double share() { return share; }

    /** True while the machine runs by its supply. */
    public boolean scarce() { return scarce; }

    /** The machine stands for another reason than its supply. */
    public void rest() {
        scarce = false;
        share = 1;
    }
}
