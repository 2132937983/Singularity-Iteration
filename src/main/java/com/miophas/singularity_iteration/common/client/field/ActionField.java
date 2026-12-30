// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.field;

import static com.miophas.singularity_iteration.common.client.field.FieldFrame.mix;
import static com.miophas.singularity_iteration.common.client.field.FieldFrame.sat;
import static com.miophas.singularity_iteration.common.client.field.FieldFrame.shiftColor;
import static com.miophas.singularity_iteration.common.client.field.FieldFrame.smooth;

/**
 * The abilities of the quantum suit, each a piece of wave physics: a field is a standing wave in a sphere, a blink is tunnelling
 * (its light falls off along the way), a volley is one state in two places (both ends flash as one), slowed time is a wave
 * stretched until it all but stands, and falling apart is what is left of a pattern whose waves have lost each other.
 */
public final class ActionField {
    private ActionField() {}

    private static final float DISC = 1.5705F;

    // ------------------------------------------------------------------ what lasts

    /** Seconds a field takes to come together. */
    public static final float FIELD_OPEN = 0.45F;

    /**
     * The force field, held.
     *
     * @param age    seconds since it was switched on
     * @param strain 0 sound, 1 about to go: it blurs and reddens
     * @param inside its owner looks out of it
     */
    public static void field(FieldFrame f, double x, double y, double z, float radius, float coherence, float age, float strain, float seed,
                             boolean inside, int firstHit, int hits) {
        float open = smooth(0, FIELD_OPEN, age), c = coherence * (1 - 0.6F * strain), shift = -0.55F * strain;
        if (open < 1) {
            f.light(1.1F);
            f.shell(x, y, z, radius * mix(0.86F, 1, open), FieldFrame.BREAK, c, 0.8F, seed, 1 - open, inside ? 1 : 0, 0, 0);
        } else {
            float flicker = strain <= 0 ? 1 : 1 - strain * 0.35F * (0.5F + 0.5F * (float) Math.sin(age * 23));
            f.light(flicker);
            f.shell(x, y, z, radius, FieldFrame.HOLD, c, shift, seed, age, inside ? 1 : 0, firstHit, hits);
        }
    }

    /** A bubble of slowed time. @param left 1 at the start .. 0 at the end */
    public static void dilation(FieldFrame f, double x, double y, double z, float radius, float age, float left, double ground) {
        float open = 1 - (float) Math.pow(1 - sat(age / 0.6F), 3), r = radius * open;
        double eye = f.distanceTo(x, y, z);
        float inside = 1 - smooth(r - 1.2F, r + 0.6F, (float) eye);
        f.light(mix(0.75F, 0.55F, inside));
        f.shell(x, y, z, r, FieldFrame.SLOW, 1, -0.7F, 3, age, inside * 0.6F, 0, 0);
        f.light(0.95F);
        f.ground(FieldFrame.DIAL, x, ground, z, r, age, 1, -0.55F, 0, 0, 0, left);
        if (inside > 0.01F) {
            f.post.red(0.55F * inside);
            f.post.drain(0.38F * inside);
            f.post.edge(0.28F * inside);
        }
    }

