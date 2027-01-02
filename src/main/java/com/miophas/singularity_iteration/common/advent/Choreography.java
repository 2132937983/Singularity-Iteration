// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.advent;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 0.1.11.463: where every part of a piece is at any moment. A place is a pure function of the time, the plan and the body, and it has
 * no memory: two clients, two frame rates and a client that comes late all see the same.
 *
 * <p>A part belongs to three places one after another: its seat in the closed piece, its station near the body, and its seat on the
 * body. It changes from one to the next along a curve without a jolt at either end, so it is never anywhere suddenly, whatever the
 * three places do meanwhile. The change goes round the body, never through it. The last way is straight along the axis that the
 * assembly was checked for: it stands still for a moment, turned the right way, and is pressed in.
 */
public final class Choreography {
    /** What a part looks like at one moment. */
    public static final class Place {
        /** Blocks round the feet; the turn against a standing body that looks to +z. */
        public final Vector3f pos = new Vector3f();
        public final Quaternionf turn = new Quaternionf();
        public float size = 1;
        /** Extra thickness along its axis (nano: what the rest grows from). */
        public float stock;
        /** It can be seen at all. */
        public boolean there;
        /** It is home: the armour layer of the wearer draws it. */
        public boolean home;
        /** A ring stands open by this much (blocks). */
        public float open;
        /** It covers what lies nearer to {@link #source} (pixels round its joint) than this (pixels); endless when it is whole. */
        public float front = Float.POSITIVE_INFINITY;
        public final Vector3f source = new Vector3f();
        /** It is there in several phases, this far apart along its axis (blocks); 0: it is one body. */
        public float spread;
        /** 1 at the blow of going home, dying away. */
        public float blow;
        /** The way it comes from, in the world (zero: it does not slide on). */
        public final Vector3f axis = new Vector3f();

        /** Model space of the part (pixels / 16 round its joint) to blocks round the feet. */
        public Matrix4f matrix(Assembly.Part p, Matrix4f out) {
            out.translation(pos).rotate(turn).scale(Body.SCALE * size, -Body.SCALE * size, -Body.SCALE * size);
            if (stock != 0) out.scale(1 + stock * Math.abs(p.axis[0]), 1 + stock * Math.abs(p.axis[1]), 1 + stock * Math.abs(p.axis[2]));
            return out.translate(-p.middle[0] / 16, -p.middle[1] / 16, -p.middle[2] / 16);
        }
    }

    /** Ticks before the contact at which a full call has its pieces at the meeting point. */
    public static final float PARTING = 11;
    private static final float AWAY = 0.62F;

    public final Assembly assembly;
    public final Plan plan;
    public final Schedule schedule;
    private final int detail;
    /** 0.1.11.470: it comes out of a bay; null: it does not. */
    private final Berth berth;
    /** Nano: the nearest frame of every part, and the way to its near and far end, in pixels. */
    private final float[] near, far;
    private final Vector3f[] source;
    private final float reach;

    private final Vector3f dock = new Vector3f(), axis = new Vector3f(), local = new Vector3f(), station = new Vector3f(), rest = new Vector3f(), tmp = new Vector3f();
    private final Quaternionf seat = new Quaternionf(), loose = new Quaternionf(), back = new Quaternionf();
    private final float[] r3 = new float[3];
    private float spin;

    public Choreography(Assembly assembly, Plan plan, int detail) { this(assembly, plan, detail, -1); }

