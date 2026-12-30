// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit.rule;

/**
 * The four running schemes of a suit (0.1.11.447). A scheme says which of the installed units run, what the two action keys fire
 * and what the suit is focused on. Units are never taken out for it.
 */
public enum Scheme {
    COMBAT("combat", 0xFF7A5C, Discipline.BASTION, Discipline.INSIGHT),
    MOBILITY("mobility", 0x9A8CFF, Discipline.VECTOR, Discipline.BASTION),
    WORKS("works", 0xFFC24A, Discipline.WORKS, Discipline.INSIGHT),
    STEALTH("stealth", 0xC48BFF, Discipline.VEIL, Discipline.VECTOR);

    public static final Scheme[] VALUES = values();
    public static final int COUNT = VALUES.length;
    public final String id;
    public final int color;
    /** The focus until the wearer picks one, and the second focus that a compute core gives. */
    public final Discipline focus, second;

    Scheme(String id, int color, Discipline focus, Discipline second) {
        this.id = id;
        this.color = color;
        this.focus = focus;
        this.second = second;
    }

    public String nameKey() { return "suit.mio_icif.scheme." + id; }
    public static Scheme byIndex(int index) { return VALUES[Math.floorMod(index, COUNT)]; }
}