    /**
     * The totality of the eclipse suit (0.1.11.447): a dark disc behind the wearer that light has to go round, so all of it stands
     * in one ring, the corona. What is left of the time closes on the ground.
     *
     * @param bx direction from the wearer to the back (unit, level) @param left 1 at the start .. 0 at the end @param own seen from inside
     */
    public static void totality(FieldFrame f, double x, double y, double z, float height, float bx, float bz, float age, float left, boolean own) {
        float open = smooth(0, 0.5F, age) * smooth(0, 0.06F, left), beat = 0.9F + 0.1F * (float) Math.sin(age * 3.1F);
        f.light(0.7F * open);
        f.ground(FieldFrame.DIAL, x, y, z, 2.6F, age, 1, 0.2F, 0, 0, 0, left);
        if (own) {
            f.post.edge(0.42F * open);
            f.post.drain(0.22F * open);
            return;
        }
        double cx = x + bx * 0.7, cy = y + height * 0.74, cz = z + bz * 0.7;
        float r = height * 0.56F * open;
        if (r < 0.02F) return;
        f.light(open);
        f.warp(FieldFrame.LENS, cx, cy, cz, r * 2.1F, bx, 0, bz, 0.6F, 1, 0.85F);
        // the corona: thin rings close to the rim, and a longer light where the matter of the suit pulls it
        float sx = -bz, sz = bx;
        for (int ring = 0; ring < 2; ring++) {
            float at = r * (1.03F + 0.08F * ring), thin = r * (0.05F - 0.02F * ring);
            FieldFrame.Strand line = f.light(open * beat * (1.9F - 0.9F * ring)).strand(FieldFrame.FILAMENT, 0.35F, 1, age * (6 - 2 * ring) + ring, 0.6F);
            int n = 72;
            for (int i = 0; i <= n; i++) {
                double a = Math.PI * 2 * i / n;
                float ray = 1 + 0.02F * (1 + ring) * (float) (Math.sin(a * 5 + age * 0.7 + ring) + 0.5 * Math.sin(a * 8 - age * 0.9));
                float c = (float) Math.cos(a) * at * ray, u = (float) Math.sin(a) * at * ray;
                line.point(cx + sx * c, cy + u, cz + sz * c, thin, 0.8F + 0.2F * (float) Math.sin(a * 3 + age), 1.0F, 0.87F, 0.68F);
            }
            line.end();
        }
        // streamers: long over the shoulders, short at the poles, as the real corona has them
        for (int i = 0; i < 14; i++) {
            double a = Math.PI * 2 * (i + 0.3 * Math.sin(i * 7.3)) / 14 + 0.05 * Math.sin(age * 0.5 + i);
            float wide = (float) Math.abs(Math.cos(a)), reach = r * (0.30F + 0.95F * wide * wide * (0.6F + 0.4F * (float) Math.sin(i * 3.7 + age * 0.8)));
            FieldFrame.Strand line = f.light(open * beat * (0.16F + 0.20F * wide)).strand(FieldFrame.FILAMENT, 1, 1, age * 3 + i, 0);
            for (int k = 0; k <= 5; k++) {
                float t = k / 5F, out = r * 1.02F + reach * t;
                double bend = a + 0.10 * t * t * Math.signum(Math.sin(a) * Math.cos(a));
                double c = Math.cos(bend) * out, u = Math.sin(bend) * out;
                line.point(cx + sx * c, cy + u, cz + sz * c, r * 0.30F * (1 - 0.75F * t), (1 - t) * (1 - t), 1.0F, 0.90F, 0.76F);
            }
            line.end();
        }
        // the last light at the edge, the diamond of the ring: it runs with the time that is left
        double a = Math.PI * (0.5 + 2 * left);
        double dx = cx + sx * Math.cos(a) * r * 1.05, dy = cy + Math.sin(a) * r * 1.05, dz = cz + sz * Math.cos(a) * r * 1.05;
        f.light(2.4F * open * beat);
        f.cone(dx, dy, dz, bx, 0, bz, r * 0.34F, DISC, 1, 0.1F, age * 20, 0);
    }

    /**
     * A gravity well (0.1.11.447). What falls in gains energy: the rings start blue at the rim and end red round the point where
     * nothing gets out.
     *
     * @param left seconds until it closes
     */
    public static void well(FieldFrame f, double x, double y, double z, float radius, float age, float left, double ground) {
        float open = smooth(0, 0.25F, age) * smooth(0, 0.3F, left);
        for (int i = 0; i < 4; i++) {
            float t = (age * 0.9F + i * 0.25F) % 1, r = radius * (1 - t) * (1 - t) + 0.5F * t;
            f.light(1.1F * open * smooth(0, 0.2F, t) * (1 - smooth(0.85F, 1, t)));
            f.shell(x, y, z, r, FieldFrame.FRONT, 1, mix(0.8F, -0.8F, smooth(0.35F, 1, t)), 0, age, 0, 0, 0);
        }
        f.light(0.9F * open);
        f.ground(FieldFrame.INWARD, x, ground, z, radius, age * 9, 1, 0.35F, 0, 0, 0, 0);
        f.light(open);
        f.warp(FieldFrame.PINCH, x, y, z, radius * 0.75F, 0, 1, 0, 0.55F * open, 1, 0);
        f.warp(FieldFrame.LENS, x, y, z, 1.5F * open, 0, 1, 0, 0.6F, 1, 0.9F);
    }

