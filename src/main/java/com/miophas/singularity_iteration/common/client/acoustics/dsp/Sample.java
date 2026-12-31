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

    public static final double REFERENCE_LUFS = -23;

    public Sample(String name, float[] signal, int rate, boolean loop) {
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
