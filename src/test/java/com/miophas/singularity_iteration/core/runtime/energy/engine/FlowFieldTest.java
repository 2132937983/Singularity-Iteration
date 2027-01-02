package com.miophas.singularity_iteration.core.runtime.energy.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.core.runtime.energy.engine.ConductorRegistry.Position;
import com.miophas.singularity_iteration.core.runtime.energy.engine.Strokes.Stroke;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** 0.1.11.478: the way that the energy goes through the cables that somebody looks at, against the deliveries themselves. */
class FlowFieldTest {
    private static final int[][] STEPS = {{1, 0, 0}, {0, 1, 0}, {0, 0, 1}};

    private static ConductorRegistry registry(Iterable<Position> cables, Random random) {
        var registry = new ConductorRegistry(100_000, 4096);
        for (var at : cables) registry.put(at, random.nextInt(400));
        return registry;
    }

    /** A wild bush of cables in a box; {@code loops}: it may close on itself. */
    private static List<Position> bush(Random random, int cables, boolean loops) {
        var all = new LinkedHashSet<Position>();
        all.add(new Position(0, 0, 0));
        var list = new ArrayList<>(all);
        for (int tries = 0; all.size() < cables && tries < cables * 40; tries++) {
            var from = list.get(random.nextInt(3) == 0 ? random.nextInt(list.size()) : list.size() - 1);
            int axis = random.nextInt(3), way = random.nextBoolean() ? 1 : -1;
            var next = new Position(from.x() + way * STEPS[axis][0], from.y() + way * STEPS[axis][1], from.z() + way * STEPS[axis][2]);
            if (all.contains(next) || !loops && beside(all, next) != 1) continue;
            all.add(next);
            list.add(next);
        }
        return list;
    }

    private static int beside(HashSet<Position> all, Position at) {
        int count = 0;
        for (int[] s : STEPS) for (int way = -1; way < 2; way += 2) if (all.contains(new Position(at.x() + way * s[0], at.y() + way * s[1], at.z() + way * s[2]))) count++;
        return count;
    }

    /** What each cable gives the others more than it gets from them. */
    private static double given(FlowField field, Position at) {
        double out = 0;
        for (int axis = 0; axis < 3; axis++) {
            int[] s = STEPS[axis];
            out += field.flow(at, axis) - field.flow(new Position(at.x() - s[0], at.y() - s[1], at.z() - s[2]), axis);
        }
        return out;
    }

    private record Tick(ConductorRegistry registry, ConductorRegistry.Run run, IslandClearing.Plan plan, IslandClearing.Result result, int[] sourceAt, int[] receiverAt, IslandFlow flow) { }

    private static Tick settled(Random random, List<Position> cables) {
        var registry = registry(cables, random);
        var run = registry.snapshot().run(cables.getFirst());
        int sources = 1 + random.nextInt(8), receivers = 1 + random.nextInt(12);
        int[] sourceAt = random.ints(sources, 0, run.size()).toArray(), receiverAt = random.ints(receivers, 0, run.size()).toArray(), own = new int[sources];
        Arrays.fill(own, -1);
        var tree = FlowTree.of(run.tree(), java.util.stream.IntStream.concat(Arrays.stream(sourceAt), Arrays.stream(receiverAt)).toArray());
        var plan = new IslandClearing.Plan(tree, Arrays.stream(sourceAt).map(tree::nodeAt).toArray(), Arrays.stream(receiverAt).map(tree::nodeAt).toArray(), own, new int[sources][]);
        var give = new ArrayList<FairShareDistributor.Source>();
        var take = new ArrayList<FairShareDistributor.Receiver>();
        for (int i = 0; i < sources; i++) give.add(new FairShareDistributor.Source(new EnergyAmount(1 + random.nextInt(5000), 0), 32L << 2 * random.nextInt(4), 0));
        for (int i = 0; i < receivers; i++) take.add(new FairShareDistributor.Receiver(new EnergyAmount(1 + random.nextInt(3000), 0), null, 0));
        var result = IslandClearing.settle(plan, give, take, FairShareDistributor.LineLoss.PROPORTIONAL, random.nextInt(100));
        double[] packet = new double[sources];
        Arrays.fill(packet, 32);
        return new Tick(registry, run, plan, result, sourceAt, receiverAt, new IslandFlow(plan, result, packet));
    }

    private static void take(FlowField field, Tick tick, IslandFlow flow) {
        field.sort(tick.registry::islandAt, tick.registry.revision() * 31 + tick.registry.rebuildCount());
        field.take(tick.run, flow);
    }

