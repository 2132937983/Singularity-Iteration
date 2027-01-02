package com.miophas.singularity_iteration.common.energy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_nuclear_reactor_generator;
import com.miophas.singularity_iteration.common.fusion.FusionPlasma;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** 0.1.11.475: how the reactors follow the load: the power that is needed arrives, and the fuel for the rest is saved. */
class LoadFollowingTest {
    private static final double STORE = 1_000_000;

    /** A fission reactor of {@code rate} EU/t at {@code most} feeds, on a load: the feeds that it burned, the EU that the load missed, and its stops. */
    private record Run(long feeds, double missed, double spilled, int stops) { }

    private static Run fission(double rate, int most, java.util.function.IntToDoubleFunction load, int cycles) {
        double store = 0, taken = 0, missed = 0, spilled = 0, each = 0;
        int feeds = most, stops = 0;
        long burnt = 0;
        for (int c = 0; c < cycles; c++) {
            int last = feeds;
            feeds = LoadFollowing.feeds(last, most, each, store, STORE, taken);
            if (feeds == 0 && last > 0) stops++;
            burnt += feeds;
            each = 20 * rate / most;
            taken = 0;
            for (int t = 0; t < 20; t++) {
                double made = rate * feeds / most, wants = load.applyAsDouble(c), gets = Math.min(wants, store + made);
                double left = store + made - gets;
                store = Math.min(STORE, left); spilled += left - store;
                taken += gets; missed += wants - gets;
            }
        }
        return new Run(burnt, missed, spilled, stops);
    }

    @Test
    void aFissionReactorBurnsWhatTheLoadNeeds() {
        int cycles = 50_000;
        for (int most : new int[] {1, 4, 16}) for (double rate : new double[] {100, 400, 8_000, 120_000, 900_000}) for (double share : new double[] {0, 0.1, 0.5, 0.75, 0.97, 1}) {
            String scene = rate + " EU/t, feed " + most + ", load " + share;
            var run = fission(rate, most, c -> rate * share, cycles);
            assertEquals(0, run.missed(), 1e-6 * rate, scene + ": a steady load never waits");
            if (20 * rate / most > STORE) continue;   // one feed is more than its whole store: it cannot do better than run
            assertEquals(0, run.spilled(), 20 * rate, scene + ": nothing is thrown away");
            double filling = STORE / (20 * rate) * most + 2 * most;   // it also fills its store once
            assertTrue(run.feeds() <= cycles * share * most + filling, scene + ": burned " + run.feeds());
        }
    }

    @Test
    void aSmallReactorDoesNotStopAndStartAllTheTime() {
        // 400 EU/t, three quarters needed: 20,000 cycles are more than five hours
        var run = fission(400, 1, c -> 300, 20_000);
        assertTrue(run.stops() < 70, "stops: " + run.stops());
    }

    @Test
    void aLoadThatComesBackWaitsOneCycleAtMost() {
        // nothing for a long time, then the full output: the store covers it, or the rest of one cycle is missing
        for (int most : new int[] {1, 8}) for (double rate : new double[] {400, 20_000, 400_000}) {
            var run = fission(rate, most, c -> c < 4_000 ? 0 : rate, 4_200);
            assertTrue(run.missed() <= Math.max(0, 20 * rate - STORE) + 1e-6, rate + " EU/t missed " + run.missed());
        }
    }

    @Test
    void lessFeedNeverHeatsAReactorThatIsStable() {
        // a cycle adds h for each feed and the vents take c; the hull takes the excess of n^1.6 on top
        for (int most = 1; most <= 16; most++) for (double h : new double[] {10, 200, 3_000}) {
            double excess = h * (mio_icif_nuclear_reactor_generator.heatFactor(most) - most), c = h + excess / most;   // just stable
            for (int n = 0; n <= most; n++) {
                double heat = n == 0 ? -c : h * mio_icif_nuclear_reactor_generator.heatFactor(n) - n * c;
                assertTrue(heat <= 1e-6 * h, n + " of " + most + " feeds add " + heat);
            }
        }
    }

