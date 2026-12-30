// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit.rule;

/**
 * What the suit does by itself (0.1.11.447). Each reflex has a switch in the suit console. The ones that move, push or hurt
 * somebody else, or change what the wearer set up, start switched off. A reflex pays the same price as the key and never overdraws.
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
    SCHEME("scheme", false);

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

    // ------------------------------------------------------------------ when they act

    public static final float MESH_MIN_HIT = 4F;
    public static final int FIELD_SHOTS = 3;
    public static final double FIELD_RANGE = 8;
    /** Part of the heat cap at which the camouflage is ended. */
    public static final float COOL_AT = 0.95F;

    /** {@code hit} is what would reach the health; {@code health} includes the absorption. */
    public static boolean mesh(float health, float max, float hit) { return hit >= MESH_MIN_HIT && health - hit < max * 0.5F; }
    public static boolean lethal(float health, float hit) { return hit > 0 && hit >= health; }
    public static boolean cool(float heat, float cap) { return heat >= cap * COOL_AT; }
}
