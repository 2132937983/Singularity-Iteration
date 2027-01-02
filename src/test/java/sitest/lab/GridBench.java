// SPDX-License-Identifier: Apache-2.0
package sitest.lab;

import com.miophas.singularity_iteration.core.runtime.energy.engine.ConductorRegistry;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ConductorRegistry.Position;
import com.miophas.singularity_iteration.core.runtime.energy.engine.DispatchRule;
import com.miophas.singularity_iteration.core.runtime.energy.engine.DomainDistributor;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import com.miophas.singularity_iteration.core.runtime.energy.engine.FairShareDistributor;
import com.miophas.singularity_iteration.core.runtime.energy.engine.FairShareDistributor.LineLoss;
import com.miophas.singularity_iteration.core.runtime.energy.engine.FlowTree;
import com.miophas.singularity_iteration.core.runtime.energy.engine.IslandClearing;
import com.miophas.singularity_iteration.core.runtime.energy.engine.RouteCosts;
import com.miophas.singularity_iteration.core.runtime.energy.facility.AccountLedger;
import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.IntConsumer;

/**
 * 0.1.11.479: what the engine costs at twelve sizes of a grid, without the game. Every line is built in the {@link ConductorRegistry} of the mod and settled the way the game does it: one that
 * fits in a window (32 sources, 128 receivers) by {@link FairShareDistributor}, a larger one as a whole by {@link IslandClearing}. Energy is made, stored and used from tick to tick, and after
 * every tick the books are compared to the last unit of 2^-52 EU.
 *
 * <p>It is the arithmetic of the engine only. The game adds the reading of the blocks, the commit, the chunks and the sounds: these numbers are no server performance.
 *
 * <p>{@code ./gradlew --offline gridBench [-Ponly=part of a name]} prints the table of docs/dev/grid/performance.md.
 */
final class GridBench {
    private GridBench() { }

    /** ms of a tick that the thread of the engine works: half of the ticks, 99 of 100 and the worst; KB that a tick allocates. What other programs take from it meanwhile is not in it. */
    record Row(String name, String size, double half, double most, double worst, double kilobytes, String more) {
        @Override public String toString() { return String.format(Locale.ROOT, "| %s | %s | %.3f | %.3f | %.3f | %,.0f | %s |", name, size, half, most, worst, kilobytes, more); }
    }

    record Scene(String name, Body body) { Row run(int warm, int ticks) { return body.run(name, warm, ticks); } }
    interface Body { Row run(String name, int warm, int ticks); }

    private static final ThreadMXBean THREAD = (ThreadMXBean) ManagementFactory.getThreadMXBean();

    /** Runs {@code tick} and measures it; {@code rest} is what belongs to the trial and not to the engine. */
    private static Row time(String name, String size, int warm, int ticks, IntConsumer before, IntConsumer tick, IntConsumer after, String more) {
        long[] took = new long[ticks];
        long bytes = 0;
        for (int t = 0; t < warm + ticks; t++) {
            before.accept(t);
            long held = THREAD.getCurrentThreadAllocatedBytes(), start = THREAD.getCurrentThreadCpuTime();
            tick.accept(t);
            long end = THREAD.getCurrentThreadCpuTime();
            if (t >= warm) { took[t - warm] = end - start; bytes += THREAD.getCurrentThreadAllocatedBytes() - held; }
            after.accept(t);
        }
        Arrays.sort(took);
        return new Row(name, size, took[ticks / 2] / 1e6, took[Math.min(ticks - 1, ticks * 99 / 100)] / 1e6, took[ticks - 1] / 1e6, bytes / 1024.0 / ticks, more);
    }

    // ------------------------------------------------------------------ a line with what hangs on it
    private static final class Line {
        final List<FairShareDistributor.Source> sources = new ArrayList<>();
        final List<FairShareDistributor.Receiver> receivers = new ArrayList<>();
        final int generators, stores, machines;
        final int[] sourceAt, receiverAt, own;
        final EnergyAmount[] held;   // generators, stores, machines
        final long[] rate, room;
        final int[] tier;
        final BigInteger[] got;
        final boolean whole;
        IslandClearing.Plan plan;
        List<DomainDistributor.Domain> domains;
        List<DomainDistributor.SharedStorage> shared = List.of();
        IslandClearing.Result result;
        FairShareDistributor.Round round;
        BigInteger lost = BigInteger.ZERO;

