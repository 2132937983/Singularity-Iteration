package fieldpreview;

import com.miophas.singularity_iteration.common.client.field.ActionField;
import com.miophas.singularity_iteration.common.client.field.CellField;
import com.miophas.singularity_iteration.common.client.field.FieldFrame;
import com.miophas.singularity_iteration.common.client.field.FieldMoments;
import com.miophas.singularity_iteration.common.client.field.FlightField;
import com.miophas.singularity_iteration.common.client.field.FlightLook;
import com.miophas.singularity_iteration.common.client.field.ThrustField;
import com.miophas.singularity_iteration.common.client.field.Wake;
import com.miophas.singularity_iteration.common.suit.FlightPoseRules;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/** Short plays: each is a function of time, worked out again from its start for every frame. */
final class Scenes {
    record Shot(FieldFrame frame, float[] model, float[] look, float[] up, float fov, String note) {}

    /** What a flight does at a time. Speed in blocks a tick; angles in degrees. */
    private interface Plan { void at(double t, Flight f); }

    private static final class Flight {
        double speed, yaw, pitch;
        double slip, brake, gather, slam;
        boolean graviton, ground;
        double coherence = 1;
    }

    private final Map<String, Object[]> flights = new LinkedHashMap<>();
    private final Mannequin quantum, nano, bronze;

    Scenes(Path assets) throws Exception {
        quantum = new Mannequin(assets, "quantum");
        nano = new Mannequin(assets, "nano");
        bronze = new Mannequin(assets, "bronze");
        flight("hover", 0, 69.2, 0, (t, f) -> { });
        flight("hover_high", 0, 74, 0, (t, f) -> { });
        flight("cruise", 0, 82, 0, (t, f) -> { f.speed = Math.min(2.5, 0.4 + t * 1.6); f.yaw = 26 * Math.sin(t * 0.9); });
        flight("breach", 0, 84, 0, (t, f) -> { f.speed = Math.min(4.5, 2.2 + t * 0.95); f.gather = Math.max(0, Math.min(1, (t - 0.3) / 0.5)) * (f.speed < 3.2 ? 1 : 0); });
        flight("slipstream", 0, 86, 0, (t, f) -> { f.speed = t < 1.2 ? 4.4 : Math.min(8.8, 4.4 + (t - 1.2) * 9); f.slip = Math.max(0, Math.min(1, (t - 1.2) / 0.35)); f.yaw = t > 2 ? 10 * Math.sin((t - 2) * 1.1) : 0; });
        flight("brake", 0, 82, 0, (t, f) -> { f.speed = t < 1.6 ? 4.2 : Math.max(0, 4.2 - (t - 1.6) * 4.6); f.brake = t > 1.6 && f.speed > 0.05 ? 1 : Math.max(0, 1 - (t - 2.5) * 5) * (t > 2 ? 1 : 0); });
        flight("skim", 0, 65.4, 24, (t, f) -> { f.speed = 2.4; });
        flight("graviton_hover", 0, 69.2, 0, (t, f) -> f.graviton = true);
        flight("graviton_cruise", 0, 82, 0, (t, f) -> { f.graviton = true; f.speed = Math.min(3.1, 0.4 + t * 2); f.yaw = 20 * Math.sin(t); });
        flight("slam", 0, 92, 0, (t, f) -> { f.graviton = true; f.slam = t > 0.4 && t < 0.79 ? 1 : 0; f.pitch = f.slam > 0 ? 90 : 0; f.speed = f.slam > 0 ? Math.min(3.8, 1.2 + (t - 0.4) * 14) : 0; f.ground = t >= 0.79; });
        flight("takeoff", 0, 66, 0, (t, f) -> { f.speed = t < 0.5 ? 0 : t < 1.4 ? 0.22 : 0; f.pitch = -90; f.ground = t < 0.5; });
        flight("decoherent", 0, 82, 0, (t, f) -> { f.speed = 2.6; f.coherence = Math.max(0, 1 - t * 0.5); });
    }

    // ------------------------------------------------------------------ abilities: someone stands on the plaza, two others by the wall

    private interface Act { void show(FieldFrame f, FieldMoments all, double t, Actor me); }

