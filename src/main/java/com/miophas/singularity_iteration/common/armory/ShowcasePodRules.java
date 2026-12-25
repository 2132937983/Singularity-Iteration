package com.miophas.singularity_iteration.common.armory;

/**
 * 0.1.11.292: rules of the glass display pod (the Armor Showcase): which Armory may use it as a launch pod, and the numbers its
 * renderer follows (turntable, figure size, accent colour, charge lights).
 */
public final class ShowcasePodRules {
    private ShowcasePodRules() {}

    /** A pod becomes the launch point of an Armory suit only within this many blocks of the Armory (same dimension). */
    public static final int POD_RANGE = 16;
    /** One turn of the turntable while powered, ticks. */
    public static final float SPIN_TICKS = 160F;
    /** The mannequin turns to a player this close (blocks), when the turntable is not powered. */
    public static final double FACE_RANGE = 3.0;
    /** Size and height of the figure on the turntable (blocks above the base of the pod). 0.1.11.445: at 0.64 the tallest suits stuck in the cap. */
    public static final float FIGURE_SCALE = 0.56F, FIGURE_Y = 9F / 16F;
    /** Number of charge lights on the front of the base. */
    public static final int LEDS = 10;
    /** Accent colours: quantum, nano, anything else. */
    public static final int QUANTUM = 0x9FDCFF, NANO = 0x7CFFB2, CYAN = 0x55D8FF;

    /** True when an Armory {@code distSqr} away (squared blocks) may register this pod. */
    public static boolean inRange(boolean sameDimension, double distSqr) {
        return sameDimension && distSqr <= (double) POD_RANGE * POD_RANGE;
    }

    /** Accent colour for the registry path of the chest piece (or another piece) of the shown suit. */
    public static int accent(String path) {
        if (path.contains("quantum")) return QUANTUM;
        if (path.contains("nano")) return NANO;
        return CYAN;
    }

    /** Charge lights lit for the average charge {@code fraction} (0..1) of the shown pieces; none when below 0 (no electric piece). */
    public static int leds(float fraction) {
        if (fraction < 0) return 0;
        return Math.max(fraction > 0 ? 1 : 0, Math.min(LEDS, Math.round(fraction * LEDS)));
    }

    /**
     * Yaw (degrees) of the mannequin going {@code ticks} towards {@code target} from {@code now}, the short way round, at most
     * 9 degrees a tick.
     */
    public static float turnTowards(float now, float target, float ticks) {
        float d = ((target - now) % 360F + 540F) % 360F - 180F;
        float step = 9F * Math.max(0F, ticks);
        if (Math.abs(d) <= step) return target;
        return now + Math.signum(d) * step;
    }
}