    /** The scheme of a suit changes: one ring of the standing wave runs over the body, from the soles up. */
    public static void retune(FieldMoments all, double now, Place body, float height, float shift) {
        all.add(now, 0.7F, (f, age, t) -> {
            double[] p = body.at();
            if (p == null) return;
            float h = smooth(0, 0.85F, t);
            f.light(1.3F * (1 - smooth(0.7F, 1, t)));
            f.cone(p[0], p[1] + h * height, p[2], 0, 1, 0, 0.62F * height / 1.8F, DISC, 1, shift, age * 18, 0.15F);
            f.light(0.8F * (1 - t));
            f.ground(FieldFrame.WAVE, p[0], p[1], p[2], 2.2F, t, 1, shift, 0, 0, 0, 0);
        });
    }

    /** What its owner sees while out of phase: the world goes pale and cold, and the light bends at the edge. @param weight 0..1 */
    public static void phaseView(FieldFrame f, float weight) {
        f.post.drain(0.45F * weight);
        f.post.blue(0.55F * weight);
        f.post.edge(0.30F * weight);
        f.post.aberration(0.03F * weight);
    }

    // ------------------------------------------------------------------ what happens once

    /**
     * A blink. The body narrows to a slit and is gone; along the way the light dies off as a wave in a wall does; at the other
     * end rings run together and make the body again.
     */
    public static void blink(FieldMoments all, double now, double x, double y, double z, double tx, double ty, double tz, float scale, boolean own) {
        float dx = (float) (tx - x), dy = (float) (ty - y), dz = (float) (tz - z), way = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (way < 0.01F) return;
        float nx = dx / way, ny = dy / way, nz = dz / way;
        float[] side = FieldFrame.across(nx, ny * 0.2F, nz);
        all.add(now, 0.55F, (f, age, t) -> {
            float close = smooth(0, 0.22F, age), fade = 1 - smooth(0.12F, 0.5F, age);
            for (int i = -3; i <= 3; i++) {   // the slits
                float off = i * 0.17F * (1 - close), h = 1.9F * scale * (1 - 0.35F * Math.abs(i) / 3F) * (1 + close * 0.35F);
                float[] c = shiftColor(0.55F);
                FieldFrame.Strand line = f.light(fade * (1 - Math.abs(i) * 0.2F) * 2.4F).strand(FieldFrame.THREAD, 0.3F, 1, age * 40 + i, 0.8F);
                line.point(x + side[0] * off, y, z + side[2] * off, 0.030F, 0.1F, c[0], c[1], c[2]);
                line.point(x + side[0] * off, y + h * 0.5, z + side[2] * off, 0.045F, 1, c[0], c[1], c[2]);
                line.point(x + side[0] * off, y + h, z + side[2] * off, 0.030F, 0.1F, c[0], c[1], c[2]);
                line.end();
            }
            f.light(1 - t);
            f.warp(FieldFrame.PINCH, x, y + 0.95 * scale, z, 2.1F * scale, nx, ny, nz, 0.95F * (float) Math.sin(Math.PI * sat(age / 0.32F)), 1, 0);
        });
        all.add(now, 0.60F, (f, age, t) -> {   // the way: each disc weaker than the one before
            int discs = Math.max(3, Math.min(14, Math.round(way / 0.9F)));
            float head = sat(age / 0.10F) * discs;
            for (int i = 0; i < discs; i++) {
                float at = (i + 0.5F) / discs, light = (float) Math.exp(-at * 1.7F) * sat(head - i) * (1 - smooth(0.10F + 0.3F * at, 0.28F + 0.3F * at, age));
                if (light < 0.02F) continue;
                f.light(light * 1.3F);
                f.cone(x + dx * at, y + 0.95 * scale + dy * at, z + dz * at, -nx, -ny, -nz, scale * mix(1.15F, 0.45F, at), DISC, 1, mix(0.7F, 0.1F, at), age * 30 + i, 0.12F);
            }
            f.light(1.4F * (1 - t));
            f.segment(FieldFrame.THREAD, x, y + 0.95 * scale, z, tx, ty + 0.95 * scale, tz, 0.03F, 0.03F, 1, 0.35F, age * 60);
        });
        all.add(now + 0.03, 0.75F, (f, age, t) -> {   // the arrival: in, then a small wave out
            float in = sat(age / 0.16F);
            if (in < 1) {
                f.light(1.5F * smooth(0, 0.5F, in));
                f.shell(tx, ty + 0.95 * scale, tz, scale * mix(2.6F, 0.7F, in), FieldFrame.FRONT, 1, 0.8F, 0, age, 0, 0, 0);
            } else {
                float u = sat((age - 0.16F) / 0.55F);
                f.light(1.0F * (1 - u));
                f.ground(FieldFrame.WAVE, tx, ty, tz, 3.2F * scale, u, 1, 0.4F, 0, 0, 0, 0);
                f.light(1.0F * (1 - u) * (1 - u));
                f.warp(FieldFrame.BEND, tx, ty + 0.95 * scale, tz, 3.4F * scale, nx, ny, nz, mix(0.1F, 0.9F, u), 1, 0);
            }
            if (own) f.post.pulse((float) (-0.9 * Math.exp(-age * 16) + 0.55 * Math.exp(-Math.pow((age - 0.17) / 0.06, 2))) * f.flash);
        });
    }

