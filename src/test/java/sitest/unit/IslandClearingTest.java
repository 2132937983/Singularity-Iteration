package sitest.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.core.runtime.energy.engine.ConductorGraph;
import com.miophas.singularity_iteration.core.runtime.energy.engine.DispatchRule;
import com.miophas.singularity_iteration.core.runtime.energy.engine.DomainDistributor;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import com.miophas.singularity_iteration.core.runtime.energy.engine.FairShareDistributor;
import com.miophas.singularity_iteration.core.runtime.energy.engine.FairShareDistributor.LineLoss;
import com.miophas.singularity_iteration.core.runtime.energy.engine.FlowTree;
import com.miophas.singularity_iteration.core.runtime.energy.engine.IslandClearing;
import com.miophas.singularity_iteration.core.runtime.energy.engine.IslandFlow;
import com.miophas.singularity_iteration.core.runtime.energy.engine.RouteCosts;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** 0.1.11.472: the clearing of a whole island against the window ({@link FairShareDistributor}), and its own books at any size. */
class IslandClearingTest {
    /** An island: cables, and blocks that hang on them. A storage block is a source and a receiver at one cable. */
    private record Island(ConductorGraph graph, FlowTree tree, int[] sourceAt, int[] receiverAt, int[] own,
                          List<FairShareDistributor.Source> sources, List<FairShareDistributor.Receiver> receivers) {
        IslandClearing.Plan plan() {
            return new IslandClearing.Plan(tree, nodes(tree, sourceAt), nodes(tree, receiverAt), own, new int[sourceAt.length][]);
        }
        FairShareDistributor.Round window(LineLoss loss, long rotation) {
            int[] ids = new int[sourceAt.length];
            var routes = new ArrayList<RouteCosts>();
            for (int s = 0; s < ids.length; s++) { ids[s] = s; routes.add(graph.routesFrom(sourceAt[s])); }
            var shared = new ArrayList<DomainDistributor.SharedStorage>();
            for (int s = 0; s < own.length; s++) if (own[s] >= 0) shared.add(new DomainDistributor.SharedStorage(s, own[s], Long.MAX_VALUE / 4));
            return FairShareDistributor.allocate(sources, List.of(new DomainDistributor.Domain(ids, routes)), receiverAt, receivers, shared, loss, rotation);
        }
    }

    private static int[] nodes(FlowTree tree, int[] at) { return Arrays.stream(at).map(tree::nodeAt).toArray(); }

