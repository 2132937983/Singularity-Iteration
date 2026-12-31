// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.machine;

/**
 * 0.1.11.455 (PROJECT DYNAMO): what a machine does now, in numbers. The machine makes it from its {@link RunMeter} and its own
 * rules; its window, Jade, the EU meter and the energy terminal only show it, so they cannot tell different stories.
 *
 * @param kind        what the numbers mean
 * @param rated       EU/t at full load (upgrades and overclock included); a store: the most it gives
 * @param power       EU/t that really went in (a user, a store) or were really made (a maker), the mean of the last second
 * @param load        share of the rated work, 1 = full
 * @param progress    share of the operation done, -1 without one
 * @param secondsLeft a user: until this operation is done; a maker: until its fuel is used up; a store: until it is empty or full;
 *                    -1 when that has no end or nobody knows
 * @param perOperation EU of one operation as it runs now, 0 without operations
 * @param perMinute   operations a minute as it runs now
 * @param momentum    how far it has run up, 0 .. 1, -1 for a machine that does not
 * @param bonus       what that adds to its work now (0.25 = a quarter more for the same power)
 * @param operations  operations done since it was placed (counted since 0.1.11.455)
 * @param total       EU used or made since it was placed; a maker, a store: since its chunk was loaded
 * @param delivered   EU/t that went out into the grid (a maker, a store), the mean of the last second
 * @param history     the load of the last two minutes, one value a second, the oldest first, {@link RunMeter#STEPS} = full (unsigned)
 */
public record RunReport(Kind kind, double rated, double power, double load, double progress, double secondsLeft, double perOperation,
                        double perMinute, double momentum, double bonus, long operations, double total, double delivered, boolean limited, byte[] history) {
    public enum Kind { USES, MAKES, STORES }

    /** A report of something that its supply does not hold back. */
    public RunReport(Kind kind, double rated, double power, double load, double progress, double secondsLeft, double perOperation,
                     double perMinute, double momentum, double bonus, long operations, double total, double delivered, byte[] history) {
        this(kind, rated, power, load, progress, secondsLeft, perOperation, perMinute, momentum, bonus, operations, total, delivered, false, history);
    }

    /** A source makes more than this share of what it can: it is not held back. */
    public static final double FULL = 0.97;

    /** True when a maker sends less than it could because nothing takes more. */
    public boolean unwanted(boolean storeFull) { return kind == Kind.MAKES && storeFull && delivered < rated * FULL; }

    /** A user of energy that runs {@code opsPerTick} operations a tick at full load. */
    public static RunReport user(double rated, double power, double load, double progress, double opsPerTick, double momentum, double bonus,
                                 RunMeter meter, long now) {
        return user(rated, power, load, progress, opsPerTick, momentum, bonus, false, meter, now);
    }

    /** @param limited the supply, and nothing else, holds it below its rated speed */
    public static RunReport user(double rated, double power, double load, double progress, double opsPerTick, double momentum, double bonus,
                                 boolean limited, RunMeter meter, long now) {
        double left = progress >= 0 && opsPerTick > 0 && load > 0 ? (1 - Math.min(1, progress)) / (opsPerTick * load) / 20 : -1;
        return new RunReport(Kind.USES, rated, power, load, progress, left, opsPerTick > 0 ? rated / opsPerTick : 0,
            opsPerTick * load * 1200, momentum, bonus, meter.operations(), meter.total(), 0, limited, meter.history(now));
    }
}
