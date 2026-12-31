// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.model;

import com.miophas.singularity_iteration.common.client.acoustics.dsp.Dsp;

/**
 * One body in motion. The game says every tick where it is and what its drive does; this class adds the run up and down, the
 * speed that bends the pitch, and the habit of the ear.
 */
public final class Craft extends Emitter {
    public static final double SOUND = 343;
    /** Metres in one tick from which on it was not flown but moved: no pitch may slide through that. */
    private static final double JUMP = 14;
    /** The speed in m/s from which on the water is hit and not waded into, the one at which it is loudest, and the seconds between two such hits. */
    private static final double SPLASH = 7, FLAT = 28, AGAIN = 0.8;

    public final long key;
    public final CraftKind kind;
    final long identity;

    // What the game says.
    public boolean running;
    /** The one who listens wears it. */
    public boolean own;
    /** The drive died for want of power. */
    public boolean starved;
    /** Its middle is under water. */
    public boolean wet;
    public float thrust, boost, field, charge, wear, bearing, core, shell;
    /** From the options, linear; and whether its starts and stops are heard. */
    public float volume = 1;
    public boolean cues = true;
    /** What it works on, for a tool. */
    public int variant;
    /** Where it looks; the nozzles point the other way. */
    public double hx = 1, hy, hz;
    /** The speed through the air in m/s, when the game knows better than the places say; negative otherwise. */
    public double speed = -1;

    double vx, vy, vz, motion;
    private double px, py, pz, lastPush, lastRoute, since = 9, dry = 9;
    private boolean placed, ran, was;
    /** It came to life here and now, and did not come in from far away: it starts, and does not run already. */
    boolean begins;
    /** Where it went through the water, on the side of the air, and how hard in dB. */
    final double[] surface = new double[3];
    double splash;
    private final double[] shown = new double[CraftKind.By.values().length];
    double steady, unseen, arrived, wobble;

    public Craft(long key, CraftKind kind) {
        this.key = key;
        this.kind = kind;
        identity = Dsp.mix(key * 0x9e3779b97f4a7c15L + 0xc4af) | 1;
    }

    boolean sounds() { return running || motion > 0.004; }
    public double motion() { return motion; }
    public double arrived() { return arrived; }
    public double velocity() { return Math.sqrt(vx * vx + vy * vy + vz * vz); }
    double shown(CraftKind.By by) { return shown[by.ordinal()]; }

    /** One tick of the game. Returns the event that happened, or null. */
    String live(double dt) {
        if (placed) {
            double dx = x - px, dy = y - py, dz = z - pz;
            if (dx * dx + dy * dy + dz * dz > JUMP * JUMP) vx = vy = vz = 0;
            else {   // The game moves twenty times a second whatever the clock says.
                vx += (dx * 20 - vx) * 0.4;
                vy += (dy * 20 - vy) * 0.4;
                vz += (dz * 20 - vz) * 0.4;
            }
        }
        String event = null;
        if (!placed) {   // It flew before anybody listened, or it begins.
            placed = true;
            ran = running && !begins;
            motion = ran ? 1 : 0;
            was = wet;
            px = x; py = y; pz = z;
        }
        double fast = speed >= 0 ? speed : velocity();
        boolean through = false;
        dry += dt;
        if (wet != was) {
            was = wet;
            double hit = Math.max(fast, velocity());
            through = hit >= SPLASH && dry > AGAIN;
            if (through) {
                dry = 0;
                splash = Math.min(0, 20 * Math.log10(hit / FLAT));
                surface[0] = wet ? px : x;
                surface[1] = wet ? py : y;
                surface[2] = wet ? pz : z;
            }
        }
        px = x; py = y; pz = z;
        if (running != ran) {
            ran = running;
            steady = 0;
            // A hop is no flight: only what flew for a while says that it stops, only what rested says that it starts.
            event = running ? since > 1 ? "start" : null : starved ? "cut" : since > 0.5 ? "stop" : null;
            since = 0;
        }
        since += dt;
        double seconds = running ? kind.up() : starved ? Math.min(0.25, kind.down()) : kind.down();
        motion += ((running ? 1 : 0) - motion) * -Math.expm1(-3 * dt / Math.max(0.05, seconds));
        if (!running) motion = Math.max(0, motion - dt * 0.12 / Math.max(0.05, seconds));
        fast /= kind.fast();
        follow(CraftKind.By.RUN, 1, dt, 0.1, 0.1);
        follow(CraftKind.By.THRUST, thrust, dt, 0.12, 0.28);
        boolean kick = boost > 0.5 && shown(CraftKind.By.BOOST) < 0.15;
        follow(CraftKind.By.BOOST, boost, dt, 0.08, 0.35);
        follow(CraftKind.By.SPEED, Math.min(1.2, fast), dt, 0.2, 0.3);
        follow(CraftKind.By.WIND, wet ? 0 : Math.min(1.3, Math.pow(fast, 1.4)), dt, 0.15, 0.3);
        follow(CraftKind.By.WATER, wet ? Math.max(thrust, boost) : 0, dt, 0.25, 0.3);
        follow(CraftKind.By.FIELD, field, dt, 0.25, 0.4);
        follow(CraftKind.By.CHARGE, charge, dt, 0.15, 0.2);
        follow(CraftKind.By.WEAR, wear, dt, 0.5, 0.5);
        follow(CraftKind.By.BEARING, bearing, dt, 0.5, 0.5);
        follow(CraftKind.By.CORE, core, dt, 0.5, 0.5);
        follow(CraftKind.By.SHELL, shell * (0.6 + 0.4 * Math.min(1, thrust + boost)), dt, 0.3, 0.5);   // what is loose rattles with the drive
        double push = thrust + boost + 0.7 * Math.min(1.2, fast);
        if (Math.abs(push - lastPush) > 0.18) {
            if (event == null && running) event = kick ? "boost" : push - lastPush > 0.45 ? "load" : null;
            lastPush = push;
            steady *= 0.3;
        }
        steady += dt;
        if (!cues) event = null;
        if (through) event = wet ? "enter" : "leave";   // the water asks nobody whether the drive may be heard
        wobble += dt * (5 + 3 * wear);
        return event;
    }

