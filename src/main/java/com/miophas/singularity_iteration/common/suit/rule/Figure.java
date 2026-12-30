// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit.rule;

import java.util.ArrayList;
import java.util.List;

/**
 * Every figure of the built-in units, per level (0.1.11.447). The logic, the tooltips, the comparison in the station, the manual
 * and the tests read this table, so a text cannot say another number than the suit works with.
 *
 * <p>The server config may set the figure of level 1 (and of level 2 for a few); the higher levels keep their proportion.
 * {@link #at} gives the value in force.
 */
public enum Figure {
    ORE_RADIUS(Blueprint.ORE_SCANNER, Unit.BLOCKS, 16, 24, 32),
    GRID_REACH(Blueprint.GRID_TELEMETRY, Unit.BLOCKS, 24, 36, 48),
    ESP_RANGE(Blueprint.ENTITY_ESP, Unit.BLOCKS, 32, 48, 64),
    PREDICT_RANGE(Blueprint.BEHAVIOR_PREDICTOR, Unit.BLOCKS, 24, 24, 36),
    /** The action of the predictor starts at level 2. */
    DILATION_TIME(Blueprint.BEHAVIOR_PREDICTOR, Unit.SECONDS, 0, 4, 5),
    THREAT_RANGE(Blueprint.THREAT_SENSOR, Unit.BLOCKS, 32, 40, 48),
    BLAST_RANGE(Blueprint.THREAT_SENSOR, Unit.BLOCKS, 28, 36, 44),
    SHIELD_POINTS(Blueprint.DEFLECTOR, Unit.POINTS, 20, 30, 40),
    SHIELD_EU(Blueprint.DEFLECTOR, Unit.EU_POINT, 4000, 3000, 2500, true),
    LOCKS(Blueprint.SMART_GUIDANCE, Unit.COUNT, 6, 10, 14),
    LOCK_TURN(Blueprint.SMART_GUIDANCE, Unit.DEGREES_TICK, 14, 20, 26),
    LOCK_MEMORY(Blueprint.SMART_GUIDANCE, Unit.SECONDS, 1, 2, 3),
    FIELD_BREAK_RADIUS(Blueprint.RESONANCE_FIELD, Unit.BLOCKS, 2.5, 3.75, 4.5),
    FIELD_BREAK_RATE(Blueprint.RESONANCE_FIELD, Unit.BLOCKS_TICK, 6, 9, 12),
    SPRINT(Blueprint.MYOFIBER, Unit.PERCENT_UP, 0.15, 0.22, 0.29),
    DASH(Blueprint.MYOFIBER, Unit.BLOCKS, 8, 10, 12),
    FIRE_CUT(Blueprint.THERMOREGULATOR, Unit.PERCENT_DOWN, 0.50, 0.70, 0.85),
    LAVA_CUT(Blueprint.THERMOREGULATOR, Unit.PERCENT_DOWN, 0.30, 0.50, 0.65),
    HEAT_SHED(Blueprint.THERMOREGULATOR, Unit.TIMES, 2, 2.75, 3.25),
    HEAT_ROOM(Blueprint.THERMOREGULATOR, Unit.HEAT, 50, 75, 100),
    /** A hit in close combat with a powered weapon: the blade carries heat away. */
    HEAT_VENT(Blueprint.THERMOREGULATOR, Unit.HEAT, 3, 4, 5),
    EMP_RADIUS(Blueprint.EMP_EMITTER, Unit.BLOCKS, 6, 8, 10),
    EMP_STUN(Blueprint.EMP_EMITTER, Unit.SECONDS, 3, 4.5, 6),
    JAM_RANGE(Blueprint.EMP_EMITTER, Unit.BLOCKS, 12, 8, 6, true),
    CAMO_HEAT(Blueprint.OPTICAL_CAMO, Unit.HEAT_SECOND, 6, 4.5, 3.5, true),
    SEEN_SNEAKING(Blueprint.OPTICAL_CAMO, Unit.PERCENT, 0.40, 0.25, 0.15, true),
    SEEN_WALKING(Blueprint.OPTICAL_CAMO, Unit.PERCENT, 0.75, 0.60, 0.45, true),
    RADIATION_CUT(Blueprint.TOXIN_FILTER, Unit.PERCENT_DOWN, 0.60, 0.85, 0.95),
    SWIM(Blueprint.TOXIN_FILTER, Unit.PERCENT_UP, 0.30, 0.50, 0.70),
    STORAGE(Blueprint.MICRO_CAPACITOR, Unit.EU, 250_000, 400_000, 400_000),
    WALK_EU(Blueprint.MICRO_CAPACITOR, Unit.EU_BLOCK, 8, 16, 24),
    SUN_EU(Blueprint.MICRO_CAPACITOR, Unit.EU_TICK, 6, 12, 18),
    /** Mining speed with a charged electric tool in the hand: the lattice drives it above its rating. */
    TOOL_DRIVE(Blueprint.MICRO_CAPACITOR, Unit.PERCENT_UP, 0.05, 0.10, 0.20),
    CLIMB(Blueprint.SHOCK_GEL, Unit.BLOCKS_SECOND, 4, 6, 7),
    FALL_COST(Blueprint.SHOCK_GEL, Unit.PERCENT, 0.30, 0.15, 0.08, true),
    REBOUND(Blueprint.SHOCK_GEL, Unit.PERCENT_UP, 0.50, 0.80, 1.10),
    RECON_RANGE(Blueprint.RECON_CLOUD, Unit.BLOCKS, 24, 32, 40),
    RECON_TIME(Blueprint.RECON_CLOUD, Unit.SECONDS, 10, 15, 20),
    MESH_CUT(Blueprint.KINETIC_MESH, Unit.PERCENT_DOWN, 0.30, 0.40, 0.50),
    MESH_TIME(Blueprint.KINETIC_MESH, Unit.SECONDS, 6, 8, 10),
    REPAIR_WAIT(Blueprint.SELF_REPAIR, Unit.SECONDS, 5, 4, 3, true),
    REPAIR_HEAL(Blueprint.SELF_REPAIR, Unit.HEALTH_2S, 0.5, 1.0, 1.5),
    BLINK_RANGE(Blueprint.PHASE_JUMP_DRIVE, Unit.BLOCKS, 12, 20, 26),
    BLINK_CHARGES(Blueprint.PHASE_JUMP_DRIVE, Unit.COUNT, 1, 2, 3),
    PHASE_TIME(Blueprint.PHASE_MODULATOR, Unit.SECONDS, 1.0, 1.5, 2.0),
    COHERENCE_ROOM(Blueprint.COHERENCE_CAPACITOR, Unit.COHERENCE, 50, 75, 100),
    COHERENCE_GAIN(Blueprint.COHERENCE_CAPACITOR, Unit.PERCENT_UP, 0.25, 0.40, 0.50),
    VOLLEY_FORCE(Blueprint.ENTANGLEMENT_RELAY, Unit.TIMES, 1.0, 1.25, 1.5),
    COMPUTE_GAIN(Blueprint.COMPUTE_CORE, Unit.PERCENT_UP, 0.20, 0.30, 0.40);