        /** {@code make}, {@code use}: EU a tick of one generator and one machine. */
        Line(ConductorRegistry.Run run, Random random, int generators, int stores, int machines, long make, long use) {
            this.generators = generators; this.stores = stores; this.machines = machines;
            int n = generators + stores + machines, s = generators + stores, r = stores + machines;
            sourceAt = new int[s]; receiverAt = new int[r]; own = new int[s];
            held = new EnergyAmount[n]; rate = new long[n]; room = new long[n]; tier = new int[n]; got = new BigInteger[n];
            Arrays.fill(held, EnergyAmount.ZERO);
            Arrays.fill(own, -1);
            Arrays.fill(tier, FairShareDistributor.NORMAL_TIER);
            Arrays.fill(got, BigInteger.ZERO);
            for (int i = 0; i < n; i++) {
                int at = random.nextInt(run.size());
                if (i < s) sourceAt[i] = at;
                if (i >= generators) receiverAt[i - generators] = at;
                boolean store = i >= generators && i < s;
                if (store) own[i] = i - generators;
                rate[i] = i < generators ? make : store ? Math.max(32, make) : use;
                room[i] = store ? 20_000L * rate[i] : Math.max(64, 4 * rate[i]);
                if (store) held[i] = EnergyAmount.of(room[i] / 2);
            }
            whole = s > 32 || r > 128;
            if (whole) {
                int[] ends = new int[s + r];
                System.arraycopy(sourceAt, 0, ends, 0, s);
                System.arraycopy(receiverAt, 0, ends, s, r);
                var tree = FlowTree.of(run.tree(), ends);
                plan = new IslandClearing.Plan(tree, Arrays.stream(sourceAt).map(tree::nodeAt).toArray(), Arrays.stream(receiverAt).map(tree::nodeAt).toArray(), own, new int[s][]);
            }
        }

        /** A line that fits in a window: the routes are searched once and kept, as in the game. */
        Line windowed(ConductorRegistry.Snapshot graph, ConductorRegistry.Run run) {
            if (whole) return this;
            int[] ids = new int[sourceAt.length];
            var routes = new ArrayList<RouteCosts>();
            for (int s = 0; s < ids.length; s++) {
                ids[s] = s;
                var from = graph.routesFrom(run.position(sourceAt[s]));
                long[] loss = new long[receiverAt.length];
                for (int r = 0; r < loss.length; r++) loss[r] = from.lossMilliTo(graph.vertex(run.position(receiverAt[r])));
                routes.add(new RouteCosts() {
                    @Override public boolean reaches(int contact) { return true; }
                    @Override public long lossMilliTo(int contact) { return loss[contact]; }
                });
            }
            domains = List.of(new DomainDistributor.Domain(ids, routes));
            shared = new ArrayList<>();
            for (int s = 0; s < own.length; s++) if (own[s] >= 0) shared.add(new DomainDistributor.SharedStorage(s, own[s], room[s]));
            return this;
        }

        /** What everyone makes and uses in a tick, and what the engine is told of it. */
        void turn() {
            sources.clear(); receivers.clear();
            int s = generators + stores;
            for (int i = 0; i < generators; i++) held[i] = held[i].add(EnergyAmount.of(rate[i]).min(held[i].roomBelow(room[i])));
            for (int i = s; i < held.length; i++) held[i] = held[i].subtract(EnergyAmount.of(rate[i]).min(held[i]));
            for (int i = 0; i < s; i++) {
                boolean store = i >= generators;
                int fill = store ? (int) (held[i].whole() * 100 / room[i]) : -1;
                sources.add(new FairShareDistributor.Source(held[i].min(EnergyAmount.of(rate[i])), 2048, store ? 1 : 0, store ? 2 : 0, !store, -1, -1, Math.max(0, fill), DispatchRule.NO_LIMIT));
            }
            for (int i = generators; i < held.length; i++) {
                boolean store = i < s;
                var free = held[i].roomBelow(room[i]);
                receivers.add(new FairShareDistributor.Receiver(free, EnergyAmount.of(rate[i]).min(free), store ? 1 : 0, EnergyAmount.ZERO, tier[i], true, -1, -1, store ? (int) (held[i].whole() * 100 / room[i]) : 0));
            }
        }

