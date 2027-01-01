// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armament;

import java.util.ArrayDeque;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** 0.1.12 prototype (FORGE): what a blade leaves in the air. A loose blade of light leaves light; one whose energy is held to a line leaves a cut, black with a fine rim. */
final class Edge {
    private static final int TRAIL = 14, CUT = 20;
    private static final float[] NEAR = {0, .05F, .13F, .25F, .42F}, FAINT = {.75F, .42F, .24F, .13F, .06F};
    /** Where the edge was in the last moments of a blow: tip and root. */
    private final ArrayDeque<Vector3f[]> was = new ArrayDeque<>();
    private float since;

    void clear() { was.clear(); }

    /** on: the blow is on its way, neither drawn back nor swinging out. */
    void step(float dt, boolean on, Vector3f tip, Vector3f palm, boolean held) {
        since += dt;
        if (since <= .006F) return;
        since = 0;
        if (on && tip != null) was.addLast(new Vector3f[]{tip, new Vector3f(palm).lerp(tip, .45F)}); else if (!was.isEmpty()) was.removeFirst();
        while (was.size() > (held ? CUT : TRAIL)) was.removeFirst();
    }

    /** As thin as the edge, and round: a blow turns more in one picture than a straight line can show. held: 0 light, 1 the black cut. */
    void draw(Actor.Painter to, int colour, float held) {
        Vector3f[][] e = was.toArray(new Vector3f[0][]);
        if (held > .5F) { row(to, e, .10F, 2.5F, 0, 1); row(to, e, .03F, 1.9F, 0, 1); row(to, e, -.035F, .5F, 0xDDE6FF, .95F); row(to, e, .17F, .4F, 0xDDE6FF, .55F); return; }
        for (int i = 0; i < NEAR.length; i++) row(to, e, NEAR[i], 1.3F, colour, FAINT[i]);
    }

    private static void row(Actor.Painter to, Vector3f[][] e, float in, float width, int colour, float strength) {
        for (int i = 0; i + 1 < e.length; i++) {
            Vector3f p0 = at(e[Math.max(0, i - 1)], in), p1 = at(e[i], in), p2 = at(e[i + 1], in), p3 = at(e[Math.min(e.length - 1, i + 2)], in), last = p1;
            for (int j = 1; j <= 6; j++) {
                float t = j / 6F, k = (i + t) / e.length;
                Vector3f now = new Vector3f(round(p0.x, p1.x, p2.x, p3.x, t), round(p0.y, p1.y, p2.y, p3.y, t), round(p0.z, p1.z, p2.z, p3.z, t));
                to.ray(last, now, width * k, colour, strength * k * k);
                last = now;
            }
        }
    }

    private static Vector3f at(Vector3f[] e, float in) { return new Vector3f(e[0]).lerp(e[1], in); }

    private static float round(float a, float b, float c, float d, float t) { return .5F * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t * t * t); }

    /** The light round the line goes into it. u: 0..1. */
    static void gather(Actor.Painter to, Matrix4f item, Vector3f root, Vector3f tip, float u) {
        if (u <= 0 || u >= 1) return;
        for (int i = 0; i < 40; i++) {
            float s = (i * .618F) % 1, late = (i * i * .137F) % .35F, k = Math.max(0, Math.min(1, (u - late) / .6F)), a = i * i * 1.7F + i;
            if (k <= 0 || k >= 1) continue;
            float far = 13 * (1 - k * k), end = far + 5.5F * k;
            Vector3f on = new Vector3f(root).lerp(tip, s), out = new Vector3f((float) Math.cos(a), 0, (float) Math.sin(a));
            to.ray(item.transformPosition(new Vector3f(on).fma(far, out)), item.transformPosition(new Vector3f(on).fma(end, out)), .8F, 0x9AEEFF, .35F + .65F * k);
        }
    }

    /** What holds a machine that nothing touches: lines of the field from a pole to its two edges, and something that runs along them. */
    static void field(Actor.Painter to, Vector3f pole, Vector3f out, Vector3f[] ends, float time, float strength) {
        for (int n = 0; n < ends.length; n++) {
            Vector3f mid = new Vector3f(pole).lerp(ends[n], .5F).fma(3.5F + n % 2 * 2, out), last = pole;
            for (int i = 1; i <= 10; i++) {
                float t = i / 10F, s = 1 - t, run = (time * 1.9F + n * .29F) % 1, glow = Math.max(0, 1 - Math.abs(t - run) * 5);
                Vector3f now = new Vector3f(pole).mul(s * s).fma(2 * s * t, mid).fma(t * t, ends[n]);
                to.ray(last, now, .42F + .4F * glow, 0xFFC14D, strength * (.5F + .5F * glow));
                last = now;
            }
        }
    }
}
