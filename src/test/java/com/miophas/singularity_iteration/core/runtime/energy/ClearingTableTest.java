package com.miophas.singularity_iteration.core.runtime.energy;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.core.api.energy.EnergyPacketPolicy;
import com.miophas.singularity_iteration.core.runtime.energy.Routing.RouteEndpoint;
import com.miophas.singularity_iteration.core.runtime.energy.Routing.RoutingView;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ConductorRegistry;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ReceiverContacts;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

/** 0.1.11.472: which runs of cables are settled as a whole, and who is on them. Positions and faces only: no world, no blocks. */
class ClearingTableTest {
    private final ConductorRegistry cables = new ConductorRegistry(100_000, 64);
    private final List<RouteEndpoint> sources = new ArrayList<>(), sinks = new ArrayList<>();
    private final WorldGrid grid = new WorldGrid();

    /** A straight cable on z = {@code z} from x = 0. */
    private void line(int z, int length) { for (int x = 0; x < length; x++) cables.put(new ConductorRegistry.Position(x, 64, z), 25); }

    private static RouteEndpoint block(BlockPos at, int inputs, int outputs) {
        return new RouteEndpoint(at, null, inputs, outputs, List.of(at), new EnergyPacketPolicy(32, 1, true));
    }
    private void source(int x, int y, int z) { sources.add(block(new BlockPos(x, y, z), 0, 63)); }
    private void sink(int x, int y, int z) { sinks.add(block(new BlockPos(x, y, z), 63, 0)); }

    private ClearingTable table(ClearingTable last) {
        var graph = cables.snapshot();
        var view = new RoutingView(graph, List.copyOf(sources), List.copyOf(sinks), new ReceiverContacts(graph,
            sinks.stream().map(s -> new ReceiverContacts.Endpoint(PortFacts.point(s.position()), s.inputs())).toList()), 1);
        return ClearingTable.of(grid, view, last);
    }

    @Test
    void aNetworkThatFitsInAWindowStaysThere() {
        line(0, 40);
        for (int x = 0; x < 32; x++) source(x, 65, 0);
        for (int x = 0; x < 40; x++) sink(x, 63, 0);
        assertTrue(table(null).members.isEmpty());
        source(33, 65, 0);
        var table = table(null);
        assertEquals(1, table.members.size());
        assertEquals(33, table.members.getFirst().sources.length);
        assertEquals(40, table.members.getFirst().receivers.length);
    }

    @Test
    void aSmallNetworkNextToALargeOneStaysInTheWindows() {
        line(0, 60); line(10, 5);
        for (int x = 0; x < 50; x++) source(x, 65, 0);
        for (int x = 0; x < 5; x++) { source(x, 65, 10); sink(x, 63, 10); sink(x, 63, 0); }
        var table = table(null);
        assertEquals(1, table.members.size());
        assertEquals(50, table.members.getFirst().sources.length);
        for (int s : table.members.getFirst().sources) assertEquals(0, table.view.sources().get(s).position().getZ());
    }

    @Test
    void aSmallNetworkThatSharesASourceWithALargeOneGoesWithIt() {
        line(0, 60); line(2, 5);   // the block at z 1 touches both
        for (int x = 0; x < 40; x++) source(x, 65, 0);
        source(2, 64, 1);
        sink(3, 63, 0); sink(4, 63, 2);
        var table = table(null);
        assertEquals(2, table.members.size());
        int shared = sources.size() - 1;
        for (var member : table.members) assertTrue(Arrays.stream(member.sources).anyMatch(s -> s == shared));
    }

    @Test
    void aBatteryIsOneBlockAndATouchedMachineWithoutACableBelongsToItsSource() {
        line(0, 60);
        for (int x = 0; x < 40; x++) source(x, 65, 0);
        var battery = new BlockPos(50, 65, 0);
        sources.add(block(battery, 0, 1 << Direction.DOWN.ordinal()));
        sinks.add(block(battery, 1 << Direction.DOWN.ordinal(), 0));
        sink(7, 66, 0);   // on top of source 7, no cable
        sink(9, 63, 0);
        var member = table(null).members.getFirst();
        int self = member.sources.length - 1;
        assertEquals(0, member.plan.own()[self]);
        assertEquals(self, member.plan.giver()[0]);
        assertEquals(3, member.receivers.length);
        // the block above source 7 has no place on the cables
        assertArrayEquals(new int[] {-1, -1}, new int[] {member.plan.own()[7], member.plan.giver()[2]});
    }

    @Test
    void anUnchangedRunKeepsWhatItLearned() {
        line(0, 60); line(10, 60);
        for (int x = 0; x < 50; x++) { source(x, 65, 0); source(x, 65, 10); }
        sink(3, 63, 0); sink(3, 63, 10);
        var first = table(null);
        assertEquals(2, first.members.size());
        cables.put(new ConductorRegistry.Position(60, 64, 10), 25);   // a longer second line
        var second = table(first);
        assertSame(first.members.get(0).plan, second.members.get(0).plan);
        assertNotSame(first.members.get(1).plan, second.members.get(1).plan);
        assertEquals(61, second.members.get(1).cables.size());
    }

    @Test
    void aTransformerBetweenTwoRunsIsReadAgainAfterEach() {
        line(0, 60); line(2, 60);
        for (int x = 0; x < 50; x++) { source(x, 65, 0); source(x, 65, 2); }
        var between = new BlockPos(30, 64, 1);
        sinks.add(block(between, 1 << Direction.NORTH.ordinal(), 0));
        sources.add(block(between, 0, 1 << Direction.SOUTH.ordinal()));
        sink(5, 63, 0); sink(5, 63, 2);
        var table = table(null);
        assertEquals(2, table.members.size());
        assertTrue(table.reached(between));
        assertTrue(!table.reached(new BlockPos(5, 63, 0)));
    }
}
