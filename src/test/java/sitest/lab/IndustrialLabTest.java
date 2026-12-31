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

    @Test void theOrderOfEachMode() {
        var smart = new DispatchRule(DispatchMode.SMART, 40);
        assertArrayEquals(new int[] {0, 1, 2, 3}, new int[] {smart.rank(false, false, 0), smart.rank(true, false, 45), smart.rank(false, true, 0), smart.rank(true, false, 44)});
        assertEquals(40, smart.chargeLimit(true));
        assertTrue(smart.chargeLimit(false) > 100);
        assertFalse(new DispatchRule(DispatchMode.ECONOMIC, 40).charges(true));
        assertEquals(DispatchRule.MIN_RESERVE, new DispatchRule(DispatchMode.SMART, 0).reserve());
    }
}
