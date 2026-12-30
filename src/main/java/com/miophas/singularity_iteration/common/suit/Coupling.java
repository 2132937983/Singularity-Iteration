// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

import org.jetbrains.annotations.Nullable;

/**
 * The couplings (0.1.11.447, before: entanglement synergies, wired by hand). A coupling is a place where one unit puts out what
 * another unit takes in. While both work it is there; there is nothing to set up. What comes out of a coupling is never the
 * input of another one, so no chain of them can run in a circle.
 */
public enum Coupling {
    /** Guided shots turn harder, more creatures can be locked. */
    PREDICTIVE_GUIDANCE("predictive_guidance", Signal.TARGET, SuitModuleType.BEHAVIOR_PREDICTOR, SuitModuleType.SMART_GUIDANCE),
    /** Creatures that hunt the wearer glow red through walls, with the time to their strike. */
    THREAT_SIGHT("threat_sight", Signal.THREAT, SuitModuleType.THREAT_SENSOR, SuitModuleType.ENTITY_ESP),
    /** The sphere of a coming blast and the way out of it. */
    BLAST_FORECAST("blast_forecast", Signal.THREAT, SuitModuleType.THREAT_SENSOR, SuitModuleType.BEHAVIOR_PREDICTOR),
    /** Scanned ores appear in the holomap. */
    ORE_HOLO("ore_holo", Signal.TERRAIN, SuitModuleType.ORE_SCANNER, SuitModuleType.HOLOMAP),
    /** What the Wingmen see is on the visor; they take the target in the sights first. */
    FLEET_DATALINK("fleet_datalink", Signal.TARGET, SuitModuleType.ENTANGLEMENT_RELAY, SuitModuleType.ENTITY_ESP),
    /** A quarter of the damage that the shield stops charges a burst. */
    RESONANT_DEFLECTION("resonant_deflection", Signal.SHOCK, SuitModuleType.DEFLECTOR, SuitModuleType.RESONANCE_FIELD),
    /** What passed through a phase shift comes out as a shock wave at its end. */
    PHASE_COUNTER("phase_counter", Signal.SHOCK, SuitModuleType.PHASE_MODULATOR, SuitModuleType.DEFLECTOR),
    /** A blink leaves a decoy where it started. */
    AFTERIMAGE_DECOY("afterimage_decoy", Signal.PHASE, SuitModuleType.PHASE_JUMP_DRIVE, SuitModuleType.BEHAVIOR_PREDICTOR),
    /** Damage that the mesh took makes the next dash longer and free of heat. */
    MOMENTUM("momentum", Signal.SHOCK, SuitModuleType.KINETIC_MESH, SuitModuleType.MYOFIBER),
    /** A landing charges the suit. */
    LANDING_RECOVERY("landing_recovery", Signal.SHOCK, SuitModuleType.SHOCK_GEL, SuitModuleType.MICRO_CAPACITOR),
    /** The camouflage heats the suit less. */
    COLD_RADIATION("cold_radiation", Signal.HEAT, SuitModuleType.THERMOREGULATOR, SuitModuleType.OPTICAL_CAMO),
    /** The EMP reaches creatures that the recon cloud showed from farther away. */
    NOISE_PRINT("noise_print", Signal.TARGET, SuitModuleType.RECON_CLOUD, SuitModuleType.EMP_EMITTER),
    /** The first blow out of the camouflage hits harder when its victim did not see it coming. */
    AMBUSH("ambush", Signal.THREAT, SuitModuleType.THREAT_SENSOR, SuitModuleType.OPTICAL_CAMO);

    /** What flows from the first unit to the second. */
    public enum Signal {
        TARGET(0x7CFFB2), THREAT(0xFF5A4C), TERRAIN(0x3FD4FF), SHOCK(0xFFB347), PHASE(0xB98CFF), HEAT(0xFF8A3D);
        public final int color;
        Signal(int color) { this.color = color; }
        public String nameKey() { return "suit.mio_icif.signal." + name().toLowerCase(java.util.Locale.ROOT); }
    }

    // the figures of the couplings that are not in the server config
    public static final float MOMENTUM_FULL = 8, AMBUSH_BONUS = 0.40F, COLD_FACTOR = 0.70F;
    public static final int MOMENTUM_BLOCKS = 2, LANDING_EU = 200, LANDING_MAX = 40;
    public static final double NOISE_REACH = 1.5;

    public static final Coupling[] VALUES = values();
    public final String id;
    public final Signal signal;
    public final SuitModuleType from, to;

    Coupling(String id, Signal signal, SuitModuleType from, SuitModuleType to) {
        this.id = id;
        this.signal = signal;
        this.from = from;
        this.to = to;
    }

    public int color() { return signal.color; }
    public String nameKey() { return "suit.mio_icif.coupling." + id; }
    public String descKey() { return nameKey() + ".desc"; }
    public boolean has(SuitModuleType type) { return from == type || to == type; }

    @Nullable
    public static Coupling byId(String id) {
        for (Coupling c : VALUES) if (c.id.equals(id)) return c;
        return null;
    }
}
