// SPDX-License-Identifier: Apache-2.0
package sitest.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.EnergyNetworkSnapshot;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.EnergyNetworkSnapshot.Category;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.EnergyNetworkSnapshot.Device;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.GridAnalysis;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.GridHistory;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.GridNote;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.GridVerdict;
import com.miophas.singularity_iteration.common.energy.PowerDiagnosis;
import com.miophas.singularity_iteration.common.energy.PowerDiagnosis.Reason;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

/** 0.1.11.474: what the terminal makes of the numbers of a network: groups, limits, advice, two hours, and the part that is sent. */
class GridSenseTest {
    private static final String SUN = "mio_icif:sun", COAL = "mio_icif:coal", MILL = "mio_icif:mill", LAMP = "mio_icif:lamp", BOX = "mio_icif:box", STEP = "mio_icif:step";

    private static final class Net {
        final EnergyNetworkSnapshot s = new EnergyNetworkSnapshot();

        Net generators(String block, int count, double each, double able) {
            for (int i = 0; i < count; i++) { add(block, Category.GENERATOR, 0, each, able); s.generation += each; s.available += able; s.generationCapacity += able; }
            return this;
        }
        Net machines(String block, int count, double got, double wanted, Reason reason) {
            for (int i = 0; i < count; i++) {
                var at = add(block, Category.CONSUMER, got, 0, wanted);
                s.consumption += got;
                s.power.put(at.asLong(), new PowerDiagnosis.Result(reason, got, wanted, full == null ? at : full, 0, 1, 0, 0, 0, List.of()));
            }
            return this;
        }
        BlockPos full;
        Net limit(String block, Category category, double flow, double limit) { full = add(block, category, flow, flow, limit); if (category == Category.STORAGE) s.storageOut += flow; return this; }
        BlockPos add(String block, Category category, double in, double out, double rated) {
            var at = new BlockPos(s.devices.size(), 64, 7);
            s.devices.add(new Device(at, block, category, in, out, 0, 0, false, false, rated));
            s.deviceCount++;
            return at;
        }
        EnergyNetworkSnapshot done(GridNote... found) { GridAnalysis.complete(s, List.of(found)); return s; }
    }

    private static GridNote note(EnergyNetworkSnapshot s, GridNote.Kind kind) {
        return s.notes.stream().filter(n -> n.kind() == kind).findFirst().orElse(null);
    }

    @Test
    void theGroupsHoldEveryDevice() {
        var s = new Net().generators(SUN, 40, 8, 8).generators(COAL, 2, 100, 100).machines(MILL, 30, 10, 10, Reason.OK).machines(LAMP, 100, 1, 1, Reason.OK).done();
        assertEquals(List.of(SUN, COAL, MILL, LAMP), s.groups.stream().map(EnergyNetworkSnapshot.Group::blockId).toList(), "the largest flow of each kind first");
        var sun = s.groups.getFirst();
        assertEquals(40, sun.count());
        assertEquals(320, sun.flow(), 1e-9);
        assertEquals(8, sun.each(), 1e-9);
    }

    @Test
    void theMissingPowerIsCountedInTheGeneratorsThatStandThere() {
        // 520 EU/t made, 30 mills want 30 each: 380 missing; the suns make more in sum than the coal, 8 each
        var s = new Net().generators(SUN, 40, 8, 8).generators(COAL, 2, 100, 100).machines(MILL, 30, 520 / 30.0, 30, Reason.SHORT).done();
        assertEquals(380, s.missing, 1e-6);
        assertEquals(GridVerdict.Kind.SHORT, GridVerdict.of(s).kind());
        var advice = note(s, GridNote.Kind.ADD_GENERATORS);
        assertEquals(SUN, advice.block());
        assertEquals(48, advice.count(), "380 / 8, rounded up");
        // in a network where nothing runs, no number of machines is made up
        var dark = new Net().generators(SUN, 4, 0, 0).machines(MILL, 2, 0, 30, Reason.SHORT).done();
        assertEquals(0, note(dark, GridNote.Kind.ADD_GENERATORS).count());
    }

    @Test
    void aLimitOnTheWayIsNotCuredWithGenerators() {
        var s = new Net().generators(COAL, 9, 30, 100).limit(STEP, Category.TRANSFORMER, 128, 128).machines(MILL, 10, 12.8, 30, Reason.TRANSFORMER_FULL).done();
        assertEquals(GridVerdict.Kind.HELD, GridVerdict.of(s).kind());
        assertEquals(128, note(s, GridNote.Kind.TRANSFORMER_FULL).value(), 1e-9);
        assertEquals(2, note(s, GridNote.Kind.ADD_TRANSFORMERS).count(), "172 EU/t at 128 each");
        assertEquals(null, note(s, GridNote.Kind.ADD_GENERATORS));
        // the same with a storage block at its output limit
        var box = new Net().limit(BOX, Category.STORAGE, 32, 32).machines(MILL, 2, 16, 60, Reason.STORAGE_RATE).done();
        assertEquals(GridVerdict.Kind.HELD, GridVerdict.of(box).kind());
        assertEquals(3, note(box, GridNote.Kind.ADD_STORES).count(), "88 EU/t at 32 each");
    }