    @Test
    void theFeedOfFusionStaysBetweenItsFloorAndThePlayersStep() {
        assertEquals(15, LoadFollowing.feed(16, 16, 1));
        assertEquals(12, LoadFollowing.feed(12, 16, 1));
        assertEquals(13, LoadFollowing.feed(13, 16, 0.95));
        assertEquals(13, LoadFollowing.feed(12, 16, 0.1));
        assertEquals(16, LoadFollowing.feed(16, 16, 0));
        // a player who wants less than the floor gets that, always
        for (double fill : new double[] {0, 0.95, 1}) assertEquals(7, LoadFollowing.feed(7, 7, fill));
        // and one who turns the feed down is followed at once
        assertEquals(12, LoadFollowing.feed(16, 12, 0.95));
    }

    /** What a plasma with this feed schedule does: {fuel used, heated ticks, ends and disruptions, EU sent, EU missed}. */
    private static double[] fusion(boolean follows, int heaters, int top, java.util.function.IntToDoubleFunction load) {
        var plasma = new FusionPlasma();
        plasma.random(new SplittableRandom(3));
        double store = 0, fuel = 0, heated = 0, ends = 0, sent = 0, missed = 0, capacity = 2 * (double) FusionPlasma.OUTPUT_LIMIT;
        int feed = top;
        for (int t = 0; t < 120_000; t++) {
            if (plasma.state() != FusionPlasma.State.BURNING) feed = Math.min(top, 14);   // two heaters light it at 14 steps
            else if (t % 20 == 0) feed = follows && t > 10_000 ? LoadFollowing.feed(feed, top, store / capacity) : Math.min(top, feed + 1);
            var r = plasma.tick(new FusionPlasma.Inputs(true, true, feed, heaters, 2, 100_000_000L, 1_000_000, 1_000_000, true, false));
            // four EU out of the blanket for one of fusion, as a good blanket gives
            double wants = t < 10_000 ? 0 : load.applyAsDouble(t) * 4 * FusionPlasma.FULL_FUSION;
            store = Math.min(capacity, store + 4.0 * r.fusionPower());
            double gets = Math.min(wants, store);
            store -= gets; sent += gets; missed += wants - gets;
            if (t < 10_000) continue;
            fuel += r.fuelUsed();
            if (r.heating() > 0) heated++;
            if (r.event() != FusionPlasma.Event.NONE) ends++;
        }
        return new double[] {fuel, heated, ends, sent, missed};
    }

    @Test
    void aFollowingPlasmaNeverGoesOutAndSavesFuel() {
        for (int heaters : new int[] {2, 4}) for (int top : new int[] {14, 16}) {
            double full = top == 16 ? 1 : 0.7;
            // idle, half a load, a load that comes and goes every 50 s, and one that jumps to everything after a long rest
            java.util.List<java.util.function.IntToDoubleFunction> loads = java.util.List.of(t -> 0, t -> 0.5 * full, t -> t / 1_000 % 2 == 0 ? 0 : 0.95 * full, t -> t < 60_000 ? 0 : 0.95 * full);
            for (int i = 0; i < loads.size(); i++) {
                String scene = "heaters " + heaters + ", feed " + top + ", load " + i;
                double[] old = fusion(false, heaters, top, loads.get(i)), now = fusion(true, heaters, top, loads.get(i));
                assertEquals(0, now[1], 0, scene + ": heated again");
                assertEquals(0, now[2], 0, scene + ": went out");
                assertEquals(old[3], now[3], 1e-9 * Math.max(1, old[3]), scene + ": the load gets what it got");
                assertEquals(0, now[4], 0, scene + ": nobody waits");
                assertTrue(now[0] < (i == 0 ? 0.8 : 0.97) * old[0], scene + ": fuel " + now[0] + " of " + old[0]);
            }
        }
    }
}
