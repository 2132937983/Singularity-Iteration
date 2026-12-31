package sitest.unit;

import static org.junit.jupiter.api.Assertions.*;

import com.miophas.singularity_iteration.core.runtime.machine.Momentum;
import com.miophas.singularity_iteration.core.runtime.machine.PowerDraw;
import com.miophas.singularity_iteration.core.runtime.machine.RunMeter;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** 0.1.11.455: the models under every processing machine: what a tick pays, what running on adds, what the meter says. */
class MachineDriveTest {
    /** A machine with a buffer, a supply per tick and the rule "work follows the payment". */
    private static final class Rig {
        final PowerDraw draw = new PowerDraw();
        final long need, capacity;
        long stored, paid, taken;
        double work;
        Rig(long need, long capacity) { this.need = need; this.capacity = capacity; }
        void tick(long supply) {
            long in = Math.min(supply, capacity - stored);
            stored += in;
            taken += in;
            long p = draw.pay(stored, need, capacity);
            assertTrue(p >= 0 && p <= stored && p <= need, "a payment within the store and the need");
            stored -= p;
            paid += p;
            work += p == 0 ? 0 : draw.share();
        }
    }

    @Test void workIsExactlyTheEnergyPaid() {
        Random random = new Random(7);
        for (int run = 0; run < 400; run++) {
            long need = 1 + random.nextInt(run % 3 == 0 ? 4 : 5000);
            Rig rig = new Rig(need, need * (1 + random.nextInt(200)));
            for (int t = 0; t < 2000; t++) rig.tick(random.nextInt(4) == 0 ? 0 : random.nextLong(2 * need + 1));
            assertEquals(rig.taken, rig.paid + rig.stored);
            assertEquals((double) rig.paid / need, rig.work, 1e-6 * rig.work + 1e-6, "no supply pattern makes work out of nothing");
        }
    }

    @Test void aSteadyShortSupplyRunsSteadily() {
        for (long supply : new long[] {1, 7, 25, 72, 99}) {
            Rig rig = new Rig(100, 10_000);
            for (int t = 0; t < 200; t++) rig.tick(supply);
            for (int t = 0; t < 200; t++) {
                long before = rig.paid;
                rig.tick(supply);
                assertTrue(Math.abs(rig.paid - before - supply) <= 1, "it takes what comes: " + supply);
            }
            assertTrue(rig.draw.scarce());
        }
    }

    @Test void aFullSupplyEndsTheSlowRun() {
        Rig rig = new Rig(100, 10_000);
        for (int t = 0; t < 100; t++) rig.tick(40);
        assertTrue(rig.draw.scarce());
        for (int t = 0; t < 100; t++) rig.tick(110);
        assertFalse(rig.draw.scarce());
        long before = rig.paid;
        rig.tick(110);
        assertEquals(100, rig.paid - before);
    }

    @Test void aSmallBufferStillReachesFullPower() {
        for (long capacity : new long[] {100, 130, 200, 390, 800}) {
            Rig rig = new Rig(100, capacity);
            for (int t = 0; t < 40; t++) rig.tick(30);
            for (int t = 0; t < 60; t++) rig.tick(1000);
            long before = rig.paid;
            for (int t = 0; t < 10; t++) rig.tick(1000);
            assertEquals(1000, rig.paid - before, "capacity " + capacity);
        }
    }

    @Test void theLastEuFinishes() {
        Rig rig = new Rig(100, 10_000);
        for (int t = 0; t < 10; t++) rig.tick(33);
        for (int t = 0; t < 100; t++) rig.tick(0);
        assertEquals(0, rig.stored, "nothing stays behind in a machine without a supply");
        rig.tick(0);
        assertEquals(0, rig.draw.share());
    }

    @Test void momentumOnlyAdds() {
        Momentum m = new Momentum();
        assertEquals(0, m.bonus(0));
        long t = 0;
        for (; t < 900; t++) m.work(t, 1);
        assertTrue(m.at(t) > 0.94 && m.at(t) <= 1, "95 % after 45 s: " + m.at(t));
        double top = m.at(t);
        assertEquals(top * Math.exp(-1200 / Momentum.FADE), m.at(t + 1200), 1e-3);
        assertEquals(0, m.at(t + 1_000_000));
        for (double share : new double[] {0, 0.3, 1, 5, -2}) for (int i = 0; i < 5000; i++) {
            m.work(t++, share);
            assertTrue(m.bonus(t) >= 0 && m.bonus(t) <= Momentum.MAX_BONUS);
        }
    }

    @Test void momentumSurvivesASaveAndBadData() {
        Momentum a = new Momentum(), b = new Momentum();
        for (long t = 100; t < 500; t++) a.work(t, 1);
        b.restore(a.value(), a.time());
        assertEquals(a.at(1500), b.at(1500), 1e-12);
        b.restore(Double.NaN, 5);
        assertEquals(0, b.at(10));
        b.restore(9, 5);
        assertTrue(b.at(6) <= 1);
        b.restore(0.5, 1000);
        assertEquals(0.5, b.at(10), "a clock that was set back does not cool or heat");
    }

    @Test void theMeterCountsEveryEu() {
        RunMeter meter = new RunMeter();
        long t = 1000;
        for (int i = 0; i < 400; i++, t++) { meter.energy(t, 72); meter.work(t, 0.72); }
        assertEquals(72, meter.power(t), 1e-9);
        assertEquals(0.72, meter.load(t), 1e-9);
        assertEquals(400 * 72, meter.total(), 1e-6);
        byte[] history = meter.history(t);
        assertEquals(RunMeter.HISTORY, history.length);
        assertEquals(72, history[history.length - 1]);
        t += 20 * 30;
        assertEquals(0, meter.power(t));
        byte[] later = meter.history(t);
        assertEquals(0, later[later.length - 1]);
        assertTrue(java.util.stream.IntStream.range(0, later.length).anyMatch(i -> later[i] == 72), "the run is still in the history");
        assertEquals(0, new RunMeter().history(5).length, "a machine that never ran keeps no history");
    }

    @Test void theMeterSpeaksInTheFirstSecond() {
        RunMeter meter = new RunMeter();
        meter.energy(2000, 50);
        meter.work(2000, 1);
        assertEquals(50, meter.power(2000), 1e-9);
        assertEquals(1, meter.load(2000), 1e-9);
    }
}