    /** Out of phase, or back: a disc goes through the body. @param up it leaves the world */
    public static void phaseShift(FieldMoments all, double now, Place body, float height, boolean up) {
        all.add(now, 0.5F, (f, age, t) -> {
            double[] p = body.at();
            if (p == null) return;
            float h = up ? smooth(0, 0.8F, t) : 1 - smooth(0, 0.8F, t);
            f.light(1.7F * (1 - smooth(0.6F, 1, t)));
            f.cone(p[0], p[1] + h * height, p[2], 0, up ? -1 : 1, 0, 0.9F * height / 1.8F, DISC, 1, up ? 0.8F : -0.3F, age * 24, 0.05F);
            f.light(1 - t);
            f.warp(FieldFrame.PINCH, p[0], p[1] + height * 0.5, p[2], height * 1.1F, 0, 1, 0, (up ? 0.6F : -0.5F) * (float) Math.sin(Math.PI * t), 1, 0);
        });
    }

    /** Back in phase in the middle of something: what was there is pushed out. */
    public static void phaseBlast(FieldMoments all, double now, double x, double y, double z, float radius) {
        front(all, now, x, y, z, radius, 0.5F, 1.2F, 0.7F);
    }

    /** Something went through a body out of phase: rings on both sides of it. */
    public static void phasePass(FieldMoments all, double now, double x, double y, double z, float dx, float dy, float dz) {
        all.add(now, 0.45F, (f, age, t) -> {
            for (int s = -1; s <= 1; s += 2) {
                f.light(1.1F * (1 - t));
                f.cone(x + dx * s * 0.35, y + dy * s * 0.35, z + dz * s * 0.35, dx * s, dy * s, dz * s, 0.15F + 0.8F * (float) Math.sqrt(t), DISC, 1, 0.3F, age * 30, 0.6F * t);
            }
        });
    }

    /** One state in two places: threads between the two ends, on which the same pulses run from both sides at once. */
    public static void volley(FieldMoments all, double now, double[] a, double[] b, boolean frozen) {
        float dx = (float) (b[0] - a[0]), dy = (float) (b[1] - a[1]), dz = (float) (b[2] - a[2]), way = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (way < 0.05F) return;
        float nx = dx / way, ny = dy / way, nz = dz / way, shift = frozen ? -0.5F : 0.5F;
        all.add(now, frozen ? 0.8F : 0.5F, (f, age, t) -> {
            float blink = 0.6F + 0.4F * (float) Math.cos(age * 55);   // at both ends the same moment
            for (int e = 0; e < 2; e++) {
                double[] p = e == 0 ? a : b;
                float s = e == 0 ? 1 : -1;
                f.light(1.7F * (1 - t) * blink);
                f.cone(p[0], p[1], p[2], nx * s, ny * s, nz * s, 0.25F + 0.75F * (float) Math.sqrt(t), DISC, 1, shift, age * 30, 0.05F + 0.35F * t);
            }
            float[] c = shiftColor(shift);
            FieldFrame.Strand line = f.light(2.8F * (1 - t)).strand(FieldFrame.FILAMENT, 0.3F, 1, age * 45, 0.9F);
            int n = 28;
            float run = sat(t * 1.6F) * 0.5F;
            for (int i = 0; i <= n; i++) {
                float u = (float) i / n, pulse = (float) Math.exp(-Math.pow((Math.min(u, 1 - u) - run) / 0.07, 2));
                line.point(a[0] + dx * u, a[1] + dy * u, a[2] + dz * u, 0.045F + 0.085F * pulse, 0.45F + 1.4F * pulse, c[0], c[1], c[2]);
            }
            line.end();
        });
    }

