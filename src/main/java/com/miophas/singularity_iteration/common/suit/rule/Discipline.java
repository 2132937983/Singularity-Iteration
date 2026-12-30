// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit.rule;

/**
 * The six disciplines of the suit units (0.1.11.447). Each unit belongs to one; a unit of the wearer's focus works one level
 * higher ({@link LevelRules}). They took the place of the compute bandwidth and the entanglement links, which had no effect.
 */
public enum Discipline {
    /** Moving the body. */
    VECTOR("vector", 0x9A8CFF),
    /** Not being hurt. */
    BASTION("bastion", 0x5AB8FF),
    /** Seeing and aiming. */
    INSIGHT("insight", 0x7CFFB2),
    /** Not being found. */
    VEIL("veil", 0xC48BFF),
    /** Command and computing. */
    LINK("link", 0x6FF3D6),
    /** Mining, the grid and supply. */
    WORKS("works", 0xFFC24A);

    public static final Discipline[] VALUES = values();
    public final String id;
    public final int color;

    Discipline(String id, int color) { this.id = id; this.color = color; }

    public String nameKey() { return "suit.mio_icif.discipline." + id; }
    public String descKey() { return nameKey() + ".desc"; }

    /** The discipline of a stored id, or null. */
    public static Discipline byId(String id) {
        for (Discipline d : VALUES) if (d.id.equals(id)) return d;
        return null;
    }

    /** The discipline of an ordinal, or null (-1 is "none" in the packets and the saved data). */
    public static Discipline byOrdinal(int ordinal) { return ordinal < 0 || ordinal >= VALUES.length ? null : VALUES[ordinal]; }
}
