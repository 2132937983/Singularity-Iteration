// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.view;

import com.miophas.singularity_iteration.common.advent.Curve;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 0.1.11.470 (BASTION): how a thing goes from a {@link GearWall} into a hand, or from a hand into the wall. The carrier brings it out, eight groups of units take its eight corners,
 * close, and carry it over; those at the end that the hand takes let go first, the others when the hand has it. Then each group closes up and goes home. A thing that goes back
 * goes the same way the other way round. What is carried stays in sight all the time and is never taken apart.
 *
 * <p>The wall, the hand and the ink share one space. Nothing here knows who plays it: the game and the offline pictures do.
 */
public final class Handover {
    /** Ticks until a hand has it, in peace and in a fight; until it is back in the wall; until the units are home after that. */
    public static final int TAKE = 18, HASTE = 10, PUT = 22, HOME = 16;
    /** Parts of the time: the carrier is out and the corners are taken; they have closed; the near ones let go. */
    private static final float HELD = .34F, CLOSED = .42F, NEAR = .86F;
    /** Of a thing that goes back: the corners are taken; it is on its carrier. */
    private static final float GRIPPED = .40F, SEATED = .84F;
    private static final float LIFT = .05F, ROUND = .5F;

    /** 0.1.11.488: where a thing lies in what it comes from: in the space of the wall, without its size; out 0..1: how far it has come out. */
    public interface Rest {
        Matrix4f lies(float out);
        float size();
        /** Where a group of units is at home. */
        float[] homes(Matrix4f wall, int group);
    }

    private final boolean take, trade;
    private final float ticks;
    private final Rest rest;
    private final Vector3f lo, hi, mid = new Vector3f();
    private final float small;

    /** What is where at the moment that was asked for last. thing: from its own space, with its size. */
    public final Matrix4f thing = new Matrix4f();
    /** out: how far the carrier is out. reach: how far an arm goes to meet it. */
    public float out, reach;
    /** Somebody has to draw it: it is neither in the hand yet nor lying in its place again. */
    public boolean carried;

    private float k, after;
    private final Matrix4f wall = new Matrix4f(), hand = new Matrix4f();

    /** trade: one thing goes and another comes, and the units that brought the one take the other at once. lo, hi: the box of the thing in its own space, blocks. */
    public Handover(boolean take, boolean trade, float ticks, int place, Vector3f lo, Vector3f hi) { this(take, trade, ticks, wall(place, new Vector3f(lo), new Vector3f(hi)), lo, hi); }

    private static Rest wall(int place, Vector3f lo, Vector3f hi) {
        return new Rest() {
            @Override public Matrix4f lies(float out) { return GearWall.lies(place, lo, hi, out); }
            @Override public float size() { return GearWall.size(lo, hi); }
            @Override public float[] homes(Matrix4f wall, int group) { return GearWall.homes(wall, group); }
        };
    }

    public Handover(boolean take, boolean trade, float ticks, Rest rest, Vector3f lo, Vector3f hi) {
        this.take = take;
        this.trade = trade;
        this.ticks = ticks;
        this.rest = rest;
        this.lo = new Vector3f(lo);
        this.hi = new Vector3f(hi);
        lo.add(hi, mid).mul(.5F);
        small = rest.size();
    }

    public float ticks() { return ticks; }

    /** Ticks until a thing that goes back lies on its carrier. */
    public static int seated(int ticks) { return Math.round(ticks * SEATED); }

    // ------------------------------------------------------------------ 0.1.11.486: what one hears of the units
    /** Ticks until they close on its corners. */
    public static int grips(boolean take, int ticks) { return Math.round(ticks * (take ? CLOSED : GRIPPED)); }

    /** Where they are at tick t, 0 in the wall, 1 at the hand; -1: they rest. */
    public static float away(boolean take, int ticks, float t) {
        float k = t / ticks;
        if (take) return k < CLOSED ? -1 : k <= 1 ? Curve.glide(k, CLOSED, 1) : t < ticks + HOME ? 1 - Curve.glide(t, ticks, ticks + HOME) : -1;
        return k < 0 || k >= SEATED ? -1 : k < GRIPPED ? Curve.glide(k, 0, GRIPPED) : 1 - Curve.glide(k, GRIPPED, SEATED);
    }

    /** How busy they are, 0..1: under a load more than without one. */
    public static float busy(boolean take, int ticks, float t) {
        if (away(take, ticks, t) < 0) return 0;
        float k = t / ticks;
        if (take) return k <= 1 ? .35F + .65F * Curve.pace(Curve.span(k, CLOSED, 1)) : .2F + .4F * Curve.pace((t - ticks) / HOME);
        return k < GRIPPED ? .2F + .4F * Curve.pace(k / GRIPPED) : .35F + .65F * Curve.pace(Curve.span(k, GRIPPED, SEATED));
    }

