// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.dsp;

/** The last word: the sum of all loudspeakers never clips. It sees one block ahead, so nothing is cut off, only let down in time. */
final class Limiter {
    private static final float CEILING = 0.89f;
    private final float[][] late = new float[Speakers.COUNT][Dsp.BLOCK];
    private float limit = 1, next = 1;

    /** Changes the block in place; it comes out one block later. */
    void run(float[][] speakers) {
        float peak = 0;
        for (int i = 0; i < Dsp.BLOCK; i++) {
            float sum = 0;
            for (int s = 0; s < Speakers.COUNT; s++) sum += speakers[s][i];
            peak = Math.max(peak, Math.abs(sum));
        }
        float need = peak > CEILING ? CEILING / peak : 1;
        // The block that leaves now must already be on its way down when the next one is loud.
        float leave = Math.min(next, need), last = limit;
        limit = leave < last ? leave : last + (leave - last) * Dsp.glide(0.3);
        next = need;
        for (int s = 0; s < Speakers.COUNT; s++) {
            float[] now = speakers[s], held = late[s];
            for (int i = 0; i < Dsp.BLOCK; i++) {
                float x = now[i];
                now[i] = Math.clamp(held[i] * (last + (limit - last) * i / Dsp.BLOCK), -1f, 1f);
                held[i] = x;
            }
        }
    }
}
