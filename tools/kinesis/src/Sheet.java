import com.miophas.singularity_iteration.common.armament.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;
import javax.imageio.ImageIO;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * PROJECT FORGE: a sheet of one asset from several sides. Sheet OUT.png CELLW CELLH COLUMNS spec... where a spec is
 * asset[;yaw=..][;pitch=..][;look=GAME|CLAY|STUDIO][;only=part,part][;drop=part][;GEAR=value][;size=..][;at=x,y,z][;explode=..][;label=..][;bg=rrggbb]
 */
public final class Sheet {
    static final Path DIR = Path.of(System.getProperty("arms", "build/kinesis/assets"));
    static final Map<String, ArmsModel> MODELS = new java.util.concurrent.ConcurrentHashMap<>();
    static final Map<String, Raster.Tex> TEX = new java.util.concurrent.ConcurrentHashMap<>();

    static ArmsModel model(String n) {
        return MODELS.computeIfAbsent(n, k -> {
            try (InputStream in = new BufferedInputStream(Files.newInputStream(DIR.resolve(k + ".arms")))) { return ArmsModel.read(in); } catch (IOException x) { throw new UncheckedIOException(x); }
        });
    }

    static Raster.Tex tex(String n) {
        return TEX.computeIfAbsent(n, k -> { try { return Raster.Tex.read(DIR.resolve(k + ".png")); } catch (IOException x) { throw new UncheckedIOException(x); } });
    }

    public static void main(String[] a) throws Exception {
        System.setProperty("java.awt.headless", "true");
        int w = Integer.parseInt(a[1]), h = Integer.parseInt(a[2]), cols = Integer.parseInt(a[3]), n = a.length - 4, rows = (n + cols - 1) / cols;
        BufferedImage out = new BufferedImage(w * cols, h * rows, BufferedImage.TYPE_INT_RGB);
        java.util.List<BufferedImage> cells = IntStream.range(0, n).parallel().mapToObj(i -> one(a[i + 4], w, h)).collect(Collectors.toList());
        Graphics2D g = out.createGraphics();
        for (int i = 0; i < n; i++) g.drawImage(cells.get(i), i % cols * w, i / cols * h, null);
        g.dispose();
        Path o = Path.of(a[0]);
        if (o.getParent() != null) Files.createDirectories(o.getParent());
        ImageIO.write(out, "png", o.toFile());
    }

