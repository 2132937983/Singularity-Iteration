package com.miophas.singularity_iteration.core.runtime.energy.facility;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.core.api.energy.facility.LoadFollower;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ConductorGraph;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import com.miophas.singularity_iteration.core.runtime.energy.engine.FairShareDistributor;
import com.miophas.singularity_iteration.core.runtime.energy.engine.FairShareDistributor.LineLoss;
import com.miophas.singularity_iteration.core.runtime.energy.engine.FlowTree;
import com.miophas.singularity_iteration.core.runtime.energy.engine.IslandClearing;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * 0.1.11.473: the case of the commission on paper: one station, five halls, thirty outputs of different voltage, six networks that know
 * nothing of each other. The account and the distribution are the real ones; blocks, chunks and ticks are played by this test.
 */
class FacilityScenarioTest {
    private static final class Store implements AccountLedger.Store {
        EnergyAmount held = EnergyAmount.ZERO; long capacity;
        @Override public EnergyAmount held() { return held; }
        @Override public void lend(long amount, long capacity, long in, long out) { held = EnergyAmount.of(amount); this.capacity = capacity; }
    }

    private static final class Network {
        final List<Store> stores = new ArrayList<>(); final List<AccountLedger.Port> ports = new ArrayList<>();
        final long packet; final long[] needs; final IslandClearing.Plan plan;
        boolean loaded = true;
        BigInteger arrived = BigInteger.ZERO, lost = BigInteger.ZERO;
        double lastServed;

        Network(Random random, int outputs, long packet, int packets, int machines, long need) {
            this.packet = packet;
            int cables = 200;
            long[] losses = new long[cables]; Arrays.fill(losses, 25);
            int[][] links = new int[cables - 1][];
            for (int i = 1; i < cables; i++) links[i - 1] = new int[] {i - 1, i};
            var graph = new ConductorGraph(losses, links);
            int[] from = random.ints(outputs, 0, cables).toArray(), to = random.ints(machines, 0, cables).toArray(), own = new int[outputs];
            Arrays.fill(own, -1);
            int[] contacts = Arrays.copyOf(from, outputs + machines);
            System.arraycopy(to, 0, contacts, outputs, machines);
            var tree = FlowTree.of(graph.tree(0), contacts);
            plan = new IslandClearing.Plan(tree, Arrays.stream(from).map(tree::nodeAt).toArray(), Arrays.stream(to).map(tree::nodeAt).toArray(), own, new int[outputs][]);
            needs = random.longs(machines, need / 2, need + 1).toArray();
            for (int i = 0; i < outputs; i++) { var store = new Store(); var port = new AccountLedger.Port(store); port.limits(packet * packets, 0); stores.add(store); ports.add(port); }
        }

        void settle(long tick) {
            if (!loaded) return;
            var sources = new ArrayList<FairShareDistributor.Source>(); var sinks = new ArrayList<FairShareDistributor.Receiver>();
            for (var store : stores) sources.add(new FairShareDistributor.Source(store.held, packet, 0));
            BigInteger wanted = BigInteger.ZERO;
            for (long need : needs) { sinks.add(new FairShareDistributor.Receiver(EnergyAmount.of(need), EnergyAmount.of(need), 0)); wanted = wanted.add(BigInteger.valueOf(need)); }
            var result = IslandClearing.settle(plan, sources, sinks, LineLoss.PROPORTIONAL, tick);
            BigInteger in = BigInteger.ZERO, out = BigInteger.ZERO;
            for (int s = 0; s < stores.size(); s++) { var store = stores.get(s); store.held = store.held.subtract(result.debit(s)); in = in.add(result.debit(s).units()); }
            for (int r = 0; r < needs.length; r++) out = out.add(result.credit(r).units());
            assertEquals(in, out.add(result.dissipated().units()));
            arrived = arrived.add(out); lost = lost.add(result.dissipated().units());
            lastServed = new java.math.BigDecimal(out).doubleValue() / Math.scalb(wanted.doubleValue(), EnergyAmount.FRACTION_BITS);
        }
    }

    @Test
    void oneStationSixNetworks() {
        var random = new Random(20270102);
        var account = new AccountLedger(EnergyAmount.of(5_000_000_000L), 40_000_000_000L);
        account.setReserve(100_000);
        var networks = List.of(
            new Network(random, 8, 2_097_152, 64, 200, 900_000), new Network(random, 6, 524_288, 64, 150, 200_000), new Network(random, 6, 131_072, 64, 120, 50_000),
            new Network(random, 5, 32_768, 64, 90, 12_000), new Network(random, 3, 2_048, 64, 60, 1_000), new Network(random, 2, 128, 64, 30, 60));
        for (var network : networks) for (var port : network.ports) account.add(port);
        assertEquals(30, account.portCount());
        var governor = new LoadFollower(0.5, 200);
        BigInteger made = BigInteger.ZERO, used = BigInteger.ZERO, start = account.balance().units();
        int halls = 5;
        long hall = 60_000_000;
        double least = Double.MAX_VALUE, most = 0;
        for (int tick = 0; tick < 3_000; tick++) {
            if (tick == 1_000) { networks.get(1).loaded = false; for (var port : networks.get(1).ports) account.remove(port); }   // its chunks unload
            if (tick == 1_200) { networks.get(1).loaded = true; for (var port : networks.get(1).ports) account.add(port); }
            if (tick == 1_500) halls = 1;   // four halls are damaged
            if (tick == 1_800) halls = 5;
            account.close(); account.nextTick(); account.open();
            used = used.add(EnergyAmount.of(account.consume(20_000, false)).units());
            boolean more = false;
            for (var port : account.ports()) more |= port.wantsMore() && port.gave().whole() < port.outLimit();
            long power = governor.next(account.gaveLastTick().toDouble() + 20_000, account.balance().toDouble(), account.capacity(), more, 0, halls * hall, hall / 50);
            for (int h = 0; h < halls; h++) made = made.add(EnergyAmount.of(account.generate(power / halls, false)).units());
            account.close(); account.open();
            for (var network : networks) network.settle(tick);
            if (tick > 2_600) { least = Math.min(least, governor.output()); most = Math.max(most, governor.output()); }
            if (tick > 2_600 || tick > 800 && tick < 1_500) for (var network : networks) if (network.loaded) assertTrue(network.lastServed > 0.97, "tick " + tick + ": a network gets only " + network.lastServed);
        }
        account.close();
        BigInteger out = BigInteger.ZERO;
        for (var network : networks) out = out.add(network.arrived).add(network.lost);
        assertEquals(start.add(made), account.balance().units().add(used).add(out), "every EU is somewhere");
        assertTrue(most - least < most * 0.02, "the generators swing between " + least + " and " + most);
        System.out.printf("30 outputs, 6 networks: %.0f EU/t, generators between %.0f and %.0f, level %.1f%%%n",
            new java.math.BigDecimal(out).doubleValue() / Math.scalb(3_000.0, EnergyAmount.FRACTION_BITS), least, most, 100.0 * account.balance().whole() / account.capacity());
    }
}
