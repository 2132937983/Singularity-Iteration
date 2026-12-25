// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

import com.miophas.singularity_iteration.common.suit.nano.NanoConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import static net.minecraft.world.entity.EquipmentSlot.CHEST;
import static net.minecraft.world.entity.EquipmentSlot.FEET;
import static net.minecraft.world.entity.EquipmentSlot.HEAD;
import static net.minecraft.world.entity.EquipmentSlot.LEGS;

import com.miophas.singularity_iteration.common.armory.WingmanModules;
import com.miophas.singularity_iteration.common.suit.nano.NanoBursts;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumActions;
import com.miophas.singularity_iteration.core.api.suit.SuitBurstSpec;
import com.miophas.singularity_iteration.core.api.suit.SuitClass;
import com.miophas.singularity_iteration.core.api.suit.SuitModuleTraits;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import java.util.HashMap;
import java.util.Map;

/**
 * Upgrade units of the quantum suit (0.1.7.33) and, since 0.1.8.5, of the nano suit. Each unit is
 * installed into one suit piece in the Armory's Modification Bay (or a Universal Suit Modification
 * Station) and draws power from that piece while its feature switch is on.
 *
 * <p>Balance notes. A quantum piece stores 10 000 000 EU. The full sensor load of a helmet
 * (ESP + ballistic + predictor + holomap = 34 EU/t) empties a full helmet in about 4 hours of
 * continuous play; the solar helmets cover it in daylight. The ore scanner is the most expensive
 * sensor, because it gives the strongest advantage.
 *
 * <p>Nano units (0.1.8.5) are light: a fully loaded nano suit draws about 13 EU/t from its units
 * (Mk.II units 20 % less), plus 40 EU/t while the reserve refills. Their strong effects are bursts,
 * paid from the nano reserve and limited by heat (0.1.11.341: more heat per burst, so that bursts fired
 * back to back can overheat the suit; the server config can change each number). A nano piece counts
 * lattice points (LP) instead of units. A unit on two worn pieces works once, at the higher tier
 * (heat-sink fins excepted: they add up). Units without a switch work with an empty suit.
 */
public enum SuitModuleType {
    /** Seismic array in the boots: highlights ores around the wearer. */
    ORE_SCANNER(unit("ore_scanner", 0x3FD4FF, FEET, LEGS)
        .drain(24).visor().mk2().bandwidth(3).wingman((w, k) -> w.caveScan *= 1 + 0.25F * k)),
    /** Induction sensor: voltage tier and flow of the grid in view and in the current chunk. */
    GRID_TELEMETRY(unit("grid_telemetry", 0xFFD23F, LEGS, HEAD)
        .drain(4).visor().mk2().bandwidth(1).wingman((w, k) -> w.upkeep *= 1 - 0.1F * k)),
    /** Biometric scan: outlines and tags every living entity in range. */
    ENTITY_ESP(unit("entity_esp", 0x7CFFB2, HEAD)
        .drain(12).visor().mk2().bandwidth(3).wingman((w, k) -> w.scan *= 1 + 0.25F * k)),
    /** Fire-control computer: projectile path, impact point and lead marker. */
    BALLISTIC(unit("ballistic", 0xFF9F1C, HEAD)
        .drain(4).visor().mk2().bandwidth(1).wingman((w, k) -> w.ranged *= 1 + 0.15F * k)),
    /** Fuse timer: countdown of primed TNT, TNT carts and swelling creepers. Shared with the nano suit (1 LP). */
    BLAST_WARNING(unit("blast_warning", 0xFF5A36, CHEST, HEAD)
        .shared(1).drain(2).visor().bandwidth(1).wingman((w, k) -> w.blast *= 1 - 0.4F * k)),
    /** Motion model: predicted paths and attack wind-ups of nearby creatures. */
    BEHAVIOR_PREDICTOR(unit("behavior_predictor", 0xC77DFF, HEAD)
        .drain(8).visor().mk2().bandwidth(3).wingman((w, k) -> w.melee *= 1 + 0.1F * k)),
    /** Tactical 3D holomap of the terrain and contacts around the wearer. */
    HOLOMAP(unit("holomap", 0x4DE1C1, HEAD)
        .drain(10).visor().mk2().bandwidth(3).wingman((w, k) -> w.scan *= 1 + 0.15F * k)),
    /** Threat sensor: who looks at or targets the wearer (yellow / red). Shared with the nano suit (1 LP). */
    THREAT_SENSOR(unit("threat_sensor", 0xFF3B30, CHEST)
        .shared(1).drain(6).visor().bandwidth(2).wingman((w, k) -> w.hunt *= 1 + 0.5F * k)),
    /** Deflector: spends EU to cancel the damage the armour lets through. */
    DEFLECTOR(unit("deflector", 0x5AB8FF, CHEST)
        .mk2().bandwidth(1).wingman(WingmanModules.OWN_CODE)),
    /**
     * Smart Trajectory Guidance (0.1.8.0): a lock frame on the HUD; locked creatures pull the
     * wearer's projectiles (vernier thrusters). Each guided projectile costs
     * {@link SmartGuidance#GUIDED_EU} EU in addition to the drain.
     */
    SMART_GUIDANCE(unit("smart_guidance", 0xFF4D6D, HEAD)
        .drain(6).visor().mk2().bandwidth(2).wingman((w, k) -> w.aim *= 1 - 0.3F * k)),
    /**
     * Resonance Deconstruction Field (0.1.8.0): a standing-wave field at the feet breaks the
     * blocks around the body while the wearer walks and pulls the drops in. Each block costs
     * EU in proportion to its hardness ({@link ResonanceField}).
     */
    RESONANCE_FIELD(unit("resonance_field", 0x9B7CFF, FEET, LEGS)
        .drain(2).mk2().bandwidth(1).wingman((w, k) -> w.health += k > 1 ? 8 : 4)),