    /** A random cable tree (with {@code loops} more links), generators, storage and machines. */
    private static Island random(Random random, int cables, int generators, int storages, int machines, int loops, int bits, boolean onePacket, boolean wild) {
        long[] losses = new long[cables];
        for (int i = 0; i < cables; i++) losses[i] = random.nextInt(400);
        var links = new ArrayList<int[]>();
        var used = new java.util.HashSet<Long>();
        for (int i = 1; i < cables; i++) { int to = Math.max(0, i - 1 - random.nextInt(random.nextInt(4) == 0 ? 20 : 1)); links.add(new int[] {to, i}); used.add((long) to * cables + i); }
        for (int i = 0; i < loops; i++) {
            int a = random.nextInt(cables), b = random.nextInt(cables);
            if (a != b && used.add((long) Math.min(a, b) * cables + Math.max(a, b))) links.add(new int[] {Math.min(a, b), Math.max(a, b)});
        }
        var graph = new ConductorGraph(losses, links.toArray(int[][]::new));
        var sources = new ArrayList<FairShareDistributor.Source>();
        var receivers = new ArrayList<FairShareDistributor.Receiver>();
        int[] sourceAt = new int[generators + storages], receiverAt = new int[storages + machines], own = new int[generators + storages];
        Arrays.fill(own, -1);
        for (int i = 0; i < generators; i++) {
            sourceAt[i] = random.nextInt(cables);
            sources.add(new FairShareDistributor.Source(amount(random, bits), onePacket ? 512 : 32L << 2 * random.nextInt(6), 0, wild ? random.nextInt(3) : 0, !wild || random.nextInt(5) > 0,
                -1, -1, 0, wild && random.nextInt(3) == 0 ? 60 : DispatchRule.NO_LIMIT));
        }
        for (int i = 0; i < storages; i++) {
            int s = generators + i, fill = random.nextInt(101), group = wild && random.nextInt(3) == 0 ? random.nextInt(3) : -1;
            sourceAt[s] = receiverAt[i] = random.nextInt(cables);
            own[s] = i;
            int bus = wild ? random.nextInt(2) : -1;
            sources.add(new FairShareDistributor.Source(amount(random, bits), onePacket ? 512 : 32L << 2 * random.nextInt(6), 1, wild ? 1 + random.nextInt(2) : 1, wild, group, bus, fill,
                DispatchRule.NO_LIMIT, fill < 25 ? 0 : 2));   // 0.1.11.475: storage that is almost empty keeps the rest for critical loads
            var room = amount(random, bits);
            receivers.add(new FairShareDistributor.Receiver(room, amount(random, bits).min(room), 1, EnergyAmount.ZERO, wild ? random.nextInt(3) : 1, !wild || random.nextInt(4) > 0, group, bus, fill));
        }
        for (int i = 0; i < machines; i++) {
            receiverAt[storages + i] = random.nextInt(cables);
            var room = amount(random, bits);
            receivers.add(new FairShareDistributor.Receiver(room, random.nextInt(3) == 0 ? null : amount(random, bits).min(room), 0, EnergyAmount.ZERO, random.nextInt(3), true));
        }
        int[] contacts = new int[sourceAt.length + receiverAt.length];
        System.arraycopy(sourceAt, 0, contacts, 0, sourceAt.length);
        System.arraycopy(receiverAt, 0, contacts, sourceAt.length, receiverAt.length);
        return new Island(graph, FlowTree.of(graph.tree(0), contacts), sourceAt, receiverAt, own, sources, receivers);
    }

    private static EnergyAmount amount(Random random, int bits) {
        if (random.nextInt(8) == 0) return EnergyAmount.ZERO;
        return new EnergyAmount(random.nextLong() >>> Long.SIZE - 1 - random.nextInt(bits), random.nextLong() >>> Long.SIZE - EnergyAmount.FRACTION_BITS);
    }

    private static double eu(EnergyAmount amount) { return amount.whole() + amount.fraction() / (double) EnergyAmount.UNITS; }
    private static BigInteger units(EnergyAmount amount) {
        return BigInteger.valueOf(amount.whole()).multiply(BigInteger.valueOf(EnergyAmount.UNITS)).add(BigInteger.valueOf(amount.fraction()));
    }