    @Test
    void sparePowerIsToldInMachinesThatRunHere() {
        var s = new Net().generators(COAL, 4, 25, 100).machines(MILL, 10, 10, 10, Reason.OK).done();
        assertEquals(300, s.margin(), 1e-9);
        var room = note(s, GridNote.Kind.ROOM);
        assertEquals(MILL, room.block());
        assertEquals(30, room.count());
        // the loss counts: what the cables take is not to spare
        var lossy = new Net().generators(COAL, 4, 50, 50).machines(MILL, 10, 10, 10, Reason.OK);
        lossy.s.lost = 100;
        lossy.done();
        assertEquals(0, lossy.s.margin(), 1e-9);
        assertEquals(0.5, note(lossy.s, GridNote.Kind.LESS_LOSS).limit(), 1e-9);
        assertEquals(null, note(lossy.s, GridNote.Kind.ROOM));
    }

    @Test
    void aNetworkThatLivesOnItsStorageHearsOfIt() {
        var net = new Net().generators(COAL, 1, 100, 100).machines(MILL, 20, 10, 10, Reason.OK);
        net.s.storageOut = 100; net.s.capacity = 1_000_000; net.s.stored = 200_000;
        var s = net.done();
        assertEquals(GridVerdict.Kind.DRAINING, GridVerdict.of(s).kind());
        var lives = note(s, GridNote.Kind.LIVES_ON_STORAGE);
        assertEquals(100, lives.value(), 1e-9);
        assertEquals(100, lives.limit(), 1e-6, "200,000 EU at 100 EU/t are 100 seconds");
        assertEquals(1, note(s, GridNote.Kind.ADD_GENERATORS).count());
    }

    @Test
    void twoHoursAreKeptAndTheirDeepestFallIsTheStorageToHave() {
        var h = new GridHistory();
        // an hour of sun at 200 EU/t, then half an hour of night, 100 used all the time
        for (int second = 0; second < 5400; second++) h.add(second < 3600 ? 200 : 0, 100, 0.5);
        assertEquals(90, h.count);
        assertEquals(1800 * 20 * 100, h.deepest(), 1);
        var back = new GridHistory();
        back.load(h.save());
        assertEquals(90, back.count);
        assertEquals(h.deepest(), back.deepest(), 0);
        for (int second = 0; second < 7200; second++) h.add(100, 100, 0.5);
        assertEquals(GridHistory.POINTS, h.count);
        assertEquals(0, h.deepest(), 1);
        // a save that somebody changed by hand
        back.load(new int[] {Float.floatToIntBits(Float.NaN), Float.floatToIntBits(-5), Float.floatToIntBits(9), 1});
        assertEquals(1, back.count);
        assertEquals(0, back.generation[GridHistory.POINTS - 1], 0);
        assertEquals(1, back.charge[GridHistory.POINTS - 1], 0);
    }

    @Test
    void aLargeNetworkIsCutForTheWayButItsSumsAreWhole() {
        var net = new Net().generators(SUN, 1000, 8, 8).machines(MILL, 1000, 7.9, 8, Reason.OK);
        for (int i = 0; i < 3; i++) net.s.subnets.add(new EnergyNetworkSnapshot.Subnet());
        // at the end of the list: a transformer with a link, a breaker and a machine without power
        var step = net.add(STEP, Category.TRANSFORMER, 1, 1, 128);
        net.s.links.add(new EnergyNetworkSnapshot.Link(net.s.devices.size() - 1, 2));
        var breaker = net.add("mio_icif:breaker", Category.PROTECTION, 0, 0, 0);
        net.machines(LAMP, 1, 0, 5, Reason.SHORT);
        var s = net.done(new GridNote(GridNote.Kind.LOUD_CABLE, step, SUN, 1, 512, 128));
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        s.write(buf);
        assertTrue(buf.readableBytes() < 64 * 1024, "one second of a large network: " + buf.readableBytes() + " bytes");
        var back = EnergyNetworkSnapshot.read(buf);
        assertEquals(0, buf.readableBytes());
        assertEquals(EnergyNetworkSnapshot.MAX_DEVICES, back.devices.size());
        assertEquals(2003, back.deviceCount);
        assertEquals(s.generation, back.generation, 0);
        assertEquals(s.groups, back.groups);
        assertEquals(s.notes, back.notes);
        assertEquals(GridVerdict.of(s), GridVerdict.of(back), "the verdict is made of all machines");
        assertEquals(step, back.devices.get(back.links.getFirst().device()).pos(), "a link still points at its device");
        assertTrue(back.devices.stream().anyMatch(d -> d.pos().equals(breaker)));
        assertTrue(back.devices.stream().anyMatch(d -> d.blockId().equals(LAMP)), "a machine without power is never left out");
        assertFalse(back.power.isEmpty());
    }

    @Test
    void largeNumbersStayWhole() {
        var s = new EnergyNetworkSnapshot();
        s.generation = 9.007e15 + 1; s.stored = Long.MAX_VALUE; s.capacity = Long.MAX_VALUE;
        s.devices.add(new Device(BlockPos.ZERO, SUN, Category.GENERATOR, 0, s.generation, 0, 0, false, false, s.generation));
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        s.write(buf);
        var back = EnergyNetworkSnapshot.read(buf);
        assertEquals(s.generation, back.generation, 0);
        assertEquals(s.generation, back.devices.getFirst().output(), 0);
        assertEquals(Long.MAX_VALUE, back.stored);
    }
}
