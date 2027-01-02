// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.lattice;

import com.miophas.singularity_iteration.common.bastion.plan.Asset;
import com.miophas.singularity_iteration.common.bastion.plan.Loadout;
import com.miophas.singularity_iteration.common.bastion.plan.Nature;
import com.miophas.singularity_iteration.common.bastion.plan.Packing;
import com.miophas.singularity_iteration.common.bastion.view.Gaze;
import com.miophas.singularity_iteration.common.energy.sight.GridFrames;
import com.miophas.singularity_iteration.common.lattice.view.Detail;
import com.miophas.singularity_iteration.common.lattice.view.Entry;
import com.miophas.singularity_iteration.common.lattice.view.Groups;
import com.miophas.singularity_iteration.common.lattice.view.Hush;
import com.miophas.singularity_iteration.common.lattice.view.Names;
import com.miophas.singularity_iteration.common.lattice.view.TagLayout;
import com.miophas.singularity_iteration.core.api.energy.grid.GridReading;
import com.miophas.singularity_iteration.core.runtime.energy.GridView;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ConductorRegistry;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ConductorRegistry.Position;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import com.miophas.singularity_iteration.core.runtime.energy.engine.FairShareDistributor;
import com.miophas.singularity_iteration.core.runtime.energy.engine.FlowField;
import com.miophas.singularity_iteration.core.runtime.energy.engine.FlowFieldBefore;
import com.miophas.singularity_iteration.core.runtime.energy.engine.FlowTree;
import com.miophas.singularity_iteration.core.runtime.energy.engine.IslandClearing;
import com.miophas.singularity_iteration.core.runtime.energy.engine.IslandFlow;
import com.miophas.singularity_iteration.core.runtime.energy.engine.Strokes;
import com.miophas.singularity_iteration.core.runtime.energy.engine.Strokes.Stroke;
import io.netty.buffer.Unpooled;
import java.io.DataOutputStream;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.zip.Deflater;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import org.joml.Vector3f;

/**
 * 0.1.11.487 (LATTICE): the lattice at the sizes of chapter 18, without the game: {@code ./gradlew latticeStress}. It runs the classes of the mod itself and writes what it measured to
 * {@code docs/dev/lattice/stress.md}. These are times of algorithms on one computer, and sizes of packets; neither a frame rate nor a TPS.
 */
public final class Stress {
    private static final com.sun.management.ThreadMXBean THREAD = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static final StringBuilder OUT = new StringBuilder();
    private static long sink;

    private record Cost(double middle, double high, double kb) {
        String cells() { return us(middle) + " | " + us(high) + " | " + (kb < .05 ? "0" : String.format(Locale.ROOT, "%.1f", kb)); }
    }

    private static String us(double v) { return v >= 1000 ? String.format(Locale.ROOT, "%.2f ms", v / 1000) : v >= 10 ? String.format(Locale.ROOT, "%.0f µs", v) : String.format(Locale.ROOT, "%.2f µs", v); }

    /** What {@code r} takes, at most for a second and a half. */
    private static Cost cost(Runnable r) {
        long id = Thread.currentThread().threadId(), end = System.nanoTime() + 500_000_000L;
        for (int i = 0; i < 20_000 && System.nanoTime() < end; i++) r.run();
        double[] t = new double[4000];
        int n = 0;
        long bytes = 0;
        end = System.nanoTime() + 1_000_000_000L;
        while (n < 5 || n < t.length && System.nanoTime() < end) {
            long m = THREAD.getThreadAllocatedBytes(id), a = System.nanoTime();
            r.run();
            long b = System.nanoTime();
            bytes += THREAD.getThreadAllocatedBytes(id) - m;
            t[n++] = (b - a) / 1000.;
        }
        Arrays.sort(t, 0, n);
        return new Cost(t[n / 2], t[Math.min(n - 1, n * 99 / 100)], bytes / 1024. / n);
    }

    private static void head(String title, String text, String... columns) {
        OUT.append("\n## ").append(title).append("\n\n").append(text).append("\n\n| ").append(String.join(" | ", columns)).append(" |\n|").append("---|".repeat(columns.length)).append('\n');
        System.out.println("== " + title);
    }

