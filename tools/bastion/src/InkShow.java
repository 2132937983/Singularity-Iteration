import com.google.gson.*;
import com.miophas.singularity_iteration.common.advent.Curve;
import com.miophas.singularity_iteration.common.bastion.build.*;
import com.miophas.singularity_iteration.common.bastion.view.*;
import java.util.*;
import org.joml.*;

/** What the lattice shows, in an offline picture: the same Ink and the same Nib as in the game. */
final class InkShow {
    static Ink read(JsonArray a) {
        String what = a.get(0).getAsString();
        float[] f = new float[a.size()];
        for (int i = 1; i < f.length; i++) if (a.get(i).getAsJsonPrimitive().isNumber()) f[i] = a.get(i).getAsFloat();
        if (what.equals("stand")) return Marks.stand(new Stand(Kit.of(a.get(1).getAsString()), (int) f[2], (int) f[3], (int) f[4], (int) f[5]), f[6] > 0, f[7]);
        // ["carry", x y z of the thing, its yaw, half w h d, x y z of the homes, their yaw, 0..1]
        Ink ink = new Ink(0, 0, 0);
        Matrix4f thing = new Matrix4f().translate(f[1], f[2], f[3]).rotateY((float) java.lang.Math.toRadians(f[4])), wall = new Matrix4f().translate(f[8], f[9], f[10]).rotateY((float) java.lang.Math.toRadians(f[11]));
        Vector3f hi = new Vector3f(f[5], f[6], f[7]), lo = new Vector3f(hi).negate();
        float k = f[12];
        ink.corners(thing, lo, hi, 1, Curve.span(k, 0, .12F), .24F, 2, Ink.WHITE);
        for (int c = 0; c < 8; c++) {
            float[] home = Grip.homes(wall, (c % 4 - 1.5F) * .6F, c / 4 * .4F, Grip.CORNER, 4), hold = Grip.corner(thing, lo, hi, c);
            Path way = Path.steps(.35F, Grip.middle(home), Grip.middle(hold), "yzx", Float.NaN);
            float t = Curve.clamp(k * 1.35F - c * .05F);
            if (c == 0) ink.way(way, t * .9F, Curve.glide(k, .0F, .2F), .7F * (1 - t), 1.2F, Ink.WHITE, 0);
            Grip.travel(ink, home, hold, way, t, wall.getNormalizedRotation(new Quaternionf()), thing.getNormalizedRotation(new Quaternionf()), 0, 1);
        }
        return ink;
    }

    static void draw(Ink ink, float[] eye, float[] at, float fov, int high, Hall hall, Hall.State q, List<Hall.Batch> solid, List<Hall.Batch> clear) {
        Vector3f look = new Vector3f(at[0] - eye[0], at[1] - eye[1], at[2] - eye[2]).normalize(), from = new Vector3f((float) ink.ox - eye[0], (float) ink.oy - eye[1], (float) ink.oz - eye[2]);
        Nib nib = new Nib(from, look, 2 * (float) java.lang.Math.tan(java.lang.Math.toRadians(fov) / 2) / 720, 720F / high);
        Hall.Batch cubes = new Hall.Batch(Hall.WHITE, 1);
        float[] face = new float[32], l = new float[3];
        int[] n = {0};
        nib.units(ink, new Nib.Cubes() {
            private Gleam.Probe probe;
            @Override public void at(float x, float y, float z) { probe = hall.spot(q, (int) java.lang.Math.floor(x + eye[0]), (int) java.lang.Math.floor(y + eye[1]), (int) java.lang.Math.floor(z + eye[2])); }
            @Override public void corner(float x, float y, float z, float nx, float ny, float nz, int colour, boolean lit) {
                if (!lit) hall.seen(probe, 0, nx, ny, nz, l); else l[0] = l[1] = l[2] = 1;
                put(face, n[0]++ % 4, x + eye[0], y + eye[1], z + eye[2], colour, l[0], l[1], l[2]);
                if (n[0] % 4 == 0) both(cubes, face);
            }
        });
        solid.add(cubes);
        Map<Integer, Hall.Batch> by = new LinkedHashMap<>();
        nib.strokes(ink, (x, y, z, colour, alpha) -> {
            put(face, n[0]++ % 4, x + eye[0], y + eye[1], z + eye[2], colour, 1, 1, 1);
            if (n[0] % 4 == 0) both(by.computeIfAbsent((colour == 0 ? 0 : 1) << 8 | alpha, k -> new Hall.Batch(Hall.WHITE, java.lang.Math.min(.989F, alpha / 255F))), face);
        });
        clear.addAll(by.values());
    }

    private static void put(float[] f, int k, float x, float y, float z, int colour, float r, float g, float b) {
        k *= 8;
        f[k] = x; f[k + 1] = y; f[k + 2] = z;
        f[k + 5] = (colour >> 16 & 255) / 255F * r; f[k + 6] = (colour >> 8 & 255) / 255F * g; f[k + 7] = (colour & 255) / 255F * b;
    }

    private static void both(Hall.Batch b, float[] f) {
        b.put(f.clone());
        float[] back = new float[32];
        for (int i = 0; i < 4; i++) System.arraycopy(f, i * 8, back, (3 - i) * 8, 8);
        b.put(back);
    }
}
