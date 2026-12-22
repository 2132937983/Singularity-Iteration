// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.field;

import static com.miophas.singularity_iteration.common.client.field.FieldFrame.mix;
import static com.miophas.singularity_iteration.common.client.field.FieldFrame.sat;
import static com.miophas.singularity_iteration.common.client.field.FieldFrame.shiftColor;
import static com.miophas.singularity_iteration.common.client.field.FieldFrame.smooth;

/**
 * The light of maneuver flight. Every stage is one piece of wave physics, and each looks like itself without a word on the screen:
 *
 * <ul>
 *   <li><b>Hover</b>: a standing wave between the soles and the ground. The number of its discs is the height.
 *   <li><b>Cruise</b>: two hands, two coherent sources: the wake is their diffraction orders, a fan of threads.
 *   <li><b>Phase breach</b>: Cherenkov light. The half angle of the cone is asin(1 / index): a disc at the barrier, a spear beyond.
 *   <li><b>Slipstream</b>: a metric bubble. The cone folds in, the threads run together into one, everything falls quiet, and
 *       a scar of bent space is left behind.
 *   <li><b>Brake</b>: the waves ahead pile up and redden.
 *   <li><b>Graviton core</b>: no wake and no cone at all; light is drawn in.
 * </ul>
 */
public final class FlightField {
    private FlightField() {}

    /** Seconds the threads and the scar can be seen. */
    public static final float WAKE_SECONDS = 2.6F, SCAR_SECONDS = 4.0F;
    /** Orders to each side of the middle thread, and their light: the envelope of the single slit. */
    private static final int ORDERS = 3;
    private static final float[] ORDER_LIGHT = {1.0F, 0.72F, 0.40F, 0.20F};

    /** Half angle of the Cherenkov cone, radians: 90 degrees at the barrier. */
    public static float coneAngle(float index) { return (float) Math.asin(1 / Math.max(1, index)); }

    /** Way between two orders, that far behind the flyer. */
    static float spacing(float behind) { return 0.105F * (float) Math.pow(Math.max(0, behind), 0.64); }

    public static void show(FieldFrame f, FlightLook s, double now) {
        double far = f.distanceTo(s.x, s.y, s.z);
        if (far > 420) return;
        if (s.wake != null) {
            if (!s.graviton) threads(f, s, now, far);
            scar(f, s, now);
        }
        if (s.present > 0.01F) {
            hover(f, s);
            if (s.graviton) graviton(f, s, now);
            else {
                cone(f, s, now);
                brake(f, s, now);
            }
            bubble(f, s);
            skim(f, s, now);
        }
        if (s.own) view(f, s);
    }

    // ------------------------------------------------------------------ hover

    private static void hover(FieldFrame f, FlightLook s) {
        float h = s.hover * s.present;
        if (h < 0.02F) return;
        float height = s.height(), near = 1 - smooth(4.5F, 9F, height);
        float drop = height < 5.5F ? height : mix(2.6F, 5.5F, near), wave = 0.62F;
        float light = h * mix(0.35F, 1, near) * (s.ownEyes ? 0.7F : 1);
        float c = s.coherence * mix(0.55F, 1, near);
        if (height > 0.06F) {
            f.light(light * 0.95F);
            f.column(s.solesX, s.solesY + 0.02, s.solesZ, 0.40F, drop, wave, f.time * 3, c, -s.vx * 2.4F, -s.vz * 2.4F,
                s.graviton ? -0.45F : 0.25F, s.graviton);
        }
        if (near > 0.01F && !s.graviton) {
            f.light(light * near * 0.85F);
            f.ground(FieldFrame.PAIR, s.solesX, s.ground, s.solesZ, 2.6F + height * 0.35F, f.time * 5, c, 0.15F, s.rightX * 0.42F, 0, s.rightZ * 0.42F, 1.1F + height * 0.15F);
        }
    }

    // ------------------------------------------------------------------ the wake

    /** Light of the wake that far behind the flyer and that long after it passed. */
    private static float fade(float behind, float age) {
        return smooth(0.9F, 3.2F, behind) * (float) Math.exp(-age * 1.15F) * (1 - smooth(WAKE_SECONDS * 0.6F, WAKE_SECONDS, age));
    }

