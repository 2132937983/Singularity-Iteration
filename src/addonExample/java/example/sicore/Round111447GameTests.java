package example.sicore;

import com.miophas.singularity_iteration.core.api.suit.SuitActionSpec;
import com.miophas.singularity_iteration.core.api.suit.SuitBurstSpec;
import com.miophas.singularity_iteration.core.prefab.item.AbstractElectricArmor;
import com.miophas.singularity_iteration.core.prefab.item.ArmorFeatureState;
import com.miophas.singularity_iteration.core.prefab.item.ArmorFeatures;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTests of 0.1.11.447, the suit units: installing and running are two things, four schemes share one set of units, an
 * action that the suit cannot pay runs on the second press, the eclipse suit goes into its totality, old pieces are carried
 * over once, a low suit saves its energy, the gravity well knows friend from foe, and the profile outlives a relog and a death.
 * The SI common classes are reached by reflection (the addon module may only use the core API). A mock player is not ticked by a
 * connection, so the tests run the suit ticks by hand.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111447GameTests {
    private Round111447GameTests() {}

    private static final Class<?> MODULES = Round33GameTests.common("suit.SuitModules"), SCHEMES = Round33GameTests.common("suit.SuitSchemes"),
        NANO = Round33GameTests.common("suit.nano.NanoSuit"), BURSTS = Round33GameTests.common("suit.nano.NanoBursts"),
        CORE = Round33GameTests.common("suit.quantum.QuantumCore"), ACTIONS = Round33GameTests.common("suit.quantum.QuantumActions"),
        TOTALITY = Round33GameTests.common("suit.rule.Totality");
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    // ------------------------------------------------------------------ helpers

    private static Object call(Object target, String name, Object... args) { return Round33GameTests.call(target, name, args); }

    private static Object scheme(String name) { return Round1102GameTests.constant("suit.rule.Scheme", name); }

    private static Object profile(ServerPlayer p) { return call(Round33GameTests.common("suit.SuitProfile"), "of", p); }

    private static String runningScheme(ServerPlayer p) { return ((Enum<?>) ArmoryServiceGameTests.field(profile(p), "scheme")).name(); }

    private static long now(ServerPlayer p) { return p.level().getGameTime(); }

    /** Ends the pause after a change of the scheme. */
    private static void rested(ServerPlayer p) { ArmoryServiceGameTests.set(profile(p), "readyAt", now(p)); }

    private static boolean select(ServerPlayer p, String scheme, boolean byHand) { return (Boolean) call(SCHEMES, "select", p, scheme(scheme), byHand); }

    /** What the event of a piece that is put on calls. */
    private static void worn(ServerPlayer p) { call(SCHEMES, "worn", p); }

    private static String state(ServerPlayer p, String unit) { return String.valueOf(call(MODULES, "state", p, Round33GameTests.unitType(unit))); }

    private static Set<String> running(ItemStack piece) { return Set.copyOf(Round33GameTests.running(piece)); }

    private static int number(Class<?> type, String constant) { return ((Number) ArmoryServiceGameTests.field(type, constant)).intValue(); }

    private static long energy(ItemStack piece) { return ((AbstractElectricArmor) piece.getItem()).getEnergy(piece); }

    /** A player in survival mode with nothing but what the test gives it. */
    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        p.getInventory().clearContent();
        return p;
    }

    private static ItemStack nano(String piece, String... units) {
        ItemStack stack = Round1100GameTests.charged("armor/item_armor_nano_" + piece);
        for (String u : units) if (!Round1100GameTests.install(stack, u, 1)) throw new AssertionError("install " + u + " on the nano " + piece);
        return stack;
    }

    private static int carried(ServerPlayer p) {
        int count = 0;
        for (ItemStack stack : p.getInventory().items) count += stack.getCount();
        return count;
    }

    private static int carried(ServerPlayer p, String item) {
        int count = 0;
        for (ItemStack stack : p.getInventory().items)
            if (BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().equals(item)) count += stack.getCount();
        return count;
    }

    // ------------------------------------------------------------------ schemes

    /** Through all four schemes and back: the same units in the pieces, never more running than the bay takes, nothing handed out. */
    @GameTest(template = "empty", batch = "round111447_schemes", timeoutTicks = 20)
    public static void schemesOnlyChangeWhatRuns(GameTestHelper h) {
        ServerPlayer p = player(h);
        ItemStack helmet = Round1101GameTests.piece("helmet", "ENTITY_ESP", "BEHAVIOR_PREDICTOR", "HOLOMAP", "SMART_GUIDANCE", "THREAT_SENSOR",
            "GRID_TELEMETRY", "TOXIN_FILTER");
        Round1100GameTests.install(helmet, "SMART_GUIDANCE", 2);
        ItemStack chest = nano("chestplate", "EMP_EMITTER", "OPTICAL_CAMO", "KINETIC_MESH", "THERMOREGULATOR", "TOXIN_FILTER");
        p.setItemSlot(EquipmentSlot.HEAD, helmet);
        p.setItemSlot(EquipmentSlot.CHEST, chest);
        ItemStack[] pieces = {helmet, chest};
        List<List<String>> installed = List.of(List.copyOf(Round33GameTests.installed(helmet)), List.copyOf(Round33GameTests.installed(chest)));
        List<Set<String>> combat = List.of(running(helmet), running(chest));
        long[] energy = {energy(helmet), energy(chest)};
        for (String name : new String[]{"MOBILITY", "WORKS", "STEALTH", "COMBAT"}) {
            rested(p);
            h.assertTrue(select(p, name, true) && runningScheme(p).equals(name), name + " was refused");
            for (int i = 0; i < pieces.length; i++) {
                ItemStack piece = pieces[i];
                h.assertTrue(Round33GameTests.installed(piece).equals(installed.get(i)), name + " changed the units: " + Round33GameTests.installed(piece));
                h.assertTrue(energy(piece) == energy[i], name + " took energy");
                Set<String> on = running(piece);
                h.assertTrue(on.equals(call(SCHEMES, "plan", piece, scheme(name))), name + " runs " + on);
                for (String id : installed.get(i)) h.assertTrue(ArmorFeatures.isEnabled(piece, "fcs_" + id) == on.contains(id), name + ": the switch of " + id + " says something else");
            }
            h.assertTrue((int) call(MODULES, "quantumUnitsUsed", helmet) <= Round1100GameTests.capacity(helmet)
                && running(helmet).size() <= Round1100GameTests.capacity(helmet), name + ": the helmet runs " + running(helmet));
            h.assertTrue((int) call(MODULES, "latticeUsed", chest) <= (int) call(MODULES, "latticeCapacity", chest), name + ": the chestplate runs " + running(chest));
            if (name.equals("WORKS")) h.assertTrue(running(helmet).contains("grid_telemetry") && !running(helmet).contains("smart_guidance"),
                "at work the helmet runs " + running(helmet));
        }
        h.assertTrue(running(helmet).equals(combat.get(0)) && running(chest).equals(combat.get(1)), "back in combat: " + running(helmet) + " " + running(chest));
        h.assertTrue((int) call(MODULES, "tier", helmet, "smart_guidance") == 2, "the Mk.II was lost");
        h.assertTrue(carried(p) == 0, "a change of the scheme handed out items");
        Round33GameTests.remove(p);
        h.succeed();
    }

    /** What the wearer stowed or started by hand is still so when the scheme comes back; a start by hand makes room. */
    @GameTest(template = "empty", batch = "round111447_schemes", timeoutTicks = 20)
    public static void aSchemeKeepsTheChoiceOfTheWearer(GameTestHelper h) {
        ServerPlayer p = player(h);
        ItemStack helmet = Round1101GameTests.piece("helmet", "ENTITY_ESP", "BEHAVIOR_PREDICTOR", "SMART_GUIDANCE", "THREAT_SENSOR", "GRID_TELEMETRY");
        p.setItemSlot(EquipmentSlot.HEAD, helmet);
        int room = Round1100GameTests.capacity(helmet);
        h.assertTrue(running(helmet).size() == room && !running(helmet).contains("grid_telemetry"), "at the start " + running(helmet));
        // a switch from outside cannot start one more
        ArmorFeatures.setEnabled(helmet, "fcs_grid_telemetry", true);
        h.assertTrue(running(helmet).size() == room && !ArmorFeatures.isEnabled(helmet, "fcs_grid_telemetry"), "a full bay let a switch on: " + running(helmet));
        call(SCHEMES, "unit", p, EquipmentSlot.HEAD, "entity_esp", false);
        Set<String> own = running(helmet);
        h.assertTrue(own.size() == room - 1 && !own.contains("entity_esp"), "not stowed: " + own);
        rested(p);
        h.assertTrue(select(p, "WORKS", true) && !running(helmet).equals(own), "at work " + running(helmet));
        rested(p);
        h.assertTrue(select(p, "COMBAT", true) && running(helmet).equals(own), "the choice was lost: " + running(helmet) + ", was " + own);
        h.assertTrue((Boolean) call(SCHEMES, "custom", helmet, scheme("COMBAT")), "the scheme does not read as changed by hand");
        // the free place, then a full bay: the least wanted unit makes room
        call(SCHEMES, "unit", p, EquipmentSlot.HEAD, "grid_telemetry", true);
        h.assertTrue(running(helmet).size() == room && running(helmet).contains("grid_telemetry"), "no start on a free place: " + running(helmet));
        call(SCHEMES, "unit", p, EquipmentSlot.HEAD, "entity_esp", true);
        h.assertTrue(running(helmet).size() == room && running(helmet).contains("entity_esp") && !running(helmet).contains("grid_telemetry"),
            "no room was made: " + running(helmet));
        h.assertTrue(state(p, "entity_esp").equals("DEPLOYING"), "a unit started by hand works at once: " + state(p, "entity_esp"));
        Round33GameTests.remove(p);
        h.succeed();
    }

    /** After a change the scheme and the focus wait; the units of the new scheme unfold first. */
    @GameTest(template = "empty", batch = "round111447_pause", timeoutTicks = 140)
    public static void theSchemeWaitsBeforeItChangesAgain(GameTestHelper h) {
        ServerPlayer p = player(h);
        ItemStack helmet = Round1101GameTests.piece("helmet", "ENTITY_ESP", "BEHAVIOR_PREDICTOR", "SMART_GUIDANCE", "THREAT_SENSOR", "GRID_TELEMETRY");
        p.setItemSlot(EquipmentSlot.HEAD, helmet);
        int gap = number(SCHEMES, "SWITCH_GAP"), unfold = number(SCHEMES, "DEPLOY_QUANTUM");
        h.assertTrue(select(p, "MOBILITY", true), "the first change was refused");
        Set<String> on = running(helmet);
        h.assertTrue(!select(p, "WORKS", true) && !select(p, "WORKS", false), "a second change at once went through");
        Object before = call(profile(p), "focus", scheme("MOBILITY"));
        call(SCHEMES, "focus", p, scheme("MOBILITY"), "veil", false);
        h.assertTrue(call(profile(p), "focus", scheme("MOBILITY")) == before, "the focus changed in the pause");
        h.assertTrue(runningScheme(p).equals("MOBILITY") && running(helmet).equals(on), "a refused change changed something: " + running(helmet));
        h.runAfterDelay(gap - 5, () -> h.assertTrue(!select(p, "WORKS", true), "the pause is shorter than " + gap + " ticks"));
        h.runAfterDelay(gap + 1, () -> {
            h.assertTrue(select(p, "WORKS", true) && runningScheme(p).equals("WORKS"), "still refused after the pause");
            h.assertTrue(running(helmet).contains("grid_telemetry") && state(p, "grid_telemetry").equals("DEPLOYING")
                && !Round33GameTests.active(p, "grid_telemetry"), "the new unit does not unfold: " + state(p, "grid_telemetry"));
        });
        h.runAfterDelay(gap + 1 + unfold + 1, () -> {
            h.assertTrue(Round33GameTests.active(p, "grid_telemetry"), "the new unit never works: " + state(p, "grid_telemetry"));
            Round33GameTests.remove(p);
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ overdraft

    private static void burst(ServerPlayer p) { call(BURSTS, "request", p, 0, "", false, 0F, 0F); }

    /** A nano wearer with the EMP on the first key and half the room that it needs. */
    private static ServerPlayer hotWearer(GameTestHelper h) {
        ServerPlayer p = player(h);
        p.setItemSlot(EquipmentSlot.CHEST, nano("chestplate", "EMP_EMITTER"));
        call(NANO, "assign", p, 0, "emp_emitter");
        Round186GameTests.set(call(NANO, "state", p), "heat", (float) call(NANO, "heatCap", p) - empSpec().heat() / 2F);
        return p;
    }

    private static SuitBurstSpec empSpec() {
        return (SuitBurstSpec) call(Round33GameTests.common("suit.nano.NanoConfig"), "burst", Round33GameTests.unitType("emp_emitter"));
    }

    /** A burst without room for its heat: the first press only warns, the second one fires and overheats the suit. */
    @GameTest(template = "empty", batch = "round111447_overheat", timeoutTicks = 20)
    public static void theSecondPressOverheats(GameTestHelper h) {
        ServerPlayer p = hotWearer(h);
        ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
        Object s = call(NANO, "state", p);
        float heat = (float) ArmoryServiceGameTests.field(s, "heat"), cap = (float) call(NANO, "heatCap", p);
        long before = energy(chest), price = (long) call(Round33GameTests.common("suit.nano.NanoConfig"), "burstEu", empSpec());
        burst(p);
        h.assertTrue(energy(chest) == before && (int) call(s, "cooldown", "emp_emitter") == 0 && (float) ArmoryServiceGameTests.field(s, "heat") == heat
            && !(boolean) ArmoryServiceGameTests.field(s, "overheated"), "the first press did more than warn");
        burst(p);
        h.assertTrue(before - energy(chest) == price && (int) call(s, "cooldown", "emp_emitter") > 0, "the second press did not fire: " + (before - energy(chest)) + " EU");
        h.assertTrue((boolean) ArmoryServiceGameTests.field(s, "overheated") && (float) ArmoryServiceGameTests.field(s, "heat") == cap,
            "no overheat after the overdraft: " + ArmoryServiceGameTests.field(s, "heat") + " of " + cap);
        // overheated: no burst and no credit, however often the key is pressed
        ((Map<?, ?>) ArmoryServiceGameTests.field(s, "cooldown")).clear();
        long left = energy(chest);
        burst(p);
        burst(p);
        h.assertTrue(energy(chest) == left && (int) call(s, "cooldown", "emp_emitter") == 0, "an overheated suit fired");
        Round33GameTests.remove(p);
        h.succeed();
    }

    /** The warning holds for a second: a press after that warns again. A press that says "force" needs no second one. */
    @GameTest(template = "empty", batch = "round111447_window", timeoutTicks = 60)
    public static void aLateSecondPressWarnsAgain(GameTestHelper h) {
        ServerPlayer p = hotWearer(h), forced = hotWearer(h);
        Object s = call(NANO, "state", p);
        call(BURSTS, "request", forced, 2, "emp_emitter", true, 0F, 0F);
        h.assertTrue((boolean) ArmoryServiceGameTests.field(call(NANO, "state", forced), "overheated"), "a forced press did not fire");
        Round33GameTests.remove(forced);
        burst(p);
        h.runAfterDelay(number(Round33GameTests.common("suit.rule.Overdraft"), "WINDOW") + 5, () -> {
            burst(p);
            h.assertTrue(!(boolean) ArmoryServiceGameTests.field(s, "overheated"), "a late second press fired without a new warning");
            burst(p);
            h.assertTrue((boolean) ArmoryServiceGameTests.field(s, "overheated"), "the press after the new warning did not fire");
            Round33GameTests.remove(p);
            h.succeed();
        });
    }

    private static final float MISSING = 15;

    private static Object phaseUnit() { return Round1100GameTests.unitRef("PHASE_MODULATOR"); }

    private static SuitActionSpec phaseSpec() { return (SuitActionSpec) call(ACTIONS, "spec", phaseUnit()); }

    private static void phase(ServerPlayer p) { call(ACTIONS, "request", p, call(NANO, "state", p), phaseUnit(), Vec3.ZERO); }

    private static int phaseTicks(ServerPlayer p) { return Round1100GameTests.intField(call(CORE, "state", p), "phaseTicks"); }

    private static int dark(ServerPlayer p) { return Round1100GameTests.intField(call(CORE, "state", p), "decoherentTicks"); }

    private static boolean totality(ServerPlayer p) { return (boolean) ArmoryServiceGameTests.field(call(CORE, "state", p), "totality"); }

    /** A core that is ready but {@link #MISSING} points short of a phase shift. */
    private static void shortOfAPhaseShift(ServerPlayer p) {
        Object s = call(CORE, "state", p);
        Round1100GameTests.setInt(s, "decoherentTicks", 0);
        Round1100GameTests.setInt(s, "phaseTicks", 0);
        Round186GameTests.set(s, "coherence", phaseSpec().coherenceCost() - MISSING);
        ((Map<?, ?>) ArmoryServiceGameTests.field(call(NANO, "state", p), "cooldown")).clear();
    }

    private static int lock() {
        return (int) call(Round33GameTests.common("suit.rule.Overdraft"), "lock", call(Round33GameTests.common("suit.quantum.QuantumConfig"), "decoherenceTicks"), MISSING);
    }

    /** An action short of coherence: the first press only warns, the second one fires and the core decoheres, longer by what was missing. */
    @GameTest(template = "empty", batch = "round111447_decohere", timeoutTicks = 20)
    public static void theSecondPressDecoheres(GameTestHelper h) {
        ServerPlayer p = player(h);
        p.setItemSlot(EquipmentSlot.CHEST, Round1101GameTests.piece("chestplate", "PHASE_MODULATOR"));
        shortOfAPhaseShift(p);
        Object s = call(CORE, "state", p);
        float before = Round1101GameTests.floatField(s, "coherence");
        phase(p);
        h.assertTrue(phaseTicks(p) == 0 && dark(p) == 0 && Round1101GameTests.floatField(s, "coherence") == before
            && (int) call(call(NANO, "state", p), "cooldown", "phase_modulator") == 0, "the first press did more than warn");
        phase(p);
        h.assertTrue(phaseTicks(p) > 0, "the second press did not fire");
        h.assertTrue(Round1101GameTests.floatField(s, "coherence") == 0F && dark(p) == lock(), "decoherent for " + dark(p) + " ticks, expected " + lock());
        h.assertTrue(lock() > (int) call(Round33GameTests.common("suit.quantum.QuantumConfig"), "decoherenceTicks"), "what was missing costs nothing");
        // decoherent: no action and no credit
        Round1100GameTests.setInt(s, "phaseTicks", 0);
        ((Map<?, ?>) ArmoryServiceGameTests.field(call(NANO, "state", p), "cooldown")).clear();
        phase(p);
        phase(p);
        h.assertTrue(phaseTicks(p) == 0, "a decoherent core fired");
        Round33GameTests.remove(p);
        h.succeed();
    }

    /** A nano burst in a lined quantum piece is paid in coherence and overdraws like a quantum action; in the totality it is free. */
    @GameTest(template = "empty", batch = "round111447_lined", timeoutTicks = 20)
    public static void aLinedBurstFollowsTheCoherence(GameTestHelper h) {
        ServerPlayer p = player(h);
        ItemStack chest = Round1101GameTests.piece("chestplate");
        h.assertTrue((Boolean) call(MODULES, "installLivingLining", chest) && Round1100GameTests.install(chest, "EMP_EMITTER", 1), "no EMP in the lining");
        p.setItemSlot(EquipmentSlot.CHEST, chest);
        call(NANO, "assign", p, 0, "emp_emitter");
        Object core = call(CORE, "state", p), nano = call(NANO, "state", p);
        float price = (float) call(BURSTS, "linedCost", empSpec());
        Round1100GameTests.setInt(core, "decoherentTicks", 0);
        Round186GameTests.set(core, "coherence", price - 5);
        burst(p);
        h.assertTrue((int) call(nano, "cooldown", "emp_emitter") == 0 && dark(p) == 0, "the first press did more than warn");
        burst(p);
        h.assertTrue((int) call(nano, "cooldown", "emp_emitter") > 0 && dark(p) > 0, "the second press did not fire and decohere");
        h.assertTrue((float) ArmoryServiceGameTests.field(nano, "heat") == 0F, "a lined burst heated the suit");
        // in the totality nothing is taken, however little there is
        Round1100GameTests.setInt(core, "decoherentTicks", 0);
        Round186GameTests.set(core, "coherence", 1F);
        ArmoryServiceGameTests.set(core, "totality", true);
        ((Map<?, ?>) ArmoryServiceGameTests.field(nano, "cooldown")).clear();
        burst(p);
        h.assertTrue((int) call(nano, "cooldown", "emp_emitter") > 0 && dark(p) == 0 && Round1101GameTests.floatField(core, "coherence") == 1F, "the totality did not carry the burst");
        h.assertTrue((boolean) call(CORE, "trySpend", p, 50F) && Round1101GameTests.floatField(core, "coherence") == 1F, "the totality did not carry a payment");
        Round33GameTests.remove(p);
        h.succeed();
    }

    /** The lattice drives a charged electric tool above its rating; an empty one, a tool without energy and bare hands get nothing. */
    @GameTest(template = "empty", batch = "round111447_tool", timeoutTicks = 20)
    public static void theLatticeDrivesTheTool(GameTestHelper h) {
        ServerPlayer p = player(h);
        p.setItemSlot(EquipmentSlot.CHEST, Round1101GameTests.piece("chestplate", "MICRO_CAPACITOR"));
        net.minecraft.world.entity.ai.attributes.AttributeInstance speed = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.BLOCK_BREAK_SPEED);
        double plain = speed.getValue();
        ItemStack drill = Round33GameTests.item("item_tool_iron_driller"), empty = drill.copy();
        call(Round33GameTests.common("armory.ArmoryItemEnergy"), "charge", drill, 10_000L, false);
        double[] seen = new double[4];
        ItemStack[] hands = {drill, empty, new ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE), ItemStack.EMPTY};
        for (int i = 0; i < hands.length; i++) {
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, hands[i]);
            p.tickCount = 5;
            call(NANO, "tick", p);
            seen[i] = speed.getValue();
        }
        h.assertTrue(seen[0] > plain && seen[1] == plain && seen[2] == plain && seen[3] == plain, "mining speed " + plain + " -> " + java.util.Arrays.toString(seen));
        Round33GameTests.remove(p);
        h.succeed();
    }

    // ------------------------------------------------------------------ the totality of the eclipse suit

    /** Four quantum pieces with a propulsion core and a phase modulator. */
    private static ServerPlayer eclipseWearer(GameTestHelper h) {
        ServerPlayer p = player(h);
        ItemStack chest = Round190GameTests.withCore("armor/item_armor_quantum_chestplate", "propulsion");
        Round1100GameTests.install(chest, "PHASE_MODULATOR", 1);
        ItemStack[] suit = {Round1101GameTests.piece("helmet"), chest, Round1101GameTests.piece("leggings"), Round1101GameTests.piece("boots")};
        for (int i = 0; i < 4; i++) p.setItemSlot(ARMOR[i], suit[i]);
        h.assertTrue((Boolean) call(Round33GameTests.common("suit.core.FrameCores"), "eclipse", p), "not an eclipse suit");
        return p;
    }

    /** The overdraft of an eclipse suit starts the totality: free actions, half the cooldown, all disciplines; then it is dark, and it has to wait. */
    @GameTest(template = "empty", batch = "round111447_totality", timeoutTicks = 20)
    public static void theEclipseSuitGoesIntoTotality(GameTestHelper h) {
        ServerPlayer p = eclipseWearer(h);
        int length = number(TOTALITY, "LENGTH"), dark = number(TOTALITY, "DARK"), recharge = number(TOTALITY, "RECHARGE");
        Object keys = call(NANO, "state", p), s = call(CORE, "state", p), time = ArmoryServiceGameTests.field(profile(p), "totality");
        shortOfAPhaseShift(p);
        float held = Round1101GameTests.floatField(s, "coherence");
        phase(p);
        h.assertTrue(!totality(p) && phaseTicks(p) == 0, "the first press did more than warn");
        phase(p);
        h.assertTrue(totality(p) && phaseTicks(p) > 0 && dark(p) == 0, "no totality: decoherent " + dark(p));
        h.assertTrue((int) call(time, "left", now(p)) == length, "it lasts " + call(time, "left", now(p)));
        h.assertTrue((int) call(keys, "cooldown", "phase_modulator") == phaseSpec().cooldownTicks() / 2, "cooldown " + call(keys, "cooldown", "phase_modulator"));
        call(profile(p), "changed");
        for (Object d : Round33GameTests.common("suit.rule.Discipline").getEnumConstants())
            h.assertTrue((Boolean) call(profile(p), "resonates", p, d), d + " does not resonate in the totality");
        // one press is enough now, and it is free
        Round1100GameTests.setInt(s, "phaseTicks", 0);
        ((Map<?, ?>) ArmoryServiceGameTests.field(keys, "cooldown")).clear();
        phase(p);
        h.assertTrue(phaseTicks(p) > 0 && Round1101GameTests.floatField(s, "coherence") == held, "an action in the totality cost " + (held - Round1101GameTests.floatField(s, "coherence")));
        // its time is over: dark
        call(time, "restore", now(p) - length, now(p));
        call(CORE, "tick", p);
        h.assertTrue(!totality(p) && dark(p) <= dark && dark(p) >= dark - 1, "after the totality: " + totality(p) + ", dark " + dark(p) + " of " + dark);
        // not again before the wait is over: an overdraft decoheres as in any suit
        h.assertTrue((int) call(time, "untilReady", now(p)) == recharge - length, "ready again in " + call(time, "untilReady", now(p)));
        shortOfAPhaseShift(p);
        phase(p);
        phase(p);
        h.assertTrue(!totality(p) && dark(p) == lock(), "a second totality without a wait: dark " + dark(p) + ", expected " + lock());
        call(time, "restore", now(p) - recharge, now(p));
        shortOfAPhaseShift(p);
        phase(p);
        phase(p);
        h.assertTrue(totality(p) && dark(p) == 0, "no totality after the wait");
        Round33GameTests.remove(p);
        h.succeed();
    }

    /** A piece comes off: the totality is over at once, the core goes dark and the wait goes on. */
    @GameTest(template = "empty", batch = "round111447_totality", timeoutTicks = 20)
    public static void theTotalityEndsWithTheSuit(GameTestHelper h) {
        ServerPlayer p = eclipseWearer(h);
        shortOfAPhaseShift(p);
        phase(p);
        phase(p);
        h.assertTrue(totality(p), "no totality");
        call(CORE, "tick", p);
        h.assertTrue(totality(p) && dark(p) == 0, "it ended with the whole suit on");
        p.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
        call(profile(p), "changed");
        call(CORE, "tick", p);
        int dark = number(TOTALITY, "DARK");
        h.assertTrue(!totality(p) && dark(p) <= dark && dark(p) >= dark - 1, "without the boots: " + totality(p) + ", dark " + dark(p));
        h.assertTrue(!(Boolean) call(ArmoryServiceGameTests.field(profile(p), "totality"), "ready", now(p)), "taking the suit apart skipped the wait");
        Round33GameTests.remove(p);
        h.succeed();
    }

    // ------------------------------------------------------------------ pieces from before

    /** Writes a list of unit ids into a piece as 0.1.11.446 stored it. */
    @SuppressWarnings("unchecked")
    private static void store(ItemStack piece, String component, String... ids) {
        try {
            Object type = ((Supplier<?>) Round33GameTests.common("registry.mio_icif_data_components").getField(component).get(null)).get();
            piece.set((DataComponentType<Object>) type, Round33GameTests.common("suit.InstalledModules").getConstructor(List.class).newInstance(List.of(ids)));
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(component, e);
        }
    }

    /**
     * Old pieces are carried over once, when they are put on: units that went into others take the new id and keep their tier, a
     * unit whose place is taken comes back as the item it was, what was switched off stays off, and nothing else changes.
     */
    @GameTest(template = "empty", batch = "round111447_migrate", timeoutTicks = 20)
    public static void oldPiecesAreCarriedOverOnce(GameTestHelper h) {
        ServerPlayer p = player(h);
        ItemStack helmet = Round33GameTests.item("armor/item_armor_quantum_helmet"), chest = Round33GameTests.item("armor/item_armor_nano_chestplate");
        helmet.enchant(h.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.PROTECTION), 3);
        helmet.set(DataComponents.CUSTOM_NAME, Component.literal("Old Faithful"));
        call(MODULES, "expand", helmet);
        call(MODULES, "densify", chest);
        ((AbstractElectricArmor) helmet.getItem()).setEnergy(helmet, 765_432L);
        ((AbstractElectricArmor) chest.getItem()).setEnergy(chest, 123_456L);
        store(helmet, "SUIT_MODULES", "ballistic", "entity_esp", "blast_warning", "threat_sensor");
        store(helmet, "SUIT_MK2", "ballistic");
        ArmorFeatureState.setEnabled(helmet, "fcs_entity_esp", false);
        store(chest, "SUIT_MODULES", "thermal_camo", "optical_camo", "jammer", "heat_sink_fins");
        store(chest, "SUIT_MK2", "thermal_camo");
        ArmorFeatureState.setEnabled(chest, "fcs_jammer", false);
        ItemEnchantments enchantments = helmet.getEnchantments();
        p.setItemSlot(EquipmentSlot.HEAD, helmet);
        p.setItemSlot(EquipmentSlot.CHEST, chest);
        worn(p);
        List<String> head = Round33GameTests.installed(helmet), body = Round33GameTests.installed(chest);
        h.assertTrue(head.size() == 3 && Set.copyOf(head).equals(Set.of("smart_guidance", "entity_esp", "threat_sensor")), "the helmet holds " + head);
        h.assertTrue(body.size() == 3 && Set.copyOf(body).equals(Set.of("optical_camo", "emp_emitter", "thermoregulator")), "the chestplate holds " + body);
        h.assertTrue((int) call(MODULES, "tier", helmet, "smart_guidance") == 2 && (int) call(MODULES, "tier", helmet, "threat_sensor") == 1
            && (int) call(MODULES, "tier", chest, "optical_camo") == 2 && (int) call(MODULES, "tier", chest, "emp_emitter") == 1, "a tier changed");
        h.assertTrue(running(helmet).equals(Set.of("smart_guidance", "threat_sensor")), "the helmet runs " + running(helmet));
        h.assertTrue(running(chest).equals(Set.of("optical_camo", "thermoregulator")), "the chestplate runs " + running(chest));
        // eight units before: six in the pieces, two back
        h.assertTrue(carried(p, "module/item_module_blast_warning") == 1 && carried(p, "module/item_module_optical_camo") == 1 && carried(p) == 2,
            "came back: " + p.getInventory().items.stream().filter(i -> !i.isEmpty()).toList());
        h.assertTrue(helmet.getEnchantments().equals(enchantments) && "Old Faithful".equals(helmet.getHoverName().getString()), "the name or an enchantment was lost");
        h.assertTrue(energy(helmet) == 765_432L && energy(chest) == 123_456L, "energy " + energy(helmet) + " / " + energy(chest));
        h.assertTrue(Round1100GameTests.capacity(helmet) == 5 && (int) call(MODULES, "latticeCapacity", chest) == 8, "a bay or a densifier was lost");
        // off and on again, and the check of every second: nothing more
        ItemStack once = helmet.copy();
        p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        p.setItemSlot(EquipmentSlot.HEAD, helmet);
        worn(p);
        p.tickCount = 20;
        call(SCHEMES, "tick", p);
        h.assertTrue(carried(p) == 2 && ((List<?>) call(MODULES, "migrate", helmet)).isEmpty(), "units came back twice: " + carried(p));
        h.assertTrue(ItemStack.matches(once, helmet), "the second time changed the helmet");
        Round33GameTests.remove(p);
        h.succeed();
    }

    /** An old unit item crafts one for one into the unit that took it over, at the same tier; nothing makes an old one any more. */
    @GameTest(template = "empty", batch = "round111447_migrate", timeoutTicks = 20)
    public static void oldUnitItemsCraftIntoTheNewOnes(GameTestHelper h) {
        var recipes = h.getLevel().getRecipeManager();
        var access = h.getLevel().registryAccess();
        Map<?, ?> table = (Map<?, ?>) call(Round33GameTests.common("suit.rule.UnitLineage"), "table");
        Set<String> old = new HashSet<>();
        for (Map.Entry<?, ?> e : table.entrySet()) for (String tier : new String[]{"", "_mk2"}) {
            ResourceLocation item = module(e.getKey() + tier);
            if (!BuiltInRegistries.ITEM.containsKey(item)) continue;
            old.add(item.getPath());
            var holder = recipes.byKey(ResourceLocation.fromNamespaceAndPath("mio_icif", "suit/from_" + e.getKey() + tier)).orElse(null);
            h.assertTrue(holder != null, "no way to turn " + item + " into " + e.getValue());
            ItemStack out = holder.value().getResultItem(access);
            h.assertTrue(BuiltInRegistries.ITEM.getKey(out.getItem()).equals(module(e.getValue() + tier)) && out.getCount() == 1, item + " crafts into " + out);
            h.assertTrue(holder.value().getIngredients().size() == 1
                && holder.value().getIngredients().get(0).test(new ItemStack(BuiltInRegistries.ITEM.get(item))), item + " alone is not enough");
        }
        h.assertTrue(old.size() >= table.size(), "old unit items are gone: " + old);
        for (var holder : recipes.getAllRecipesFor(RecipeType.CRAFTING)) {
            ItemStack out = holder.value().getResultItem(access);
            h.assertTrue(out.isEmpty() || !old.contains(BuiltInRegistries.ITEM.getKey(out.getItem()).getPath()), holder.id() + " still makes " + out);
        }
        h.succeed();
    }

    /** A nano piece rebuilt in a crafter: the units that go along are in the result, all others come out of the grid, each once. */
    @GameTest(template = "empty", batch = "round111447_crafter", timeoutTicks = 20)
    public static void aCrafterGivesBackWhatHasNoPlace(GameTestHelper h) {
        ItemStack nanoChest = nano("chestplate", "THREAT_SENSOR", "EMP_EMITTER", "KINETIC_MESH");
        var recipe = (net.minecraft.world.item.crafting.CraftingRecipe) h.getLevel().getRecipeManager()
            .byKey(ResourceLocation.fromNamespaceAndPath("mio_icif", "shaped_102_quantum_chestplate")).orElseThrow().value();
        List<ItemStack> grid = new ArrayList<>();
        for (var ingredient : recipe.getIngredients()) grid.add(ingredient.test(nanoChest) ? nanoChest : ingredient.getItems()[0].copyWithCount(1));
        var input = net.minecraft.world.item.crafting.CraftingInput.of(3, 3, grid);
        h.assertTrue(recipe.matches(input, h.getLevel()), "the recipe does not take the piece");
        ItemStack result = recipe.assemble(input, h.getLevel().registryAccess());
        h.assertTrue((int) call(MODULES, "tier", result, "threat_sensor") == 1, "the shared unit did not go along");
        List<String> back = recipe.getRemainingItems(input).stream().filter(st -> !st.isEmpty()).map(st -> st.getItem().toString()).sorted().toList();
        h.assertTrue(back.equals(List.of(module("emp_emitter").toString(), module("kinetic_mesh").toString())), "the crafter gave back " + back);
        h.succeed();
    }

    /** Stowing a broken shield and starting it again in the fight does not fill it up. */
    @GameTest(template = "empty", batch = "round111447_shield", timeoutTicks = 20)
    public static void aStowedShieldIsNoRefill(GameTestHelper h) {
        ServerPlayer p = player(h);
        ItemStack chest = Round1101GameTests.piece("chestplate", "DEFLECTOR");
        p.setItemSlot(EquipmentSlot.CHEST, chest);
        worn(p);
        Class<?> shield = Round33GameTests.common("suit.SuitShield");
        for (int i = 0; i < 16; i++) call(shield, "tick", p);
        float full = (float) call(shield, "points", p);
        h.assertTrue(full >= 20, "the shield did not charge: " + full);
        call(shield, "absorb", p, full);
        p.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        call(profile(p), "changed");
        call(shield, "tick", p);
        h.assertTrue((float) call(shield, "absorb", p, 5F) == 0F && (int) call(shield, "max", p) == 0, "a stowed shield still takes a hit");
        p.setItemSlot(EquipmentSlot.CHEST, chest);
        call(profile(p), "changed");
        for (int i = 0; i < 16; i++) call(shield, "tick", p);
        h.assertTrue((float) call(shield, "points", p) < 1, "the restart filled the shield: " + call(shield, "points", p));
        Round33GameTests.remove(p);
        h.succeed();
    }

    /** A phase shift ends with its unit, like the field and the camouflage. */
    @GameTest(template = "empty", batch = "round111447_phase_ends", timeoutTicks = 20)
    public static void aPhaseShiftEndsWithItsUnit(GameTestHelper h) {
        ServerPlayer p = player(h);
        p.setItemSlot(EquipmentSlot.CHEST, Round1101GameTests.piece("chestplate", "PHASE_MODULATOR"));
        worn(p);
        call(CORE, "tick", p);
        phase(p);
        h.assertTrue(phaseTicks(p) > 5, "no phase shift: " + phaseTicks(p));
        p.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        call(profile(p), "changed");
        call(CORE, "tick", p);
        h.assertTrue(phaseTicks(p) == 0, "the shift goes on without its unit: " + phaseTicks(p));
        Round33GameTests.remove(p);
        h.succeed();
    }

    private static ResourceLocation module(String unit) { return ResourceLocation.fromNamespaceAndPath("mio_icif", "module/item_module_" + unit); }

    // ------------------------------------------------------------------ low energy

    private static void charge(ServerPlayer p, double share) {
        for (EquipmentSlot slot : ARMOR) {
            ItemStack piece = p.getItemBySlot(slot);
            if (piece.getItem() instanceof AbstractElectricArmor armor) armor.setEnergy(piece, Math.round(armor.getMaxEnergy(piece) * share));
        }
    }

    /** The look around that the suit takes once a second. */
    private static boolean savesAt(ServerPlayer p, double share) {
        charge(p, share);
        p.tickCount = 40;
        call(SCHEMES, "tick", p);
        return (boolean) ArmoryServiceGameTests.field(profile(p), "shed");
    }

    /** Under a tenth of its energy the suit stops what informs and what works; what moves and protects goes on, and it does not flicker. */
    @GameTest(template = "empty", batch = "round111447_power", timeoutTicks = 20)
    public static void aLowSuitKeepsWhatMovesAndProtects(GameTestHelper h) {
        ServerPlayer p = player(h);
        ItemStack legs = Round1101GameTests.piece("leggings", "PHASE_JUMP_DRIVE", "GRID_TELEMETRY");
        call(MODULES, "installLivingLining", legs);
        h.assertTrue(Round1100GameTests.install(legs, "MYOFIBER", 1), "no myofiber in the lining");
        ItemStack[] suit = {Round1101GameTests.piece("helmet", "ENTITY_ESP", "BEHAVIOR_PREDICTOR"), Round1101GameTests.piece("chestplate", "DEFLECTOR"), legs,
            Round1101GameTests.piece("boots")};
        for (int i = 0; i < 4; i++) p.setItemSlot(ARMOR[i], suit[i]);
        ArmorFeatures.setEnabled(suit[1], "special_maneuver", true);
        String[] stops = {"entity_esp", "behavior_predictor", "grid_telemetry"}, stays = {"phase_jump_drive", "myofiber", "deflector"};
        h.assertTrue(!savesAt(p, 0.5), "a half full suit saves energy");
        for (String u : stops) h.assertTrue(Round33GameTests.active(p, u), u + " does not work at 50 %: " + state(p, u));
        Set<String> head = running(suit[0]);
        h.assertTrue(savesAt(p, 0.08), "no saving at 8 %");
        for (String u : stops) h.assertTrue(state(p, u).equals("SHED") && !Round33GameTests.active(p, u), u + " at 8 %: " + state(p, u));
        for (String u : stays) h.assertTrue(Round33GameTests.active(p, u), u + " stopped at 8 %: " + state(p, u));
        h.assertTrue((Boolean) call(Round33GameTests.common("suit.ManeuverMode"), "canUse", p), "the suit does not fly at 8 %");
        h.assertTrue(running(suit[0]).equals(head), "saving energy moved a switch: " + running(suit[0]));
        long before = 0, after = 0;
        for (ItemStack piece : suit) before += energy(piece);
        call(MODULES, "drain", p);
        for (ItemStack piece : suit) after += energy(piece);
        h.assertTrue(before - after <= (long) call(MODULES, "drainPerSecond", Round33GameTests.unitType("myofiber"), 1), "stopped units took energy: " + (before - after) + " EU");
        h.assertTrue(savesAt(p, 0.12), "it stops saving right above the limit");
        h.assertTrue(!savesAt(p, 0.2) && Round33GameTests.active(p, "entity_esp"), "the sensors do not come back at 20 %: " + state(p, "entity_esp"));
        // the wearer can switch the reflex off
        call(SCHEMES, "reflex", p, Round1102GameTests.constant("suit.rule.Reflex", "POWER"), false);
        h.assertTrue(!savesAt(p, 0.08) && Round33GameTests.active(p, "entity_esp"), "it saves although the reflex is off: " + state(p, "entity_esp"));
        Round33GameTests.remove(p);
        h.succeed();
    }

    // ------------------------------------------------------------------ the gravity well

    /**
     * The core action of the graviton core draws a hostile creature and an item, and a player who is no ally (with PvP); not the
     * wearer, a team mate, the wearer's own wolf (even one that turned on its owner), its Wingman or a cow.
     */
    @GameTest(template = "empty", batch = "round111447_well", timeoutTicks = 100)
    public static void theGravityWellLeavesItsOwnSideAlone(GameTestHelper h) {
        ServerPlayer p = player(h), mate = player(h), stranger = player(h);
        p.setItemSlot(EquipmentSlot.CHEST, Round190GameTests.withCore("armor/item_armor_quantum_chestplate", "graviton"));
        p.setYRot(0F);                                       // facing +z, at a block 4 blocks ahead
        p.setYHeadRot(0F);
        p.setXRot(0F);
        BlockPos wall = new BlockPos(1, 3, 6);
        h.setBlock(wall, Blocks.STONE);
        mate.moveTo(h.absoluteVec(new Vec3(4.5, 2, 6.5)));
        stranger.moveTo(h.absoluteVec(new Vec3(-0.5, 2, 3.5)));
        var board = h.getLevel().getScoreboard();
        var team = board.addPlayerTeam("si_well_" + p.getId());
        board.addPlayerToTeam(p.getScoreboardName(), team);
        board.addPlayerToTeam(mate.getScoreboardName(), team);
        Zombie zombie = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(4.5, 2, 4.5));
        Entity cow = h.spawnWithNoFreeWill(EntityType.COW, new Vec3(3.5, 2, 7.5));
        Wolf wolf = h.spawnWithNoFreeWill(EntityType.WOLF, new Vec3(-1.5, 2, 4.5));
        wolf.setOwnerUUID(p.getUUID());
        wolf.setTarget(p);
        Entity wingman = Round1102GameTests.wingman(h, p, new Vec3(-1.5, 2.5, 6.5));
        Vec3 at = h.absoluteVec(new Vec3(3.5, 2.5, 2.5));
        ItemEntity item = new ItemEntity(h.getLevel(), at.x, at.y, at.z, new ItemStack(Items.IRON_INGOT), 0, 0, 0);
        h.getLevel().addFreshEntity(item);
        Entity[] own = {p, mate, wolf, wingman, cow}, all = {p, mate, wolf, wingman, cow, zombie, item, stranger};
        Class<?> well = Round33GameTests.common("suit.core.GravityWell"), config = Round33GameTests.common("suit.core.CoreConfig");
        Vec3 centre = (Vec3) call(well, "point", p);
        for (Entity e : all) {
            h.assertTrue(e.getBoundingBox().getCenter().distanceTo(centre) < (int) call(config, "wellRadius"), e.getType() + " is out of reach");
            e.setDeltaMovement(Vec3.ZERO);
        }
        ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
        long before = energy(chest), price = (long) call(config, "wellEu");
        call(Round33GameTests.common("suit.core.CoreEvents"), "act", p);
        h.assertTrue(before - energy(chest) == price, "the well cost " + (before - energy(chest)) + " EU, expected " + price);
        h.assertTrue((int) call(call(NANO, "state", p), "cooldown", "core_discharge") == (int) call(config, "wellCooldown"), "no cooldown after the well");
        call(well, "tick", p);
        for (Entity e : new Entity[]{zombie, item})
            h.assertTrue(e.getDeltaMovement().dot(centre.subtract(e.getBoundingBox().getCenter())) > 0, e.getType() + " is not drawn: " + e.getDeltaMovement());
        for (Entity e : own) h.assertTrue(e.getDeltaMovement().equals(Vec3.ZERO), e.getType() + " was drawn: " + e.getDeltaMovement());
        boolean pvp = (Boolean) call(config, "wellVsPlayers") && p.getServer().isPvpAllowed();
        h.assertTrue(stranger.getDeltaMovement().dot(centre.subtract(stranger.getBoundingBox().getCenter())) > 0 == pvp,
            "a player who is no ally, with PvP " + pvp + ": " + stranger.getDeltaMovement());
        h.assertTrue(zombie.getHealth() == zombie.getMaxHealth(), "the well did damage");
        long left = energy(chest);
        call(Round33GameTests.common("suit.core.CoreEvents"), "act", p);
        h.assertTrue(energy(chest) == left, "a second well ignored the cooldown");
        h.runAfterDelay((int) call(config, "wellTicks") + 2, () -> {
            zombie.setDeltaMovement(Vec3.ZERO);
            call(well, "tick", p);
            Vec3 later = zombie.getDeltaMovement();
            for (Entity e : new Entity[]{wolf, wingman, cow, zombie, item}) e.discard();
            board.removePlayerTeam(team);
            h.setBlock(wall, Blocks.AIR);
            Round33GameTests.remove(mate);
            Round33GameTests.remove(stranger);
            Round33GameTests.remove(p);
            h.assertTrue(later.equals(Vec3.ZERO), "the well is still open after its time: " + later);
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ the profile

    /** Everything that the wearer can set, each different from what a new profile has. */
    private static void personalise(ServerPlayer p) {
        rested(p);
        if (!select(p, "WORKS", true)) throw new AssertionError("the scheme did not change");
        rested(p);
        call(SCHEMES, "focus", p, scheme("WORKS"), "veil", false);
        Object stealth = call(profile(p), "setup", scheme("STEALTH"));
        ArmoryServiceGameTests.set(stealth, "primary", "optical_camo");
        ArmoryServiceGameTests.set(stealth, "secondary", "emp_emitter");
        call(SCHEMES, "reflex", p, Round1102GameTests.constant("suit.rule.Reflex", "POWER"), false);
        call(ArmoryServiceGameTests.field(profile(p), "totality"), "begin", now(p));
    }

    private static void sameProfile(GameTestHelper h, ServerPlayer p, long began, String when) {
        Object profile = profile(p);
        h.assertTrue(runningScheme(p).equals("WORKS"), "the scheme " + when + ": " + runningScheme(p));
        h.assertTrue("veil".equals(ArmoryServiceGameTests.field(call(profile, "focus", scheme("WORKS")), "id")), "the focus was lost " + when);
        Object stealth = call(profile, "setup", scheme("STEALTH"));
        h.assertTrue("optical_camo".equals(ArmoryServiceGameTests.field(stealth, "primary")) && "emp_emitter".equals(ArmoryServiceGameTests.field(stealth, "secondary")),
            "the keys of a scheme were lost " + when);
        h.assertTrue(!(Boolean) call(profile, "reflex", Round1102GameTests.constant("suit.rule.Reflex", "POWER"))
            && (Boolean) call(profile, "reflex", Round1102GameTests.constant("suit.rule.Reflex", "MESH")), "the reflexes changed " + when);
        Object totality = ArmoryServiceGameTests.field(profile, "totality");
        h.assertTrue((long) call(totality, "start") == began && !(Boolean) call(totality, "ready", now(p)), "the wait of the totality was skipped " + when);
    }

    /** The player leaves and comes back: the profile, what runs in the pieces and a decoherence are as they were. */
    @GameTest(template = "empty", batch = "round111447_relog", timeoutTicks = 20)
    public static void theProfileSurvivesARelog(GameTestHelper h) {
        ServerPlayer p = player(h);
        ItemStack helmet = Round1101GameTests.piece("helmet", "ENTITY_ESP", "BEHAVIOR_PREDICTOR", "SMART_GUIDANCE", "THREAT_SENSOR", "GRID_TELEMETRY");
        p.setItemSlot(EquipmentSlot.HEAD, helmet);
        personalise(p);
        long began = now(p);
        Round1100GameTests.setInt(call(CORE, "state", p), "decoherentTicks", 90);
        Set<String> on = running(helmet);
        CompoundTag saved = p.saveWithoutId(new CompoundTag());
        saved.remove("UUID");                                 // the second player has its own place in the player list
        Round33GameTests.remove(p);
        ServerPlayer back = player(h);
        back.load(saved);
        sameProfile(h, back, began, "after a relog");
        h.assertTrue(dark(back) == 90, "a relog ends a decoherence: " + dark(back));
        ItemStack piece = back.getItemBySlot(EquipmentSlot.HEAD);
        h.assertTrue(running(piece).equals(on), "the helmet runs " + running(piece) + ", before " + on);
        worn(back);
        h.assertTrue(running(piece).equals(on) && carried(back) == 0, "putting it on changed something: " + running(piece));
        Round33GameTests.remove(back);
        h.succeed();
    }

    /** The wearer dies: the profile goes on, and a new piece takes the scheme that is on. */
    @GameTest(template = "empty", batch = "round111447_death", timeoutTicks = 40)
    public static void theProfileSurvivesDeath(GameTestHelper h) {
        ServerPlayer p = player(h);
        p.setItemSlot(EquipmentSlot.HEAD, Round1101GameTests.piece("helmet", "ENTITY_ESP"));
        personalise(p);
        long began = now(p);
        ServerPlayer next = p.getServer().getPlayerList().respawn(p, false, Entity.RemovalReason.KILLED);
        h.assertTrue(next != p, "no new player");
        sameProfile(h, next, began, "after a death");
        ItemStack fresh = Round1101GameTests.piece("helmet", "ENTITY_ESP", "BEHAVIOR_PREDICTOR", "SMART_GUIDANCE", "THREAT_SENSOR", "GRID_TELEMETRY");
        h.assertTrue(!running(fresh).contains("grid_telemetry"), "a new helmet starts in another scheme: " + running(fresh));
        next.setItemSlot(EquipmentSlot.HEAD, fresh);
        worn(next);
        h.assertTrue(call(call(SCHEMES, "book", fresh), "scheme") == scheme("WORKS") && running(fresh).equals(call(SCHEMES, "plan", fresh, scheme("WORKS")))
            && running(fresh).contains("grid_telemetry"), "a new helmet did not take the scheme: " + running(fresh));
        Round33GameTests.remove(next);
        h.succeed();
    }
}
