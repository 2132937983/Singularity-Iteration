// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.dsp;

import java.util.Arrays;

/**
 * What a recording says about itself.
 *
 * @param loudness   ITU-R BS.1770 loudness in LUFS; of a single sound, its loudest tenth of a second
 * @param bands      share of the power in the low, middle and high band (adds up to 1)
 * @param sharpness  share of the weighted power between 2 and 5 kHz, where long exposure tires the ear most
 * @param hum        frequency of the strongest steady tone below 1 kHz, 0 without one
 * @param cycle      length of the working rhythm in seconds, 0 when the recording has none
 * @param rhythm     how clear the rhythm is, 0..1
 * @param jumps      places from which the loop may go on elsewhere (see {@link Jump}), in order of {@code from}
 */
public record SampleAnalysis(double loudness, double[] bands, double sharpness, double hum, double cycle, double rhythm, Jump[] jumps) {

    /**
     * From sample {@code from} the loop can go on at {@code to} without a listener noticing: the sound of the tenth of a second
     * before and after is the same, and a rhythmic machine stays in step. {@code match} is the correlation of the two waves.
     */
    public record Jump(int from, int to, float match) {}

    private static final int WINDOW = 1024, FEATURES = 12;
    private static final double HOP = 0.01;

    static SampleAnalysis of(float[] signal, int rate, boolean loop) {
        double[] weighted = new double[2];
        double loudness = loudness(signal, rate, loop, weighted);
        int hop = (int) Math.round(rate * HOP), frames = Math.max(1, signal.length / hop);
        float[][] shape = new float[frames][FEATURES];
        double[] bands = new double[3];
        Fft fft = new Fft(WINDOW);
        float[] re = new float[WINDOW], im = new float[WINDOW], power = new float[WINDOW / 2];
        double hz = rate / (double) WINDOW;
        for (int t = 0; t < frames; t++) {
            fft.power(signal, t * hop - WINDOW / 2, re, im, power);
            for (int i = 1; i < WINDOW / 2; i++) {
                double f = i * hz;
                bands[f < Dsp.LOW_HZ ? 0 : f < Dsp.HIGH_HZ ? 1 : 2] += power[i];
                int feature = (int) (FEATURES * Math.log(f / 50) / Math.log(12_000 / 50.));
                if (feature >= 0 && feature < FEATURES) shape[t][feature] += power[i];
            }
        }
        double total = Math.max(1e-12, bands[0] + bands[1] + bands[2]);
        for (int i = 0; i < 3; i++) bands[i] /= total;
        double peak = 1e-9;
        for (float[] frame : shape) for (float p : frame) peak = Math.max(peak, p);
        for (float[] frame : shape) for (int i = 0; i < FEATURES; i++) frame[i] = (float) (10 * Math.log10(frame[i] / peak + 1e-6));
        double[] rhythm = loop ? rhythm(shape) : new double[2];
        Jump[] jumps = loop ? jumps(signal, shape, rate, hop, rhythm[1] > 0.35 ? rhythm[0] : 0) : new Jump[0];
        return new SampleAnalysis(loudness, bands, weighted[1] / Math.max(1e-12, weighted[0]), hum(signal, rate), rhythm[0], rhythm[1], jumps);
    }

    /** Fills {weighted power, weighted power between 2 and 5 kHz} and returns the loudness. */
    private static double loudness(float[] signal, int rate, boolean loop, double[] weighted) {
        Biquad shelf = new Biquad().highShelf(1682, 0.7072, 4, rate), high = new Biquad().highPass(38.1, 0.5003, rate);
        Biquad harsh = new Biquad().bandPass(3200, 1.05, rate);
        int block = rate / 10;
        double sum = 0, sharp = 0, part = 0, most = 0;
        for (int i = 0; i < signal.length; i++) {
            double y = high.next(shelf.next(signal[i]));
            double h = harsh.next((float) y);
            sum += y * y;
            sharp += h * h;
            part += y * y;
            if ((i + 1) % block == 0) { most = Math.max(most, part / block); part = 0; }
        }
        weighted[0] = sum / signal.length;
        weighted[1] = sharp / signal.length;
        return -0.691 + Dsp.powerDb(loop ? weighted[0] : Math.max(most, weighted[0]));
    }

    /** {seconds, clearness} of the strongest repetition of the attacks. */
    private static double[] rhythm(float[][] shape) {
        int n = shape.length;
        double[] onset = new double[n];
        double mean = 0;
        for (int t = 0; t < n; t++) {
            float[] now = shape[t], before = shape[(t + n - 1) % n];
            for (int i = 0; i < FEATURES; i++) onset[t] += Math.max(0, now[i] - before[i] - 0.5);
            mean += onset[t] / n;
        }
        double energy = 1e-9;
        for (int t = 0; t < n; t++) { onset[t] -= mean; energy += onset[t] * onset[t]; }
        int least = 12, most = Math.min(n / 2, 400);
        if (most <= least) return new double[2];
        double[] same = new double[most + 1];
        double best = 0;
        for (int lag = least; lag <= most; lag++) {
            double sum = 0;
            for (int t = 0; t < n; t++) sum += onset[t] * onset[(t + lag) % n];
            same[lag] = sum / energy;
            best = Math.max(best, same[lag]);
        }
        for (int lag = least + 1; lag < most; lag++)   // the shortest repetition nearly as clear as the clearest
            if (same[lag] >= 0.85 * best && same[lag] >= same[lag - 1] && same[lag] >= same[lag + 1]) return new double[] {lag * HOP, Math.clamp(best, 0, 1)};
        return new double[2];
    }

