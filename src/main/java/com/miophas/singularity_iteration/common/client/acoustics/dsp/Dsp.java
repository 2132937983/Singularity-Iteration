// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.dsp;

/**
 * 0.1.11.448: constants and small helpers of the machine mixer. Everything in this package is plain Java: no Minecraft and no
 * OpenAL class, so the same code runs in the game, in the unit tests and in the offline renderer.
 */
public final class Dsp {
    private Dsp() {}

    public static final int RATE = 48_000;
    /** Samples of one block (10 ms). Gains, pitches and filters move from block to block along a straight line. */
    public static final int BLOCK = 480;
    /** Low (body), middle (mechanism) and high (detail): the three bands every loss of the building is given in. */
    public static final int BANDS = 3;
    public static final float LOW_HZ = 250, HIGH_HZ = 2500;
    /** The frequencies the band losses are calculated for. */
    public static final double[] CENTRE_HZ = {110, 900, 5000};

    public static float gain(double db) { return (float) Math.pow(10, db / 20); }
    public static double db(double gain) { return 20 * Math.log10(Math.max(1e-9, gain)); }
    public static double fromDb(double db) { return Math.pow(10, db / 10); }
    public static double powerDb(double power) { return 10 * Math.log10(Math.max(1e-18, power)); }

    /** Coefficient of a one-pole low pass at {@code hz}. */
    public static float pole(double hz, double rate) { return (float) -Math.expm1(-2 * Math.PI * hz / rate); }

    /** How far a value moves to its target in one block with the time constant {@code seconds}. */
    public static float glide(double seconds) { return (float) -Math.expm1(-BLOCK / (double) RATE / Math.max(1e-4, seconds)); }

    public static double smooth(double x) {
        x = Math.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    /** A well mixed 64-bit hash. The identity of a machine follows from its place alone, so it survives a restart. */
    public static long mix(long x) {
        x = (x ^ (x >>> 30)) * 0xbf58476d1ce4e5b9L;
        x = (x ^ (x >>> 27)) * 0x94d049bb133111ebL;
        return x ^ (x >>> 31);
    }

    /** Eight bits of a hash as -1..1. */
    public static float signed(long hash, int shift) { return ((hash >>> shift) & 255) / 127.5f - 1; }
}