    static BufferedImage one(String spec, int w, int h) {
        String[] s = spec.split(";");
        Map<String, String> q = new HashMap<>();
        for (int i = 1; i < s.length; i++) { int k = s[i].indexOf('='); q.put(s[i].substring(0, k), s[i].substring(k + 1)); }
        Raster r = new Raster(w, h, 3);
        r.look = Raster.Look.valueOf(q.getOrDefault("look", "GAME"));
        int bg = (int) Long.parseLong(q.getOrDefault("bg", r.look == Raster.Look.GAME ? "8d97a2" : "b9bec4"), 16);
        r.clear(bg, mul(bg, 0.72F));
        java.util.List<ArmsModel> ms = Arrays.stream(s[0].split("\\+")).map(Sheet::model).toList();
        float[] ch = new float[Gear.COUNT];
        ch[Gear.ENERGY.ordinal()] = ch[Gear.READY.ordinal()] = 1;
        for (var e : q.entrySet()) if (e.getKey().equals(e.getKey().toUpperCase())) ch[Gear.of(e.getKey()).ordinal()] = Float.parseFloat(e.getValue());
        Set<String> only = q.containsKey("only") ? Set.of(q.get("only").split(",")) : null, drop = q.containsKey("drop") ? Set.of(q.get("drop").split(",")) : Set.of();
        float ex = Float.parseFloat(q.getOrDefault("explode", "0"));
        Vector3f lo = new Vector3f(1e9F), hi = new Vector3f(-1e9F);
        java.util.List<Object[]> todo = new ArrayList<>();
        Map<String, Matrix4f> bones = bones(q);
        ArmsModel held = q.containsKey("held") ? model(q.get("held").split("@")[0]) : null;
        if (held != null) { ms = new ArrayList<>(ms); ms.add(held); }
        for (ArmsModel m : ms) {
            Matrix4f[] at = new Matrix4f[m.parts.size()];
            m.pose(ch, at);
            if (q.containsKey("unfold") && m.name.startsWith("suit_")) {                    // the same opening that the pieces fly with
                float open = Float.parseFloat(q.get("unfold"));
                for (ArmsModel.Part p : m.parts) {
                    ArmsModel.Part c = p;
                    while (c.parent >= 0) c = m.parts.get(c.parent);
                    Matrix4f l = ArmsModel.local(p, ch, new Matrix4f());
                    if (p.parent >= 0 && !Donning.shuts(p)) Donning.unfold(c, p, open, l);
                    at[p.index] = p.parent < 0 ? l : new Matrix4f(at[p.parent]).mul(l);
                }
            }
            Vector3f mid = new Vector3f();
            for (ArmsModel.Part p : m.parts) {
                if (only != null && !under(m, p, only) || under(m, p, drop)) continue;
                Matrix4f t = new Matrix4f(bones.getOrDefault(p.bone, held != null && m == held ? bones.get("held") : new Matrix4f()));
                if (ex != 0 && m.name.startsWith("suit_")) { Vector3f d = new Vector3f(p.middle).sub(0, 17, 0); if (p.level == 0) d.zero(); t.translate(d.mul(1.5F + .7F * p.level, .75F, 1.6F + .8F * p.level).mul(ex)); }
                else if (ex != 0) { ArmsModel.Part c = p; Vector3f d = new Vector3f(); while (true) { Vector3f v = burst(c); d.add(v); if (c.parent < 0) break; c = m.parts.get(c.parent); } t.translate(d.mul(ex)); }
                t.mul(at[p.index]);
                for (float[] f : p.faces) for (int i = 0; i < 20; i += 5) { t.transformPosition(f[i], f[i + 1], f[i + 2], mid); lo.min(mid); hi.max(mid); }
                todo.add(new Object[]{p, t, m});
            }
        }
        Vector3f at = new Vector3f(lo).add(hi).mul(0.5F), sz = new Vector3f(hi).sub(lo);
        if (q.containsKey("at")) { String[] v = q.get("at").split(","); at.set(Float.parseFloat(v[0]), Float.parseFloat(v[1]), Float.parseFloat(v[2])); }
        float yaw = Float.parseFloat(q.getOrDefault("yaw", "30")), pitch = Float.parseFloat(q.getOrDefault("pitch", "12"));
        double ya = Math.toRadians(yaw), pa = Math.toRadians(pitch);
        float wide = (float) (Math.abs(Math.cos(ya)) * sz.x + Math.abs(Math.sin(ya)) * sz.z), tall = (float) (Math.cos(pa) * sz.y + Math.abs(Math.sin(pa)) * (Math.abs(Math.sin(ya)) * sz.x + Math.abs(Math.cos(ya)) * sz.z));
        float size = q.containsKey("size") ? Float.parseFloat(q.get("size")) : Math.max(tall, wide * h / w) * 0.56F;
        r.camera(at, yaw, pitch, size / (float) Math.tan(Math.toRadians(14)), 28, size);
        if (r.look != Raster.Look.GAME) { r.light(at, Math.max(size, sz.length() / 2) * 1.2F); for (Object[] o : todo) r.cast(((ArmsModel.Part) o[0]).faces, (Matrix4f) o[1]); }
        for (Object[] o : todo) { ArmsModel.Part p = (ArmsModel.Part) o[0]; r.draw(p.faces, p.flags, (Matrix4f) o[1], tex(((ArmsModel) o[2]).name), Float.parseFloat(q.getOrDefault("glow", "1")), null); }
        BufferedImage im = r.image();
        if (q.containsKey("label")) label(im, q.get("label"));
        return im;
    }

    static final String[][] TREE = {{"pelvis", "", "0", "12", "0"}, {"chest", "pelvis", "0", "12", "0"}, {"head", "chest", "0", "24", "0"}, {"upperarm_l", "chest", "5", "22", "0"}, {"upperarm_r", "chest", "-5", "22", "0"},
        {"forearm_l", "upperarm_l", "6", "18", "0"}, {"forearm_r", "upperarm_r", "-6", "18", "0"}, {"thigh_l", "pelvis", "2", "12", "0"}, {"thigh_r", "pelvis", "-2", "12", "0"}, {"shin_l", "thigh_l", "2", "6", "0"}, {"shin_r", "thigh_r", "-2", "6", "0"},
        {"foot_l", "shin_l", "2", "1.5", "0"}, {"foot_r", "shin_r", "-2", "1.5", "0"}};

