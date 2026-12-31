package com.miophas.singularity_iteration.core.runtime.machine;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Random;
import org.junit.jupiter.api.Test;

/** 0.1.11.455: the figures of a report must agree with each other and with what the machine paid. */
class RunReportTest {
    @Test void theFiguresOfAUserAgree() {
        var random = new Random(455);
        for (int i = 0; i < 2000; i++) {
            double rated = 1 + random.nextInt(4000), load = 0.05 + 1.45 * random.nextDouble(), ops = Math.pow(2, random.nextInt(12) - 9), progress = random.nextDouble();
            var r = RunReport.user(rated, rated * load, load, progress, ops, 0.5, 0.125, new RunMeter(), 0);
            assertEquals(r.power() * 1200, r.perMinute() * r.perOperation(), 1e-6 * r.power() * 1200, "EU a minute = operations a minute x EU of one");
            assertEquals((1 - progress) * 60 / r.perMinute(), r.secondsLeft(), 1e-6 * r.secondsLeft() + 1e-12, "the time left is that share of one operation");
        }
    }

    @Test void whatHasNoEndSaysSo() {
        assertEquals(-1, RunReport.user(10, 0, 0, 0.5, 0.01, 0, 0, new RunMeter(), 0).secondsLeft(), "no power, no end");
        assertEquals(-1, RunReport.user(10, 10, 1, -1, 0.01, 0, 0, new RunMeter(), 0).secondsLeft(), "no operation");
        var none = RunReport.user(10, 10, 1, 0.5, 0, 0, 0, new RunMeter(), 0);
        assertEquals(-1, none.secondsLeft());
        assertEquals(0, none.perOperation());
        assertEquals(0, RunReport.user(10, 10, 1, 1.4, 0.01, 0, 0, new RunMeter(), 0).secondsLeft(), "past the end is the end");
    }

    /** Whatever the supply does: never more than is there, never more than is wanted, and the work is the EU that was paid. */
    @Test void anySupplyIsPaidForExactly() {
        var random = new Random(9051);
        for (int run = 0; run < 400; run++) {
            long need = 1 + random.nextInt(600), capacity = need * (1 + random.nextInt(40)), stored = random.nextLong(capacity + 1);
            int mode = random.nextInt(4);
            var draw = new PowerDraw();
            long given = stored, used = 0;
            double work = 0;
            for (int t = 0; t < 1500; t++) {
                long in = switch (mode) {
                    case 0 -> random.nextInt((int) Math.min(need * 2, 1000) + 1);
                    case 1 -> t % 40 < 20 ? need : 0;             // switched on and off
                    case 2 -> t % 97 == 0 ? capacity : 0;         // one packet now and then
                    default -> need / 3;
                };
                in = Math.min(in, capacity - stored);
                stored += in;
                given += in;
                long paid = draw.pay(stored, need, capacity);
                assertTrue(paid >= 0 && paid <= need && paid <= stored, "paid " + paid + " of " + stored + " for " + need);
                stored -= paid;
                used += paid;
                work += draw.share();
            }
            assertEquals(given, used + stored);
            assertEquals(used / (double) need, work, 1e-6 * (work + 1), "work without energy");
        }
    }

    /** Stopping and starting never gives more than running on. */
    @Test void switchingEarnsNothing() {
        var steady = new Momentum();
        var switched = new Momentum();
        double a = 0, b = 0;
        long worked = 0;
        for (long t = 0; worked < 6000; t++) {
            if (t % 200 >= 100) continue;   // the switched machine stands half of the time
            switched.work(t, 1);
            b += 1 + switched.bonus(t);
            steady.work(worked, 1);
            a += 1 + steady.bonus(worked);
            worked++;
        }
        assertTrue(b < a, b + " against " + a);
        assertTrue(a <= 6000 * (1 + Momentum.MAX_BONUS));
    }
}