    private static void threads(FieldFrame f, FlightLook s, double now, double far) {
        Wake w = s.wake;
        if (w.isDark(now, WAKE_SECONDS)) return;
        if (far < 96) sheet(f, s, now);
        int orders = far > 120 ? 1 : far > 48 ? 2 : ORDERS, step = far > 160 ? 3 : far > 64 ? 2 : 1;
        float blur = 1 - s.coherence;
        for (int m = -orders; m <= orders; m++) {
            int side = Math.abs(m);
            FieldFrame.Strand line = f.light(1.0F).strand(FieldFrame.FILAMENT, 0.35F, s.coherence, f.time * 7 + m * 2.1F, 0.8F);
            float behind = 0;
            double px = s.x, py = s.y, pz = s.z;
            int leg = w.leg[w.at(0)];
            for (int back = 0; back < w.count(); back += back < 10 ? 1 : step) {
                // the newest entry is the end of this tick, a little ahead of the drawn flyer: the first point is the flyer itself
                int i = w.at(back);
                boolean self = back == 0;
                double x = self ? s.x : w.x[i], y = self ? s.y : w.y[i], z = self ? s.z : w.z[i];
                float rx = self ? s.rightX : w.rx[i], ry = self ? s.rightY : w.ry[i], rz = self ? s.rightZ : w.rz[i];
                float age = self ? 0 : (float) (now - w.time[i]);
                if (age > WAKE_SECONDS) break;
                if (w.leg[i] == leg) behind += (float) Math.sqrt((x - px) * (x - px) + (y - py) * (y - py) + (z - pz) * (z - pz));
                else {
                    leg = w.leg[i];
                    line.end();
                    line = f.strand(FieldFrame.FILAMENT, 0.35F, s.coherence, f.time * 7 + m * 2.1F, 0.8F);
                }
                px = x;
                py = y;
                pz = z;
                float slip = w.slip[i], index = w.index[i];
                // from the hands: at first the threads lie between them, then the orders spread
                float open = smooth(0, 7, behind), across = mix(m * 0.42F / ORDERS, m * spacing(behind), open) * (1 - slip);
                float wander = blur * 0.5F * open * (float) Math.sin(behind * 1.7F + m * 5.1F + age * 6) * (0.5F + side * 0.3F);
                float light = ORDER_LIGHT[side] * w.light[i] * smooth(0.9F, 3.2F, behind) * (float) Math.exp(-age * (1.15F + side * 0.55F))
                    * (1 - smooth(WAKE_SECONDS * 0.6F, WAKE_SECONDS, age)) * (0.62F + 0.75F * smooth(0.9F, 1.15F, index));
                if (side > 0) light *= 1 - slip;
                light *= 1 - 0.55F * blur;
                double ex = x + rx * (across + wander), ey = y + ry * (across + wander) + wander * 0.4F, ez = z + rz * (across + wander);
                light *= smooth(0.7F, 3.0F, (float) f.distanceTo(ex, ey, ez));   // it never covers the view of the chase camera
                float[] c = shiftColor(mix(0.55F + 0.25F * smooth(0.95F, 1.2F, index), -0.55F, smooth(0.15F, 2.0F, age)));
                line.point(ex, ey, ez, 0.024F + 0.016F * (ORDERS - side) / ORDERS + age * (0.016F + 0.05F * blur) + 0.016F * slip, light * 2.6F, c[0], c[1], c[2]);
            }
            line.end();
        }
    }

