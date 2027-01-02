import com.miophas.singularity_iteration.common.advent.*;
import com.miophas.singularity_iteration.common.advent.Body;
import com.miophas.singularity_iteration.common.armament.*;
import com.miophas.singularity_iteration.common.kinesis.Bone;
import com.miophas.singularity_iteration.common.kinesis.Frame;
import com.miophas.singularity_iteration.common.kinesis.Intent;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.stream.*;
import javax.imageio.ImageIO;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * PROJECT KINESIS: a suit comes to its wearer, with the same plan, parts, places and body as in the game (Course, Choreography, Assembly, Welcome). Dress OUT.png CELLW CELLH COLUMNS spec... or
 * Dress OUTDIR W H FPS spec; a spec is a list of files joined by + (each piece of the body takes the first that has it);formation=..;tempo=..;t=ticks from the first contact[;from=;to=;slow=;yaw;pitch;size;at;ahead;item=1;label;wait=1: the body does not care].
 */
public final class Dress {
    private static final float S = Body.SCALE;
    private static final Matrix4f MODEL = new Matrix4f().rotateY((float) Math.PI).scale(-S, -S, S).translate(0, -1.501F, 0), PIXELS = new Matrix4f().scaling(16 / S);

    private record Piece(ArmsModel model, int number, Map<String, float[][]> mesh, Choreography way, Welcome welcome, float contact) { }

    public static void main(String[] a) throws Exception {
        int w = Integer.parseInt(a[1]), h = Integer.parseInt(a[2]), n = Integer.parseInt(a[3]);
        if (a[0].endsWith(".png")) {
            int k = a.length - 4, rows = (k + n - 1) / n;
            BufferedImage out = new BufferedImage(w * n, h * rows, BufferedImage.TYPE_INT_RGB);
            List<BufferedImage> c = IntStream.range(0, k).parallel().mapToObj(i -> frame(a[i + 4], w, h, 3, 0, null)).collect(Collectors.toList());
            Graphics2D g = out.createGraphics();
            for (int i = 0; i < k; i++) g.drawImage(c.get(i), i % n * w, i / n * h, null);
            ImageIO.write(out, "png", Path.of(a[0]).toFile());
            return;
        }
        Path dir = Path.of(a[0]);
        Files.createDirectories(dir);
        int first = a.length > 5 ? Integer.parseInt(a[5]) : 0;
        Map<String, String> q = Reel.parse(a[4]);
        float from = Reel.num(q, "from", 0, -30), to = Reel.num(q, "to", 0, 50), slow = Reel.num(q, "slow", 0, 1);
        int count = Math.round((to - from) / 20 * n / slow);
        IntStream.range(0, count).parallel().forEach(i -> {
            try { ImageIO.write(frame(a[4], w, h, 2, i / (float) Math.max(1, count - 1), from + i * 20F * slow / n), "png", dir.resolve(String.format("%05d.png", first + i)).toFile()); } catch (Exception x) { throw new RuntimeException(x); }
        });
        System.out.println(count);
    }

    private static final int[] SLOT = {Formation.HEAD, Formation.CHEST, Formation.LEGS, Formation.FEET};

    private static List<Piece> pieces(String[] files, Map<String, String> q) {
        Tempo tempo = Tempo.valueOf(q.getOrDefault("tempo", "STANDARD"));
        Route route = files[0].contains("nano") ? Route.NANO : files[0].contains("quantum") ? Route.QUANTUM : files[0].contains("eclipse") ? Route.ECLIPSE : Route.CARRIER;
        Plan plan = new Plan(route, Formation.valueOf(q.getOrDefault("formation", "ORBIT")), tempo, Integer.parseInt(q.getOrDefault("seed", "4")), tempo.settle);
        float[] contact = new float[6];
        int turn = 0;
        boolean docked = plan.formation().docked();
        for (int p : plan.formation().order()) if (p <= Formation.HEAD) contact[p] = docked ? Berth.contact(plan.formation(), tempo, p) : turn++ * tempo.stagger;
        List<Piece> out = new ArrayList<>();
        for (int k = 0; k < 4; k++) for (String file : files) {
            int number = k;
            ArmsModel m = Sheet.model(file);
            Map<String, float[][]> mesh = Hull.rest(m, k);
            if (mesh.isEmpty()) continue;
            Choreography c = new Choreography(Assembly.of(m, p -> Hull.piece(p) == number, mesh), docked ? Plan.docked(route, tempo, Integer.parseInt(q.getOrDefault("turn", "0")), SLOT[k]) : plan, 2);
            out.add(new Piece(m, k, mesh, c, new Welcome(c), contact[SLOT[k]]));
            break;
        }
        return out;
    }