    /** What a scene may change of the one in the middle. */
    private static final class Actor {
        double x, y = 66, z;
        float coherence = 1, boot = 1, out;
        boolean ownEyes, gone;
        /** Colour and light of the skin, when it is not the one the suit rests in. */
        float[] glow;
        final java.util.List<float[]> hits = new java.util.ArrayList<>();   // place on the body, age, strength
    }

    private static final double[][] OTHERS = {{-2.6, 66, 6}, {3.4, 66, 5}};

    private static double[] at(Actor a) { return new double[]{a.x, a.y, a.z}; }

    private void act(String name, Act act) { flights.put(name, new Object[]{act}); }

    {
        act("suit", (f, all, t, me) -> { });
        act("suit_low", (f, all, t, me) -> me.coherence = 0.25F);
        act("boot", (f, all, t, me) -> me.boot = (float) Math.min(1, t / 1.8));
        act("hit", (f, all, t, me) -> {
            me.hits.add(new float[]{0.1F, 1.25F, -0.2F, (float) t, 1});
            ActionField.deflect(all, 0, 0.1, 67.25, 0.35, 0, 0, 1, 0.6F);
        });
        act("units", (f, all, t, me) -> units(f, t));
        act("jet", (f, all, t, me) -> {
            me.y = 66.9;
            float power = (float) Math.min(1, 0.25 + t * 0.5);
            for (int side = -1; side <= 1; side += 2) {
                ThrustField.quantum(f, me.x + 0.166 * side, me.y + 0.735, me.z - 0.427, 0.7F, power, 1, 0, 0, false);
                ThrustField.quantum(f, me.x + 0.117 * side, me.y + 0.02, me.z, 1, power * 0.6F, 1, 0, 0, false);
            }
        });
        act("jet_graviton", (f, all, t, me) -> {
            me.y = 66.9;
            for (int side = -1; side <= 1; side += 2) ThrustField.quantum(f, me.x + 0.117 * side, me.y + 0.02, me.z, 1.5F, (float) Math.min(1, 0.25 + t * 0.5), 1, 0, 0, true);
        });
        act("jet_electric", (f, all, t, me) -> {
            me.y = 66.9;
            for (int side = -1; side <= 1; side += 2) ThrustField.electric(f, me.x + 0.152 * side, me.y + 0.76, me.z - 0.246, 1, 0, 1, (float) Math.min(1, 0.25 + t * 0.5), 0, 0.1F, 0);
        });
        act("field", (f, all, t, me) -> {
            int first = 0, n = 0;
            if (t > 0.9) { first = f.hit(0.3F, 0.35F, 0.88F, (float) (t - 0.9), 1, 0); n++; }
            if (t > 1.15) { f.hit(-0.55F, 0.5F, 0.67F, (float) (t - 1.15), 1.2F, 0); n++; }
            ActionField.field(f, 0, 67, 0, 3.4F, 1, (float) t, 0, 2, me.ownEyes, first, n);
        });
        act("field_break", (f, all, t, me) -> {
            if (t < 0.4) ActionField.field(f, 0, 67, 0, 3.4F, 1, 5 + (float) t, 0.9F, 2, me.ownEyes, 0, 0);
            ActionField.fieldEnd(all, 0.4, 0, 67, 0, 3.4F, 0.5F, 2, true, me.ownEyes);
        });
        act("totality", (f, all, t, me) -> ActionField.totality(f, 0, 66, 0, 1.8F, 0, 1, (float) t, (float) (1 - t / 8), me.ownEyes));
        act("well", (f, all, t, me) -> ActionField.well(f, 1.5, 67.2, 7, 6, (float) t, (float) (3 - t), 66));
        act("dilation", (f, all, t, me) -> ActionField.dilation(f, 0, 66.9, 0, 9, (float) t, (float) (1 - t / 8), 66));
        act("blink", (f, all, t, me) -> {
            ActionField.blink(all, 0.3, 0, 66, 0, -5, 66, 7, 1, me.ownEyes);
            if (t > 0.38) { me.x = -5; me.z = 7; }
        });
        act("phase", (f, all, t, me) -> {
            me.out = t > 0.35 ? 1 : 0;
            ActionField.phaseShift(all, 0.1, () -> at(me), 1.8F, true);
            if (me.ownEyes) ActionField.phaseView(f, me.out);
            ActionField.phasePass(all, 1.0, 0, 67.2, 0, 0.3F, 0.1F, 0.94F);
        });
        act("volley", (f, all, t, me) -> {
            for (double[] o : OTHERS) {
                ActionField.volley(all, 0.1, new double[]{0, 67.3, 0}, new double[]{o[0], 67.1, o[2]}, false);
                ActionField.volleyHit(all, 0.35, o[0], 67.1, o[2], 1);
            }
        });
        act("resonance", (f, all, t, me) -> ActionField.resonance(all, 0.1, 0, 66.9, 0, 8));
        act("decohere", (f, all, t, me) -> { me.coherence = (float) Math.max(0, 1 - t * 4); ActionField.decohere(all, 0.1, () -> at(me), 1.8F, true); });
        act("recohere", (f, all, t, me) -> { me.coherence = (float) Math.min(1, t); ActionField.recohere(all, 0.1, () -> at(me), 1.8F); });
        act("nano_burst", (f, all, t, me) -> CellField.burst(all, 0.1, 0, 66.9, 0, 6, new float[]{0.36F, 0.95F, 0.75F}, 1, new double[][]{{-2.6, 67, 6}, {3.4, 67, 5}}));
        act("nano_dash", (f, all, t, me) -> {
            java.util.List<double[]> path = new java.util.ArrayList<>();
            for (int i = 0; i <= Math.min(5, (int) (t * 20)); i++) path.add(new double[]{0, 66, i * 1.2});
            me.z = path.get(path.size() - 1)[2];
            CellField.dash(all, 0, path, new float[]{0.36F, 0.95F, 0.75F}, false);
        });
        act("camo", (f, all, t, me) -> { me.gone = true; me.out = 1; me.glow = new float[]{0.36F, 0.92F, 1, 0.22F}; });
        act("camo_on", (f, all, t, me) -> { me.out = (float) Math.min(1, t); me.gone = t > 0.6; me.glow = new float[]{0.36F, 0.92F, 1, 1.4F}; });
        act("phased", (f, all, t, me) -> { me.gone = true; me.out = 1; float[] c = FieldFrame.shiftColor(0.25F); me.glow = new float[]{c[0], c[1], c[2], 0.9F}; });
        act("ghost", (f, all, t, me) -> { me.gone = true; me.glow = new float[]{0.36F, 0.92F, 1, 1.6F * (float) (1 - t)}; });
        act("ghost_slow", (f, all, t, me) -> { me.gone = true; float[] c = FieldFrame.shiftColor(-0.6F); me.glow = new float[]{c[0], c[1], c[2], 0.7F}; });
        act("mesh", (f, all, t, me) -> {
            me.boot = (float) Math.min(1, t / 0.5);
            me.glow = new float[]{1, 0.66F, 0.16F, t < 0.4 ? 2.4F : 0.8F};
            if (t > 0.8) { me.hits.add(new float[]{0, 1.2F, -0.2F, (float) t - 0.8F, 1.2F}); CellField.struck(all, 0.8, 0, 67.1, 0.5, 0, 0, 1, new float[]{1, 0.66F, 0.16F}); }
        });
        act("search", (f, all, t, me) -> CellField.search(all, 0.05, 0, 67.6, 0, 0.1F, -0.1F, 1, 24, false, new float[]{0.4F, 1, 0.85F}));
        act("search_round", (f, all, t, me) -> CellField.search(all, 0.05, 0, 67.6, 0, 0, 0, 1, 16, true, new float[]{0.4F, 1, 0.85F}));
        act("mark", (f, all, t, me) -> { for (double[] o : OTHERS) CellField.mark(f, o[0], o[1] + 0.05, o[2], 0.8F, 1.8F, (float) t % 1, new float[]{1, 0.35F, 0.3F}); });
        act("shorted", (f, all, t, me) -> CellField.shorted(all, 0.02, at(me), 0.36F, 1.8F, new float[]{0.36F, 0.92F, 1}));
        act("nano_rebound", (f, all, t, me) -> CellField.rebound(all, 0.05, 0, 66, 0, new float[]{0.3F, 0.76F, 1}, 1));
        act("shield_break", (f, all, t, me) -> ActionField.shield(all, 0.1, () -> at(me), 1.8F, false));
        act("shield_back", (f, all, t, me) -> ActionField.shield(all, 0.1, () -> at(me), 1.8F, true));
    }

