// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

import java.util.Locale;

/**
 * What a unit does at this moment, and if it does nothing, why (0.1.11.447). One answer for the logic, the HUD, the console, the
 * station and the Wingman.
 */
public enum UnitState {
    /** At work. */
    RUNNING(true, 0x7CFFB2),
    /** Ready, with nothing to work on: it draws nothing. */
    STANDBY(true, 0x8FB7C9),
    /** The scheme just switched to it: its mechanism unfolds. */
    DEPLOYING(false, 0xFFD46A),
    /** Installed, but not part of the running scheme. */
    STOWED(false, 0x6D7A88),
    /** The suit switched it off to save the last energy. */
    SHED(false, 0xFFB347),
    /** Its piece has no energy. */
    NO_POWER(false, 0xFF6B5E),
    /** A sensor without a suit visor to show its data on. */
    NO_VISOR(false, 0xFF6B5E),
    /** Switched off in the server config. */
    DISABLED(false, 0xFF6B5E),
    /** Not worn. */
    ABSENT(false, 0x55606B);

    private final boolean active;
    public final int color;

    UnitState(boolean active, int color) {
        this.active = active;
        this.color = color;
    }

    /** The unit works (or would, if there were something to do). */
    public boolean active() { return active; }
    /** The unit is off for a reason the wearer did not choose. */
    public boolean fault() { return this == NO_POWER || this == NO_VISOR || this == DISABLED || this == SHED; }
    public String key() { return "suit.mio_icif.state." + name().toLowerCase(Locale.ROOT); }
    /** What to do about it. */
    public String helpKey() { return key() + ".help"; }
}