        void settle(long tick) {
            if (whole) result = IslandClearing.settle(plan, sources, receivers, LineLoss.PROPORTIONAL, tick);
            else round = FairShareDistributor.allocate(sources, domains, indices(), receivers, shared, LineLoss.PROPORTIONAL, tick);
        }

        private int[] contacts;
        private int[] indices() { if (contacts == null) { contacts = new int[receiverAt.length]; for (int i = 0; i < contacts.length; i++) contacts[i] = i; } return contacts; }

        /** Books the tick; throws when one unit is missing or too many. */
        void book() {
            var out = BigInteger.ZERO; var in = BigInteger.ZERO;
            for (int i = 0; i < sourceAt.length; i++) {
                var eu = whole ? result.debit(i) : round.debit(i);
                out = out.add(eu.units());
                held[i] = held[i].subtract(eu);      // throws below zero
            }
            for (int i = 0; i < receiverAt.length; i++) {
                var eu = whole ? result.credit(i) : round.credit(i);
                in = in.add(eu.units());
                got[generators + i] = got[generators + i].add(eu.units());
                held[generators + i] = held[generators + i].add(eu);
                if (held[generators + i].compareTo(EnergyAmount.of(room[generators + i])) > 0) throw new AssertionError("more than it has room for");
            }
            var gone = (whole ? result.dissipated() : round.dissipated()).units();
            lost = lost.add(gone);
            if (!out.equals(in.add(gone))) throw new AssertionError("given " + out + ", arrived " + in + ", lost " + gone);
        }
    }

    // ------------------------------------------------------------------ cables
    /** A trunk along X with ribs along Z: {@code cables} of them, in chunks as in a real base. */
    private static List<Position> layout(int cables, int x0, int y, int z0) {
        int trunk = Math.max(1, (int) Math.sqrt(cables * 4.0)), rib = Math.max(1, (cables - trunk) / Math.max(1, trunk / 4));
        var out = new ArrayList<Position>(cables);
        for (int x = 0; x < trunk && out.size() < cables; x++) out.add(new Position(x0 + x, y, z0));
        for (int x = 0; out.size() < cables; x += 4) for (int z = 1; z <= rib && out.size() < cables; z++) out.add(new Position(x0 + x % Math.max(1, trunk), y + 2 * (x / Math.max(1, trunk)), z0 + z));
        return out;
    }

    private static ConductorRegistry registry() { return new ConductorRegistry(1 << 20, 4096); }

    private static Row lines(String name, String size, int warm, int ticks, int count, int cables, int generators, int stores, int machines, long make, long use, IntConsumer extra, List<Line> keep) {
        var random = new Random(479);
        var starts = new ArrayList<Position>();
        ConductorRegistry registry = null;
        ConductorRegistry.Snapshot graph = null;
        double built = Double.MAX_VALUE;
        for (int trial = 0; trial < 3; trial++) {      // the first one measures the compiler of Java
            registry = registry();
            starts.clear();
            for (int i = 0; i < count; i++) {
                var place = layout(cables, i % 64 * 400, 64, i / 64 * 400);
                for (var at : place) registry.put(at, 25 + random.nextInt(200));
                starts.add(place.getFirst());
            }
            long start = THREAD.getCurrentThreadCpuTime();
            graph = registry.snapshot();
            built = Math.min(built, (THREAD.getCurrentThreadCpuTime() - start) / 1e6);
        }
        var all = new ArrayList<Line>();
        for (var at : starts) { var run = graph.run(at); all.add(new Line(run, random, generators, stores, machines, make, use).windowed(graph, run)); }
        if (keep != null) keep.addAll(all);
        return time(name, size, warm, ticks, t -> { extra.accept(t); for (var l : all) l.turn(); }, t -> { for (var l : all) l.settle(t); }, t -> { for (var l : all) l.book(); },
            String.format(Locale.ROOT, "整张图从头建 %.1f ms", built));
    }

    private static final IntConsumer NOTHING = t -> { };

