// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.turret;

import static com.miophas.singularity_iteration.common.client.turret.TurretMath.*;

import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.461: how the rail gun moves. Closed it is a plain block. Its roof parts, its coat sinks, the gun rises and its two stages of
 * rails run out; they lock with a jolt. An arc then climbs the rails, dies all at once, and the shots of the volley go out one after
 * another. The rails kick and glow, and the gun closes only when they have cooled.
 *
 * <p>Numbers only, in ticks and blocks. The server says when it fires ({@link RailGun}); nothing here decides anything.
 */
final class GunMotion {
    /** Ticks it takes to open: as long as the server waits before the first volley. How long it stays open with nobody in sight. */
    static final double OPENING = 10, LINGER = 26;
    private static final double PX = 1 / 16.0, COAT = 9 * PX;
    /** The height about which the barrel tilts, in the closed block. */
    private static final double TILT = 12.5;

    /** 0 closed .. {@link #OPENING} ready; where it looks (radians, yaw 0 is north); how far the rails are thrown back; how hot they are. */
    double open, yaw, pitch, recoil, heat;
    /** A muzzle flash on its own coat, 1..0. */
    double flash;
    /** Ticks since the first shot of the last volley, and between two volleys; since there was nobody left. */
    double since = 99, interval = 15, quiet = 99;
    /** How many of its five cells this volley has emptied. */
    int used = 5;
    boolean engaged;
    private double waits;

    final float[] turret = place(), body = place(), first = place(), top = place(), bottom = place();

    GunMotion() { pose(); }

    /** Targets: it opens, and the first volley comes in {@link #OPENING} ticks. */
    void lock(@Nullable Vec3 toward) {
        engaged = true;
        quiet = 0;
        waits = OPENING;
        if (open <= 0 && toward != null) yaw = Math.rint(heading(toward) / (Math.PI / 2)) * Math.PI / 2;    // it has to fit through its own roof
    }

    void idle() { engaged = false; }

    /** Shot {@code shot} of a volley (0 is the first) leaves along {@code way}. */
    void fire(int shot, Vec3 way) {
        engaged = true;
        quiet = waits = 0;
        open = OPENING;
        if (shot == 0) since = 0;
        used = Math.min(5, shot + 1);
        yaw = heading(way);
        pitch = lift(way);
        recoil = Math.min(1.25, recoil * 0.45 + 1);
        heat = Math.min(1, heat + (shot == 0 ? 0.75 : 0.32));
        flash = 1;
        pose();
    }

    private static double heading(Vec3 way) { return Math.atan2(-way.x, -way.z); }

    private static double lift(Vec3 way) { return Math.asin(Math.clamp(way.y / Math.max(1.0E-6, way.length()), -1, 1)); }

    /** Where the clock of the volley stands, 0..15, whatever its pace: 0 fires, 5 recovers, 6 charges, 13.3 is silent. */
    double beat() { return Math.clamp(since / interval * 15, 0, 15); }

    /** How far the arc has climbed, 0..1. */
    double charge() { return open < 9 || quiet > 3 ? 0 : span(beat(), 6, 13.3); }

    /** The silence before the volley, 0..1. */
    double hush() { return open < OPENING || quiet > 3 ? 0 : span(beat(), 13.3, 15); }

    /** @param toward from {@link #eye} to the next target; null when there is none */
    void step(double dt, @Nullable Vec3 toward) {
        quiet = engaged ? 0 : quiet + dt;
        if (quiet < LINGER) open = Math.min(OPENING, open + dt);
        else if (heat < 0.12) open = Math.max(0, open - dt * 0.55);
        if (waits > 0) {
            waits = Math.max(0, waits - dt);
            since = interval - Math.min(interval, waits);
        } else since += dt;
        boolean volley = beat() < 5 && used < 5;
        if (open > 5.5 && toward != null && quiet < LINGER) {
            double k = 1 - Math.exp(-dt * (volley ? 51 / interval : Math.max(0.42, 6.3 / interval)));
            if (Math.hypot(toward.x, toward.z) > 0.05) yaw += TurretMath.turn(yaw, heading(toward)) * k;
            pitch += (lift(toward) - pitch) * k;
        } else if (quiet >= LINGER) {
            double k = 1 - Math.exp(-dt * 0.35);
            yaw += (Math.rint(yaw / (Math.PI / 2)) * Math.PI / 2 - yaw) * k;
            pitch *= 1 - k;
        }
        recoil *= Math.exp(-dt * 0.5);
        heat *= Math.exp(-dt / 3.6);
        flash = Math.max(0, flash - dt / 3);
        pose();
    }

