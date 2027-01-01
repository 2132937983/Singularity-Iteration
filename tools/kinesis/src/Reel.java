import com.miophas.singularity_iteration.common.armament.*;
import com.miophas.singularity_iteration.common.kinesis.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;
import javax.imageio.ImageIO;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * PROJECT KINESIS: pictures of a scene. Reel OUT.png CELLW CELLH COLUMNS spec... with a spec scene;suit=..;t=..[;yaw][;pitch][;size][;at=x,y,z][;floor=grass|stone|none][;label][;look][;item=another blade][;core=quantum_solar_2,..][;open=0..1]
 * or Reel OUTDIR W H FPS spec from=.. to=.. : the frames of a film. The camera may move: yaw=a>b.
 */
public final class Reel {
    public static void main(String[] a) throws Exception {
        System.setProperty("java.awt.headless", "true");
        int w = Integer.parseInt(a[1]), h = Integer.parseInt(a[2]), n = Integer.parseInt(a[3]);
        if (a[0].endsWith(".png")) {
            int k = a.length - 4, rows = (k + n - 1) / n;
            BufferedImage out = new BufferedImage(w * n, h * rows, BufferedImage.TYPE_INT_RGB);
            java.util.List<BufferedImage> c = IntStream.range(0, k).parallel().mapToObj(i -> frame(a[i + 4], w, h, 3, 0, null)).collect(Collectors.toList());
            Graphics2D g = out.createGraphics();
            for (int i = 0; i < k; i++) g.drawImage(c.get(i), i % n * w, i / n * h, null);
            ImageIO.write(out, "png", Path.of(a[0]).toFile());
            return;
        }
        Path dir = Path.of(a[0]);
        Files.createDirectories(dir);
        int at = a.length > 5 ? Integer.parseInt(a[5]) : 0;
        Map<String, String> q = parse(a[4]);
        float from = num(q, "from", 0, 0), to = num(q, "to", 0, Act.ALL.stream().filter(s -> s.id().equals(a[4].split(";")[0])).findFirst().get().seconds()), slow = num(q, "slow", 0, 1);
        int count = Math.round((to - from) * n / slow);
        IntStream.range(0, count).parallel().forEach(i -> {
            try { ImageIO.write(frame(a[4], w, h, 2, i / (float) Math.max(1, count - 1), from + i * slow / n), "png", dir.resolve(String.format("%05d.png", at + i)).toFile()); } catch (Exception x) { throw new RuntimeException(x); }
        });
        System.out.println(count);
    }

    static Map<String, String> parse(String spec) {
        Map<String, String> q = new HashMap<>();
        String[] s = spec.split(";");
        for (int i = 1; i < s.length; i++) { int k = s[i].indexOf('='); q.put(s[i].substring(0, k), s[i].substring(k + 1)); }
        return q;
    }

    static float num(Map<String, String> q, String k, float u, float or) {
        if (!q.containsKey(k)) return or;
        String[] v = q.get(k).split(">");
        float x = Float.parseFloat(v[0]);
        if (v.length == 1) return x;
        u = u * u * (3 - 2 * u);
        return x + (Float.parseFloat(v[1]) - x) * u;
    }

