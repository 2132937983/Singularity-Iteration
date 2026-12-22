// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.field;

/**
 * How much the field may cost. LOW draws the light at half size and leaves the glow, the bending and the motion of the picture
 * out: every shape is still there. AUTO starts at HIGH and goes by the time the graphics card took, slowly, so that it does not
 * swing: a step up that had to be taken back soon is tried again only after twice the time. No Minecraft class here.
 */
public final class FieldQuality {
    public enum Level { AUTO, LOW, MEDIUM, HIGH }

    /** Milliseconds of one frame above which AUTO steps down, and below which it steps up again. */
    static final double SLOW = 3.2, FAST = 1.1;
    /** Frames in a row before a step: down soon, up late. */
    static final int DOWN_AFTER = 40, UP_AFTER = 600;
    /** Frames after a step up in which a step down means that it was too much, and how far the waiting may grow. */
    static final int TRIAL = 3000, LONGEST = UP_AFTER * 32;

    private Level level = Level.HIGH;
    private double mean = -1;
    private int slow, fast, patience = UP_AFTER, sinceUp = TRIAL;

    /** What to draw with now. */
    public Level level(Level wanted) {
        if (wanted != Level.AUTO) {
            level = wanted;
            slow = fast = 0;
            return wanted;
        }
        return level;
    }

    /** The time of one frame of the field in milliseconds; only counts in AUTO. */
    public void measured(double ms) {
        if (!(ms >= 0) || ms > 1000) return;
        mean = mean < 0 ? ms : mean + (ms - mean) * 0.1;
        if (sinceUp < TRIAL && ++sinceUp == TRIAL) patience = UP_AFTER;   // it holds
        slow = mean > SLOW ? slow + 1 : 0;
        fast = mean < FAST ? fast + 1 : 0;
        if (slow >= DOWN_AFTER && level.ordinal() > Level.LOW.ordinal()) {
            if (sinceUp < TRIAL) patience = Math.min(LONGEST, patience * 2);
            sinceUp = TRIAL;
            step(-1);
        } else if (fast >= patience && level.ordinal() < Level.HIGH.ordinal()) {
            sinceUp = 0;
            step(1);
        }
    }

    private void step(int by) {
        level = Level.values()[level.ordinal() + by];
        slow = fast = 0;
        mean = -1;
    }

    public double mean() { return Math.max(0, mean); }

    /** Samples of the motion of the picture. */
    public static int taps(Level l) { return l == Level.HIGH ? 12 : l == Level.MEDIUM ? 7 : 0; }

    /** Steps of the glow, each half the size of the one before. */
    public static int glow(Level l) { return l == Level.HIGH ? 5 : l == Level.MEDIUM ? 4 : 0; }

    public static int detail(Level l) { return l == Level.HIGH ? 2 : l == Level.MEDIUM ? 1 : 0; }
}