    /** The blow of a volley: the wave is in one place at last. */
    public static void volleyHit(FieldMoments all, double now, double x, double y, double z, float size) {
        all.add(now, 0.42F, (f, age, t) -> {
            float out = 1 - (1 - t) * (1 - t);
            f.light(1.6F * (1 - t));
            f.shell(x, y, z, size * mix(0.25F, 1.5F, out), FieldFrame.FRONT, 1, 0.4F, 0, age, 0, 0, 0);
            f.light(1.1F * (1 - t));
            f.warp(FieldFrame.BEND, x, y, z, size * 1.9F, 0, 1, 0, mix(0.15F, 0.9F, out), 0.8F, 0);
        });
    }

    /** A spherical front, on the ground a ring, and space bends with it: discharge, resonance, released motion. */
    public static void front(FieldMoments all, double now, double x, double y, double z, float radius, float shift, float light, float life) {
        all.add(now, life, (f, age, t) -> {
            float out = 1 - (float) Math.pow(1 - t, 2.4);
            f.light(1.5F * light * (1 - t));
            f.shell(x, y, z, mix(0.5F, radius, out), FieldFrame.FRONT, 1, shift, 0, age, 0, 0, 0);
            f.light(1.5F * light * (1 - t));
            f.ground(FieldFrame.WAVE, x, y - 0.9, z, radius, t, 1, shift, 0, 0, 0, 0);
            f.light(light * (1 - t));
            f.warp(FieldFrame.BEND, x, y, z, radius * 1.1F, 0, 1, 0, mix(0.05F, 0.92F, out), 1, 0);
        });
    }

    /** Several fronts in step: the resonance. */
    public static void resonance(FieldMoments all, double now, double x, double y, double z, float radius) {
        for (int i = 0; i < 3; i++) front(all, now + i * 0.13, x, y, z, radius * (1 - i * 0.18F), 0.6F - i * 0.25F, 1 - i * 0.28F, 0.8F);
    }

    /** The suit loses its phase: the pattern jumps off the body and falls to speckle. */
    public static void decohere(FieldMoments all, double now, Place body, float size, boolean own) {
        all.add(now, 1.1F, (f, age, t) -> {
            double[] p = body.at();
            if (p == null) return;
            f.light(1.2F * (1 - t));
            f.shell(p[0], p[1] + size * 0.5, p[2], size * mix(0.75F, 1.1F, t), FieldFrame.BREAK, 0.12F, -0.8F, 5, t, 0, 0, 0);
            f.light(0.9F * (1 - t));
            f.ground(FieldFrame.WAVE, p[0], p[1], p[2], 5, t, 0.15F, -0.8F, 0, 0, 0, 0);
            if (own) {
                f.post.drain(0.75F * (1 - t));
                f.post.pulse(-0.8F * (float) Math.exp(-age * 7) * f.flash);
            }
        });
    }

    /** And finds it again: the waves fall into step, inwards. */
    public static void recohere(FieldMoments all, double now, Place body, float size) {
        all.add(now, 0.9F, (f, age, t) -> {
            double[] p = body.at();
            if (p == null) return;
            f.light(1.1F * smooth(0, 0.3F, t) * (1 - smooth(0.7F, 1, t)));
            f.shell(p[0], p[1] + size * 0.5, p[2], size * mix(1.2F, 0.75F, smooth(0, 1, t)), FieldFrame.BREAK, mix(0.3F, 1, t), 0.8F, 5, 1 - smooth(0, 0.7F, t), 0, 0, 0);
            f.light(0.9F * (1 - t));
            f.ground(FieldFrame.INWARD, p[0], p[1], p[2], 3.4F, age * 14, t, 0.4F, 0, 0, 0, 0);
        });
    }