    /** The same pattern as a sheet, pale: it shows the wake as one surface when the flyer banks. */
    private static void sheet(FieldFrame f, FlightLook s, double now) {
        Wake w = s.wake;
        FieldFrame.Ribbon sheet = f.light(0.55F).ribbon(s.coherence, f.time * 9, 0.5F);
        float behind = 0;
        double px = s.x, py = s.y, pz = s.z;
        int leg = w.leg[w.at(0)];
        for (int back = 1; back < w.count(); back++) {
            int i = w.at(back);
            float age = (float) (now - w.time[i]);
            if (age > WAKE_SECONDS) break;
            if (w.leg[i] == leg) behind += (float) Math.sqrt((w.x[i] - px) * (w.x[i] - px) + (w.y[i] - py) * (w.y[i] - py) + (w.z[i] - pz) * (w.z[i] - pz));
            else {
                leg = w.leg[i];
                sheet = f.ribbon(s.coherence, f.time * 9, 0.5F);
            }
            px = w.x[i];
            py = w.y[i];
            pz = w.z[i];
            float half = FieldFrame.RIBBON_ORDERS * mix(0.14F, spacing(behind), smooth(0, 7, behind)) * (1 - 0.94F * w.slip[i]);
            float light = fade(behind, age) * w.light[i] * (1 - w.slip[i]) * smooth(1.0F, 4.5F, (float) f.distanceTo(px, py, pz));
            float[] c = shiftColor(mix(0.8F, -0.5F, smooth(0.1F, 1.8F, age)));
            sheet.point(px, py, pz, w.rx[i] * half, w.ry[i] * half, w.rz[i] * half, light, c[0], c[1], c[2]);
        }
    }

    private static void scar(FieldFrame f, FlightLook s, double now) {
        Wake w = s.wake;
        if (w.isDark(now, SCAR_SECONDS)) return;
        FieldFrame.Strand line = f.light(1).scar();
        int leg = w.leg[w.at(0)];
        for (int back = 1; back < w.count(); back++) {
            int i = w.at(back);
            if (w.leg[i] != leg) {
                leg = w.leg[i];
                line.end();
                line = f.scar();
            }
            float age = (float) (now - w.time[i]), light = w.slip[i] * w.light[i] * (1 - smooth(0.5F, SCAR_SECONDS, age));
            line.point(w.x[i], w.y[i], w.z[i], 0.55F + age * 0.16F, light * smooth(1.5F, 5, (float) f.distanceTo(w.x[i], w.y[i], w.z[i])));
        }
        line.end();
    }

    // ------------------------------------------------------------------ the barrier

    private static void cone(FieldFrame f, FlightLook s, double now) {
        float light = s.breach * (1 - 0.92F * s.slip) * (1 - 0.6F * s.brake) * s.present;
        if (light < 0.02F || s.speed < 0.1F) return;
        // it starts as the flat disc of the barrier and folds back, a little too far at first
        float fold = smooth(0, 0.42F, s.sinceBreach), over = (float) Math.exp(-s.sinceBreach * 5) * (float) Math.sin(s.sinceBreach * 14) * 0.16F;
        float angle = mix(1.5705F, coneAngle(s.index) - 0.10F * s.slip, fold) - over * fold;
        float dx = s.vx / s.speed, dy = s.vy / s.speed, dz = s.vz / s.speed;
        float length = (s.own ? 4.2F : 6.5F) + 1.4F * sat(s.index - 1) + 1.6F * (1 - fold), ahead = s.ownEyes ? 4.6F : 1.35F;
        f.light(light * (s.ownEyes ? 0.8F : 1.0F));
        f.cone(s.x + dx * ahead, s.y + dy * ahead, s.z + dz * ahead, -dx, -dy, -dz, length + (s.ownEyes ? 5 : 0), angle, s.coherence, 0.75F, f.time * 16,
            s.ownEyes ? 2.4F : 0.9F);
    }

    private static void bubble(FieldFrame f, FlightLook s) {
        float gather = s.gather * (1 - s.breach);
        if (gather > 0.02F && !s.ownEyes) {   // the held breath: space draws in round the flyer
            f.light(gather * 0.8F);
            f.warp(FieldFrame.LENS, s.x, s.y, s.z, 2.6F - gather * 0.7F, 0, 1, 0, 0, 0.8F, 0);
        }
        if (s.slip < 0.02F || s.speed < 0.1F) return;
        float dx = s.vx / s.speed, dy = s.vy / s.speed, dz = s.vz / s.speed;
        if (!s.ownEyes) {
            f.light(s.slip);
            f.warp(FieldFrame.BUBBLE, s.x, s.y, s.z, 3.1F, dx, dy, dz, 0, 1.0F, 0);
            f.light(s.slip * 0.34F);   // the edge of the bubble: one fine ring ahead, one behind
            f.cone(s.x + dx * 1.5F, s.y + dy * 1.5F, s.z + dz * 1.5F, -dx, -dy, -dz, 1.45F, 1.15F, s.coherence, 1, f.time * 5, 0.9F);
            f.cone(s.x - dx * 1.5F, s.y - dy * 1.5F, s.z - dz * 1.5F, dx, dy, dz, 1.45F, 1.15F, s.coherence, -0.8F, -f.time * 5, 0.9F);
        }
    }

