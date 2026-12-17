package sitest.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyTally;
import java.math.BigInteger;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** The primitive energy sum is the BigInteger sum that it replaced (0.1.11.399). */
class EnergyTallyTest {
    @Test
    void equalsTheWideSum() {
        var random = new Random(399);
        for (int round = 0; round < 2000; round++) {
            var tally = new EnergyTally();
            var wide = BigInteger.ZERO;
            for (int i = 0; i < 40; i++) {
                long whole = random.nextInt(4) == 0 ? Long.MAX_VALUE - random.nextInt(3) : random.nextLong() >>> 1 + random.nextInt(62);
                long fraction = random.nextInt(3) == 0 ? EnergyAmount.UNITS - 1 : random.nextLong() >>> 12;
                var amount = new EnergyAmount(whole, fraction);
                if (random.nextBoolean()) { tally.add(amount); wide = wide.add(amount.units()); }
                else { tally.subtract(amount); wide = wide.subtract(amount.units()); }
                assertEquals(wide.signum() == 0, tally.isZero());
                if (wide.signum() >= 0 && wide.shiftRight(EnergyAmount.FRACTION_BITS).bitLength() < 64)
                    assertEquals(EnergyAmount.fromUnits(wide), tally.toAmount());
                else assertThrows(ArithmeticException.class, tally::toAmount);
            }
        }
    }

    @Test
    void comesBackToZero() {
        var tally = new EnergyTally();
        var big = new EnergyAmount(Long.MAX_VALUE, EnergyAmount.UNITS - 1);
        for (int i = 0; i < 5; i++) tally.add(big);
        for (int i = 0; i < 5; i++) tally.subtract(big);
        assertTrue(tally.isZero() && tally.is(EnergyAmount.ZERO));
    }
}
