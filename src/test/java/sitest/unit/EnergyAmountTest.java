package sitest.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import java.math.BigInteger;
import org.junit.jupiter.api.Test;

/** Exact EU balances with a fraction below one EU (whole + 52 fraction bits). */
class EnergyAmountTest {
    private static final long HALF = EnergyAmount.UNITS / 2;

    @Test
    void fractionsCarryIntoWholeEu() {
        EnergyAmount half = new EnergyAmount(0, HALF);
        assertEquals(EnergyAmount.of(1), half.add(half));
        assertEquals(new EnergyAmount(2, HALF), EnergyAmount.of(3).subtract(half));
    }

    @Test
    void fromDoubleRoundsToTheNearestUnit() {
        assertEquals(new EnergyAmount(1, HALF), EnergyAmount.fromDouble(1.5));
        assertEquals(EnergyAmount.of(1), EnergyAmount.fromDouble(Math.nextDown(1.0)));
        assertEquals(1.25, EnergyAmount.fromDouble(1.25).toDouble());
    }

    @Test
    void roomBelowNeverGoesNegative() {
        assertEquals(EnergyAmount.ZERO, EnergyAmount.of(10).roomBelow(5));
        assertEquals(new EnergyAmount(4, HALF), new EnergyAmount(5, HALF).roomBelow(10));
    }

    @Test
    void unitsRoundTrip() {
        EnergyAmount a = new EnergyAmount(123_456_789L, 987_654_321L);
        BigInteger u = a.units();
        assertEquals(a, EnergyAmount.fromUnits(u));
        assertTrue(a.compareTo(EnergyAmount.of(123_456_790L)) < 0);
    }

    @Test
    void invalidBalancesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new EnergyAmount(-1, 0));
        assertThrows(IllegalArgumentException.class, () -> new EnergyAmount(0, EnergyAmount.UNITS));
        assertThrows(IllegalArgumentException.class, () -> EnergyAmount.of(1).subtract(EnergyAmount.of(2)));
        assertThrows(IllegalArgumentException.class, () -> EnergyAmount.fromDouble(Double.NaN));
        assertThrows(ArithmeticException.class, () -> EnergyAmount.of(Long.MAX_VALUE).add(EnergyAmount.of(1)));
    }
}
