// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import org.joml.Matrix3f;
import org.joml.Vector3f;

/**
 * 0.1.11.428: the Wingman's strikes, each defined once. A {@link Move} is the whole of a strike: its poses, its beats (gather,
 * snap, hold, follow through), the tick the blow lands, how long the picture stands still, its weight, which way it throws the
 * target, and when the edge cuts. The server takes the tick of the damage and the hit-stop from it, the client the pose, the
 * light of the edge and the camera, so they cannot drift apart (the time of a strike was written in four places before).
 *
 * <p>Everything is a pure function of the strike's own clock, in ticks since it began. During a hit-stop that clock creeps
 * ({@link WingmanAnimation#CREEP}), it does not stop: the pose is a held breath. The place of the blade at any earlier moment
 * can be asked too, which gives the light its path.
 *
 * <p>Angles are in degrees in the vanilla sense, the target straight ahead. {@link #flatten} lays a pose on the six vanilla
 * parts ({@link WingmanRig}).
 */
public final class WingmanMoves {
    private WingmanMoves() {}

    /** The numbers of a pose: tilt of the whole body, then three turns a part, then forward and up (blocks), wrist, roll. */
    public static final int TILT = 0, BODY = 1, HEAD = 4, RIGHT_ARM = 7, LEFT_ARM = 10, RIGHT_LEG = 13, LEFT_LEG = 16, FORWARD = 19, UP = 20, WRIST = 21,
        ROLL = 22, SIZE = 23;

    /** The waist, about which the whole body tilts and rolls: model pixels, y down, 24 at the feet. */
    private static final float WAIST = 9.6F;
    /** The hand in the space of its arm (model pixels), and the turn of a held blade there: it points ahead and a little down. */
    public static final float HAND_X = 1, HAND_Y = 9.2F;

    /** The head keeps looking at the target whatever the body does. */
    static float[] pose(float tilt, float[] body, float[] rightArm, float[] leftArm, float[] rightLeg, float[] leftLeg, float forward, float up,
                                float wrist, float roll) {
        return new float[]{tilt, body[0], body[1], body[2], 6 - (tilt * 0.75F + body[0] * 0.9F), -body[1] * 0.9F, -body[2],
            rightArm[0], rightArm[1], rightArm[2], leftArm[0], leftArm[1], leftArm[2], rightLeg[0], rightLeg[1], rightLeg[2],
            leftLeg[0], leftLeg[1], leftLeg[2], forward, up, wrist, roll};
    }

    private static float[] v(float x, float y, float z) { return new float[]{x, y, z}; }

    /** The guard every strike starts from and comes back to. */
    static final float[] GUARD = pose(4, v(8, -14, 0), v(-66, -26, 8), v(-40, 26, -14), v(-38, 0, 7), v(24, 0, -8), 0, 0, 8, 0);

    /** One strike. */
    public abstract static class Move {
        /** The tick the blow lands, the tick it is over, ticks of hit-stop, weight (1 a cut, 2 a finisher, 3 heavy, 4 a slam). */
        public final float hit, end;
        public final int stop, weight;
        /** Which way the target is thrown: aside, the way the cut goes, and away from the Wingman. */
        public final float pushSide, pushAway;

        Move(float hit, float end, int stop, int weight, float pushSide, float pushAway) {
            this.hit = hit;
            this.end = end;
            this.stop = stop;
            this.weight = weight;
            this.pushSide = pushSide;
            this.pushAway = pushAway;
        }

        /** The pose at {@code x} ticks. */
        public abstract float[] pose(float x);

        /** The edge cuts from {@code cutFrom} to {@code cutTo} (it leaves light behind); none when they are equal. */
        public float cutFrom() { return 0; }

        public float cutTo() { return 0; }

        /** The length of the striking arm and of the blade (1 as they are), the height of the body (thinner when higher). */
        public float arm(float x) { return 1; }

        public float blade(float x) { return 1; }

        public float height(float x) { return 1; }

