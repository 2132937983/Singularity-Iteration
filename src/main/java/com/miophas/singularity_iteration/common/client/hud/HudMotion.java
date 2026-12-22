// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.hud;

/**
 * The visor hangs in front of the eye, not on it (0.1.11.444): it trails a turn of the head and sinks under load. That is what makes
 * a turn at speed feel heavy. A damped spring in units of the visor; the same at 30 and at 240 pictures a second.
 */
public final class HudMotion {
    private static final float STIFF = 190, DAMP = 24, STEP = 1 / 120F, FAR = 11;
    public float x, y;
    private float vx, vy;

    /**
     * @param seconds since the last picture
     * @param yaw     turn of the view to the right, radians a second
     * @param pitch   turn of the view downwards, radians a second
     * @param side    acceleration to the right, blocks a second squared
     * @param lift    acceleration upwards
     * @param amount  0 none (the visor is fixed), 1 normal
     */
    public void step(float seconds, float yaw, float pitch, float side, float lift, float amount) {
        if (amount <= 0 || seconds > 0.5F || Float.isNaN(x + y)) {
            x = y = vx = vy = 0;
            return;
        }
        float tx = far(-yaw * 2.6F - side * 0.05F) * amount, ty = far(-pitch * 2.4F + lift * 0.10F) * amount;
        for (float left = seconds; left > 1.0E-5F; left -= STEP) {
            float dt = Math.min(STEP, left);
            vx += ((tx - x) * STIFF - vx * DAMP) * dt;
            vy += ((ty - y) * STIFF - vy * DAMP) * dt;
            x += vx * dt;
            y += vy * dt;
        }
    }

    /** Never further than {@link #FAR}, without a hard stop. */
    private static float far(float v) { return FAR * (float) Math.tanh(v / FAR); }
}
