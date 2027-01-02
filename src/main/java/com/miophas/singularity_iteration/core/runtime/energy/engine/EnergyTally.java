// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy.engine;

/**
 * 0.1.11.399: an exact signed sum of {@link EnergyAmount}s in three primitive fields (a 128-bit whole part and the binary
 * fraction). It replaces the BigInteger sums of the energy transactions: the same exact result without one object per term.
 * The fraction is kept in {@code [0, UNITS)}, so equal sums always have equal fields.
 */
public final class EnergyTally {
    private long high, low, fraction;

    public EnergyTally add(EnergyAmount amount) {
        long whole = amount.whole();
        fraction += amount.fraction();
        if (fraction >= EnergyAmount.UNITS) { fraction -= EnergyAmount.UNITS; if (++low == 0) high++; }
        low += whole;
        if (Long.compareUnsigned(low, whole) < 0) high++;
        return this;
    }

    public EnergyTally subtract(EnergyAmount amount) {
        long whole = amount.whole();
        fraction -= amount.fraction();
        if (fraction < 0) { fraction += EnergyAmount.UNITS; if (low-- == 0) high--; }
        if (Long.compareUnsigned(low, whole) < 0) high--;
        low -= whole;
        return this;
    }

    public boolean isZero() { return (high | low | fraction) == 0; }
    /** Whether the sum is exactly {@code amount}. */
    public boolean is(EnergyAmount amount) { return high == 0 && low == amount.whole() && fraction == amount.fraction(); }
    /** 0.1.11.481: the sum as an amount, or {@link EnergyAmount#MAX} when it is larger: to show a total that only grows. */
    public EnergyAmount toAmountCapped() { return high > 0 || high == 0 && low < 0 ? EnergyAmount.MAX : toAmount(); }
    /** The sum as an amount; throws when it is negative or beyond the range of one balance. */
    public EnergyAmount toAmount() {
        if (high != 0 || low < 0) throw new ArithmeticException("Energy sum outside the range of one balance");
        return low == 0 && fraction == 0 ? EnergyAmount.ZERO : new EnergyAmount(low, fraction);
    }
}