    private static double hum(float[] signal, int rate) {
        int size = 16384;
        while (size > signal.length && size > 1024) size /= 2;
        Fft fft = new Fft(size);
        float[] re = new float[size], im = new float[size], power = new float[size / 2], sum = new float[size / 2];
        int parts = Math.clamp(signal.length / size * 2, 1, 24);
        for (int p = 0; p < parts; p++) {
            fft.power(signal, (int) ((long) p * signal.length / parts), re, im, power);
            for (int i = 0; i < sum.length; i++) sum[i] += power[i];
        }
        double hz = rate / (double) size;
        int from = (int) Math.ceil(35 / hz), to = Math.min(sum.length - 2, (int) (1000 / hz)), best = 0;
        for (int i = from; i < to; i++) if (sum[i] > sum[i - 1] && sum[i] >= sum[i + 1] && (best == 0 || sum[i] > sum[best])) best = i;
        if (best == 0) return 0;
        double around = 0;   // a tone stands well above the noise beside it
        int side = Math.max(4, (int) (18 / hz)), counted = 0;
        for (int i = Math.max(1, best - side); i <= Math.min(sum.length - 1, best + side); i++)
            if (Math.abs(i - best) > 3) { around += sum[i]; counted++; }
        if (counted == 0 || sum[best] < 8 * around / counted) return 0;
        double a = Math.log(sum[best - 1] + 1e-12), b = Math.log(sum[best] + 1e-12), c = Math.log(sum[best + 1] + 1e-12);
        double offset = a - 2 * b + c == 0 ? 0 : 0.5 * (a - c) / (a - 2 * b + c);
        return (best + Math.clamp(offset, -0.5, 0.5)) * hz;
    }

    private static final int NEAR = 12, WANTED = 40;

    /** Pairs of places whose surroundings sound the same: the loop wanders between them and does not repeat. */
    private static Jump[] jumps(float[] signal, float[][] shape, int rate, int hop, double cycle) {
        int n = shape.length;
        if (n < 250) return new Jump[0];
        record Pair(int from, int to, double distance) {}
        var found = new java.util.ArrayList<Pair>();
        float[] row = new float[n];
        for (int lag = 80; lag <= n - 80; lag++) {
            if (cycle > 0) {   // a rhythmic machine may only move by whole strokes
                double strokes = lag * HOP / cycle;
                if (Math.abs(strokes - Math.rint(strokes)) * cycle > 0.011) continue;
            }
            for (int t = 0; t < n; t++) {
                float[] a = shape[t], b = shape[(t + lag) % n];
                float d = 0;
                for (int i = 0; i < FEATURES; i++) d += (a[i] - b[i]) * (a[i] - b[i]);
                row[t] = d / FEATURES;
            }
            double sum = 0;
            for (int t = -NEAR; t < NEAR; t++) sum += row[Math.floorMod(t, n)];
            int best = -1;
            double least = Double.MAX_VALUE;
            for (int t = 0; t < n; t++) {
                if (sum < least) { least = sum; best = t; }
                sum += row[(t + NEAR) % n] - row[Math.floorMod(t - NEAR, n)];
            }
            found.add(new Pair(best, (best + lag) % n, least / (2 * NEAR)));
        }
        found.sort(java.util.Comparator.comparingDouble(Pair::distance));
        var chosen = new java.util.ArrayList<Jump>();
        int[] used = new int[n / 25 + 1];
        for (Pair pair : found) {
            if (pair.distance > 36 || chosen.size() >= WANTED) break;   // 6 dB apart on average: no longer the same sound
            if (used[pair.from / 25] >= 3) continue;                       // spread over the whole recording
            used[pair.from / 25]++;
            chosen.add(align(signal, pair.from * hop, pair.to * hop, rate));
        }
        Jump[] out = chosen.toArray(Jump[]::new);
        Arrays.sort(out, java.util.Comparator.comparingInt(Jump::from));
        return out;
    }

    /** Moves the landing by up to 6 ms, so that the two waves are in phase. */
    private static Jump align(float[] signal, int from, int to, int rate) {
        int reach = rate * 6 / 1000, size = 1200, n = signal.length, best = 0;
        double most = -2;
        for (int shift = -reach; shift <= reach; shift += 2) {
            double ab = 0, aa = 1e-9, bb = 1e-9;
            for (int i = 0; i < size; i += 3) {
                float a = signal[(from + i) % n], b = signal[Math.floorMod(to + shift + i, n)];
                ab += a * b; aa += a * a; bb += b * b;
            }
            double match = ab / Math.sqrt(aa * bb);
            if (match > most) { most = match; best = shift; }
        }
        return new Jump(from, Math.floorMod(to + best, n), (float) most);
    }

    /** A loop whose end does not meet its start gets a 30 ms cross fade, once, when it loads. */
    static float[] closeSeam(float[] signal, int rate) {
        int n = signal.length, fade = rate * 30 / 1000;
        if (n < rate) return signal;
        double step = 0;
        for (int i = 1; i < n; i++) step += Math.abs(signal[i] - signal[i - 1]);
        step = Math.max(1e-5, step / (n - 1));
        if (Math.abs(signal[0] - signal[n - 1]) < 6 * step) return signal;
        float[] out = Arrays.copyOf(signal, n - fade);
        for (int i = 0; i < fade; i++) {
            float in = (float) Math.sin((i + 0.5) / fade * Math.PI / 2), away = (float) Math.cos((i + 0.5) / fade * Math.PI / 2);
            out[i] = signal[i] * in + signal[n - fade + i] * away;
        }
        return out;
    }
}
