package sitest.content;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.critereon.InventoryChangeTrigger;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.380 (architecture audit P4): the generated recipe-book unlocks. Every recipe the vanilla recipe book can make has
 * one that its own ingredient triggers, none points to a missing or machine recipe, and they work for a player.
 */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class RecipeUnlockGameTests {
    private RecipeUnlockGameTests() {}

    private static final Set<RecipeType<?>> BOOK = Set.of(RecipeType.CRAFTING, RecipeType.SMELTING, RecipeType.BLASTING, RecipeType.SMOKING,
        RecipeType.CAMPFIRE_COOKING, RecipeType.STONECUTTING, RecipeType.SMITHING);

    private static ResourceLocation si(String path) {
        return ResourceLocation.fromNamespaceAndPath("mio_icif", path);
    }

    private static ItemStack item(String path) {
        return new ItemStack(BuiltInRegistries.ITEM.get(si(path)));
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void everyBookRecipeHasItsUnlock(GameTestHelper h) {
        var server = h.getLevel().getServer();
        Map<ResourceLocation, AdvancementHolder> unlocks = new HashMap<>();
        List<String> wrong = new ArrayList<>();
        for (AdvancementHolder a : server.getAdvancements().getAllAdvancements()) {
            if (!a.id().getNamespace().equals("mio_icif") || !a.id().getPath().startsWith("recipes/")) continue;
            for (ResourceLocation recipe : a.value().rewards().recipes()) {
                var holder = server.getRecipeManager().byKey(recipe);
                if (holder.isEmpty()) wrong.add(a.id() + " gives the missing recipe " + recipe);
                else if (!BOOK.contains(holder.get().value().getType())) wrong.add(a.id() + " gives the machine recipe " + recipe);
                unlocks.put(recipe, a);
            }
        }
        int checked = 0;
        for (RecipeHolder<?> recipe : server.getRecipeManager().getRecipes()) {
            if (!recipe.id().getNamespace().equals("mio_icif") || !BOOK.contains(recipe.value().getType()) || recipe.value().isSpecial()) continue;
            checked++;
            AdvancementHolder a = unlocks.get(recipe.id());
            if (a == null) { wrong.add(recipe.id() + " has no unlock"); continue; }
            var trigger = a.value().criteria().values().stream().map(c -> c.triggerInstance())
                .filter(InventoryChangeTrigger.TriggerInstance.class::isInstance).map(InventoryChangeTrigger.TriggerInstance.class::cast).findFirst();
            if (trigger.isEmpty() || trigger.get().items().size() != 1) { wrong.add(a.id() + " has no item trigger"); continue; }
            if (recipe.value() instanceof SmithingTransformRecipe) continue;   // keeps its ingredients to itself
            boolean own = false;
            for (Ingredient i : recipe.value().getIngredients()) for (ItemStack s : i.getItems()) own |= trigger.get().items().get(0).test(s);
            if (!own) wrong.add(a.id() + " is not triggered by an ingredient of its recipe");
        }
        h.assertTrue(checked > 700, "checked " + checked + " recipes");
        h.assertTrue(wrong.isEmpty(), wrong.size() + " unlocks: " + wrong.subList(0, Math.min(15, wrong.size())));
        h.succeed();
    }

    /** A player who gets a battery box learns its charge pad; an ingredient that many recipes share teaches nothing of it. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void anIngredientTeachesItsRecipes(GameTestHelper h) {
        var player = h.makeMockServerPlayerInLevel();
        ResourceLocation chargePad = si("shaped_17_chargepad_batbox");
        h.assertTrue(!player.getRecipeBook().contains(chargePad), "known before any item");
        get(player, item("item_tool_hammer"));
        h.assertTrue(!player.getRecipeBook().contains(chargePad), "a hammer teaches the charge pad");
        get(player, item("wiring/block_bat_box"));
        h.assertTrue(player.getRecipeBook().contains(chargePad), "the battery box does not teach its charge pad");
        h.succeed();
    }

    private static void get(net.minecraft.server.level.ServerPlayer player, ItemStack stack) {
        player.getInventory().add(stack.copy());
        CriteriaTriggers.INVENTORY_CHANGED.trigger(player, player.getInventory(), stack);
    }

    /** The mod had put its own file over vanilla's, so a diamond block did not teach "block to diamonds". */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void vanillaDiamondUnlockIsNotReplaced(GameTestHelper h) {
        var a = h.getLevel().getServer().getAdvancements().get(ResourceLocation.withDefaultNamespace("recipes/misc/diamond"));
        h.assertTrue(a != null && a.value().rewards().recipes().contains(ResourceLocation.withDefaultNamespace("diamond")),
            "minecraft:recipes/misc/diamond gives " + (a == null ? null : a.value().rewards().recipes()));
        h.succeed();
    }
}
