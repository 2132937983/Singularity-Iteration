package sitest.lab;

import static org.junit.jupiter.api.Assertions.*;

import com.miophas.singularity_iteration.common.machine.storage.StorageTier;
import com.miophas.singularity_iteration.core.runtime.energy.engine.DispatchRule;
import com.miophas.singularity_iteration.core.runtime.energy.engine.IndependentEnergyMode.DispatchMode;
import org.junit.jupiter.api.Test;

/** 0.1.11.455: the lab's own scenes as a test: no task may get slower or dearer, and no EU may come from nowhere. */
class IndustrialLabTest {
    @Test void everyTaskIsAtLeastAsGoodAsBefore() {
        var lab = new IndustrialLab();
        lab.run();
        for (var line : lab.lines) assertFalse(line.worse(), line.toString());
        assertTrue(lab.worstLeak < 1e-3, "EU out of nowhere: " + lab.worstLeak);
    }

    /** Sun for 6 of the 10 EU/t, a fuel generator behind it, storage in the middle. */
    private static LabGrid grid(DispatchMode mode, double fill) {
        var g = new LabGrid(mode, 50, 0);
        g.makers.add(new LabGrid.Maker("sun", 100, 32, 32, false, t -> 6));
        g.makers.add(new LabGrid.Maker("fuel", 100, 32, 32, true, t -> 20));
        var box = new LabGrid.Node("box", StorageTier.BATBOX.capacity, 32, 32);
        box.stored = box.capacity * fill;
        g.stores.add(box);
        g.loads.add(new LabGrid.Node("load", 40, 32, 32));
        return g;
    }

    private static void run(LabGrid g, int ticks) {
        for (int t = 0; t < ticks; t++) { g.settle(t); var load = g.loads.get(0); load.stored -= Math.min(10, load.stored); }
    }

    @Test void smartOrderKeepsFuelForWhenItIsNeeded() {
        var full = grid(DispatchMode.SMART, 0.9);
        run(full, 2000);
        assertTrue(full.makers.get(1).burnt <= 120, "fuel burnt while the storage was high: " + full.makers.get(1).burnt);
        assertTrue(full.loads.get(0).in >= 10 * 1990, "the load went short");
        // below the reserve fuel carries the load and fills the storage, but only to the reserve
        var low = grid(DispatchMode.SMART, 0.3);
        run(low, 20_000);
        double fill = low.stores.get(0).stored / low.stores.get(0).capacity;
        assertTrue(fill > 0.48 && fill < 0.56, "the storage stopped at " + fill);
        // the old order fills it to the brim, as before
        var old = grid(DispatchMode.MERIT, 0.3);
        run(old, 20_000);
        assertTrue(old.stores.get(0).stored > 0.99 * old.stores.get(0).capacity);
    }

    /** A night without a generator: a turret that takes 5 EU/t and furnaces that take 200. */
    private static int[] night(boolean guarded) {
        var g = new LabGrid(DispatchMode.SMART, 50, 0);
        g.rule = g.rule.guard(guarded);
        var box = new LabGrid.Node("box", 40_000, 256, 32);
        box.stored = 30_000;
        g.stores.add(box);
        var turret = new LabGrid.Node("turret", 40, 32, 32);
        turret.tier = 0;
        var furnaces = new LabGrid.Node("furnaces", 400, 256, 32);
        g.loads.add(turret); g.loads.add(furnaces);
        int[] stood = {-1, -1};
        for (int t = 0; t < 20_000; t++) {
            g.settle(t);
            int[] takes = {5, 200};
            for (int i = 0; i < 2; i++) {
                var load = g.loads.get(i);
                if (load.stored < takes[i]) { if (stood[i] < 0) stood[i] = t; continue; }
                load.stored -= takes[i];
            }
        }
        return stood;
    }

    @Test void theLastOfTheStorageIsForCriticalLoads() {
        int[] before = night(false), now = night(true);
        assertTrue(before[0] < 200, "both stop together when nothing is kept: " + before[0]);
        assertTrue(now[1] > 0.8 * before[1], "the furnaces run almost as long: " + now[1] + " of " + before[1]);
        assertTrue(now[0] > now[1] + 700, "4,000 EU carry the turret for 800 ticks more, it stopped at " + now[0]);
    }

    @Test void onlyTheSmartOrderOfAGuardedNetworkKeepsSomething() {
        for (var mode : DispatchMode.values()) for (boolean guarded : new boolean[] {false, true}) {
            var rule = new DispatchRule(mode, 50).guard(guarded);
            assertEquals(mode == DispatchMode.SMART && guarded ? 0 : 2, rule.lastTier(true, 9));
            assertEquals(2, rule.lastTier(true, DispatchRule.EMERGENCY));
            assertEquals(2, rule.lastTier(false, 0), "a generator serves everybody");
            assertEquals(guarded, new DispatchRule(mode, 60, guarded).guarded());
        }
    }

