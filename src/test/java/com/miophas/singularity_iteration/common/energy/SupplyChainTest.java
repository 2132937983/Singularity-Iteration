// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.energy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.common.energy.PowerDiagnosis.Reason;
import com.miophas.singularity_iteration.common.energy.SupplyChain.Block;
import com.miophas.singularity_iteration.common.energy.SupplyChain.Found;
import com.miophas.singularity_iteration.common.energy.SupplyChain.Run;
import com.miophas.singularity_iteration.common.energy.SupplyChain.Type;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.core.runtime.energy.engine.DispatchRule;
import com.miophas.singularity_iteration.core.runtime.energy.engine.IndependentEnergyMode.DispatchMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** 0.1.11.474: "why has this machine no power" on networks that are only runs and blocks, without a world. */
class SupplyChainTest {
    /** A network: the runs at the input side of each transformer and storage block. */
    private static final class Net implements SupplyChain.Reader {
        final Map<Long, List<Run>> behind = new HashMap<>();
        int asked;
        @Override public List<Run> inputs(Block block) { asked++; return behind.getOrDefault(block.at(), List.of()); }

        Found from(Run... start) { return SupplyChain.search(List.of(start), this); }

        /** A transformer from {@code in} to {@code out}; the run at its input side sees it looking away. */
        Net transformer(long at, Run in, Run out, double sent, double limit) {
            out.blocks.add(new Block(at, at, Type.TRANSFORMER, "", true, sent <= 0, false, false, sent, limit, 0));
            in.blocks.add(new Block(at, at, Type.TRANSFORMER, "", false, sent <= 0, false, false, sent, limit, 0));
            behind.put(at, List.of(in));
            return this;
        }
        Net store(long at, Run in, Run out, double sent, double limit, boolean empty) {
            out.blocks.add(new Block(at, at, Type.STORAGE, "box", true, sent <= 0, false, empty, sent, limit, -sent));
            if (in != null) { in.blocks.add(new Block(at, at, Type.STORAGE, "box", false, sent <= 0, false, empty, sent, limit, -sent)); behind.put(at, List.of(in)); }
            return this;
        }
    }

    private static Block generator(long at, double sent, double able) {
        return new Block(at, at, Type.GENERATOR, "sun", true, sent <= 0, false, false, sent, 0, able - sent);
    }

    private static Reason why(Found found, double got, double wanted) { return PowerDiagnosis.why(found, got, wanted); }

    @Test
    void aFullTransformerWithMoreBehindItIsTheReason() {
        Run high = new Run(), low = new Run();
        high.blocks.add(generator(1, 2048, 8192));
        var net = new Net().transformer(10, high, low, 2048, 2048);
        var found = net.from(low);
        assertEquals(10, found.full);
        assertEquals(1, found.generators);
        assertEquals(Reason.TRANSFORMER_FULL, why(found, 20, 50));
        // with nothing more behind it a second transformer would not help
        high.blocks.set(0, generator(1, 2048, 2048));
        assertNull(why(net.from(low), 20, 50));
    }

    @Test
    void aTransformerIsOnlyAWayFromItsInputToItsOutput() {
        Run generators = new Run(), machines = new Run();
        generators.blocks.add(generator(1, 0, 512));
        // it was placed the wrong way: its input side looks at the machines
        var net = new Net().transformer(10, machines, generators, 0, 512);
        var found = net.from(machines);
        assertEquals(0, found.generators);
        assertEquals(10, found.turned);
        assertEquals(Reason.NO_SOURCE, why(found, 0, 50));
        // what the diagnosis asks next: is there a source around that transformer
        assertEquals(1, net.from(machines, generators).generators);
    }

    @Test
    void aStoreAtItsOutputLimitIsTheReasonAndNotTheGenerators() {
        Run machines = new Run(), night = new Run();
        night.blocks.add(generator(1, 0, 0));
        var net = new Net().store(20, night, machines, 32, 32, false);
        var found = net.from(machines);
        assertEquals(Reason.STORAGE_RATE, why(found, 32, 100));
        assertEquals(20, found.limited);
        // a second box that could still send: then the box is not the limit
        net.store(21, night, machines, 8, 32, false);
        assertNull(why(net.from(machines), 40, 100));
    }