    private static double eased(double v, double a, double b) { return smooth(span(v, a, b)); }

    /** The point the barrel turns about, in blocks from the corner of the block. */
    Vec3 eye() { return new Vec3(0.5, (TILT + 2.6 * outCubic(span(open, 3.4, 7))) * PX, 0.5); }

    private void pose() {
        double up = outCubic(span(open, 3.4, 7)) * 2.6 * PX, a = outCubic(span(open, 5, 7.6)), b = outBack(span(open, 6.4, 9)), apart = 0.45 * PX * span(open, 9, 9.5);
        set(turret, 0, 0, 0, up);
        set(body, PX * recoil, 0, recoil * 0.05, up);
        set(first, PX * (-6 * a + 2 * recoil), 0, recoil * 0.05, up);
        set(top, PX * (-13.6 * b + 4.4 * recoil), apart, recoil * 0.05, up);
        set(bottom, PX * (-13.6 * b + 4.4 * recoil), -apart, recoil * 0.05, up);
    }

    private void set(float[] m, double back, double aside, double kick, double up) {
        System.arraycopy(place(), 0, m, 0, 12);
        move(m, 0, aside, back);
        if (m != turret) TurretMath.turn(m, 0, pitch + kick, 0.5, TILT * PX, 0.5);
        TurretMath.turn(m, 1, yaw, 0.5, 0, 0.5);
        move(m, 0, up, 0);
    }

    /** @param powered it has power: its cells are not dark when it stands closed */
    void show(Parts out, boolean powered) {
        double flip = eased(open, 0, 2.6) * 1.62, sunk = eased(open, 1.8, 5), charge = charge(), beat = beat(), lit = 0.8 * flash;
        for (int i = 0; i < 5; i++) {
            // an emptied cell is dark until the next charge reaches it; before the first charge all are on guard
            double full = open < 9 || quiet > 3 ? 0 : beat < 6 ? used > 4 - i ? -1 : 1 : clamp(charge * 5 - i), dim = powered && full >= 0 ? 1 : 0;
            if (open >= 9 && quiet <= 3 && beat >= 6 && full <= 0) dim = 0;
            full = Math.max(0, full);
            out.part("cell" + i, place(), true, -99, lerp(lerp(0.063, 0.169, dim), 0.86, full), lerp(lerp(0.11, 0.373, dim), 0.98, full), lerp(lerp(0.141, 0.47, dim), 1, full), Math.max(dim, full));
        }
        if (sunk < 1) {
            out.part("sleeve", move(place(), 0, -7.6 * PX * sunk, 0), true, open > 0 ? COAT : -99, 1, 1, 1, 0);
            for (int i = -1; i <= 1; i += 2)
                out.part(i < 0 ? "roofL" : "roofR", move(TurretMath.turn(place(), 2, -i * flip, (i < 0 ? 1.3 : 14.7) * PX, 15.6 * PX, 0.5), 0, -8 * PX * sunk, 0), true, open > 0 ? COAT : -99, 1, 1, 1, 0);
        }
        if (open <= 0) return;
        out.part("shaft", turret, false);
        out.part("table", turret, false, -99, 1, 1, 1, lit * 0.6);
        out.part("body", body, false, -99, 1, 1, 1, lit * 0.6);
        out.part("first", first, false, -99, 1, 1, 1, Math.max(lit, charge * 0.3));
        out.part("prong_top", top, false, -99, 1, 1, 1, Math.max(lit, charge * 0.35));
        out.part("prong_bottom", bottom, false, -99, 1, 1, 1, Math.max(lit, charge * 0.35));
        // the inner faces: glowing copper after the shots, then the light of the charge
        double line = Math.max(charge * 0.25, hush());
        int level = (int) Math.ceil(heat * 8 - 0.5);
        if (level > 0 && heat > line * 0.9) {
            double self = Math.min(1, 0.35 + heat);
            out.part("hot_top_" + Math.min(8, level), top, false, -99, 1, 1, 1, self);
            out.part("hot_bottom_" + Math.min(8, level), bottom, false, -99, 1, 1, 1, self);
        } else if (line > 0.02) {
            double k = line * 0.9, r = lerp(0.72, 0.35 + 0.65 * line, k), g = lerp(0.45, 0.6 + 0.45 * line, k), b = lerp(0.28, 1.1, k);
            out.part("live_top", top, false, -99, Math.min(1, r * 1.2), Math.min(1, g * 1.2), Math.min(1, b * 1.2), k);
            out.part("live_bottom", bottom, false, -99, Math.min(1, r * 1.2), Math.min(1, g * 1.2), Math.min(1, b * 1.2), k);
        }
    }
}