    static BufferedImage frame(String spec, int w, int h, int ss, float u, Float time) {
        Map<String, String> q = parse(spec);
        float t = time == null ? num(q, "t", 0, 1) : time;
        Act act = new Act(spec.split(";")[0], q.getOrDefault("suit", "suit_nano").replace("suit_none", "").replace("none", ""), n -> Sheet.model(q.containsKey("item") && n.endsWith("_saber") ? q.get("item") : n));
        act.actor.first = q.containsKey("first");                                  // from the start: the picture out of the eyes has springs of its own
        act.to(t);
        Raster r = new Raster(w, h, ss);
        r.look = Raster.Look.valueOf(q.getOrDefault("look", "GAME"));
        int bg = (int) Long.parseLong(q.getOrDefault("bg", "8d97a2"), 16);
        r.clear(bg, Sheet.mul(bg, .72F));
        Actor x = act.actor;
        Vector3f at = new Vector3f(0, 16, 0);
        if (q.containsKey("at")) { String[] v = q.get("at").split(","); for (int i = 0; i < 3; i++) at.setComponent(i, num(Map.of("k", v[i]), "k", u, 0)); }
        float yaw = num(q, "yaw", u, 35), pitch = num(q, "pitch", u, 8), size = num(q, "size", u, 21), fov = num(q, "fov", u, 28);
        r.camera(at, yaw, pitch, size / (float) Math.tan(Math.toRadians(fov / 2)), fov, size);
        if (q.containsKey("first")) { Vector3f e = x.eye(), d = new Vector3f(0, 0, 1).rotateX((float) Math.toRadians(x.in.lookDown)); r.view.identity().lookAt(e, new Vector3f(e).add(d), new Vector3f(0, 1, 0)); r.eye.set(e); r.proj.identity().perspective((float) Math.toRadians(70), w / (float) h, .5F, 4000); r.proj.mul(r.view, r.both); }
        String floor = q.getOrDefault("floor", "grass");
        if (!floor.equals("none") && act.height < 300) {
            ArmsModel f = Sheet.model("floor_" + floor);
            float mx = act.travelX % 16, mz = act.travelZ % 16;
            r.haze = 5;
            for (ArmsModel.Part p : f.parts) r.draw(p.faces, p.flags, new Matrix4f().translation(-mx, -act.height, -mz), Sheet.tex(f.name), 1, null);
        }
        r.haze = 0;
        java.util.List<Runnable> late = new ArrayList<>();
        if (r.look != Raster.Look.GAME) { r.light(at, size * 1.5F); act.draw((m, p, mat, l, g, gh) -> { if (gh == 0) r.cast(ArmsModel.grown(p, g), mat); }); }
        act.hands = () -> Arrays.fill(r.z, Float.MAX_VALUE);
        act.draw(new Actor.Painter() {
            @Override public void part(ArmsModel m, ArmsModel.Part p, Matrix4f mat, float light, float grown, float ghost) {
                float[][] f = ArmsModel.grown(p, grown);
                byte[] fl = f == p.faces ? p.flags : Arrays.copyOf(p.flags, f.length);
                if (ghost > 0) { Matrix4f k = new Matrix4f(mat); late.add(() -> { r.solid = ghost; r.draw(f, fl, k, Sheet.tex(m.name), 1, null); r.solid = 1; }); }
                else r.draw(f, fl, mat, Sheet.tex(m.name), light, null);
            }
            @Override public void ray(Vector3f a, Vector3f b, float width, int c, float s) { Vector3f p = new Vector3f(a), e = new Vector3f(b); late.add(() -> r.ray(p, e, width, (c >> 16 & 255) / 255F, (c >> 8 & 255) / 255F, (c & 255) / 255F, s, s)); }
        });
        if (q.containsKey("core")) for (String n : q.get("core").split(",")) {    // what is plugged into the suit
            ArmsModel m = Sheet.model(n.startsWith("bays") ? n : "core_" + n);
            float[] g = x.suitGear.clone();
            g[Gear.OPEN.ordinal()] = num(q, "open", u, 1);
            Matrix4f[] local = new Matrix4f[m.parts.size()];
            m.pose(g, local);
            for (ArmsModel.Part p : m.parts) r.draw(p.faces, p.flags, new Matrix4f(x.body.bones[Bone.of(p.bone).ordinal()]).mul(local[p.index]), Sheet.tex(m.name), 1, null);
        }
        late.forEach(Runnable::run);
        if (q.containsKey("bones")) for (Bone b : Bone.ALL) if (b.parent != null) r.ray(x.body.bones[b.parent.ordinal()].transformPosition(new Vector3f(b.parent.pivot)), x.body.bones[b.ordinal()].transformPosition(new Vector3f(b.pivot)), .5F, 1, .5F, .1F, 1, 1);
        BufferedImage im = r.image();
        if (q.containsKey("label")) Sheet.label(im, q.get("label"));
        return im;
    }
}