    /** All of it is over, and every unit is at home. */
    public boolean over(float t) { return t >= ticks + (take && trade ? 0 : HOME); }

    /** t: ticks since it began. wall: the space of the wall; hand: where a thing is that the hand holds, without a size of its own. */
    public Handover at(float t, Matrix4f wall, Matrix4f hand) {
        this.wall.set(wall);
        this.hand.set(hand);
        k = Curve.clamp(t / ticks);
        after = Math.max(0, t - ticks);
        if (take) {
            out = Curve.glide(k, .04F, HELD) * (1 - Curve.glide(k, .60F, .95F));
            reach = Curve.glide(k, .5F, .92F);
        } else {
            out = Curve.glide(k, .36F, .62F) * (1 - Curve.glide(k, SEATED, 1));
            reach = 1 - Curve.glide(k, 0, .3F);
        }
        carried = k < 1;
        thing(k, thing);
        return this;
    }

    /** What the lattice holds pulls away softly, goes fast and stops without a swing. */
    private static float go(float x) { x = Curve.clamp(x); return x < .5F ? 4 * x * x * x : 1 - (float) Math.pow(2 - 2 * x, 3) / 2; }

    private static float bump(float t, float from, float to) { return (float) Math.sin(Math.PI * Curve.span(t, from, to)); }

    /** 0: in the wall, 1: in the hand. */
    private float way(float k) { return take ? go(Curve.span(k, CLOSED, 1)) : 1 - go(Curve.span(k, GRIPPED, SEATED)); }

    private void thing(float k, Matrix4f to) {
        boolean lies = take ? k < CLOSED : k >= SEATED;
        float away = lies ? take ? Curve.glide(k, .04F, HELD) : 1 - Curve.glide(k, SEATED, 1) : 1, w = way(k);
        Matrix4f a = new Matrix4f(wall).mul(rest.lies(away));
        if (take) a.translateLocal(0, LIFT * Curve.glide(k, HELD - .06F, CLOSED) - .03F * bump(k, HELD, CLOSED + .04F), 0);
        if (w <= 0) { to.set(a).scale(small); return; }
        Matrix4f b = new Matrix4f(hand);
        if (!take) let(k, b);
        Quaternionf q = a.getNormalizedRotation(new Quaternionf()).slerp(b.getNormalizedRotation(new Quaternionf()), Curve.glide(w, .1F, .9F));
        float s = Curve.mix(small, b.getScale(new Vector3f()).x, Curve.glide(w));
        Vector3f p = path(a, b).on(w, new Vector3f());
        to.translationRotateScale(p, q, s).translate(-mid.x, -mid.y, -mid.z);
    }

    /** What a hand has let go of hangs before it; when another thing takes its place there, it makes room. */
    private void let(float k, Matrix4f b) {
        Vector3f n = wall.transformDirection(new Vector3f(0, 0, 1)), side = wall.transformDirection(new Vector3f(1, 0, 0));
        float s = Curve.glide(k, 0, .24F);
        b.translateLocal(n.mul((trade ? -.34F : -.16F) * s)).translateLocal(side.mul(trade ? .42F * s : 0)).translateLocal(0, trade ? -.12F * s : 0, 0);
    }

    /** From the middle of the thing at a to that at b: first straight out of the wall, then over. */
    private Path path(Matrix4f a, Matrix4f b) {
        Vector3f p = new Matrix4f(a).scale(small).transformPosition(new Vector3f(mid)), q = b.transformPosition(new Vector3f(mid)), n = wall.transformDirection(new Vector3f(0, 0, 1)).normalize();
        float d = Math.max(.2F, new Vector3f(q).sub(p).dot(n));
        Vector3f c = new Vector3f(p).fma(d * .45F, n), e = new Vector3f(q).fma(-d * .25F, n);
        c.y = Curve.mix(p.y, q.y, .35F);
        return new Path(ROUND, p, c, e, q);
    }

    // ------------------------------------------------------------------------------------------------ the units and what the lattice shows
    /** The corners that a hand comes to: the end with the grip. */
    private static boolean near(int c) { return (c & 4) != 0; }

    private float[] corner(float k, int c) { Matrix4f m = new Matrix4f(); thing(k, m); return Grip.corner(m, lo, hi, c); }

    private Quaternionf turn(float k) { Matrix4f m = new Matrix4f(); thing(k, m); return m.getNormalizedRotation(new Quaternionf()); }