    private static void row(Object... cells) {
        String line = "| " + String.join(" | ", Arrays.stream(cells).map(String::valueOf).toList()) + " |";
        OUT.append(line).append('\n');
        System.out.println(line);
    }

    // ------------------------------------------------------------------ the eye
    /** A works of halls: rows of machines, two floors, lanes between them. */
    private static List<Groups.Thing> works(int n, Random r) {
        List<Groups.Thing> out = new ArrayList<>();
        int side = (int) Math.ceil(Math.sqrt(n / 2.));
        for (int i = 0; i < n; i++) out.add(new Groups.Thing((i / 2 % side) * 2.5 - side * 1.25 + .5, 64.5 + i % 2 * 5, (i / 2 / side) * 3 - side * 1.5 + .5, r.nextInt(6), r.nextInt(25) == 0));
        return out;
    }

    private static void eye() {
        head("客户端：一帧里要想的事", "工厂里奔跑（每秒 30 格）并不停转身。一帧包括：归组、判断看着哪一台、把 20 个标签排进画面。客户端最多记 512 台最近的设备。", "设备", "中位数", "99%", "每帧分配 KB");
        for (int n : new int[] {10, 100, 1000, 5000}) {
            Random r = new Random(1);
            List<Groups.Thing> all = works(n, r);
            TagLayout layout = new TagLayout();
            int[] frame = {0};
            row(n, cost(() -> {
                double t = frame[0]++ / 60., ex = Math.sin(t) * 30, ez = Math.cos(t * .7) * 30, yaw = t * 6;
                List<Groups.Thing> near = all;
                if (all.size() > 512) {
                    if (frame[0] % 60 == 1) { Known.near = new ArrayList<>(all); Known.near.sort(Comparator.comparingDouble(m -> sq(m.x() - ex) + sq(m.z() - ez))); Known.near = Known.near.subList(0, 512); }
                    near = Known.near;
                }
                Groups.Told told = Groups.of(near, ex, 65.6, ez);
                float cos = (float) Math.cos(yaw), sin = (float) Math.sin(yaw);
                List<Gaze.Spot> spots = new ArrayList<>();
                List<TagLayout.Wish> wishes = new ArrayList<>();
                for (int i : told.single()) {
                    Groups.Thing m = near.get(i);
                    Vector3f at = new Vector3f((float) (m.x() - ex), (float) (m.y() - 65.6), (float) (m.z() - ez));
                    spots.add(new Gaze.Spot(at, 1));
                    float ahead = at.x * cos + at.z * sin, side = at.z * cos - at.x * sin;
                    if (ahead > .5F && Math.abs(side) < ahead) wishes.add(new TagLayout.Wish(i, 240 + side / ahead * 240, 135 - at.y / ahead * 240, 60, 20, ahead));
                }
                sink += Gaze.pick(new Vector3f(cos, 0, sin), spots, -1);
                sink += layout.place(wishes, 480, 270, 20, Detail.FULL.tags, (long) (t * 1000)).size();
            }).cells());
        }
        head("客户端：名字图", "着色器用它判断每个方块有没有名字。每半秒做一次，不是每帧。", "设备", "中位数", "99%", "每次分配 KB");
        for (int n : new int[] {10, 100, 1000, 5000}) {
            List<Groups.Thing> all = works(n, new Random(1));
            Names names = new Names();
            int[] k = {0};
            row(n, cost(() -> {
                names.begin(Math.sin(k[0]++ * .1) * 30, 65, 0);
                for (var m : all) names.add((int) Math.floor(m.x()), (int) m.y(), (int) Math.floor(m.z()), 255, m.stands());
                sink += names.end() ? 1 : 0;
            }).cells());
        }
    }

    private static final class Known { static List<Groups.Thing> near = List.of(); }
    private static double sq(double v) { return v * v; }

