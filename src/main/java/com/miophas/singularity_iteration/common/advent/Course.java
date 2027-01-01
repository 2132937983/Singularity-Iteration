// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.advent;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 0.1.11.463: the way of a whole piece from where it starts to where it parts. The start is fixed in the world and the end is fixed to
 * the wearer; the wearer counts for nothing at the start and for everything at the end, so the piece arrives with the speed of the
 * wearer, whatever that is, and a sudden turn bends the way instead of breaking it.
 */
public final class Course {
    private Course() { }

    private static final float[] WAY = new float[129];
    static {
        float sum = 0;
        for (int i = 1; i <= 128; i++) WAY[i] = sum += speed((i - 0.5F) / 128);
        for (int i = 1; i <= 128; i++) WAY[i] /= sum;
    }

    /** Full speed after the first tenth, still gaining, and a hard brake over the last quarter. */
    private static float speed(float u) {
        if (u < 0.1F) { float k = 1 - u / 0.1F; return 1 - k * k * k; }
        if (u < 0.74F) return 1 + 0.12F * (u - 0.1F);
        float k = 1 - (u - 0.74F) / 0.26F;
        return 1.077F * k * k * (3 - 2 * k);
    }

    /** How much of the way lies behind it after the part {@code u} of the time. */
    public static float gone(float u) {
        float x = Curve.clamp(u) * 128;
        int i = Math.min(127, (int) x);
        return Curve.mix(WAY[i], WAY[i + 1], x - i);
    }

    /** Where the piece parts, in blocks round the feet. {@code from}: the start, round the feet. */
    public static Vector3f meeting(Plan plan, int piece, Body b, Vector3f from, Vector3f out) {
        float side = (plan.seed() >> 3 & 1) == 0 ? 1 : -1, turn = (piece & 1) == 0 ? side : -side;
        switch (plan.formation()) {
            case INTERCEPT -> {
                boolean low = piece <= Formation.LEGS;      // what the feet and legs wear comes from below
                out.set(turn * (low ? 0.7F : 0.5F), low ? -2.6F : 2.9F, low ? 0.9F : piece == Formation.HEAD ? -1.4F : -0.9F);
                b.stage.transform(out).add(b.core);
            }
            case ESCORT -> {
                out.set(b.flow).normalize(-2.6F);
                if (!out.isFinite()) out.set(0, 0, -2.6F).rotate(b.stage);
                Vector3f w = b.scratch().set(turn * 1.7F, 0.35F + 0.2F * piece, 0).rotate(b.stage);
                out.add(w).add(b.core);
            }
            case RACK -> flat(from, out).mul(1.5F).add(0, 0.1F + 0.55F * (piece - 1.5F) / 1.5F, 0).add(b.core);
            case CLOSE -> out.set(0, 0, -0.85F).rotate(b.stage).add(b.core);
            case EMERGENCY -> flat(from, out).mul(1.9F).add(0, 0.5F, 0).add(b.core);
            case UNFOLD -> out.set(0, 0.12F, (plan.seed() >> 4 & 1) == 0 ? 1.15F : -1.15F).rotate(b.stage).add(b.core);
            case GROW -> out.set(turn * 0.35F, 0.2F, piece == Formation.CHEST ? -1.5F : 1.5F).rotate(b.stage).add(b.core);
            default -> {
                float a = turn * (0.45F + 0.55F * plan.pick(50 + piece));       // before the wearer and to one side: it can be seen from within
                out.set((float) Math.sin(a) * 2.7F, 0.25F + 0.5F * plan.pick(60 + piece), (float) Math.cos(a) * 2.7F).rotate(b.stage).add(b.core);
            }
        }
        return out;
    }

    private static Vector3f flat(Vector3f from, Vector3f out) {
        out.set(from.x, 0, from.z);
        return out.lengthSquared() < 1e-4F ? out.set(0, 0, 1) : out.normalize();
    }