    // ------------------------------------------------------------------ brake

    private static void brake(FieldFrame f, FlightLook s, double now) {
        float light = s.brake * s.present * smooth(0.15F, 1.2F, s.speed);
        if (light < 0.02F) return;
        float dx = s.vx / s.speed, dy = s.vy / s.speed, dz = s.vz / s.speed;
        // the waves it sent ahead come back stretched: each stands farther off and is wider and redder
        for (int i = 0; i < 5; i++) {
            float at = 1.15F + 0.62F * i + 0.10F * i * i, shift = -0.55F - 0.12F * i;
            f.light(light * (1 - i * 0.17F) * (s.ownEyes ? 0.35F : 1.25F));
            f.cone(s.x + dx * at, s.y + dy * at, s.z + dz * at, dx, dy, dz, 1.75F + 0.55F * i, 1.5705F, s.coherence, shift, -f.time * 14 - i, 0.25F);
        }
    }

    // ------------------------------------------------------------------ low flight

    private static void skim(FieldFrame f, FlightLook s, double now) {
        float height = s.height();
        float light = (1 - smooth(2.5F, 8F, height)) * smooth(0.7F, 1.8F, s.speed) * s.present * (1 - s.hover);
        float flat = (float) Math.sqrt(s.vx * s.vx + s.vz * s.vz);
        if (light < 0.02F || flat < 0.2F) return;
        f.light(light * 0.9F);
        if (s.graviton) f.ground(FieldFrame.INWARD, s.x, s.ground, s.z, 5.5F, f.time * 12, s.coherence, -0.5F, 0, 0, 0, 0);
        else f.ground(FieldFrame.WAKE, s.x, s.ground, s.z, 10 + 3 * s.speed, f.time * 18, s.coherence, 0.3F, s.vx / flat, 0, s.vz / flat, 0.52F / Math.max(1, s.index));
    }

    // ------------------------------------------------------------------ the graviton core

    private static void graviton(FieldFrame f, FlightLook s, double now) {
        float height = s.height(), go = sat(s.speed / 2.4F) * (1 - s.hover);
        if (!s.ownEyes) {
            f.light(s.present * (0.42F + 0.4F * go + 0.6F * s.slam));
            f.warp(FieldFrame.LENS, s.x, s.y, s.z, 2.2F + go + 0.9F * s.slam, 0, 1, 0, 0, 0.6F, 0.25F * go + 0.35F * s.slam);
        }
        float near = 1 - smooth(3, 10, height);
        if (near > 0.02F && s.hover > 0.02F) {
            f.light(near * s.present * s.hover * 0.9F);
            f.ground(FieldFrame.INWARD, s.solesX, s.ground, s.solesZ, 4.2F, f.time * 5, s.coherence, -0.35F, 0, 0, 0, 0);
        }
        if (s.speed < 0.3F) return;
        // it falls: rings rush in from ahead and close on the body
        float dx = s.vx / s.speed, dy = s.vy / s.speed, dz = s.vz / s.speed, light = s.present * Math.max(go * 0.7F, s.slam);
        int rings = s.slam > 0.5F ? 6 : 4;
        for (int i = 0; i < rings; i++) {
            float t = fract(f.time * (1.4F + 1.6F * s.slam) + (float) i / rings), at = mix(7.5F, 0.4F, t * t);
            f.light(light * smooth(0, 0.35F, t) * (1 - smooth(0.85F, 1, t)) * (s.ownEyes ? 0.5F : 1.5F));
            f.cone(s.x + dx * at, s.y + dy * at, s.z + dz * at, dx, dy, dz, mix(3.8F, 0.8F, t), 1.5705F, s.coherence, mix(-0.75F, 0.1F, t), f.time * 9, mix(2.7F, 0.35F, t));
        }
        if (s.slam > 0.02F && height < 60) {   // where it will come down
            f.light(s.slam * 0.85F * (1 - smooth(30, 60, height)));
            f.ground(FieldFrame.INWARD, s.x, s.ground, s.z, 7.5F, f.time * 14, 1, -0.8F, 0, 0, 0, 0);
        }
    }