    static BufferedImage frame(String spec, int w, int h, int ss, float u, Float time) {
        Map<String, String> q = Reel.parse(spec);
        List<Piece> all = pieces(spec.split(";")[0].split("\\+"), q);
        float t = time == null ? Reel.num(q, "t", 0, 0) : time;

        // the body, from long before
        var body = new com.miophas.singularity_iteration.common.kinesis.Body();
        Intent in = new Intent();
        in.ahead = Reel.num(q, "ahead", 0, 0);
        float began = Math.min(t, -60);
        for (float at = began; at <= t; at += .4F) {
            float[] meet = new float[6];
            float then = at;
            if (!q.containsKey("wait")) for (Piece p : all) {
                p.welcome.ask(at - p.contact, meet);
                p.welcome.land(at - .4F - p.contact, at - p.contact, (part, power, ahead) -> body.knock(Bone.ALL[part.bone], power, ahead ? 1 : -1));
            }
            in.meetHead = meet[0]; in.meetChest = meet[1]; in.meetArmL = meet[2]; in.meetArmR = meet[3]; in.meetLegL = meet[4]; in.meetLegR = meet[5];
            body.update(.02F, in);
        }
        Frame f = new Frame().set(body.bones, 0);
        Body b = new Body().standing(0);
        Body.bones(f, MODEL, b.bone);
        b.bends = true;
        b.floor = 0;
        b.flow.set(0, 0, in.ahead / 16 / 20);

        Raster r = new Raster(w, h, ss);
        r.look = Raster.Look.GAME;
        int bg = (int) Long.parseLong(q.getOrDefault("bg", "8d97a2"), 16);
        r.clear(bg, Sheet.mul(bg, .72F));
        Vector3f at = new Vector3f(0, 17, 0);
        if (q.containsKey("at")) { String[] v = q.get("at").split(","); for (int i = 0; i < 3; i++) at.setComponent(i, Float.parseFloat(v[i])); }
        float yaw = Reel.num(q, "yaw", u, 35), pitch = Reel.num(q, "pitch", u, 8), size = Reel.num(q, "size", u, 26), fov = 28;
        r.camera(at, yaw, pitch, size / (float) Math.tan(Math.toRadians(fov / 2)), fov, size);
        ArmsModel floor = Sheet.model("floor_" + q.getOrDefault("floor", "stone")), skin = Sheet.model("player");
        r.haze = 5;
        for (ArmsModel.Part p : floor.parts) r.draw(p.faces, p.flags, new Matrix4f(), Sheet.tex(floor.name), 1, null);
        r.haze = 0;
        for (ArmsModel.Part p : skin.parts) r.draw(p.faces, p.flags, f.matrix(Bone.of(p.bone), new Matrix4f()), Sheet.tex(skin.name), 1, null);

        Choreography.Place place = new Choreography.Place();
        Vector3f start = new Vector3f(-6, 3.5F, 9);
        float[] bay = {0, .45F, -1.9F};                                          // where a suit hangs that is gone into from its bay: behind the wearer
        if (q.containsKey("bay")) { String[] v = q.get("bay").split(","); for (int i = 0; i < 3; i++) bay[i] = Float.parseFloat(v[i]); }
        for (Piece p : all) {
            float since = t - p.contact, fly = Course.fly(36, p.way.plan.settle());
            boolean docked = p.way.plan.formation().docked();
            if (docked) { b.bundle.set(bay[0], bay[1], bay[2]); b.bundleTurn.rotationY(p.way.plan.bay()); }
            else Course.bundle(p.way.plan, SLOT[p.number], b, start, fly, (since + fly) / fly, b.bundle, b.bundleTurn);
            Matrix4f[] built = new Matrix4f[p.model.parts.size()];
            p.model.pose(Hull.still(), built);
            for (Assembly.Part part : p.way.assembly.parts) {
                ArmsModel.Part from = p.model.parts.get(part.source);
                p.way.at(part.index, since, b, place);
                if (!docked && since < -fly - 2) continue;
                if (place.home) { r.draw(from.faces, from.flags, f.matrix(Bone.of(from.bone), new Matrix4f()).mul(built[part.source]), Sheet.tex(p.model.name), 1, null); continue; }
                if (!place.there) continue;
                float[][] mine = Arrays.copyOfRange(p.mesh.get(part.mesh), part.faces[0], part.faces[1] + 1);
                List<float[]> faces = new ArrayList<>();
                List<Byte> flags = new ArrayList<>();
                for (int s = place.open > .002F ? 1 : 0; s > -2; s -= 2) {       // a ring stands open: a half before, a half behind
                    if (s < 0 && place.open <= .002F) break;
                    faces.clear();
                    flags.clear();
                    for (int i = 0; i < mine.length; i++) {
                        float[] g = s == 0 ? mine[i] : half(mine[i], part.middle[2], s > 0);
                        if (g != null) grown(g, from.flags[i], place.source, place.front, faces, flags);
                    }
                    byte[] fl = new byte[flags.size()];
                    for (int i = 0; i < fl.length; i++) fl[i] = flags.get(i);
                    Vector3f by = place.turn.transform(new Vector3f(0, 0, s * place.open));
                    Matrix4f m = new Matrix4f(PIXELS).translate(by).mul(place.matrix(part, new Matrix4f())).scale(1 / 16F);
                    if (place.spread > .001F) { r.solid = .25F; for (float side : new float[]{1, -.55F, .3F, -1}) r.draw(faces.toArray(new float[0][]), fl, new Matrix4f().translation(new Vector3f(place.axis).mul(side * place.spread * 16 / S)).mul(m), Sheet.tex(p.model.name), 1, null); r.solid = 1; }
                    else r.draw(faces.toArray(new float[0][]), fl, m, Sheet.tex(p.model.name), .35F, null);
                }
            }
        }
        BufferedImage im = r.image();
        if (q.containsKey("label")) Sheet.label(im, q.get("label"));
        return im;
    }