    // ------------------------------------------------------------------ the server: what is near
    private static void range() {
        head("服务端：找附近有什么", "世界里的设备按区块存放（和原版方块实体一样）。晶格每名观察者每 40 刻查一次附近的已加载区块；对照是每刻为每名玩家查一遍全世界。表里是平摊到一刻的时间。", "设备", "同时观察", "晶格，每刻", "全世界扫描，每刻", "倍数");
        for (int n : new int[] {1000, 10_000, 100_000}) {
            Random r = new Random(2);
            Map<Long, Map<BlockPos, Integer>> chunks = new HashMap<>();
            int spread = (int) Math.sqrt(n / 4.) * 8;
            for (int i = 0; i < n; i++) {
                BlockPos at = new BlockPos(r.nextInt(spread), 60 + r.nextInt(20), r.nextInt(spread));
                chunks.computeIfAbsent(chunk(at.getX() >> 4, at.getZ() >> 4), c -> new HashMap<>()).put(at, i);
            }
            Cost one = cost(() -> {
                BlockPos at = new BlockPos(r.nextInt(spread), 65, r.nextInt(spread));
                List<BlockPos> out = new ArrayList<>();
                for (int cx = at.getX() - 48 >> 4; cx <= at.getX() + 48 >> 4; cx++) for (int cz = at.getZ() - 48 >> 4; cz <= at.getZ() + 48 >> 4; cz++) {
                    var here = chunks.get(chunk(cx, cz));
                    if (here != null) for (BlockPos p : here.keySet()) if (p.distSqr(at) <= 48 * 48) out.add(p);
                }
                out.sort(Comparator.comparingDouble(p -> p.distSqr(at)));
                sink += out.size();
            });
            Cost all = cost(() -> {
                BlockPos at = new BlockPos(r.nextInt(spread), 65, r.nextInt(spread));
                List<BlockPos> out = new ArrayList<>();
                for (var c : chunks.values()) for (BlockPos p : c.keySet()) if (p.distSqr(at) <= 48 * 48) out.add(p);
                sink += out.size();
            });
            for (int who : new int[] {1, 20, 100}) row(n, who, us(one.middle * who / 40), us(all.middle * who), Math.round(all.middle * 40 / one.middle));
        }
    }

    private static long chunk(int x, int z) { return (long) x << 32 | z & 0xFFFFFFFFL; }

    // ------------------------------------------------------------------ the server: the cables
    private record Settled(ConductorRegistry.Run run, IslandFlow flow) { }

    /** A park: {@code runs} lines that wind over a field of 400 blocks, {@code all} cables together. */
    private static List<List<Position>> park(int runs, int all) {
        List<List<Position>> out = new ArrayList<>();
        int length = Math.max(16, all / runs);
        for (int r = 0; r < runs; r++) {
            List<Position> line = new ArrayList<>();
            for (int i = 0; i < length; i++) {
                line.add(new Position(i / 400 % 2 == 0 ? i % 400 : 399 - i % 400, 2 * (i / 400), r * 2));
                if (i % 400 == 399) line.add(new Position(i / 400 % 2 == 0 ? 399 : 0, 2 * (i / 400) + 1, r * 2));
            }
            out.add(line);
        }
        return out;
    }

    private static Settled settle(ConductorRegistry registry, Position first) {
        var run = registry.snapshot().run(first);
        var tree = FlowTree.of(run.tree(), new int[] {0, run.size() - 1});
        var plan = new IslandClearing.Plan(tree, new int[] {tree.nodeAt(0)}, new int[] {tree.nodeAt(run.size() - 1)}, new int[] {-1}, new int[1][]);
        var result = IslandClearing.settle(plan, List.of(new FairShareDistributor.Source(new EnergyAmount(1000, 0), 32, 0)), List.of(new FairShareDistributor.Receiver(new EnergyAmount(50, 0), null, 0)),
            FairShareDistributor.LineLoss.PROPORTIONAL, 0);
        return new Settled(run, new IslandFlow(plan, result, new double[] {32}));
    }