    // ------------------------------------------------------------------ what the flyer sees

    private static void view(FieldFrame f, FlightLook s) {
        if (s.present < 0.02F) return;
        float rush = smooth(0.5F, 4.5F, s.speed) * s.present * s.optics;
        FieldPost p = f.post;
        p.aberration(rush * (0.055F + 0.035F * s.breach + 0.05F * s.slip) * (1 - 0.6F * s.brake));
        p.blue(rush * (0.25F + 0.35F * s.breach));
        p.edge(rush * 0.20F + s.gather * 0.32F * s.optics + s.slip * 0.10F * s.optics);
        p.drain(s.gather * 0.30F * s.optics);
        p.red(s.brake * smooth(0.5F, 2, s.speed) * 0.45F * s.optics);
        float shutter = 0.42F * s.shutter * s.present * (1 - 0.65F * s.gather);
        p.flow(s.vx * shutter, s.vy * shutter, s.vz * shutter);
        motes(f, s);
    }

    /** Dust between the stars: points that hang in the world. At height, with nothing near, they alone show the speed. */
    private static void motes(FieldFrame f, FlightLook s) {
        float rush = smooth(0.35F, 2.2F, s.speed) * s.present * (1 - 0.75F * s.gather);
        if (rush < 0.03F || f.detail == 0) return;
        final int cells = f.detail > 1 ? 6 : 4;
        final float size = 7.5F;
        float dx = s.vx / s.speed, dy = s.vy / s.speed, dz = s.vz / s.speed, long0 = Math.min(5.5F, s.speed * 0.55F);
        long cx = (long) Math.floor((f.eyeX + dx * size * 1.6) / size), cy = (long) Math.floor((f.eyeY + dy * size * 1.6) / size), cz = (long) Math.floor((f.eyeZ + dz * size * 1.6) / size);
        for (int i = -cells / 2; i <= cells / 2; i++) for (int j = -cells / 2; j <= cells / 2; j++) for (int k = -cells / 2; k <= cells / 2; k++) {
            long seed = (cx + i) * 73856093L ^ (cy + j) * 19349663L ^ (cz + k) * 83492791L;
            seed = (seed ^ seed >>> 13) * 0x5851F42D4C957F2DL;
            double x = (cx + i + unit(seed)) * size, y = (cy + j + unit(seed >>> 16)) * size, z = (cz + k + unit(seed >>> 32)) * size;
            float rx = (float) (x - f.eyeX), ry = (float) (y - f.eyeY), rz = (float) (z - f.eyeZ), along = rx * dx + ry * dy + rz * dz;
            float off = (float) Math.sqrt(Math.max(0, rx * rx + ry * ry + rz * rz - along * along));
            float light = smooth(1.6F, 4.5F, off) * (1 - smooth(size * 1.6F, size * 2.6F, (float) Math.sqrt(rx * rx + ry * ry + rz * rz)));
            if (light <= 0.02F) continue;
            float[] c = shiftColor(sat(s.index * 0.7F) * (along >= 0 ? 0.6F : -0.5F));   // ahead blue, behind red
            FieldFrame.Strand line = f.light(rush * light * (0.75F + 0.6F * unit(seed >>> 40))).strand(FieldFrame.MOTE, 0.5F, 1, 0, 0);
            line.point(x, y, z, 0.022F, 1, c[0], c[1], c[2]);
            line.point(x + dx * long0, y + dy * long0, z + dz * long0, 0.012F, 0, c[0], c[1], c[2]);
            line.end();
        }
    }

    private static float unit(long bits) { return (bits & 0xFFFF) / 65536F; }

    private static float fract(float x) { return x - (float) Math.floor(x); }

    // ------------------------------------------------------------------ moments

