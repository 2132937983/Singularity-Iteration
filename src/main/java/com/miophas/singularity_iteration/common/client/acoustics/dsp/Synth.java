// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.dsp;

/**
 * 0.1.11.452: performs a {@link Score}. Everything is excitation and resonance: rotating pointers for what hums, noise through
 * two-pole filters for what rushes, single blows into ringing filters for what strikes. Chance comes from a seed, so two machines of
 * one kind never run in step and one machine is always the same one. Nothing is allocated after {@link #start}, nothing waits.
 *
 * <p>What lies below {@link #DEEP} Hz, nearly all of a machine, is worked out at half the rate.
 */
final class Synth {
    private static final double TAU = 2 * Math.PI;
    private static final int DEEP = 2600, HALF = Dsp.BLOCK / 2;
    /** Seconds between two aims of what is unsteady. */
    private static final double CALM = 0.35;

    /** White noise all voices read, each part from another place each time: a tenth of the work of rolling dice. Power 1. */
    private static final float[] NOISE = new float[(1 << 16) + Dsp.BLOCK + 2];
    static {
        long luck = 0x5eed1e55L;
        for (int i = 0; i < NOISE.length; i++) {
            luck = luck * 0x5851f42d4c957f2dL + 0x14057b7ef767814fL;
            NOISE[i] = (int) (luck >>> 32) * 0x1p-31f * 1.7320508f;
        }
    }

    private Score score;
    private long luck;

    private int tones, bands, blows, modes;
    private final float[] cos = new float[Score.TONES + 1], sin = new float[Score.TONES + 1], level = new float[Score.TONES + 1], own = new float[Score.TONES];
    private final float[] sway = new float[Score.TONES], swayTo = new float[Score.TONES], answer = new float[Score.TONES];
    private final float[] was = new float[Score.TONES + 1], cw = new float[Score.TONES + 1], sw = new float[Score.TONES + 1];
    private final double[] pitch = new double[Score.TONES];
    private final float[] loud = new float[Score.BANDS], unit = new float[Score.BANDS], bandSway = new float[Score.BANDS], bandSwayTo = new float[Score.BANDS], from1 = new float[Score.BANDS];
    /** The band passes: double, since a narrow one far down needs the digits. */
    private final double[] y1 = new double[Score.BANDS], y2 = new double[Score.BANDS], p1 = new double[Score.BANDS], p2 = new double[Score.BANDS];
    private final double[] ring = new double[Score.BANDS];
    private final float[] m1 = new float[Score.MODES], m2 = new float[Score.MODES], a1 = new float[Score.MODES], a2 = new float[Score.MODES], hit = new float[Score.MODES];
    private final double[] next = new double[Score.GRAINS];
    private final float[] kick = new float[Score.GRAINS];
    private final boolean[] fineBlow = new boolean[Score.GRAINS];
    private final Biquad[] lid = {new Biquad(), new Biquad(), new Biquad()};
    private static final double[][] BUTTERWORTH = {{0.7071}, {0.5412, 1.3066}, {0.5176, 0.7071, 1.9319}};
    private final Biquad ground = new Biquad();
    private double bandsAt, modesAt, lidAt, groundAt, answeredAt;
    private double stroke, shaft, detune, calm, uneven, unevenTo;
    private float strokeLevel, strokeNext;
    /** Two unsteady things, each about 1 strong. */
    private double slowly, quickly, swell;
    private boolean fresh;
    private final float[] blow = new float[Dsp.BLOCK], deep = new float[HALF + 8];

