// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.turret;

import static com.miophas.singularity_iteration.common.client.turret.TurretMath.*;

import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 0.1.11.461: how the ten crystals of the array move. They rise one by one from their slots and go round in a ring. While the charge
 * gathers they turn to their targets one after another and hold them; then everything stands still and goes dark, and all ten fire at
 * once. With one or two targets the ring becomes a dish whose beams meet in one point.
 *
 * <p>Numbers only, in ticks and in blocks from the corner of the block. The server says when it fires ({@link StarArray}).
 */
final class StarMotion {
    static final int CRYSTALS = 10;
    private static final double PX = 1 / 16.0, RING = 1.55, HEIGHT = 1.75, DISH = 0.82, SLOT = 10.6 * PX;

    static final class Crystal {
        final int i;
        final Vec3 slot;
        Vec3 at, speed = Vec3.ZERO;
        final Quaternionf turn = new Quaternionf();
        /** 0 in its slot, 1 above it, 2 in the ring; how firmly it holds its target, 0..1. */
        double out, lock;
        /** Its target among those of the next volley, and where the last beam went. */
        int target = -1;
        Vec3 last;
        final float[] place = TurretMath.place();

        Crystal(int i, double turned) {
            this.i = i;
            double a = Math.TAU * i / CRYSTALS + turned;
            slot = at = new Vec3(0.5 + 5.75 * PX * Math.sin(a), SLOT, 0.5 - 5.75 * PX * Math.cos(a));
        }

        /** Where its beam comes out. */
        Vec3 tip() { return TurretMath.at(place, 8, 13.6, 8); }

        Vec3 tail() { return TurretMath.at(place, 8, 4, 8); }
    }

    final Crystal[] crystals = new Crystal[CRYSTALS];
    /** 0 closed .. 10 all out; ring 0 .. dish 1. */
    double open, dish;
    double since = 99, interval = 15, quiet = 99;
    boolean engaged;
    /** How high and how wide the ring may stand here: there may be a ceiling or a wall. */
    double height = HEIGHT, ring = RING;
    /** The same of the dish, which stands upright. */
    private double middle = HEIGHT, disc = DISH;
    /** A block lies right on top: the crystals stay in their slots and fire from there. */
    boolean low;
    private double waits, spin, pace = 0.05, clock;
    private final Quaternionf base;

    /** @param turned how far the block is turned from north towards east (radians): the slots turn with it */
    StarMotion(double turned) {
        spin = turned;
        base = new Quaternionf().rotationY((float) -turned);
        for (int i = 0; i < CRYSTALS; i++) {
            crystals[i] = new Crystal(i, turned);
            crystals[i].turn.set(base);
        }
        pose();
    }

    /** The space above the block and round the ring, in blocks. */
    void room(double above, double around) {
        low = above < 1.5;
        height = Math.clamp(above - 0.45, SLOT + 0.25, HEIGHT);
        ring = Math.clamp(around - 0.35, 0.3, RING);
        disc = Math.clamp((above - 0.3 - 0.8) / 2, 0.2, Math.min(DISH, ring));
        middle = Math.min(HEIGHT, above - 0.3 - disc);
    }

    void lock() {
        engaged = true;
        quiet = 0;
        waits = 10;
    }

    void idle() { engaged = false; }

    /** All fire: crystal i at {@code aims[i % aims.length]}. */
    void fire(Vec3[] aims) {
        engaged = true;
        quiet = waits = since = 0;
        if (open < 10) {    // nobody told that it opened: it is simply out
            open = 10;
            if (!low) {
                for (Crystal c : crystals) c.out = 2;
                settle(aims);
            }
        }
        for (Crystal c : crystals) {
            c.last = aims[c.i % aims.length];
            if (low) continue;
            Vec3 way = c.last.subtract(c.at).normalize();
            c.turn.rotationTo(0, 1, 0, (float) way.x, (float) way.y, (float) way.z).mul(base);
        }
        pose();
        if (!low) for (Crystal c : crystals) c.speed = c.speed.subtract(c.last.subtract(c.at).normalize().scale(0.24));
    }

    double beat() { return Math.clamp(since / interval * 15, 0, 15); }

    /** The light in the crystals, 0..1. */
    double power() {
        double q = beat();
        if (quiet > 3) return 0.3;
        return q < 1 ? 1 : q < 5 ? 0.3 : q < 12.5 ? 0.3 + 0.7 * span(q, 5, 12) : lerp(1, 0.04, span(q, 13.2, 14.2));
    }

    private Vec3 middle() { return new Vec3(0.5, height, 0.5); }

    /** Where crystal {@code c} belongs when all are out. */
    private Vec3 goal(Crystal c, Vec3[] aims) {
        double a = Math.TAU * c.i / CRYSTALS + spin;
        Vec3 m = middle(), flat = m.add(Math.sin(a) * ring, Math.sin(a + clock * 0.01) * 0.12 * ring, -Math.cos(a) * ring);
        if (dish < 0.001 || aims.length == 0) return flat;
        Vec3 d = aims[0].subtract(m).normalize(), s = new Vec3(0, 1, 0).cross(d);
        s = s.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : s.normalize();
        Vec3 u = d.cross(s), upright = new Vec3(m.x, middle, m.z).add(d.scale(0.55 * ring / RING)).add(s.scale(Math.sin(a) * disc)).add(u.scale(Math.cos(a) * disc));
        return flat.lerp(upright, smooth(dish));
    }

    private void settle(Vec3[] aims) { for (Crystal c : crystals) { c.at = goal(c, aims); c.speed = Vec3.ZERO; } }