    /** The books: what the sources gave is what arrived and what was lost; nobody gave or took more than it may. */
    private static void books(Island island, IslandClearing.Result result) {
        var given = BigInteger.ZERO; var taken = units(result.dissipated());
        double fromMakers = 0, onlyMakers = 0;
        for (int s = 0; s < island.sources.size(); s++) {
            var debit = result.debit(s);
            given = given.add(units(debit));
            assertTrue(debit.compareTo(island.sources.get(s).budget()) <= 0, "a source gave more than it has");
            if (island.sources.get(s).sourceClass() == 0) fromMakers += eu(debit);
        }
        for (int r = 0; r < island.receivers.size(); r++) {
            var credit = result.credit(r);
            taken = taken.add(units(credit));
            var receiver = island.receivers.get(r);
            double room = eu(receiver.room());
            for (int s = 0; s < island.own.length; s++) if (island.own[s] == r) room += eu(result.debit(s));
            assertTrue(eu(credit) <= room * (1 + 1e-12), "a receiver took more than it has room for");
            if (!receiver.fromStorage()) onlyMakers += eu(credit);
        }
        assertEquals(given, taken, "debits = credits + losses");
        // the second step pairs by amount, and the loss that the first step expected is not the one that it finds: a store can
        // carry that difference further than planned (3 of 9000 settlements, below 0.05 % of the loss); without loss it is exact
        assertTrue(onlyMakers <= fromMakers * (1 + 1e-9) + 0.01 * eu(result.dissipated()), "energy of a storage block went to one that takes none");
        assertTrue(result.deliveries() <= 3 * (island.sources.size() + island.receivers.size()), "deliveries " + result.deliveries());
        double arrived = 0, lost = 0;   // the meter of the cables and the totals of the sources are made of these two
        for (int d = 0; d < result.deliveries(); d++) {
            arrived += result.arrived(d);
            lost += result.lostOn(d);
            if (result.meeting(d) < 0) assertEquals(0, result.lostOn(d), 0, "two blocks that touch lose nothing");
            assertTrue(result.arrived(d) >= 0 && result.lostOn(d) >= 0);
        }
        assertEquals(eu(result.dissipated()), lost, 1e-9 * Math.max(1, lost), "the losses of the deliveries are the loss of the line");
        assertEquals(arrived, island.receivers.isEmpty() ? 0 : sumCredit(island, result), 1e-6 * Math.max(1, arrived));
    }

    private static double sumCredit(Island island, IslandClearing.Result result) {
        double sum = 0;
        for (int r = 0; r < island.receivers.size(); r++) sum += eu(result.credit(r));
        return sum;
    }

    @Test
    void withoutLossEveryReceiverGetsWhatTheWindowGivesIt() {
        for (int seed = 0; seed < 3000; seed++) {
            var random = new Random(seed);
            var island = random(random, 2 + random.nextInt(60), 1 + random.nextInt(8), random.nextInt(4), 1 + random.nextInt(12), random.nextInt(4), 20, false, false);
            var clearing = IslandClearing.settle(island.plan(), island.sources, island.receivers, LineLoss.LOSSLESS, seed);
            var window = island.window(LineLoss.LOSSLESS, seed);
            books(island, clearing);
            // which of two equal storage blocks pays is a matter of turns in the window; here both pay the same part
            double stored = 0, windowStored = 0;
            for (int r = 0; r < island.receivers.size(); r++) {
                double ours = eu(clearing.credit(r)), theirs = eu(window.credit(r));
                if (island.receivers.get(r).receiverClass() == 1) { stored += ours; windowStored += theirs; }
                else assertEquals(theirs, ours, 1e-3, "seed " + seed + " receiver " + r);
            }
            for (int s = 0; s < island.own.length; s++) if (island.own[s] >= 0) { stored -= eu(clearing.debit(s)); windowStored -= eu(window.debit(s)); }
            assertEquals(windowStored, stored, 1e-2, "seed " + seed + " storage");
            double makers = 0, windowMakers = 0;
            for (int s = 0; s < island.sources.size(); s++) if (island.own[s] < 0) { makers += eu(clearing.debit(s)); windowMakers += eu(window.debit(s)); }
            assertEquals(windowMakers, makers, 1e-2, "seed " + seed + " generators");
        }
    }