    /** What of a face lies before {@code z} (towards the chest: below it) or behind it; null: nothing. */
    private static float[] half(float[] f, float z, boolean front) {
        float lo = Float.MAX_VALUE, hi = -Float.MAX_VALUE;
        for (int i = 2; i < 20; i += 5) { lo = Math.min(lo, f[i]); hi = Math.max(hi, f[i]); }
        if (front ? hi <= z + .01F : lo >= z - .01F) return f;
        if (front ? lo >= z - .01F : hi <= z + .01F) return null;
        float[] out = f.clone();
        for (int i = 0; i < 4; i++) {
            float at = f[i * 5 + 2];
            if (front ? at <= z : at >= z) continue;
            for (int step : new int[]{1, 3}) {
                int j = (i + step) & 3;
                float other = f[j * 5 + 2];
                if (Math.abs(other - at) < 1e-4F || (front ? other > z : other < z)) continue;
                for (int c = 0; c < 5; c++) out[i * 5 + c] = f[i * 5 + c] + (f[j * 5 + c] - f[i * 5 + c]) * (z - at) / (other - at);
                break;
            }
        }
        return out;
    }

    /** What of a face has grown out of its frame: whole pixels. */
    private static void grown(float[] q, byte flag, Vector3f source, float front, List<float[]> out, List<Byte> flags) {
        if (front == Float.POSITIVE_INFINITY) { out.add(q); flags.add(flag); return; }
        float ax = q[5] - q[0], ay = q[6] - q[1], az = q[7] - q[2], bx = q[15] - q[0], by = q[16] - q[1], bz = q[17] - q[2];
        int na = Math.max(1, Math.round((float) Math.sqrt(ax * ax + ay * ay + az * az))), nb = Math.max(1, Math.round((float) Math.sqrt(bx * bx + by * by + bz * bz)));
        for (int j = 0; j < nb; j++) for (int i = 0; i < na; i++) {
            float u = (i + .5F) / na, v = (j + .5F) / nb;
            if (source.distance(q[0] + ax * u + bx * v, q[1] + ay * u + by * v, q[2] + az * u + bz * v) > front) continue;
            float[] c = q.clone();
            for (int k = 0; k < 4; k++) {
                float x = (k == 0 || k == 3 ? i : i + 1) / (float) na, y = (k < 2 ? j : j + 1) / (float) nb;
                for (int d = 0; d < 5; d++) c[k * 5 + d] = q[d] + (q[5 + d] - q[d]) * x + (q[15 + d] - q[d]) * y;
            }
            out.add(c);
            flags.add(flag);
        }
    }
}
