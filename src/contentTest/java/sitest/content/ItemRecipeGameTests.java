// SPDX-License-Identifier: Apache-2.0
package sitest.content;

import com.google.gson.JsonParser;
import com.miophas.singularity_iteration.common.client.integration.MachinePages;
import com.miophas.singularity_iteration.common.processing.UuMachineRecipes;
import com.miophas.singularity_iteration.common.recipe.ItemRecipe;
import com.miophas.singularity_iteration.common.recipe.ItemRecipeKind;
import com.miophas.singularity_iteration.common.recipe.ItemRecipes;
import com.miophas.singularity_iteration.common.recipe.SeparationRecipe;
import com.miophas.singularity_iteration.common.recipe.mio_icif_ModRecipes;
import com.miophas.singularity_iteration.common.recipe.mio_icif_SingleItemRecipeInput;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 0.1.11.413: the one recipe class of the processing machines, its table of kinds, and the pages JEI and EMI share. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class ItemRecipeGameTests {
    private static ItemRecipe read(GameTestHelper h, ItemRecipeKind<?> kind, String more) {
        String item = "{\"id\": \"minecraft:stone\", \"count\": 5}";
        return (ItemRecipe) Recipe.CODEC.parse(h.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE), JsonParser.parseString(
            "{\"type\": \"" + kind.id() + "\", \"ingredient\": {\"item\": \"minecraft:dirt\"}, \"result\": " + item + ", \"primaryResult\": " + item + more + "}"))
            .getOrThrow();
    }

    /** What a player sees of a recipe. */
    private static String text(GameTestHelper h, ItemRecipe r) {
        String s = r.kind() + " " + r.getGroup() + " " + r.getResultItem(h.getLevel().registryAccess()) + " " + r.getProcessingTime() + " " + r.getEnergyPerTick()
            + " " + r.processingTimeOverride() + " " + r.energyPerTickOverride() + " " + r.getIngredientCount() + " " + r.extra();
        return r instanceof SeparationRecipe sep ? s + " " + sep.need() + " " + sep.places() : s;
    }

    /** Every kind: its own default time and power, both spellings of the power, and the same recipe after JSON and the network. */
    @GameTest(template = "empty")
    public static void kindsReadAndWriteTheirRecipes(GameTestHelper h) {
        var registries = h.getLevel().registryAccess();
        for (ItemRecipeKind<?> kind : ItemRecipes.ALL) {
            h.assertTrue(BuiltInRegistries.RECIPE_SERIALIZER.get(kind.id()) == kind && BuiltInRegistries.RECIPE_TYPE.get(kind.id()) == kind.type(), kind + " is not registered");
            ItemRecipe plain = read(h, kind, "");
            h.assertTrue(plain.getProcessingTime() == kind.defaultTime() && plain.getEnergyPerTick() == kind.defaultPower()
                && plain.getIngredientCount() == 1, kind + " defaults: " + text(h, plain));
            h.assertTrue(!plain.getToastSymbol().isEmpty(), kind + " has no toast icon");
            for (String power : List.of("energypertick", "energyPerTick")) {
                ItemRecipe full = read(h, kind, ", \"group\": \"g\", \"processingtime\": 77, \"count\": 4, \"experience\": 0.5, \"chance\": 0.25, \"wateramount\": 9,"
                    + " \"minheat\": 8, \"primaryCount\": 3, \"" + power + "\": 3");
                h.assertTrue(full.getProcessingTime() == 77 && full.getEnergyPerTick() == 3 && full.getGroup().equals("g"), kind + " with " + power + ": " + text(h, full));
                var ops = registries.createSerializationContext(JsonOps.INSTANCE);
                var json = (ItemRecipe) Recipe.CODEC.parse(ops, Recipe.CODEC.encodeStart(ops, full).getOrThrow()).getOrThrow();
                var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
                Recipe.STREAM_CODEC.encode(buf, full);
                var sent = (ItemRecipe) Recipe.STREAM_CODEC.decode(buf);
                h.assertTrue(buf.readableBytes() == 0 && text(h, full).equals(text(h, json)) && text(h, full).equals(text(h, sent)),
                    text(h, full) + " became " + text(h, json) + " / " + text(h, sent));
            }
        }
        h.succeed();
    }

    /** The kinds with a count take that many items, the others one; the recycler and the electric furnace keep their number. */
    @GameTest(template = "empty")
    public static void countAndExtraBelongToTheirKinds(GameTestHelper h) {
        var counted = Set.of(ItemRecipes.POWDER, ItemRecipes.COMPRESSOR, ItemRecipes.ROLLING, ItemRecipes.CUTTING, ItemRecipes.EXTRUDING,
            ItemRecipes.BLOCK_CUTTER);
        for (ItemRecipeKind<?> kind : ItemRecipes.ALL) {
            ItemRecipe four = read(h, kind, ", \"count\": 4");
            boolean one = four.matches(new mio_icif_SingleItemRecipeInput(new ItemStack(Items.DIRT)), h.getLevel());
            h.assertTrue(four.getIngredientCount() == (counted.contains(kind) ? 4 : 1) && one != counted.contains(kind), kind + " takes " + four.getIngredientCount());
        }
        h.assertTrue(read(h, ItemRecipes.RECYCLER, ", \"chance\": 0.25").extra() == 0.25F && read(h, ItemRecipes.RECYCLER, "").extra() == -1F, "recycler chance");
        h.assertTrue(read(h, ItemRecipes.ELECTRIC_FURNACE, ", \"experience\": 0.5").extra() == 0.5F, "electric furnace experience");
        h.assertTrue(((SeparationRecipe) read(h, ItemRecipes.WASHER, "")).need() == 200
            && ((SeparationRecipe) read(h, ItemRecipes.CENTRIFUGE, "")).need() == 5000, "water and heat without a field");
        h.succeed();
    }

    /** Every page has its machines, a title and at least one recipe, and can show each of them. */
    @GameTest(template = "empty")
    public static void viewerPagesShowEveryRecipe(GameTestHelper h) {
        for (MachinePages.Page<?> page : MachinePages.ALL) pageShows(h, page);
        h.assertTrue(MachinePages.ALL.stream().map(MachinePages.Page::id).distinct().count() == MachinePages.ALL.size(), "two pages share an id");
        h.succeed();
    }

    private static <R extends Recipe<?>> void pageShows(GameTestHelper h, MachinePages.Page<R> page) {
        List<RecipeHolder<R>> recipes = page.recipes().apply(h.getLevel().getRecipeManager(), h.getLevel().registryAccess());
        h.assertTrue(!recipes.isEmpty() && !page.machines().isEmpty(), page.id() + " is empty");
        h.assertTrue(Language.getInstance().has(page.title()), page.title() + " has no text");
        for (var holder : recipes) {
            int lines = switch (page) {
                case MachinePages.ItemPage<R> items -> items.view().apply(holder.value()).lines().size() - items.lines();
                case MachinePages.SeparationPage separation -> separation.view().apply((SeparationRecipe) holder.value()).lines().size() - 2;
            };
            h.assertTrue(lines <= 0, holder.id() + " has more lines than its page");
        }
    }

    /** The client looks the category of each recipe type up: the list must hold every type of the mod. */
    @GameTest(template = "empty")
    public static void everyRecipeTypeIsListed(GameTestHelper h) {
        var registered = BuiltInRegistries.RECIPE_TYPE.entrySet().stream().filter(e -> e.getKey().location().getNamespace().equals("mio_icif"))
            .map(Map.Entry::getValue).collect(java.util.stream.Collectors.toSet());
        var listed = mio_icif_ModRecipes.types().collect(java.util.stream.Collectors.toSet());
        h.assertTrue(listed.equals(registered) && listed.size() >= ItemRecipes.ALL.size() + 10, listed + " against " + registered);
        h.succeed();
    }

    /** A macerator recipe that takes eight items is priced for eight (until 0.1.11.412 for one). */
    @GameTest(template = "empty")
    public static void uuPriceCountsTheItemsOfAMaceratorRecipe(GameTestHelper h) {
        var holder = new RecipeHolder<Recipe<?>>(ResourceLocation.fromNamespaceAndPath(ContentTestMod.ID, "chaff"), read(h, ItemRecipes.POWDER, ", \"count\": 8"));
        var rules = UuMachineRecipes.read(List.of(holder), h.getLevel().registryAccess(), Set.of(), 1e-6).rules().stream()
            .filter(r -> r.id().contains("chaff")).toList();
        h.assertTrue(rules.size() == 1 && rules.getFirst().slots().size() == 8, "rules " + rules);
        h.succeed();
    }
}