    /** Off the ground: the wave that carries it starts. */
    public static void takeoff(FieldMoments all, double now, double x, double y, double z, boolean graviton) {
        all.add(now, 1.0F, (f, age, t) -> {
            f.light(1.3F * (1 - t));
            f.ground(graviton ? FieldFrame.INWARD : FieldFrame.WAVE, x, y, z, graviton ? 4.5F : 5.5F, graviton ? age * 14 : t, 1, graviton ? -0.5F : 0.35F, 0, 0, 0, 0);
            f.light(1.6F * (1 - smooth(0.15F, 0.7F, t)));
            f.column(x, y + 0.2 + 2.6 * Math.sqrt(t), z, 0.55F, 0.2F + 2.6F * (float) Math.sqrt(t), 0.62F - 0.3F * (1 - t), age * 8, 1, 0, 0, graviton ? -0.6F : 0.5F, graviton);
        });
    }

    /** Back on the ground: the wave lets go. @param force 0..1.4 */
    public static void landing(FieldMoments all, double now, double x, double y, double z, float force) {
        all.add(now, 0.75F + 0.35F * force, (f, age, t) -> {
            f.light((0.65F + 0.5F * force) * (1 - t));
            f.ground(FieldFrame.WAVE, x, y, z, 2.4F + 3.4F * force, t, mix(1, 0.6F, t), -0.35F - 0.3F * force, 0, 0, 0, 0);
            if (force > 0.8F) {
                f.light(0.5F * force * (1 - t));
                f.warp(FieldFrame.BEND, x, y + 0.4, z, 3 + 3.5F * force, 0, 1, 0, t, 0.6F, 0);
            }
        });
    }

    /** The throttle opens: a front leaves backwards. */
    public static void boost(FieldMoments all, double now, double x, double y, double z, float dx, float dy, float dz, boolean ownEyes) {
        all.add(now, 0.5F, (f, age, t) -> {
            float out = 1 - (1 - t) * (1 - t);
            f.light(1.1F * (1 - t));
            f.cone(x - dx * 3 * out, y - dy * 3 * out, z - dz * 3 * out, -dx, -dy, -dz, 0.7F + 2.4F * out, mix(1.2F, 1.5F, t), 1, 0.45F, age * 20, 0.2F + 1.6F * out);
            if (ownEyes) f.post.pulse(-0.45F * (1 - t) * f.flash);
        });
    }

    /** The barrier: all fronts lie in one plane, for one moment. */
    public static void breach(FieldMoments all, double now, double x, double y, double z, float dx, float dy, float dz, double ground, boolean own) {
        all.add(now, 1.15F, (f, age, t) -> {
            float out = 1 - (float) Math.pow(1 - t, 3.2), fade = (1 - t) * (1 - t);
            f.light(2.0F * fade);
            f.cone(x, y, z, -dx, -dy, -dz, 1.2F + 13 * out, 1.5705F, 1, 0.6F, age * 26, 0.5F + 9.5F * out);
            f.light(0.8F * fade);
            f.shell(x, y, z, 1.5F + 17 * out, FieldFrame.FRONT, 1, 0.7F, 0, age, 0, 0, 0);
            f.light(1.15F * (1 - t));
            f.warp(FieldFrame.BEND, x, y, z, 20, dx, dy, dz, mix(0.06F, 0.95F, out), 1.0F, 0);
            if (ground > y - 24) {
                f.light(1.1F * (1 - t) * (float) (1 - (y - ground) / 24));
                f.ground(FieldFrame.WAVE, x, ground, z, 20, t, 1, 0.3F, 0, 0, 0, 0);
            }
            if (own) f.post.pulse((float) (Math.exp(-age * 7) - 0.35 * Math.exp(-Math.pow((age - 0.32) / 0.14, 2))) * f.flash);
        });
    }

    /** Slower than its own waves again: the cone opens to a disc, lets go and runs on ahead. */
    public static void fallback(FieldMoments all, double now, double x, double y, double z, float vx, float vy, float vz) {
        float speed = Math.max(0.01F, (float) Math.sqrt(vx * vx + vy * vy + vz * vz)), dx = vx / speed, dy = vy / speed, dz = vz / speed;
        all.add(now, 1.1F, (f, age, t) -> {
            float way = age * 20 * 3.2F * 0.55F * (1 - 0.4F * t);
            f.light(0.95F * (1 - t) * (1 - t));
            f.cone(x + dx * way, y + dy * way, z + dz * way, -dx, -dy, -dz, 5.5F + 5 * t, mix(1.1F, 1.5705F, smooth(0, 0.3F, t)), 1 - 0.6F * t, mix(0.3F, -0.8F, t), age * 8, 1.4F + 2.5F * t);
        });
    }