    // ---------------------------------------------------------------- nano units (0.1.8.5)

    /**
     * Nano myofiber (legs, 2 LP, 3 EU/t): sprint +15 % (Mk.II +22 %), steps up one block. Burst:
     * Kinetic Dash, a horizontal dash of about 8 blocks (Mk.II 10). With an active nanosaber in hand:
     * HF sync (attack speed, light armour penetration).
     */
    MYOFIBER(unit("myofiber", 0x3DFFB4, LEGS)
        .nano(2).drain(3).mk2().wingman((w, k) -> w.melee *= 1 + 0.15F * k)
        .burst("kineticDash", 0, single(20, 22, 40), (p, piece, input) -> NanoBursts.dash(p, piece, input))),
    /** Thermoregulating membrane (chest, 2 LP, 2 EU/t): no freezing, fire -50 %, lava -30 %, heat sheds twice as fast (Mk.II -70 %, -50 %, x2.5). */
    THERMOREGULATOR(unit("thermoregulator", 0xFF8A3D, CHEST)
        .nano(2).drain(2).mk2().wingman((w, k) -> w.fire *= 1 - 0.6F * k)),
    /**
     * EMP emitter (chest, 3 LP). Burst: a 6-block pulse (Mk.II 8) that erases hostile projectiles in
     * flight, stuns creatures of the {@code emp_sensitive} tag and creepers (fuse stopped) for 3 s
     * (never the wearer's Wingmen, pets, allies or player-built golems) and breaks locks on the wearer
     * for 3 s. With PvP on, other players lose camouflage and guidance for 3 s.
     */
    EMP_EMITTER(unit("emp_emitter", 0x6FA8FF, CHEST)
        .nano(3).mk2().wingman((w, k) -> w.stagger *= 1 + 0.25F * k)
        .burst("emp", 3, single(35, 55, 200), (p, piece, input) -> NanoBursts.emp(p, piece))),
    /** Optical camouflage (chest, 3 LP). Sustained burst: up to 15 s unseen; attacking, a hit by a creature, projectile or explosion, an EMP or an overheat ends it. */
    OPTICAL_CAMO(unit("optical_camo", 0xBFF6FF, CHEST)
        .nano(3).mk2().wingman((w, k) -> w.stealth = true)
        .burst("opticalCamo", 1, new SuitBurstSpec(6, 10, 60, true), (p, piece, input) -> NanoBursts.startCamo(p, piece))),
    /** Toxin and radiation filter (head, 1 LP, 1 EU/t): no poison or wither, radiation -60 % (Mk.II -85 %, also hunger and nausea); a full nano suit with a working filter is radiation-proof. Shared with the quantum suit. */
    TOXIN_FILTER(unit("toxin_filter", 0x9CFF57, HEAD)
        .shared(1).drain(1).mk2().bandwidth(0).wingman((w, k) -> w.toxin = true)),
    /** Micro-capacitor lattice (any piece, 1 LP): +250 000 EU storage in that piece. Passive hardware, no switch. */
    MICRO_CAPACITOR(unit("micro_capacitor", 0xFFD45A, HEAD, CHEST, LEGS, FEET)
        .nano(1).mk2().alwaysOn().unpowered().wingman((w, k) -> w.reserve *= 1 + 0.25F * k)),

