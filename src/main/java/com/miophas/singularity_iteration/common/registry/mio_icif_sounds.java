package com.miophas.singularity_iteration.common.registry;

import com.miophas.singularity_iteration.common.Singularity_Iteration;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.block.SoundType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.DeferredSoundType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

@SuppressWarnings({"null", "deprecation"}) public class mio_icif_sounds {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS = DeferredRegister.create(Registries.SOUND_EVENT, Singularity_Iteration.MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> MACHINE_DEMOLISH = sound("machine.demolish");

    public static final DeferredHolder<SoundEvent, SoundEvent> NUCLEAR_EXPLOSION = sound("nuclear.explosion");

    public static final DeferredHolder<SoundEvent, SoundEvent> TOWER_LOCK = sound("tower.lock");
    public static final DeferredHolder<SoundEvent, SoundEvent> TOWER_CHARGE = sound("tower.charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> TOWER_FIRE = sound("tower.fire");
    public static final DeferredHolder<SoundEvent, SoundEvent> TOWER_HIT = sound("tower.hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> UI_CLICK = sound("ui.click");
    public static final DeferredHolder<SoundEvent, SoundEvent> UI_TOGGLE = sound("ui.toggle");
    public static final DeferredHolder<SoundEvent, SoundEvent> METAL_FORMER_SWITCH = sound("machine.metal_former.switch");
    public static final DeferredHolder<SoundEvent, SoundEvent> LASER_SHOT = sound("tool.laser.shot");
    public static final DeferredHolder<SoundEvent, SoundEvent> RIFLE_SHOT = sound("weapon.rifle.shot");
    public static final DeferredHolder<SoundEvent, SoundEvent> PLASMA_SHOT = sound("weapon.plasma.shot");
    public static final DeferredHolder<SoundEvent, SoundEvent> TACHYON_SHOT = sound("weapon.tachyon.shot");
    public static final DeferredHolder<SoundEvent, SoundEvent> TACHYON_HIT = sound("weapon.tachyon.hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> ENERGY_HIT = sound("weapon.energy.hit");
    /** 0.1.10.11: the mining laser's Ultra-High Energy Blast (replaces the vanilla explosion sound). */
    public static final DeferredHolder<SoundEvent, SoundEvent> LASER_ULTRA_BLAST = sound("weapon.laser.ultra_blast");
    public static final DeferredHolder<SoundEvent, SoundEvent> AIR_CANNON_CHARGE = sound("weapon.air_cannon.charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> AIR_CANNON_BLAST = sound("weapon.air_cannon.blast");
    public static final DeferredHolder<SoundEvent, SoundEvent> AIR_CANNON_HIT = sound("weapon.air_cannon.hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROCKET_LAUNCH = sound("weapon.rocket.launch");
    public static final DeferredHolder<SoundEvent, SoundEvent> TERMINAL_AMBIENT = sound("terminal.ambient");

    // Running-machine loops (which machine has which: assets/mio_icif/acoustics/machines.json)
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_CENTRIFUGE = sound("machine.loop.centrifuge");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_SAW = sound("machine.loop.saw");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_FLUID = sound("machine.loop.fluid");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_REACTOR = sound("machine.loop.reactor");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_DRILL = sound("machine.loop.drill");
    // 0.1.11.353: one loop per machine family, in the old IC2 style (ElevenLabs, leveled for profile volume 0.6)
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_MACERATOR = sound("machine.loop.macerator");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_RECYCLER = sound("machine.loop.recycler");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_METAL_FORMER = sound("machine.loop.metal_former");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_LATHE = sound("machine.loop.lathe");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_EXTRACTOR = sound("machine.loop.extractor");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_WASHER = sound("machine.loop.washer");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_BATCH_CRAFTER = sound("machine.loop.batch_crafter");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_MAGNETIZER = sound("machine.loop.magnetizer");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_CROP_MATRON = sound("machine.loop.crop_matron");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_ELECTRIC_FURNACE = sound("machine.loop.electric_furnace");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_INDUCTION_FURNACE = sound("machine.loop.induction_furnace");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_BLAST_FURNACE = sound("machine.loop.blast_furnace");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_COMBUSTION_HEAT = sound("machine.loop.combustion_heat");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_ELECTRIC_HEATER = sound("machine.loop.electric_heater");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_PUMP = sound("machine.loop.pump");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_CANNER = sound("machine.loop.canner");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_FERMENTER = sound("machine.loop.fermenter");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_FLUID_VALVE = sound("machine.loop.fluid_valve");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_DISTILLER = sound("machine.loop.distiller");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_REFINERY = sound("machine.loop.refinery");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_COOLANT_INJECTOR = sound("machine.loop.coolant_injector");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_STEAM_BOILER = sound("machine.loop.steam_boiler");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_HEAT_EXCHANGER = sound("machine.loop.heat_exchanger");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_ELECTROLYZER = sound("machine.loop.electrolyzer");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_DIESEL = sound("machine.loop.diesel");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_GEOTHERMAL = sound("machine.loop.geothermal");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_ITEM_BURNER = sound("machine.loop.item_burner");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_KINETIC_GEN = sound("machine.loop.kinetic_gen");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_ELECTRIC_MOTOR = sound("machine.loop.electric_motor");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_STIRLING = sound("machine.loop.stirling");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_STEAM_TURBINE = sound("machine.loop.steam_turbine");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_WIND = sound("machine.loop.wind");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_WATER_WHEEL = sound("machine.loop.water_wheel");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_RTG = sound("machine.loop.rtg");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_QUANTUM_GEN = sound("machine.loop.quantum_gen");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_GEOMAGNETIC = sound("machine.loop.geomagnetic");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_PHOTON_SOLAR = sound("machine.loop.photon_solar");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_MATTER_FAB = sound("machine.loop.matter_fab");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_REPLICATOR = sound("machine.loop.replicator");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_TELEPORTER = sound("machine.loop.teleporter");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_MOLECULAR = sound("machine.loop.molecular");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_NEUTRON = sound("machine.loop.neutron");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_CHUNK_LOADER = sound("machine.loop.chunk_loader");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_TERRAFORMER = sound("machine.loop.terraformer");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_SCANNER = sound("machine.loop.scanner");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_QUANTUM_STATION = sound("machine.loop.quantum_station");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_PATTERN_STORAGE = sound("machine.loop.pattern_storage");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_TESLA = sound("machine.loop.tesla");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_TRANSFORMER = sound("machine.loop.transformer");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_CHARGER = sound("machine.loop.charger");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_WIRELESS_NODE = sound("machine.loop.wireless_node");

    // Armory suit-up sequence (original synthesized effects, tools/armory_sfx.py)
    public static final DeferredHolder<SoundEvent, SoundEvent> ARMORY_JET_LOOP = sound("armory.jet_loop");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARMORY_LAUNCH = sound("armory.launch");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARMORY_FLYBY = sound("armory.flyby");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARMORY_LATCH = sound("armory.latch");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARMORY_LOCK = sound("armory.lock");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARMORY_HISS = sound("armory.hiss");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARMORY_UNLOCK = sound("armory.unlock");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARMORY_PURGE = sound("armory.purge");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARMORY_COMPLETE = sound("armory.complete");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARMORY_ALARM = sound("armory.alarm");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARMORY_HATCH = sound("armory.hatch");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARMORY_BRAKE = sound("armory.brake");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARMORY_PULSE = sound("armory.pulse");
    // 0.1.8.0 (tools/sfx_180.py): heavy mechanical lock when a piece docks
    public static final DeferredHolder<SoundEvent, SoundEvent> ARMORY_SEAL = sound("armory.seal");

    // 0.1.8.1 loop names; since 0.1.11.353 their files hold the new compressor and servo loops
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_COMPRESSOR = sound("machine.loop.compressor");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOP_SERVO = sound("machine.loop.servo");
    // 0.1.8.1 (tools/sfx_181.py): jetpack thrusters, played by JetpackSoundClient
    public static final DeferredHolder<SoundEvent, SoundEvent> JETPACK_ELECTRIC_LOOP = sound("jetpack.electric.loop");
    public static final DeferredHolder<SoundEvent, SoundEvent> JETPACK_ADVANCED_LOOP = sound("jetpack.advanced.loop");
    public static final DeferredHolder<SoundEvent, SoundEvent> JETPACK_IONIC_LOOP = sound("jetpack.ionic.loop");
    public static final DeferredHolder<SoundEvent, SoundEvent> JETPACK_IGNITE = sound("jetpack.ignite");
    public static final DeferredHolder<SoundEvent, SoundEvent> JETPACK_SHUTDOWN = sound("jetpack.shutdown");

    // 0.1.7.34 Special Maneuver Mode and FCS cues (original synthesized effects, tools/gen_sfx_034.py)
    /** 0.1.11.129 (armour and flight overhaul E6): the field hum of the quantum suit's electromagnetic drive and of the Wingmen;
     *  a placeholder on the vanilla beacon hum until its own sound comes (sounds.json). */
    public static final DeferredHolder<SoundEvent, SoundEvent> SUIT_EM_HUM = sound("suit.em_hum");
    public static final DeferredHolder<SoundEvent, SoundEvent> MANEUVER_BOOM = sound("maneuver.boom");
    public static final DeferredHolder<SoundEvent, SoundEvent> MANEUVER_WIND = sound("maneuver.wind");
    public static final DeferredHolder<SoundEvent, SoundEvent> MANEUVER_TAKEOFF = sound("maneuver.takeoff");
    public static final DeferredHolder<SoundEvent, SoundEvent> FCS_ECHO = sound("fcs.echo");
    public static final DeferredHolder<SoundEvent, SoundEvent> FCS_LOCK = sound("fcs.lock");
    public static final DeferredHolder<SoundEvent, SoundEvent> FCS_BLAST_BEEP = sound("fcs.blast_beep");

    // 0.1.8.5 nano suit units (original synthesized effects, tools/sfx_185.py)
    public static final DeferredHolder<SoundEvent, SoundEvent> NANO_DASH = sound("nano.dash");
    public static final DeferredHolder<SoundEvent, SoundEvent> NANO_EMP = sound("nano.emp");
    public static final DeferredHolder<SoundEvent, SoundEvent> NANO_CAMO_ON = sound("nano.camo_on");
    public static final DeferredHolder<SoundEvent, SoundEvent> NANO_CAMO_OFF = sound("nano.camo_off");
    public static final DeferredHolder<SoundEvent, SoundEvent> NANO_OVERHEAT = sound("nano.overheat");
    public static final DeferredHolder<SoundEvent, SoundEvent> NANO_DENIED = sound("nano.denied");
    public static final DeferredHolder<SoundEvent, SoundEvent> NANO_HF_SYNC = sound("nano.hf_sync");
    // 0.1.8.6 nano suit phase 2 (tools/sfx_186.py)
    public static final DeferredHolder<SoundEvent, SoundEvent> NANO_MESH_ON = sound("nano.mesh_on");
    public static final DeferredHolder<SoundEvent, SoundEvent> NANO_MESH_HIT = sound("nano.mesh_hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> NANO_RECON = sound("nano.recon");
    public static final DeferredHolder<SoundEvent, SoundEvent> NANO_REBOUND = sound("nano.rebound");
    public static final DeferredHolder<SoundEvent, SoundEvent> NANO_REPAIR = sound("nano.repair");
    // 0.1.9.0 frame cores (tools/sfx_190.py)
    public static final DeferredHolder<SoundEvent, SoundEvent> CORE_DISCHARGE = sound("core.discharge");
    public static final DeferredHolder<SoundEvent, SoundEvent> CORE_INSTALL = sound("core.install");
    /** 0.1.9.1: Wingman thruster boost, Wingman target lock, deflector photon barrier, sensor active scan. */
    public static final DeferredHolder<SoundEvent, SoundEvent> WINGMAN_BOOST = sound("wingman.boost");
    public static final DeferredHolder<SoundEvent, SoundEvent> WINGMAN_LOCK = sound("wingman.lock");
    /**
     * 0.1.11.450: the drive of a Wingman; a suit that falls, the line that carries it, charge that goes over (loops); hold taken, the core
     * that starts anew. 0.1.11.453: the last two have recordings of their own. 0.1.11.454: each part fails with its own sound.
     */
    public static final DeferredHolder<SoundEvent, SoundEvent> WINGMAN_DRIVE = sound("wingman.drive");
    public static final DeferredHolder<SoundEvent, SoundEvent> WINGMAN_FALL = sound("wingman.fall");
    public static final DeferredHolder<SoundEvent, SoundEvent> WINGMAN_LINE = sound("wingman.line");
    public static final DeferredHolder<SoundEvent, SoundEvent> WINGMAN_CHARGE = sound("wingman.charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> WINGMAN_CATCH = sound("wingman.catch");
    public static final DeferredHolder<SoundEvent, SoundEvent> WINGMAN_RESTART = sound("wingman.restart");
    public static final DeferredHolder<SoundEvent, SoundEvent> WINGMAN_FAULT_THRUST = sound("wingman.fault.thrust");
    public static final DeferredHolder<SoundEvent, SoundEvent> WINGMAN_FAULT_CORE = sound("wingman.fault.core");
    public static final DeferredHolder<SoundEvent, SoundEvent> WINGMAN_FAULT_EYES = sound("wingman.fault.eyes");
    public static final DeferredHolder<SoundEvent, SoundEvent> WINGMAN_FAULT_ARMS = sound("wingman.fault.arms");
    public static final DeferredHolder<SoundEvent, SoundEvent> WINGMAN_FAULT_LINK = sound("wingman.fault.link");
    /** 0.1.11.454: what strikes the armour of a Wingman (it was the cry of a man); the line lets go, the suit is set down, its armour is patched. */
    public static final DeferredHolder<SoundEvent, SoundEvent> WINGMAN_HIT_BLADE = sound("wingman.hit.blade");
    public static final DeferredHolder<SoundEvent, SoundEvent> WINGMAN_HIT_SHOT = sound("wingman.hit.shot");
    public static final DeferredHolder<SoundEvent, SoundEvent> WINGMAN_HIT_BLAST = sound("wingman.hit.blast");
    public static final DeferredHolder<SoundEvent, SoundEvent> WINGMAN_HIT_HEAT = sound("wingman.hit.heat");
    public static final DeferredHolder<SoundEvent, SoundEvent> WINGMAN_HIT_SHOCK = sound("wingman.hit.shock");
    public static final DeferredHolder<SoundEvent, SoundEvent> WINGMAN_RELEASE = sound("wingman.rescue.release");
    public static final DeferredHolder<SoundEvent, SoundEvent> WINGMAN_GROUND = sound("wingman.rescue.ground");
    public static final DeferredHolder<SoundEvent, SoundEvent> WINGMAN_PATCH = sound("wingman.rescue.patch");
    /** 0.1.11.454: the work on a suit in its bay ({@code BayWork}). */
    public static final DeferredHolder<SoundEvent, SoundEvent> BAY_CLAMP = sound("wingman.service.clamp");
    public static final DeferredHolder<SoundEvent, SoundEvent> BAY_PANEL = sound("wingman.service.panel");
    public static final DeferredHolder<SoundEvent, SoundEvent> BAY_EXTRACT = sound("wingman.service.extract");
    public static final DeferredHolder<SoundEvent, SoundEvent> BAY_WELD = sound("wingman.service.weld");
    public static final DeferredHolder<SoundEvent, SoundEvent> BAY_FIT = sound("wingman.service.fit");
    public static final DeferredHolder<SoundEvent, SoundEvent> BAY_TEST = sound("wingman.service.test");
    public static final DeferredHolder<SoundEvent, SoundEvent> BAY_CLEAR = sound("wingman.service.clear");
    /**
     * 0.1.11.453: the blows of a powered suit, the blast of a rocket and of a suit that is lost, a shield that gives way (they were sounds
     * of the game); a piece on the pod and off it.
     */
    public static final DeferredHolder<SoundEvent, SoundEvent> COMBAT_SWING = sound("combat.melee.swing");
    public static final DeferredHolder<SoundEvent, SoundEvent> COMBAT_HIT = sound("combat.melee.hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> COMBAT_HEAVY = sound("combat.melee.heavy");
    public static final DeferredHolder<SoundEvent, SoundEvent> COMBAT_BLAST_SMALL = sound("combat.blast.small");
    public static final DeferredHolder<SoundEvent, SoundEvent> COMBAT_BLAST_LARGE = sound("combat.blast.large");
    public static final DeferredHolder<SoundEvent, SoundEvent> COMBAT_SHIELD_BREAK = sound("combat.shield_break");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHOWCASE_PLACE = sound("armory.showcase.place");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHOWCASE_TAKE = sound("armory.showcase.take");
    /** 0.1.11.453: the charge of the squad finisher at a fifth, two fifths and so on to full; one timbre that climbs. */
    public static final java.util.List<DeferredHolder<SoundEvent, SoundEvent>> COMBAT_LINK = java.util.List.of(sound("combat.link.1"), sound("combat.link.2"),
        sound("combat.link.3"), sound("combat.link.4"), sound("combat.link.5"));
    /** 0.1.11.453: a body in flight goes into the water and out of it, its thrusters under water (loop); what the wearer hears of the suit that cools. */
    public static final DeferredHolder<SoundEvent, SoundEvent> WATER_ENTER = sound("flight.water.enter");
    public static final DeferredHolder<SoundEvent, SoundEvent> WATER_LEAVE = sound("flight.water.leave");
    public static final DeferredHolder<SoundEvent, SoundEvent> WATER_CAVITATION = sound("flight.water.cavitation");
    public static final DeferredHolder<SoundEvent, SoundEvent> OWN_COOLING = sound("suit.own.cooling");
    public static final DeferredHolder<SoundEvent, SoundEvent> OWN_CIRCULATION = sound("suit.own.circulation");
    public static final DeferredHolder<SoundEvent, SoundEvent> OWN_VALVE = sound("suit.own.valve");
    public static final DeferredHolder<SoundEvent, SoundEvent> PHOTON_BARRIER = sound("suit.photon_barrier");
    /** 0.1.10.0 quantum actions, decoherence and the visor boot (tools/sfx_1100.py). */
    public static final DeferredHolder<SoundEvent, SoundEvent> QUANTUM_BLINK = sound("suit.quantum_blink");
    public static final DeferredHolder<SoundEvent, SoundEvent> PHASE_ON = sound("suit.phase_on");
    public static final DeferredHolder<SoundEvent, SoundEvent> PHASE_OFF = sound("suit.phase_off");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_ON = sound("suit.field_on");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_OFF = sound("suit.field_off");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_CATCH = sound("suit.field_catch");
    public static final DeferredHolder<SoundEvent, SoundEvent> DILATION_ON = sound("suit.dilation_on");
    public static final DeferredHolder<SoundEvent, SoundEvent> DILATION_OFF = sound("suit.dilation_off");
    public static final DeferredHolder<SoundEvent, SoundEvent> VOLLEY_ORDER = sound("suit.volley_order");
    public static final DeferredHolder<SoundEvent, SoundEvent> VOLLEY_IMPACT = sound("suit.volley_impact");
    public static final DeferredHolder<SoundEvent, SoundEvent> DECOHERENCE = sound("suit.decoherence");
    public static final DeferredHolder<SoundEvent, SoundEvent> VISOR_BOOT = sound("suit.visor_boot");
    /** 0.1.10.1 entanglement links, chain combos, the resonance burst (tools/sfx_1101.py). */
    public static final DeferredHolder<SoundEvent, SoundEvent> LINK_ON = sound("suit.link_on");
    public static final DeferredHolder<SoundEvent, SoundEvent> COMBO = sound("suit.combo");
    public static final DeferredHolder<SoundEvent, SoundEvent> RESONANCE_BURST = sound("suit.resonance_burst");
    /** 0.1.10.2 quantum command, holo table and propulsion (tools/sfx_1102.py). */
    public static final DeferredHolder<SoundEvent, SoundEvent> WHEEL_OPEN = sound("command.wheel_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> WHEEL_SELECT = sound("command.wheel_select");
    public static final DeferredHolder<SoundEvent, SoundEvent> ORDER_ACK = sound("command.order_ack");
    public static final DeferredHolder<SoundEvent, SoundEvent> QUANTUM_RECALL = sound("command.quantum_recall");
    public static final DeferredHolder<SoundEvent, SoundEvent> HOLO_OPEN = sound("command.holo_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> HOLO_CLOSE = sound("command.holo_close");
    public static final DeferredHolder<SoundEvent, SoundEvent> THRUSTER_LAND = sound("suit.thruster_land");

    /** 0.1.11.447 schemes, single units, the gravity well and the totality: events of their own on recordings the mod has (sounds.json). */
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHEME = sound("suit.scheme");
    public static final DeferredHolder<SoundEvent, SoundEvent> UNIT_OUT = sound("suit.unit_out");
    public static final DeferredHolder<SoundEvent, SoundEvent> UNIT_IN = sound("suit.unit_in");
    public static final DeferredHolder<SoundEvent, SoundEvent> TOTALITY_ON = sound("suit.totality_on");
    public static final DeferredHolder<SoundEvent, SoundEvent> TOTALITY_OFF = sound("suit.totality_off");
    public static final DeferredHolder<SoundEvent, SoundEvent> GRAVITY_WELL = sound("core.gravity_well");

    /** 0.1.11.448: one turn of the crank of the manual kinetic generator. */
    public static final DeferredHolder<SoundEvent, SoundEvent> CRANK = sound("machine.workshop.crank");

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUND_EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(
            ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, name)));
    }

    // 0.1.11.451: the recordings of the sound batches S6 to S8 (docs/design/acoustics_assets.md)
    /** Cables and pipes. */
    public static final DeferredHolder<SoundEvent, SoundEvent> CABLE_BREAK = sound("cable.break");
    public static final DeferredHolder<SoundEvent, SoundEvent> CABLE_CONNECT = sound("cable.connect");
    public static final DeferredHolder<SoundEvent, SoundEvent> CABLE_DISCONNECT = sound("cable.disconnect");
    public static final DeferredHolder<SoundEvent, SoundEvent> CABLE_STRIP = sound("cable.strip");
    public static final DeferredHolder<SoundEvent, SoundEvent> CABLE_INSULATE = sound("cable.insulate");
    /** 0.1.11.451 (sound batch S6): tools in the hand. The motors of drill and chainsaw are crafts (acoustics/crafts.json). */
    public static final DeferredHolder<SoundEvent, SoundEvent> TOOL_WRENCH_TURN = sound("tool.wrench.turn");
    public static final DeferredHolder<SoundEvent, SoundEvent> TOOL_WRENCH_POWER = sound("tool.wrench.power");
    public static final DeferredHolder<SoundEvent, SoundEvent> TOOL_HAMMER_STRIKE = sound("tool.hammer.strike");
    public static final DeferredHolder<SoundEvent, SoundEvent> TOOL_CUTTER_SNIP = sound("tool.cutter.snip");
    public static final DeferredHolder<SoundEvent, SoundEvent> TOOL_TREETAP_COLLECT = sound("tool.treetap.collect");
    public static final DeferredHolder<SoundEvent, SoundEvent> TOOL_DRILL_MODE = sound("tool.drill.mode");
    public static final DeferredHolder<SoundEvent, SoundEvent> TOOL_CHAINSAW_MODE = sound("tool.chainsaw.mode");
    public static final DeferredHolder<SoundEvent, SoundEvent> TOOL_POWER_EMPTY = sound("tool.power.empty");
    public static final DeferredHolder<SoundEvent, SoundEvent> TOOL_WRENCH_GRIP = sound("tool.wrench.grip");
    public static final DeferredHolder<SoundEvent, SoundEvent> TOOL_WRENCH_SLIP = sound("tool.wrench.slip");
    /** Blocks of the mod: the shell of a machine, reinforced stone and glass, scaffolds, foam, hatches. */
    public static final DeferredHolder<SoundEvent, SoundEvent> BUILD_MACHINE_PLACE = sound("build.machine.place");
    public static final DeferredHolder<SoundEvent, SoundEvent> BUILD_CASING_HIT = sound("build.casing.hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> BUILD_CASING_BREAK = sound("build.casing.break");
    public static final DeferredHolder<SoundEvent, SoundEvent> BUILD_GLASS_PLACE = sound("build.glass.place");
    public static final DeferredHolder<SoundEvent, SoundEvent> BUILD_GLASS_BREAK = sound("build.glass.break");
    public static final DeferredHolder<SoundEvent, SoundEvent> BUILD_REINFORCED_PLACE = sound("build.reinforced.place");
    public static final DeferredHolder<SoundEvent, SoundEvent> BUILD_REINFORCED_BREAK = sound("build.reinforced.break");
    public static final DeferredHolder<SoundEvent, SoundEvent> BUILD_SCAFFOLD_WOOD = sound("build.scaffold.wood");
    public static final DeferredHolder<SoundEvent, SoundEvent> BUILD_SCAFFOLD_METAL = sound("build.scaffold.metal");
    public static final DeferredHolder<SoundEvent, SoundEvent> BUILD_GRATING_STEP = sound("build.grating.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> BUILD_FOAM_APPLY = sound("build.foam.apply");
    public static final DeferredHolder<SoundEvent, SoundEvent> BUILD_FOAM_HARDEN = sound("build.foam.harden");
    public static final DeferredHolder<SoundEvent, SoundEvent> BUILD_HATCH_OPEN = sound("build.hatch.open");
    public static final DeferredHolder<SoundEvent, SoundEvent> BUILD_HATCH_CLOSE = sound("build.hatch.close");
    public static final DeferredHolder<SoundEvent, SoundEvent> PIPE_CONNECT = sound("pipe.connect");
    public static final DeferredHolder<SoundEvent, SoundEvent> PIPE_DISCONNECT = sound("pipe.disconnect");
    /** What is done to a machine with its cover open. */
    public static final DeferredHolder<SoundEvent, SoundEvent> SERVICE_MODULE_IN = sound("service.module_in");
    public static final DeferredHolder<SoundEvent, SoundEvent> SERVICE_MODULE_OUT = sound("service.module_out");
    public static final DeferredHolder<SoundEvent, SoundEvent> SERVICE_BATTERY_IN = sound("service.battery_in");
    public static final DeferredHolder<SoundEvent, SoundEvent> SERVICE_BATTERY_OUT = sound("service.battery_out");
    public static final DeferredHolder<SoundEvent, SoundEvent> SERVICE_FUSE = sound("service.fuse");
    public static final DeferredHolder<SoundEvent, SoundEvent> SERVICE_CALIBRATE = sound("service.calibrate");
    /** Boxes. */
    public static final DeferredHolder<SoundEvent, SoundEvent> STORAGE_OPEN = sound("storage.open");
    public static final DeferredHolder<SoundEvent, SoundEvent> STORAGE_CLOSE = sound("storage.close");
    /** Fluid cells. */
    public static final DeferredHolder<SoundEvent, SoundEvent> CELL_FILL = sound("cell.fill");
    public static final DeferredHolder<SoundEvent, SoundEvent> CELL_EMPTY = sound("cell.empty");
    public static final DeferredHolder<SoundEvent, SoundEvent> CELL_HOT = sound("cell.hot");
    /** Earmuffs. */
    public static final DeferredHolder<SoundEvent, SoundEvent> EARMUFFS_ON = sound("earmuffs.on");
    public static final DeferredHolder<SoundEvent, SoundEvent> EARMUFFS_OFF = sound("earmuffs.off");
    /** 0.1.11.451 (sound batch S7): screens. They stay with the game, thus they come with the finger. */
    public static final DeferredHolder<SoundEvent, SoundEvent> UI_TAB = sound("ui.tab");
    public static final DeferredHolder<SoundEvent, SoundEvent> UI_PAGE = sound("ui.page");
    public static final DeferredHolder<SoundEvent, SoundEvent> UI_SELECT = sound("ui.select");
    public static final DeferredHolder<SoundEvent, SoundEvent> UI_CONFIRM = sound("ui.confirm");
    public static final DeferredHolder<SoundEvent, SoundEvent> UI_CANCEL = sound("ui.cancel");
    public static final DeferredHolder<SoundEvent, SoundEvent> UI_REJECT = sound("ui.reject");
    public static final DeferredHolder<SoundEvent, SoundEvent> UI_SLIDER = sound("ui.slider");
    public static final DeferredHolder<SoundEvent, SoundEvent> UI_SLOT = sound("ui.slot");
    public static final DeferredHolder<SoundEvent, SoundEvent> UI_FILTER = sound("ui.filter");
    public static final DeferredHolder<SoundEvent, SoundEvent> UI_OPEN = sound("ui.open");
    public static final DeferredHolder<SoundEvent, SoundEvent> UI_CLOSE = sound("ui.close");
    public static final DeferredHolder<SoundEvent, SoundEvent> UI_EXPAND = sound("ui.expand");
    public static final DeferredHolder<SoundEvent, SoundEvent> UI_COLLAPSE = sound("ui.collapse");
    public static final DeferredHolder<SoundEvent, SoundEvent> UI_RESET = sound("ui.reset");
    public static final DeferredHolder<SoundEvent, SoundEvent> UI_SAVE = sound("ui.save");
    public static final DeferredHolder<SoundEvent, SoundEvent> UI_UNLOCK = sound("ui.unlock");
    /** The energy terminal. */
    public static final DeferredHolder<SoundEvent, SoundEvent> TERMINAL_BOOT = sound("terminal.boot");
    public static final DeferredHolder<SoundEvent, SoundEvent> TERMINAL_LOGIN = sound("terminal.login");
    public static final DeferredHolder<SoundEvent, SoundEvent> TERMINAL_LOGOUT = sound("terminal.logout");
    public static final DeferredHolder<SoundEvent, SoundEvent> TERMINAL_SHUTDOWN = sound("terminal.shutdown");
    public static final DeferredHolder<SoundEvent, SoundEvent> TERMINAL_REFRESH = sound("terminal.refresh");
    public static final DeferredHolder<SoundEvent, SoundEvent> TERMINAL_CONNECT = sound("terminal.connect");
    public static final DeferredHolder<SoundEvent, SoundEvent> TERMINAL_DISCONNECT = sound("terminal.disconnect");
    public static final DeferredHolder<SoundEvent, SoundEvent> TERMINAL_PRIORITY = sound("terminal.priority");
    public static final DeferredHolder<SoundEvent, SoundEvent> TERMINAL_ISOLATE = sound("terminal.isolate");
    public static final DeferredHolder<SoundEvent, SoundEvent> TERMINAL_RESTORE = sound("terminal.restore");
    public static final DeferredHolder<SoundEvent, SoundEvent> TERMINAL_OVERLOAD = sound("terminal.overload");
    public static final DeferredHolder<SoundEvent, SoundEvent> TERMINAL_NORMAL = sound("terminal.normal");
    public static final DeferredHolder<SoundEvent, SoundEvent> TERMINAL_OFFLINE = sound("terminal.offline");
    /** Scanner, pattern storage, replicator. */
    public static final DeferredHolder<SoundEvent, SoundEvent> PATTERN_PICK = sound("pattern.pick");
    public static final DeferredHolder<SoundEvent, SoundEvent> PATTERN_READ = sound("pattern.read");
    public static final DeferredHolder<SoundEvent, SoundEvent> PATTERN_WRITE = sound("pattern.write");
    public static final DeferredHolder<SoundEvent, SoundEvent> PATTERN_COPY = sound("pattern.copy");
    public static final DeferredHolder<SoundEvent, SoundEvent> PATTERN_ERASE = sound("pattern.erase");
    public static final DeferredHolder<SoundEvent, SoundEvent> PATTERN_FULL = sound("pattern.full");
    public static final DeferredHolder<SoundEvent, SoundEvent> PATTERN_VERIFY = sound("pattern.verify");
    /** 0.1.11.486 (LATTICE): what moves in a base; and what the Armory lets go, takes back and puts into a hand. */
    public static final DeferredHolder<SoundEvent, SoundEvent> BASTION_GATE_OPEN = sound("bastion.gate.open");
    public static final DeferredHolder<SoundEvent, SoundEvent> BASTION_GATE_SHUT = sound("bastion.gate.shut");
    public static final DeferredHolder<SoundEvent, SoundEvent> BASTION_ROOF_OPEN = sound("bastion.roof.open");
    public static final DeferredHolder<SoundEvent, SoundEvent> BASTION_ROOF_SHUT = sound("bastion.roof.shut");
    public static final DeferredHolder<SoundEvent, SoundEvent> BASTION_DOOR_OPEN = sound("bastion.door.open");
    public static final DeferredHolder<SoundEvent, SoundEvent> BASTION_DOOR_SHUT = sound("bastion.door.shut");
    public static final DeferredHolder<SoundEvent, SoundEvent> BASTION_LIFT_STOP = sound("bastion.lift.stop");
    public static final DeferredHolder<SoundEvent, SoundEvent> BASTION_DRUM_TURN = sound("bastion.drum.turn");
    public static final DeferredHolder<SoundEvent, SoundEvent> BASTION_WALL_OPEN = sound("bastion.wall.open");
    public static final DeferredHolder<SoundEvent, SoundEvent> BASTION_CELLS_GRIP = sound("bastion.cells.grip");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARMORY_ARM_RELEASE = sound("armory.arm.release");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARMORY_LIFT_LIGHT = sound("armory.lift.light");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARMORY_LIFT_HEAVY = sound("armory.lift.heavy");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARMORY_HOME = sound("armory.home");
    public static final DeferredHolder<SoundEvent, SoundEvent> HANDHELD_READY_TOOL = sound("handheld.ready.tool");
    public static final DeferredHolder<SoundEvent, SoundEvent> HANDHELD_READY_WEAPON = sound("handheld.ready.weapon");
    public static final DeferredHolder<SoundEvent, SoundEvent> BASTION_GATE_RUN = sound("bastion.gate.run");
    public static final DeferredHolder<SoundEvent, SoundEvent> BASTION_LIFT_RUN = sound("bastion.lift.run");
    public static final DeferredHolder<SoundEvent, SoundEvent> BASTION_CELLS_CARRY = sound("bastion.cells.carry");
    /** Transfers. */
    public static final DeferredHolder<SoundEvent, SoundEvent> DATA_BEGIN = sound("data.begin");
    public static final DeferredHolder<SoundEvent, SoundEvent> DATA_TRANSFER = sound("data.transfer");
    public static final DeferredHolder<SoundEvent, SoundEvent> DATA_COMPLETE = sound("data.complete");
    public static final DeferredHolder<SoundEvent, SoundEvent> DATA_FAILED = sound("data.failed");
    /** The builder. */
    public static final DeferredHolder<SoundEvent, SoundEvent> BLUEPRINT_PREVIEW = sound("blueprint.preview");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLUEPRINT_UPLOAD = sound("blueprint.upload");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLUEPRINT_PLACE = sound("blueprint.place");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLUEPRINT_FINISH = sound("blueprint.finish");
    /** Trades. */
    public static final DeferredHolder<SoundEvent, SoundEvent> TRADE_ORDER = sound("trade.order");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRADE_SOLD = sound("trade.sold");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRADE_BID = sound("trade.bid");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRADE_FAILED = sound("trade.failed");
    /** Advancements with a sound of their own. */
    public static final DeferredHolder<SoundEvent, SoundEvent> PROGRESS_ROOT = sound("progress.root");
    public static final DeferredHolder<SoundEvent, SoundEvent> PROGRESS_INDUSTRIAL_PROLOGUE = sound("progress.industrial_prologue");
    public static final DeferredHolder<SoundEvent, SoundEvent> PROGRESS_INDUSTRIAL_AGE = sound("progress.industrial_age");
    public static final DeferredHolder<SoundEvent, SoundEvent> PROGRESS_ENERGY_TERMINAL = sound("progress.energy_terminal");
    public static final DeferredHolder<SoundEvent, SoundEvent> PROGRESS_STEAM_ENGINE = sound("progress.steam_engine");
    public static final DeferredHolder<SoundEvent, SoundEvent> PROGRESS_NANO_SET = sound("progress.nano_set");
    public static final DeferredHolder<SoundEvent, SoundEvent> PROGRESS_QUANTUM_SET = sound("progress.quantum_set");
    public static final DeferredHolder<SoundEvent, SoundEvent> PROGRESS_FUSION_FORMED = sound("progress.fusion_formed");
    public static final DeferredHolder<SoundEvent, SoundEvent> PROGRESS_FUSION_IGNITION = sound("progress.fusion_ignition");
    public static final DeferredHolder<SoundEvent, SoundEvent> PROGRESS_FUSION_FULL_POWER = sound("progress.fusion_full_power");
    public static final DeferredHolder<SoundEvent, SoundEvent> PROGRESS_QUANTUM_JUMP = sound("progress.quantum_jump");
    public static final DeferredHolder<SoundEvent, SoundEvent> PROGRESS_REALITY_REFACTOR = sound("progress.reality_refactor");
    public static final DeferredHolder<SoundEvent, SoundEvent> PROGRESS_SINGULARITY_ORE = sound("progress.singularity_ore");
    /** A Wingman that shoots past. */
    public static final DeferredHolder<SoundEvent, SoundEvent> WINGMAN_PASS = sound("wingman.pass");
    /** 0.1.11.451 (sound batch S8): flight, armour, energy and the radio of the squad. */
    public static final DeferredHolder<SoundEvent, SoundEvent> FLIGHT_BRAKE = sound("flight.brake");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLIGHT_TOUCHDOWN = sound("flight.touchdown");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARMOR_VISOR_CLOSE = sound("armor.visor_close");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARMOR_VISOR_OPEN = sound("armor.visor_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARMOR_SERVO = sound("armor.servo");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARMOR_STEP = sound("armor.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARMOR_CHARGE = sound("armor.charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARMOR_BREAK = sound("armor.break");
    public static final DeferredHolder<SoundEvent, SoundEvent> WEAPON_ROCKET_PASS = sound("weapon.rocket.pass");
    public static final DeferredHolder<SoundEvent, SoundEvent> POWER_WARM = sound("power.warm");
    public static final DeferredHolder<SoundEvent, SoundEvent> POWER_FOLD = sound("power.fold");
    /** The words of the squad radio. */
    public static final DeferredHolder<SoundEvent, SoundEvent> TAC_LOW = sound("tac.low");
    public static final DeferredHolder<SoundEvent, SoundEvent> TAC_DRIVE = sound("tac.drive");
    public static final DeferredHolder<SoundEvent, SoundEvent> TAC_JAM = sound("tac.jam");
    public static final DeferredHolder<SoundEvent, SoundEvent> TAC_HIT = sound("tac.hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> TAC_PHASE = sound("tac.phase");
    public static final DeferredHolder<SoundEvent, SoundEvent> TAC_RESCUE = sound("tac.rescue");
    public static final DeferredHolder<SoundEvent, SoundEvent> TAC_CAUGHT = sound("tac.caught");
    public static final DeferredHolder<SoundEvent, SoundEvent> TAC_JOIN = sound("tac.join");
    public static final DeferredHolder<SoundEvent, SoundEvent> TAC_HOME = sound("tac.home");
    public static final DeferredHolder<SoundEvent, SoundEvent> TAC_RELIEF = sound("tac.relief");
    public static final DeferredHolder<SoundEvent, SoundEvent> TAC_RESERVE = sound("tac.reserve");
    public static final DeferredHolder<SoundEvent, SoundEvent> TAC_ENTER = sound("tac.enter");
    public static final DeferredHolder<SoundEvent, SoundEvent> TAC_EXIT = sound("tac.exit");
    public static final DeferredHolder<SoundEvent, SoundEvent> TAC_WITHDRAW = sound("tac.withdraw");
    public static final DeferredHolder<SoundEvent, SoundEvent> TAC_HELP = sound("tac.help");
    public static final DeferredHolder<SoundEvent, SoundEvent> TAC_DOWN = sound("tac.down");
    public static final DeferredHolder<SoundEvent, SoundEvent> TAC_CRITICAL = sound("tac.critical");
    public static final DeferredHolder<SoundEvent, SoundEvent> TAC_WARD_DOWN = sound("tac.ward_down");

    /*
     * 0.1.11.451: what the blocks of the mod sound like. The events are read when they sound, thus a block can take its type
     * before the sounds are registered. The game plays "place" and "break" at 0.8 of the pitch of the type: 1.25 gives the
     * recording as it was made.
     */
    private static final SoundType MACHINE_SOUND_TYPE = blockSounds(SoundType.METAL, BUILD_CASING_BREAK, BUILD_MACHINE_PLACE, BUILD_CASING_HIT);
    private static final SoundType GLASS_SOUND_TYPE = blockSounds(SoundType.GLASS, BUILD_GLASS_BREAK, BUILD_GLASS_PLACE, SoundType.GLASS::getHitSound);
    private static final SoundType REINFORCED_SOUND_TYPE = blockSounds(SoundType.STONE, BUILD_REINFORCED_BREAK, BUILD_REINFORCED_PLACE, SoundType.STONE::getHitSound);
    private static final SoundType WOOD_SCAFFOLD_SOUND_TYPE = blockSounds(SoundType.WOOD, SoundType.WOOD::getBreakSound, BUILD_SCAFFOLD_WOOD, SoundType.WOOD::getHitSound);
    private static final SoundType METAL_SCAFFOLD_SOUND_TYPE = new DeferredSoundType(1.0F, 1.25F, BUILD_CASING_BREAK, BUILD_GRATING_STEP, BUILD_SCAFFOLD_METAL, BUILD_CASING_HIT, SoundType.METAL::getFallSound);
    private static final SoundType CABLE_SOUND_TYPE = blockSounds(SoundType.WOOL, CABLE_DISCONNECT, CABLE_CONNECT, SoundType.WOOL::getHitSound);
    private static final SoundType PIPE_SOUND_TYPE = blockSounds(SoundType.METAL, PIPE_DISCONNECT, PIPE_CONNECT, SoundType.METAL::getHitSound);
    private static final SoundType FOAM_SOUND_TYPE = blockSounds(SoundType.WOOL, SoundType.WOOL::getBreakSound, BUILD_FOAM_APPLY, SoundType.WOOL::getHitSound);

    /** Steps and falls stay those of the vanilla material. */
    private static SoundType blockSounds(SoundType base, Supplier<SoundEvent> broken, Supplier<SoundEvent> placed, Supplier<SoundEvent> hit) {
        return new DeferredSoundType(1.0F, 1.25F, broken, base::getStepSound, placed, hit, base::getFallSound);
    }

    /** The shell of a machine, a metal box or a tank. */
    public static SoundType getMachineSoundType() { return MACHINE_SOUND_TYPE; }

    /** Alloy glass, irradiant glass. */
    public static SoundType getGlassSoundType() { return GLASS_SOUND_TYPE; }

    /** Reinforced stone. */
    public static SoundType getReinforcedSoundType() { return REINFORCED_SOUND_TYPE; }

    public static SoundType getScaffoldSoundType(boolean wood) { return wood ? WOOD_SCAFFOLD_SOUND_TYPE : METAL_SCAFFOLD_SOUND_TYPE; }

    public static SoundType getCableSoundType() { return CABLE_SOUND_TYPE; }

    public static SoundType getPipeSoundType() { return PIPE_SOUND_TYPE; }

    /** Wet construction foam. */
    public static SoundType getFoamSoundType() { return FOAM_SOUND_TYPE; }

    public static void register(IEventBus eventBus) {
        SOUND_EVENTS.register(eventBus);
    }
}