    /** Into the slipstream: space closes behind the flyer. */
    public static void slipIn(FieldMoments all, double now, double x, double y, double z, float dx, float dy, float dz, boolean own) {
        all.add(now, 0.9F, (f, age, t) -> {
            f.light(1);
            f.warp(FieldFrame.PINCH, x, y, z, 7, dx, dy, dz, 0.75F * (float) Math.sin(Math.PI * sat(age / 0.35F)) * (1 - t), 1, 0);
            if (age > 0.12F) {
                float u = sat((age - 0.12F) / 0.78F), out = 1 - (1 - u) * (1 - u);
                f.light(1.2F * (1 - u));
                f.warp(FieldFrame.BEND, x, y, z, 24, dx, dy, dz, mix(0.05F, 0.95F, out), 1, 0);
                f.light(1.5F * (1 - u) * (1 - u));
                f.cone(x, y, z, -dx, -dy, -dz, 0.5F + 6 * out, 1.5705F, 1, 1, age * 30, 0.3F + 5 * out);
            }
            if (own) f.post.pulse((float) (0.8 * Math.sin(Math.PI * sat(age / 0.3F)) * -1 + 1.0 * Math.exp(-Math.pow((age - 0.36) / 0.09, 2))) * f.flash);
        });
    }

    /** Out of it. */
    public static void slipOut(FieldMoments all, double now, double x, double y, double z, float vx, float vy, float vz, boolean own) {
        fallback(all, now, x, y, z, vx, vy, vz);
        if (own) all.add(now, 0.5F, (f, age, t) -> {
            f.post.pulse(-0.5F * (1 - t) * f.flash);
            f.post.red(0.35F * (1 - t));
        });
    }

    /** The slam lands. The rings that ran in run out again, and the ground carries two waves: the blow, and its echo. */
    public static void slam(FieldMoments all, double now, double x, double y, double z, float radius, boolean own) {
        all.add(now, 1.7F, (f, age, t) -> {
            float u = sat(age / 1.0F), out = 1 - (float) Math.pow(1 - u, 2.6);
            f.light(2.2F * (1 - u));
            f.ground(FieldFrame.WAVE, x, y, z, radius * 1.7F, u, 1, -0.75F, 0, 0, 0, 0);
            if (age > 0.22F) {
                float e = sat((age - 0.22F) / 1.4F);
                f.light(1.1F * (1 - e));
                f.ground(FieldFrame.WAVE, x, y, z, radius * 1.25F, e, 0.8F, -1, 0, 0, 0, 0);
            }
            f.light(1.1F * (1 - u) * (1 - u));
            f.shell(x, y, z, 0.8F + radius * 1.2F * out, FieldFrame.FRONT, 1, -0.6F, 0, age, 0, 0, 0);
            f.light(1.3F * (1 - u));
            f.warp(FieldFrame.BEND, x, y + 0.5, z, radius * 1.9F, 0, 1, 0, mix(0.04F, 0.95F, out), 1, 0);
            f.light(1.2F * (1 - smooth(0.1F, 0.9F, age)));   // for a moment light does not get out
            f.warp(FieldFrame.LENS, x, y + 0.6, z, 3.2F, 0, 1, 0, 0, 0.4F, 0.9F);
            if (own) {
                f.post.pulse((float) -Math.exp(-age * 6) * f.flash);
                f.post.drain(0.55F * (1 - smooth(0, 0.7F, age)));
            }
        });
    }

    /** Against a wall: a disc on it. */
    public static void wall(FieldMoments all, double now, double x, double y, double z, float nx, float ny, float nz, float force) {
        all.add(now, 0.7F, (f, age, t) -> {
            f.light((0.8F + force) * (1 - t));
            f.ground(FieldFrame.WAVE, x, y, z, 2.2F + 3.5F * force, t, 1, -0.6F, 0, 0, 0, 0);
            f.light(0.7F * force * (1 - t));
            f.warp(FieldFrame.BEND, x + nx * 0.5, y + ny * 0.5, z + nz * 0.5, 3 + 2.5F * force, nx, ny, nz, t, 0.6F, 0);
        });
    }
}