        /** 0..1: the edge gathers light before the cut. */
        public float charge(float x) { return 0; }

        /** 0.1.11.429: 0..1: light is drawn into the weapon; all of it is in a moment before the blow, then nothing moves. */
        public float gather(float x) { return 0; }

        /** Ticks the change into this strike is blended over. */
        public float blend() { return 2.2F; }
    }

    /**
     * A cut: gathered at {@code wind}, creeping back further until {@code snap}, across to the target by {@code hit} (it lands
     * inside the cut, at {@code contact} of the way), through at {@code cut}, held until {@code hold}, back in guard at {@code end}.
     */
    private static class Cut extends Move {
        private final float[] gathered, drawn, landed, through, far;
        private final float wind, snap, cut, hold;

        Cut(float[] gathered, float[] through, float contact, float wind, float snap, float hit, float cut, float hold, float end, int stop, int weight,
            float pushSide, float pushAway) {
            super(hit, end, stop, weight, pushSide, pushAway);
            this.gathered = gathered;
            this.through = through;
            this.drawn = mix(GUARD, gathered, 1.1F);
            this.landed = mix(drawn, through, contact);
            this.far = mix(landed, through, 1.1F);
            this.wind = wind;
            this.snap = snap;
            this.cut = cut;
            this.hold = hold;
        }

        @Override public float[] pose(float x) {
            if (x < wind) return mix(GUARD, gathered, out(x / wind));
            if (x < snap) return mix(gathered, drawn, (x - wind) / (snap - wind));
            if (x < hit) { float u = (x - snap) / (hit - snap); return mix(drawn, landed, u * u); }
            if (x < cut) return mix(landed, through, out((x - hit) / (cut - hit)));
            if (x < hold) return mix(through, far, (x - cut) / (hold - cut));
            return mix(far, GUARD, back((x - hold) / (end - hold)));
        }

        @Override public float cutFrom() { return snap + (hit - snap) * 0.25F; }

        @Override public float cutTo() { return cut + 0.15F; }

        @Override public float arm(float x) {
            if (x < snap) return 1 - 0.07F * clamp(x / wind);
            float u = clamp((x - snap) / (hit - snap));
            return x < hit ? 1 + 0.42F * u * u : x < cut ? 1.42F - 0.36F * (x - hit) / (cut - hit) : 1 + 0.06F * (float) Math.exp(cut - x);
        }

        @Override public float blade(float x) {
            return x < snap ? 1 : x < hit ? 1 + 0.34F * (x - snap) / (hit - snap) : 1 + 0.34F * (float) Math.exp((hit - x) * 1.4F);
        }

        @Override public float charge(float x) { return x < snap ? ease(x / snap) : 0; }

        @Override public float gather(float x) { return weight > 2 && x < snap ? clamp((x - 1.2F) / (snap - 2.2F)) : 0; }
    }

