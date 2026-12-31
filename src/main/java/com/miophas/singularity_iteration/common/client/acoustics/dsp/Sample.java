// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.dsp;

/**
 * A decoded recording with everything the mixer has to know about it. The recordings describe themselves: loudness, balance,
 * hum, working rhythm and the places where one part flows into another are measured here when the file loads. A new or replaced
 * file (a resource pack too) needs no table of numbers beside it.
 */
public final class Sample {
    /** Mono, 16 bit. One sample before the first and three after the last: the loop goes on there, a single sound is silent. */
    final short[] data;
    public final String name;
    public final int length, rate;
    public final boolean loop;
    /** The gain that makes this recording as loud as every other one, about {@link #REFERENCE_LUFS}. */
    public final float level;
    public final SampleAnalysis info;
    /** 0.1.11.452: what this loop is a piece of, null for a recording; and the gain a performance of it needs. */
    final Score score;
    final float model;

    /** Seconds of a score that are worked out for whoever is far away, one of a crowd, or played by the game. */
    private static final double PIECE = 6;

    public static final double REFERENCE_LUFS = -23;
    private static final double FILE_LUFS = -26;

    public Sample(String name, float[] signal, int rate, boolean loop) { this(name, signal, rate, loop, null, 0); }

    /** A loop out of a score. It is a piece of its performance at full speed and nominal load. */
    public static Sample of(String name, Score score) {
        // Every tone and every stroke fits into the piece a whole number of times: no seam.
        double seconds = score.cycle() == null ? PIECE : Math.ceil(PIECE * score.cycle().hz()) / score.cycle().hz();
        int length = (int) Math.round(seconds * Dsp.RATE), fade = Dsp.RATE / 10;
        Synth synth = new Synth();
        synth.start(score.round(length / (double) Dsp.RATE), 0, name.hashCode());
        float[] block = new float[Dsp.BLOCK], signal = new float[length + fade + Dsp.BLOCK];
        for (int i = 0; i < 40; i++) synth.read(block, 1, 1, 1);
        for (int at = 0; at + Dsp.BLOCK <= signal.length; at += Dsp.BLOCK) {
            synth.read(block, 1, 1, 1);
            System.arraycopy(block, 0, signal, at, Dsp.BLOCK);
        }
        float[] loop = java.util.Arrays.copyOf(signal, length);
        // Steady tones meet themselves here, noise meets other noise: something between equal gain and equal power.
        for (int i = 0; i < fade; i++) {
            float in = (i + 0.5f) / fade, a = (float) Math.pow(in, 0.7), b = (float) Math.pow(1 - in, 0.7);
            loop[i] = signal[i] * a + signal[length + i] * b;
        }
        float peak = 1e-6f;
        for (float v : loop) peak = Math.max(peak, Math.abs(v));
        float scale = 0.9f / peak;
        for (int i = 0; i < length; i++) loop[i] *= scale;
        return new Sample(name, loop, Dsp.RATE, true, score, scale);
    }

    private Sample(String name, float[] signal, int rate, boolean loop, Score score, float scale) {
        if (signal.length < 64) signal = java.util.Arrays.copyOf(signal, 64);
        if (loop) {
            signal = SampleAnalysis.closeSeam(signal, rate);
            // Most loops have nothing above the middle of the hearing range: half the rate is half the memory.
            float[] half = rate >= 40_000 ? half(signal) : null;
            if (half != null) { signal = half; rate /= 2; }
        }
        this.name = name;
        this.length = signal.length;
        this.rate = rate;
        this.loop = loop;
        info = SampleAnalysis.of(signal, rate, loop);
        // The weighting of the norm is made for programmes; a pure hum at this level sounds softer than it says. And a nearly
        // silent file must not be raised into noise.
        level = Dsp.gain(Math.min(24, REFERENCE_LUFS - info.loudness() + 4 * info.bands()[0]));
        this.score = score;
        model = level * scale;
        data = new short[length + 4];
        for (int i = 0; i < length; i++) data[i + 1] = (short) Math.round(Math.clamp(signal[i], -1f, 1f) * 32767);
        if (loop) {
            data[0] = data[length];
            System.arraycopy(data, 1, data, length + 1, 3);
        }
    }

