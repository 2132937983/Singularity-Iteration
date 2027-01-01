// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armament;

import com.miophas.singularity_iteration.common.kinesis.Body;
import com.miophas.singularity_iteration.common.kinesis.Bone;
import com.miophas.singularity_iteration.common.kinesis.Intent;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 0.1.12 prototype (ASCENSION II): a suit that is put on in three orders. A whole assembly flies to the body; there it opens; the body goes to meet it;
 * it seats, its plates fall shut, its locks go home and then its light comes on. Every step is a function of time alone, and the last state is the suit as it was built.
 */
public final class Donning {
    /** GROW: a frame arrives, and the plates build themselves from it block by block. PHASE: three places at once that become one. POINT: everything comes out of a point. */
    public enum Way { GROW, PHASE, POINT }

    /** One assembly: the component that carries it, when it starts, how long it takes, how it goes in (away from the body), and where it waits. */
    public static final class Piece {
        public final ArmsModel.Part part;
        public final Bone bone;
        public final int group;
        public float start, length;
        public final Vector3f out = new Vector3f(), from = new Vector3f(), bow = new Vector3f();
        public final Quaternionf tumble = new Quaternionf();
        boolean seated;

        Piece(ArmsModel.Part part, int group) { this.part = part; this.bone = Bone.of(part.bone); this.group = group; }

        /** 0 before it starts, 1 when it is locked. */
        public float at(float t) { return Math.max(0, Math.min(1, (t - start) / length)); }
    }

    /** The moments of an assembly, as parts of its time. */
    public static final float OPEN = .40F, MEET = .56F, SEAT = .76F, SHUT = .93F;
    private static final int HEAD = 0, CHEST = 1, BACK = 2, ARM_L = 3, ARM_R = 4, LEG_L = 5, LEG_R = 6, HIPS = 7;
    private static final float[][] ORDER = {
        // head chest back armL armR legL legR hips: seconds at the pace of 1
        {2.55F, .25F, 0, 1.15F, 1.4F, .55F, .8F, .7F}, {2.45F, .35F, 0, .95F, .95F, 1.35F, 1.35F, .7F}, {2.1F, 0, 2.3F, .8F, .8F, 1.2F, 1.2F, 1.5F}};

    public final ArmsModel suit;
    public final Way way;
    public final float pace;
    public final Piece[] of;
    public final List<Piece> pieces = new ArrayList<>();
    public float total;

    public Donning(ArmsModel suit, Way way, long seed, float pace) {
        this.suit = suit;
        this.way = way;
        this.pace = pace;
        of = new Piece[suit.parts.size()];
        Random r = new Random(seed);
        int[] n = new int[8];
        for (ArmsModel.Part p : suit.parts) {
            if (p.parent >= 0) { of[p.index] = of[p.parent]; continue; }
            if (p.level == 0) continue;
            Piece c = new Piece(p, group(p));
            float main = ORDER[way.ordinal()][c.group], lag = way == Way.POINT ? .10F : .15F;
            c.start = (main + lag * n[c.group]++ + r.nextFloat() * .05F) * pace;
            c.length = (way == Way.POINT ? 1.75F : 1.55F) * pace;
            float side = Math.signum(p.middle.x) * (Math.abs(p.middle.x) > .5F ? 1 : 0);
            switch (c.group) {                                                  // which way it comes off the body
                case HEAD -> c.out.set(side * .6F, 1, side == 0 ? -.25F : 0);
                case CHEST -> c.out.set(side * .5F, 0, 1);
                case BACK -> c.out.set(side * .25F, .15F, -1);
                case ARM_L, ARM_R -> c.out.set(side, p.middle.y > 20 ? .55F : -.15F, p.middle.y > 20 ? 0 : .8F);
                case HIPS -> c.out.set(side, 0, side == 0 ? 1 : .2F);
                default -> c.out.set(side * .7F, -.05F, p.middle.z < -1 ? -1 : 1);
            }
            c.out.normalize();
            double a = Math.atan2(c.out.x + side * .4F + (r.nextFloat() - .5F) * .8F, c.out.z + (r.nextFloat() - .5F) * .5F);
            float far = 118 + r.nextFloat() * 50;
            c.from.set((float) Math.sin(a) * far, 62 + r.nextFloat() * 54 + (c.group == HEAD ? 30 : 0), (float) Math.cos(a) * far);
            c.bow.set((float) Math.cos(a), .25F, -(float) Math.sin(a)).mul((r.nextBoolean() ? 1 : -1) * (26 + r.nextFloat() * 30));
            c.tumble.rotationYXZ((r.nextFloat() - .5F) * 3.4F, (r.nextFloat() - .5F) * 2.2F, (r.nextFloat() - .5F) * 2.4F);
            pieces.add(c);
            of[p.index] = c;
            total = Math.max(total, c.start + c.length);
        }
    }