    /** From the left across. */
    public static final Move MELEE_1 = new Cut(
        pose(-12, v(-8, 46, 7), v(-146, 46, 4), v(-64, 6, -22), v(24, 0, 8), v(-52, 0, -6), -0.16F, 0.04F, 12, 6),
        pose(20, v(20, -50, -9), v(-48, -58, 6), v(34, 0, -38), v(-56, 0, 8), v(48, 0, -10), 0.4F, -0.06F, 74, -8),
        0.6F, 1.5F, 3.9F, 5, 5.7F, 8, 13, 3, 1, 0.9F, 0.5F);
    /** Back from the right. */
    public static final Move MELEE_2 = new Cut(
        pose(0, v(10, -62, -4), v(-128, -52, -6), v(-20, 20, -20), v(-44, 0, 6), v(34, 0, -8), -0.08F, 0.02F, 14, -6),
        pose(12, v(8, 52, 6), v(-84, 64, 0), v(-66, 34, -6), v(42, 0, 10), v(-50, 0, -6), 0.42F, -0.02F, 80, 8),
        0.55F, 1.5F, 3.9F, 5, 5.7F, 8, 13, 3, 1, 0.9F, 0.5F);
    /** The combo's end, down from overhead. */
    public static final Move MELEE_3 = new Cut(
        pose(-20, v(-16, 12, 0), v(-168, 6, 4), v(-160, -12, -4), v(-66, 0, 6), v(18, 0, -6), -0.22F, 0.34F, 22, 0),
        pose(14, v(30, -8, 0), v(-46, -10, 0), v(-34, 18, 0), v(-62, 0, 8), v(38, 0, -8), 0.46F, -0.24F, 62, 0),
        0.7F, 2.2F, 5.6F, 7, 7.8F, 11.5F, 18, 4, 2, 0, 1);
    /** The overhead blow of an axe or a mace. */
    public static final Move HEAVY = new Cut(
        pose(-24, v(-18, 16, 0), v(-162, 4, 5), v(-156, -8, -5), v(-78, 0, 6), v(26, 0, -8), -0.3F, 0.5F, 26, 0),
        pose(14, v(34, -8, 0), v(-48, -8, 0), v(-38, 14, 0), v(-66, 0, 8), v(40, 0, -10), 0.5F, -0.27F, 54, 0),
        0.72F, 4, 9.3F, 11, 11.9F, 17, 26, 5, 3, 0, 1.3F);

    // 0.1.11.431

    /** From low behind up past the head: it sends the target up. */
    public static final Move UPPER = new Cut(
        pose(18, v(24, 34, 6), v(40, 30, 10), v(-30, 20, -24), v(-62, 0, 8), v(30, 0, -8), -0.1F, -0.26F, 80, 0),
        pose(-18, v(-20, -26, -4), v(-172, -12, 0), v(24, 0, -34), v(10, 0, 6), v(38, 0, -8), 0.3F, 0.5F, 50, 0),
        0.62F, 2, 5.4F, 7, 8.2F, 13, 20, 4, 2, 0, 1);
    /** The thrust: drawn back at the hip, then the whole body behind the point. */
    public static final Move DASH = new Cut(
        pose(24, v(10, 44, 4), v(30, 20, 6), v(-50, 20, -20), v(-60, 0, 6), v(30, 0, -6), -0.2F, 0, -24, 0),
        pose(52, v(6, -34, 0), v(-94, -6, 0), v(44, 0, -30), v(30, 0, 4), v(56, 0, -6), 0.4F, 0, 92, 0),
        0.8F, 2, 4.4F, 5.6F, 6.4F, 11, 17, 2, 1, 0, 1);
    /** The kick: the knee up, then the leg straight out, the body thrown back. The blade cuts nothing. */
    public static final Move KICK = new Cut(
        pose(-4, v(6, 20, 0), v(-40, -20, 24), v(-40, 30, -24), v(-96, 0, 4), v(20, 0, -6), -0.15F, 0.1F, 10, 0),
        pose(-38, v(-6, -24, 0), v(36, 0, 30), v(24, 0, -34), v(-104, 0, 0), v(44, 0, -6), 0.45F, 0.1F, 20, 0),
        0.75F, 1.5F, 4, 5, 5.8F, 10, 15, 3, 2, 0, 1) {
        @Override public float cutFrom() { return 0; }

        @Override public float cutTo() { return 0; }

        @Override public float arm(float x) { return 1; }

        @Override public float blade(float x) { return 1; }

        @Override public float charge(float x) { return 0; }
    };

