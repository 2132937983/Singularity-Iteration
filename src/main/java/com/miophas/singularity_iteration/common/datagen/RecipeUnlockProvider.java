package com.miophas.singularity_iteration.common.datagen;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;

/**
 * 0.1.11.380: the advancement that puts a recipe in the vanilla recipe book, one for each crafting, smelting, blasting,
 * smithing and stonecutting recipe of the mod, made from the recipe files. (Before, 718 of 758 recipes had none.)
 *
 * <p>A recipe unlocks when the player gets its most telling ingredient: of its ingredients from this mod (items, or tags
 * with one of the mod's items), the one the fewest recipes use; of all its ingredients when none is from the mod. So a
 * machine unlocks with its special part, not with the first iron plate. Machine recipes get no unlock: the book's crafting
 * page cannot make them.
 */
final class RecipeUnlockProvider implements DataProvider {
    private static final String MOD = "mio_icif:";
    /** The recipe types a vanilla recipe book (or the smithing and stonecutting screens) handles. */
    private static final Set<String> BOOK_TYPES = Set.of("minecraft:crafting_shaped", "minecraft:crafting_shapeless", "minecraft:smelting",
        "minecraft:blasting", "minecraft:smoking", "minecraft:campfire_cooking", "minecraft:stonecutting", "minecraft:smithing_transform",
        "mio_icif:charge_carrying", "mio_icif:charge_carrying_shapeless");

    private final PackOutput.PathProvider output;
    private final Path data;
    private final Map<String, Boolean> tagHasModItem = new HashMap<>();

    RecipeUnlockProvider(PackOutput output, Path data) {
        this.output = output.createPathProvider(PackOutput.Target.DATA_PACK, "advancement/recipes");
        this.data = data;
    }

    @Override
    public String getName() {
        return "SI recipe book unlocks";
    }

    @Override
    public CompletableFuture<?> run(CachedOutput cache) {
        Map<String, JsonObject> recipes = new TreeMap<>();
        Path root = data.resolve("mio_icif").resolve("recipe");
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                JsonObject recipe = read(file);
                String path = root.relativize(file).toString().replace('\\', '/');
                if (BOOK_TYPES.contains(recipe.get("type").getAsString())) recipes.put(path.substring(0, path.length() - 5), recipe);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        Map<String, Set<String>> ingredients = new TreeMap<>();
        Map<String, Integer> uses = new HashMap<>();
        recipes.forEach((path, recipe) -> {
            Set<String> keys = ingredients(path, recipe);
            ingredients.put(path, keys);
            keys.forEach(key -> uses.merge(key, 1, Integer::sum));
        });
        List<CompletableFuture<?>> writes = new ArrayList<>();
        recipes.forEach((path, recipe) -> writes.add(DataProvider.saveStable(cache,
            unlock(MOD + path, trigger(ingredients.get(path), uses), recipe.get("neoforge:conditions")),
            output.json(ResourceLocation.parse(MOD + path)))));
        return CompletableFuture.allOf(writes.toArray(CompletableFuture[]::new));
    }

    /** The ingredient that unlocks the recipe; the key order settles a tie, so the result is the same on every run. */
    private String trigger(Set<String> keys, Map<String, Integer> uses) {
        List<String> own = keys.stream().filter(this::fromMod).toList();
        return (own.isEmpty() ? keys : own).stream().min(Comparator.<String>comparingInt(uses::get).thenComparing(Comparator.naturalOrder())).orElseThrow();
    }

    /** The recipe's ingredients as item predicates: {@code ns:item} or {@code #ns:tag}. */
    private static Set<String> ingredients(String path, JsonObject recipe) {
        Set<String> keys = new TreeSet<>();
        if (recipe.has("key")) recipe.getAsJsonObject("key").entrySet().forEach(e -> collect(e.getValue(), keys));
        for (String field : List.of("ingredients", "ingredient", "base", "addition", "template")) if (recipe.has(field)) collect(recipe.get(field), keys);
        if (keys.isEmpty()) throw new IllegalStateException("no ingredient to unlock recipe " + path + " with");
        return keys;
    }

    private static void collect(JsonElement ingredient, Set<String> keys) {
        if (ingredient.isJsonArray()) {
            ingredient.getAsJsonArray().forEach(e -> collect(e, keys));
            return;
        }
        JsonObject o = ingredient.getAsJsonObject();
        if (o.has("tag")) keys.add("#" + o.get("tag").getAsString());
        else if (o.has("item")) keys.add(o.get("item").getAsString());
        else if (o.has("items") && o.get("items").isJsonPrimitive()) keys.add(o.get("items").getAsString());
        // a cell of a fluid is one item with data, which a plain item predicate cannot tell apart: only the empty cell counts
        else if (o.has("fluid")) { if (o.get("fluid").getAsString().equals("minecraft:empty")) keys.add("mio_icif:cell/item_cell_empty"); }
        else throw new IllegalStateException("unknown ingredient form " + o);
    }

    private boolean fromMod(String key) {
        return key.startsWith(MOD) || key.startsWith("#") && tagHasModItem(key.substring(1));
    }

    private boolean tagHasModItem(String tag) {
        Boolean known = tagHasModItem.get(tag);
        if (known != null) return known;
        tagHasModItem.put(tag, false);   // a tag loop ends here
        ResourceLocation id = ResourceLocation.parse(tag);
        Path file = data.resolve(id.getNamespace()).resolve("tags").resolve("item").resolve(id.getPath() + ".json");
        boolean found = false;
        if (Files.exists(file)) for (JsonElement e : read(file).getAsJsonArray("values")) {
            String value = e.isJsonObject() ? e.getAsJsonObject().get("id").getAsString() : e.getAsString();
            if (value.startsWith("#") ? tagHasModItem(value.substring(1)) : value.startsWith(MOD)) found = true;
        }
        tagHasModItem.put(tag, found);
        return found;
    }

    private static JsonObject unlock(String recipe, String item, JsonElement conditions) {
        JsonObject predicate = new JsonObject();
        predicate.addProperty("items", item);
        JsonArray items = new JsonArray();
        items.add(predicate);
        JsonObject has = new JsonObject();
        has.add("items", items);
        JsonObject known = new JsonObject();
        known.addProperty("recipe", recipe);
        JsonObject criteria = new JsonObject();
        criteria.add("has_ingredient", criterion("minecraft:inventory_changed", has));
        criteria.add("has_the_recipe", criterion("minecraft:recipe_unlocked", known));
        JsonArray any = new JsonArray();
        any.add("has_the_recipe");
        any.add("has_ingredient");
        JsonArray requirements = new JsonArray();
        requirements.add(any);
        JsonArray recipes = new JsonArray();
        recipes.add(recipe);
        JsonObject rewards = new JsonObject();
        rewards.add("recipes", recipes);
        JsonObject out = new JsonObject();
        if (conditions != null) out.add("neoforge:conditions", conditions);
        out.addProperty("parent", "minecraft:recipes/root");
        out.add("criteria", criteria);
        out.add("requirements", requirements);
        out.add("rewards", rewards);
        return out;
    }

    private static JsonObject criterion(String trigger, JsonObject conditions) {
        JsonObject o = new JsonObject();
        o.addProperty("trigger", trigger);
        o.add("conditions", conditions);
        return o;
    }

    private static JsonObject read(Path file) {
        try {
            return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