    // ---------------------------------------------------------------- nano units, phase 2 (0.1.8.6)

    /** Gecko setae (boots, 2 LP, 1 EU/t): climb walls while sneaking; no slow-down on soul sand or honey; grip on ice; the nano boots walk on powder snow. */
    GECKO_SETAE(unit("gecko_setae", 0x9BE15D, FEET)
        .nano(2).drain(1).mk2().wingman((w, k) -> w.foot *= 1 + 0.25F * k)),
    /** Shock gel (boots, 1 LP): the fall protection of the nano boots costs 70 % less; a jump right after a landing rebounds higher. */
    SHOCK_GEL(unit("shock_gel", 0x4FC3F7, FEET)
        .nano(1).mk2().alwaysOn().wingman((w, k) -> w.knock += 0.5F * k)),
    /** Heat-sink fins (chest or legs, 1 LP, no switch): heat cap +50 each (Mk.II +75), chest and legs fins add up; an overheat no longer slows the wearer. */
    HEAT_SINK_FINS(unit("heat_sink_fins", 0xFF6E40, CHEST, LEGS)
        .nano(1).mk2().alwaysOn().wingman((w, k) -> w.fireRate *= 1 - 0.15F * k)),
    /** Thermal camouflage (chest, 2 LP, 2 EU/t): creatures notice the wearer at 40 % of the distance sneaking, 75 % walking (0.1.11.341). */
    THERMAL_CAMO(unit("thermal_camo", 0x9575CD, CHEST)
        .nano(2).drain(2).mk2().wingman((w, k) -> w.dodge += 0.15F * k)),
    /** Jammer (helmet, 2 LP, 4 EU/t): hostile creatures beyond 12 blocks lose track (not bosses, nor a creature the wearer hit in the last 5 s); guided weapons cannot lock the wearer. */
    JAMMER(unit("jammer", 0xE040FB, HEAD)
        .nano(2).drain(4).mk2().wingman((w, k) -> w.jammer = true)),
    /** Nano recon cloud (helmet, 2 LP). Burst: creatures within 24 blocks in a 90 degree cone ahead glow for 10 s (seen by the wearer only); Mk.II 32 blocks all around, 15 s. */
    RECON_CLOUD(unit("recon_cloud", 0x64FFDA, HEAD)
        .nano(2).mk2().wingman((w, k) -> w.recon = true)
        .burst("reconCloud", 4, single(15, 15, 200), (p, piece, input) -> NanoBursts.recon(p, piece))),
    /** Kinetic armor mesh (chest, 2 LP). Burst: 6 s of a further 30 % damage cut (Mk.II 8 s, 40 %; total absorption at most 95 %). Also an HF sync source. */
    KINETIC_MESH(unit("kinetic_mesh", 0xFFB300, CHEST)
        .nano(2).mk2().wingman((w, k) -> w.projectile *= 1 - 0.3F * k)
        .burst("kineticMesh", 2, single(25, 30, 300), (p, piece, input) -> NanoBursts.startMesh(p, piece))),
    /** Self-repair coat (any piece, 1 LP, shared, switchable since 0.1.11.341): out of combat for 5 s, the wearer heals 0.5 health every 2 s (2 000 EU each). Only one copy works. */
    SELF_REPAIR(unit("self_repair", 0x69F0AE, HEAD, CHEST, LEGS, FEET)
        .shared(1).mk2().bandwidth(0).wingman((w, k) -> { w.repairDelay = 40; w.repairHeal += k; })),
    /** Hydrophobic coat (chest or legs, 1 LP, shared): no water drag, swimming +30 %. */
    HYDROPHOBIC(unit("hydrophobic", 0x40C4FF, CHEST, LEGS)
        .shared(1).mk2().alwaysOn().bandwidth(0).wingman((w, k) -> w.water = true)),
    /** Kinetic generator (legs, 1 LP, shared): 8 EU per block walked, 16 EU per block sprinted (Mk.II double). Works with an empty suit. */
    KINETIC_GENERATOR(unit("kinetic_generator", 0xFFEE58, LEGS)
        .shared(1).mk2().alwaysOn().unpowered().bandwidth(0).wingman((w, k) -> w.generate += Math.round(200 * k))),
    /** Solar skin (helmet or chest, 1 LP): 6 EU/t under open daylight (Mk.II 12), and the reserve refills 25 % faster then. Works with an empty suit. */
    SOLAR_SKIN(unit("solar_skin", 0xFFD740, HEAD, CHEST)
        .nano(1).mk2().alwaysOn().unpowered().wingman(WingmanModules.OWN_CODE)),

