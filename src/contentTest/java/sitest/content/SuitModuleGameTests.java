package sitest.content;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.miophas.singularity_iteration.common.armory.WingmanModules;
import com.miophas.singularity_iteration.common.registry.mio_icif_data_components;
import com.miophas.singularity_iteration.common.suit.Coupling;
import com.miophas.singularity_iteration.common.suit.FitPreview;
import com.miophas.singularity_iteration.common.suit.InstalledModules;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.SuitRegistry;
import com.miophas.singularity_iteration.common.suit.SuitSchemes;
import com.miophas.singularity_iteration.common.suit.UnitRef;
import com.miophas.singularity_iteration.common.suit.UnitState;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumActions;
import com.miophas.singularity_iteration.common.suit.rule.Discipline;
import com.miophas.singularity_iteration.common.suit.rule.Figure;
import com.miophas.singularity_iteration.common.suit.rule.Autonomy;
import com.miophas.singularity_iteration.common.suit.rule.Reflex;
import com.miophas.singularity_iteration.common.suit.rule.Scheme;
import com.miophas.singularity_iteration.common.suit.rule.UnitLineage;
import com.miophas.singularity_iteration.core.prefab.item.AbstractElectricArmor;
import com.miophas.singularity_iteration.core.prefab.item.ArmorFeatureState;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.416: one entry of {@link SuitModuleType} says everything about a suit unit. These tests check what the entry cannot
 * hold (texts, recipes, models, tags) and the one set of rules for built-in and addon units.
 */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class SuitModuleGameTests {
    private SuitModuleGameTests() {}

    private static JsonObject json(String path) {
        var in = SuitModuleType.class.getResourceAsStream(path);
        if (in == null) return null;
        try (var reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException(path, e);
        }
    }

    private static ItemStack piece(String path) {
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "armor/item_armor_" + path)));
        if (stack.getItem() instanceof AbstractElectricArmor armor) armor.setEnergy(stack, armor.getMaxEnergy(stack));
        return stack;
    }

    private static boolean made(GameTestHelper h, Item item) {
        return h.getLevel().getRecipeManager().getRecipes().stream().anyMatch(r -> r.value().getResultItem(h.getLevel().registryAccess()).is(item));
    }

    private static void finish(GameTestHelper h, List<String> wrong) {
        h.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        h.succeed();
    }

    /** Every unit has its texts in the four languages, and every unit item a recipe, a model and the tag. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void everyUnitIsComplete(GameTestHelper h) {
        List<String> wrong = new ArrayList<>();
        Set<String> keys = new HashSet<>();
        for (SuitModuleType t : SuitModuleType.VALUES) {
            keys.add(t.nameKey());
            keys.add(t.descriptionKey());
            keys.add(WingmanModules.effectKey(t));
            for (Figure f : Figure.of(t.blueprint())) { keys.add(f.key()); keys.add(f.unit.key()); }
            if (t.nanoUnit()) keys.add("mio_icif.configuration.nano.unit." + t.id());
            if (t.burst() != null) {
                keys.add(t.nameKey() + ".action");
                for (String n : new String[]{"reserve", "heat", "cooldown"}) keys.add("mio_icif.configuration.nano.burst." + t.burstName() + "." + n);
            }
            var action = QuantumActions.kind(t);
            if (action != null) keys.add(action.nameKey());
        }
        for (Coupling c : Coupling.VALUES) { keys.add(c.nameKey()); keys.add(c.descKey()); keys.add("mio_icif.configuration.quantum.synergy." + c.id); }
        for (Autonomy a : Autonomy.VALUES) { keys.add(a.nameKey()); keys.add(a.descKey()); }
        for (Reflex r : Reflex.VALUES) { keys.add(r.nameKey()); keys.add(r.descKey()); keys.add(r.saidKey()); }
        for (UnitState state : UnitState.values()) { keys.add(state.key()); if (state.fault() || state == UnitState.STANDBY) keys.add(state.helpKey()); }
        for (Discipline d : Discipline.VALUES) { keys.add(d.nameKey()); keys.add(d.descKey()); }
        for (Scheme scheme : Scheme.VALUES) { keys.add(scheme.nameKey()); keys.add(scheme.nameKey() + ".desc"); }
        for (var item : SuitRegistry.units()) {
            keys.add(item.get().getDescriptionId());
            String path = item.getId().getPath();
            if (json("/assets/mio_icif/models/item/" + path + ".json") == null) wrong.add(path + " has no model");
            if (!made(h, item.get())) wrong.add(path + " has no recipe");
            if (!new ItemStack(item.get()).is(TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("mio_icif", "suit_modules"))))
                wrong.add(path + " is not in the tag");
        }
        // an item of a unit that went into another one stays in the world, but nobody makes it any more
        for (var item : SuitRegistry.oldUnits()) {
            keys.add(item.get().getDescriptionId());
            String path = item.getId().getPath();
            if (json("/assets/mio_icif/models/item/" + path + ".json") == null) wrong.add(path + " has no model");
            if (made(h, item.get())) wrong.add(path + " is still made");
            if (UnitRef.ofItem(new ItemStack(item.get())) != item.get().type().ref()) wrong.add(path + " installs nothing");
        }
        for (String lang : new String[]{"en_us", "zh_cn", "ja_jp", "ru_ru"}) {
            JsonObject texts = json("/assets/mio_icif/lang/" + lang + ".json");
            for (String key : keys) if (!texts.has(key)) wrong.add(lang + " " + key);
        }
        finish(h, wrong);
    }

    /** The facts of the 24 units that other code counts on: Mk.II, switches, actions and the key order of the nano ones. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void factsOfTheUnits(GameTestHelper h) {
        List<String> wrong = new ArrayList<>();
        for (SuitModuleType t : SuitModuleType.VALUES) {
            if ((t.burst() == null) != (t.burstAction() == null) || (t.burst() == null) != (t.burstName() == null)) wrong.add(t + " has half a burst");
            if (UnitRef.byKey(t.id()) != t.ref()) wrong.add(t + " is not found by its key");
            if (!t.id().equals(t.blueprint().id)) wrong.add(t + " has another blueprint");
            if (t.switchable() == t.blueprint().in(true).structural()) wrong.add(t + " switch and structure");
        }
        for (var old : UnitLineage.table().entrySet()) {
            UnitRef now = UnitRef.byKey(old.getKey());
            if (now == null || !now.key().equals(old.getValue())) wrong.add(old.getKey() + " is not read as " + old.getValue());
        }
        if (SuitModuleType.VALUES.length != 24) wrong.add("units " + SuitModuleType.VALUES.length);
        if (!SuitModuleType.BURSTS.equals(List.of(SuitModuleType.MYOFIBER, SuitModuleType.OPTICAL_CAMO, SuitModuleType.KINETIC_MESH,
            SuitModuleType.EMP_EMITTER, SuitModuleType.RECON_CLOUD))) wrong.add("burst order " + SuitModuleType.BURSTS);
        finish(h, wrong);
    }

    /** A piece of 0.1.11.446 with units that went into others: it reads as the new ones at once, and one migration changes it for good. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void oldPieceMigratesOnce(GameTestHelper h) {
        List<String> wrong = new ArrayList<>();
        ItemStack helmet = piece("quantum_helmet");
        helmet.set(DataComponents.CUSTOM_NAME, Component.literal("mine"));
        long energy = SuitModules.energy(helmet);
        // written the way 0.1.11.446 wrote it: ids, and the Mk.II units by name
        helmet.set(mio_icif_data_components.SUIT_MODULES.get(), new InstalledModules(List.of("ballistic", "smart_guidance", "blast_warning")));
        helmet.set(mio_icif_data_components.SUIT_MK2.get(), new InstalledModules(List.of("ballistic")));
        if (!SuitModules.has(helmet, SuitModuleType.SMART_GUIDANCE) || !SuitModules.has(helmet, SuitModuleType.THREAT_SENSOR)) wrong.add("the old ids are not read");
        List<ItemStack> back = SuitModules.migrate(helmet);
        if (SuitModules.tier(helmet, "smart_guidance") != 2) wrong.add("the better tier was lost");
        if (back.size() != 1) wrong.add("refunds " + back);
        if (SuitModules.installed(helmet).outdated() || !SuitModules.migrate(helmet).isEmpty()) wrong.add("a second migration changes it again");
        if (!helmet.getHoverName().getString().equals("mine") || SuitModules.energy(helmet) != energy) wrong.add("the name or the energy changed");
        finish(h, wrong);
    }

    /** A piece takes every unit that fits it; the bay limits what runs, in each scheme, and a scheme makes no items. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void theBayLimitsWhatRuns(GameTestHelper h) {
        List<String> wrong = new ArrayList<>();
        for (String path : new String[]{"nano_chestplate", "quantum_chestplate", "nano_helmet", "quantum_leggings"}) {
            ItemStack piece = piece(path);
            for (SuitModuleType t : SuitModuleType.VALUES) if (SuitModules.check(piece, t) == SuitModules.InstallCheck.OK) SuitModules.install(piece, t);
            int all = SuitModules.installed(piece).units().size();
            for (Scheme scheme : Scheme.VALUES) {
                SuitSchemes.apply(piece, scheme);
                int[] load = FitPreview.load(piece);
                if (load[0] > load[1]) wrong.add(path + " runs " + load[0] + " of " + load[1] + " in " + scheme.id);
                if (SuitModules.runningKeys(piece).isEmpty()) wrong.add(path + " runs nothing in " + scheme.id);
                if (SuitModules.installed(piece).units().size() != all) wrong.add(path + " has other units in " + scheme.id);
            }
        }
        finish(h, wrong);
    }

    /** Switch, visor and energy rules; of two copies the higher tier works and pays (a Mk.II 20 % less). */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void oneRuleForEveryUnit(GameTestHelper h) {
        List<String> wrong = new ArrayList<>();
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        ItemStack legs = piece("quantum_leggings"), boots = piece("quantum_boots");
        p.setItemSlot(EquipmentSlot.HEAD, piece("quantum_helmet"));
        p.setItemSlot(EquipmentSlot.LEGS, legs);
        p.setItemSlot(EquipmentSlot.FEET, boots);
        SuitModuleType scanner = SuitModuleType.ORE_SCANNER;
        SuitModules.install(boots, scanner.ref(), 1);
        SuitModules.install(legs, scanner.ref(), 2);
        if (SuitModules.wornPieceWith(p, scanner) != legs || SuitModules.tier(p, scanner) != 2) wrong.add("the Mk.I hides the Mk.II");
        if (!SuitModules.isActive(p, scanner)) wrong.add("the scanner is off");
        long before = SuitModules.energy(legs);
        SuitModules.drain(p);
        if (before - SuitModules.energy(legs) != SuitModules.drainPerSecond(scanner, 2)) wrong.add("the scanner paid " + (before - SuitModules.energy(legs)));
        // 0.1.11.447: the switch is the piece's; the unit that runs in the other piece takes over, however low its tier
        ArmorFeatureState.setEnabled(legs, scanner.featureKey(), false);
        if (SuitModules.wornPieceWith(p, scanner) != boots || SuitModules.tier(p, scanner) != 1 || !SuitModules.isActive(p, scanner)) wrong.add("the second scanner does not take over");
        ArmorFeatureState.setEnabled(boots, scanner.featureKey(), false);
        if (SuitModules.isActive(p, scanner)) wrong.add("the scanner works while switched off");
        ArmorFeatureState.setEnabled(boots, scanner.featureKey(), true);
        ArmorFeatureState.setEnabled(legs, scanner.featureKey(), true);
        p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        if (SuitModules.isActive(p, scanner)) wrong.add("the scanner works without a visor");
        p.setItemSlot(EquipmentSlot.HEAD, piece("quantum_helmet"));
        ((AbstractElectricArmor) legs.getItem()).setEnergy(legs, 0);
        if (SuitModules.isActive(p, scanner)) wrong.add("the scanner works on an empty piece");
        SuitModules.install(legs, SuitModuleType.MICRO_CAPACITOR.ref(), 1);
        if (!SuitModules.isActive(p, SuitModuleType.MICRO_CAPACITOR)) wrong.add("the lattice needs energy to charge the suit");
        p.discard();
        finish(h, wrong);
    }
}
