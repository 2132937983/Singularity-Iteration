// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.exchange;

/**
 * 0.1.10.21 (futures M5): price and payoff of the futures contracts that the machine sells. Pure.
 *
 * <ul>
 *   <li><b>Fair forward price</b> ({@link #fairForward}): the market price after {@code days} that the mean reversion
 *       alone predicts (each day the distance to the base price shrinks by the regression factor: 0.15 above the base,
 *       0.225 below). It is only a reference: the contracts are priced by {@link FuturesPricer}, which simulates the
 *       whole price model (rounding, events); the forward alone left one side a positive expectation.</li>
 *   <li><b>Spread</b> ({@link #contractPrice}): a long contract opens at the break-even price plus half the spread, a
 *       short at minus half.</li>
 *   <li><b>Payoff</b> (cash settlement at the market price of the expiry day): long {@code (S - F) x n}, short
 *       {@code (F - S) x n}, both capped at {@code F x n} either way. The collateral is {@code F x n}: a contract can
 *       never lose more than its collateral, and the market never pays more than one collateral of profit, so a
 *       contract cannot default and the coins it can create are bounded.</li>
 * </ul>
 */
public final class Forwards {
    private Forwards() {}

    public static final double REGRESSION_ABOVE = 0.15, REGRESSION_BELOW = 0.225;

    /** Collateral of a contract: price x quantity. */
    public static long collateral(long price, int quantity) {
        return Math.multiplyExact(price, (long) quantity);
    }

    /** What the holder gets back at expiry: collateral + payoff, between 0 and twice the collateral. */
    public static long settlement(boolean isLong, long price, int quantity, long settlePrice) {
        long collateral = collateral(price, quantity);
        long payoff = (isLong ? settlePrice - price : price - settlePrice) * quantity;
        payoff = Math.max(-collateral, Math.min(collateral, payoff));
        return collateral + payoff;
    }
}
