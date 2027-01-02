// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.advent;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 0.1.11.470 (BASTION): how a suit goes on from the bay it hangs in, and back into it. Each route has one way, and all four pieces share one line of time, so the suit moves as one thing:
 *
 * <ul>
 *   <li>{@link Formation#DRAWING}: the parts take their places round the wearer as in an exploded drawing, wait, and close from the feet to the head.</li>
 *   <li>{@link Formation#HATCH}: the suit opens on its hinges, stands round the wearer and shuts: each part draws back a little and lands.</li>
 *   <li>{@link Formation#RING}: the ring of the back lies down round the feet and goes up; under it the suit is on, over it not yet. No part flies.</li>
 * </ul>
 *
 * <p>Times are counted in ticks of a {@link Tempo#FULL} call from the moment the suit is let go; {@link #pace} makes them shorter. A piece is worn when the first of its parts closes
 * ({@link #contact}), and server and client work that out alike from the plan. {@link Body#bundle} is where the suit in the bay has its feet, {@link Body#bundleTurn} where it looks.
 */
public final class Berth {
    /** The middle of the trunk of a standing body over its feet, and the height of its neck (blocks of the model). */
    private static final float CORE = 1.126F * Body.SCALE, NECK = 1.501F;
    /** When the first part of a piece closes and when its last one is home: feet, legs, chest, head. */
    private static final float[][] DRAWN = {{47, 54}, {50, 58}, {53, 66}, {63, 69}}, SHUT = {{24, 34}, {29, 47}, {38, 58}, {55, 64}}, RISEN = {{28, 40}, {33, 47}, {36, 68}, {40, 56}};
    /** The ring: it has left the back, lies at the feet, is over the head, is on the back again. */
    private static final float LAID = 18, RISE = 28, TOP = 54, BACK = 67, WIDE = 1.18F, LOW = .06F, HIGH = 2.62F;
    private static final float PLANE = 1000;

    /** DRAWING: how far out it waits (x to its own side, y, z ahead), when it leaves and when it closes (0..1). HATCH: about which place it turns (pixels), how far (degrees), where it goes, when it shuts, how long that takes (seconds). */
    private static final Map<String, float[]> PLACES = new HashMap<>(), HINGES = new HashMap<>();

    private static void both(Map<String, float[]> to, String name, int[] mirrored, float... v) {
        if (!name.endsWith("_")) { to.put(name, v); return; }
        float[] r = v.clone();
        for (int i : mirrored) r[i] = -r[i];
        to.put(name + "l", v);
        to.put(name + "r", r);
    }

    private static void place(String name, float... v) { both(PLACES, name, new int[]{0}, v); }
    private static void hinge(String name, float later, float... v) {
        both(HINGES, name, new int[]{0, 4, 5, 6}, v);
        if (name.endsWith("_")) HINGES.get(name + "r")[9] += later;      // one side after the other: two blows, not one
    }

    static {
        place("boot_", .30F, .02F, .22F, 0, 0); place("greave_", .46F, .05F, -.06F, .06F, .08F); place("knee_", .10F, .05F, .62F, .12F, .21F); place("cuisse_", .50F, .02F, .02F, .16F, .19F);
        place("belt", 0, -.02F, -.52F, .24F, .27F); place("tasset_", .34F, -.05F, .42F, .28F, .32F); place("belly", 0, -.06F, .66F, .33F, .48F); place("spine", 0, .08F, -.78F, .38F, .46F);
        place("keel", 0, .06F, .82F, .46F, .46F); place("guard_", .52F, .06F, .04F, .54F, .56F); place("gauntlet_", .58F, -.02F, .12F, .60F, .62F); place("shoulder_", .56F, .34F, -.02F, .68F, .70F);
        place("helm", 0, .62F, -.10F, .80F, .88F);

        hinge("boot_", .03F, 3, 0, 0, 0, 14, 0, .10F, 0, .05F, .02F, .30F); hinge("greave_", .05F, 4, 3, -3, 0, 62, 0, .14F, 0, -.04F, .12F, .34F);
        hinge("knee_", .05F, 2, 6, 3, -58, 0, 0, 0, 0, .12F, .38F, .26F); hinge("cuisse_", .05F, 5, 9, -3, 0, 66, 0, .16F, 0, -.04F, .28F, .36F);
        hinge("belt", 0, 0, 12, 0, 0, 0, 0, 0, -.40F, 0, .50F, .42F); hinge("tasset_", .04F, 4, 12, 0, 0, 0, 74, .10F, .04F, 0, .78F, .30F);
        hinge("keel", 0, 0, 25, -1, -98, 0, 0, 0, .52F, -.06F, .72F, .46F); hinge("spine", 0, 0, 12, -2, 0, 0, 0, 0, 0, -.08F, .72F, .46F); hinge("belly", 0, 0, 12, 3, 84, 0, 0, 0, -.02F, .18F, .84F, .36F);
        hinge("guard_", .05F, 7, 21, -2, 0, 54, 24, .24F, .02F, -.05F, .98F, .32F); hinge("gauntlet_", .05F, 7, 17, -2, 0, 58, 0, .30F, 0, -.02F, 1.10F, .34F);
        hinge("shoulder_", .06F, 5, 24, 0, 0, 0, 78, .06F, .12F, 0, 1.28F, .34F); hinge("helm", 0, 0, 23, -5, -112, 0, 0, 0, .05F, -.10F, 1.56F, .44F);
    }

    // ------------------------------------------------------------------ what server and client both know
    /** The way out of a bay for what is made this way. */
    public static Formation of(Route route) {
        return switch (route) { case NANO -> Formation.HATCH; case ECLIPSE -> Formation.RING; default -> Formation.DRAWING; };
    }

    /** The share of the time of a full call that this one takes. */
    public static float pace(Tempo tempo) {
        return switch (tempo) { case FULL -> 1; case STANDARD -> .6F; case QUICK -> .46F; default -> .34F; };
    }

    private static float[] window(Formation f, int piece) { return (f == Formation.HATCH ? SHUT : f == Formation.RING ? RISEN : DRAWN)[Math.min(piece, Formation.HEAD)]; }

    /** Ticks from the moment the suit is let go until {@code piece} (a number of {@link Formation}) is worn. What comes into a hand comes with the helmet. */
    public static int contact(Formation f, Tempo tempo, int piece) { return Math.max(1, Math.round(window(f, piece)[0] * pace(tempo))); }

    /** Ticks after that until the last part of the piece is home. */
    public static int settle(Formation f, Tempo tempo, int piece) { float[] w = window(f, piece); return Math.max(2, (int) Math.ceil((w[1] - w[0]) * pace(tempo))); }

    /** Ticks of the whole of it. */
    public static int whole(Formation f, Tempo tempo) { return Math.max(4, Math.round((f == Formation.RING ? RISEN[Formation.CHEST][1] : window(f, Formation.HEAD)[1]) * pace(tempo))); }

    /** Ticks that {@code piece} is on its way back into the bay. What was worn last goes first: it waits {@link #whole} less this. */
    public static int back(Formation f, Tempo tempo, int piece) { return Math.max(2, Math.round(window(f, piece)[1] * pace(tempo))); }

    /** A piece turns back {@code age} ticks after it was let go: how many ticks of {@link #back} in the tempo {@code to} are behind it already, because it never went that far. */
    public static int behind(Formation f, Tempo tempo, Tempo to, int piece, float age) { return Math.max(0, Math.round((window(f, piece)[1] - Math.max(0, age) / pace(tempo)) * pace(to))); }

    /** Which piece this is, from where it lies on the body: boots, leggings, chestplate or helmet. */
    static int piece(Assembly a) {
        float y = a.middle[1];
        return y < -.5F ? Formation.HEAD : y < 10 ? Formation.CHEST : y < 17 ? Formation.LEGS : Formation.FEET;
    }

    // ------------------------------------------------------------------ one piece
    private final Assembly assembly;
    private final Formation formation;
    private final float pace, begin, end, last;
    private final float[][] entry;
    /** DRAWING: what each part keeps to on its way: the outermost one it hangs on. */
    private final Assembly.Part[] on;
    /** DRAWING: how far round the body each part goes, as long as it is on its way, else NaN. A wearer that turns changes it little by little and never the side. */
    private final float[] round;
    /** Of each part, in ticks of a full call: it leaves, it waits at its place, it draws back, it is thrown, it is home. */
    private final float[] go, there, draw, press, lock;
    /** RING: the number of a part in the ring, -1: none; and the middle of the ring, pixels round the joint. */
    private final int[] ring;
    private final Vector3f hub = new Vector3f();

    Berth(Assembly assembly, Plan plan) { this(assembly, plan, piece(assembly)); }

    Berth(Assembly assembly, Plan plan, int piece) {
        this.assembly = assembly;
        formation = plan.formation();
        pace = pace(plan.tempo());
        float[] w = window(formation, piece);
        begin = w[0];
        end = w[1];
        last = plan.settle();
        int n = assembly.parts.size();
        entry = new float[n][];
        ring = new int[n];
        on = new Assembly.Part[n];
        round = new float[n];
        Arrays.fill(round, Float.NaN);
        Map<String, Assembly.Part> names = new HashMap<>();
        for (Assembly.Part p : assembly.parts) names.put(p.id, p);
        go = new float[n];
        there = new float[n];
        draw = new float[n];
        press = new float[n];
        lock = new float[n];
        for (Assembly.Part p : assembly.parts) {
            int i = p.index;
            ring[i] = -1;
            on[i] = p;
            for (String s : p.line) if (names.containsKey(s)) on[i] = names.get(s);
            for (String s : p.line) {
                if (s.startsWith("ring") && s.length() == 6) ring[i] = Integer.parseInt(s.substring(4));
                if (s.equals("hub") && s == p.line[0]) hub.set(p.middle[0], p.middle[1], p.middle[2]);
            }
            switch (formation) {
                case HATCH -> shut(p);
                case RING -> rise(p);
                default -> drawn(p);
            }
            if (p.kind == Assembly.Kind.LINING && formation != Formation.RING) { lock[i] = begin + (end - begin) * .5F; press[i] = lock[i] - 1; draw[i] = begin; go[i] = begin - 4; there[i] = begin - 2; }
            lock[i] = Math.max(begin + .5F, Math.min(end, lock[i]));
            press[i] = Math.min(press[i], lock[i] - .4F);
            draw[i] = Math.min(draw[i], press[i]);
            there[i] = Math.min(there[i], draw[i] - .2F);
            go[i] = Math.min(go[i], there[i] - .5F);
        }
    }

    private float[] find(Map<String, float[]> in, Assembly.Part p) {
        for (String s : p.line) { float[] v = in.get(s); if (v != null) return v; }
        return null;
    }

    /** Height over the feet in blocks of the model, and how far it reaches up and down. */
    private float height(Assembly.Part p) { return NECK - at(p, 1) / 16; }
    private float at(Assembly.Part p, int axis) { assembly.rest(p, r3); return r3[axis] + assembly.middle[axis]; }

    private void drawn(Assembly.Part p) {
        float[] v = find(PLACES, p);
        int i = p.index;
        if (v == null) {      // no drawing was made of it: outwards, and by its height
            p = on[i];
            float u = Curve.clamp(height(p) / 1.9F), x = at(p, 0), side = p.left() ? 1 : p.id.endsWith("_r") ? -1 : 0;
            v = p.ring ? new float[]{side * .5F, 0, side == 0 ? .6F : 0, 0, 0} : new float[]{p.axis[0] * .5F, -p.axis[1] * .5F, -p.axis[2] * .6F, 0, 0};
            if (v[0] == 0 && v[1] == 0 && v[2] == 0) v[x < 0 ? 0 : 2] = x < 0 ? -.5F : .5F;
            v[3] = u * .8F;
            v[4] = u * .88F;
        }
        entry[i] = v;
        go[i] = 9 + v[3] * 25;
        there[i] = go[i] + 12.4F;
        press[i] = 47 + v[4] * 20;
        draw[i] = press[i] - 2;
        lock[i] = press[i] + 3;
    }

    private static final float[] STILL = new float[11];

    private void shut(Assembly.Part p) {
        float[] v = find(HINGES, p);
        int i = p.index;
        entry[i] = v == null ? STILL : v;
        go[i] = 5;
        there[i] = 22;
        draw[i] = v == null ? begin : 24 + v[9] * 20;
        float l = v == null ? 2 : v[10] * 20;
        press[i] = draw[i] + l * .16F;
        lock[i] = draw[i] + l * .8F;
    }

    private void rise(Assembly.Part p) {
        int i = p.index;
        entry[i] = STILL;
        if (ring[i] >= 0) { go[i] = 0; there[i] = LAID; draw[i] = TOP + 1; press[i] = BACK - 1; lock[i] = BACK + 1; return; }
        float y = height(p), h = (Math.abs(p.reach[1]) + .5F) / 16;
        draw[i] = passes(y - h);
        lock[i] = Math.max(draw[i] + 1, passes(y + h)) + 2;
        press[i] = lock[i] - 1;
        there[i] = draw[i] - 2;
        go[i] = draw[i] - 5;
    }

    /** Where the ring is, in blocks of the model over the feet; before it rises it comes down from over the head. */
    private static float plane(float g) { return g < RISE ? Curve.mix(2.9F, LOW, Curve.glide(g, LAID - 2, RISE)) : Curve.mix(LOW, HIGH, Curve.glide(g, RISE, TOP)); }

    private static float passes(float y) {
        float a = RISE, b = TOP;
        for (int i = 0; i < 20; i++) { float m = (a + b) / 2; if (plane(m) < y) a = m; else b = m; }
        return a;
    }

    /** From ticks of a full call to ticks from the contact of this piece, and back. After the contact the time is what the plan gives it. */
    float local(float g) { return g <= begin ? (g - begin) * pace : (g - begin) / (end - begin) * last; }
    private float full(float t) { return t <= 0 ? begin + t / pace : begin + t / last * (end - begin); }

    /** What the others need to know of it: see {@link Schedule}. */
    void tell(Schedule s) {
        for (int i = 0; i < go.length; i++) {
            s.leave[i] = local(go[i]);
            s.swing[i] = local(there[i]);
            s.stand[i] = local(draw[i]);
            s.press[i] = local(press[i]);
            s.lock[i] = Math.min(last, local(lock[i]));
            s.parting[i] = s.swing[i] - s.leave[i];
            s.swinging[i] = s.lock[i] - s.stand[i];
        }
    }

    /** The moment {@code u} (0..1) of the way back: the same way, from its end. */
    float leaving(float u) { return local(end * (1 - Curve.clamp(u))); }

    /** It is not pressed in: it is there as far as the ring has passed it, or it grows. */
    boolean grows(Assembly.Part p) { return p.kind == Assembly.Kind.LINING || formation == Formation.RING && ring[p.index] < 0; }

    // ------------------------------------------------------------------ where everything is
    private final float[] r3 = new float[3];
    private final Vector3f rest = new Vector3f(), local = new Vector3f(), off = new Vector3f(), v = new Vector3f(), w = new Vector3f();
    private final Quaternionf back = new Quaternionf(), own = new Quaternionf(), turn = new Quaternionf();
    private final Matrix4f m = new Matrix4f();

    /** The part {@code p} before it is home. dock, seat: where it belongs on the body; near, far: how far what grows is from what it grows from. */
    void place(Assembly.Part p, float t, Body b, Vector3f dock, Quaternionf seat, float near, float far, Choreography.Place out) {
        int i = p.index;
        float g = full(t);
        rest.set(at(p, 0) / 16, height(p), -at(p, 2) / 16).mul(Body.SCALE);
        out.turn.set(b.bundleTurn);
        out.pos.set(rest).rotate(b.bundleTurn).add(b.bundle);
        if (p.kind == Assembly.Kind.LINING && formation != Formation.RING) {      // the suit is let go: what was between its parts draws back, and is there again under the first that close
            boolean away = g < begin;
            float u = away ? 1 - Curve.glide(g, 0, 8) : Curve.glide(g, begin, lock[i]);
            if (!away) { out.pos.set(dock); out.turn.set(seat); }
            if (u < 1) out.front = Curve.mix(near, far, u);
            out.there = u > 0;
            return;
        }
        if (g <= 0) return;
        back.set(b.stage).conjugate();
        switch (formation) {
            case HATCH -> hatch(i, g, b, dock, seat, out);
            case RING -> ring(p, g, b, dock, seat, out);
            default -> drawing(p, g, b, dock, seat, out);
        }
    }

    /** DRAWING: the place where {@code p} waits before it closes, until it is there. How clearly it shows, 0..1; 0: it has none, or hangs on another part. */
    float station(Assembly.Part p, float t, Body b, Vector3f dock, Vector3f out) {
        int i = p.index;
        float g = full(t);
        if (formation != Formation.DRAWING || on[i] != p || p.kind == Assembly.Kind.LINING || g <= 2 || g >= there[i]) return 0;
        out.set(entry[i][0], entry[i][1], entry[i][2]).rotate(b.stage).add(dock);
        return Math.min(Curve.span(g, 2, 7), Curve.span(there[i] - g, 0, 3));
    }

    /** Away at once, and a brake at the end. */
    private static float dart(float u) {
        if (u < .62F) return .731F * (float) Math.pow(Math.max(0, u) / .62F, 1.8);
        float k = 1 - Math.min(1, (u - .62F) / .38F);
        return .731F + .269F * (1 - k * k * k);
    }

    private void drawing(Assembly.Part p, float g, Body b, Vector3f dock, Quaternionf seat, Choreography.Place out) {
        int i = p.index;
        float[] e = entry[i];
        off.set(e[0], e[1], e[2]);
        float loose = .16F * Curve.glide(g, e[3] * 3, e[3] * 3 + 6), lift = .22F * Curve.glide(g, 0, 9), k = dart(Curve.span(g, go[i], there[i]));
        if (k < 1) {
            // it leaves the suit, goes round the body and not through it, and stops before its place; what hangs on it goes with it
            Assembly.Part q = on[i];
            b.of(q).transformPosition(q.middle[0] / 16, q.middle[1] / 16, q.middle[2] / 16, w);
            turn.set(seat).conjugate();
            own.set(b.bundleTurn).slerp(seat, Curve.glide(k));
            local.set(dock).sub(w).rotate(turn);      // from the one it hangs on to itself: on the body, and in the bay
            v.set(at(q, 0) / 16, height(q), -at(q, 2) / 16).mul(Body.SCALE);
            rest.sub(v).lerp(local, k).rotate(own);
            local.set(w).sub(b.core).rotate(back).add(off);
            v.add(w.set(off).mul(loose)).add(0, lift, 0).rotate(b.bundleTurn).add(b.bundle).sub(b.core).rotate(back);
            float a0 = (float) Math.atan2(v.x, v.z), a1 = (float) Math.atan2(local.x, local.z), r1 = (float) Math.hypot(local.x, local.z);
            float side = e[0] != 0 ? Math.signum(e[0]) : e[3] < .4F ? -1 : 1, d;
            if (Float.isNaN(round[i])) {      // its own side, if that is not much the longer way
                d = Curve.turn(a0, a1);
                if (d * side < 0 && 6.2831855F + d * side < (e[0] != 0 ? 3.8F : 3.2F)) d += 6.2831855F * side;
            } else d = round[i] + Curve.turn(round[i], a1 - a0);
            round[i] = k > 0 ? d : Float.NaN;
            float r = Curve.mix((float) Math.hypot(v.x, v.z), r1, k) + 2.4F * Math.min(1, Math.abs(d) / 3.1415927F) * Math.min(1, r1 * 3) * k * (1 - k), a = a0 + d * Curve.mix(k, Curve.glide(k), .3F);
            out.pos.set((float) Math.sin(a) * r, Curve.mix(v.y, local.y, k), (float) Math.cos(a) * r).rotate(b.stage).add(b.core).add(rest);
            out.turn.set(own);
        } else {
            round[i] = Float.NaN;
            float u = Curve.span(g, press[i], lock[i]), far = (1 + .10F * Curve.glide(g, draw[i], press[i])) * (1 - u * u * (.3F + .7F * u));
            out.pos.set(off).mul(far).rotate(b.stage).add(dock);
            out.turn.set(seat);
        }
        ground(out, b, dock);
    }

    /** A heavy thing on a hinge: it draws back a little, gathers speed and lands. */
    private static float drop(float x) { return x <= 0 ? 0 : x < .2F ? -.05F * Curve.glide(x / .2F) : Math.min(1, -.05F + 1.05F * (float) Math.pow((x - .2F) / .8F, 2.3)); }

    private void hatch(int i, float g, Body b, Vector3f dock, Quaternionf seat, Choreography.Place out) {
        float[] e = entry[i];
        float open = Curve.glide(g, 0, 15) * (1 - drop(Curve.span(g, draw[i], lock[i]))), k = Curve.glide(g, go[i], there[i]), px = Body.SCALE / 16, rad = (float) Math.PI / 180;
        // all of it is one machine: it opens where it hangs, comes round the wearer open, and every part keeps to its hinge
        local.set(dock).sub(b.core).rotate(back).add(0, CORE, 0);
        own.set(back).mul(seat);
        rest.lerp(local, k);
        m.translation(e[6] * open + e[0] * px, e[7] * open + e[1] * px, e[8] * open + e[2] * px).rotateXYZ(e[3] * rad * open, e[4] * rad * open, e[5] * rad * open).translate(-e[0] * px, -e[1] * px, -e[2] * px);
        m.transformPosition(rest);
        turn.identity().slerp(own, k);
        v.set(0, -CORE, 0).rotate(b.stage).add(b.core);      // the feet of who stands upright in this trunk
        out.turn.set(b.bundleTurn).slerp(b.stage, k);
        out.pos.set(rest).rotate(out.turn).add(w.set(b.bundle).lerp(v, k));
        out.turn.mul(m.getNormalizedRotation(own)).mul(turn);
        ground(out, b, dock);
    }

    private void ring(Assembly.Part p, float g, Body b, Vector3f dock, Quaternionf seat, Choreography.Place out) {
        int i = p.index, n = ring[i];
        float y = plane(g) * Body.SCALE;
        if (n < 0) {
            if (g < draw[i]) return;      // it hangs in the bay until the ring comes by its height
            out.pos.set(dock);
            out.turn.set(seat);
            b.of(p).invert(m).transformDirection(v.set(0, 1, 0)).normalize();      // upwards, as the part has it
            out.source.set(p.middle[0], p.middle[1], p.middle[2]).fma(-PLANE, v);
            out.front = PLANE + (y - dock.y) * 16 / Body.SCALE;
            return;
        }
        float lay = Curve.glide(g, 0, LAID), home = Curve.glide(g, TOP + 1, BACK), k = Curve.glide(lay * 1.5F - n / 32F) * (1 - Curve.glide(home * 1.4F - (15 - n) / 40F)), px = Body.SCALE / 16;
        boolean before = g < TOP;
        // round the middle of the ring: along its radius, flat, and turning
        v.set(p.middle[0] - hub.x, -(p.middle[1] - hub.y), -(p.middle[2] - hub.z)).mul(px);
        float far = Math.max(1e-3F, (float) Math.hypot(v.x, v.y)), more = (WIDE * Body.SCALE - far) * k / far;
        own.set(before ? b.bundleTurn : seat).slerp(b.stage, k).rotateY(g * .04F * lay * (1 - home) * k).rotateX(1.5707964F * k);
        if (before) out.pos.sub(w.set(v).rotate(b.bundleTurn)); else out.pos.set(dock).sub(w.set(v).rotate(seat));
        v.add(v.x * more, v.y * more, 0).rotate(own);
        out.pos.lerp(w.set(b.core.x, y, b.core.z), k).add(v);
        out.turn.set(own);
    }

    /** It skims over the ground and does not go into it. */
    private static void ground(Choreography.Place out, Body b, Vector3f dock) {
        float low = Math.min(dock.y, b.floor + .09F), over = out.pos.y - low;
        if (over < .1F && low > -1e6F) out.pos.y = low + (over > -.1F ? (over + .1F) * (over + .1F) / .4F : 0);
    }
}