    private Shot act(String name, Act act, double t, Map<String, String> q) {
        boolean fp = q.getOrDefault("eye", "tp").equals("fp");
        Actor me = new Actor();
        me.ownEyes = fp;
        FieldFrame f = new FieldFrame();
        FieldMoments all = new FieldMoments();
        float az = (float) Math.toRadians(number(q, "turn", 20)), el = (float) Math.toRadians(number(q, "tilt", fp ? 0 : 12)), dist = (float) number(q, "dist", 6);
        float[] look = {(float) (-Math.sin(az) * Math.cos(el)), (float) -Math.sin(el), (float) (Math.cos(az) * Math.cos(el))}, side = {(float) -Math.cos(az), 0, (float) -Math.sin(az)};
        float[] up = {side[1] * look[2] - side[2] * look[1], side[2] * look[0] - side[0] * look[2], side[0] * look[1] - side[1] * look[0]};
        double ex = fp ? 0 : -look[0] * dist, ey = 67.3 - (fp ? -0.3 : look[1] * dist), ez = fp ? 0 : -look[2] * dist;
        f.begin(ex, ey, ez, look[0], look[1], look[2], (float) t + 40);
        act.show(f, all, t, me);
        all.show(f, t);
        String suit = q.getOrDefault("suit", "quantum");
        Mannequin who = suit.equals("nano") ? nano : suit.equals("bronze") ? bronze : quantum;
        java.util.List<float[]> meshes = new java.util.ArrayList<>();
        if (!fp) {
            var posed = who.pose(new Matrix4f().translate((float) (me.x - ex), (float) (me.y - ey), (float) (me.z - ez)).rotateY((float) Math.PI), Mannequin.standing(), false);
            if (!me.gone) meshes.add(posed.mesh());
            int first = 0;
            for (int i = 0; i < me.hits.size(); i++) {
                float[] h = me.hits.get(i);
                int k = f.hit(h[0], h[1], h[2], h[3], h[4], 0);
                if (i == 0) first = k;
            }
            float order = suit.equals("nano") ? 1 : suit.equals("bronze") ? 0 : 2;
            float[] accent = order == 1 ? new float[]{0.27F, 0.88F, 0.44F} : order == 0 ? new float[]{1, 0.72F, 0.35F} : new float[]{0.24F, 0.71F, 1};
            var skin = new FieldFrame.Skin(order, me.coherence, me.boot, f.time, first, me.hits.size(), false);
            if (me.glow != null) accent = me.glow;
            f.tint(accent[0], accent[1], accent[2], accent.length > 3 ? accent[3] : 0.6F);
            for (float[] quad : posed.skin()) f.skin(skin, quad);
            if (me.out > 0) {
                var bends = new FieldFrame.Skin(order, 1, 1, f.time, 0, 0, true);
                f.light(me.out);
                for (float[] quad : posed.skin()) f.skin(bends, quad);
            }
        }
        for (double[] o : OTHERS) if (!name.startsWith("suit") && !name.equals("boot")) meshes.add(nano.pose(new Matrix4f().translate((float) (o[0] - ex), (float) (o[1] - ey), (float) (o[2] - ez)), Mannequin.standing(), false).mesh());
        int n = 0;
        for (float[] m : meshes) n += m.length;
        float[] model = new float[n];
        n = 0;
        for (float[] m : meshes) { System.arraycopy(m, 0, model, n, m.length); n += m.length; }
        return new Shot(f, model, look, up, 70, name);
    }

