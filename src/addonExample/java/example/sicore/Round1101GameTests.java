package example.sicore;

import com.miophas.singularity_iteration.core.api.suit.SuitBandwidth;
import com.miophas.singularity_iteration.core.api.suit.SuitQuantumCore;
import com.miophas.singularity_iteration.core.api.suit.SuitSynergies;
import com.miophas.singularity_iteration.core.prefab.item.ArmorFeatures;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTests of 0.1.10.1 (quantum phase Q2): Predictive Guidance, the Quantum Tunnel discount, the Resonant
 * Deflection burst, the Afterimage Decoy and the public synergy and bandwidth API. 0.1.11.447: links by hand and the compute
 * bandwidth are gone; a coupling works when both of its units run, and the public bandwidth view shows the load of the bays.
 * The SI common classes are reached by reflection (the addon module may only use the core API).
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round1101GameTests {
    private static final String COUPLINGS = "suit.Couplings", MODULES = "suit.SuitModules", SYNERGIES = "suit.quantum.QuantumSynergies",
        CORE = "suit.quantum.QuantumCore", ACTIONS = "suit.quantum.QuantumActions";

    static ItemStack piece(String path, String... units) {
        ItemStack stack = Round1100GameTests.charged("armor/item_armor_quantum_" + path);
        for (String u : units) {
            if (!Round1100GameTests.install(stack, u, 1)) throw new AssertionError("install " + u + " on " + path);
        }
        return stack;
    }

    /** True while the coupling {@code key} works. */
    static boolean active(ServerPlayer p, String key) {
        return (Boolean) Round33GameTests.call(Round33GameTests.common(COUPLINGS), "active", p, key);
    }

    static float floatField(Object target, String name) {
        try {
            return target.getClass().getField(name).getFloat(target);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(name, e);
        }
    }

    static void setLong(Object target, String name, long value) {
        try {
            target.getClass().getField(name).setLong(target, value);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(name, e);
        }
    }

    /**
     * 0.1.11.447: no hub, no limit and no link by hand: a coupling works while both of its units run, and stops when one of
     * them is stowed or missing; an unknown key is never active.
     */
    @GameTest(template = "empty", batch = "round1101_links", timeoutTicks = 20)
    public static void couplingsFollowTheRunningUnits(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        p.setItemSlot(EquipmentSlot.HEAD, piece("helmet", "SMART_GUIDANCE", "BEHAVIOR_PREDICTOR", "ENTITY_ESP", "HOLOMAP"));
        h.assertTrue(active(p, "predictive_guidance"), "both units run on one piece, but the coupling is off");
        h.assertTrue(!active(p, "threat_sight"), "a coupling without its first unit works");
        p.setItemSlot(EquipmentSlot.CHEST, piece("chestplate", "THREAT_SENSOR"));
        @SuppressWarnings("unchecked")
        List<String> on = (List<String>) Round33GameTests.call(Round33GameTests.common(COUPLINGS), "activeKeys", p);
        h.assertTrue(on.containsAll(List.of("predictive_guidance", "threat_sight", "blast_forecast")), "working at once: " + on);
        h.assertTrue(!on.contains("fleet_datalink") && !active(p, "fleet_datalink"), "the fleet datalink works without the relay");
        h.assertTrue(!active(p, "no_such_synergy"), "an unknown key is active");
        // stow one unit: its couplings stop, the others go on; the unit stays installed
        ItemStack helmet = p.getItemBySlot(EquipmentSlot.HEAD);
        ArmorFeatures.setEnabled(helmet, "fcs_behavior_predictor", false);
        h.assertTrue(!active(p, "predictive_guidance") && !active(p, "blast_forecast") && active(p, "threat_sight"),
            "after the predictor was stowed: " + Round33GameTests.call(Round33GameTests.common(COUPLINGS), "activeKeys", p));
        h.assertTrue(Round33GameTests.installed(helmet).contains("behavior_predictor"), "a stowed unit left the piece");
        ArmorFeatures.setEnabled(helmet, "fcs_behavior_predictor", true);
        h.assertTrue(active(p, "predictive_guidance"), "the coupling did not come back with its unit");
        Round33GameTests.remove(p);
        h.succeed();
    }

    /**
     * 0.1.11.447: there is no compute bandwidth. The public view shows what the running units of the quantum pieces take and
     * the room of their bays, so the load never goes over the budget, whatever is installed.
     */
    @GameTest(template = "empty", batch = "round1101_bandwidth", timeoutTicks = 20)
    public static void bandwidthViewShowsTheBays(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        h.assertTrue(SuitBandwidth.load(p) == 0 && SuitBandwidth.budget(p) == 0, "a player without a suit has a load");
        ItemStack[] suit = {piece("helmet", "ENTITY_ESP", "BEHAVIOR_PREDICTOR", "HOLOMAP", "SMART_GUIDANCE"),
            piece("chestplate", "THREAT_SENSOR", "PHASE_MODULATOR", "DEFLECTOR"),
            piece("leggings", "GRID_TELEMETRY", "RESONANCE_FIELD"), piece("boots", "ORE_SCANNER", "RESONANCE_FIELD")};
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        int room = 0;
        for (int i = 0; i < 4; i++) {
            p.setItemSlot(slots[i], suit[i]);
            room += Round1100GameTests.capacity(suit[i]);
        }
        h.assertTrue(SuitBandwidth.budget(p) == room && SuitBandwidth.load(p) == room, "full bays: " + SuitBandwidth.load(p) + "/" + SuitBandwidth.budget(p) + ", room " + room);
        // one unit more than the helmet takes: installed, not running
        h.assertTrue(Round1100GameTests.install(suit[0], "GRID_TELEMETRY", 1), "a full helmet refused a unit");
        h.assertTrue(SuitBandwidth.load(p) == room, "the load went over the bays: " + SuitBandwidth.load(p));
        // a bay expander and a compute core on the chest: one more of each
        h.assertTrue((Boolean) Round33GameTests.call(Round33GameTests.common(MODULES), "expand", suit[1]), "the chest bay was refused");
        h.assertTrue(SuitBandwidth.budget(p) == room + 1 && SuitBandwidth.load(p) == room, "after the expander " + SuitBandwidth.load(p) + "/" + SuitBandwidth.budget(p));
        Round1100GameTests.install(suit[1], "COMPUTE_CORE", 1);
        h.assertTrue(SuitBandwidth.budget(p) == room + 1 && SuitBandwidth.load(p) == room + 1, "with the core " + SuitBandwidth.load(p) + "/" + SuitBandwidth.budget(p));
        Round33GameTests.remove(p);
        h.succeed();
    }

    /** Predictive Guidance works when both units run: +2 locks and +4 degrees of turn on what the fire control has at its level. */
    @GameTest(template = "empty", batch = "round1101_synergies", timeoutTicks = 20)
    public static void predictiveGuidanceAddsLocks(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        ItemStack helmet = piece("helmet", "SMART_GUIDANCE");
        p.setItemSlot(EquipmentSlot.HEAD, helmet);
        p.setItemSlot(EquipmentSlot.CHEST, piece("chestplate"));
        Class<?> guidance = Round33GameTests.common("suit.SmartGuidance");
        int locks1 = (int) Round33GameTests.figure("LOCKS", 1), locks2 = (int) Round33GameTests.figure("LOCKS", 2);
        double turn1 = Round33GameTests.figure("LOCK_TURN", 1), turn2 = Round33GameTests.figure("LOCK_TURN", 2);
        h.assertTrue(locks2 > locks1 && turn2 > turn1, "level 2 is not better than level 1");
        h.assertTrue((Integer) Round33GameTests.call(guidance, "maxLocks", p) == locks1, "Mk.I locks without predictor");
        Round1100GameTests.install(helmet, "BEHAVIOR_PREDICTOR", 1);
        p.setItemSlot(EquipmentSlot.HEAD, helmet);
        h.assertTrue(active(p, "predictive_guidance"), "the coupling did not start with both units");
        h.assertTrue((Integer) Round33GameTests.call(guidance, "maxLocks", p) == locks1 + 2, "locks with the coupling");
        h.assertTrue((Double) Round33GameTests.call(guidance, "turnDegrees", p) == turn1 + 4, "turn with the coupling");
        Round1100GameTests.install(helmet, "SMART_GUIDANCE", 2);
        p.setItemSlot(EquipmentSlot.HEAD, helmet);
        h.assertTrue((Integer) Round33GameTests.call(guidance, "maxLocks", p) == locks2 + 2, "Mk.II locks with the coupling");
        h.assertTrue((Double) Round33GameTests.call(guidance, "turnDegrees", p) == turn2 + 4, "Mk.II turn with the coupling");
        h.succeed();
    }

    /** Quantum Tunnel: a phase shift right after a blink costs half; later it costs the full price. */
    @GameTest(template = "empty", batch = "round1101_combos", timeoutTicks = 20)
    public static void quantumTunnelHalvesThePhaseCost(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        p.setItemSlot(EquipmentSlot.CHEST, piece("chestplate", "PHASE_MODULATOR"));
        Object state = Round33GameTests.call(Round33GameTests.common(CORE), "state", p);
        Object keys = Round33GameTests.call(Round33GameTests.common("suit.nano.NanoSuit"), "state", p);
        Object unit = Round1100GameTests.unitRef("PHASE_MODULATOR");
        setLong(state, "lastBlink", h.getLevel().getGameTime());
        Round33GameTests.call(Round33GameTests.common(ACTIONS), "request", p, keys, unit, Vec3.ZERO);
        float spent = 100F - SuitQuantumCore.coherence(p);
        h.assertTrue(Math.abs(spent - 17.5F) < 0.01F, "tunnel phase shift cost " + spent);
        h.succeed();
    }

    /** Resonant Deflection: enough deflected damage bursts on the hostile creatures around. */
    @GameTest(template = "empty", batch = "round1101_synergies", timeoutTicks = 20)
    public static void resonantDeflectionBursts(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        p.setItemSlot(EquipmentSlot.CHEST, piece("chestplate", "DEFLECTOR"));
        p.setItemSlot(EquipmentSlot.LEGS, piece("leggings", "RESONANCE_FIELD"));
        h.assertTrue(active(p, "resonant_deflection"), "resonant deflection is not active");
        Zombie zombie = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(3.0, 2, 1.5));
        float before = zombie.getHealth();
        Object state = Round33GameTests.call(Round33GameTests.common(CORE), "state", p);
        Round33GameTests.call(Round33GameTests.common(SYNERGIES), "deflected", p, 12F);         // 25 % = 3: below the threshold
        h.assertTrue(zombie.getHealth() == before && floatField(state, "resonance") > 2.9F, "an early burst or no charge");
        Round33GameTests.call(Round33GameTests.common(SYNERGIES), "deflected", p, 24F);         // +6 = 9: bursts
        h.assertTrue(zombie.getHealth() < before && floatField(state, "resonance") == 0F, "no burst: " + zombie.getHealth());
        h.succeed();
    }

    /** Afterimage Decoy: a hunter loses the wearer and may not take him back while the decoy lasts. */
    @GameTest(template = "empty", batch = "round1101_synergies", timeoutTicks = 20)
    public static void afterimageDecoyDrawsHunters(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        p.setItemSlot(EquipmentSlot.HEAD, piece("helmet", "BEHAVIOR_PREDICTOR"));
        p.setItemSlot(EquipmentSlot.CHEST, piece("chestplate"));
        p.setItemSlot(EquipmentSlot.LEGS, piece("leggings", "PHASE_JUMP_DRIVE"));
        h.assertTrue(active(p, "afterimage_decoy"), "the decoy coupling is not active");
        Zombie zombie = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(4.5, 2, 1.5));
        zombie.setTarget(p);
        Object state = Round33GameTests.call(Round33GameTests.common(CORE), "state", p);
        Round33GameTests.call(Round33GameTests.common(SYNERGIES), "decoy", p, state, p.position());
        h.assertTrue(zombie.getTarget() == null, "the hunter kept its target");
        h.assertTrue((Boolean) Round33GameTests.call(Round33GameTests.common(SYNERGIES), "drawnByDecoy", zombie, p), "the hunter is not drawn");
        h.succeed();
    }

    /** The synergy and bandwidth API: addon entries register and resolve; bad ids and costs are refused. */
    @GameTest(template = "empty", batch = "round1101_api")
    public static void synergyAndBandwidthApi(GameTestHelper h) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(CoreExampleMod.ID, "test_synergy");
        SuitSynergies.register(id, CoreExampleMod.ID + ":test_unit", "entity_esp");
        h.assertTrue(SuitSynergies.get(id.toString()) != null, "the registered synergy is missing");
        @SuppressWarnings("unchecked")
        List<String> keys = (List<String>) Round33GameTests.call(Round33GameTests.common(COUPLINGS), "allKeys");
        h.assertTrue(keys.contains(id.toString()) && keys.indexOf("predictive_guidance") == 0, "the coupling list " + keys);
        h.assertTrue(refused(() -> SuitSynergies.register(ResourceLocation.withDefaultNamespace("bad"), "a:b", "entity_esp")), "a minecraft: synergy");
        h.assertTrue(refused(() -> SuitSynergies.register(ResourceLocation.fromNamespaceAndPath(CoreExampleMod.ID, "same"), "entity_esp", "entity_esp")),
            "a synergy of one unit with itself");
        ResourceLocation unit = ResourceLocation.fromNamespaceAndPath(CoreExampleMod.ID, "test_unit");
        SuitBandwidth.register(unit, 5);
        h.assertTrue(SuitBandwidth.cost(unit.toString()) == 5 && SuitBandwidth.cost(CoreExampleMod.ID + ":unknown") == 0, "addon cost");
        h.assertTrue(refused(() -> SuitBandwidth.register(unit, SuitBandwidth.MAX_COST + 1)), "a cost over the maximum");
        h.assertTrue(refused(() -> SuitBandwidth.register(ResourceLocation.withDefaultNamespace("bad"), 1)), "a minecraft: unit cost");
        h.succeed();
    }

    /** Living Nano Lining awakens an independent 4 LP nano layer inside a quantum piece without consuming outer quantum slots. */
    @GameTest(template = "empty", batch = "round1101_lining", timeoutTicks = 20)
    public static void livingNanoLiningDualLayer(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        Class<?> modules = Round33GameTests.common("suit.SuitModules");
        ItemStack legs = Round1100GameTests.charged("armor/item_armor_quantum_leggings");
        // Plain quantum leggings reject nano-only Myofiber
        h.assertTrue(!Round1100GameTests.install(legs, "MYOFIBER", 1), "plain quantum leggings accepted nano-only myofiber");
        // Awaken Living Nano Lining (once only)
        h.assertTrue((Boolean) Round33GameTests.call(modules, "installLivingLining", legs), "failed to awaken living nano lining");
        h.assertTrue(!(Boolean) Round33GameTests.call(modules, "installLivingLining", legs), "living nano lining installed twice");
        // Install nano-only modules into internal 4 LP lining (Myofiber 2 LP + Thermoregulator 1 LP = 3/4 LP)
        h.assertTrue(Round1100GameTests.install(legs, "MYOFIBER", 1), "lined quantum leggings refused myofiber");
        h.assertTrue(Round1100GameTests.install(legs, "THERMOREGULATOR", 1), "lined quantum leggings refused the thermoregulator");
        h.assertTrue((Integer) Round33GameTests.call(modules, "liningLatticeUsed", legs) == 3, "unexpected lining LP used");
        h.assertTrue((Integer) Round33GameTests.call(modules, "quantumUnitsUsed", legs) == 0, "nano lining modules consumed outer quantum slots");
        // Both outer quantum slots (2/2) remain completely free for quantum modules!
        h.assertTrue(Round1100GameTests.install(legs, "PHASE_JUMP_DRIVE", 1), "outer quantum slot 1 blocked");
        h.assertTrue(Round1100GameTests.install(legs, "GRID_TELEMETRY", 1), "outer quantum slot 2 blocked");
        h.assertTrue((Integer) Round33GameTests.call(modules, "quantumUnitsUsed", legs) == 2, "unexpected outer quantum slots used");
        p.setItemSlot(EquipmentSlot.LEGS, legs);
        h.assertTrue((Integer) Round33GameTests.call(modules, "livingLiningCount", p) == 1, "living lining count");
        h.assertTrue(Round33GameTests.call(Round33GameTests.common(CORE), "corePiece", p) != null, "quantum core not online for lined piece");
        @SuppressWarnings("unchecked")
        List<?> bursts = (List<?>) Round33GameTests.call(Round33GameTests.common("suit.nano.NanoSuit"), "availableBursts", p);
        h.assertTrue(bursts.stream().anyMatch(u -> String.valueOf(Round33GameTests.call(u, "key")).equals("myofiber")),
            "myofiber burst not available on lined quantum leggings");
        h.succeed();
    }

    private static boolean refused(Runnable r) {
        try {
            r.run();
            return false;
        } catch (IllegalArgumentException e) {
            return true;
        }
    }
}