    // ------------------------------------------------------------------ the twelve
    static List<Scene> scenes() {
        return List.of(
            new Scene("小型玩家基地", (n, w, t) -> lines(n, "1 条线路，60 根导线，3 发电 1 储能 12 机器", w * 4, t * 4, 1, 60, 3, 1, 12, 32, 6, NOTHING, null)),
            new Scene("数百台机器", (n, w, t) -> lines(n, "8 条线路，4,800 根导线，共 800 台机器", w * 2, t * 2, 8, 600, 26, 4, 100, 128, 30, NOTHING, null)),
            new Scene("数千台设备", (n, w, t) -> lines(n, "1 条线路，12,000 根导线，400 发电 100 储能 5,000 机器", w, t, 1, 12_000, 400, 100, 5_000, 512, 40, NOTHING, null)),
            new Scene("大量导线", (n, w, t) -> lines(n, "1 条线路，200,000 根导线，50 发电 200 机器", w, t, 1, 200_000, 50, 0, 200, 512, 100, NOTHING, null)),
            new Scene("大量独立网络", (n, w, t) -> lines(n, "2,000 条线路，各 10 根导线 1 发电 3 机器", w / 2, t, 2_000, 10, 1, 0, 3, 32, 10, NOTHING, null)),
            new Scene("多个能源中心", (n, w, t) -> lines(n, "1 条线路，20,000 根导线，1,500 发电 500 储能 6,000 机器", w, t, 1, 20_000, 1_500, 500, 6_000, 2_048, 500, NOTHING, null)),
            new Scene("超大功率能源源", (n, w, t) -> lines(n, "40 个源各 2^50 EU/t，200 个用户", w, t, 1, 2_000, 40, 0, 200, 1L << 50, 1L << 47, NOTHING, null)),
            new Scene("多端口巨型设施", GridBench::facility),
            new Scene("快速放置和拆除线路", GridBench::edits),
            new Scene("高频区块生命周期变化", GridBench::chunks),
            new Scene("高并发能源请求", GridBench::crowd),
            new Scene("大量空闲设备", (n, w, t) -> lines(n, "1 条线路，5,000 台机器全满，400 发电待命", w, t, 1, 12_000, 400, 0, 5_000, 512, 0, NOTHING, null)));
    }

    private static final class Loan implements AccountLedger.Store {
        EnergyAmount held = EnergyAmount.ZERO;
        @Override public EnergyAmount held() { return held; }
        @Override public void lend(long amount, long capacity, long in, long out) { held = EnergyAmount.of(amount); }
    }

    /** One store of 2^60 EU behind 1000 ports that all take and give at once. */
    private static Row facility(String name, int warm, int ticks) {
        long start = 1L << 59;
        var account = new AccountLedger(EnergyAmount.of(start), 1L << 60);
        var loans = new ArrayList<Loan>();
        for (int i = 0; i < 1_000; i++) { var loan = new Loan(); var port = new AccountLedger.Port(loan); port.limits(1L << 35, 1L << 35); account.add(port); loans.add(loan); }
        long[] use = new Random(479).longs(1_000, 0, 1L << 33).toArray();
        var spent = new BigInteger[] {BigInteger.ZERO};
        var row = time(name, "1 个账户，1,000 个端口，每 tick 约 4 万亿 EU", warm, ticks, NOTHING, t -> { account.close(); account.nextTick(); account.open(); }, t -> {
            for (int i = 0; i < use.length; i++) { var l = loans.get(i); var eu = EnergyAmount.of(use[i]).min(l.held); l.held = l.held.subtract(eu); spent[0] = spent[0].add(eu.units()); }
        }, "借条合计从不超过余额");
        account.close();
        if (!account.balance().units().add(spent[0]).equals(EnergyAmount.of(start).units())) throw new AssertionError("the account lost or made energy");
        return row;
    }