    private static final float[] CROUCH = pose(22, v(26, 0, 0), v(34, 0, 18), v(30, 0, -20), v(-70, 0, 8), v(-52, 0, -8), 0, -0.26F, 20, 0),
        RISING = pose(-6, v(-12, 0, 0), v(52, 0, 12), v(48, 0, -14), v(8, 0, 3), v(26, 0, -4), 0, 0, 60, 0),
        HANGING = pose(-18, v(-14, 10, 0), v(-166, 6, 4), v(-158, -10, -4), v(-98, 0, 8), v(-40, 0, -8), -0.1F, 0.1F, 24, 0),
        FALLING = pose(24, v(4, 0, 0), v(-172, 2, 2), v(-166, -6, -2), v(22, 0, 4), v(48, 0, -5), 0, 0, 40, 0),
        LANDED = pose(10, v(36, -8, 0), v(-64, -8, 0), v(10, 18, -30), v(-72, 0, 10), v(48, 0, -8), 0.12F, -0.34F, 50, 0),
        SETTLED = mix(FALLING, LANDED, 1.03F);

    /** The climb before a dive slam: a crouch, straight up, then it hangs with the weapon overhead until it falls. */
    public static final Move SLAM_RISE = new Move(0, 30, 0, 4, 0, 0) {
        @Override public float[] pose(float x) {
            if (x < 1.6F) return mix(GUARD, CROUCH, out(x / 1.4F));
            if (x < 2.4F) return mix(CROUCH, RISING, (x - 1.6F) / 0.8F);
            if (x < 5) return RISING;
            if (x < 8) return mix(RISING, HANGING, ease((x - 5) / 3));
            return mix(HANGING, mix(GUARD, HANGING, 1.08F), clamp((x - 8) / 12));
        }

        @Override public float height(float x) { return x < 1.6F || x > 7 ? 1 : 1 + 0.16F * (1 - ease((x - 2.4F) / 4)); }

        @Override public float charge(float x) { return ease((x - 5) / 6); }

        @Override public float gather(float x) { return clamp((x - 2.5F) / 8); }
    };

    /** The fall: blade first, the body drawn out. */
    public static final Move SLAM_FALL = new Move(0, 40, 0, 4, 0, 0) {
        @Override public float[] pose(float x) { return FALLING; }

        @Override public float cutTo() { return end; }

        @Override public float blade(float x) { return 1 + 0.25F * clamp(x); }

        @Override public float height(float x) { return 1 + 0.24F * clamp(x / 1.5F); }

        @Override public float blend() { return 1.2F; }
    };

    /** The landing. It lands as it begins; the moment before, the blade comes down from overhead (asked for the light's path only). */
    public static final Move SLAM_IMPACT = new Move(0, 16, 6, 4, 0, 1.2F) {
        @Override public float[] pose(float x) {
            if (x < 0) { float u = clamp(x + 1); return mix(FALLING, LANDED, u * u); }
            return x < 7 ? mix(LANDED, SETTLED, x / 7) : mix(SETTLED, GUARD, back((x - 7) / 9));
        }

        @Override public float cutFrom() { return -1; }

        @Override public float blade(float x) { return 1 + 0.25F * (float) Math.exp(-Math.max(0, x) * 1.4F); }

        @Override public float height(float x) { return 1 - 0.14F * (float) (Math.exp(-Math.max(0, x) * 0.8F) * Math.cos(Math.max(0, x) * 1.3F)); }

        @Override public float blend() { return 0.35F; }
    };

    // 0.1.11.434: what it does with its body besides striking (these were keyframe clips of GeckoLib)

    /** Poses at set ticks: it snaps into the first two, goes over the rest smoothly, and ends in the guard. No edge, no light. */
    private static final class Gesture extends Move {
        private final float[] at;
        private final float[][] poses;

        Gesture(float hit, int stop, float[] at, float[]... poses) {
            super(hit, at[at.length - 1], stop, 1, 0, 1);
            this.at = at;
            this.poses = poses;
        }

        @Override public float[] pose(float x) {
            float from = 0;
            float[] old = GUARD;
            for (int i = 0; i < at.length; i++) {
                float[] next = i < poses.length ? poses[i] : GUARD;
                if (x < at[i]) return mix(old, next, i < 2 ? out((x - from) / (at[i] - from)) : i == at.length - 1 ? back((x - from) / (at[i] - from)) : ease((x - from) / (at[i] - from)));
                from = at[i];
                old = next;
            }
            return GUARD;
        }

