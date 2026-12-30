// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit.rule;

import static com.miophas.singularity_iteration.common.suit.rule.Discipline.*;

/**
 * What each built-in unit is, apart from what it does (0.1.11.447): where it fits, what it takes, what it draws, its discipline
 * and how much each scheme wants it. {@code SuitModuleType} adds the behaviour. The figures of a unit are in {@link Figure}.
 *
 * <p>The size of a unit that took over others is not larger than the smallest of them, so that every load that was legal before
 * still runs as a whole after the change ({@code SuitRulesTest} proves it over all loads).
 */
public enum Blueprint {
    //                                       fits    class   size discipline drain duty  combat move work stealth
    ORE_SCANNER("ore_scanner", 0x3FD4FF, "LF", "Q", 1, WORKS, 24, Duty.MOVING, Trait.VISOR | Trait.MK2, 0, 0, 9, 0),
    GRID_TELEMETRY("grid_telemetry", 0xFFD23F, "HL", "Q", 1, WORKS, 4, Duty.GRID, Trait.VISOR | Trait.MK2, 0, 0, 6, 0),
    ENTITY_ESP("entity_esp", 0x7CFFB2, "H", "Q", 1, INSIGHT, 12, Duty.CREATURES, Trait.VISOR | Trait.MK2, 7, 4, 3, 8),
    BEHAVIOR_PREDICTOR("behavior_predictor", 0xC77DFF, "H", "Q", 1, INSIGHT, 8, Duty.CREATURES, Trait.VISOR | Trait.MK2, 8, 2, 0, 6),
    HOLOMAP("holomap", 0x4DE1C1, "H", "Q", 1, WORKS, 10, Duty.SURVEY, Trait.VISOR | Trait.MK2, 4, 6, 8, 5),
    THREAT_SENSOR("threat_sensor", 0xFF3B30, "HC", "NQ", 1, INSIGHT, 6, Duty.HOSTILES, Trait.VISOR, 6, 5, 5, 9),
    DEFLECTOR("deflector", 0x5AB8FF, "C", "Q", 1, BASTION, 0, Duty.ALWAYS, Trait.MK2, 10, 9, 7, 4),
    SMART_GUIDANCE("smart_guidance", 0xFF4D6D, "H", "Q", 1, INSIGHT, 6, Duty.AIMING, Trait.VISOR | Trait.MK2, 9, 0, 0, 4),
    RESONANCE_FIELD("resonance_field", 0x9B7CFF, "LF", "Q", 1, WORKS, 2, Duty.MOVING, Trait.MK2, 0, 0, 10, 0),
    MYOFIBER("myofiber", 0x3DFFB4, "L", "N", 2, VECTOR, 3, Duty.MOVING, Trait.MK2, 8, 10, 8, 7),
    THERMOREGULATOR("thermoregulator", 0xFF8A3D, "CL", "N", 1, BASTION, 2, Duty.HEAT, Trait.MK2, 9, 8, 7, 9),
    EMP_EMITTER("emp_emitter", 0x6FA8FF, "HC", "N", 2, VEIL, 4, Duty.HOSTILES, Trait.MK2, 6, 1, 0, 8),
    OPTICAL_CAMO("optical_camo", 0xBFF6FF, "C", "N", 2, VEIL, 2, Duty.HOSTILES, Trait.MK2, 3, 1, 0, 10),
    TOXIN_FILTER("toxin_filter", 0x9CFF57, "HCL", "NQ", 1, BASTION, 1, Duty.ALWAYS, Trait.MK2, 5, 6, 6, 5),
    MICRO_CAPACITOR("micro_capacitor", 0xFFD45A, "HCLF", "NQ", 1, WORKS, 0, Duty.ALWAYS, Trait.MK2 | Trait.STRUCTURAL | Trait.UNPOWERED, 9, 9, 9, 9),
    SHOCK_GEL("shock_gel", 0x4FC3F7, "F", "N", 1, VECTOR, 1, Duty.MOVING, Trait.MK2, 8, 9, 8, 8),
    RECON_CLOUD("recon_cloud", 0x64FFDA, "H", "N", 2, VEIL, 0, Duty.ALWAYS, Trait.MK2, 5, 1, 1, 9),
    KINETIC_MESH("kinetic_mesh", 0xFFB300, "C", "N", 2, BASTION, 0, Duty.ALWAYS, Trait.MK2, 10, 4, 3, 1),
    SELF_REPAIR("self_repair", 0x69F0AE, "HCLF", "NQ", 1, BASTION, 0, Duty.ALWAYS, Trait.MK2, 7, 5, 4, 6),
    PHASE_JUMP_DRIVE("phase_jump_drive", 0x8F7CFF, "LF", "Q", 1, VECTOR, 0, Duty.ALWAYS, Trait.MK2, 9, 10, 4, 9),
    PHASE_MODULATOR("phase_modulator", 0xD06BFF, "C", "Q", 1, BASTION, 0, Duty.ALWAYS, Trait.MK2, 9, 6, 1, 8),
    COHERENCE_CAPACITOR("coherence_capacitor", 0x5CE1E6, "LF", "Q", 1, LINK, 0, Duty.ALWAYS, 0, 7, 8, 1, 7),
    ENTANGLEMENT_RELAY("entanglement_relay", 0x6FF3D6, "CL", "Q", 1, LINK, 0, Duty.ALWAYS, 0, 7, 3, 3, 3),
    COMPUTE_CORE("compute_core", 0x7FD8FF, "CL", "Q", 1, LINK, 6, Duty.ALWAYS, 0, 6, 4, 5, 4);

