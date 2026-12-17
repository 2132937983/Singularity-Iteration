// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine;

import net.minecraft.nbt.CompoundTag;

/**
 * 0.1.11.255: the range of the miners, as a radius in blocks round the machine. The scanner sets the largest one, the
 * slider of the screen chooses one up to it.
 */
public final class MinerRange {
    private MinerRange() {}

    /** A choice that is no radius: always the largest one (new machines), or the one before 0.1.11.255 (machines saved then). */
    public static final int FULL = -1, OLD = -2;
    /** Ores this many blocks of tunnel away take one step of the basic miner; each {@link #MORE} begun after that one more. */
    public static final int FREE = 12, MORE = 6;

    /** The radius for a choice; {@code old} is the largest one before 0.1.11.255. 0 without a scanner. */
    public static int radius(int choice, int max, int old) {
        if (max <= 0) return 0;
        return switch (choice) {
            case FULL -> max;
            case OLD -> Math.min(old, max);
            default -> Math.clamp(choice, 1, max);
        };
    }

    /** What to save for a radius from the slider: at its end the range grows with a better scanner. */
    public static int choice(int radius, int max) { return radius >= max ? FULL : Math.max(1, radius); }

    /** A choice from a save; without one the machine is older than the choice. */
    public static int load(CompoundTag tag) {
        return tag.contains("scex_range_choice") ? Math.clamp(tag.getInt("scex_range_choice"), OLD, 128) : OLD;
    }

    /** Steps beyond the first one for an ore at the end of a tunnel of this length. */
    public static int extraSteps(int tunnel) { return tunnel <= FREE ? 0 : (tunnel - FREE + MORE - 1) / MORE; }

    /** How many chunks in a row the range of a machine at this coordinate touches. */
    public static int chunks(int coordinate, int radius) { return ((coordinate + radius) >> 4) - ((coordinate - radius) >> 4) + 1; }
}