    /** marks: also the strokes that say what is meant; without them only the units, which are really there. */
    public void ink(Ink ink, boolean marks) {
        Quaternionf home = wall.getNormalizedRotation(new Quaternionf());
        float took = take ? HELD : GRIPPED, work = 1 - Curve.glide(after / HOME);
        for (int c = 0; c < 8; c++) {
            float[] rest = this.rest.homes(wall, c);
            float free = take ? near(c) ? NEAR : 1 : SEATED + (near(c) ? .04F : .1F);
            float t = k * ticks + after, back = (t - free * ticks) / (take ? HOME - 2 : HOME - 2 + .1F * ticks);
            if (take && trade) back = 0;
            if (back > 0) {
                float[] from = corner(free, c);
                spread(from, c, free, Curve.glide(back, 0, .12F));
                Grip.travel(ink, from, rest, home(from, rest), Curve.clamp(back), turn(free), home, 0, Curve.mix(1, .25F, Curve.glide(back)));
                continue;
            }
            float come = Curve.span(k, c * .006F, took + c * .004F);
            if (!take && trade) {      // they have just set something down here
                float[] now = corner(k, c);
                Grip.travel(ink, now, now, new Path(0, Grip.middle(now), Grip.middle(now)), 1, turn(k), turn(k), 0, 1);
            } else if (come >= 1) {
                float[] now = corner(k, c);
                for (int i = 0; i < Grip.CORNER; i++) ink.unit(now[i * 3], now[i * 3 + 1], now[i * 3 + 2], turn(k), Grip.SIZE, .8F * bump(k, took, took + .12F), 1);
            } else {
                float[] to = corner(take ? HELD : Math.max(k, .24F), c);
                Path way = home(to, rest);
                Grip.travel(ink, rest, to, turned(rest, to), come, home, turn(take ? HELD : .24F), 0, 1);
            }
        }
        if (!marks || work <= 0) return;
        if (take) {
            float done = Curve.glide(k, .8F, .97F);
            ink.corners(thing, grown(lo, -1), grown(hi, 1), Curve.span(k, 0, .06F) * (1 - done), k / .16F, .2F, 2, Ink.WHITE);      // this one is meant
            Matrix4f a = new Matrix4f(wall).mul(rest.lies(1)), b = new Matrix4f(hand);
            ink.way(path(a, b), way(k), Curve.glide(k, .05F, .34F), .6F * (1 - done), 1.3F, Ink.WHITE, 0);
            ink.corners(hand, grown(lo, -1), grown(hi, 1), .75F * Curve.glide(k, .12F, .3F) * (1 - done), k / .3F, .16F, 1.5F, Ink.WHITE);      // and there it will be
        } else {
            float done = Curve.glide(k, .7F, SEATED);
            Matrix4f a = new Matrix4f(wall).mul(rest.lies(1)).scale(small);
            ink.corners(a, grown(lo, -1), grown(hi, 1), .75F * Curve.glide(k, 0, .15F) * (1 - done), k / .2F, .2F, 1.6F, Ink.WHITE);
        }
    }

    /** A handle lies a finger outside of what it holds. */
    private static Vector3f grown(Vector3f v, int side) { return new Vector3f(v).add(side * .03F, side * .03F, side * .03F); }

    /** Before they leave, units step back from what they held. */
    private void spread(float[] places, int c, float k, float much) {
        Matrix4f m = new Matrix4f();
        thing(k, m);
        Vector3f middle = m.transformPosition(new Vector3f(mid)), d = Grip.middle(places).sub(middle);
        if (d.lengthSquared() > 1e-6F) d.normalize(.16F * much);
        for (int i = 0; i < places.length; i += 3) { places[i] += d.x; places[i + 1] += d.y; places[i + 2] += d.z; }
    }

    /** From the corners of a thing to the kick plate: down, along the floor to the wall, in. */
    private Path home(float[] from, float[] rest) {
        Vector3f a = Grip.middle(from), h = Grip.middle(rest), n = wall.transformDirection(new Vector3f(0, 0, 1)).normalize();
        Vector3f front = new Vector3f(h).fma(.5F, n), low = new Vector3f(a.x, h.y + .12F, a.z);
        if (new Vector3f(a).sub(h).dot(n) < .6F) low.set(front);      // it is right before its wall
        return new Path(.35F, a, low, front, h);
    }

    /** From the kick plate to the corners of a thing. */
    private Path turned(float[] rest, float[] to) {
        Vector3f h = Grip.middle(rest), q = Grip.middle(to), n = wall.transformDirection(new Vector3f(0, 0, 1)).normalize();
        float d = Math.max(.35F, new Vector3f(q).sub(h).dot(n));
        Vector3f front = new Vector3f(h).fma(Math.min(d, .8F), n), under = new Vector3f(q.x, h.y + .12F, q.z);
        return d > 1.2F ? new Path(.35F, h, front, under, q) : new Path(.35F, h, front, new Vector3f(front.x, q.y, front.z), q);
    }
}