        @Override public float blend() { return 1.6F; }
    }

    private static float[] head(float down, float[] pose) {
        pose[HEAD] = down;
        return pose;
    }

    /** The open hand out, all of the body behind it. */
    public static final Move SHOVE = new Gesture(3, 2, new float[]{1.3F, 3, 5, 8},
        pose(-10, v(-6, -44, 0), v(-30, -10, 24), v(-44, -20, -20), v(-50, 0, 6), v(24, 0, -8), -0.15F, 0, 10, 0),
        pose(30, v(10, 40, 0), v(34, 0, 26), v(-104, 14, 0), v(36, 0, 6), v(-46, 0, -8), 0.4F, -0.06F, 40, 0),
        pose(32, v(12, 44, 0), v(38, 0, 28), v(-100, 14, 0), v(38, 0, 6), v(-48, 0, -8), 0.42F, -0.06F, 44, 0));
    /** The weapon snaps up into the way of a shot. */
    public static final Move INTERCEPT = new Gesture(2, 0, new float[]{0.6F, 2, 3.8F, 6},
        pose(6, v(10, 20, 0), v(-20, 20, 10), v(-30, 10, -24), v(-44, 0, 7), v(26, 0, -8), 0, 0, 30, 0),
        pose(-12, v(-8, -40, 0), v(-128, -24, 10), v(20, 0, -44), v(-20, 0, 7), v(34, 0, -8), 0.1F, 0.05F, 0, 0),
        pose(-10, v(-6, -38, 0), v(-124, -24, 10), v(22, 0, -42), v(-20, 0, 7), v(32, 0, -8), 0.1F, 0.05F, 2, 0));
    /** After the last one: the blade across the chest, swept clean to the side in one flick, held low. */
    public static final Move FLOURISH = new Gesture(0, 0, new float[]{4, 6.5F, 16, 24},
        pose(-4, v(4, 38, 0), v(-88, 44, 0), v(-20, 0, -16), v(-16, 0, 6), v(12, 0, -6), 0, 0, 14, 0),
        pose(6, v(4, -34, 0), v(16, -14, 52), v(14, 0, -18), v(-30, 0, 9), v(24, 0, -9), 0, -0.05F, 58, 0),
        pose(4, v(2, -30, 0), v(14, -12, 46), v(12, 0, -16), v(-28, 0, 9), v(22, 0, -9), 0, -0.05F, 60, 0));
    /** The power goes: it sags, everything hanging, then comes to with a start. */
    public static final Move LOW_POWER = new Gesture(0, 0, new float[]{5, 12, 25, 29, 40},
        head(34, pose(12, v(26, 6, 0), v(-20, 0, 8), v(-14, 0, -8), v(-10, 0, 3), v(16, 0, -3), 0, -0.14F, 40, 0)),
        head(46, pose(18, v(36, 8, 0), v(-32, 0, 6), v(-28, 0, -6), v(-14, 0, 3), v(22, 0, -3), 0, -0.26F, 52, 0)),
        head(50, pose(19, v(38, 8, 0), v(-34, 0, 5), v(-30, 0, -5), v(-15, 0, 3), v(23, 0, -3), 0, -0.3F, 54, 0)),
        pose(-12, v(-14, -8, 0), v(-24, 0, 34), v(-20, 0, -38), v(-20, 0, 7), v(12, 0, -7), 0, 0.08F, 10, 0));
    /** A heavy blow took it: thrown back, arms wide, until it has itself in hand again. */
    public static final Move REELED = new Gesture(0, 0, new float[]{1.6F, 6, 18},
        pose(-36, v(-18, 26, 0), v(-26, 0, 66), v(-46, 0, -62), v(-56, 0, 10), v(-22, 0, -10), -0.3F, 0.05F, 20, 0),
        pose(-30, v(-12, 22, 0), v(-14, 0, 52), v(-34, 0, -50), v(-46, 0, 9), v(-10, 0, -9), -0.36F, 0, 26, 0));