    private static void cables() {
        head("服务端：多条线路、多人观察", "每名观察者看 2048 根电缆，流量每刻测一次。“以前”是 0.1.11.478–486 的做法：每结算一条线路，就把所有被看着的电缆查一遍。压力测试发现它之后，0.1.11.487 改成按线路分组。", "线路", "观察者", "被看着的电缆", "以前，每刻", "现在，每刻", "倍数");
        for (int runs : new int[] {1, 50, 200, 600}) {
            var registry = new ConductorRegistry(300_000, 4096);
            var park = park(runs, 24_000);
            for (var line : park) for (var at : line) registry.put(at, 5);
            List<Settled> tick = new ArrayList<>();
            for (var line : park) tick.add(settle(registry, line.getFirst()));
            List<Position> flat = new ArrayList<>();
            park.forEach(flat::addAll);
            for (int who : new int[] {1, 10}) {
                var field = new FlowField();
                var before = new FlowFieldBefore();
                for (int w = 0; w < who; w++) {
                    int from = (int) ((long) w * (flat.size() - 2048) / who);
                    field.watch(flat.subList(from, from + 2048), Long.MAX_VALUE);
                    before.watch(flat.subList(from, from + 2048));
                }
                long[] now = {0};
                Cost was = cost(() -> { for (var s : tick) before.take(s.run, s.flow); });
                Cost is = cost(() -> {
                    field.sort(registry::islandAt, registry.revision() * 31 + registry.rebuildCount());
                    for (var s : tick) field.take(s.run, s.flow);
                    field.advance(now[0]++);
                });
                row(runs, who, field.size(), us(was.middle), us(is.middle), String.format(Locale.ROOT, "%.0f", was.middle / is.middle));
            }
        }
        head("服务端：改动一根电缆", "一万条以上关系的网络。改动后只重建受影响的那条线路；对照是从头把整个网络走一遍（每名玩家每刻重建就是这个价钱再乘以人数和 20）。压力测试还发现：登记改动的集合建大电网时撑大后不再缩小，20 万根电缆时每次改动要 3.6 ms。0.1.11.487 修好，表里是修好后的数字。", "电缆", "相连关系", "拿掉再放回一根", "整个网络走一遍", "倍数");
        for (int n : new int[] {10_000, 50_000, 200_000}) {
            var registry = new ConductorRegistry(400_000, 4096);
            var park = park(n / 250, n);
            Map<Position, Boolean> world = new HashMap<>();
            for (var line : park) for (var at : line) { registry.put(at, 5); world.put(at, true); }
            registry.snapshot();
            long links = 0;
            for (var at : world.keySet()) for (int[] s : STEPS) if (world.containsKey(new Position(at.x() + s[0], at.y() + s[1], at.z() + s[2]))) links++;
            Random r = new Random(3);
            Cost edit = cost(() -> {
                var line = park.get(r.nextInt(park.size()));
                var at = line.get(r.nextInt(line.size()));
                registry.remove(at);
                sink += registry.snapshot().size();
                registry.put(at, 5);
                sink += registry.snapshot().size();
            });
            Cost walk = cost(() -> sink += walk(world));
            row(world.size(), links, us(edit.middle), us(walk.middle), Math.round(walk.middle / edit.middle));
        }
    }

    private static final int[][] STEPS = {{1, 0, 0}, {0, 1, 0}, {0, 0, 1}};

    private static int walk(Map<Position, Boolean> world) {
        var seen = new HashSet<Position>(world.size() * 2);
        int runs = 0;
        for (var start : world.keySet()) {
            if (!seen.add(start)) continue;
            runs++;
            var open = new ArrayDeque<Position>();
            open.add(start);
            while (!open.isEmpty()) {
                var at = open.poll();
                for (int[] s : STEPS) for (int way = -1; way < 2; way += 2) {
                    var next = new Position(at.x() + way * s[0], at.y() + way * s[1], at.z() + way * s[2]);
                    if (world.containsKey(next) && seen.add(next)) open.add(next);
                }
            }
        }
        return runs;
    }

