// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.dsp;

/**
 * The virtual loudspeakers: eight around the listener, one above, one below, and one inside the helmet. The ten of the world
 * stand still while the head turns, so OpenAL (and its HRTF, when the player has it on) follows every turn without a delay, and
 * the number of OpenAL sources stays the same however many machines run. What the listener wears or hears over the radio
 * comes from the helmet and has no direction.
 *
 * <p>A machine is a matrix of power per loudspeaker and band. Several paths of one machine, and several machines that share one
 * recording, add up in it: a voice that stands for thirty distant machines still comes from thirty directions.
 */
public final class Speakers {
    private Speakers() {}

    public static final int RING = 8, UP = 8, DOWN = 9, WORLD = 10, HEAD = 10, COUNT = 11;
    /** Length of a power or gain matrix: {@code speaker * BANDS + band}. */
    public static final int MATRIX = COUNT * Dsp.BANDS;

    /** World direction of a loudspeaker (x east, y up, z south). */
    public static float[] direction(int speaker) {
        if (speaker == UP) return new float[] {0, 1, 0};
        if (speaker == DOWN) return new float[] {0, -1, 0};
        if (speaker == HEAD) return new float[3];
        double a = speaker * Math.PI / 4;
        return new float[] {(float) Math.cos(a), 0, (float) Math.sin(a)};
    }

    /**
     * Adds a source in the direction (dx, dy, dz) to a power matrix. {@code spread} 0 is a point, 1 surrounds the listener.
     * The shares of the loudspeakers always add up to the given power.
     */
    public static void add(float[] matrix, double dx, double dy, double dz, double spread, double low, double mid, double high) {
        double flat = Math.sqrt(dx * dx + dz * dz), length = Math.sqrt(flat * flat + dy * dy);
        if (length < 1e-6) { spread = 1; length = 1; }
        // A sound straight above or below still needs some of the ring: heads locate poorly there.
        double rise = 0.85 * dy / length, vertical = rise * rise;
        double point = 1 - spread, even = spread / WORLD;
        double place = Math.atan2(dz, dx) / (Math.PI / 4);
        if (place < 0) place += RING;
        int first = (int) place % RING, second = (first + 1) % RING;
        double turn = Math.sin((place - Math.floor(place)) * Math.PI / 2), right = turn * turn;
        for (int s = 0; s < WORLD; s++) {
            double share = even;
            if (s == first) share += point * (1 - vertical) * (1 - right);
            else if (s == second) share += point * (1 - vertical) * right;
            else if (s == (rise > 0 ? UP : DOWN)) share += point * vertical;
            if (share <= 0) continue;
            matrix[s * 3] += (float) (share * low);
            matrix[s * 3 + 1] += (float) (share * mid);
            matrix[s * 3 + 2] += (float) (share * high);
        }
    }

    /** Adds a sound that the listener carries along. */
    public static void addHead(float[] matrix, double low, double mid, double high) {
        matrix[HEAD * 3] += (float) low;
        matrix[HEAD * 3 + 1] += (float) mid;
        matrix[HEAD * 3 + 2] += (float) high;
    }

    /** Adds a sound without a direction: the ring and the floor, as a building that hums. */
    public static void addAround(float[] matrix, double low) {
        for (int s = 0; s < RING; s++) matrix[s * 3] += (float) (low * 0.085);
        matrix[DOWN * 3] += (float) (low * 0.32);
    }
}