    /**
     * Writes the whole recording with a gain per band, as loud as 16 bits allow. Returns the gain that is still missing to the
     * right loudness.
     */
    public float bake(java.nio.ShortBuffer out, float low, float mid, float high) {
        float a = Dsp.pole(Dsp.LOW_HZ * 1.55, rate), b = Dsp.pole(Dsp.HIGH_HZ * 1.55, rate), l1 = 0, l2 = 0, t1 = 0, t2 = 0, peak = 1e-6f;
        float most = Math.max(1e-6f, Math.max(low, Math.max(mid, high)));
        float[] wave = new float[length];
        for (int i = 0; i < length; i++) {
            float v = data[i + 1] / 32768f;
            l1 += a * (v - l1);
            l2 += a * (l1 - l2);
            t1 += b * (v - t1);
            t2 += b * (t1 - t2);
            wave[i] = (l2 * low + (t2 - l2) * mid + (v - t2) * high) / most;
            peak = Math.max(peak, Math.abs(wave[i]));
        }
        float full = 0.97f / peak;
        for (float v : wave) out.put((short) Math.round(v * full * 32767));
        return most * level / full;
    }

    /** Whether it is worked out, not recorded. */
    public boolean modelled() { return score != null; }

    /**
     * The whole of it for the sound engine of the game, which knows no {@link #level}: a score as loud as the loops of the mod are
     * recorded, a recording as it is.
     */
    public void copy(java.nio.ShortBuffer out) {
        float gain = score == null ? 1 : Math.min(1, Dsp.gain(FILE_LUFS - info.loudness()));
        for (int i = 1; i <= length; i++) out.put((short) Math.round(data[i] * gain));
    }

    public int bytes() { return data.length * 2; }
    public double seconds() { return length / (double) rate; }

    /** The loop at half its rate, or null when something would be missing: more than a 30 000th of its power lies above. */
    private static float[] half(float[] x) {
        final int side = 23;
        float[] taps = new float[side + 1];
        double sum = 0;
        for (int k = 0; k <= side; k++) {
            double sinc = k == 0 ? 0.46 : Math.sin(Math.PI * 0.46 * k) / (Math.PI * k), window = 0.42 + 0.5 * Math.cos(Math.PI * k / (side + 1)) + 0.08 * Math.cos(2 * Math.PI * k / (side + 1));
            taps[k] = (float) (sinc * window);
            sum += taps[k] * (k == 0 ? 1 : 2);
        }
        for (int k = 0; k <= side; k++) taps[k] /= (float) sum;
        int n = x.length & ~1;
        float[] out = new float[n / 2];
        double all = 1e-12, lost = 0;
        for (int i = 0; i < n; i++) {
            float y = x[i] * taps[0];
            for (int k = 1; k <= side; k++) {
                int a = i - k, b = i + k;
                y += taps[k] * (x[a < 0 ? a + n : a] + x[b >= n ? b - n : b]);
            }
            float d = x[i] - y;
            all += x[i] * x[i];
            lost += d * d;
            if ((i & 1) == 0) out[i / 2] = y;
        }
        return lost > all / 30_000 ? null : out;
    }

    /** Signed 16-bit PCM, interleaved, to mono floats. */
    public static float[] mono(short[] pcm, int channels) {
        float[] out = new float[pcm.length / Math.max(1, channels)];
        for (int i = 0; i < out.length; i++) {
            int sum = 0;
            for (int c = 0; c < channels; c++) sum += pcm[i * channels + c];
            out[i] = sum / (32768f * channels);
        }
        return out;
    }
}
