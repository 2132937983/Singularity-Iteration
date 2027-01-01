import com.miophas.singularity_iteration.common.armament.*;
import com.miophas.singularity_iteration.common.kinesis.*;
import org.joml.*;

/** PROJECT KINESIS: the scenes as numbers. What a picture hides: feet that slide, hands beside the grip, bones that jump, a pose that depends on the frame rate. */
public final class Gait {
    public static void main(String[] a) {
        System.out.printf("%-10s %9s %9s %9s %9s %9s %9s %9s%n", "scene", "hand px", "foot px", "slide/s", "turn/s", "jerk deg", "fps diff", "us/step");
        for (Act.Scene s : Act.ALL) {
            if (s.item() != null && !java.nio.file.Files.exists(Sheet.DIR.resolve(s.item() + ".arms"))) continue;
            Act x = new Act(s.id(), "suit_nano", Sheet::model), y = new Act(s.id(), "suit_nano", Sheet::model), z = new Act(s.id(), "suit_nano", Sheet::model);
            float hand = 0, foot = 0, slide = 0, turn = 0, jerk = 0, diff = 0;
            int n = Bone.ALL.length;
            Quaternionf[] was = new Quaternionf[n]; float[] speed = new float[n];
            Vector3f[] sole = {null, null};
            boolean[] ball = new boolean[2];
            float same = 0;
            String who = "", when = "", at = "";
            long t0 = System.nanoTime();
            for (int i = 0; i < s.seconds() * 60; i++) {
                x.step(1 / 60F);
                Body b = x.actor.body;
                if (x.actor.item != null && x.t > .1F && java.lang.Math.max(b.miss[0], b.miss[1]) > hand) at = String.format("hand %.2f ", x.t) + (b.miss[0] > b.miss[1] ? "L" : "R");
                if (x.actor.item != null && x.t > .1F) hand = java.lang.Math.max(hand, java.lang.Math.max(b.miss[0], b.miss[1]));
                foot = java.lang.Math.max(foot, java.lang.Math.max(b.miss[2], b.miss[3]));
                for (int k = 0; k < 2; k++) {
                    Bone f = k == 0 ? Bone.FOOT_L : Bone.FOOT_R;
                    Vector3f p = null;
                    boolean low = false;
                    for (float z0 : new float[]{2.5F, -1.3F}) { Vector3f v = b.bones[f.ordinal()].transformPosition(new Vector3f(k == 0 ? 2 : -2, 0, z0)).add(x.travelX, x.height, x.travelZ); if (p == null || v.y < p.y) { p = v; low = z0 > 0; } }
                    float u = (b.phase + k * .5F) % 1;
                    if (sole[k] != null && ball[k] == low && u > .12F && u < .3F && x.actor.in.ground && x.t > .8F && java.lang.Math.abs(x.actor.in.ahead) + java.lang.Math.abs(x.actor.in.left) > 50) slide = java.lang.Math.max(slide, (float) java.lang.Math.hypot(p.x - sole[k].x, p.z - sole[k].z) * 60);
                    ball[k] = low;
                    sole[k] = p;
                }
                for (Bone o : Bone.ALL) {
                    int k = o.ordinal();
                    Quaternionf q = new Quaternionf(b.pose.at(o));
                    if (was[k] != null) {
                        float v = (float) java.lang.Math.toDegrees(2 * java.lang.Math.acos(java.lang.Math.min(1, java.lang.Math.abs(was[k].dot(q)))));
                        if (v * 60 > turn) turn = v * 60;
                        if (i > 2 && java.lang.Math.abs(v - speed[k]) > jerk) { jerk = java.lang.Math.abs(v - speed[k]); who = o.name(); when = String.format("%.2f", x.t); }
                        speed[k] = v;
                    }
                    was[k] = q;
                }
            }
            float us = (System.nanoTime() - t0) / 1000F / (s.seconds() * 60);
            for (int i = 0; i < s.seconds() * 30 - 1; i++) {
                boolean g = y.actor.in.ground; y.step(1 / 30F); same = g == y.actor.in.ground ? same + 1 / 30F : 0; for (int k = 0; k < 4; k++) z.step(1 / 120F);
                if (same > .4F) for (Bone o : Bone.ALL) diff = java.lang.Math.max(diff, y.actor.body.bones[o.ordinal()].transformPosition(new Vector3f(o.pivot)).distance(z.actor.body.bones[o.ordinal()].transformPosition(new Vector3f(o.pivot))));
            }
            System.out.printf("%-10s %9.2f %9.2f %9.1f %9.0f %9.1f %9.2f %9.1f  %s %s  %s%n", s.id(), hand, foot, slide, turn, jerk, diff, us, who, when, at);
        }
    }
}