    /** piece: which one it is (a number of {@link Formation}); -1: to be seen from where it lies. */
    public Choreography(Assembly assembly, Plan plan, int detail, int piece) {
        this.assembly = assembly;
        this.plan = plan;
        this.detail = Math.min(detail, plan.tempo().detail);
        berth = !plan.formation().docked() ? null : piece < 0 ? new Berth(assembly, plan) : new Berth(assembly, plan, piece);
        schedule = new Schedule(assembly, plan, this.detail, berth);
        int n = assembly.parts.size();
        near = new float[n];
        far = new float[n];
        source = new Vector3f[n];
        float most = 1;
        for (Assembly.Part p : assembly.parts) {
            Assembly.Part from = null;
            float best = Float.MAX_VALUE;
            for (Assembly.Part c : assembly.parts) if (carries(c) && c != p) {
                float d = between(p, c);
                if (d < best) {
                    best = d;
                    from = c;
                }
            }
            source[p.index] = new Vector3f();
            if (from != null) {
                seatOf(from, r3);
                float x = r3[0], y = r3[1], z = r3[2];
                seatOf(p, r3);
                source[p.index].set(x - r3[0] + p.middle[0], y - r3[1] + p.middle[1], z - r3[2] + p.middle[2]);
                float size = (float) Math.sqrt(p.reach[0] * p.reach[0] + p.reach[1] * p.reach[1] + p.reach[2] * p.reach[2]);
                near[p.index] = Math.max(0, best - size);
                far[p.index] = best + size;
            } else {
                source[p.index].set(p.middle[0], p.middle[1] - p.reach[1], p.middle[2]);
                far[p.index] = p.reach[1] * 2 + 4;
            }
            most = Math.max(most, far[p.index]);
        }
        reach = most;
    }

    /** Nano: whether this part flies, as solid stock for the rest. */
    public boolean carries(Assembly.Part p) {
        return p.kind == Assembly.Kind.FRAME && !p.ring || p.kind == Assembly.Kind.POWER && p.layer < 3 || p.kind == Assembly.Kind.FRAME && p.ring && !hasPlainFrame(p.joint);
    }

    /** Where a growing part grows from, in pixels round its joint. */
    public Vector3f source(Assembly.Part p) { return source[p.index]; }

    private boolean hasPlainFrame(int joint) {
        for (Assembly.Part p : assembly.parts) if (p.joint == joint && p.kind == Assembly.Kind.FRAME && !p.ring) return true;
        return false;
    }

    private void seatOf(Assembly.Part p, float[] out) { assembly.rest(p, out); }

    private float between(Assembly.Part a, Assembly.Part b) {
        assembly.rest(a, r3);
        float x = r3[0], y = r3[1], z = r3[2];
        assembly.rest(b, r3);
        return (float) Math.sqrt((x - r3[0]) * (x - r3[0]) + (y - r3[1]) * (y - r3[1]) + (z - r3[2]) * (z - r3[2]));
    }

    /** Whether the part {@code i} is home and whole {@code t} ticks after the contact: the armour layer of the wearer has it from then on. */
    public boolean home(int i, float t) {
        Assembly.Part p = assembly.parts.get(i);
        return berth == null && grows(p) ? front(t) >= far[i] : t >= schedule.lock[i];
    }

    /** What does not fly grows where it belongs: the lining always, and everything but the frames of a nano suit. */
    public boolean grows(Assembly.Part p) { return berth != null ? berth.grows(p) : p.kind == Assembly.Kind.LINING || plan.route() == Route.NANO && !carries(p) && detail > 0; }

    /** How far the growth has come from the nearest frame, in pixels. */
    private float front(float t) {
        boolean nano = plan.route() == Route.NANO;
        float u = nano ? Curve.span(t, firstLock(), schedule.last) : Curve.span(t, 0, Math.max(3, schedule.last * 0.45F));
        return reach * 1.02F * (nano ? u * (1.5F - 0.5F * u) : Curve.glide(u));
    }

    /** The part {@code i}, {@code t} ticks after the contact of its piece. */
    public Place at(int i, float t, Body body, Place out) { return place(i, t, body, out, false); }

    /** 0.1.11.470: see {@link Berth#station}. */
    public float station(int i, float t, Body body, Vector3f out) {
        if (berth == null) return 0;
        Assembly.Part p = assembly.parts.get(i);
        body.of(p).transformPosition(p.middle[0] / 16, p.middle[1] / 16, p.middle[2] / 16, dock);
        return berth.station(p, t, body, dock, out);
    }

    /** A piece that comes off: {@code t} ticks after it was released, over {@code ticks}. What closed last opens first. */
    public Place leaving(int i, float t, float ticks, Body body, Place out) {
        float u = Math.max(0, t) / ticks;
        if (berth != null) return place(i, berth.leaving(u), body, out, true);
        return place(i, schedule.last - u * (schedule.last - schedule.first + schedule.parting[i]), body, out, true);
    }