    // ---------------------------------------------------------------- quantum action units (0.1.10.0)

    /** Phase jump drive (leggings or boots). Action: Quantum Blink, a jump to the point in view (12 blocks; Mk.II 20 blocks, two charges). */
    PHASE_JUMP_DRIVE(unit("phase_jump_drive", 0x8F7CFF, LEGS, FEET)
        .mk2().bandwidth(2).wingman((w, k) -> w.boost *= 1 - 0.5F * k)),
    /** Phase modulator (chestplate). Action: Phase Shift, 1 s out of phase (Mk.II 1.5 s and a shock wave when it ends). */
    PHASE_MODULATOR(unit("phase_modulator", 0xD06BFF, CHEST)
        .mk2().bandwidth(3).wingman((w, k) -> w.boss *= 1 + 0.2F * k)),
    /** Coherence capacitor (leggings or boots): coherence maximum +50, regeneration +25 %. Passive. */
    COHERENCE_CAPACITOR(unit("coherence_capacitor", 0x5CE1E6, LEGS, FEET)
        .alwaysOn().bandwidth(0).wingman((w, k) -> w.upkeep *= 1 - 0.2F * k)),
    /** Entanglement relay (chestplate or leggings). Action: Entangled Volley, every Wingman hits the lock targets at the same moment. */
    ENTANGLEMENT_RELAY(unit("entanglement_relay", 0x6FF3D6, CHEST, LEGS)
        .bandwidth(3).wingman((w, k) -> w.charge *= 1 + 0.5F * k)),

    // ---------------------------------------------------------------- quantum phase 2 (0.1.10.1)

    /** Compute core (chestplate or leggings, 6 EU/t): compute bandwidth +8 QB and one more entanglement link. */
    COMPUTE_CORE(unit("compute_core", 0x7FD8FF, CHEST, LEGS)
        .drain(6).bandwidth(0).wingman((w, k) -> w.all *= 1 + 0.08F * k));

    private final Facts facts;
    private final SuitModuleTraits traits;
    /** The slots as an array: the per-tick checks iterate it without an iterator object. */
    private final EquipmentSlot[] slotArray;
    private final String featureKey, nameKey, descriptionKey;
    private final UnitRef ref;
    /** values() copies the array on each call; the tick paths use this shared copy (do not modify). */
    public static final SuitModuleType[] VALUES = values();
    /** The burst units in the order in which unassigned burst keys pick them. */
    public static final List<SuitModuleType> BURSTS = Arrays.stream(VALUES).filter(type -> type.facts.burst != null)
        .sorted(Comparator.comparingInt(type -> type.facts.burstOrder)).toList();