    private static int group(ArmsModel.Part p) {
        Bone b = Bone.of(p.bone);
        return switch (b) {
            case HEAD -> HEAD;
            case CHEST -> p.middle.z < -1 ? BACK : CHEST;
            case SHOULDER_L, UPPERARM_L, FOREARM_L, HAND_L -> ARM_L;
            case SHOULDER_R, UPPERARM_R, FOREARM_R, HAND_R -> ARM_R;
            case THIGH_L, SHIN_L, FOOT_L -> LEG_L;
            case THIGH_R, SHIN_R, FOOT_R -> LEG_R;
            default -> HIPS;
        };
    }

    private static float soft(float a, float b, float x) { float t = Math.max(0, Math.min(1, (x - a) / (b - a))); return t * t * t * (t * (t * 6 - 15) + 10); }

    /** What the body does about it: it offers an arm, lifts a foot, opens its chest. Hands that work and legs that walk do not. */
    public void ask(float t, float busy, Intent in) {
        float[] m = new float[8];
        for (Piece p : pieces) {
            float u = p.at(t);
            m[p.group] = Math.max(m[p.group], u >= 1 ? 0 : soft(.28F, MEET, u) * (1 - soft(SEAT + .04F, 1, u)));
        }
        in.meetHead = m[HEAD];
        in.meetChest = Math.max(m[CHEST], m[BACK]) * (1 - busy);
        in.meetArmL = m[ARM_L] * (1 - busy);
        in.meetArmR = m[ARM_R] * (1 - busy);
        in.meetLegL = m[LEG_L];
        in.meetLegR = m[LEG_R];
    }

    /** What seats between two moments is felt. */
    public void land(float was, float t, Body body) {
        for (Piece p : pieces) {
            float s = p.start + p.length * SEAT;
            if (was < s && t >= s) body.knock(p.bone, Math.min(1, .25F + p.part.half.x * p.part.half.y * p.part.half.z * .012F), p.part.middle.z >= 0 ? 1 : -1);
        }
    }

    /** 1: open, 0: shut and as it was built. */
    public float open(Piece p, float t) {
        float u = p.at(t);
        return u < SEAT ? soft(OPEN - .06F, MEET, u) : 1 - Ease.of(2, (u - SEAT) / (SHUT - SEAT), true);
    }

    /** How much of its light is on. */
    public float light(Piece p, float t) {
        float u = p.at(t), on = soft(SHUT, 1, u);
        return way == Way.POINT ? Math.max(on, .8F * (1 - soft(.5F, .8F, u))) : on + (u > SEAT && u < SHUT ? .25F : 0);
    }

    /** How many of its blocks are there, 0..1. */
    public float grown(Piece p, ArmsModel.Part q, float t) {
        if (way != Way.GROW) return 1;
        float u = p.at(t), lag = q == p.part ? 0 : .06F + .05F * (q.index % 3);
        return q == p.part ? .34F + .66F * soft(SEAT - .05F, .95F, u) : soft(SEAT - .02F + lag, 1, u);
    }