    /** {@code phase} 0..1: where in its stroke it begins; {@code seed} stays the same for one machine. */
    void start(Score score, double phase, long seed) {
        this.score = score;
        luck = Dsp.mix(seed) | 1;
        tones = Math.min(Score.TONES, score.tones().length);
        bands = Math.min(Score.BANDS, score.bands().length);
        blows = Math.min(Score.GRAINS, score.grains().length);
        modes = 0;
        for (int i = 0; i < blows; i++) {
            Score.Grain grain = score.grains()[i];
            modes = Math.min(Score.MODES, modes + grain.modes().length);
            fineBlow[i] = false;
            for (Score.Mode mode : grain.modes()) fineBlow[i] |= mode.hz() > DEEP;
            next[i] = chance() * Dsp.RATE / Math.max(0.05, grain.rate());
            kick[i] = 0;
        }
        for (int i = 0; i < tones; i++) {
            double at = TAU * chance();
            cos[i] = (float) Math.cos(at);
            sin[i] = (float) Math.sin(at);
            // Two machines of one maker: no two bearings are alike.
            own[i] = Dsp.gain((chance() - 0.5) * 3);
            level[i] = sway[i] = swayTo[i] = answer[i] = 0;
        }
        cos[SPARE] = 1;
        sin[SPARE] = level[SPARE] = was[SPARE] = 0;
        for (int i = 0; i < bands; i++) {
            Score.Band b = score.bands()[i];
            y1[i] = y2[i] = 0;
            loud[i] = bandSway[i] = bandSwayTo[i] = 0;
            ring[i] = Dsp.fromDb(b.level()) * b.q() / b.hz();
        }
        java.util.Arrays.fill(m1, 0);
        java.util.Arrays.fill(m2, 0);
        java.util.Arrays.fill(deep, 0);
        for (Biquad b : lid) b.clear();
        ground.clear();
        detune = 1 + 3 * score.wander() * (chance() - 0.5);
        bandsAt = modesAt = lidAt = groundAt = answeredAt = -1;
        stroke = phase - Math.floor(phase);
        strokeLevel = strokeNext = 1;
        calm = uneven = unevenTo = 0;
        slowly = normal();
        quickly = normal();
        fresh = true;
    }

    /** 0..1. */
    private double chance() {
        luck ^= luck << 13;
        luck ^= luck >>> 7;
        luck ^= luck << 17;
        return (luck >>> 11) * 0x1p-53;
    }

    /** About normal, never beyond 3.5. */
    private double normal() { return (chance() + chance() + chance() + chance() - 2) * 1.7320508; }

    /** Chance with a memory: it wanders about 0 and forgets where it was {@code hz} times 2 pi in a second. */
    private double drift(double at, double hz) {
        double keep = Math.exp(-TAU * hz * Dsp.BLOCK / Dsp.RATE);
        return at * keep + normal() * Math.sqrt(1 - keep * keep);
    }

    /**
     * One block. {@code turn}: speed of the shaft, 1 is full; {@code work}: load, 1 is nominal; {@code bend}: pitch of everything, for
     * what flies past.
     */
    void read(float[] out, double turn, double work, double bend) {
        final double dt = Dsp.BLOCK / (double) Dsp.RATE;
        turn = Math.clamp(turn, 0.01, 1.6);
        work = Math.clamp(work, 0, 2.5);
        bend = Math.clamp(bend, 0.4, 2.5);
        java.util.Arrays.fill(out, 0, Dsp.BLOCK, 0);
        System.arraycopy(deep, HALF, deep, 0, 8);
        java.util.Arrays.fill(deep, 8, HALF + 8, 0);

        if ((calm -= dt) <= 0) {
            calm = CALM * (0.7 + 0.6 * chance());
            unevenTo = normal() * score.wander();
            for (int i = 0; i < tones; i++) swayTo[i] = (float) (normal() * score.tones()[i].sway());
            for (int i = 0; i < bands; i++) bandSwayTo[i] = (float) (normal() * score.bands()[i].sway());
        }
        float follow = Dsp.glide(0.3);
        uneven += (unevenTo - uneven) * follow;
        shaft = turn * detune * (1 + uneven);
        swell = 0;
        if (score.rough() != null) {
            Score.Rough rough = score.rough();
            slowly = drift(slowly, rough.slowHz());
            quickly = drift(quickly, rough.quickHz() * Math.sqrt(shaft));
            swell = rough.slow() * slowly + rough.quick() * quickly;
        }
        double loaded = Math.min(1.6, work) - 1;
        Score.Cycle cycle = score.cycle();
        double step = cycle == null ? 0 : cycle.hz() * shaft * bend * dt;

        tones(out, loaded, bend, follow, cycle, step);
        noise(out, loaded, bend, follow, cycle, step);
        strike(out, work, loaded, bend, cycle, step);
        widen(out);

        if (cycle != null && (stroke += step) >= 1) {
            stroke -= Math.floor(stroke);
            strokeLevel = strokeNext;
            strokeNext = (float) Math.max(0.2, 1 + normal() * (1 - cycle.even()));
        }
        if (score.top() > 0) {
            // Slowly turning things are dull.
            double top = Math.min(Dsp.RATE * 0.45, score.top() * bend * Math.pow(shaft, 0.35));
            double[] q = BUTTERWORTH[Math.clamp(score.steep(), 1, 3) - 1];
            if (Math.abs(top - lidAt) > 0.004 * top) {
                lidAt = top;
                for (int i = 0; i < q.length; i++) lid[i].lowPass(top, q[i], Dsp.RATE);
            }
            for (int i = 0; i < q.length; i++) lid[i].run(out, Dsp.BLOCK);
        }
        if (score.base() > 0) {
            // What runs down takes its deepest tone with it.
            double base = score.base() * bend * Math.clamp(shaft, 0.25, 1);
            if (Math.abs(base - groundAt) > 0.01 * base) ground.highPass(groundAt = base, 0.7071, Dsp.RATE);
            ground.run(out, Dsp.BLOCK);
        }
        fresh = false;
    }