    /** One line along X from {@code x}, with what 10 EU from its first to its last cable carry. */
    private record Line(List<Position> cables, ConductorRegistry.Run run, IslandFlow flow) {
        static List<Position> at(int row, int length) { return java.util.stream.IntStream.range(0, length).mapToObj(x -> new Position(x, 0, row * 2)).toList(); }
        static Line of(ConductorRegistry registry, List<Position> cables) {
            var run = registry.snapshot().run(cables.getFirst());
            int from = run.index(cables.getFirst()), to = run.index(cables.getLast());
            var tree = FlowTree.of(run.tree(), new int[] {from, to});
            var plan = new IslandClearing.Plan(tree, new int[] {tree.nodeAt(from)}, new int[] {tree.nodeAt(to)}, new int[] {-1}, new int[1][]);
            var result = IslandClearing.settle(plan, List.of(new FairShareDistributor.Source(new EnergyAmount(1000, 0), 32, 0)), List.of(new FairShareDistributor.Receiver(new EnergyAmount(10, 0), null, 0)),
                FairShareDistributor.LineLoss.PROPORTIONAL, 0);
            return new Line(cables, run, new IslandFlow(plan, result, new double[] {32}));
        }
    }

    /** 0.1.11.487: many runs in one view, and edits while it is open: each cable shows what its own run carries, and none of it is lost or counted twice. */
    @Test
    void manyRunsAndEditsInOneView() {
        var registry = new ConductorRegistry(100_000, 4096);
        for (int row = 0; row < 40; row++) for (var at : Line.at(row, 12)) registry.put(at, 0);
        var field = new FlowField();
        long now = 0;
        for (int round = 0; round < 12; round++) {
            int cut = round % 3 == 2 ? round : -1;      // now and then a cable of one row is gone
            if (cut >= 0) registry.remove(new Position(6, 0, cut * 2));
            var lines = new ArrayList<Line>();
            for (int row = 0; row < 40; row++) lines.add(Line.of(registry, row == cut ? Line.at(row, 6) : Line.at(row, 12)));
            for (int i = 0; i < FlowField.PART * FlowField.PARTS; i++, now++) {
                if (i % 10 == 0) for (int who = 0; who < 3; who++) for (int row = 0; row < 30; row++) field.watch(Line.at(row + who * 5, 12), now + 40);      // three watchers that see much of the same
                field.sort(registry::islandAt, registry.revision() * 31 + registry.rebuildCount());
                for (var line : lines) field.take(line.run, line.flow);
                field.advance(now);
            }
            for (int row = 0; row < 40; row++) for (int x = 0; x < 11; x++)
                assertEquals(row == cut && x > 4 ? 0 : 10, field.flow(new Position(x, 0, row * 2), 0), 1e-6, "round " + round + " row " + row + " x " + x);
            if (cut >= 0) registry.put(new Position(6, 0, cut * 2), 0);
        }
    }

    @Test
    void whatAWholeRunCarriesIsWhatItsDeliveriesCarry() {
        int moved = 0;
        for (int seed = 0; seed < 400; seed++) {
            var random = new Random(seed);
            boolean loops = seed % 2 == 1;
            var cables = bush(random, 2 + random.nextInt(70), loops);
            var tick = settled(random, cables);
            var whole = new FlowField();
            whole.watch(cables, 100);
            take(whole, tick, tick.flow);
            whole.advance(1);
            var single = new FlowField();   // the same tick, delivery by delivery along the shortest way, as the window does it
            single.watch(cables, 100);
            double[] gives = new double[tick.run.size()];
            for (int d = 0; d < tick.result.deliveries(); d++) {
                int from = tick.sourceAt[tick.result.source(d)], to = tick.receiverAt[tick.result.receiver(d)];
                double eu = tick.result.arrived(d);
                gives[from] += eu;
                gives[to] -= eu;
                single.way(tick.registry.snapshot().path(tick.run.position(from), tick.run.position(to))::visit, eu);
                moved++;
            }
            single.advance(1);
            for (var at : cables) {
                int i = tick.run.index(at);
                assertEquals(gives[i], given(whole, at), 1e-6, "seed " + seed + " the run at " + at);
                assertEquals(gives[i], given(single, at), 1e-6, "seed " + seed + " the deliveries at " + at);
                if (!tick.run.tree().loops) for (int axis = 0; axis < 3; axis++) assertEquals(single.flow(at, axis), whole.flow(at, axis), 1e-6, "seed " + seed + " " + at);
            }
        }
        assertTrue(moved > 1000, moved + " deliveries");
    }

    @Test
    void whoSeesAPartOfARunSeesTheSameThere() {
        for (int seed = 0; seed < 200; seed++) {
            var random = new Random(seed);
            var cables = bush(random, 10 + random.nextInt(60), seed % 2 == 1);
            var tick = settled(random, cables);
            var part = cables.stream().filter(at -> at.x() > -2 && at.z() < 3).toList();
            var all = new FlowField();
            var some = new FlowField();
            all.watch(cables, 100);
            some.watch(part, 100);
            for (var field : List.of(all, some)) { take(field, tick, tick.flow); field.advance(1); }
            for (var at : part) for (int axis = 0; axis < 3; axis++) {
                int[] s = STEPS[axis];
                if (part.contains(new Position(at.x() + s[0], at.y() + s[1], at.z() + s[2]))) assertEquals(all.flow(at, axis), some.flow(at, axis), 1e-9, "seed " + seed);
            }
        }
    }