    /** From the component as it was built to where it is. bone: where its bone is now; root: where the body stands. ghost: 0 itself, 1 and 2 the other places it is in. */
    public Matrix4f place(Piece p, float t, Matrix4f bone, Vector3f root, int ghost, Matrix4f out) {
        float u = p.at(t);
        if (u >= 1 || ghost == 0 && u >= SEAT && way != Way.POINT) return out.set(bone);
        Vector3f mid = p.part.middle, n = bone.transformDirection(new Vector3f(p.out)), dock = bone.transformPosition(new Vector3f(mid));
        float stand = way == Way.POINT ? 15 : 10;
        Vector3f wait = new Vector3f(n).mul(stand).add(dock), at = new Vector3f();
        Quaternionf home = bone.getUnnormalizedRotation(new Quaternionf()), turn = new Quaternionf();
        float size = 1;
        if (way == Way.POINT) {                                                  // out of the point, round the body, and home
            Vector3f core = new Vector3f(0, 21, 13).add(root);
            float e = soft(0, .34F, u), o = soft(.30F, MEET, u), a = (float) Math.atan2(wait.x - root.x, wait.z - root.z), ring = a + (1 - o) * 2.6F * (p.part.index % 2 == 0 ? 1 : -1);
            Vector3f orbit = new Vector3f((float) Math.sin(ring) * 32, wait.y, (float) Math.cos(ring) * 32).add(root.x, 0, root.z);
            at.set(core).lerp(orbit, e).lerp(wait, o);
            size = .04F + .96F * soft(.02F, .36F, u);
            turn.rotationY((1 - o) * 2.6F * (p.part.index % 2 == 0 ? 1 : -1)).mul(home).slerp(home, o);
        } else {
            float e = u / MEET, k = 1 - (1 - Math.min(1, e)) * (1 - Math.min(1, e)) * (1 - Math.min(1, e));
            Vector3f far = new Vector3f(p.from).add(root), c1 = new Vector3f(far).lerp(wait, .45F).add(p.bow), c2 = new Vector3f(n).mul(stand + 30).add(dock);
            if (ghost > 0) {
                float s = (1 - soft(.1F, MEET + .1F, u)) * (ghost == 1 ? 1 : -1);
                c1.add(p.bow.x * s * 1.3F, s * 24, p.bow.z * s * 1.3F);
                far.add(s * 40, s * 14, 0);
                c2.add(s * 9, s * 7, 0);
            }
            bezier(far, c1, c2, wait, k, at);
            turn.set(home).slerp(new Quaternionf(p.tumble).mul(home), 1 - soft(.05F, OPEN + .1F, u));
        }
        float in = Ease.of(5, (u - MEET) / (SEAT - MEET), true);
        at.lerp(dock, in);
        return out.translation(at).rotate(turn).scale(size).translate(-mid.x, -mid.y, -mid.z);
    }

    private static void bezier(Vector3f a, Vector3f b, Vector3f c, Vector3f d, float t, Vector3f out) {
        float s = 1 - t;
        out.set(a).mul(s * s * s).add(new Vector3f(b).mul(3 * s * s * t)).add(new Vector3f(c).mul(3 * s * t * t)).add(new Vector3f(d).mul(t * t * t));
    }

    /**
     * One suit for another: where a piece of the old one is in its own time when this one is at {@code t}. Nothing of it stirs until the piece that
     * takes its place is almost there; then it gives way, and it is off the body before the new one seats. So no part of the wearer is ever bare.
     */
    public float giving(Piece old, float t) {
        Piece next = null;
        float best = Float.MAX_VALUE;
        for (Piece p : pieces) {
            float d = p.part.middle.distanceSquared(old.part.middle) + (p.group == old.group ? 0 : 10_000);
            if (d < best) { best = d; next = p; }
        }
        float since = next == null ? t : t - (next.start + next.length * (OPEN - .02F));
        if (since <= 0) return Float.MAX_VALUE;                                  // it is worn, to the last digit
        return old.start + old.length * Math.max(0, 1 - since * 1.15F / Math.max(.2F, next == null ? old.length : next.length));
    }

    /** Whether nothing of {@code old} is left round the body when this one is at {@code t}. */
    public boolean relieved(Donning old, float t) {
        for (Piece p : old.pieces) if (p.at(giving(p, t)) > 0) return false;
        return true;
    }

    /** Has it a hinge of its own? */
    public static boolean shuts(ArmsModel.Part p) {
        for (ArmsModel.Drive d : p.drives) if (d.channel() == Gear.SHUT.ordinal()) return true;
        return false;
    }

    /** What has no hinge of its own opens like this: away from the middle of its assembly, and turned a little. */
    public static Matrix4f unfold(ArmsModel.Part root, ArmsModel.Part p, float open, Matrix4f m) {
        if (open <= 0) return m;
        Vector3f d = new Vector3f(p.middle).sub(root.middle);
        if (d.lengthSquared() < .2F) d.set(0, 0, p.middle.z >= 0 ? 1 : -1);
        d.normalize();
        Vector3f axis = new Vector3f(0, 1, 0).cross(d);
        if (axis.lengthSquared() < .05F) axis.set(1, 0, 0);
        axis.normalize();
        m.translate(d.x * 2.6F * open, d.y * 2.6F * open, d.z * 2.6F * open);
        return m.translate(p.pivot).rotate(.42F * open, axis).translate(-p.pivot.x, -p.pivot.y, -p.pivot.z);
    }
}
