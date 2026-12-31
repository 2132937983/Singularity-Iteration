// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.model;

/**
 * 0.1.11.451: how a sound that plays once behaves. It is data ({@code assets/<namespace>/acoustics/cues.json}), one entry for a
 * family of sound events.
 *
 * @param level    loudness in dB right beside it, 0 as loud as a machine at arm's length
 * @param carry    metres after which it has lost 3 dB; a gun is heard across the valley, a wrench is not
 * @param own      dB on top of the level when the listener makes the sound; {@link #NOT_OWN}: never heard from the inside
 * @param alike    how many may sound at once from one recording
 * @param gap      seconds in which a second one of the same recording belongs to the first
 * @param duck     dB by which the plant and distant engines step back while it sounds
 * @param priority 0 decoration, 9 must never be lost
 */
public record Cue(Group group, float level, float carry, float own, int alike, float gap, float duck, int priority) {
    public static final float NOT_OWN = -99;

    /** Who competes with whom for a voice, and how many voices they have. */
    public enum Group {
        /** The machines; what mutes them mutes these too. */
        MACHINE(8),
        /** Tools, buildings, cables, containers. */
        WORK(8),
        /** Thrusters, landings, armour that moves. */
        CRAFT(8),
        /** Weapons and hits. */
        FIGHT(14),
        /** Somebody falls, somebody is caught. These voices are kept free for it. */
        RESCUE(4),
        /** The radio, where one speaks at a time, and the warnings of the display. */
        RADIO(4);

        final int most;
        Group(int most) { this.most = most; }
    }

    public boolean inside() { return own != NOT_OWN; }

    /** The sounds of the machines themselves, as {@link Kind#events()} has them. */
    static final Cue PART = new Cue(Group.MACHINE, 7, 0.8f, NOT_OWN, 3, 0.09f, 0, 3);
    /** A machine that stops for want of power or because it is jammed has something to say. */
    static final Cue FAULT = new Cue(Group.MACHINE, 7, 0.8f, NOT_OWN, 3, 0.09f, 2.5f, 6);
}