    @Test
    void withLossNoMoreIsLostAndNoLessArrives() {
        double lost = 0, windowLost = 0, came = 0, windowCame = 0;
        int worse = 0;
        for (int seed = 0; seed < 3000; seed++) {
            var random = new Random(seed);
            var island = random(random, 2 + random.nextInt(60), 1 + random.nextInt(8), random.nextInt(4), 1 + random.nextInt(12), 0, 20, true, false);
            var plan = island.plan();
            IslandClearing.Result clearing = null;
            for (int tick = 0; tick < 4; tick++) clearing = IslandClearing.settle(plan, island.sources, island.receivers, LineLoss.PROPORTIONAL, seed + tick);
            var window = island.window(LineLoss.PROPORTIONAL, seed);
            books(island, clearing);
            double ours = 0, theirs = 0;
            for (int r = 0; r < island.receivers.size(); r++) { ours += eu(clearing.credit(r)); theirs += eu(window.credit(r)); }
            for (int s = 0; s < island.own.length; s++) if (island.own[s] >= 0) { ours -= eu(clearing.debit(s)); theirs -= eu(window.debit(s)); }
            came += ours; windowCame += theirs;
            lost += eu(clearing.dissipated()); windowLost += eu(window.dissipated());
            if (ours < theirs - 0.005 * Math.abs(theirs) - 1) worse++;
        }
        System.out.printf("arrived %.0f (window %.0f), lost %.0f (window %.0f), worse in %d of 3000%n", came, windowCame, lost, windowLost, worse);
        assertTrue(lost <= windowLost, lost + " lost, the window " + windowLost);
        assertTrue(came >= windowCame * 0.999, came + " arrived, in the window " + windowCame);
    }

    /** Rings, ladders and plates: a tree misses the links that close a loop, and must not make the players pay for it. */
    @Test
    void loopsCostNoMoreThanInTheWindow() {
        var random = new Random(3);
        double worst = 0;
        for (int shape = 0; shape < 3; shape++) {
            double lost = 0, windowLost = 0, came = 0, windowCame = 0;
            for (int round = 0; round < 60; round++) {
                int side = shape == 2 ? 8 : 60, cables = shape == 0 ? 120 : shape == 1 ? 120 : 64;
                var links = new ArrayList<int[]>();
                for (int i = 0; i < cables; i++) {
                    if (shape == 0) links.add(new int[] {i, (i + 1) % cables});
                    else { if (i % side != side - 1) links.add(new int[] {i, i + 1}); if (i + side < cables && (shape == 2 || i % 6 == 0)) links.add(new int[] {i, i + side}); }
                }
                long[] losses = new long[cables];
                Arrays.fill(losses, 200);
                var graph = new ConductorGraph(losses, links.toArray(int[][]::new));
                int s = 8, r = 12;
                int[] sourceAt = random.ints(s, 0, cables).toArray(), receiverAt = random.ints(r, 0, cables).toArray(), own = new int[s];
                Arrays.fill(own, -1);
                var sources = new ArrayList<FairShareDistributor.Source>(); var receivers = new ArrayList<FairShareDistributor.Receiver>();
                for (int i = 0; i < s; i++) sources.add(new FairShareDistributor.Source(new EnergyAmount(128, 0), 128, 0));
                for (int i = 0; i < r; i++) receivers.add(new FairShareDistributor.Receiver(new EnergyAmount(1000, 0), new EnergyAmount(32 + random.nextInt(64), 0), 0));
                int[] contacts = Arrays.copyOf(sourceAt, s + r);
                System.arraycopy(receiverAt, 0, contacts, s, r);
                var island = new Island(graph, FlowTree.of(graph.tree(0), contacts), sourceAt, receiverAt, own, sources, receivers);
                var plan = island.plan();
                IslandClearing.Result result = null;
                for (int t = 0; t < 4; t++) result = IslandClearing.settle(plan, sources, receivers, LineLoss.PROPORTIONAL, t);
                var window = island.window(LineLoss.PROPORTIONAL, 0);
                lost += eu(result.dissipated()); windowLost += eu(window.dissipated());
                came += sumCredit(island, result);
                for (int i = 0; i < r; i++) windowCame += eu(window.credit(i));
            }
            System.out.printf("shape %d: lost %.1f (window %.1f), arrived %.1f (window %.1f)%n", shape, lost, windowLost, came, windowCame);
            worst = Math.max(worst, lost / windowLost);
        }
        assertTrue(worst <= 1.0, "a loop costs " + worst + " times the window's loss");
    }

