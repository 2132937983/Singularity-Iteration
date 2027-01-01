import com.miophas.singularity_iteration.common.advent.hand.Motion;
import com.miophas.singularity_iteration.common.advent.hand.Rig;
import com.miophas.singularity_iteration.common.armament.*;
import com.miophas.singularity_iteration.common.kinesis.*;
import java.io.InputStream;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.469: what one picture costs the processor, for the classes that the game uses too: the step of a body, where every component of a suit and of a thing in the hand is, and each corner
 * turned into the world once. This work alone: no game, no graphics card, no frame rate. {@code sh tools/kinesis/run.sh bench}; about half a minute.
 */
final class Bench {
    private Bench() {}

    private static final com.sun.management.ThreadMXBean MEMORY = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static final Path AT = Path.of("src/main/resources/assets/mio_icif/armament");
    private static float sink;

    interface Picture { void draw(int i); }

    private static ArmsModel model(String name) throws Exception { try (InputStream in = Files.newInputStream(AT.resolve(name + ".arms"))) { return ArmsModel.read(in); } }

    /** The middle and the slowest of nine runs, microseconds a picture, and the bytes it leaves behind. */
    private static double[] run(Picture p, int pictures, int warm) {
        for (long end = System.nanoTime() + warm * 1_000_000L; System.nanoTime() < end; ) for (int i = 0; i < pictures; i++) p.draw(i);
        double[] took = new double[9];
        long bytes = Long.MAX_VALUE, me = Thread.currentThread().threadId();
        for (int r = 0; r < took.length; r++) {
            long b = MEMORY.getThreadAllocatedBytes(me), t = System.nanoTime();
            for (int i = 0; i < pictures; i++) p.draw(i);
            took[r] = (System.nanoTime() - t) / 1000.0 / pictures;
            bytes = Math.min(bytes, MEMORY.getThreadAllocatedBytes(me) - b);
        }
        Arrays.sort(took);
        return new double[]{took[4], took[8], bytes / (double) pictures};
    }

    private static void corners(Matrix4f m, float[][] quads, Vector3f v) {
        for (float[] q : quads) for (int i = 0; i < 20; i += 5) sink += m.transformPosition(q[i], q[i + 1], q[i + 2], v).x;
    }

    private static void say(String what, double[] r, String more) { System.out.printf(Locale.ROOT, "%s | %.1f | %.1f | %.0f%s%n", what, r[0], r[1], r[2], more); }

    public static void main(String[] args) throws Exception {
        System.out.println("body | us | slowest run us | bytes a picture");
        for (String scene : new String[]{"stand", "run", "fly"}) {
            Body b = new Body();
            Intent in = new Intent();
            say(scene, run(i -> {
                in.ahead = scene.equals("stand") ? 0 : scene.equals("run") ? 90 : 560;
                in.flying = scene.equals("fly");
                in.ground = !in.flying;
                in.lookLeft = (float) Math.sin(i * .02) * 40;
                b.update(1 / 60F, in);
                sink += b.bones[3].m30();
            }, 600, 400), "");
        }
        System.out.println("suit | us | slowest run us | bytes a picture | components | corners");
        for (String file : new String[]{"suit_nano", "suit_quantum", "suit_eclipse", "suit_bronze", "suit_hazmat"}) {
            ArmsModel m = model(file);
            Body body = new Body();
            body.update(1 / 60F, new Intent());
            Frame frame = new Frame();
            float[] gear = new float[Gear.COUNT];
            Matrix4f bone = new Matrix4f();
            Vector3f v = new Vector3f();
            say(file, run(i -> {                                       // as client.armament.Shells does it: each of the four pieces poses the whole suit and draws its own
                gear[Gear.FLIGHT.ordinal()] = i / 300F;
                for (int piece = 0; piece < 4; piece++) {
                    Matrix4f[] local = new Matrix4f[m.parts.size()];
                    m.pose(gear, local);
                    for (ArmsModel.Part p : m.parts) if (Hull.piece(p) == piece) corners(frame.matrix(Bone.of(p.bone), bone).mul(local[p.index]), p.faces, v);
                }
            }, 300, 400), " | " + m.parts.size() + " | " + m.faces() * 4);
        }
        double sum = 0, most = 0, bytes = 0;
        int corners = 0, widest = 0;
        String worst = "";
        for (Issue issue : Issue.all().values()) {
            ArmsModel m = model(issue.file());
            Rig rig = Rig.of(issue.item());
            Motion motion = new Motion();
            Motion.Input in = new Motion.Input();
            Vector3f v = new Vector3f();
            double[] r = run(i -> {
                in.works = in.bites = in.uses = i > 60;
                in.strokes = i / 40;
                motion.step(1 / 60F, rig.motor(), in);
                Matrix4f[] at = new Matrix4f[m.parts.size()];
                m.pose(Gear.of(issue.file(), issue.hold(), motion.ch), at);
                for (ArmsModel.Part p : m.parts) corners(at[p.index], p.faces, v);
            }, 240, 60);
            corners += m.faces() * 4;
            widest = Math.max(widest, m.faces() * 4);
            sum += r[0];
            bytes = Math.max(bytes, r[2]);
            if (r[0] > most) { most = r[0]; worst = issue.item(); }
        }
        int n = Issue.all().size();
        System.out.println("things in the hand | us mean | us most | of | bytes at most | corners mean, most");
        System.out.printf(Locale.ROOT, "%d | %.1f | %.1f | %s | %.0f | %d, %d%n", n, sum / n, most, worst, bytes, corners / n, widest);
        if (sink == 42) System.out.println();                                   // the work is wanted
    }
}
