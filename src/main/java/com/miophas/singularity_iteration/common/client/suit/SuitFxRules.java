// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

/**
 * 0.1.10.32 (plan C): the timing and shape rules of the full suit boot (A-5), the visor
 * light-up and the moving parts (S-8). Pure (java.* only).
 * <ul>
 *   <li><b>Visor:</b> the visor lights from its centre line to both sides at {@link #VISOR_SPEED} pixels a second, a bright
 *       front ahead of the lit part ({@link #visor}).</li>
 *   <li><b>Boot</b> (all pieces locked by the Armory): the suit light sweeps from the chest core (the power-on sweep), the
 *       field comes up from there with it, the visor lights after {@link #BOOT_VISOR_DELAY} seconds.</li>
 *   <li><b>Moving parts:</b> vents and shoulder plates ease open and shut ({@link #ease}): open in {@link #OPEN_TICKS},
 *       shut in {@link #SHUT_TICKS} ticks.</li>
 * </ul>
 */
public final class SuitFxRules {
    private SuitFxRules() {}

    /** Authored locks keep a whole shell together, even when its bevels cross the old dividing plane. */
    public static boolean front(float segment, float z, boolean helmet) {
        return segment == 1 || segment != 2 && z < (helmet ? -3.5F : 1F);
    }

    /** Projection axes of shaders/field/field.glsl facePlane: on a side read ZY, on top XZ, on the front XY. */
    public static int plane(float nx, float ny, float nz) {
        float x = Math.abs(nx), y = Math.abs(ny), z = Math.abs(nz);
        return x > y && x > z ? 0 : y > z ? 1 : 2;
    }

    // Nano: 13 cells per block, 8 sqrt(3) texels apart on the 64px mesh.
    // Quantum: 30 radians per block, 30 cycles on the interference texture.
    public static final float CELL_UV = (float) (13 * 8 * Math.sqrt(3) / (64 * 16));
    public static final float WAVE_UV = (float) (1 / (2 * Math.PI * 16));

    public static final float VISOR_SPEED = 14F;
    /** Half width of the visor, pixels: past it the sweep is done. */
    public static final float VISOR_HALF = 5F;
    public static final float BOOT_VISOR_DELAY = 0.25F;
    public static final float OPEN_TICKS = 6F, SHUT_TICKS = 12F;
    /** Vent slide (pixels) and shoulder slide (pixels up, back) at full opening. */
    public static final float VENT_SLIDE = 0.9F, SHOULDER_UP = 0.4F, SHOULDER_BACK = 0.5F;

    /** Strength (0.35..1) on the surface from the absorbed share of a hit (0..1). */
    public static float rippleStrength(float absorbedShare) {
        return Math.max(0.35F, Math.min(1F, 0.35F + 0.65F * absorbedShare));
    }

    /**
     * Visor light multiplier at {@code absX} pixels from the centre line, {@code since} seconds after the light-up started
     * (negative: no light-up running, 1): dark ahead of the front, a bright front, lit behind it.
     */
    public static float visor(float absX, float since) {
        if (since < 0) return 1F;
        float front = since * VISOR_SPEED;
        if (front > VISOR_HALF + 2F) return 1F;
        float d = absX - front;
        if (d > 0.5F) return 0.12F;
        return 1F + 0.9F * (float) Math.exp(-((d + 0.25F) / 0.6F) * ((d + 0.25F) / 0.6F));
    }

    /** One tick of a moving part towards {@code target} (0 shut, 1 open). */
    public static float ease(float current, boolean open) {
        return open ? Math.min(1F, current + 1F / OPEN_TICKS + 1.0E-4F) : Math.max(0F, current - 1F / SHUT_TICKS - 1.0E-4F);
    }

    /** Smooth step of a moving part for drawing (0..1). */
    public static float smooth(float v) {
        float t = Math.max(0F, Math.min(1F, v));
        return t * t * (3 - 2 * t);
    }
}