    /** pose=bone:pitch/yaw/roll,...,root:x/y/z ; held=asset@x/y/z/pitch/yaw/roll/scale ; grip_l=x/y/z and grip_r=... in the space of what is held: the arms find their way there. */
    static Map<String, Matrix4f> bones(Map<String, String> q) {
        Map<String, float[]> pose = new HashMap<>();
        if (q.containsKey("pose")) for (String e : q.get("pose").split(",")) pose.put(e.substring(0, e.indexOf(':')), nums(e.substring(e.indexOf(':') + 1)));
        Map<String, Matrix4f> b = tree(pose);
        if (q.containsKey("held")) {
            float[] h = nums(q.get("held").split("@")[1]);
            Matrix4f m = new Matrix4f().translate(h[0], h[1], h[2]).rotateYXZ((float) Math.toRadians(h[4]), (float) Math.toRadians(h[3]), (float) Math.toRadians(h[5])).scale(h[6]);
            for (String s : new String[]{"l", "r"}) if (q.containsKey("grip_" + s)) {
                float[] g = nums(q.get("grip_" + s));
                Vector3f to = m.transformPosition(new Vector3f(g[0], g[1], g[2]));
                float sx = s.equals("l") ? 1 : -1, best = 1e9F;
                float[] a = {-30, 0, 0}, e = {-50, 0, 0}, ba = a, be = e;
                Random rnd = new Random(5);
                for (int i = 0; i < 9000; i++) {
                    float w = i < 2500 ? 90 : 90F * (float) Math.exp(-(i - 2500) / 1100F) + 0.3F;
                    a = new float[]{ba[0] + w * (float) rnd.nextGaussian(), ba[1] + w * 0.6F * (float) rnd.nextGaussian(), Math.max(-20, Math.min(70, sx * ba[2] + w * 0.5F * (float) rnd.nextGaussian())) * sx};
                    e = new float[]{Math.max(-130, Math.min(-4, be[0] + w * (float) rnd.nextGaussian())), 0, 0};
                    pose.put("upperarm_" + s, a); pose.put("forearm_" + s, e);
                    Vector3f p = tree(pose).get("forearm_" + s).transformPosition(new Vector3f(6 * sx, 12.5F, 0));
                    float c = p.distance(to) + 0.004F * (Math.abs(a[1]) + Math.abs(a[2])) + (a[0] < -120 || a[0] > 60 ? 5 : 0);
                    if (c < best) { best = c; ba = a; be = e; }
                }
                pose.put("upperarm_" + s, ba); pose.put("forearm_" + s, be);
            }
            b = tree(pose);
            b.put("held", m);
        }
        return b;
    }

    static float[] nums(String s) { String[] v = s.split("/"); float[] f = new float[v.length]; for (int i = 0; i < f.length; i++) f[i] = Float.parseFloat(v[i]); return f; }

    static Map<String, Matrix4f> tree(Map<String, float[]> pose) {
        Map<String, Matrix4f> b = new HashMap<>();
        float[] r = pose.getOrDefault("root", new float[3]);
        for (String[] t : TREE) {
            Matrix4f m = t[1].isEmpty() ? new Matrix4f().translate(r[0], r[1], r[2]) : new Matrix4f(b.get(t[1]));
            float[] a = pose.getOrDefault(t[0], new float[3]);
            float x = Float.parseFloat(t[2]), y = Float.parseFloat(t[3]), z = Float.parseFloat(t[4]);
            b.put(t[0], m.translate(x, y, z).rotateYXZ((float) Math.toRadians(a[1]), (float) Math.toRadians(a[0]), (float) Math.toRadians(a[2])).translate(-x, -y, -z));
        }
        for (String s : new String[]{"l", "r"}) { b.put("hand_" + s, b.get("forearm_" + s)); b.put("hip_" + s, b.get("pelvis")); b.put("shoulder_" + s, b.get("chest")); }
        return b;
    }

    static void label(BufferedImage im, String t) {
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(new Font("Hiragino Sans GB", Font.PLAIN, Math.max(15, im.getHeight() / 27)));
        int h = im.getHeight();
        g.setColor(new Color(20, 24, 28)); g.drawString(t, 11, h - 10); g.setColor(Color.WHITE); g.drawString(t, 10, h - 11);
        g.dispose();
    }

    /** Which way a component goes when the thing is pulled apart: away from the bone it sits on. */
    static Vector3f burst(ArmsModel.Part p) {
        Vector3f v = new Vector3f(p.middle).sub(p.pivot);
        return v.lengthSquared() < 1e-3F ? v.set(0, 0, 0) : v;
    }

    static boolean under(ArmsModel m, ArmsModel.Part p, Set<String> names) {
        while (true) { if (names.contains(p.name)) return true; if (p.parent < 0) return false; p = m.parts.get(p.parent); }
    }

    static int mul(int c, float k) { return (int) ((c >> 16 & 255) * k) << 16 | (int) ((c >> 8 & 255) * k) << 8 | (int) ((c & 255) * k); }
}