    /** Who was placed or loaded first must not matter: the same blocks in another order get the same. */
    @Test
    void theOrderOfTheBlocksDoesNotMatter() {
        for (int seed = 0; seed < 300; seed++) {
            var random = new Random(seed);
            var island = random(random, 80, 40 + random.nextInt(40), 0, 100, 0, 16, true, false);
            var first = IslandClearing.settle(island.plan(), island.sources, island.receivers, LineLoss.LOSSLESS, 5);
            int n = island.receivers.size(), m = island.sources.size();
            var toOrder = new ArrayList<Integer>(); var fromOrder = new ArrayList<Integer>();
            for (int i = 0; i < n; i++) toOrder.add(i);
            for (int i = 0; i < m; i++) fromOrder.add(i);
            java.util.Collections.shuffle(toOrder, random); java.util.Collections.shuffle(fromOrder, random);
            var mixed = new Island(island.graph, island.tree, fromOrder.stream().mapToInt(i -> island.sourceAt[i]).toArray(), toOrder.stream().mapToInt(i -> island.receiverAt[i]).toArray(),
                island.own, fromOrder.stream().map(island.sources::get).toList(), toOrder.stream().map(island.receivers::get).toList());
            var second = IslandClearing.settle(mixed.plan(), mixed.sources, mixed.receivers, LineLoss.LOSSLESS, 5);
            for (int i = 0; i < n; i++) assertEquals(eu(first.credit(toOrder.get(i))), eu(second.credit(i)), 1e-4, "seed " + seed + " receiver " + i);
            for (int i = 0; i < m; i++) assertEquals(eu(first.debit(fromOrder.get(i))), eu(second.debit(i)), 1e-4, "seed " + seed + " source " + i);
        }
    }

    /** At the edge of its capacity a network gives every block the same share tick after tick. */
    @Test
    void aScarceNetworkDoesNotSwing() {
        for (int seed = 0; seed < 100; seed++) {
            var random = new Random(seed);
            var island = random(random, 120, 40, 0, 150, seed % 3, 14, true, false);
            var plan = island.plan();
            for (int t = 0; t < 10; t++) IslandClearing.settle(plan, island.sources, island.receivers, LineLoss.PROPORTIONAL, t);
            double[] least = new double[island.receivers.size()], most = new double[least.length];
            Arrays.fill(least, Double.MAX_VALUE);
            for (int t = 10; t < 60; t++) {
                var result = IslandClearing.settle(plan, island.sources, island.receivers, LineLoss.PROPORTIONAL, t);
                for (int r = 0; r < least.length; r++) { double eu = eu(result.credit(r)); least[r] = Math.min(least[r], eu); most[r] = Math.max(most[r], eu); }
            }
            for (int r = 0; r < least.length; r++) assertTrue(most[r] - least[r] <= 0.01 * most[r] + 0.01, "seed " + seed + ": receiver " + r + " swings from " + least[r] + " to " + most[r]);
        }
    }

