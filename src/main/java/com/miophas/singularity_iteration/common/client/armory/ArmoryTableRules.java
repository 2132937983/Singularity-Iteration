// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

/**
 * 0.1.11.290: the rules of the Armory holo table. Pure (java.* only).
 * <ul>
 *   <li><b>Hologram:</b> the table projects one suit at a time. After a unit install that suit stays for
 *       {@link #INSTALL_TICKS}; otherwise the stored suits take turns, {@link #TURN_TICKS} each (one turn of the
 *       hologram) ({@link #featured}).</li>
 *   <li><b>Keys:</b> six keys in the comb on the front, one per suit; how far a key stands out tells the state of its suit
 *       ({@link #status}, {@link #key}), with power or without.</li>
 *   <li><b>Arms:</b> two folding arms on the back corners reach over the hologram while the table repairs or installs a
 *       unit ({@link #armPose}); {@link #approach} eases them in and out.</li>
 * </ul>
 */
public final class ArmoryTableRules {
    private ArmoryTableRules() {}

    /** Ticks a stored suit stays on the table (one turn of the hologram). */
    public static final int TURN_TICKS = 200;
    /** Ticks the installed suit stays on the table after a unit install; the arms work for {@link #INSTALL_WORK} of them. */
    public static final int INSTALL_TICKS = 100, INSTALL_WORK = 50;
    /** Tick of the install when the unit reaches the chest (the flash). */
    public static final int INSTALL_FLASH = 34;
    /** Hologram scale (an armour stand is two blocks tall). */
    public static final float HOLO_SCALE = 0.42F;
    /** Arm work blend per tick. */
    public static final float ARM_RATE = 0.08F;

    public static final int EMPTY = 0, HOME = 1, OUT = 2, WORKING = 3;
    /** 0.1.11.304 (Wingman combat C1): shot down, under repair (a slow green breath). */
    public static final int REPAIR = 4;

    /**
     * Suit shown at game time {@code time}: the suit that got a unit within {@link #INSTALL_TICKS}, else the stored suits
     * ({@code stored} bit per suit) in turn, else -1.
     */
    public static int featured(int stored, int installSet, long installTime, long time) {
        if (installSet >= 0 && time - installTime >= 0 && time - installTime < INSTALL_TICKS) return installSet;
        int n = Integer.bitCount(stored & 0x3F);
        if (n == 0) return -1;
        int k = (int) Math.floorMod(time / TURN_TICKS, (long) n);
        for (int set = 0; set < 6; set++) {
            if ((stored >> set & 1) == 0) continue;
            if (k-- == 0) return set;
        }
        return -1;
    }

    /** Status light of a suit: out as a Wingman, being serviced, stored, or empty. */
    public static int status(boolean stored, boolean wingman, boolean servicing) {
        return status(stored, wingman, servicing, false);
    }

    /** 0.1.11.304: as {@link #status(boolean, boolean, boolean)}; a suit shot down shows {@link #REPAIR} while it is repaired. */
    public static int status(boolean stored, boolean wingman, boolean servicing, boolean repairing) {
        if (wingman) return OUT;
        if (repairing && stored) return REPAIR;
        if (!stored) return EMPTY;
        return servicing ? WORKING : HOME;
    }

    /**
     * 0.1.11.445: how high the top of a key stands (block pixels over the floor): down in the comb for an empty place, out by its
     * {@code ready} part (0..1: charge and repair) for a suit at home, all the way out while the suit flies as a Wingman.
     */
    public static float key(int status, float ready) {
        return switch (status) {
            case EMPTY -> 14.9F;
            case OUT -> 19.0F;
            default -> 16.0F + 1.4F * Math.max(0F, Math.min(1F, ready));
        };
    }

    /** One step of a key towards {@code target}: it slides, it does not jump. */
    public static float slide(float now, float target, float ticks) {
        float step = 0.25F * Math.max(0F, ticks);
        return Math.abs(target - now) <= step ? target : now + Math.signum(target - now) * step;
    }

    /** True while the arms work for an install at {@code age} ticks. */
    public static boolean installing(long age) {
        return age >= 0 && age < INSTALL_WORK;
    }

    /**
     * 0.1.11.466: the arms let go: with the hatch open by {@code r} (0..1) they swing out to the sides and up, and the way over the table is
     * free for what leaves it or comes back.
     */
    public static void release(float r, int side, float[] out) {
        float e = r * r * (3 - 2 * r);
        out[0] += (-side * 0.85F - out[0]) * e;
        out[1] += (0.12F - out[1]) * e;
        out[2] += (-0.95F - out[2]) * e;
    }

    /** One step of the arm blend towards {@code target} (0 folded, 1 working). */
    public static float approach(float now, float target, float ticks) {
        float step = ARM_RATE * Math.max(0F, ticks);
        return now < target ? Math.min(target, now + step) : Math.max(target, now - step);
    }

    /**
     * Arm pose at work blend {@code w} (0..1) and time {@code t}: {shoulder yaw toward the centre, shoulder pitch, elbow
     * pitch} in radians; pitch positive leans back, the elbow is relative to the upper arm. {@code side} -1 left, +1 right.
     */
    public static void armPose(float w, float t, int side, float[] out) {
        float e = w * w * (3 - 2 * w);
        float wob = e * (float) Math.sin(t * 0.45F + side * 1.7F);
        // 0.1.11.301 (AR1 b arms, 3 px tool): folded upright inside the block, at work the tool tips reach the hologram's chest
        out[0] = side * (0.50F * e + 0.1F * e * (float) Math.sin(t * 0.27F + side));
        out[1] = -0.25F * e;
        out[2] = -2.60F + (-1.60F + 2.60F) * e + 0.14F * wob;
        out[1] += 0.05F * wob;
    }
}
