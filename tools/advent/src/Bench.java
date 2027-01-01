// SPDX-License-Identifier: Apache-2.0
import com.miophas.singularity_iteration.common.advent.Follow;
import com.miophas.singularity_iteration.common.advent.*;
import com.miophas.singularity_iteration.common.advent.hand.Motion;
import com.miophas.singularity_iteration.common.advent.hand.Rig;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.468: what one picture costs the processor, for the classes that the game uses too: where every part of a suit is, and every part
 * of a thing in the hand, with each corner turned into the world once. It measures this work alone: no game, no graphics card, no
 * frame rate. {@code sh tools/advent/run.sh bench}; about half a minute.
 */
final class Bench {
    private Bench() {}

    private static final com.sun.management.ThreadMXBean MEMORY = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static float sink;

    /** One picture at time 0..1 of the whole. */
    interface Picture { void draw(float u); }

    /** The middle of nine runs, in microseconds a picture, and the bytes it leaves behind. */
    private static double[] run(Picture p, int pictures) {
        for (long end = System.nanoTime() + 350_000_000L; System.nanoTime() < end; ) for (int i = 0; i < pictures; i++) p.draw(i / (float) pictures);
        double[] took = new double[9];
        long bytes = Long.MAX_VALUE;
        for (int r = 0; r < took.length; r++) {
            long b = MEMORY.getThreadAllocatedBytes(Thread.currentThread().threadId()), t = System.nanoTime();
            for (int i = 0; i < pictures; i++) p.draw(i / (float) pictures);
            took[r] = (System.nanoTime() - t) / 1000.0 / pictures;
            bytes = Math.min(bytes, MEMORY.getThreadAllocatedBytes(Thread.currentThread().threadId()) - b);
        }
        java.util.Arrays.sort(took);
        return new double[]{took[4], took[8], bytes / (double) pictures};
    }

    private static void corners(Matrix4f m, float[][] quads, Vector3f v) {
        for (float[] q : quads) for (int i = 0; i < 20; i += 5) {
            m.transformPosition(q[i] / 16, q[i + 1] / 16, q[i + 2] / 16, v);
            sink += v.x;
        }
    }