    // ------------------------------------------------------------------ bases
    private static void bases() {
        head("服务端：多座武装机库", "一次观察里，一座武装库为 6 套战甲各配 4 件器械。每名观察者每 10 刻一次。", "墙上器械", "武装库", "一次，中位数", "99%", "分配 KB", "20 人观察，平摊到每刻");
        for (int gear : new int[] {48, 300}) for (int homes : new int[] {1, 10}) {
            Random r = new Random(4);
            List<Asset> all = new ArrayList<>();
            for (int i = 0; i < gear; i++) all.add(new Asset(i + 1, "t" + r.nextInt(20), "f" + r.nextInt(6), Map.of(), r.nextDouble(), 1, Nature.Care.values()[r.nextInt(3)], 1));
            List<List<Loadout.Want>> kits = new ArrayList<>();
            for (int k = 0; k < 6; k++) { List<Loadout.Want> w = new ArrayList<>(); for (int i = 0; i < Packing.MOST; i++) w.add(Loadout.Want.of(all.get(r.nextInt(gear)))); kits.add(w); }
            Cost c = cost(() -> { for (int h = 0; h < homes; h++) for (var w : kits) sink += new Loadout("", w).fit(all, x -> Loadout.Use.FREE).hashCode(); });
            row(gear, homes, c.cells(), us(c.middle * 20 / 10));
        }
    }

    // ------------------------------------------------------------------ the network
    private static GridView.Frame picture(int cables, int blocks, Random r, double swing) {
        List<Stroke> links = new ArrayList<>();
        List<GridView.Joint> joints = new ArrayList<>();
        List<GridView.Line> lines = new ArrayList<>();
        List<GridView.Block> ends = new ArrayList<>();
        int runs = Math.max(1, blocks / 6), length = cables / runs;
        for (int l = 0; l < runs; l++) {
            int x = 1000 + r.nextInt(40), y = 60 + r.nextInt(12), z = -2000 + r.nextInt(40), axis = 0;
            float flow = Strokes.figures(200 + l * 31 + r.nextDouble() * swing);
            for (int i = 0; i < length; i++) {
                if (r.nextInt(9) == 0) axis = r.nextInt(3);
                links.add(new Stroke(x, y, z, axis, 1, l, Strokes.figures(flow * (1 - i / length))));
                if (axis == 0) x++; else if (axis == 1) y++; else z++;
            }
            lines.add(new GridView.Line(new GridReading(flow, flow / 50, 128, 512, length, 2, 4, 1, 4e6, 1e7, 0), null));
        }
        for (int b = 0; b < blocks; b++) {
            BlockPos at = new BlockPos(1000 + r.nextInt(60), 60 + r.nextInt(12), -2000 + r.nextInt(60));
            float in = Strokes.figures(30 + b + r.nextDouble() * swing);
            ends.add(new GridView.Block(at, GridView.Kind.values()[b % 4], in, 0, 512, b % 4 == 2 ? 50 : -1, 63, 2, false));
            joints.add(new GridView.Joint(at, Direction.UP, b % runs, -in));
        }
        return new GridView.Frame(Strokes.join(links, 31), joints, lines, ends, false);
    }

    private static byte[] bytes(GridView.Frame f) {
        var b = new FriendlyByteBuf(Unpooled.buffer());
        GridFrames.write(b, f);
        byte[] out = new byte[b.readableBytes()];
        b.readBytes(out);
        return out;
    }

    /** As the game does it from 256 bytes on. */
    private static int packed(byte[] in) {
        if (in.length < 256) return in.length;
        var d = new Deflater();
        d.setInput(in);
        d.finish();
        byte[] out = new byte[in.length + 64];
        int n = d.deflate(out);
        d.end();
        return n;
    }

    private static Tag words(String key, Object... with) {
        var out = new CompoundTag();
        out.putString("translate", key);
        if (with.length == 0) return out;
        var list = new ListTag();
        for (Object o : with) { var c = new CompoundTag(); if (o instanceof CompoundTag t) c = t; else c.putString("text", String.valueOf(o)); list.add(c); }
        out.put("with", list);
        return out;
    }

    private static byte[] said(List<Tag> words, int plain) {
        var out = new java.io.ByteArrayOutputStream();
        try (var data = new DataOutputStream(out)) {
            for (Tag t : words) NbtIo.writeAnyTag(t, data);
            byte[] rest = new byte[plain];      // places and numbers: they hardly shrink
            new Random(5).nextBytes(rest);
            data.write(rest);
        } catch (IOException e) { throw new IllegalStateException(e); }
        return out.toByteArray();
    }

