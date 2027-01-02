// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.cube;

import com.miophas.singularity_iteration.common.bastion.build.Gleam;
import com.miophas.singularity_iteration.common.bastion.build.Kit;
import com.miophas.singularity_iteration.common.bastion.view.Heed;
import com.miophas.singularity_iteration.common.bastion.view.Ink;
import com.miophas.singularity_iteration.common.bastion.view.Muster;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.IntSupplier;
import org.joml.Matrix4f;

/**
 * 0.1.11.490 (BASTION IV): what the blocks of a base cost, without the game: {@code ./gradlew bastionMeasure}. It runs the classes of the mod itself and writes docs/dev/bastion4/measure.md.
 * Times of algorithms on one computer: no frame rate and no TPS.
 */
public final class Measure {
    private Measure() { }

    private static final StringBuilder OUT = new StringBuilder();
    private static int sink;

    /** The middle one of many runs, in microseconds, after it was warm. */
    private static double time(IntSupplier what) {
        long end = System.nanoTime() + 400_000_000L;
        for (int i = 0; i < 20 || System.nanoTime() < end && i < 4000; i++) sink += what.getAsInt();
        double[] t = new double[41];
        for (int i = 0; i < t.length; i++) {
            int n = 1;
            long a = System.nanoTime(), b;
            do { sink += what.getAsInt(); b = System.nanoTime(); } while (b - a < 400_000 && ++n > 0);
            t[i] = (b - a) / 1000. / n;
        }
        Arrays.sort(t);
        return t[t.length / 2];
    }

    private static String us(double t) { return t >= 1000 ? String.format(Locale.ROOT, "%.2f ms", t / 1000) : String.format(Locale.ROOT, t < 10 ? "%.2f µs" : "%.0f µs", t); }
    private static void row(Object... cells) { OUT.append("| "); for (Object c : cells) OUT.append(c).append(" | "); OUT.setLength(OUT.length() - 1); OUT.append('\n'); }
    private static void head(String title, String... cells) { OUT.append("\n## ").append(title).append("\n\n"); row((Object[]) cells); OUT.append("|---".repeat(cells.length)).append("|\n"); }

    /** Faces of all blocks of a field between two corners. */
    private static int skin(Field f, int x0, int y0, int z0, int x1, int y1, int z1) {
        int[] n = {0};
        Skin s = new Skin(f, q -> n[0]++);
        for (int y = y0; y < y1; y++) for (int z = z0; z < z1; z++) for (int x = x0; x < x1; x++) if (Cell.what(f.at(x, y, z)) >= Cell.SHELL) s.draw(x, y, z);
        return n[0];
    }

    /** Blocks in an array, as a section of the game keeps them. */
    private static Field packed(Field f, int x0, int y0, int z0, int w, int h, int d) {
        int[] c = new int[w * h * d];
        for (int y = 0; y < h; y++) for (int z = 0; z < d; z++) for (int x = 0; x < w; x++) c[(y * d + z) * w + x] = f.at(x + x0, y + y0, z + z0);
        return (x, y, z) -> { x -= x0; y -= y0; z -= z0; return x < 0 || y < 0 || z < 0 || x >= w || y >= h || z >= d ? Cell.AIR : c[(y * d + z) * w + x]; };
    }

    private static Blocks door(int w, int h) {
        Blocks b = new Blocks().fill(Cell.DECK, -5, -1, -3, w + 5, -1, 3).fill(Cell.SHELL, -5, 0, 0, w + 5, h + 3, 0).fill(Cell.FRAME, -1, 0, 0, w, h, 0).fill(Cell.SHELL, 0, 0, 0, w - 1, h - 1, 0);
        return b.fill(Cell.of(Cell.DRIVE, Cell.EAST), -1, 1, 0, -1, 1, 0);
    }

    /** What WallLight of the client asks: each corner of the faces that looked out of the wall, with two rows of lamps before it and behind it. */
    private static int light(Field f, Opening o, List<Leaf> leaves) {
        List<Gleam.Source> lamps = new ArrayList<>();
        for (int i = 0; i < 12; i++) for (int s = -1; s < 2; s += 2) lamps.add(new Gleam.Source(i * 2 - 2.5F, o.high() + 2.9F, s * 3 + .5F, 0, -1, 0, 3, .93F, .97F, 1));
        Gleam g = new Gleam(new Gleam.Place() {
            @Override public int shut(int x, int y, int z) { return Cell.base(f.at(x, y, z)) && Cell.gap(f.at(x, y, z)) < Cell.MOVES ? Kit.ALL : 0; }
            @Override public int block(int x, int y, int z) { return 9; }
            @Override public int sky(int x, int y, int z) { return 0; }
        }, lamps);
        float[] l = new float[5];
        int n = 0;
        for (Leaf q : leaves) for (Face c : q.faces()) if (c.side() == Cell.side(o.normal(), q.face() > 0))
            for (int k = 0; k < 4; k++, n++) g.at(c.p()[k * 3], c.p()[k * 3 + 1], c.p()[k * 3 + 2], 0, 0, q.face(), Math.min(1, c.open()[k]), 9, 0, l);
        return n;
    }