    /** A load of 1,000 EU/t with a peak of 30,000 for ten seconds on a generator of 2,048 and an MFSU, with and without a flywheel. */
    private static LabGrid peak(DispatchMode mode, double battery, double wheel) {
        var g = new LabGrid(mode, 50, 0);
        g.makers.add(new LabGrid.Maker("turbine", 20_000, 2048, 2048, false, t -> 2048));
        var box = new LabGrid.Node("mfsu", StorageTier.MFSU.capacity, StorageTier.MFSU.rate(), StorageTier.MFSU.rate());
        box.stored = box.capacity * battery;
        g.stores.add(box);
        if (wheel >= 0) {
            var fly = new LabGrid.Node("flywheel", StorageTier.FLYWHEEL.capacity, StorageTier.FLYWHEEL.rate() * StorageTier.FLYWHEEL.packets, StorageTier.FLYWHEEL.rate());
            fly.stored = fly.capacity * wheel;
            fly.peak = true;
            g.stores.add(fly);
        }
        var load = new LabGrid.Node("load", 60_000, 30_000, 32_768);
        load.stored = load.capacity;     // to fill an empty buffer is a peak of its own
        g.loads.add(load);
        return g;
    }

    /** Returns the ticks in which the load went short. */
    private static int drive(LabGrid g, int from, int ticks, int takes) {
        int shortOf = 0;
        var load = g.loads.get(0);
        for (int t = from; t < from + ticks; t++) {
            g.settle(t);
            if (load.stored < takes) { shortOf++; continue; }
            load.stored -= takes;
        }
        return shortOf;
    }

    @Test void aFlywheelCarriesTheShortPeakAndIsFullAgainForTheNext() {
        for (var mode : DispatchMode.values()) {
            var without = peak(mode, .9, -1);
            drive(without, 0, 1600, 1000);
            assertTrue(drive(without, 1600, 200, 30_000) > 150, mode + ": one MFSU is enough for the peak?");
            var g = peak(mode, .9, .5);
            var fly = g.stores.get(1);
            assertEquals(0, drive(g, 0, 1600, 1000));
            assertTrue(fly.stored >= .97 * fly.capacity, mode + ": the surplus and the MFSU fill the wheel, it has " + fly.stored);
            assertEquals(0, fly.out, 1e-6, mode + ": it gives nothing while the others can");
            assertEquals(0, drive(g, 1600, 200, 30_000), mode + ": short in the peak");
            assertTrue(fly.out > 4_500_000 && fly.out < 5_800_000, mode + ": the wheel gives what the others cannot, " + fly.out);
            assertEquals(0, drive(g, 1800, 5, 1000));
            double gave = fly.out;
            assertEquals(0, drive(g, 1805, 2400, 1000), mode + ": short while it fills again");
            assertTrue(fly.stored >= .97 * fly.capacity, mode + ": full again after two minutes, it has " + fly.stored);
            assertEquals(gave, fly.out, 1e-6, mode + ": it does not charge the MFSU");
        }
    }

    /** An MFSU that is less than half full is not emptied into the wheel, and nothing goes round between them. */
    @Test void anEmptyBatteryIsNotEmptiedIntoTheWheel() {
        for (var mode : DispatchMode.values()) {
            var g = peak(mode, .3, .1);
            g.makers.clear();
            g.loads.clear();
            for (int t = 0; t < 6000; t++) g.settle(t);
            var box = g.stores.get(0); var fly = g.stores.get(1);
            assertEquals(0, fly.out, 1e-6, mode.toString());
            assertTrue(LabGrid.fill(box) >= 24, mode + ": the MFSU went down to " + LabGrid.fill(box) + " %, the wheel has " + LabGrid.fill(fly));
            double moved = box.out;
            for (int t = 6000; t < 8000; t++) g.settle(t);
            assertEquals(moved, box.out, 1e-6, mode + ": it comes to rest");
        }
    }

    @Test void theOrderOfEachMode() {
        var smart = new DispatchRule(DispatchMode.SMART, 40);
        assertArrayEquals(new int[] {0, 1, 2, 3}, new int[] {smart.rank(false, false, 0), smart.rank(true, false, 45), smart.rank(false, true, 0), smart.rank(true, false, 44)});
        assertEquals(40, smart.chargeLimit(true));
        assertTrue(smart.chargeLimit(false) > 100);
        assertFalse(new DispatchRule(DispatchMode.ECONOMIC, 40).charges(true));
        assertEquals(DispatchRule.MIN_RESERVE, new DispatchRule(DispatchMode.SMART, 0).reserve());
    }
}
