// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.armory.ArmoryFlight;

/**
 * 0.1.10.31 (A-6): the flight effects of an Armory piece. Pure; {@code PieceFx} draws with it.
 * <ul>
 *   <li><b>Ion trail:</b> the last {@link #TRAIL_POINTS} tick positions of a flying piece make a ribbon that narrows and
 *       fades towards its end; points older than {@link #TRAIL_TICKS} ticks or slower than {@link #TRAIL_SPEED} are dropped.</li>
 *   <li><b>Re-entry glow:</b> a piece that comes down fast from high above its wearer (the far summon starts in the sky)
 *       glows white-orange: the product of a speed term, a descent term (how steeply it falls) and a height term (blocks
 *       above the dock point), each a smooth step.</li>
 * </ul>
 */
public final class PieceFxRules {
    private PieceFxRules() {}

    public static final int TRAIL_POINTS = 14;
    public static final int TRAIL_TICKS = 16;
    public static final float TRAIL_SPEED = 0.25F;
    public static final float TRAIL_WIDTH = 0.16F;
    /** Re-entry: speed (blocks a tick) where the glow starts and the span to full; the same for the descent and the height. */
    public static final float GLOW_SPEED = 0.7F, GLOW_SPEED_SPAN = 0.45F;
    public static final float GLOW_DESCENT = 0.3F, GLOW_DESCENT_SPAN = 0.35F;
    public static final float GLOW_HEIGHT = 9F, GLOW_HEIGHT_SPAN = 6F;

    static float smooth(double x) {
        double t = Math.max(0, Math.min(1, x));
        return (float) (t * t * (3 - 2 * t));
    }

    /**
     * Re-entry glow 0..1 of a piece moving {@code speed} blocks a tick with the vertical speed {@code vy} (negative: down),
     * {@code height} blocks above its dock point.
     */
    public static float reentry(double speed, double vy, double height) {
        if (speed < 1.0E-6) return 0F;
        return smooth((speed - GLOW_SPEED) / GLOW_SPEED_SPAN) * smooth((-vy / speed - GLOW_DESCENT) / GLOW_DESCENT_SPAN)
            * smooth((height - GLOW_HEIGHT) / GLOW_HEIGHT_SPAN);
    }

    /** The colour of a drawn blade that says none of its own. */
    public static final int BLADE = 0x3EE8FF;

    /**
     * 0.1.11.467: how far a drawn blade has turned round its own length (degrees), {@code ticks} after its flight: it hangs still at
     * first and has gone round once when the hand has it.
     */
    public static float bladeSpin(float ticks) {
        float from = ArmoryFlight.HOVER_TICKS * 0.55F;
        return 360F * smooth((ticks - from) / (ArmoryFlight.HOVER_TICKS + ArmoryFlight.SNAP_TICKS - from));
    }

    /** The light of a blade of this colour, each 0..1: a dark one is lifted, a black one has the light of {@link #BLADE}. */
    public static float[] light(int rgb) {
        float r = (rgb >> 16 & 255) / 255F, g = (rgb >> 8 & 255) / 255F, b = (rgb & 255) / 255F, most = Math.max(r, Math.max(g, b));
        if (most < 0.25F) return light(BLADE);
        float lift = most < 0.75F ? 0.85F / most : 1;
        return new float[]{Math.min(1, r * lift), Math.min(1, g * lift), Math.min(1, b * lift)};
    }

    /** Alpha of the trail at point {@code i} (0 = the piece) of {@code n} points. */
    public static float trailAlpha(int i, int n) {
        if (n < 2) return 0F;
        float k = i / (float) (n - 1);
        return (1 - k) * (1 - k);
    }

    /** Half width of the trail at point {@code i} of {@code n}. */
    public static float trailHalfWidth(int i, int n) {
        if (n < 2) return 0F;
        return TRAIL_WIDTH * 0.5F * (1 - 0.7F * i / (float) (n - 1));
    }
}
