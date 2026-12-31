package com.miophas.singularity_iteration.core.prefab.blockentity;

import static org.junit.jupiter.api.Assertions.*;

import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

/** 0.1.11.455: what the drive of a machine writes into a save, and what it makes of one that knows nothing of it. */
class DriveSaveTest {
    private static CompoundTag save(Drive drive) {
        var tag = new CompoundTag();
        drive.state(new StateIO(StateIO.Pass.SAVE, tag, null));
        return tag;
    }

    private static Drive load(CompoundTag tag) {
        var drive = new Drive(null);
        drive.state(new StateIO(StateIO.Pass.LOAD, tag, null));
        return drive;
    }

    @Test void aMachineOfAnOldWorldStartsColdAndWorks() {
        var tag = new CompoundTag();
        tag.putInt("progress", 120);   // other keys are not its business
        var drive = load(tag);
        assertEquals(0, drive.momentum.at(5000));
        assertEquals(0, drive.meter.operations());
        assertEquals(0, drive.meter.total());
        assertFalse(drive.scarce());
        assertEquals(10, drive.draw.pay(100, 10, 200), "full power from the first tick");
        assertEquals(1, drive.draw.share());
        assertEquals(120, tag.getInt("progress"));
    }

    @Test void aMachineThatNeverRanWritesNothing() {
        assertTrue(save(new Drive(null)).isEmpty(), "an older version finds its save as it knows it");
    }

    @Test void aRunIsTheSameAfterASave() {
        var drive = new Drive(null);
        for (long t = 1000; t < 1600; t++) {
            drive.momentum.work(t, 1);
            drive.meter.energy(t, 12);
            drive.meter.work(t, 1);
        }
        drive.meter.operations(37);
        var tag = save(drive);
        assertEquals(Set.of("run_momentum", "run_momentum_time", "run_operations", "run_energy"), tag.getAllKeys());
        var again = load(tag);
        assertEquals(drive.momentum.at(1700), again.momentum.at(1700), 1e-12);
        assertEquals(37, again.meter.operations());
        assertEquals(7200, again.meter.total(), 1e-9);
        assertEquals(tag, save(load(tag)), "a save that is read and written is the same save");
    }

    @Test void aDamagedSaveDoesNoHarm() {
        var tag = new CompoundTag();
        tag.putDouble("run_momentum", Double.NaN);
        tag.putLong("run_momentum_time", Long.MAX_VALUE);
        tag.putLong("run_operations", -5);
        tag.putDouble("run_energy", Double.NEGATIVE_INFINITY);
        var drive = load(tag);
        assertEquals(0, drive.momentum.at(100));
        assertEquals(0, drive.meter.operations());
        assertEquals(0, drive.meter.total());
        tag.putDouble("run_momentum", 900);
        assertTrue(load(tag).momentum.at(100) <= 1);
        tag.putString("run_momentum", "hot");   // another type
        assertEquals(0, load(tag).momentum.at(100));
    }
}
