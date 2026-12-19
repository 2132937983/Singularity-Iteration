package sitest.content;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.miophas.singularity_iteration.common.armory.WingmanModules;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.SuitRegistry;
import com.miophas.singularity_iteration.common.suit.UnitRef;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumActions;
import com.miophas.singularity_iteration.core.api.suit.SuitClass;
import com.miophas.singularity_iteration.core.prefab.item.AbstractElectricArmor;
import com.miophas.singularity_iteration.core.prefab.item.ArmorFeatureState;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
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
            if (t.hasMk2()) keys.add(t.descriptionKey() + ".mk2");
            if (t.nanoUnit()) keys.add("mio_icif.configuration.nano.unit." + t.id());
            if (t.burst() != null) for (String n : new String[]{"reserve", "heat", "cooldown"}) keys.add("mio_icif.configuration.nano.burst." + t.burstName() + "." + n);
            var action = QuantumActions.kind(t);
            if (action != null) keys.add(action.nameKey());
        }
        for (var item : SuitRegistry.units()) {
            keys.add(item.get().getDescriptionId());
            String path = item.getId().getPath();
            if (json("/assets/mio_icif/models/item/" + path + ".json") == null) wrong.add(path + " has no model");
            if (h.getLevel().getRecipeManager().getRecipes().stream().noneMatch(r -> r.value().getResultItem(h.getLevel().registryAccess()).is(item.get())))
                wrong.add(path + " has no recipe");
            if (!new ItemStack(item.get()).is(TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("mio_icif", "suit_modules"))))
                wrong.add(path + " is not in the tag");
        }
        for (String lang : new String[]{"en_us", "zh_cn", "ja_jp", "ru_ru"}) {
            JsonObject texts = json("/assets/mio_icif/lang/" + lang + ".json");
            for (String key : keys) if (!texts.has(key)) wrong.add(lang + " " + key);
        }
        finish(h, wrong);
    }

    /** The costs that were lists of their own: bandwidth, Mk.II, switches, categories and the key order of the bursts. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void factsOfTheUnits(GameTestHelper h) {
        List<String> wrong = new ArrayList<>();
        int bandwidth = 0, mk2 = 0, always = 0, switches = 0;
        for (SuitModuleType t : SuitModuleType.VALUES) {
            bandwidth += t.bandwidth(1);
            if (t.hasMk2()) mk2++;
            if (!t.switchable()) always++;
            if (t.nanoUnit()) switches++;
            if (!t.allows(SuitClass.QUANTUM) && t.bandwidth(2) != 0) wrong.add(t + " costs bandwidth on a nano piece");
            if (t.bandwidth(2) != t.bandwidth(1) + (t.quantumMk2() ? 1 : 0)) wrong.add(t + " bandwidth of the Mk.II");
            if ((t.burst() == null) != (t.burstAction() == null) || (t.burst() == null) != (t.burstName() == null)) wrong.add(t + " has half a burst");
            var action = QuantumActions.kind(t);
            for (int tier = 1; tier <= 2; tier++) {
                var expected = t.burst() != null || action != null && tier >= action.minTier ? SuitModuleType.Category.ACTIVE
                    : t.needsVisor() ? SuitModuleType.Category.SENSOR : SuitModuleType.Category.PASSIVE;
                if (t.category(tier) != expected) wrong.add(t + " category " + t.category(tier));
            }
            if (UnitRef.byKey(t.id()) != t.ref()) wrong.add(t + " is not found by its key");
        }
        if (SuitModuleType.VALUES.length != 33 || bandwidth != 29 || mk2 != 28 || always != 7 || switches != 17)
            wrong.add("units " + SuitModuleType.VALUES.length + " bandwidth " + bandwidth + " mk2 " + mk2 + " always on " + always + " switches " + switches);
        if (!SuitModuleType.BURSTS.equals(List.of(SuitModuleType.MYOFIBER, SuitModuleType.OPTICAL_CAMO, SuitModuleType.KINETIC_MESH,
            SuitModuleType.EMP_EMITTER, SuitModuleType.RECON_CLOUD))) wrong.add("burst order " + SuitModuleType.BURSTS);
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
        ArmorFeatureState.setEnabled(legs, scanner.featureKey(), false);
        if (SuitModules.isActive(p, scanner)) wrong.add("the scanner works while switched off");
        ArmorFeatureState.setEnabled(legs, scanner.featureKey(), true);
        p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        if (SuitModules.isActive(p, scanner)) wrong.add("the scanner works without a visor");
        p.setItemSlot(EquipmentSlot.HEAD, piece("quantum_helmet"));
        ((AbstractElectricArmor) legs.getItem()).setEnergy(legs, 0);
        if (SuitModules.isActive(p, scanner)) wrong.add("the scanner works on an empty piece");
        SuitModules.install(legs, SuitModuleType.KINETIC_GENERATOR.ref(), 1);
        if (!SuitModules.isActive(p, SuitModuleType.KINETIC_GENERATOR)) wrong.add("the generator needs energy");
        p.discard();
        finish(h, wrong);
    }
}