    public static void main(String[] args) throws IOException {
        System.out.println("suit | parts | corners | places us | with corners us | slowest run us | bytes a picture");
        for (String suit : new String[]{"nano", "quantum", "quantum_apex"}) {
            Route route = suit.equals("nano") ? Route.NANO : suit.equals("quantum") ? Route.QUANTUM : Route.ECLIPSE;
            Plan plan = new Plan(route, Formation.FLIGHT, Tempo.STANDARD, 1, Tempo.STANDARD.settle);
            Choreography[] c = new Choreography[4];
            List<float[][]> quads = new ArrayList<>();
            int parts = 0, corners = 0;
            for (int k = 0; k < 4; k++) {
                Map<String, float[][]> meshes = Lab.meshes(suit + "_" + Lab.PIECES[k]);
                c[k] = new Choreography(Lab.assembly(suit + "_" + Lab.PIECES[k]), plan, 2);
                for (Assembly.Part p : c[k].assembly.parts) {
                    List<float[]> own = new ArrayList<>();
                    float[][] mesh = meshes.getOrDefault(p.mesh, new float[0][]);
                    for (int i = 0; i < mesh.length; i++) if (p.has(i)) own.add(mesh[i]);
                    quads.add(own.toArray(new float[0][]));
                    corners += own.size() * 4;
                }
                parts += c[k].assembly.parts.size();
            }
            Body b = new Body();
            new Lab.Scene("run", 20, 200, 1).body(40, b);
            Choreography.Place place = new Choreography.Place();
            Matrix4f m = new Matrix4f();
            Vector3f v = new Vector3f();
            Picture places = u -> {
                for (int k = 0; k < 4; k++) for (int i = 0; i < c[k].assembly.parts.size(); i++) sink += c[k].at(i, -40 + u * 80, b, place).pos.x;
            };
            Picture all = u -> {
                for (int k = 0, n = 0; k < 4; k++) for (Assembly.Part p : c[k].assembly.parts) {
                    c[k].at(p.index, -40 + u * 80, b, place);
                    corners(place.matrix(p, m), quads.get(n++), v);
                }
            };
            double[] one = run(places, 200), two = run(all, 200);
            System.out.printf(Locale.ROOT, "%s | %d | %d | %.1f | %.1f | %.1f | %.0f%n", suit, parts, corners, one[0], two[0], two[1], two[2]);
        }
        double sum = 0, most = 0, bytes = 0;
        int n = 0, corners = 0, widest = 0;
        String worst = "";
        List<Path> held;
        try (var all = Files.list(HandLab.HELD)) { held = all.filter(f -> f.toString().endsWith(".json")).sorted().toList(); }
        for (Path f : held) {
            Rig rig = HandLab.rig(f.getFileName().toString().replace(".json", ""));
            int here = 0;
            for (Rig.Group g : rig.groups) here += g.quads.length * 4 * (g.belt == null ? 1 : g.belt.count);
            corners += here;
            widest = Math.max(widest, here);
            Motion motion = new Motion();
            Motion.Input in = new Motion.Input();
            Matrix4f[][] at = {null};
            Matrix4f link = new Matrix4f();
            Vector3f v = new Vector3f();
            Picture p = u -> {
                HandLab.play("work", u * 4, in);
                motion.step(1 / 60F, rig.motor, in);
                at[0] = rig.pose(motion.ch, at[0]);
                for (int i = 0; i < rig.groups.length; i++) {
                    Rig.Group g = rig.groups[i];
                    if (!g.shown(motion.ch)) continue;
                    if (g.belt == null) corners(at[0][i], g.quads, v);
                    else for (int k = 0; k < g.belt.count; k++) corners(rig.link(at[0][i], g, motion.ch, k, link), g.quads, v);
                }
            };
            double[] r = quick(p, 240);
            sum += r[0];
            bytes = Math.max(bytes, r[1]);
            n++;
            if (r[0] > most) { most = r[0]; worst = rig.name; }
        }
        System.out.println("held things | corners mean, most | us mean | us most | of | bytes at most");
        System.out.printf(Locale.ROOT, "%d | %d, %d | %.1f | %.1f | %s | %.0f%n", n, corners / n, widest, sum / n, most, worst, bytes);
        if (sink == 42) System.out.println();      // the work is wanted
        turns();
    }

    /** How far what flies beside a wearer swings out when the way breaks off in one tick, and when it is back. */
    private static void turns() {
        System.out.println("blocks a second | turn | furthest out, blocks | ticks until within 0.05");
        Vector3f v = new Vector3f();
        for (float speed : new float[]{0.28F, 0.6F, 1.5F, 3}) for (int turn : new int[]{0, 90, 180}) {
            Follow f = new Follow();
            double x = 0, z = 0, a = Math.toRadians(turn);
            for (int t = 0; t < 60; t++) f.step(x += speed, 0, 0);
            float most = f.trail(1, v).length();
            int back = 0;
            for (int t = 1; t <= 80; t++) {
                f.step(x += Math.cos(a) * speed, 0, z += Math.sin(a) * speed);
                float off = f.trail(1, v).length();
                most = Math.max(most, off);
                if (off > 0.05F) back = t;
            }
            System.out.printf(Locale.ROOT, "%.0f | %d | %.2f | %d%n", speed * 20, turn, most, back);
        }
    }

    /** A short run for each of the many held things. */
    private static double[] quick(Picture p, int pictures) {
        for (long end = System.nanoTime() + 60_000_000L; System.nanoTime() < end; ) for (int i = 0; i < pictures; i++) p.draw(i / (float) pictures);
        double[] took = new double[5];
        long bytes = Long.MAX_VALUE;
        for (int r = 0; r < took.length; r++) {
            long b = MEMORY.getThreadAllocatedBytes(Thread.currentThread().threadId()), t = System.nanoTime();
            for (int i = 0; i < pictures; i++) p.draw(i / (float) pictures);
            took[r] = (System.nanoTime() - t) / 1000.0 / pictures;
            bytes = Math.min(bytes, MEMORY.getThreadAllocatedBytes(Thread.currentThread().threadId()) - b);
        }
        java.util.Arrays.sort(took);
        return new double[]{took[2], bytes / (double) pictures};
    }
}