    private static void network() {
        head("网络：电网图层", "`GridFrames` 真实编码后的大小，压缩用原版的 zlib。电缆流量的读数只有三位，稳定的电网两次读数相同，就只回 1 字节正文（外加原版的包头和频道名，约 25 字节）。“最坏”是每半秒都有读数变化，整张图重发。", "电缆", "设备", "原始", "压缩后", "编码加压缩", "稳定时", "最坏，每人每秒");
        for (int[] q : new int[][] {{100, 12}, {500, 60}, {2048, 192}}) {
            var f = picture(q[0], q[1], new Random(6), 100);
            byte[] raw = bytes(f);
            Cost c = cost(() -> sink += packed(bytes(f)));
            row(q[0], q[1], kb(raw.length), kb(packed(raw)), us(c.middle), "2 字节/秒正文", kb(2 * packed(raw)) + "/秒");
        }
        head("网络：一台设备的读数和自己的东西", "文字以翻译键传送，按网络 NBT 结构估算；数字和坐标按不可压缩计。未变化时不重发。", "内容", "原始", "压缩后");
        List<Tag> w = new ArrayList<>(List.of(words("block.mio_icif.block_furnace_elc"), words("lattice.mio_icif.state.working")));
        for (int i = 0; i < 3; i++) { w.add(words("lattice.mio_icif.row.energy")); w.add(words("lattice.mio_icif.value.of", "12.4k", "40k")); }
        row("看一眼一台机器", kb(said(w, 40).length), kb(packed(said(w, 40))));
        for (int i = 0; i < 7; i++) { w.add(words("lattice.mio_icif.row.part." + i)); w.add(words("lattice.mio_icif.value.of", "12.4k", "40k")); }
        for (int i = 0; i < 8; i++) { w.add(words("lattice.mio_icif.finding.grid.load." + i, words("block.mio_icif.block_mfsu"), "128", "96")); w.add(words("lattice.mio_icif.advice.grid." + i)); }
        for (int i = 0; i < 24; i++) w.add(words("block.mio_icif.machine_" + i));
        row("深看，所有列表都满（10 行、8 条诊断、24 条关系）", kb(said(w, 24 * 40).length), kb(packed(said(w, 24 * 40))));
        List<Tag> z = new ArrayList<>(List.of(words("block.atlas.core")));
        for (int i = 0; i < 64; i++) z.add(words("zone.atlas.segment", i));
        row("巨构：64 个分区", kb(said(z, 64 * 18).length), kb(packed(said(z, 64 * 18))));
        List<Tag> m = new ArrayList<>();
        for (int i = 0; i < 64; i++) { m.add(words("item.mio_icif.item_tool_" + i)); m.add(words("lattice.mio_icif.sight.gear.state")); m.add(words("lattice.mio_icif.sight.gear.ready_in", "2:30")); m.add(words("lattice.mio_icif.sight.gear.bring")); m.add(words("lattice.mio_icif.sight.gear.carry")); }
        row("基地：64 件自己的东西，全部重发", kb(said(m, 64 * 24).length), kb(packed(said(m, 64 * 24))));
    }

    private static String kb(double bytes) { return bytes < 1000 ? Math.round(bytes) + " 字节" : String.format(Locale.ROOT, "%.1f KB", bytes / 1024); }

    // ------------------------------------------------------------------ for a long time
    private static long heap() {
        for (int i = 0; i < 4; i++) { System.gc(); try { Thread.sleep(30); } catch (InterruptedException ignored) { } }
        return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
    }

