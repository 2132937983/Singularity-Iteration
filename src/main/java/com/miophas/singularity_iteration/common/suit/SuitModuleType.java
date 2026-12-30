// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

import static net.minecraft.world.entity.EquipmentSlot.CHEST;
import static net.minecraft.world.entity.EquipmentSlot.FEET;
import static net.minecraft.world.entity.EquipmentSlot.HEAD;
import static net.minecraft.world.entity.EquipmentSlot.LEGS;

import com.miophas.singularity_iteration.common.armory.WingmanModules;
import com.miophas.singularity_iteration.common.suit.nano.NanoBursts;
import com.miophas.singularity_iteration.common.suit.rule.Blueprint;
import com.miophas.singularity_iteration.common.suit.rule.Discipline;
import com.miophas.singularity_iteration.common.suit.rule.UnitLineage;
import com.miophas.singularity_iteration.core.api.suit.SuitBurstSpec;
import com.miophas.singularity_iteration.core.api.suit.SuitClass;
import com.miophas.singularity_iteration.core.api.suit.SuitModuleTraits;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The built-in units of the two suits and what each of them does (0.1.7.33, one table since 0.1.11.416).
 *
 * <p>0.1.11.447: 24 units, each a machine of its own (there were 33, some of them one small bonus). What a unit is (where it
 * fits, its size, its drain, its discipline, how much each scheme wants it) stands in {@link Blueprint}; its numbers stand in
 * {@code rule.Figure}, three levels each. Here is what needs the game: the burst and the effect on a Wingman. The ids of the
 * nine units that went into others live on in {@link UnitLineage}.
 *
 * <p>A piece takes every unit that fits its slot; the bay of the piece limits how many run at the same time
 * ({@link SuitModules#bay}). A unit on two worn pieces works once, at the better of the two.
 */
public enum SuitModuleType {
    /** Seismic array: outlines the ores around the wearer. */
    ORE_SCANNER(unit().wingman((w, k) -> w.caveScan *= 1 + 0.25F * k)),
    /** Induction sensor: voltage tier and flow of the grid in view and in the current chunk. */
    GRID_TELEMETRY(unit().wingman((w, k) -> w.upkeep *= 1 - 0.1F * k)),
    /** Biometric scan: outlines and tags the living beings in range. */
    ENTITY_ESP(unit().wingman((w, k) -> w.scan *= 1 + 0.25F * k)),
    /** Motion model: predicted paths and attack wind-ups. Action from level 2: Time Dilation. */
    BEHAVIOR_PREDICTOR(unit().wingman((w, k) -> w.melee *= 1 + 0.1F * k)),
    /** Tactical 3D map of the terrain and the contacts around the wearer. */
    HOLOMAP(unit().wingman((w, k) -> w.scan *= 1 + 0.15F * k)),
    /** Who looks at or hunts the wearer, and what is about to explode (it took over the blast warning). Both suits. */
    THREAT_SENSOR(unit().wingman((w, k) -> { w.hunt *= 1 + 0.5F * k; w.blast *= 1 - 0.4F * k; })),
    /** Shield points before the armour. Action from level 2: Force Field. */
    DEFLECTOR(unit().wingman(WingmanModules.OWN_CODE)),
    /**
     * Fire-control computer: the path, the impact point and the lead of a shot (it took over the ballistic computer), a lock
     * frame, and vernier guidance of the wearer's shots at {@link SmartGuidance#GUIDED_EU} EU each.
     */
    SMART_GUIDANCE(unit().wingman((w, k) -> { w.aim *= 1 - 0.3F * k; w.ranged *= 1 + 0.15F * k; })),
    /** A standing wave at the feet that breaks the blocks around the walking wearer ({@link ResonanceField}). */
    RESONANCE_FIELD(unit().wingman((w, k) -> w.health += k > 1 ? 8 : 4)),

    // ---------------------------------------------------------------- nano units

    /** Faster sprint, a step of one block, HF sync with an active nanosaber. Burst: Kinetic Dash. */
    MYOFIBER(unit().wingman((w, k) -> w.melee *= 1 + 0.15F * k)
        .burst("kineticDash", 0, single(20, 22, 40), (p, piece, input) -> NanoBursts.dash(p, piece, input))),
    /**
     * Heat regulation: no frost, less fire and lava damage, faster cooling, a higher heat cap (the heat-sink fins are part of
     * it now: the caps of the chest and the legs add up, and an overheat does not slow the wearer).
     */
    THERMOREGULATOR(unit().wingman((w, k) -> { w.fire *= 1 - 0.6F * k; w.fireRate *= 1 - 0.15F * k; })),
    /**
     * Electronic warfare array: hostile beings beyond its range lose track of the wearer and guided weapons cannot lock on
     * (the jammer is part of it now). Burst: EMP, a pulse that erases hostile shots and stuns machines.
     */
    EMP_EMITTER(unit().wingman((w, k) -> { w.stagger *= 1 + 0.25F * k; w.jammer = true; })
        .burst("emp", 3, single(35, 55, 200), (p, piece, input) -> NanoBursts.emp(p, piece))),
    /** Creatures notice the wearer later (the thermal camouflage is part of it now). Sustained burst: unseen, for as long as the heat allows. */
    OPTICAL_CAMO(unit().wingman((w, k) -> { w.stealth = true; w.dodge += 0.15F * k; })
        .burst("opticalCamo", 1, new SuitBurstSpec(6, 10, 60, true), (p, piece, input) -> NanoBursts.startCamo(p, piece))),
    /** Environment seal: no poison or wither, less radiation, no water drag (the hydrophobic coat is part of it now). Both suits. */
    TOXIN_FILTER(unit().wingman((w, k) -> { w.toxin = true; w.water = true; })),
    /**
     * Micro-energy lattice: storage in its piece, and EU from walking and from daylight (the kinetic generator and the solar
     * skin are part of it now). Part of the piece: it cannot be stowed, and it works in an empty suit. Both suits.
     */
    MICRO_CAPACITOR(unit().wingman((w, k) -> { w.reserve *= 1 + 0.25F * k; w.generate += Math.round(200 * k); })),
    /** Adaptive soles: cheaper fall protection, a rebound jump, wall climbing and grip (the gecko setae are part of it now). */
    SHOCK_GEL(unit().wingman((w, k) -> { w.knock += 0.5F * k; w.foot *= 1 + 0.25F * k; })),
    /** Burst: a cloud of nano sensors shows the creatures ahead (from level 2 all around) through walls. */
    RECON_CLOUD(unit().wingman((w, k) -> w.recon = true)
        .burst("reconCloud", 4, single(15, 15, 200), (p, piece, input) -> NanoBursts.recon(p, piece))),
    /** Burst: the weave hardens and cuts the damage that is left. Also an HF sync source. */
    KINETIC_MESH(unit().wingman((w, k) -> w.projectile *= 1 - 0.3F * k)
        .burst("kineticMesh", 2, single(25, 30, 300), (p, piece, input) -> NanoBursts.startMesh(p, piece))),
    /** Heals the wearer some seconds after the last damage. Both suits. */
    SELF_REPAIR(unit().wingman((w, k) -> { w.repairDelay = 40; w.repairHeal += k; })),

    // ---------------------------------------------------------------- quantum action units

    /** Action: Quantum Blink, a jump to the point in view. */
    PHASE_JUMP_DRIVE(unit().wingman((w, k) -> w.boost *= 1 - 0.5F * k)),
    /** Action: Phase Shift, out of phase for a moment; from level 2 a shock wave ends it. */
    PHASE_MODULATOR(unit().wingman((w, k) -> w.boss *= 1 + 0.2F * k)),
    /** More coherence, and faster. */
    COHERENCE_CAPACITOR(unit().wingman((w, k) -> w.upkeep *= 1 - 0.2F * k)),
    /** Action: Entangled Volley, every Wingman hits the locked targets at the same moment. */
    ENTANGLEMENT_RELAY(unit().wingman((w, k) -> w.charge *= 1 + 0.5F * k)),
    /** A second focus discipline, and faster coherence. */
    COMPUTE_CORE(unit().wingman((w, k) -> w.all *= 1 + 0.08F * k));

    private final Blueprint blueprint;
    private final Facts facts;
    private final SuitModuleTraits traits;
    private final Set<EquipmentSlot> slots;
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
        this.blueprint = Blueprint.valueOf(name());
        this.facts = facts;
        if (facts.wingman == null) throw new IllegalStateException("suit unit " + name() + ": state what it does on a Wingman");
        Set<SuitClass> classes = EnumSet.noneOf(SuitClass.class);
        if (blueprint.nano) classes.add(SuitClass.NANO);
        if (blueprint.quantum) classes.add(SuitClass.QUANTUM);
        this.traits = new SuitModuleTraits(blueprint.size, classes, facts.burst);
        this.slots = EnumSet.noneOf(EquipmentSlot.class);
        for (EquipmentSlot slot : SlotCode.ORDER) if (blueprint.fits.indexOf(SlotCode.of(slot)) >= 0) slots.add(slot);
        this.slotArray = slots.stream().sorted(Comparator.comparingInt((EquipmentSlot slot) -> slot.getIndex()).reversed()).toArray(EquipmentSlot[]::new);
        this.featureKey = "fcs_" + blueprint.id;
        this.nameKey = "module.mio_icif." + blueprint.id;
        this.descriptionKey = nameKey + ".desc";
        this.ref = new UnitRef(this, null);
    }

    /** The letters of {@link Blueprint#fits}. */
    private static final class SlotCode {
        private static final EquipmentSlot[] ORDER = {HEAD, CHEST, LEGS, FEET};
        private static char of(EquipmentSlot slot) { return slot == HEAD ? 'H' : slot == CHEST ? 'C' : slot == LEGS ? 'L' : 'F'; }
    }

    private static Facts unit() { return new Facts(); }

    private static SuitBurstSpec single(int price, int heat, int cooldownTicks) {
        return new SuitBurstSpec(price, heat, cooldownTicks, false);
    }

    /** What a unit does that needs the game. A unit without a stated Wingman effect stops the game at the start. */
    private static final class Facts {
        private int burstOrder;
        @Nullable private String burstName;
        @Nullable private SuitBurstSpec burst;
        @Nullable private BurstAction burstAction;
        @Nullable private WingmanModules.Effect wingman;

        /** What the unit does on a Wingman (its text: {@code gui.mio_icif.wingman.module.<id>}). */
        private Facts wingman(WingmanModules.Effect effect) { wingman = effect; return this; }
        /** A burst: its name in the config, its place in the key order, its default costs and what it does. */
        private Facts burst(String name, int order, SuitBurstSpec costs, BurstAction action) {
            burstName = name; burstOrder = order; burst = costs; burstAction = action; return this;
        }
    }

    /** Fires a built-in burst; false when it could not fire (nothing is paid then). */
    @FunctionalInterface
    public interface BurstAction {
        boolean fire(ServerPlayer player, ItemStack piece, Vec3 input);
    }

    /** What the unit is, without the game. */
    public Blueprint blueprint() { return blueprint; }
    public String id() { return blueprint.id; }
    /** Continuous draw while the unit has work. */
    public long drainPerTick() { return blueprint.drain; }
    /** Signature colour: item tint, HUD accents, station list. */
    public int color() { return blueprint.color; }
    public Discipline discipline() { return blueprint.discipline; }
    /** A HUD unit shows its data only through a suit visor (quantum helmet; nano helmet for shared units). */
    public boolean needsVisor() { return blueprint.is(Blueprint.Trait.VISOR); }
    public Set<EquipmentSlot> slots() { return Collections.unmodifiableSet(slots); }
    public boolean fits(EquipmentSlot slot) { return slots.contains(slot); }
    /** Equipment console switch key. */
    public String featureKey() { return featureKey; }
    public String nameKey() { return nameKey; }
    public String descriptionKey() { return descriptionKey; }

    /** What the unit does, in one sentence; its numbers are in the figure lines ({@link ModuleText#figures}). */
    public MutableComponent description() { return Component.translatable(descriptionKey); }
    EquipmentSlot[] slotArray() { return slotArray; }

    /** 0.1.8.5: suit classes, lattice points and burst. */
    public SuitModuleTraits traits() { return traits; }
    /** What the unit takes of the bay of a nano piece (or of the lining) while it runs. */
    public int latticePoints() { return traits.latticePoints(); }
    public boolean allows(SuitClass suitClass) { return traits.allows(suitClass); }
    public boolean nanoOnly() { return blueprint.inner(); }
    @Nullable public SuitBurstSpec burst() { return traits.burst(); }

    /** False for the unit that is part of its piece: it always runs and has no switch. */
    public boolean switchable() { return !blueprint.is(Blueprint.Trait.STRUCTURAL); }
    /** False for a unit that works without suit energy. */
    public boolean needsPower() { return !blueprint.is(Blueprint.Trait.UNPOWERED); }
    /** 0.1.8.6: the unit has a Mk.II item (one level more, -20 % drain). */
    public boolean hasMk2() { return blueprint.is(Blueprint.Trait.MK2); }
    /** True for the units made for the nano lattice: each has an on/off switch in the server config. */
    public boolean nanoUnit() { return blueprint.nano && hasMk2(); }
    /** Name of the burst in the server config, or null. */
    @Nullable public String burstName() { return facts.burstName; }
    /** What the burst does, or null. */
    @Nullable public BurstAction burstAction() { return facts.burstAction; }
    /** 0.1.11.312: what the unit does on a Wingman. */
    public WingmanModules.Effect wingman() { return facts.wingman; }
    /** This unit in the view it shares with the addon units. */
    public UnitRef ref() { return ref; }

    /** The unit of an id; the id of a unit that went into another gives that one ({@link UnitLineage}). */
    @Nullable
    public static SuitModuleType byId(String id) {
        if (id == null) return null;
        SuitModuleType type = BY_ID.get(id);   // 0.1.11.299: a table (the cards of the HUD ask about eight times a frame)
        return type != null ? type : BY_ID.get(id.toLowerCase(Locale.ROOT));
    }

    private static final Map<String, SuitModuleType> BY_ID = new HashMap<>();
    static {
        for (SuitModuleType type : VALUES) BY_ID.put(type.id(), type);
        UnitLineage.table().forEach((old, now) -> BY_ID.put(old, BY_ID.get(now)));
    }
}