    /** Adds the deep part at the full rate. Its images lie above 19 kHz and 70 dB below. */
    private void widen(float[] out) {
        for (int i = 0; i < HALF; i++) {
            out[2 * i] += deep[i + 4];
            out[2 * i + 1] += 0.5981445f * (deep[i + 4] + deep[i + 5]) - 0.1196289f * (deep[i + 3] + deep[i + 6])
                + 0.0239258f * (deep[i + 2] + deep[i + 7]) - 0.0024414f * (deep[i + 1] + deep[i + 8]);
        }
    }

    private void tones(float[] out, double loaded, double bend, float follow, Score.Cycle cycle, double step) {
        boolean answers = score.casing() > 0 && Math.abs(shaft - answeredAt) > 0.004;
        if (answers) answeredAt = shaft;
        int waiting = -1;
        for (int i = 0; i < tones; i++) {
            Score.Tone tone = score.tones()[i];
            final double rate = tone.hz() > DEEP ? Dsp.RATE : Dsp.RATE / 2.;
            sway[i] += (swayTo[i] - sway[i]) * follow;
            double hz = tone.hz() * bend * (tone.shaft() ? shaft : 1);
            // On its way up a tone is loud where the casing answers.
            if (answers && tone.shaft()) answer[i] = (float) (score.casing() * Math.clamp(casing(tone.hz() * shaft) - casing(tone.hz()), -14, 9));
            float goal = hz >= rate * 0.45 || hz < 8 ? 0 : Dsp.gain(tone.level() + sway[i] + tone.load() * loaded + answer[i]) * 1.4142135f * own[i] * stroke(cycle, tone.group(), step);
            was[i] = fresh ? goal : level[i];
            level[i] = goal;
            // Within a block it keeps its pitch; from one to the next that is a thousandth.
            double w = TAU * (fresh ? hz : (hz + pitch[i]) * 0.5) / rate;
            pitch[i] = hz;
            if (was[i] < 1e-6f && goal < 1e-6f) continue;
            cw[i] = (float) Math.cos(w);
            sw[i] = (float) Math.sin(w);
            if (waiting < 0) waiting = i;
            else if (score.tones()[waiting].hz() > DEEP == tone.hz() > DEEP) {
                turn(out, waiting, i);
                waiting = -1;
            } else {
                turn(out, waiting, SPARE);
                waiting = i;
            }
        }
        if (waiting >= 0) turn(out, waiting, SPARE);
    }

    /** The pointer nobody hears, for a tone without a partner. */
    private static final int SPARE = Score.TONES;

    /** Two pointers go round side by side. */
    private void turn(float[] out, int i, int k) {
        boolean fine = score.tones()[i].hz() > DEEP;
        final int n = fine ? Dsp.BLOCK : HALF, from = fine ? 0 : 8;
        float[] to = fine ? out : deep;
        float c = cos[i], s = sin[i], a = was[i], c2 = cos[k], s2 = sin[k], a2 = was[k];
        final float cw = this.cw[i], sw = this.sw[i], grow = (level[i] - a) / n, cw2 = this.cw[k], sw2 = this.sw[k], grow2 = (level[k] - a2) / n;
        for (int j = from; j < from + n; j++) {
            to[j] += s * a + s2 * a2;
            a += grow;
            a2 += grow2;
            float x = c * cw - s * sw, x2 = c2 * cw2 - s2 * sw2;
            s = s * cw + c * sw;
            s2 = s2 * cw2 + c2 * sw2;
            c = x;
            c2 = x2;
        }
        float fix = 1.5f - 0.5f * (c * c + s * s), fix2 = 1.5f - 0.5f * (c2 * c2 + s2 * s2);   // rounding must not let them grow
        cos[i] = c * fix;
        sin[i] = s * fix;
        cos[k] = c2 * fix2;
        sin[k] = s2 * fix2;
    }