    private static void life() {
        head("反复开关和区块加载", "前后各回收一次内存再比较。增长应当在零附近，而且状态必须和最初一致。", "场景", "次数", "用时", "内存变化", "状态");
        {
            List<Groups.Thing> all = works(1000, new Random(1));
            TagLayout layout = new TagLayout();
            Names names = new Names();
            Entry entry = new Entry();
            Hush hush = new Hush();
            Runnable once = new Runnable() {
                long now = 1;
                @Override public void run() {
                    entry.open(now, 48, false);
                    for (int f = 0; f < 6; f++, now += 150) {
                        List<TagLayout.Wish> w = new ArrayList<>();
                        for (int i = 0; i < 40; i++) w.add(new TagLayout.Wish(now % 977 * 100 + i, i * 12, i * 6, 60, 20, i));
                        sink += layout.place(w, 480, 270, 20, 12, now).size();
                        hush.may(Hush.Say.FOCUS, now, false);
                    }
                    entry.shut(now);
                    now += 400;
                    layout.forget();
                }
            };
            for (int i = 0; i < 2000; i++) once.run();
            names.begin(0, 65, 0);
            for (var m : all) names.add((int) m.x(), (int) m.y(), (int) m.z(), 255, false);
            names.end();
            long before = heap(), t = System.nanoTime();
            int n = 50_000;
            for (int i = 0; i < n; i++) once.run();
            long took = System.nanoTime() - t, after = heap();
            row("打开、看六帧、关闭", n, String.format(Locale.ROOT, "%.1f s", took / 1e9), grown(before, after), entry.shows(Long.MAX_VALUE / 4) ? "**还开着**" : "已关闭，标签记忆清空");
        }
        {
            var registry = new ConductorRegistry(100_000, 4096);
            var park = park(80, 20_000);
            for (var line : park) for (var at : line) registry.put(at, 5);
            int size = registry.snapshot().size();
            var field = new FlowField();
            Random r = new Random(8);
            long[] now = {0};
            Runnable once = () -> {
                int cx = r.nextInt(25), cz = r.nextInt(10);
                registry.setChunkActive(cx, cz, false);
                sink += registry.snapshot().size();
                field.watch(park.get(r.nextInt(80)), now[0] + 40);
                field.sort(registry::islandAt, registry.revision() * 31 + registry.rebuildCount());
                field.advance(now[0]++);
                registry.setChunkActive(cx, cz, true);
                sink += registry.snapshot().size();
            };
            for (int i = 0; i < 300; i++) once.run();
            long before = heap(), t = System.nanoTime();
            int n = 6000;
            for (int i = 0; i < n; i++) once.run();
            long took = System.nanoTime() - t;
            for (int i = 0; i < 60; i++) field.advance(now[0]++);
            long after = heap();
            boolean whole = registry.snapshot().size() == size && field.size() == 0;
            row("区块卸载再加载，同时有人在看", n, String.format(Locale.ROOT, "%.1f s", took / 1e9), grown(before, after), whole ? size + " 根电缆全部回来，没有残留的测量" : "**不一致**");
            if (!whole) throw new IllegalStateException("the cables did not come back");
        }
    }

    private static String grown(long before, long after) { return String.format(Locale.ROOT, "%+.2f MB", (after - before) / 1048576.); }

    public static void main(String[] args) throws IOException {
        long start = System.nanoTime();
        var os = ManagementFactory.getOperatingSystemMXBean();
        OUT.append("# 晶格的离线压力测试\n\n由 `./gradlew latticeStress` 生成，不要手改。程序是 `src/test/java/com/miophas/singularity_iteration/common/lattice/Stress.java`，运行的是模组自己的类。\n\n")
            .append("**这些是算法的耗时和数据包的大小，不是游戏里的帧率，也不是服务器 TPS。** 没有启动过游戏。“对照”一列是为了比较而写的朴素做法，除非注明是旧版本的做法。\n\n")
            .append("环境：").append(args.length > 1 ? args[1] : os.getArch()).append("，").append(os.getName()).append(' ').append(os.getVersion()).append("，Java ").append(Runtime.version().feature()).append("，单线程，堆上限 ")
            .append(Runtime.getRuntime().maxMemory() >> 20).append(" MB。“分配”是每次新建对象的总量。\n");
        eye();
        range();
        cables();
        bases();
        network();
        life();
        OUT.append("\n巨构分区的读取（20 万格，20 个分区）由 `ZoneSurveyTest.twoHundredThousandBlocksCostLittle` 测量，数字见测试输出。\n");
        Files.writeString(Path.of(args.length > 0 ? args[0] : "docs/dev/lattice/stress.md"), OUT);
        System.out.printf("%.0f s, %d%n", (System.nanoTime() - start) / 1e9, sink & 1);
    }

    private Stress() { }
}