    @Test
    void storageThatIsKeptForCriticalLoadsSaysSo() {
        Run line = new Run();
        line.blocks.add(new Block(5, 5, Type.STORAGE, "box", true, true, false, false, 0, 32, 0, true));
        var found = new Net().from(line);
        assertTrue(PowerDiagnosis.reserved(found, 0, 20));
        // another box that is not at its end, or a generator with more to give: then that is not the reason
        line.blocks.add(new Block(6, 6, Type.STORAGE, "box", true, false, false, false, 8, 32, 0, false));
        assertTrue(!PowerDiagnosis.reserved(new Net().from(line), 0, 20));
        line.blocks.set(1, generator(7, 0, 100));
        assertTrue(!PowerDiagnosis.reserved(new Net().from(line), 0, 20));
    }

    @Test
    void anEmptyStoreAsksWhatChargesIt() {
        Run machines = new Run(), night = new Run();
        night.blocks.add(generator(1, 0, 0));
        night.blocks.add(generator(2, 0, 0));
        var net = new Net().store(20, night, machines, 0, 32, true);
        var found = net.from(machines);
        assertEquals(2, found.generators);
        assertEquals(2, found.idleGenerators);
        assertEquals(1, found.emptyStorages);
        assertEquals(Map.of("box", 1, "sun", 2), found.idle);
        assertEquals(Reason.SOURCES_IDLE, why(found, 0, 100));
        // a full one is a source by itself: what charges it does not matter
        Run day = new Run();
        var full = new Net().store(20, night, day, 10, 32, false).from(day);
        assertEquals(0, full.generators);
        assertTrue(full.supplying());
    }

    @Test
    void anOpenBreakerAndAnUnloadedPartComeBeforeNoSource() {
        Run line = new Run();
        assertEquals(Reason.NO_SOURCE, why(new Net().from(line), 0, 10));
        line.unloaded = true;
        assertEquals(Reason.UNLOADED, why(new Net().from(line), 0, 10));
        line.open = 77; line.openDetail = 4;
        var found = new Net().from(line);
        assertEquals(Reason.LINE_OPEN, why(found, 0, 10));
        assertEquals(4, found.openDetail);
        // a part of the network that works: the open breaker is somewhere else
        line.blocks.add(generator(1, 30, 30));
        assertNull(why(new Net().from(line), 3, 10));
    }

    @Test
    void aRingOfTransformersEnds() {
        Run a = new Run(), b = new Run(), c = new Run();
        c.blocks.add(generator(1, 10, 10));
        var net = new Net().transformer(10, b, a, 1, 100).transformer(11, c, b, 1, 100).transformer(12, a, c, 1, 100);
        var found = net.from(a);
        assertEquals(1, found.generators);
        assertEquals(3, net.asked, "every transformer once");
    }

    @Test
    void portsOfOneAccountAreOneStore() {
        Run line = new Run();
        var account = new Object();
        for (int i = 0; i < 5; i++) line.blocks.add(new Block(30 + i, account, Type.STORAGE, "port", true, true, false, false, 0, 1e6, 0));
        var found = new Net().from(line);
        assertEquals(1, found.storages);
        assertEquals(5, found.giving, "each port has its own limit");
    }

    @Test
    void aStorageBlockSaysWhyItDoesNotCharge() {
        var merit = new DispatchRule(DispatchMode.MERIT, 50);
        var saving = new DispatchRule(DispatchMode.ECONOMIC, 50);
        var smart = new DispatchRule(DispatchMode.SMART, 50);
        Run line = new Run();
        var net = new Net();
        assertEquals(Cause.NO_SUPPLY, StorageDiagnosis.why(net.from(line), merit, 20).cause());
        line.blocks.add(generator(1, 0, 0));
        assertEquals(Cause.SUPPLY_IDLE, StorageDiagnosis.why(net.from(line), merit, 20).cause());
        line.blocks.set(0, generator(1, 100, 100));
        assertEquals(Cause.NO_SURPLUS, StorageDiagnosis.why(net.from(line), merit, 20).cause());
        // the generator could give more, and the order of this grid holds it back
        line.blocks.set(0, generator(1, 0, 100));
        assertEquals(Cause.STANDBY, StorageDiagnosis.why(net.from(line), saving, 20).cause());
        assertEquals(Cause.STANDBY, StorageDiagnosis.why(net.from(line), smart, 60).cause());
        // nothing holds it back: then the reason is not known, and none is made up
        assertNull(StorageDiagnosis.why(net.from(line), smart, 20));
        assertNull(StorageDiagnosis.why(net.from(line), merit, 20));
    }
}
