package com.miophas.singularity_iteration.common.energy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_steam_generator;
import org.junit.jupiter.api.Test;

/** 0.1.11.455: the boiler's heat, tick by tick: nothing lost, nothing made, no steam missing while it holds its temperature. */
class BoilerHeatTest {
    private static final double COLD = 20;

    /** A boiler with water, a feed of {@code feed} mB/t at most and a source that offers {@code offer} HU a tick. */
    private static final class Rig {
        double celsius = COLD, bar, hottest;
        long in, water;
        Rig(double bar) { this.bar = bar; }
        double boiling() { return 100 + bar / 220 * 274; }
        double price() { return mio_icif_steam_generator.huPerMb((int) bar); }
        int tick(long offer, int feed, boolean cooler) {
            long hu = Math.min(offer, BoilerHeat.room(celsius, boiling(), price(), feed, 0, cooler));
            var step = BoilerHeat.step(celsius, boiling(), price(), hu, feed);
            celsius = Math.max(COLD, step.celsius());
            hottest = Math.max(hottest, celsius);
            in += hu; water += step.water();
            return step.water();
        }
        Rig run(int ticks, long offer, int feed) { for (int i = 0; i < ticks; i++) tick(offer, feed, false); return this; }
    }

    @Test void coldToBoilingTakesFortyThousand() {
        var rig = new Rig(0);
        while (rig.celsius < 99.99) rig.tick(100, 0, false);
        assertEquals(40_000, rig.in, 200);
    }

    @Test void aStrongSourceGivesFullSteamWithoutAPause() {
        for (int bar : new int[] {0, 60, 150, 221, 300}) for (int feed : new int[] {1, 3}) {
            var rig = new Rig(bar).run(40_000, 1200, feed);
            for (int t = 0; t < 2_000; t++) assertEquals(feed, rig.tick(1200, feed, false), "bar " + bar + ", tick " + t);
            assertTrue(rig.hottest <= rig.boiling() + BoilerHeat.MARGIN + 0.01, "bar " + bar + " reached " + rig.hottest);
            assertTrue(rig.hottest < 500, "it bursts at " + bar + " bar");
        }
    }

    @Test void aWeakSourceGivesExactlyItsHeat() {
        for (int bar : new int[] {0, 100, 221}) for (long offer : new long[] {7, 28, 90, 160}) {
            var rig = new Rig(bar).run(60_000, offer, 0);   // to the margin, dry
            long in = rig.in, water = rig.water;
            double celsius = rig.celsius;
            rig.run(20_000, offer, 50);
            double stored = (rig.celsius - celsius) / BoilerHeat.DEGREES_PER_HU;
            assertEquals(rig.in - in, (rig.water - water) * rig.price() + stored, 1, bar + " bar, " + offer + " HU/t");
            assertEquals(20_000 * offer, rig.in - in, 1200, "it takes all that is offered");
        }
    }

    @Test void aDryBoilerWaits() {
        var rig = new Rig(0).run(20_000, 1200, 0);
        assertEquals(120, rig.celsius, 0.01);
    }

    @Test void lowerPressureBlowsOffAtOnce() {
        var rig = new Rig(221).run(20_000, 1200, 5);
        rig.bar = 0;
        assertTrue(BoilerHeat.steamsOn(rig.celsius, rig.boiling(), rig.price(), 5));
        int steam = 0;
        for (int t = 0; t < 20; t++) steam += rig.tick(0, 5, false);
        assertEquals(100, steam, "stored heat boils water without a source");
        while (BoilerHeat.steamsOn(rig.celsius, rig.boiling(), rig.price(), 5)) rig.tick(0, 5, false);
        assertTrue(rig.celsius >= 99.9, "it does not cool below boiling by steaming: " + rig.celsius);
    }

    @Test void aReactorCanGetRidOfItsHeat() {
        for (int bar : new int[] {0, 221}) {
            var rig = new Rig(bar).run(40_000, 1200, 6);
            long before = rig.in;
            for (int t = 0; t < 1_000; t++) rig.tick(1200, 6, true);
            assertEquals(1_200_000, rig.in - before, 12_000, "6 mB/t carry 1,200 HU/t away at " + bar + " bar");
            assertTrue(rig.hottest < 500);
        }
    }
}