    @Test
    void theArrowPointsFromTheSourceToTheLoad() {
        for (int way = -1; way < 2; way += 2) for (int axis = 0; axis < 3; axis++) {
            var cables = new ArrayList<Position>();
            for (int i = 0; i < 6; i++) cables.add(new Position(way * i * STEPS[axis][0], way * i * STEPS[axis][1], way * i * STEPS[axis][2]));
            var registry = registry(cables, new Random(1));
            var field = new FlowField();
            field.watch(cables, 100);
            field.way(registry.snapshot().path(cables.getFirst(), cables.getLast())::visit, 32);
            field.advance(1);
            for (int i = 0; i < 5; i++) assertEquals(way * 32, field.flow(cables.get(way > 0 ? i : i + 1), axis), 1e-9);
        }
    }

    @Test
    void theMeanOfTwoSecondsAndNothingOnceNobodyLooks() {
        var a = new Position(0, 0, 0);
        var b = new Position(1, 0, 0);
        var field = new FlowField();
        assertFalse(field.active());
        field.step(a, b, 32);
        assertEquals(0, field.flow(a, 0));
        long now = 0;
        field.watch(List.of(a, b), 200);
        // a packet of 32 EU every fourth tick is 8 EU a tick, from the first second on
        for (; now < 120; now++) {
            if (now % 4 == 0) field.step(a, b, 32);
            field.advance(now);
            if (now >= 20) assertEquals(8, field.flow(a, 0), 1.7, "tick " + now);
        }
        // it turns round: within the window the arrow does too
        for (int i = 0; i < FlowField.PART * FlowField.PARTS; i++, now++) { field.step(b, a, 8); field.advance(now); }
        assertEquals(-8, field.flow(a, 0), 1e-9);
        // two that pass each other take away from each other
        for (int i = 0; i < FlowField.PART * FlowField.PARTS; i++, now++) { field.step(b, a, 8); field.step(a, b, 8); field.advance(now); }
        assertEquals(0, field.flow(a, 0), 1e-9);
        for (; now < 230; now++) field.advance(now);
        assertFalse(field.active());
        assertEquals(0, field.size());
    }

    @Test
    void straightCablesAreOneStroke() {
        var links = new ArrayList<Stroke>();
        for (int i = 0; i < 40; i++) links.add(new Stroke(i, 64, 5, 0, 1, 0, 12));   // a long line
        for (int i = 0; i < 6; i++) links.add(new Stroke(12, 64, 5 + i, 2, 1, 0, 0));   // an idle branch from its middle: the line goes on
        for (int i = 0; i < 4; i++) links.add(new Stroke(i, 64, 9, 0, 1, 1, i < 2 ? 3 : -3));   // two flows that meet
        links.add(new Stroke(40, 64, 5, 0, 1, 2, 12));   // another run does not go on with it
        for (int seed = 0; seed < 20; seed++) {
            Collections.shuffle(links, new Random(seed));
            assertEquals(List.of(new Stroke(0, 64, 5, 0, 31, 0, 12), new Stroke(31, 64, 5, 0, 9, 0, 12), new Stroke(12, 64, 5, 2, 6, 0, 0),
                new Stroke(0, 64, 9, 0, 2, 1, 3), new Stroke(2, 64, 9, 0, 2, 1, -3), new Stroke(40, 64, 5, 0, 1, 2, 12)), Strokes.join(links, 31));
        }
    }

    @Test
    void threeFigures() {
        assertEquals(0, Strokes.figures(0));
        assertEquals(1230, Strokes.figures(1234.4));
        assertEquals(-0.0123F, Strokes.figures(-0.012345));
        assertEquals(31.8F, Strokes.figures(31.84));
        assertEquals(1.57e9F, Strokes.figures(1.5671e9));
        assertEquals(0, Strokes.figures(Double.NaN));
    }

    /** Only the algorithm on this computer, not a server. */
    @Test
    void whatLookingCosts() {
        var random = new Random(3);
        var cables = bush(random, 20_000, false);
        var tick = settled(random, cables);
        var near = cables.subList(0, Math.min(2048, cables.size()));
        var field = new FlowField();
        field.watch(near, Long.MAX_VALUE);
        for (int i = 0; i < 400; i++) { take(field, tick, tick.flow); field.advance(i); }
        long start = System.nanoTime();
        for (int i = 0; i < 400; i++) { take(field, tick, new IslandFlow(tick.plan, tick.result, new double[8])); field.advance(i); }
        double each = (System.nanoTime() - start) / 400e6;
        System.out.printf("one watcher, %d of %d cables: %.3f ms a tick%n", near.size(), cables.size(), each);
        assertTrue(each < 10, each + " ms");
    }
}