    SuitModuleType(Facts facts) {
        this.facts = facts.checked();
        this.traits = new SuitModuleTraits(facts.latticePoints, facts.classes, facts.burst);
        this.slotArray = facts.slots.toArray(new EquipmentSlot[0]);
        this.featureKey = "fcs_" + facts.id;
        this.nameKey = "module.mio_icif." + facts.id;
        this.descriptionKey = nameKey + ".desc";
        this.ref = new UnitRef(this, null);
    }

    /** A quantum unit; {@link Facts#nano} and {@link Facts#shared} change the class. */
    private static Facts unit(String id, int color, EquipmentSlot first, EquipmentSlot... rest) {
        return new Facts(id, color, EnumSet.of(first, rest));
    }

    private static SuitBurstSpec single(int reserve, int heat, int cooldownTicks) {
        return new SuitBurstSpec(reserve, heat, cooldownTicks, false);
    }

    /**
     * What the table says about one unit (0.1.11.416). Everything that only depends on the unit is here: the items, the config
     * switch, the console switch, the costs, the category, the burst and the Wingman effect follow from it. A fact that has no
     * sensible default must be stated: a missing one stops the game at the start instead of being 0 without a word.
     */
    private static final class Facts {
        private final String id;
        private final int color;
        private final Set<EquipmentSlot> slots;
        private Set<SuitClass> classes = EnumSet.of(SuitClass.QUANTUM);
        private long drain;
        private int latticePoints = 1, bandwidth = -1, burstOrder;
        private boolean visor, mk2, alwaysOn, unpowered;
        @Nullable private String burstName;
        @Nullable private SuitBurstSpec burst;
        @Nullable private BurstAction burstAction;
        @Nullable private WingmanModules.Effect wingman;

        private Facts(String id, int color, Set<EquipmentSlot> slots) {
            this.id = id;
            this.color = color;
            this.slots = slots;
        }

        /** Nano suit only (and the Living Nano Lining), at {@code points} lattice points. It costs no bandwidth. */
        private Facts nano(int points) { latticePoints = points; classes = EnumSet.of(SuitClass.NANO); bandwidth = 0; return this; }
        /** Both suits; {@code points} lattice points on a nano piece. */
        private Facts shared(int points) { latticePoints = points; classes = EnumSet.allOf(SuitClass.class); return this; }
        /** EU/t while the unit is on. */
        private Facts drain(long euPerTick) { drain = euPerTick; return this; }
        /** A sensor: shows its data only through a suit visor. */
        private Facts visor() { visor = true; return this; }
        /** There is a Mk.II item. */
        private Facts mk2() { mk2 = true; return this; }
        /** Passive hardware without a switch. */
        private Facts alwaysOn() { alwaysOn = true; return this; }
        /** Works with an empty suit. */
        private Facts unpowered() { unpowered = true; return this; }
        /** Compute bandwidth in QB at Mk.I; must be stated for every unit a quantum piece takes, 0 included. */
        private Facts bandwidth(int qb) { bandwidth = qb; return this; }
        /** What the unit does on a Wingman (its text: {@code gui.mio_icif.wingman.module.<id>}). */
        private Facts wingman(WingmanModules.Effect effect) { wingman = effect; return this; }
        /** A burst: its name in the config, its place in the key order, its default costs and what it does. */
        private Facts burst(String name, int order, SuitBurstSpec costs, BurstAction action) {
            burstName = name; burstOrder = order; burst = costs; burstAction = action; return this;
        }

        private Facts checked() {
            if (bandwidth < 0) throw new IllegalStateException("suit unit " + id + ": state its bandwidth");
            if (wingman == null) throw new IllegalStateException("suit unit " + id + ": state what it does on a Wingman");
            return this;
        }
    }

    /** Fires a built-in burst; false when it could not fire (nothing is paid then). */
    @FunctionalInterface
    public interface BurstAction {
        boolean fire(ServerPlayer player, ItemStack piece, Vec3 input);
    }

