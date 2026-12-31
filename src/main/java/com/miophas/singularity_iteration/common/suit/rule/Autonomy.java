// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit.rule;

/**
 * How much the suit may do by itself (0.1.11.450): one choice instead of a switch for each reflex. Each level does all that the one
 * before it does. A level is no setting of its own, it is the reflexes that are on; whoever changes a single one has none of the four.
 */
public enum Autonomy {
    /** It warns and leaves everything to the wearer. */
    HINT("hint", 0x8FA6B5),
    /** It looks after itself: power, heat, the tool in the hand, a wall ahead. */
    ASSIST("assist", 0x63D8FF, Reflex.POWER, Reflex.COOL, Reflex.FEED, Reflex.BRAKE),
    /** It saves the wearer: a heavy hit, a deadly one, a flight without power. */
    GUARD("guard", 0x7CFFB2, Reflex.MESH, Reflex.PHASE, Reflex.DESCENT),
    /** It acts first, on others too: the force field, the scheme. */
    FULL("full", 0xFFC46B, Reflex.FIELD, Reflex.SCHEME);

    public static final Autonomy[] VALUES = values();
    public final String id;
    public final int color;
    private final int adds;

    Autonomy(String id, int color, Reflex... adds) {
        this.id = id;
        this.color = color;
        int mask = 0;
        for (Reflex r : adds) mask |= r.bit();
        this.adds = mask;
    }

    /** The reflexes that are on, as the switches of a profile. */
    public int reflexes() {
        int mask = 0;
        for (Autonomy a : VALUES) if (a.ordinal() <= ordinal()) mask |= a.adds;
        return mask;
    }

    /** The first level with this reflex. */
    public static Autonomy of(Reflex r) {
        for (Autonomy a : VALUES) if ((a.adds & r.bit()) != 0) return a;
        return FULL;
    }

    /** The level of these switches, or null for a choice of the wearer's own. */
    public static Autonomy of(int reflexes) {
        for (Autonomy a : VALUES) if (a.reflexes() == (reflexes & Reflex.all())) return a;
        return null;
    }

    public String nameKey() { return "suit.mio_icif.autonomy." + id; }
    public String descKey() { return nameKey() + ".desc"; }
}