    // ---- the shape of a movement

    static float clamp(float u) { return Math.max(0, Math.min(1, u)); }

    /** Fast, then settling. */
    static float out(float u) { u = 1 - clamp(u); return 1 - u * u * u; }

    static float ease(float u) { u = clamp(u); return u * u * (3 - 2 * u); }

    /** Settling a little past the end and back. */
    static float back(float u) { u = clamp(u) - 1; return 1 + 2.2F * u * u * u + 1.2F * u * u; }

    static float[] mix(float[] a, float[] b, float u) {
        float[] out = new float[SIZE];
        for (int i = 0; i < SIZE; i++) out[i] = a[i] + (b[i] - a[i]) * u;
        return out;
    }

    /** What is left (1..0) of the old pose {@code t} ticks into a change of {@code length} ticks: no jump in place, speed or force. */
    public static float left(float t, float length) {
        if (t >= length) return 0;
        float u = clamp(t / length);
        return 1 - u * u * u * (10 - 15 * u + 6 * u * u);
    }

    // ---- the pose on the model

    /** The seven bones of {@code p}, in the order of {@link WingmanRig}; {@code left}: the weapon is in the left hand. */
    public static WingmanRig.Part[] flatten(float[] p, boolean left) {
        float m = left ? -1 : 1;
        int right = left ? LEFT_ARM : RIGHT_ARM, other = left ? RIGHT_ARM : LEFT_ARM, rightLeg = left ? LEFT_LEG : RIGHT_LEG, otherLeg = left ? RIGHT_LEG : LEFT_LEG;
        float[][] rot = {{rad(p[TILT]), 0, rad(-p[ROLL] * m)}, turn(p, BODY, m), turn(p, HEAD, m), turn(p, right, m), turn(p, other, m),
            turn(p, rightLeg, m), turn(p, otherLeg, m)};
        float[][] pos = new float[WingmanRig.BONES][3];
        // the rig turns the whole body about its feet and the body about the neck; a strike turns them about the waist and the hips
        Vector3f root = about(rot[WingmanRig.ROOT], WAIST - 24), hips = about(rot[WingmanRig.BODY], 12);
        pos[WingmanRig.ROOT] = new float[]{root.x, root.y - p[UP] * 16, root.z - p[FORWARD] * 16};
        pos[WingmanRig.BODY] = new float[]{hips.x, hips.y, hips.z};
        return WingmanRig.flatten(rot, pos);
    }

    private static float[] turn(float[] p, int at, float m) { return new float[]{rad(p[at]), rad(p[at + 1] * m), rad(p[at + 2] * m)}; }

    private static float rad(float degrees) { return (float) Math.toRadians(degrees); }

    /** How far a bone moves so that its turn is about the point {@code y} below its pivot. */
    private static Vector3f about(float[] rot, float y) {
        Vector3f p = new Matrix3f().rotationZYX(rot[2], rot[1], rot[0]).transform(new Vector3f(0, y, 0));
        return new Vector3f(0, y, 0).sub(p);
    }

    /**
     * Where a point of the held weapon is, in model pixels: {@code tip} from the hand in the space of the arm (as held at
     * rest), with the wrist, the arm and the blade as {@code move} has them at {@code x}.
     */
    public static Vector3f weapon(Move move, float x, boolean left, Vector3f tip) {
        float[] p = move.pose(x);
        WingmanRig.Part arm = flatten(p, left)[left ? WingmanRig.LEFT_ARM : WingmanRig.RIGHT_ARM];
        Vector3f at = new Vector3f(tip);
        at.z *= move.blade(x);
        at.rotateX(rad(p[WRIST])).add(left ? HAND_X : -HAND_X, HAND_Y * move.arm(x), 0);
        return new Matrix3f().rotationZYX(arm.zRot(), arm.yRot(), arm.xRot()).transform(at).add(arm.x(), arm.y(), arm.z());
    }
}
