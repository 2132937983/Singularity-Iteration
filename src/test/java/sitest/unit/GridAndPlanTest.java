// SPDX-License-Identifier: Apache-2.0
package sitest.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.EnergyNetworkSnapshot;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.EnergyNetworkSnapshot.Category;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.EnergyNetworkSnapshot.Device;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.GridVerdict;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.GridVerdict.Kind;
import com.miophas.singularity_iteration.common.energy.OverclockPlan;
import com.miophas.singularity_iteration.common.energy.PowerDiagnosis;
import com.miophas.singularity_iteration.common.energy.PowerDiagnosis.Reason;
import com.miophas.singularity_iteration.common.machine.processing.WarmRun;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

/** 0.1.11.455: what the energy terminal says about a network, and what the upgrade preview promises. */
class GridAndPlanTest {
    private static EnergyNetworkSnapshot grid(double sends, double able, double in, double out, Reason reason, double got, double wanted, int machines) {
        var s = new EnergyNetworkSnapshot();
        s.generation = (float) sends; s.available = (float) able; s.generationCapacity = (float) able;
        s.storageIn = (float) in; s.storageOut = (float) out;
        s.capacity = 100_000; s.stored = 50_000;
        for (int i = 0; i < machines; i++) {
            var at = new BlockPos(i, 64, 0);
            s.devices.add(new Device(at, "mio_icif:macerator", Category.CONSUMER, (float) got, 0, 0, 0, true, false));
            s.consumption += (float) got;
            s.power.put(at.asLong(), new PowerDiagnosis.Result(reason, (float) got, (float) wanted, new BlockPos(9, 9, 9), 0, 1, 1, 0, 0, List.of()));
        }
        return s;
    }

    @Test
    void theVerdictNamesTheRealLimit() {
        assertEquals(Kind.NOTHING, GridVerdict.of(new EnergyNetworkSnapshot()).kind());
        var missing = GridVerdict.of(grid(100, 100, 0, 0, Reason.SHORT, 25, 50, 4));
        assertEquals(Kind.SHORT, missing.kind());
        assertEquals(100, missing.amount(), 1e-3);
        assertEquals(4, missing.devices());
        // the generators have more than the machines miss: more generators would not help
        var held = GridVerdict.of(grid(100, 400, 0, 0, Reason.LINE_LOSS, 25, 50, 4));
        assertEquals(Kind.HELD, held.kind());
        assertEquals(Reason.LINE_LOSS, held.reason());
        assertEquals(new BlockPos(9, 9, 9), held.at());
        assertEquals(Kind.FAULT, GridVerdict.of(grid(100, 400, 0, 0, Reason.LINE_OPEN, 0, 50, 1)).kind());
        assertTrue(held.bad());
    }

    @Test
    void aSuppliedNetworkTellsWhereItsStorageGoes() {
        var draining = GridVerdict.of(grid(100, 100, 0, 50, Reason.OK, 50, 50, 3));
        assertEquals(Kind.DRAINING, draining.kind());
        assertEquals(50_000 / 50.0 / 20, draining.seconds(), 1e-6);
        var charging = GridVerdict.of(grid(200, 200, 50, 0, Reason.OK, 50, 50, 3));
        assertEquals(Kind.CHARGING, charging.kind());
        assertEquals(50, charging.seconds(), 1e-6);
        var steady = GridVerdict.of(grid(150, 400, 0, 0, Reason.OK, 50, 50, 3));
        assertEquals(Kind.STEADY, steady.kind());
        assertEquals(250, steady.amount(), 1e-6);
        assertFalse(steady.bad());
        // a gap as small as the measuring is none
        assertEquals(Kind.STEADY, GridVerdict.of(grid(150, 150, 0, 0, Reason.SHORT, 49.9, 50, 3)).kind());
        // a full store that still takes a little does not fill up: the spare power of the generators is what counts
        var full = grid(160, 400, 10, 0, Reason.OK, 50, 50, 3);
        full.stored = full.capacity;
        assertEquals(Kind.STEADY, GridVerdict.of(full).kind());
        assertEquals(240, GridVerdict.of(full).amount(), 1e-3);
    }

    @Test
    void theSnapshotKeepsItsNewFiguresOnTheWay() {
        var s = grid(100, 400, 0, 0, Reason.LINE_LOSS, 25, 50, 2);
        s.edges = 3; s.idleConductors = 7; s.dispatchMode = 3; s.dispatchChosen = true; s.reserve = 65;
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        s.write(buf);
        var back = EnergyNetworkSnapshot.read(buf);
        assertEquals(0, buf.readableBytes());
        assertEquals(List.of(3, 7, 3, 65), List.of(back.edges, back.idleConductors, back.dispatchMode, back.reserve));
        assertTrue(back.dispatchChosen);
        assertEquals(GridVerdict.of(s), GridVerdict.of(back));
    }

    @Test
    void thePlanFollowsTheRulesOfTheMachine() {
        var plain = OverclockPlan.of(200, 4, 0);
        assertEquals(800, plain.perOperation(), 1e-9);
        assertEquals(6, plain.perMinute(), 1e-9);
        for (int k = 1; k < 40; k++) {
            var before = OverclockPlan.of(200, 4, k - 1);
            var after = OverclockPlan.of(200, 4, k);
            assertTrue(after.perMinute() >= before.perMinute() && after.power() >= before.power() * (1 - 1e-9), "more overclockers never do less: " + k);
            // up to one operation a tick each costs 5 % more, past it nothing more
            assertEquals(after.ticks() >= 1 ? 1.05 : 1, after.perOperation() / before.perOperation(), after.ticks() >= 1 || before.ticks() < 1 ? 1e-9 : 0.05, "" + k);
        }
        var most = OverclockPlan.of(200, 4, 60);
        assertTrue(most.capped());
        assertEquals(64, most.operations(), 1e-9);
    }

    @Test
    void withTooLittlePowerThePlanSaysWhatReallyComesOut() {
        var now = OverclockPlan.of(200, 4, 2);
        var then = OverclockPlan.of(200, 4, 6);
        assertEquals(then.perMinute(), then.perMinute(then.power() * 2), 1e-9);
        assertEquals(then.perMinute() / 2, then.perMinute(then.power() / 2), 1e-9);
        // the same few EU buy fewer of the dearer operations
        assertTrue(then.perMinute(4) < now.perMinute(4));
        assertEquals(0, then.perMinute(0), 0);
    }

    @Test
    void aWarmFurnaceIsAQuarterFasterAndNoMore() {
        var warm = new WarmRun();
        long now = 0, cold = 0, done = 0;
        for (; now < 6000; now++) done += warm.step(now, 3);
        for (long t = 0; t < 1200; t++) { cold += warm.step(now + t, 3); }
        assertEquals(1200 * 3 * 1.25, cold, 2);
        assertTrue(done < 6000 * 3 * 1.25 && done > 6000 * 3 * 1.2);
        var report = warm.report(now + 1200, 500, 1000, 3);
        assertEquals(0.5, report.progress(), 1e-9);
        assertEquals(500 / 3.75 / 20, report.secondsLeft(), 0.05);
        assertEquals(0, report.power(), 0);
    }
}