    private Place place(int i, float t, Body b, Place out, boolean leaving) {
        Assembly.Part p = assembly.parts.get(i);
        Schedule s = schedule;
        Matrix4f joint = b.of(p);
        joint.transformPosition(p.middle[0] / 16, p.middle[1] / 16, p.middle[2] / 16, dock);
        Body.turn(joint, seat);
        float side = p.left() ? 1 : p.id.endsWith("_r") ? -1 : plan.pick(800 + i) < 0.5F ? 1 : -1;
        if (p.ring) axis.set(side, 0, 0).rotate(seat);      // open at both ends, a half before and a half behind the limb, it comes in from the side and shuts
        else axis.set(p.axis[0], -p.axis[1], -p.axis[2]).rotate(seat);
        float floor = b.floor + 0.02F;
        if (axis.y < -0.7F && dock.y - AWAY < floor) axis.set(p.left() ? 1 : -1, 0, 0).rotate(b.stage);      // nothing comes out of the ground: a sole slides in from the side
        out.axis.set(axis);
        out.size = 1;
        out.stock = 0;
        out.open = 0;
        out.spread = 0;
        out.front = Float.POSITIVE_INFINITY;
        out.source.set(source[i]);
        out.home = t >= s.lock[i];
        out.there = true;
        out.blow = out.home && !leaving && (berth == null || !berth.grows(p)) ? Curve.ring(t - s.lock[i], 5.5F, 1.1F + 0.4F * p.weight) : 0;

        if (berth != null && !out.home) {
            berth.place(p, t, b, dock, seat, near[i], far[i], out);
            return out;
        }
        if (berth == null && grows(p)) {
            out.pos.set(dock);
            out.turn.set(seat);
            float front = front(t);
            out.home = front >= far[i];
            out.there = front > near[i];
            if (!out.home) out.front = front;
            return out;
        }
        if (out.home) {
            out.pos.set(dock);
            out.turn.set(seat);
            if (out.blow != 0 && !p.ring && plan.route() != Route.ECLIPSE) out.pos.fma(-0.022F * p.weight * out.blow, axis);      // it is driven in a little and comes back
            stock(out, t, p);
            return out;
        }

        float away = (p.slides() || p.ring) && detail > 0 ? (detail == 1 ? 0.35F : 1) * AWAY : 0.05F, gap = p.ring ? 0 : plan.route().gap;
        float w1 = Curve.glide(t, s.leave[i], s.leave[i] + s.parting[i]), w2 = Curve.glide(t, s.swing[i], s.stand[i]);
        float in = Curve.glide(t, s.swing[i] + 0.55F * s.swinging[i], s.stand[i] + 0.35F * (s.press[i] - s.stand[i]));
        float u = Curve.span(t, s.press[i], s.lock[i]), push = plan.route() == Route.QUANTUM || plan.route() == Route.ECLIPSE ? Curve.glide(u) : u * u * (0.4F + 0.6F * u);
        float h = Curve.mix(away, Math.min(gap, away), in) - Math.min(gap, away) * push;

        // its seat in the closed piece; a suit that comes as one point has no seats
        boolean point = plan.route() == Route.ECLIPSE;
        assembly.rest(p, r3);
        float puff = 1 + 0.35F * Curve.glide(t, s.first - 2, 0);
        rest.set(r3[0], -r3[1], -r3[2]).mul(point ? 0 : Body.SCALE / 16 * puff).rotate(b.bundleTurn).add(b.bundle);
        if (point) {
            w1 = Curve.glide(t, s.leave[i], s.stand[i] - 0.4F * s.swinging[i]);
            w2 = Curve.glide(t, s.stand[i] - 0.8F * s.swinging[i], s.stand[i]);
        }

        // round the body, in the frame of the trunk: angle, way from the spine and height, from seat to station to seat
        back.set(b.stage).conjugate();
        local.set(axis).mul(h).add(dock).sub(b.core).rotate(back);
        float r0 = (float) Math.hypot(local.x, local.z), y0 = local.y;
        float natural = natural(p, side);      // how the body moves now must not change which way round it goes
        stationOf(p, natural, y0, t, b);
        tmp.set(rest).sub(b.core).rotate(back);
        float a2 = (float) Math.atan2(tmp.x, tmp.z), r2 = (float) Math.hypot(tmp.x, tmp.z), y2 = tmp.y;
        float a1 = station.x, r1 = station.y, y1 = station.z, d2 = Curve.turn(a2, a1, side), d1 = Curve.turn(a1, natural);
        float angle = a2 + (d2 + spin) * w1 + d1 * Curve.glide(Math.min(1, w2 * 1.15F));
        float wide = Math.min(1, Math.abs(d2) / 3.1415927F) * 4 * w1 * (1 - w1) + Math.min(1, Math.abs(d1) / 3.1415927F) * 4 * w2 * (1 - w2);
        float r = Curve.mix(Curve.mix(r2, r1, w1), r0, w2) + 0.5F * wide, y = Curve.mix(Curve.mix(y2, y1, w1), y0, w2);
        tmp.set((float) Math.sin(angle) * r, y, (float) Math.cos(angle) * r).lerp(local, Curve.glide(w2, 0.82F, 1F));      // the last of it in a straight line: near the axis an angle says nothing
        out.pos.set(tmp).rotate(b.stage).add(b.core).fma(w1 * (1 - w2), b.trail);
        if (point) {      // lengths shrink towards the point
            float whole = Math.max(0.35F, Math.min(dock.distance(b.bundle), 0.9F));
            out.size = Curve.clamp(out.pos.distance(b.bundle) / whole);
            out.size *= out.size * (3 - 2 * out.size);
            out.size = Math.max(out.size, Curve.glide(t, s.stand[i], s.press[i]));
            out.there = out.size > 0.02F;
        }

        // the turn: with the piece, loose at its station, and right before it is pressed in
        float wild = plan.route() == Route.QUANTUM || plan.route() == Route.ECLIPSE ? 0.25F : p.weight > 2 ? 0.45F : 0.85F;
        float free = 1 - Curve.glide(t, s.swing[i], s.stand[i]);
        loose.set(seat).rotateXYZ((plan.pick(200 + i) - 0.5F) * 2 * wild * free, (plan.pick(300 + i) - 0.5F) * 2 * wild * free, (plan.pick(400 + i) - 0.5F) * wild * free);
        if (plan.route().swing > 0) {
            float after = t - s.stand[i] + 2;      // it swings past a little and settles while it waits
            loose.rotateX(plan.route().swing * 0.1F * (p.left() ? 1 : -1) * Curve.ring(after - 1.2F, 4, 1.6F) * (1 - u));
        }
        out.turn.set(b.bundleTurn).slerp(loose, w1);
        if (p.ring) out.open = 0.34F * w1 * (1 - Curve.glide(t, s.stand[i], s.lock[i]));
        if (plan.formation() == Formation.PHASE) {
            // several phases of one part: all along its axis, closing on the one place where they add up
            out.pos.set(dock);
            out.turn.set(seat);
            float since = s.lock[i] - t, whole = 15 * s.scale + 4;
            out.spread = Math.max(0.001F, 0.85F * Curve.glide(since / whole));
            out.there = since < whole;
        }
        float low = Math.min(dock.y, floor + 0.07F * out.size), soft = 0.25F * (1 - w2), over = out.pos.y - low;
        if (over < soft) out.pos.y = low + (over > -soft ? (over + soft) * (over + soft) / (4 * soft) : 0);      // it skims over the ground
        stock(out, t, p);
        return out;
    }

