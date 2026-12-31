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
        if (loop) signal = SampleAnalysis.closeSeam(signal, rate);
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

    public int bytes() { return data.length * 2; }
    public double seconds() { return length / (double) rate; }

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