    /** 0.1.11.476: a flywheel gives only what nobody else can, is filled before the batteries and never fills them: in both engines. */
    @Test
    void storesForHighPowerComeLastAndAreFilledFirst() {
        var graph = new ConductorGraph(new long[3], new int[][] {{0, 1}, {1, 2}});
        long packet = 2048;
        int[][] cases = {   // generator, load, fill of the battery and of the wheel; what they give or get (+), in packets
            {4, 2, 80, 50, -3, +5},     // a surplus is shared, and a battery that is half full or more fills the wheel
            {1, 2, 80, 50, -4, +3},     // the battery carries what is missing first
            {1, 9, 80, 50, -4, -4},     // a peak: the battery gives all it can, the wheel the rest
            {2, 2, 80, 50, -4, +4},     // no surplus: the battery alone fills it
            {2, 2, 20, 50, +0, +0},     // an emptier one keeps what it has
            {4, 2, 20, 99, +2, +0},     // the wheel is full: the battery is next
            {2, 2, 20, 100, +0, +0},    // and the wheel never charges it
        };
        for (int[] c : cases) {
            var sources = List.of(new FairShareDistributor.Source(new EnergyAmount(c[0] * packet, 0), packet, 0),
                new FairShareDistributor.Source(new EnergyAmount(4 * packet, 0), packet, 1, 1, true, -1, 0, c[2]),
                new FairShareDistributor.Source(new EnergyAmount(16 * packet, 0), packet, 1, DispatchRule.PEAK_RANK, true, -1, 0, DispatchRule.PEAK_GIVES));
            var receivers = List.of(new FairShareDistributor.Receiver(new EnergyAmount(4 * packet, 0), new EnergyAmount(4 * packet, 0), 1, EnergyAmount.ZERO, 1, true, -1, 0, c[2]),
                new FairShareDistributor.Receiver(new EnergyAmount(c[3] >= 99 ? 0 : 16 * packet, 0), new EnergyAmount(16 * packet, 0), 1, EnergyAmount.ZERO, 1, true, -1, 0, DispatchRule.peakTakes(c[3])),
                new FairShareDistributor.Receiver(new EnergyAmount(c[1] * packet, 0), new EnergyAmount(c[1] * packet, 0), 0));
            int[] sourceAt = {0, 1, 2}, receiverAt = {1, 2, 0}, own = {-1, 0, 1};
            var island = new Island(graph, FlowTree.of(graph.tree(0), new int[] {0, 1, 2, 1, 2, 0}), sourceAt, receiverAt, own, sources, receivers);
            var plan = island.plan();
            for (int t = 0; t < 6; t++) {
                var whole = IslandClearing.settle(plan, sources, receivers, LineLoss.LOSSLESS, t);
                var window = island.window(LineLoss.LOSSLESS, t);
                String what = Arrays.toString(c) + " at " + t;
                assertEquals(c[1] * packet, eu(whole.credit(2)), 1e-3, "load, " + what);
                assertEquals(c[1] * packet, eu(window.credit(2)), 1e-3, "load in the window, " + what);
                for (int k = 0; k < 2; k++) {
                    assertEquals(c[4 + k] * packet, eu(whole.credit(k)) - eu(whole.debit(1 + k)), 1e-3, (k == 0 ? "battery, " : "wheel, ") + what);
                    assertEquals(c[4 + k] * packet, eu(window.credit(k)) - eu(window.debit(1 + k)), 1e-3, (k == 0 ? "battery in the window, " : "wheel in the window, ") + what);
                }
            }
        }
    }

