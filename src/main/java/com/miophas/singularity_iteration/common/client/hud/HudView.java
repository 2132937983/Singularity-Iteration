// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.hud;

/**
 * The size of the visor (0.1.11.444). It measures in units of its own: the height of the screen is about 360 of them whatever the
 * GUI scale is, so the visor looks the same on every screen and only its own option changes it. The hotbar and the hearts do follow
 * the GUI scale: {@link #gui} converts, and the visor keeps clear of them.
 *
 * @param pxW      width of the window in pixels
 * @param pxH      height of the window in pixels
 * @param guiScale pixels of one GUI pixel
 * @param unit     pixels of one unit
 */
public record HudView(int pxW, int pxH, float guiScale, float unit) {
    /** Units of a normal screen from top to bottom. */
    public static final float HEIGHT = 360;
    /** Below this a stroke is thinner than a pixel and words do not fit. */
    private static final float LEAST = 1.8F;

    public static HudView of(int pxW, int pxH, double guiScale, float size) {
        return new HudView(pxW, pxH, (float) guiScale, Math.max(LEAST, Math.max(2F, pxH / HEIGHT) * size));
    }

    public float w() { return pxW / unit; }
    public float h() { return pxH / unit; }
    /** GUI pixels in units. */
    public float gui(float v) { return v * guiScale / unit; }

    /** Half the width the visor uses: on a very wide screen its ends come in, so the eye finds them. */
    public float reach() { return Math.min(w() * 0.5F - 8, h() * 0.98F); }

    /**
     * Whole screen pixels of one pixel of the font, for words about {@code size} units high. The font of the visor has 16 rows: at
     * whole steps no row is lost, which is what makes small Chinese characters readable.
     */
    public int step(float size) {
        float s = size * unit / 16F;
        // between one and two the larger one wins early: twice as large can be read, half as large cannot
        return s < 2 ? s < 1.3F ? 1 : 2 : Math.round(s);
    }
    /** The height that {@link #step} really gives, in units. */
    public float textHeight(float size) { return step(size) * 16F / unit; }

    /** The offset in units from the middle where the visor may begin beside the hotbar; {@code left}: the off-hand slot or the bar of the attack is there. */
    public float besideHotbar(boolean extra) { return gui(91 + (extra ? 34 : 6)); }

    /** Room on one side of the hotbar. */
    public float wing(boolean extra) { return reach() - besideHotbar(extra); }
}