    /** dB of the resonances at a frequency. */
    private double casing(double hz) {
        double sum = 1e-9;
        for (int i = 0; i < bands; i++) {
            Score.Band b = score.bands()[i];
            double x = b.q() * (hz / b.hz() - b.hz() / hz);
            sum += ring[i] / (1 + x * x);
        }
        return Dsp.powerDb(sum);
    }

    private void noise(float[] out, double loaded, double bend, float follow, Score.Cycle cycle, double step) {
        double at = shaft * bend;
        if (Math.abs(at - bandsAt) > 0.003 * at) {
            bandsAt = at;
            for (int i = 0; i < bands; i++) {
                Score.Band b = score.bands()[i];
                double rate = b.hz() > DEEP ? Dsp.RATE : Dsp.RATE / 2.;
                double hz = Math.clamp(b.hz() * bend * Math.pow(shaft, b.track()), 12, rate * 0.45);
                double w = TAU * hz / rate, alpha = Math.sin(w) / (2 * b.q()), one = 1 + alpha;
                p1[i] = 2 * Math.cos(w) / one;
                p2[i] = (alpha - 1) / one;
                // Noise of power 1 comes out with power 1.
                unit[i] = (float) Math.sqrt(alpha / one);
            }
        }
        for (int i = 0; i < bands; i++) {
            Score.Band b = score.bands()[i];
            bandSway[i] += (bandSwayTo[i] - bandSway[i]) * follow;
            float goal = Dsp.gain(b.level() + bandSway[i] + b.load() * loaded + b.give() * swell) * stroke(cycle, b.group(), step) * unit[i], a = fresh ? goal : loud[i];
            loud[i] = goal;
            from1[i] = a;
        }
        // Each sample of a filter waits for the one before: two filters side by side take hardly longer than one.
        for (int i = 0; i < bands; ) {
            boolean fine = score.bands()[i].hz() > DEEP;
            final int n = fine ? Dsp.BLOCK : HALF, from = fine ? 0 : 8, k = i;
            float[] to = fine ? out : deep;
            int dice = (int) (chance() * (1 << 16)) + 2 - from;
            double u = y1[k], v = y2[k];
            final double p = p1[k], q = p2[k];
            float a = from1[k];
            final float grow = (loud[k] - a) / n;
            if (++i < bands && score.bands()[i].hz() > DEEP == fine) {
                int dice2 = (int) (chance() * (1 << 16)) + 2 - from;
                double u2 = y1[i], v2 = y2[i];
                final double pp = p1[i], qq = p2[i];
                float a2 = from1[i];
                final float grow2 = (loud[i] - a2) / n;
                for (int j = from; j < from + n; j++) {
                    double y = NOISE[dice + j] - NOISE[dice + j - 2] + q * v + p * u, z = NOISE[dice2 + j] - NOISE[dice2 + j - 2] + qq * v2 + pp * u2;
                    v = u;
                    u = y;
                    v2 = u2;
                    u2 = z;
                    to[j] += (float) y * a + (float) z * a2;
                    a += grow;
                    a2 += grow2;
                }
                y1[i] = Math.abs(u2) < 1e-30 ? 0 : u2;
                y2[i] = Math.abs(v2) < 1e-30 ? 0 : v2;
                i++;
            } else {
                for (int j = from; j < from + n; j++) {
                    double y = NOISE[dice + j] - NOISE[dice + j - 2] + q * v + p * u;
                    v = u;
                    u = y;
                    to[j] += (float) y * a;
                    a += grow;
                }
            }
            y1[k] = Math.abs(u) < 1e-30 ? 0 : u;
            y2[k] = Math.abs(v) < 1e-30 ? 0 : v;
        }
    }