    /** The marks of the units as FxDraw writes them: the little map, a print, the ring of the gel, a guided shot, the ring of a repair. */
    private static void units(FieldFrame f, double t) {
        double c = Math.cos(t), s = Math.sin(t);
        double[][] p = new double[8][];
        for (int i = 0; i < 8; i++) {
            double a = (i & 1) == 0 ? -0.13 : 0.13, b = (i & 2) == 0 ? -0.09 : 0.09, d = (i & 4) == 0 ? -0.13 : 0.13;
            p[i] = new double[]{c * a - s * d, 67.5 + b, 0.62 + s * a + c * d};
        }
        for (int i = 0; i < 8; i++) for (int bit = 1; bit < 8; bit <<= 1) if ((i | bit) != i) line(f, p[i], p[i | bit], 0.012, 0x4DE8C8, 0.85F);
        double[] eye = {0, 67.6, 0.3};
        line(f, eye, p[0], 0.006, 0x4DE8C8, 0.42F);
        line(f, eye, p[1], 0.006, 0x4DE8C8, 0.42F);
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3, b = a + Math.PI / 3;
            line(f, new double[]{1.4 + 0.2 * Math.cos(a), 66.02, 0.8 + 0.2 * Math.sin(a)}, new double[]{1.4 + 0.2 * Math.cos(b), 66.02, 0.8 + 0.2 * Math.sin(b)}, 0.03, 0x70E060, 0.7F);
        }
        ring(f, 0, 66.03, 0, 0.9, 0.06, 0x4FC3F7, 0.75F);
        ring(f, 0, 67.1, 0, 0.42, 0.07, 0xC9FFE6, 0.7F);
        for (int i = 0; i < 8; i++) {
            double[] a = {-2.4 + i * 0.5, 67.4 + 0.3 * Math.sin(i * 0.5), 2.5}, b = {-2.4 + (i + 1) * 0.5, 67.4 + 0.3 * Math.sin((i + 1) * 0.5), 2.5};
            line(f, a, b, 0.085, 0xFFC94D, 0.45F * (i + 1) / 8);
            line(f, a, b, 0.035, 0xFF4D6D, 0.85F * (i + 1) / 8);
        }
    }

    private static void corner(FieldFrame f, double x, double y, double z, int rgb, float a) {
        f.quads.place((float) (x - f.eyeX), (float) (y - f.eyeY), (float) (z - f.eyeZ));
        f.quads.color((rgb >> 16 & 255) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F, a);
    }

    private static void line(FieldFrame f, double[] a, double[] b, double width, int rgb, float alpha) {
        double ax = b[0] - a[0], ay = b[1] - a[1], az = b[2] - a[2];
        double mx = (a[0] + b[0]) / 2 - f.eyeX, my = (a[1] + b[1]) / 2 - f.eyeY, mz = (a[2] + b[2]) / 2 - f.eyeZ;
        double sx = ay * mz - az * my, sy = az * mx - ax * mz, sz = ax * my - ay * mx, k = width / 2 / Math.max(1.0E-9, Math.sqrt(sx * sx + sy * sy + sz * sz));
        corner(f, a[0] + sx * k, a[1] + sy * k, a[2] + sz * k, rgb, alpha);
        corner(f, a[0] - sx * k, a[1] - sy * k, a[2] - sz * k, rgb, alpha);
        corner(f, b[0] - sx * k, b[1] - sy * k, b[2] - sz * k, rgb, alpha);
        corner(f, b[0] + sx * k, b[1] + sy * k, b[2] + sz * k, rgb, alpha);
    }

    private static void ring(FieldFrame f, double x, double y, double z, double r, double width, int rgb, float alpha) {
        for (int i = 0; i < 36; i++) {
            double a = i * Math.PI / 18, b = a + Math.PI / 18;
            corner(f, x + r * Math.cos(a), y, z + r * Math.sin(a), rgb, alpha);
            corner(f, x + r * Math.cos(b), y, z + r * Math.sin(b), rgb, alpha);
            corner(f, x + (r + width) * Math.cos(b), y, z + (r + width) * Math.sin(b), rgb, 0);
            corner(f, x + (r + width) * Math.cos(a), y, z + (r + width) * Math.sin(a), rgb, 0);
        }
    }

    private void flight(String name, double x, double y, double z, Plan plan) { flights.put(name, new Object[]{x, y, z, plan}); }

    String[] names() { return flights.keySet().toArray(String[]::new); }

    Shot frame(Map<String, String> q) {
        String name = q.getOrDefault("scene", "hover");
        double t = Double.parseDouble(q.getOrDefault("t", "1"));
        Object[] scene = flights.getOrDefault(name, flights.get("hover"));
        return scene.length == 1 ? act(name, (Act) scene[0], t, q) : flight(name, scene, t, q);
    }

    private static double number(Map<String, String> q, String key, double other) { return q.containsKey(key) ? Double.parseDouble(q.get(key)) : other; }

    // ------------------------------------------------------------------ flights

    private Shot flight(String name, Object[] scene, double t, Map<String, String> q) {
        double x = (double) scene[0], y = (double) scene[1], z = (double) scene[2];
        Plan plan = (Plan) scene[3];
        boolean fp = q.getOrDefault("eye", "tp").equals("fp");
        Wake wake = new Wake();
        FieldMoments moments = new FieldMoments();
        Flight f = new Flight(), was = new Flight();
        boolean over = false;
        double since = 99, slipSince = 99, bank = 0, yawRate = 0, flightTime = 5, slamTime = 0, landTimer = 0, hover = 1, brakeSmooth = 0, dt = 0.05;
        double vx = 0, vy = 0, vz = 0;
        double oldX = x, oldY = y, oldZ = z;
        int steps = (int) Math.floor(t / dt);
        for (int n = 0; n <= steps + 1; n++) {
            double now = n * dt;
            f = new Flight();
            plan.at(now, f);
            yawRate = (f.yaw - was.yaw) / dt;
            bank += (Math.max(-1, Math.min(1, yawRate / 60)) - bank) * 0.3;
            double yaw = Math.toRadians(f.yaw), pitch = Math.toRadians(f.pitch);
            vx = -Math.sin(yaw) * Math.cos(pitch) * f.speed;
            vy = -Math.sin(pitch) * f.speed;
            vz = Math.cos(yaw) * Math.cos(pitch) * f.speed;
            hover += ((f.speed < 0.3 && !f.ground ? 1 : 0) - hover) * 0.35;
            brakeSmooth += (f.brake - brakeSmooth) * 0.5;
            double ground = World.ground(x, y, z);
            boolean past = !f.graviton && (over ? f.speed > 2.88 : f.speed >= 3.2);
            double l = Math.max(1.0E-6, f.speed);
            if (n > 0 && past && !over) { FlightField.breach(moments, now, x, y + 0.9, z, (float) (vx / l), (float) (vy / l), (float) (vz / l), ground, true); since = 0; }
            if (n > 0 && !past && over) FlightField.fallback(moments, now, x, y + 0.9, z, (float) vx, (float) vy, (float) vz);
            if (f.slip > 0 && was.slip == 0) { FlightField.slipIn(moments, now, x, y + 0.9, z, (float) (vx / l), (float) (vy / l), (float) (vz / l), true); slipSince = 0; }
            if (was.speed < 0.45 && f.speed >= 0.45 && f.pitch == 0) FlightField.boost(moments, now, x, y + 0.9, z, (float) (vx / l), (float) (vy / l), (float) (vz / l), fp);
            if (was.slam > 0 && f.slam == 0) { FlightField.slam(moments, now, x, ground, z, 8, true); landTimer = FlightPoseRules.SLAM_LAND_SECONDS; y = ground; }
            if (was.ground && !f.ground && n > 0) FlightField.takeoff(moments, now, x, y, z, f.graviton);
            slamTime = f.slam > 0 ? slamTime + dt : 0;
            landTimer = Math.max(0, landTimer - dt);
            over = past;
            since += dt;
            slipSince += dt;
            float cb = (float) Math.cos(bank), sb = (float) Math.sin(bank);
            wake.push(x, y + 0.9, z, (float) -Math.cos(yaw) * cb, -sb, (float) -Math.sin(yaw) * cb, (float) (f.speed / 3.2), (float) f.slip,
                (float) (f.graviton ? 0 : Math.min(1, Math.max(0, f.speed - 0.3) / 0.8)), now);
            was = f;
            oldX = x;
            oldY = y;
            oldZ = z;
            if (n <= steps) {
                x += vx;
                y += vy;
                z += vz;
            }
        }
        double part = t / dt - steps;
        // the last entry is one tick ahead of the shown moment: the game draws between two ticks as well
        x = oldX + (x - oldX) * 0 - vx * (1 - part);
        y = f.ground ? y : oldY - vy * (1 - part);
        z = oldZ - vz * (1 - part);

        float cruise = (float) Math.min(1, f.speed / 1.4), slip = (float) f.slip;
        FlightLook s = new FlightLook();
        s.own = true;
        s.ownEyes = fp;
        s.x = x;
        s.y = y + 0.9;
        s.z = z;
        s.solesX = x;
        s.solesY = y;
        s.solesZ = z;
        s.vx = (float) vx;
        s.vy = (float) vy;
        s.vz = (float) vz;
        s.speed = (float) f.speed;
        s.index = (float) (f.speed / 3.2);
        s.present = f.ground ? 0 : 1;
        s.hover = (float) hover;
        s.breach = over ? 1 : (float) Math.max(0, 1 - 0);
        if (!over) s.breach = 0;
        s.slip = slip;
        s.gather = (float) f.gather;
        s.brake = (float) brakeSmooth;
        s.sinceBreach = (float) since;
        s.sinceSlip = (float) slipSince;
        s.coherence = (float) f.coherence;
        s.graviton = f.graviton;
        s.slam = (float) f.slam;
        s.ground = World.ground(x, y, z);
        s.wake = wake;
        double yaw = Math.toRadians(f.yaw);
        s.rightX = (float) (-Math.cos(yaw) * Math.cos(bank));
        s.rightY = (float) -Math.sin(bank);
        s.rightZ = (float) (-Math.sin(yaw) * Math.cos(bank));

        // the camera: behind the flyer, or in its eyes
        float az = (float) (yaw + Math.toRadians(number(q, "turn", 0))), el = (float) Math.toRadians(number(q, "tilt", fp ? 0 : 8) + (fp && f.slam > 0 ? 70 : 0));
        float dist = (float) number(q, "dist", 4 + 1.2 * Math.min(1, f.speed / 3.2) + 1.6 * slip);
        float[] look = {(float) (-Math.sin(az) * Math.cos(el)), (float) -Math.sin(el), (float) (Math.cos(az) * Math.cos(el))};
        double ex = x, ey = y + 1.62, ez = z;
        if (!fp) {
            ex -= look[0] * dist;
            ey -= look[1] * dist;
            ez -= look[2] * dist;
            ey = Math.max(ey, World.ground(ex, ey + 3, ez) + 0.4);
        }
        float roll = (float) (-bank * 0.30);
        float[] side = {(float) -Math.cos(az), 0, (float) -Math.sin(az)};
        float[] upright = {side[1] * look[2] - side[2] * look[1], side[2] * look[0] - side[0] * look[2], side[0] * look[1] - side[1] * look[0]};
        float[] up = new float[3];
        for (int i = 0; i < 3; i++) up[i] = (float) (upright[i] * Math.cos(roll) + side[i] * Math.sin(roll));
        FieldFrame frame = new FieldFrame();
        frame.begin(ex, ey, ez, look[0], look[1], look[2], (float) (t + 40));
        FlightField.show(frame, s, t);
        moments.show(frame, t);
        frame.post.body((float) (x - ex), (float) (y + 0.9 - ey), (float) (z - ez), fp ? 0 : 1.7F);

        // the body, as FlightPose turns it
        var in = new FlightPoseRules.PoseInput(cruise, over ? 1 : 0, slip, (float) f.gather, (float) brakeSmooth, 0, 7, 0, cruise, 0, (float) vy, (float) Math.max(-1, Math.min(1, yawRate / 115)),
            0, (float) (flightTime + t), f.slam > 0, (float) slamTime, (float) landTimer);
        var whole = FlightPoseRules.computeWholeBody(in, f.ground && landTimer <= 0 ? 0 : 1);
        var rig = f.ground && landTimer <= 0 ? Mannequin.standing() : FlightPoseRules.computeRigPose(in, 0, 0);
        float mid = 1.8F * 0.55F, bodyYaw = (float) Math.toRadians(-f.yaw);
        Matrix4f root = new Matrix4f().translate((float) (x - ex), (float) (y - ey), (float) (z - ez)).translate(0, whole.yShiftBlocks() + mid, 0)
            .rotate(new Quaternionf().rotateY(bodyYaw).rotateX((float) Math.toRadians(whole.pitchDeg())).rotateZ((float) Math.toRadians(whole.rollDeg())).rotateY(-bodyYaw))
            .translate(0, -mid, 0).rotateY((float) Math.PI + bodyYaw);
        String suit = q.getOrDefault("suit", "quantum");
        Mannequin who = suit.equals("nano") ? nano : suit.equals("bronze") ? bronze : quantum;
        var posed = fp ? new Mannequin.Posed(new float[0], List.of()) : who.pose(root, rig, false);
        float fov = (float) (70 * (1 + Math.min(0.30 + 0.08 * slip, f.speed * 0.068)));
        return new Shot(frame, posed.mesh(), look, up, fov, name + " v=" + Math.round(f.speed * 20) + " m/s");
    }
}