    public static void main(String[] a) throws IOException {
        OUT.append("# 堡垒四：离线测量\n\n由 `./gradlew bastionMeasure` 生成，没有启动 Minecraft。下面是算法在一台电脑上的耗时（多次运行的中位数），**不是游戏帧率，也不是服务器 TPS**。\n");
        OUT.append("\n- Java ").append(System.getProperty("java.version")).append("，").append(System.getProperty("os.name")).append(' ').append(System.getProperty("os.arch")).append("，单线程\n");

        head("一、墙面网格", "场景", "方块", "面", "每块平均", "重建全部", "平均一个区块段");
        Field wall = packed((x, y, z) -> z == 0 && x >= 0 && x < 64 && y >= 0 && y < 64 ? Cell.SHELL : Cell.AIR, -4, -4, -4, 72, 72, 9);
        int n = skin(wall, 0, 0, 0, 64, 64, 1);
        double t = time(() -> skin(wall, 0, 0, 0, 64, 64, 1));
        row("一面 64×64 的外壳墙", 4096, n, String.format(Locale.ROOT, "%.1f", n / 4096.), us(t), us(t / 16));
        for (String name : Works.ALL) {
            Works.Plan p = Works.of(name);
            int blocks = 0;
            for (int y = 0; y < p.high(); y++) for (int z = 0; z < p.deep(); z++) for (int x = 0; x < p.wide(); x++) if (Cell.what(p.at(x, y, z)) >= Cell.SHELL) blocks++;
            Field f = packed(p::at, 0, 0, 0, p.wide(), p.high(), p.deep());
            n = skin(f, 0, 0, 0, p.wide(), p.high(), p.deep());
            t = time(() -> skin(f, 0, 0, 0, p.wide(), p.high(), p.deep()));
            int sections = ((p.wide() + 15) / 16) * ((p.high() + 15) / 16) * ((p.deep() + 15) / 16);
            row(name, blocks, n, String.format(Locale.ROOT, "%.1f", n / (double) blocks), us(t), us(t / sections));
        }
        OUT.append("\n网格只在方块变化时重建，由后台线程做。静止的墙每帧没有额外开销。\n");

        head("二、开口", "大小", "找出开口", "切出门板", "给门板上光", "门板数", "门板的面");
        for (int[] s : new int[][]{{1, 2}, {3, 3}, {5, 5}, {9, 6}, {15, 12}}) {
            Blocks b = door(s[0], s[1]);
            Field f = packed(b, -8, -4, -6, s[0] + 18, s[1] + 12, 13);
            Opening o = Finder.of(f, -1, 1, 0).opening();
            List<Leaf> l = Leaf.of(f, o);
            row(s[0] + "×" + s[1], us(time(() -> Finder.of(f, -1, 1, 0).opening().wide())), us(time(() -> Leaf.of(f, o).size())), us(time(() -> light(f, o, l))), l.size(), l.stream().mapToInt(q -> q.faces().size()).sum());
        }
        OUT.append("\n找开口只在附近方块变化后做一次。切门板只在开始动的时候做一次。上光在动的时候每秒做一次，用的是墙面网格的同一套算法，这里按 24 盏灯算。\n");

        head("三、手持预览", "附近的驱动块", "推算一次");
        for (int drives : new int[]{0, 1, 8, 32}) {
            Blocks b = new Blocks();
            List<int[]> at = new ArrayList<>();
            for (int i = 0; i < drives; i++) {
                int y = i * 6;
                b.fill(Cell.SHELL, -5, y, 0, 9, y + 5, 0).fill(Cell.FRAME, -1, y, 0, 4, y + 4, 0).fill(Cell.SHELL, 0, y, 0, 3, y + 3, 0).fill(Cell.of(Cell.DRIVE, Cell.EAST), -1, y + 1, 0, -1, y + 1, 0);
                at.add(new int[]{-1, y + 1, 0});
            }
            Field f = packed(b, -10, -3, -6, 26, drives * 6 + 12, 13);
            row(drives, us(time(() -> Sketch.of(f, at, 6, 2, 1, Cell.SHELL).says().ordinal())));
        }
        OUT.append("\n手里拿着基地方块时，每 5 刻推算一次，或者在目标改变时推算。\n");

        head("四、工程元", "做什么", "耗时");
        float[] rest = Swarm.wells(0), up = Swarm.frame(Berth.LO, Berth.HI);
        row("一个整备位重新分配 " + rest.length / 3 + " 粒", us(time(() -> new Swarm.Morph(rest, up, .5F).to.length)));
        Berth[] bays = new Berth[72];
        for (int i = 0; i < bays.length; i++) { bays[i] = new Berth(i % 3 == 0); bays[i].set(Berth.State.ALL[i % Berth.State.ALL.length], i % 3, 0); }
        float[] now = {7};
        row("一个整备位算一帧", us(time(() -> { Ink ink = new Ink(0, 0, 0); bays[1].ink(ink, new Matrix4f(), now[0]); return ink.units(); })));
        row("72 个整备位同时算一帧", us(time(() -> { int c = 0; for (Berth q : bays) { Ink ink = new Ink(0, 0, 0); q.ink(ink, new Matrix4f(), now[0]); c += ink.units(); } return c; })));
        OUT.append("\n工程元不是实体，也不存盘。看不见的整备位不算。\n");

        head("五、整座基地的响应", "做什么", "耗时");
        Muster m = new Muster();
        m.hear(new Muster.Call(1, 0, 0, 0, 0, 80, false, Set.of(1L, 2L, 3L)));
        row("2000 组灯各问一次“轮到我了吗”", us(time(() -> { int c = 0; for (int i = 0; i < 2000; i++) if (m.ready(i % 40 - 20, i / 200, i % 37 - 18, 30)) c++; return c; })));
        row("500 排器械壁、20 名玩家，各判断一次意图", us(time(() -> { int c = 0; for (int i = 0; i < 10000; i++) if (Heed.counts(i % 9 - 4, i % 7 - 3, 1, 0, .1, .05, 4.5)) c++; return c; })));

        Path to = Path.of(a.length > 0 ? a[0] : "docs/dev/bastion4/measure.md");
        Files.createDirectories(to.getParent());
        Files.writeString(to, OUT.toString());
        System.out.println(OUT + "\n" + (sink == 42 ? " " : ""));
    }
}
