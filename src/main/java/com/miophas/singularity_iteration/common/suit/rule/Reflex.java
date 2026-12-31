// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit.rule;

/**
 * What the suit does by itself (0.1.11.447). The ones that push or hurt somebody else, or change what the wearer set up, start
 * switched off. A reflex pays the same price as the key and never overdraws. The wearer chooses how much of it they want with one
 * control ({@link Autonomy}); the single switches are kept behind it. The order is saved: a new one goes to the end.
 */
public enum Reflex {
    /** Low energy: sensors, links and work units stop until the suit has recovered. */
    POWER("power", true),
    /** A heavy hit at half health hardens the armor mesh. */
    MESH("mesh", true),
    /** A hit that would kill goes through a phase shift instead. */
    PHASE("phase", true),
    /** The camouflage ends before it overheats the suit. */
    COOL("cool", true),
    /** Several shots on their way raise the force field. */
    FIELD("field", false),
    /** The scheme follows what the wearer does. */
    SCHEME("scheme", false),
    /** The suit charges the electric tool or weapon in the hand. */
    FEED("feed", true),
    /** 0.1.11.450: before a wall the flight slows down, or climbs over a low edge ({@link FlightGuard}). */
    BRAKE("brake", true),
    /** 0.1.11.450: out of power in the air, the reserve lets the wearer down ({@link Descent}). */
    DESCENT("descent", true);

    public static final Reflex[] VALUES = values();
    public final String id;
    public final boolean byDefault;

    Reflex(String id, boolean byDefault) { this.id = id; this.byDefault = byDefault; }

    public int bit() { return 1 << ordinal(); }
    public String nameKey() { return "suit.mio_icif.reflex." + id; }
    public String descKey() { return nameKey() + ".desc"; }
    /** The line on the HUD when it acts. */
    public String saidKey() { return nameKey() + ".said"; }

    /** The switches of a new wearer. */
    public static int defaults() {
        int mask = 0;
        for (Reflex r : VALUES) if (r.byDefault) mask |= r.bit();
        return mask;
    }

    /** Every switch there is. */
    public static int all() { return (1 << VALUES.length) - 1; }

    /** Saved switches from a version that knew only the first {@code known} of them: the others start as for a new wearer. */
    public static int upgraded(int saved, int known) {
        int old = known >= VALUES.length ? all() : (1 << Math.max(0, known)) - 1;
        return saved & old | defaults() & ~old;
    }

    // ------------------------------------------------------------------ when they act

    /** The suit feeds the hand down to this part of its own charge, an item up to {@link #FEED_FULL} of its. */
    public static final float FEED_FLOOR = 0.30F, FEED_FULL = 0.90F;
    /** EU a tick for the hand: a nano suit, a quantum suit. */
    public static final long FEED_NANO = 2_000, FEED_QUANTUM = 8_000;
    /** Below this part of its charge the wearer reads that the suit helps out. */
    public static final float FEED_SAY = 0.10F;

    /** The EU that the suit gives an item in {@code ticks}: what it lacks, by the rates of both, and never below the floor of the suit. */
    public static long feed(long suitHeld, long suitCapacity, float itemCharge, long itemRoom, long itemRate, boolean quantum, int ticks) {
        if (itemCharge < 0 || itemCharge >= FEED_FULL || itemRoom <= 0) return 0;
        long spare = suitHeld - (long) (suitCapacity * (double) FEED_FLOOR);
        long rate = Math.min(quantum ? FEED_QUANTUM : FEED_NANO, Math.max(0, itemRate));
        return Math.max(0, Math.min(Math.min(spare, itemRoom), rate * ticks));
    }

    public static final float MESH_MIN_HIT = 4F;
    public static final int FIELD_SHOTS = 3;
    public static final double FIELD_RANGE = 8;
    /** A field that the reflex raised falls after so many ticks without a shot, or below this part of the coherence. */
    public static final int FIELD_QUIET = 30;
    public static final float FIELD_FLOOR = 0.25F;
    public static boolean fieldHolds(int quiet, float coherence, float max) { return quiet < FIELD_QUIET && coherence >= max * FIELD_FLOOR; }
    /** Part of the heat cap at which the camouflage is ended. */
    public static final float COOL_AT = 0.95F;

    /** {@code hit} is what would reach the health; {@code health} includes the absorption. */
    public static boolean mesh(float health, float max, float hit) { return hit >= MESH_MIN_HIT && health - hit < max * 0.5F; }
    public static boolean lethal(float health, float hit) { return hit > 0 && hit >= health; }
    public static boolean cool(float heat, float cap) { return heat >= cap * COOL_AT; }
}