    /** A field goes, along its own pattern. @param hard it ran out or was broken, not switched off */
    public static void fieldEnd(FieldMoments all, double now, double x, double y, double z, float radius, float coherence, float seed, boolean hard, boolean inside) {
        all.add(now, hard ? 1.0F : 0.5F, (f, age, t) -> {
            f.light(hard ? 1.5F : 1);
            f.shell(x, y, z, radius * (hard ? 1 + 0.12F * t : 1 - 0.08F * t), FieldFrame.BREAK, coherence * (hard ? 1 - 0.7F * t : 1), hard ? -0.7F : 0, seed, t, inside ? 0.6F : 0, 0, 0);
        });
        if (hard) front(all, now, x, y, z, radius * 1.7F, -0.7F, 0.8F, 0.8F);
    }

    /** The shield points of the suit are gone, or back. */
    public static void shield(FieldMoments all, double now, Place body, float size, boolean back) {
        all.add(now, back ? 0.55F : 0.75F, (f, age, t) -> {
            double[] p = body.at();
            if (p == null) return;
            f.light(back ? 0.9F * (1 - smooth(0.6F, 1, t)) : 1.5F);
            f.shell(p[0], p[1] + size * 0.52, p[2], size * (back ? mix(0.95F, 0.72F, smooth(0, 1, t)) : 0.72F + 0.5F * t), FieldFrame.BREAK, back ? 1 : 1 - 0.7F * t, back ? 0.8F : -0.8F, 9,
                back ? 1 - smooth(0, 0.7F, t) : t, 0, 0, 0);
        });
    }

    public static void deflect(FieldMoments all, double now, double x, double y, double z, float nx, float ny, float nz, float force) {
        deflect(all, now, x, y, z, nx, ny, nz, force, 0.7F);
    }

    /** The field or the suit stops a blow: a small disc where it was. @param shift of its start: blue with much in reserve, red with little */
    public static void deflect(FieldMoments all, double now, double x, double y, double z, float nx, float ny, float nz, float force, float shift) {
        all.add(now, 0.38F, (f, age, t) -> {
            f.light((0.9F + 0.8F * force) * (1 - t));
            f.cone(x, y, z, nx, ny, nz, (0.25F + 0.75F * (float) Math.sqrt(t)) * (0.7F + 0.6F * force), DISC - 0.12F, 1, mix(shift, Math.min(-0.4F, shift), t), age * 34, 0.45F * t);
        });
    }

    /** The field holds a shot in its wall. */
    public static void caught(FieldMoments all, double now, double x, double y, double z, float nx, float ny, float nz) {
        all.add(now, 0.9F, (f, age, t) -> {
            f.light(1.1F * (1 - t));
            f.cone(x, y, z, nx, ny, nz, 0.75F - 0.55F * smooth(0, 1, t), DISC, 1, mix(0.4F, -0.8F, t), -age * 20, 0.04F);
        });
    }

    /** Motion pushed away from a place: discs that run out along it. */
    public static void push(FieldMoments all, double now, double x, double y, double z, float dx, float dy, float dz, float reach, float shift) {
        all.add(now, 0.6F, (f, age, t) -> {
            for (int i = 0; i < 4; i++) {
                float at = reach * (1 - (1 - t) * (1 - t)) * (1 - i * 0.2F);
                f.light(1.2F * (1 - t) * (1 - i * 0.2F));
                f.cone(x + dx * at, y + dy * at, z + dz * at, -dx, -dy, -dz, 0.5F + at * 0.35F, DISC - 0.2F, 1, shift, age * 24 + i, 0.2F + at * 0.18F);
            }
        });
    }

    /** Where a body is now: x, y (soles), z; null when it is gone. */
    @FunctionalInterface
    public interface Place { double[] at(); }
}