    private void follow(CraftKind.By by, double goal, double dt, double up, double down) {
        double now = shown[by.ordinal()];
        shown[by.ordinal()] = now + (goal - now) * -Math.expm1(-dt / (goal > now ? up : down));
    }

    /** {volume, pitch} for the one loop that stands for it when the game plays it. */
    public float[] simple(double dt) {
        live(dt);
        CraftKind.Layer first = kind.layers().get(0);
        return new float[] {(float) (volume * 0.5 * Math.min(1, Math.pow(10, (kind.level() + level(first, own)) / 20))), (float) Math.clamp(rate(first), 0.5, 2)};
    }

    /** Loudness of one part in dB, below -60 when it cannot be heard. */
    double level(CraftKind.Layer layer, boolean inside) {
        double v = shown(layer.by());
        if (layer.idle() <= -40 && v < 0.02 || motion < 0.01) return -90;
        double db = 20 * Math.log10(Math.max(1e-4, volume)) + layer.gain() + layer.idle() * (1 - Math.min(1, v)) + (inside ? layer.inside() : layer.outside()) + 28 * Math.log10(motion);
        // A damaged drive coughs.
        return db - 5 * shown(CraftKind.By.WEAR) * Math.max(0, Math.sin(wobble * 2.3) * Math.sin(wobble * 0.71));
    }

    double rate(CraftKind.Layer layer) {
        double v = Math.min(1.25, shown(layer.by())), worn = shown(CraftKind.By.WEAR);
        // 0.1.11.452: no two drives are tuned alike; the ear counts them by that.
        return (own ? 1 : 1 + 0.016 * Dsp.signed(identity, 32)) * (layer.slow() + (layer.quick() - layer.slow()) * v) * (0.72 + 0.28 * Math.sqrt(motion)) * (1 + 0.035 * worn * Math.sin(wobble) * Math.sin(wobble * 0.37));
    }

    /** For a part that is worked out: how hard it works, 1 is usual. */
    double work(CraftKind.Layer layer) {
        return switch (layer.by()) {
            case RUN, FIELD -> 0.35 + 0.65 * Math.max(shown(CraftKind.By.THRUST), Math.min(1, shown(CraftKind.By.SPEED))) + 0.8 * shown(CraftKind.By.BOOST);
            case WEAR, BEARING, CORE, SHELL -> 1;
            default -> 0.4 + 0.6 * Math.min(1.3, shown(layer.by())) + 0.5 * shown(CraftKind.By.BOOST);
        };
    }

    /** How much of the wave trains in front of a source and in front of the ear is pushed together. (n) points from the ear to the source. */
    static double doppler(double nx, double ny, double nz, double sx, double sy, double sz, double ex, double ey, double ez) {
        double away = sx * nx + sy * ny + sz * nz, towards = ex * nx + ey * ny + ez * nz;
        return Math.clamp((SOUND + towards) / Math.max(60, SOUND + away), 0.55, 1.8);
    }

    /** dB against the mean loudness: behind the nozzles it is loud, in front it is quiet. (n) points from the ear to the craft. */
    double facing(double nx, double ny, double nz) {
        double h = Math.sqrt(hx * hx + hy * hy + hz * hz);
        return h < 1e-6 ? 0 : kind.rear() * 0.5 * (hx * nx + hy * ny + hz * nz) / h;
    }

    /** 0 new, 1 long familiar: the own suit in steady flight, and one that has been hovering in its place for a while. One that flies past is always news. */
    double familiar() { return (1 - Math.exp(-steady / 22)) * (own ? 1 : 0.8 * Math.clamp(1 - velocity() / 4, 0, 1)); }

    /** Whether its way through the building has to be looked for again; a fast one more often. */
    boolean strayed(double now) {
        if (!routed) return true;
        if (now - lastRoute < 0.15 || velocity() < 0.5 && now - lastRoute < 1.5) return false;
        lastRoute = now;
        return true;
    }
}