    /** 0.1.11.477: a substation gives after the generators, charges only with what it may, and never a fuller station: in both engines. */
    @Test
    void aSubstationGivesItsPlaceToTheLineFirst() {
        var graph = new ConductorGraph(new long[3], new int[][] {{0, 1}, {1, 2}});
        long p = 2048;
        int[][] cases = {   // generator, load, what the station may charge with, its level, that of the other, what the other asks; generator, station give; battery, other get
            {2, 2, 0, 60, 70, 0,  2, 0, 0, 0},      // the line helps itself
            {2, 2, 4, 70, 70, 0,  2, 4, 4, 0},      // and the station charges its battery
            {1, 3, 4, 70, 70, 0,  1, 4, 2, 0},      // the station adds the rest, and charges with what is left of the part it may
            {0, 2, 0, 50, 50, 0,  0, 2, 0, 0},      // below the upper mark it charges nothing
            {0, 0, 0, 50, 20, 3,  0, 3, 0, 3},      // an emptier station gets what it asks for
            {0, 0, 0, 22, 20, 3,  0, 0, 0, 0},      // one that is hardly emptier nothing
            {0, 1, 8, 90, 30, 2,  0, 8, 4, 3},      // loads and the other station first, then batteries and the other's room
        };
        for (int[] c : cases) {
            long budget = 8 * p;
            var sources = List.of(new FairShareDistributor.Source(new EnergyAmount(c[0] * p, 0), p, 0),
                new FairShareDistributor.Source(new EnergyAmount(budget, 0), p, 0, 0, true, 7, 1, c[3], DispatchRule.NO_LIMIT, 2, new EnergyAmount(budget - c[2] * p, 0)));
            var receivers = List.of(new FairShareDistributor.Receiver(new EnergyAmount(c[1] * p, 0), new EnergyAmount(c[1] * p, 0), 0),
                new FairShareDistributor.Receiver(new EnergyAmount(4 * p, 0), new EnergyAmount(4 * p, 0), 1, EnergyAmount.ZERO, 1, true, -1, 0, 40),
                new FairShareDistributor.Receiver(new EnergyAmount(3 * p, 0), new EnergyAmount(3 * p, 0), 1, new EnergyAmount(c[5] * p, 0), 1, true, 8, 1, c[4], 100),
                new FairShareDistributor.Receiver(new EnergyAmount(4 * p, 0), new EnergyAmount(4 * p, 0), 1, new EnergyAmount(4 * p, 0), 1, true, 7, 1, 0, 100));   // a cabinet of the same station
            if (c[0] > 0) receivers = List.of(receivers.get(0), receivers.get(1), new FairShareDistributor.Receiver(EnergyAmount.ZERO, EnergyAmount.ZERO, 1), new FairShareDistributor.Receiver(EnergyAmount.ZERO, EnergyAmount.ZERO, 1));
            int[] sourceAt = {0, 1}, receiverAt = {2, 0, 1, 2}, own = {-1, -1};
            var island = new Island(graph, FlowTree.of(graph.tree(0), new int[] {0, 1, 2, 0, 1, 2}), sourceAt, receiverAt, own, sources, receivers);
            var plan = island.plan();
            for (int t = 0; t < 4; t++) {
                var whole = IslandClearing.settle(plan, sources, receivers, LineLoss.LOSSLESS, t);
                var window = island.window(LineLoss.LOSSLESS, t);
                String what = Arrays.toString(c) + " at " + t;
                double[] clearing = {eu(whole.debit(0)), eu(whole.debit(1)), eu(whole.credit(1)), eu(whole.credit(2)), eu(whole.credit(3))};
                double[] round = {eu(window.debit(0)), eu(window.debit(1)), eu(window.credit(1)), eu(window.credit(2)), eu(window.credit(3))};
                double[] right = {c[6] * p, c[7] * p, c[8] * p, c[9] * p, 0};
                org.junit.jupiter.api.Assertions.assertArrayEquals(right, clearing, 1e-3, what + ": " + Arrays.toString(clearing));
                org.junit.jupiter.api.Assertions.assertArrayEquals(right, round, 1e-3, what + " in the window: " + Arrays.toString(round));
            }
        }
    }

    @Test
    void theBooksAreExactForEveryRuleAndSize() {
        for (int seed = 0; seed < 3000; seed++) {
            var random = new Random(seed);
            int bits = 1 + random.nextInt(61);
            var island = random(random, 1 + random.nextInt(80), 1 + random.nextInt(60), random.nextInt(20), 1 + random.nextInt(60), random.nextInt(8), bits, false, true);
            var plan = island.plan();
            for (int tick = 0; tick < 3; tick++) books(island, IslandClearing.settle(plan, island.sources, island.receivers, seed % 3 == 0 ? LineLoss.LOSSLESS : LineLoss.PROPORTIONAL, seed + tick));
        }
    }

