// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.advent;

/**
 * 0.1.11.463: when each part of a piece does what, in ticks from the contact of the piece. It is worked out from the needs of the
 * parts (a part never goes home before what it sits on), from the formation (which group comes first) and from the seed (which side
 * leads, how the beats fall). Nothing here is a fixed time line, and nothing is random after the seed.
 */
public final class Schedule {
    /** Leaves its group; starts for its place; stands before it; is pressed in; is home. */
    public final float[] leave, swing, stand, press, lock;
    /** Ticks a part takes to leave its group and to swing to its place. */
    public final float[] parting, swinging;
    /** From the first part that leaves (negative) to the last that is home. */
    public final float first, last;
    /** How much slower or faster than a full call this one goes. */
    public final float scale;

    private static final float BEFORE = 2F;

    public Schedule(Assembly assembly, Plan plan, int detail) { this(assembly, plan, detail, plan.formation().docked() ? new Berth(assembly, plan) : null); }

    /** berth: null for what does not come out of a bay. */
    Schedule(Assembly assembly, Plan plan, int detail, Berth berth) {
        int n = assembly.parts.size();
        leave = new float[n];
        swing = new float[n];
        stand = new float[n];
        press = new float[n];
        lock = new float[n];
        parting = new float[n];
        swinging = new float[n];
        last = plan.settle();
        scale = berth == null ? scale(plan.settle()) : Math.max(0.24F, Berth.pace(plan.tempo()));
        if (berth != null) {
            berth.tell(this);
            float early = 0;
            for (float at : leave) early = Math.min(early, at);
            first = early;
            return;
        }
        float[] rank = ranks(assembly, plan);
        float begin = Math.min(BEFORE, last * 0.3F);
        boolean together = plan.route() == Route.ECLIPSE || detail == 0;      // one point, one moment
        float early = 0;
        for (int i = 0; i < n; i++) {
            Assembly.Part p = assembly.parts.get(i);
            float at = detail == 1 ? groupRank(assembly, rank, p.group) : rank[i];
            lock[i] = together ? last : begin + (last - begin) * at;
            float heavy = plan.route() == Route.NANO ? 1.4F : p.weight;
            float pressing = (1.1F + 0.35F * heavy) * (0.45F + 0.55F * scale), waiting = (0.6F + 0.7F * heavy) * scale;
            press[i] = lock[i] - pressing;
            stand[i] = press[i] - waiting;
            swinging[i] = (together ? last * 0.9F : 9F * scale + 1.6F * heavy * scale) + 1.5F;
            swing[i] = stand[i] - swinging[i];
            parting[i] = (9F + 2F * heavy) * scale + 2F;
            leave[i] = Math.min(swing[i] - parting[i] * 0.35F, -plan.pick(40 + i) * 3F * scale - 3F * scale);
            early = Math.min(early, leave[i]);
        }
        first = early;
    }

    public static float scale(int settle) { return Math.max(0.24F, Math.min(1.2F, settle / 30F)); }

    /** The place of every part in the order of closing, 0 first and 1 last. */
    private static float[] ranks(Assembly a, Plan plan) {
        int n = a.parts.size();
        float[] r = new float[n];
        boolean leftFirst = (plan.seed() & 1) == 0;
        int beats = switch (plan.seed() >> 1 & 3) { case 0 -> 4; case 1 -> 5; case 2 -> 6; default -> 0; };   // 0: one long roll
        for (int i = 0; i < n; i++) {
            Assembly.Part p = a.parts.get(i);
            float group = groupOrder(p.pack, plan.formation(), leftFirst);
            float deep = a.depth == 0 ? 0 : p.depth / (float) a.depth;
            float at = 0.42F * group + 0.5F * deep + 0.08F * plan.pick(7 * p.group + 3);
            if (p.left() != leftFirst && (p.id.endsWith("_l") || p.id.endsWith("_r"))) at += 0.045F;
            if (p.kind == Assembly.Kind.SENSOR && p.pack.equals("visor")) at += 0.5F;       // the face closes last, and the visor closes the face
            if (p.kind == Assembly.Kind.LINING) at = -1F;
            r[i] = at;
        }
        for (int round = 0; round < n; round++) for (Assembly.Part p : a.parts) for (int need : p.need) {      // what carries it comes before it
            if (a.parts.get(need).kind != Assembly.Kind.LINING) r[need] = Math.min(r[need], r[p.index] - 0.05F);
        }
        float lo = Float.MAX_VALUE, hi = -Float.MAX_VALUE;
        for (Assembly.Part p : a.parts) if (p.kind != Assembly.Kind.LINING) {
            lo = Math.min(lo, r[p.index]);
            hi = Math.max(hi, r[p.index]);
        }
        for (Assembly.Part p : a.parts) {
            float x = p.kind == Assembly.Kind.LINING ? 0 : Curve.clamp((r[p.index] - lo) / Math.max(1e-3F, hi - lo));
            // a beat gathers what is near it: several parts strike nearly together, then there is a rest
            if (beats > 0 && x > 0 && x < 1) x = Curve.mix(x, Math.round(x * beats) / (float) beats, 0.6F);
            r[p.index] = x;
        }
        return r;
    }

    private static float groupRank(Assembly a, float[] rank, int group) {
        float sum = 0;
        int n = 0;
        for (Assembly.Part p : a.parts) if (p.group == group && p.kind != Assembly.Kind.LINING) {
            sum = Math.max(sum, rank[p.index]);
            n++;
        }
        return n == 0 ? 0 : sum;
    }

    /** 0 first, 1 last. */
    private static float groupOrder(String pack, Formation formation, boolean leftFirst) {
        boolean back = formation == Formation.INTERCEPT || formation == Formation.ESCORT;
        float side = pack.endsWith("_l") == leftFirst ? 0 : 0.1F;
        if (pack.startsWith("power")) return back ? 0 : 0.45F;
        if (pack.startsWith("core")) return back ? 0.3F : 0;
        if (pack.startsWith("breast")) return 0.5F + side;
        if (pack.startsWith("arm")) return (formation == Formation.EMERGENCY ? 0.8F : 0.7F) + side;
        if (pack.startsWith("visor")) return 0.7F;
        if (pack.startsWith("leg")) return side * 5;      // 0.1.11.469: one leg and then the other, for who stands on them
        return side;
    }
}