    /** @param aims where the targets of the next volley stand, nearest first; empty when there are none */
    void step(double dt, Vec3[] aims) {
        clock += dt;
        quiet = engaged ? 0 : quiet + dt;
        boolean up = quiet < GunMotion.LINGER;
        open = Math.clamp(open + (up ? dt : -0.6 * dt), 0, 10);
        if (waits > 0) {
            waits = Math.max(0, waits - dt);
            since = interval - Math.min(interval, waits);
        } else since += dt;
        double q = beat(), f = interval / 15;
        int n = aims.length;
        dish += ((n > 0 && n <= 2 ? 1 : 0) - dish) * (1 - Math.exp(-dt * 0.5));
        pace += ((q > 12 || !up ? 0 : q < 2 ? 0.02 : 0.14) - pace) * (1 - Math.exp(-dt * (q > 12 ? 2.2 : 0.5)));
        spin += pace * dt;
        for (Crystal c : crystals) {
            boolean leaves = up && !low && open > c.i * 0.32;
            c.out = Math.clamp(c.out + (leaves ? dt * 0.42 : open < 9 - c.i * 0.5 && !up ? -dt * 0.16 : 0), 0, 2);
            Vec3 over = new Vec3(c.slot.x, Math.min(c.slot.y + 0.62, Math.max(c.slot.y, height)), c.slot.z);
            Vec3 aim = c.out <= 1 ? c.slot.lerp(over, smooth(c.out)) : over.lerp(goal(c, aims), smooth(c.out - 1));
            double k = c.out < 1 ? 1.6 : 0.85;
            c.speed = c.speed.add(aim.subtract(c.at).scale(k * k * dt)).scale(Math.exp(-2 * k * dt));
            c.at = c.at.add(c.speed.scale(dt));
            if (c.out == 0 && c.at.distanceTo(c.slot) < 0.02) {
                c.at = c.slot;
                c.speed = Vec3.ZERO;
            }
            c.target = n == 0 ? -1 : c.i % n;
            c.lock = c.target < 0 || q < 5 ? 0 : (low || c.out > 1.5) && q > 6 + 0.5 * c.i ? Math.min(1, c.lock + dt * 0.9 / f) : c.lock;
            double a = Math.TAU * c.i / CRYSTALS + spin;
            Vec3 way = c.out < 0.9 ? new Vec3(0, 1, 0)
                : c.lock > 0 ? aims[c.target].subtract(c.at).normalize()
                : q < 1.5 && c.last != null ? c.last.subtract(c.at).normalize()
                : new Vec3(Math.cos(a) * 0.9, 0.55, Math.sin(a) * 0.9).normalize();
            c.turn.slerp(new Quaternionf().rotationTo(0, 1, 0, (float) way.x, (float) way.y, (float) way.z).mul(base), (float) (1 - Math.exp(-dt * (c.lock > 0 ? 1.7 / f : 0.5)))).normalize();
        }
        pose();
    }

    /** Every crystal lies in its slot. */
    boolean closed() {
        if (open > 0) return false;
        for (Crystal c : crystals) if (c.out > 0 || c.at != c.slot) return false;
        return true;
    }

    private static final Vector3f X = new Vector3f(), Y = new Vector3f(), Z = new Vector3f();

    private void pose() { for (Crystal c : crystals) stand(c, 0, c.place); }

    /** The place of a crystal, or of one of its shells, {@code aside} blocks to its right. */
    private static void stand(Crystal c, double aside, float[] m) {
        float k = (float) (1 - 0.1 * smooth(span(c.out, 0.8, 1.8)));
        c.turn.transform(X.set(k, 0, 0));
        c.turn.transform(Y.set(0, k, 0));
        c.turn.transform(Z.set(0, 0, k));
        float s = (float) aside - 0.5f;
        Vector3f[] axes = {X, Y, Z};
        for (int i = 0; i < 3; i++) {
            m[i] = axes[i].x;
            m[4 + i] = axes[i].y;
            m[8 + i] = axes[i].z;
        }
        m[3] = (float) c.at.x + X.x * s - 0.5f * (Y.x + Z.x);
        m[7] = (float) c.at.y + X.y * s - 0.5f * (Y.y + Z.y);
        m[11] = (float) c.at.z + X.z * s - 0.5f * (Y.z + Z.z);
    }

    void show(Parts out, boolean powered) {
        // closed they have the colours of the chunk mesh: 36205a and 2c1c48 without power, a46be3 and 8664bd with it
        double k = open > 0 ? power() : 0.35, on = powered ? 1 : smooth(span(open, 0, 4)), q = beat();
        out.part("rod", place(), true, -99, lerp(0.212, 0.45 + 0.55 * k, on), lerp(0.125, 0.18 + 0.7 * k, on), lerp(0.353, Math.min(1, 0.8 + 0.25 * k), on), on);
        out.part("eye", place(), true, -99, lerp(0.173, 0.35 + 0.5 * k, on), lerp(0.11, 0.2 + 0.55 * k, on), lerp(0.282, Math.min(1, 0.6 + 0.4 * k), on), on);
        if (closed()) {
            out.part("rack", place(), true);
            return;
        }
        for (Crystal c : crystals) {
            double w = smooth(span(c.out, 0.8, 1.8)), s = 0.75 * PX * w * (q > 12.5 ? 1 - 0.7 * span(q, 12.5, 13.5) : q < 2 ? 1.5 : 1), e = c.out > 0.5 ? power() : 0.18;
            float[] left = place(), right = place();
            stand(c, -s, left);
            stand(c, s, right);
            out.part("left", left, false, -99, 1, 1, 1, 0.25 * e * w);
            out.part("right", right, false, -99, 1, 1, 1, 0.25 * e * w);
            out.part("core", c.place, false, -99, 0.3 + 0.7 * e, 0.14 + 0.8 * e, 0.5 + 0.5 * e, 1);
        }
    }
}