    /** The side of the trunk a part belongs to, as an angle from the chest to the left. It is taken from the standing suit. */
    private float natural(Assembly.Part p, float side) {
        assembly.rest(p, r3);
        float x = r3[0] + (p.ring ? side : p.axis[0]) * 8, z = -r3[2] - (p.ring ? 0 : p.axis[2]) * 8;
        return x * x + z * z > 9 ? (float) Math.atan2(x, z) : p.axis[2] > 0 ? 3.1415927F : 0;
    }

    private float firstLock() {
        float at = schedule.last;
        for (Assembly.Part p : assembly.parts) if (carries(p)) at = Math.min(at, schedule.lock[p.index]);
        return Math.min(at, schedule.last * 0.35F);
    }

    /** A nano frame is as much thicker as the rest still has to grow. */
    private void stock(Place out, float t, Assembly.Part p) {
        if (plan.route() != Route.NANO || !p.slides() || berth != null) return;
        float u = Curve.span(t, firstLock(), schedule.last);
        float deep = Math.abs(p.axis[0]) * p.reach[0] + Math.abs(p.axis[1]) * p.reach[1] + Math.abs(p.axis[2]) * p.reach[2];
        out.stock = Math.min(0.9F, 1.1F / Math.max(0.1F, deep)) * (1 - u);      // 0.1.11.469: two pixels at most, however deep it is
    }