    /** Amplitude at the end of this block of the stroke. */
    private float stroke(Score.Cycle cycle, int group, double step) {
        if (cycle == null || group < 0) return 1;
        float[] points = cycle.curves()[group];
        double at = stroke + step, x = (at - Math.floor(at)) * points.length;
        int i = Math.min(points.length - 1, (int) x);
        return (float) (points[i] + (points[(i + 1) % points.length] - points[i]) * (x - i)) * strokeLevel;
    }

    private void strike(float[] out, double work, double loaded, double bend, Score.Cycle cycle, double step) {
        if (blows == 0) return;
        if (Math.abs(bend - modesAt) > 0.002) {
            modesAt = bend;
            int m = 0;
            for (int i = 0; i < blows; i++) {
                double rate = fineBlow[i] ? Dsp.RATE : Dsp.RATE / 2.;
                for (Score.Mode mode : score.grains()[i].modes()) {
                    if (m == modes) break;
                    double hz = Math.min(rate * 0.45, mode.hz() * bend), r = Math.exp(-6.9078 / (mode.decay() * 1e-3 * rate)), w = TAU * hz / rate;
                    a1[m] = (float) (2 * r * Math.cos(w));
                    a2[m] = (float) (-r * r);
                    // A blow of size 1 leaves the energy 1 in the mode.
                    hit[m] = (float) (Dsp.gain(mode.level()) * Math.sin(w) * Math.sqrt(2 * (1 - r * r)));
                    m++;
                }
            }
        }
        int m = 0;
        for (int i = 0; i < blows; i++) {
            Score.Grain grain = score.grains()[i];
            boolean fine = fineBlow[i];
            final int n = fine ? Dsp.BLOCK : HALF, from = fine ? 0 : 8;
            final double hz = fine ? Dsp.RATE : Dsp.RATE / 2.;
            float[] to = fine ? out : deep;
            java.util.Arrays.fill(blow, 0, n, 0);
            double rate = grain.rate() * shaft * Math.min(2, work), spread = grain.spread() * 0.1151292546;
            // Each blow keeps its size when they come faster.
            double size = Dsp.gain(grain.level() + grain.load() * loaded) * Math.sqrt(hz / Math.max(0.02, grain.rate())) * Math.exp(-spread * spread);
            boolean any = false;
            if (rate > 0.02) {
                double mean = hz / rate;
                while (next[i] < n) {
                    int j = (int) next[i];
                    boolean falls = true;
                    if (grain.at() >= 0 && cycle != null) {
                        double place = stroke + step * j / n - grain.at();
                        falls = Math.abs(place - Math.rint(place)) < grain.wide() * 0.5;
                    }
                    if (falls) {
                        blow[j] += (float) (size * Math.exp(spread * normal()) * (chance() < 0.5 ? -1 : 1));
                        any = true;
                    }
                    next[i] += Math.max(4, mean * (grain.even() + (1 - grain.even()) * -Math.log(1 - chance() * 0.9999)));
                }
                next[i] = Math.min(next[i], mean * 6 + n) - n;
            }
            // The blow is no needle: it takes its time, and there is grit in it.
            float fall = (float) Math.exp(-2.3 / Math.max(1, grain.click() * 1e-3 * hz)), rest = kick[i], norm = (float) Math.sqrt(1 - fall * fall);
            if (any || Math.abs(rest) > 1e-7f) {
                int dice = (int) (chance() * (1 << 16));
                for (int j = 0; j < n; j++) {
                    rest = rest * fall + blow[j];
                    blow[j] = rest * norm * (0.5f + 0.866f * NOISE[dice + j]);
                }
            } else rest = 0;
            kick[i] = rest;
            for (int q = 0; q < grain.modes().length && m < modes; q++, m++) {
                float y1 = m1[m], y2 = m2[m], b = hit[m], p = a1[m], r = a2[m];
                for (int j = 0; j < n; j++) {
                    float y = p * y1 + r * y2 + b * blow[j];
                    y2 = y1;
                    y1 = y;
                    to[from + j] += y;
                }
                m1[m] = Math.abs(y1) < 1e-15f ? 0 : y1;
                m2[m] = Math.abs(y2) < 1e-15f ? 0 : y2;
            }
        }
    }
}