    /** How a figure is written; the text of a unit is {@code figure.mio_icif.unit.<id>}. */
    public enum Unit {
        BLOCKS, SECONDS, POINTS, COUNT, TIMES, HEAT, HEAT_SECOND, COHERENCE, EU, EU_TICK, EU_BLOCK, EU_POINT, DEGREES_TICK, BLOCKS_TICK,
        BLOCKS_SECOND, HEALTH_2S, PERCENT, PERCENT_UP, PERCENT_DOWN;
        public boolean percent() { return this == PERCENT || this == PERCENT_UP || this == PERCENT_DOWN; }
        public String key() { return "figure.mio_icif.unit." + name().toLowerCase(java.util.Locale.ROOT); }
    }

    /** The value that the server config gives for a level, or NaN. Set once by the mod. */
    @FunctionalInterface
    public interface Source { double of(Figure figure, int level); }
    public static volatile Source source = (figure, level) -> Double.NaN;

    public static final Figure[] VALUES = values();
    public final Blueprint of;
    public final Unit unit;
    /** A smaller value is the better one. */
    public final boolean lowerIsBetter;
    private final double[] base;

    Figure(Blueprint of, Unit unit, double one, double two, double three) { this(of, unit, one, two, three, false); }

    Figure(Blueprint of, Unit unit, double one, double two, double three, boolean lowerIsBetter) {
        this.of = of;
        this.unit = unit;
        this.lowerIsBetter = lowerIsBetter;
        this.base = new double[] {one, two, three};
    }

    /** The figure of the table, without the config. */
    public double base(int level) { return level <= 0 ? 0 : base[Math.min(level, LevelRules.MAX) - 1]; }

    /** The figure in force at {@code level}; 0 for level 0 (the unit does not work). */
    public double at(int level) {
        if (level <= 0) return 0;
        double value = 0;
        for (int l = 1; l <= Math.min(level, LevelRules.MAX); l++) {
            double set = source.of(this, l);
            if (!Double.isNaN(set)) value = set;
            else if (l == 1) value = base[0];
            else value = base[l - 2] == 0 ? base[l - 1] : value * (base[l - 1] / base[l - 2]);
        }
        // what is a part of a whole stays one, whatever the config says
        return unit == Unit.PERCENT || unit == Unit.PERCENT_DOWN ? Math.min(0.95, value) : value;
    }

    public float f(int level) { return (float) at(level); }
    public int i(int level) { return (int) Math.round(at(level)); }
    /** Seconds as ticks. */
    public int ticks(int level) { return (int) Math.round(at(level) * 20); }
    /** The factor that is left after a cut. */
    public float keep(int level) { return level <= 0 ? 1F : (float) (1 - at(level)); }

    /** The capacitor stores by its tier: the store must not change with the focus. */
    public boolean byTier() { return this == STORAGE; }

    public String key() { return "figure.mio_icif." + name().toLowerCase(java.util.Locale.ROOT); }

    public static List<Figure> of(Blueprint unit) {
        List<Figure> out = new ArrayList<>(3);
        for (Figure f : VALUES) if (f.of == unit) out.add(f);
        return out;
    }

    /** The number as it is written, without its unit: 0.15 with a percent unit is 15. */
    public static String plain(double value, Unit unit) {
        double v = unit.percent() ? value * 100 : value;
        double r = Math.round(v * 100) / 100.0;
        if (r == Math.rint(r)) return String.format(java.util.Locale.ROOT, Math.abs(r) >= 1000 ? "%,d" : "%d", (long) r);
        String s = String.format(java.util.Locale.ROOT, "%.2f", r);
        return s.endsWith("0") ? s.substring(0, s.length() - 1) : s;
    }
}