    /** The station of a part: angle round the trunk, way from the spine, height, into {@link #station}. */
    private void stationOf(Assembly.Part p, float natural, float y, float t, Body b) {
        float j1 = plan.pick(500 + p.index) * 2 - 1, j2 = plan.pick(600 + p.index), j3 = plan.pick(700 + p.index) * 2 - 1;
        int i = p.index;
        spin = 0;
        switch (plan.formation()) {
            case ORBIT -> {
                float way = (plan.seed() >> 5 & 1) == 0 ? 1 : -1, left = 1 - Curve.glide(t, schedule.leave[i], schedule.stand[i]);
                spin = way * 4.4F * left;      // added on the way, not at the station: which way round stays the same
                station.set(natural, 1.7F + 0.3F * (p.group % 3) * left, y + 0.35F * left * (float) Math.sin(i * 2.4F + p.group));
            }
            case INTERCEPT -> {
                if (p.pack.equals("power") || p.pack.equals("core")) station.set(3.1415927F + 0.35F * j1, 1.15F + 0.25F * j2, y + 1.35F);
                else if (p.joint >= 4) station.set(natural, 0.85F + 0.25F * j2, y - 1.5F - 0.3F * j2);
                else if (p.joint == 0) station.set(3.1415927F + 0.5F * j1, 1.1F + 0.2F * j2, y + 0.9F);
                else station.set(natural + 0.2F * j1, 1.6F + 0.25F * j2, y + 0.7F);
            }
            case ESCORT -> {
                // behind and to both sides along the way, in world directions
                tmp.set(b.flow);
                if (tmp.lengthSquared() < 1e-4F) tmp.set(0, 0, 1).rotate(b.stage); else tmp.normalize();
                tmp.mul(-1.5F - 0.5F * j2).rotate(back);
                float side = Math.abs(natural) < 0.15F || Math.abs(natural) > 3 ? (i & 1) == 0 ? 1 : -1 : Math.signum(natural);
                tmp.add(side * (0.95F + 0.35F * j2), y * 0.8F + 0.2F * j3, 0);
                station.set((float) Math.atan2(tmp.x, tmp.z), (float) Math.hypot(tmp.x, tmp.z), tmp.y);
            }
            case RACK, EMERGENCY -> {
                float in = incoming(b);
                station.set(in + 0.55F * Curve.turn(in, natural), plan.formation() == Formation.RACK ? 1.15F + 0.12F * j2 : 1.3F, y + 0.12F * j3);
            }
            case CLOSE -> station.set(3.1415927F + 0.6F * Curve.turn(3.1415927F, natural), 0.66F + 0.05F * p.layer, y);
            case GROW -> station.set(natural, 1.25F, y);
            default -> station.set(natural + 0.28F * j1, 1.6F + 0.35F * j2 + 0.1F * p.layer, y * 1.12F + 0.16F * j3);
        }
    }

    private float incoming(Body b) {
        tmp.set(b.bundle).sub(b.core).rotate(back);
        return (float) Math.atan2(tmp.x, tmp.z);
    }
}
