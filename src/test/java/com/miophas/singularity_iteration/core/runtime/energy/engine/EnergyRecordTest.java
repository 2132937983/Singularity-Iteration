// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy.engine;

import java.math.BigInteger;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** 0.1.11.481: a record of what went by never fails, however much it was; a balance still does. */
class EnergyRecordTest {
    private static final BigInteger MOST = EnergyAmount.MAX.units();

    private static EnergyAmount any(Random random) {
        long whole = switch (random.nextInt(4)) { case 0 -> Long.MAX_VALUE - random.nextInt(3); case 1 -> random.nextInt(3); default -> random.nextLong(Long.MAX_VALUE); };
        return new EnergyAmount(whole, random.nextBoolean() ? 0 : random.nextInt(3) == 0 ? EnergyAmount.UNITS - 1 : random.nextLong(EnergyAmount.UNITS));
    }

    @Test
    void aCappedSumIsTheSumOrTheLargestAmount() {
        var random = new Random(1);
        for (int k = 0; k < 200_000; k++) {
            EnergyAmount a = any(random), b = any(random);
            assertEquals(a.units().add(b.units()).min(MOST), a.addCapped(b).units(), a + " + " + b);
        }
        assertThrows(ArithmeticException.class, () -> EnergyAmount.MAX.add(EnergyAmount.of(1)));
    }

    /** The totals of the engine since it started: exact in 128 bits, shown as far as a long goes. */
    @Test
    void aTotalGrowsPastALong() {
        var random = new Random(2);
        var tally = new EnergyTally();
        var exact = BigInteger.ZERO;
        for (int k = 0; k < 5_000; k++) {
            var eu = any(random);
            tally.add(eu); exact = exact.add(eu.units());
            assertEquals(exact.min(MOST), tally.toAmountCapped().units());
        }
        assertThrows(ArithmeticException.class, tally::toAmount);
        assertThrows(ArithmeticException.class, () -> new EnergyTally().subtract(EnergyAmount.of(1)).toAmountCapped(), "less than nothing is an error, not a large amount");
    }
}