    /** 50 lines of 1000 cables; every tick 40 cables are taken away or put back. */
    private static Row edits(String name, int warm, int ticks) {
        var random = new Random(479);
        var registry = registry();
        var all = new ArrayList<Position>();
        for (int i = 0; i < 50; i++) all.addAll(layout(1_000, i * 300, 64, 0));
        for (var at : all) registry.put(at, 25);
        registry.snapshot();
        var away = new java.util.HashSet<Position>();
        return time(name, "50 条线路共 50,000 根导线，每 tick 改 40 根", warm, ticks, NOTHING, t -> {
            for (int i = 0; i < 40; i++) { var at = all.get(random.nextInt(all.size())); if (away.remove(at)) registry.put(at, 25); else { registry.remove(at); away.add(at); } }
            registry.snapshot();
        }, t -> { if (registry.size() != all.size() - away.size()) throw new AssertionError("cables"); }, "只重建被改的线路");
    }

    /** The same base while 10 chunks come and go every tick; at the end everything is unloaded and nothing may be left. */
    private static Row chunks(String name, int warm, int ticks) {
        var random = new Random(479);
        var registry = registry();
        var all = new ArrayList<Position>();
        for (int i = 0; i < 50; i++) all.addAll(layout(1_000, i * 300, 64, 0));
        for (var at : all) registry.put(at, 25);
        registry.snapshot();
        var chunks = all.stream().map(p -> new int[] {p.x() >> 4, p.z() >> 4}).collect(java.util.stream.Collectors.toMap(c -> (long) c[0] << 32 | c[1] & 0xFFFFFFFFL, c -> c, (a, b) -> a, java.util.LinkedHashMap::new)).values().stream().toList();
        boolean[] off = new boolean[chunks.size()];
        var row = time(name, "50,000 根导线，" + chunks.size() + " 个区块，每 tick 有 10 个停止或恢复", warm, ticks, NOTHING, t -> {
            for (int i = 0; i < 10; i++) { int c = random.nextInt(off.length); off[c] = !off[c]; registry.setChunkActive(chunks.get(c)[0], chunks.get(c)[1], !off[c]); }
            registry.snapshot();
        }, NOTHING, "全部卸载后不留任何引用");
        for (var c : chunks) registry.unloadChunk(c[0], c[1]);
        if (registry.size() != 0 || registry.snapshot().size() != 0) throw new AssertionError("cables that stay after their chunk");
        return row;
    }

    /** Ten thousand that want more than there is: equals get equal shares. */
    private static Row crowd(String name, int warm, int ticks) {
        var keep = new ArrayList<Line>();
        var row = lines(name, "1 条线路，1,000 发电，10,000 台机器要两倍的电", warm, ticks, 1, 20_000, 1_000, 0, 10_000, 512, 102, NOTHING, keep);
        var line = keep.getFirst();
        double least = Double.MAX_VALUE, most = 0;
        for (int i = line.generators; i < line.got.length; i++) { double eu = line.got[i].doubleValue(); least = Math.min(least, eu); most = Math.max(most, eu); }
        if (least < .99 * most) throw new AssertionError("shares from " + least + " to " + most);
        return new Row(row.name, row.size, row.half, row.most, row.worst, row.kilobytes, String.format(Locale.ROOT, "拿到最少的一台是最多的 %.2f%%", 100 * least / most));
    }

    /** Heap that the cables of a line take, in bytes each. */
    static double bytesPerCable() {
        var registry = registry();
        var place = layout(200_000, 0, 64, 0);
        long before = used();
        for (var at : place) registry.put(at, 25);
        registry.snapshot().run(place.getFirst()).tree();
        long after = used();
        if (registry.size() != place.size()) throw new AssertionError();
        return (after - before) / (double) place.size();
    }

    private static long used() {
        for (int i = 0; i < 3; i++) System.gc();
        return Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
    }

    public static void main(String[] args) {
        System.out.println("| 场景 | 规模 | 一半的 tick 不超过 ms | 99% 不超过 ms | 最慢 ms | 每 tick 分配 KB | 备注 |\n|---|---|---|---|---|---|---|");
        for (var scene : scenes()) if (args.length == 0 || scene.name.contains(args[0])) System.out.println(scene.run(300, 300));
        if (args.length == 0) System.out.printf(Locale.ROOT, "每根导线占用内存 %.0f 字节（200,000 根，含建好的图和导线树）%n", bytesPerCable());
        System.out.printf("%s, Java %s, heap %d MB%n", System.getProperty("os.arch"), System.getProperty("java.version"), Runtime.getRuntime().maxMemory() >> 20);
    }
}