    @Test
    void theTreeHoldsTheOnlyWayWithoutLoopsAndNeverAShorterOneWithThem() {
        for (int seed = 0; seed < 300; seed++) {
            var random = new Random(seed);
            int loops = seed % 2 == 0 ? 0 : 1 + random.nextInt(6);
            var island = random(random, 2 + random.nextInt(120), 4, 0, 6, loops, 10, true, false);
            var tree = island.graph.tree(0);
            assertEquals(!tree.loops || loops > 0, true);
            for (int s : island.sourceAt) {
                var routes = island.graph.routesFrom(s);
                for (int r : island.receiverAt) {
                    long way = way(tree, island.graph, s, r);
                    if (!tree.loops) assertEquals(routes.lossMilliTo(r), way); else assertTrue(way >= routes.lossMilliTo(r));
                }
            }
        }
    }

    private static long way(ConductorGraph.Tree tree, ConductorGraph graph, int a, int b) {
        var flow = FlowTree.of(tree, new int[] {a, b});
        // one source at a, one receiver at b, a packet so large that the loss is small: the delivery tells the loss of its way
        var plan = new IslandClearing.Plan(flow, new int[] {flow.nodeAt(a)}, new int[] {flow.nodeAt(b)}, new int[] {-1}, new int[1][]);
        var result = IslandClearing.settle(plan, List.of(new FairShareDistributor.Source(new EnergyAmount(1L << 40, 0), 1L << 30, 0)),
            List.of(new FairShareDistributor.Receiver(new EnergyAmount(1L << 30, 0), null, 0)), LineLoss.PROPORTIONAL, 0);
        return Math.round(result.lostOn(0) * 1000);
    }

    @Test
    void everyCableShowsWhatItsDeliveriesCarry() {
        for (int seed = 0; seed < 600; seed++) {
            var random = new Random(seed);
            int cables = 2 + random.nextInt(50);
            var island = random(random, cables, 1 + random.nextInt(12), random.nextInt(4), 1 + random.nextInt(16), 0, 20, false, false);
            var plan = island.plan();
            var result = IslandClearing.settle(plan, island.sources, island.receivers, LineLoss.PROPORTIONAL, seed);
            double[] packet = island.sources.stream().mapToDouble(x -> Math.min((double) x.packet(), eu(x.budget()))).toArray();
            var flow = new IslandFlow(plan, result, packet);
            double[] energy = new double[cables], highest = new double[cables], exposure = new double[cables];
            for (int d = 0; d < result.deliveries(); d++) {
                int s = result.source(d);
                double eu = result.arrived(d);
                island.graph.routesFrom(island.sourceAt[s]).visitPath(island.receiverAt[result.receiver(d)], c -> {
                    energy[c] += eu; highest[c] = Math.max(highest[c], packet[s]); exposure[c] += packet[s];
                });
            }
            for (int c = 0; c < cables; c++) {
                assertEquals(energy[c], flow.energy(c), 1e-6 * (1 + energy[c]), "seed " + seed + " cable " + c);
                assertEquals(highest[c], flow.highest(c), 1e-9, "seed " + seed + " cable " + c);
                assertEquals(exposure[c], flow.exposure(c, 0), 1e-6 * (1 + exposure[c]), "seed " + seed + " cable " + c);
            }
        }
    }

    @Test
    void aWholeBaseInOneStep() {
        var random = new Random(7);
        var island = random(random, 20_000, 1_500, 500, 6_000, 0, 30, true, false);
        var plan = island.plan();
        for (int i = 0; i < 20; i++) IslandClearing.settle(plan, island.sources, island.receivers, LineLoss.PROPORTIONAL, i);
        long start = System.nanoTime();
        IslandClearing.Result result = null;
        for (int i = 0; i < 20; i++) result = IslandClearing.settle(plan, island.sources, island.receivers, LineLoss.PROPORTIONAL, i);
        double each = (System.nanoTime() - start) / 20e6;
        System.out.printf("2000 sources, 6500 receivers, 20000 cables: %.2f ms a tick, %d deliveries, %d nodes%n", each, result.deliveries(), island.tree.nodes());
        books(island, result);
        assertTrue(each < 50, each + " ms");
    }
}