    public String id() { return facts.id; }
    /** Continuous draw while the unit is on. */
    public long drainPerTick() { return facts.drain; }
    /** Signature colour: item tint, HUD accents, station list. */
    public int color() { return facts.color; }
    /** A HUD unit shows its data only through a suit visor (quantum helmet; nano helmet for shared units). */
    public boolean needsVisor() { return facts.visor; }
    public Set<EquipmentSlot> slots() { return facts.slots; }
    public boolean fits(EquipmentSlot slot) { return facts.slots.contains(slot); }
    /** Equipment console switch key. */
    public String featureKey() { return featureKey; }
    public String nameKey() { return nameKey; }
    public String descriptionKey() { return descriptionKey; }

    /** 0.1.11.446: what the unit does, with the figures of the config; tier 2 is the line on what Mk.II adds. */
    public MutableComponent description(int tier) {
        return Component.translatable(tier >= 2 ? descriptionKey + ".mk2" : descriptionKey, NanoConfig.figures(this, tier));
    }
    EquipmentSlot[] slotArray() { return slotArray; }

    /** 0.1.8.5: suit classes, lattice points and burst. */
    public SuitModuleTraits traits() { return traits; }
    /** Lattice points on a nano piece. */
    public int latticePoints() { return traits.latticePoints(); }
    public boolean allows(SuitClass suitClass) { return traits.allows(suitClass); }
    public boolean nanoOnly() { return traits.allows(SuitClass.NANO) && !traits.allows(SuitClass.QUANTUM); }
    @Nullable public SuitBurstSpec burst() { return traits.burst(); }
    /** Three player-facing module categories shown in tooltips and the Modification Station. */
    public enum Category {
        ACTIVE("active", 0xFFB85C),
        SENSOR("sensor", 0x5CEBFF),
        PASSIVE("passive", 0x69F0AE);

        public final String id;
        public final int color;
        Category(String id, int color) { this.id = id; this.color = color; }
        public String nameKey() { return "module.mio_icif.category." + id; }
    }

    /** Player-facing category at the given tier: the deflector and the predictor get their action at Mk.II. */
    public Category category(int tier) {
        QuantumActions.Kind action = QuantumActions.kind(this);
        if (burst() != null || action != null && tier >= action.minTier) return Category.ACTIVE;
        return needsVisor() ? Category.SENSOR : Category.PASSIVE;
    }

    public Category category() { return category(1); }

    /** False for passive hardware: it works once installed and is not in the switch list of the Equipment Console. */
    public boolean switchable() { return !facts.alwaysOn; }
    /** False for units that work without suit energy (the generators and the capacitor). */
    public boolean needsPower() { return !facts.unpowered; }
    /** 0.1.8.6: the unit has a Mk.II item (stronger effect, -20 % drain). */
    public boolean hasMk2() { return facts.mk2; }
    /** 0.1.10.0: a unit of the suit computer with a Mk.II item, which costs 1 QB more. */
    public boolean quantumMk2() { return facts.mk2 && facts.bandwidth > 0; }
    /** 0.1.10.1: compute bandwidth in QB at {@code tier}. */
    public int bandwidth(int tier) { return facts.bandwidth + (tier >= 2 && quantumMk2() ? 1 : 0); }
    /** True for the units made for the nano lattice: each has an on/off switch in the server config. */
    public boolean nanoUnit() { return allows(SuitClass.NANO) && facts.mk2; }
    /** Name of the burst in the server config, or null. */
    @Nullable public String burstName() { return facts.burstName; }
    /** What the burst does, or null. */
    @Nullable public BurstAction burstAction() { return facts.burstAction; }
    /** 0.1.11.312: what the unit does on a Wingman. */
    public WingmanModules.Effect wingman() { return facts.wingman; }
    /** This unit in the view it shares with the addon units. */
    public UnitRef ref() { return ref; }

    @Nullable
    public static SuitModuleType byId(String id) {
        if (id == null) return null;
        SuitModuleType type = BY_ID.get(id);   // 0.1.11.299: a table (the cards of the HUD ask about eight times a frame)
        return type != null ? type : BY_ID.get(id.toLowerCase(Locale.ROOT));
    }

    private static final Map<String, SuitModuleType> BY_ID = new HashMap<>();
    static { for (SuitModuleType type : values()) BY_ID.put(type.id(), type); }
}