    /** The place of the piece after the part {@code u} of its flight, in blocks round the feet. */
    public static Vector3f at(Plan plan, int piece, Body b, Vector3f from, float u, Vector3f out) {
        Vector3f end = meeting(plan, piece, b, from, new Vector3f());
        float e = gone(u), k = 1 - e, far = from.distance(end), lift = Math.min(far, 60);
        float side = ((plan.seed() >> 3 ^ piece) & 1) == 0 ? 1 : -1;
        Vector3f way = new Vector3f(end).sub(from), across = new Vector3f(-way.z, 0, way.x);
        if (across.lengthSquared() > 1e-6F) across.normalize();
        Vector3f a = new Vector3f(from), c;
        switch (plan.formation()) {
            case RACK, CLOSE -> {
                a.add(0, 0.25F * lift, 0).fma(side * 0.18F * lift, across);
                c = new Vector3f(end).fma(-0.3F, way).add(0, 0.2F, 0);
            }
            case EMERGENCY -> {
                a.fma(0.33F, way);
                c = new Vector3f(end).fma(-0.33F, way);
            }
            case INTERCEPT, ESCORT -> {       // it comes up along the way of the wearer
                a.add(0, 1 + 0.08F * lift, 0).fma(side * (1 + 0.06F * lift), across);
                float back = Math.min(9, 0.35F * far);
                Vector3f flow = new Vector3f(b.flow);
                if (flow.lengthSquared() > 0.01F) flow.normalize(); else flow.set(0, -1, 0);
                boolean low = plan.formation() == Formation.INTERCEPT && piece <= Formation.LEGS;
                c = new Vector3f(end).fma(low ? back * 0.5F : -back, flow).fma(side * 0.1F * back, across);
            }
            default -> {
                a.add(0, 2.4F + 0.1F * lift, 0).fma(side * (1.2F + 0.07F * lift), across);
                Vector3f out2 = new Vector3f(end).sub(b.core).normalize(Math.min(5, 1.5F + far / 5));
                c = new Vector3f(end).add(out2).add(0, 0.8F, 0);
            }
        }
        float k0 = k * k * k, k1 = 3 * k * k * e, k2 = 3 * k * e * e, k3 = e * e * e;
        return out.set(from).mul(k0).fma(k1, a).fma(k2, c).fma(k3, end);
    }

    /** The attitude of the piece under way: its chest looks where it goes until it brakes, then it rights itself. {@code speed}: blocks a tick in the world. */
    public static Quaternionf turn(Plan plan, int piece, Body b, Vector3f speed, float u, Quaternionf out) {
        Quaternionf home = new Quaternionf(b.stage);
        float fast = Curve.clamp(speed.length() * 1.4F) * (1 - Curve.glide(u, 0.62F, 0.98F));
        if (fast < 1e-3F || speed.lengthSquared() < 1e-6F) return out.set(home);
        float yaw = (float) Math.atan2(speed.x, speed.z), flat = (float) Math.hypot(speed.x, speed.z), pitch = (float) Math.atan2(-speed.y, flat);
        float roll = (((plan.seed() >> 3 ^ piece) & 1) == 0 ? 1 : -1) * 0.5F * (float) Math.sin(Math.PI * Curve.clamp(u * 1.3F));
        out.rotationY(yaw).rotateX(pitch + 1.05F).rotateZ(roll);          // lying on its way, head first
        return home.slerp(out, fast, out);
    }

    /** Ticks a piece needs from its start to the meeting point, when its contact is {@code contact} ticks after the start: before the contact its parts take their stations. */
    public static float fly(int contact, int settle) { return Math.max(1, contact - Choreography.PARTING * Schedule.scale(settle)); }

    /** Place and attitude of the piece after the part {@code u} of a flight of {@code fly} ticks. */
    public static void bundle(Plan plan, int piece, Body b, Vector3f from, float fly, float u, Vector3f pos, Quaternionf turn) {
        Vector3f v0 = at(plan, piece, b, from, Curve.clamp(u - 0.5F / fly), new Vector3f()), v1 = at(plan, piece, b, from, Curve.clamp(u + 0.5F / fly), new Vector3f());
        v1.sub(v0).add(b.flow);
        if (u <= 0) v1.set(0, 0.05F, 0);
        turn(plan, piece, b, v1, Curve.clamp(u), turn);
        at(plan, piece, b, from, Curve.clamp(u), pos);
    }
}