    /** Flags of {@link #is}. */
    public static final class Trait {
        private Trait() {}
        /** A sensor: it shows its data only through a suit visor. */
        public static final int VISOR = 1;
        /** There is a Mk.II item. */
        public static final int MK2 = 2;
        /** It changes what the piece stores: it cannot be stowed. */
        public static final int STRUCTURAL = 4;
        /** It works in an empty suit. */
        public static final int UNPOWERED = 8;
    }

    public static final Blueprint[] VALUES = values();

    public final String id, fits;
    public final int color, size;
    public final boolean nano, quantum;
    public final Discipline discipline;
    /** EU/t while it works. */
    public final long drain;
    /** What it needs around it to have work; without it the unit stands by and draws nothing. */
    public final Duty duty;
    private final int traits;
    private final int[] weights;

    Blueprint(String id, int color, String fits, String classes, int size, Discipline discipline, long drain, Duty duty, int traits,
              int... weights) {
        this.id = id;
        this.color = color;
        this.fits = fits;
        this.nano = classes.indexOf('N') >= 0;
        this.quantum = classes.indexOf('Q') >= 0;
        this.size = size;
        this.discipline = discipline;
        this.drain = drain;
        this.duty = duty;
        this.traits = traits;
        this.weights = weights;
        if (weights.length != Scheme.COUNT) throw new IllegalStateException(id + ": one weight per scheme");
    }

    public boolean is(int trait) { return (traits & trait) != 0; }
    /** Goes into the lattice only: on a quantum piece it needs the lining. */
    public boolean inner() { return nano && !quantum; }

    /** This unit in the load of a nano piece or of a quantum piece. */
    public LoadRules.Unit in(boolean nanoPiece) {
        var place = nanoPiece || !nano ? LoadRules.Place.OUTER : quantum ? LoadRules.Place.EITHER : LoadRules.Place.INNER;
        return new LoadRules.Unit(id, nanoPiece || inner() ? size : 1, place, is(Trait.STRUCTURAL));
    }
    /** How much a scheme wants the unit; 0 runs it only when there is room left. */
    public int weight(Scheme scheme) { return weights[scheme.ordinal()]; }

    public static Blueprint byId(String id) {
        for (Blueprint b : VALUES) if (b.id.equals(id)) return b;
        return null;
    }
}
