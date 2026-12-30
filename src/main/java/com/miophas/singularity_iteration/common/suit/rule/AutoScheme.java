// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit.rule;

/**
 * Which scheme fits what the wearer does (0.1.11.447, reflex {@link Reflex#SCHEME}). A new situation must last
 * {@link #DWELL} ticks before the suit changes, and after a change made by hand it leaves the scheme alone for
 * {@link #HANDS_OFF} ticks.
 */
public final class AutoScheme {
    public static final int DWELL = 60, HANDS_OFF = 600;

    /** What the suit knows about the wearer, once a second. */
    public record Scene(boolean fighting, boolean flying, boolean sneaking, boolean hostilesNear, boolean toolInHand) {}

    /** The scheme for a scene, or null when nothing speaks for a change. */
    public static Scheme read(Scene s) {
        if (s.fighting()) return Scheme.COMBAT;
        if (s.sneaking() && s.hostilesNear()) return Scheme.STEALTH;
        if (s.flying()) return Scheme.MOBILITY;
        if (s.toolInHand() && !s.hostilesNear()) return Scheme.WORKS;
        return null;
    }

    private Scheme wanted;
    private long since, handUntil = Long.MIN_VALUE / 2;

    /** The wearer changed the scheme. */
    public void byHand(long now) { handUntil = now + HANDS_OFF; wanted = null; }

    /** The scheme to change to now, or null. */
    public Scheme tick(Scheme running, Scene scene, long now) {
        Scheme next = read(scene);
        if (next == null || next == running || now < handUntil) { wanted = null; return null; }
        if (next != wanted) { wanted = next; since = now; }
        // a fight does not wait
        if (next != Scheme.COMBAT && now - since < DWELL) return null;
        wanted = null;
        return next;
    }
}
