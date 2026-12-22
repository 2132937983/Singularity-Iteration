// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.processing.scanner;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DebugStickItem;
import net.minecraft.world.item.GameMasterBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.material.Fluid;
import java.util.ArrayList;

/**
 * 0.1.10.36: what data packs set for the UU prices ({@code UuPricing}), read again with the recipes.
 *
 * <pre>{@code
 * data/<ns>/uu/scanner/excluded_namespaces.json   merged over all packs: { "namespaces": ["botania", "ars_*", ...] }
 *                                                  ("ars_*" = every namespace starting with "ars_"; "replace": true drops lower packs)
 * data/mio_icif/uu/scanner/estimate_policy.json  the top pack wins: { "item_base": 0.1, "rarity": [1, 3, 10, 30],
 *     "stack": {"64": 1, "16": 2, "1": 5}, "block_tiers": [none, stone, iron, diamond, netherite], "ore_factor": 3,
 *     "hardness_min": 0.5, "hardness_max": 3 }   (buckets of UU-matter; other mods' items only, see the config)
 * data/mio_icif/uu/scanner/base_materials.json   merged, the top pack wins: { "materials": { "mio_icif:block_ore_titanium": 3.3 } } (mB,
 *     the price of a raw material; replication lists win over it)
 * data/mio_icif/uu/scanner/machine_costs.json    { "mb_per_million_eu": 6, "fluids": { "minecraft:water": 0.1 } } (mB, for 1000 mB of the fluid)
 * }</pre>
 * Creative-only items (spawn eggs, command and structure blocks, the debug stick, barrier, light, items tagged
 * {@code c:hidden_from_recipe_viewers}), unbreakable blocks and the excluded namespaces only have a price that is written down.
 */
public record ScannerPolicy(Set<String> namespaces, List<String> prefixes, double itemBase, double[] rarity, double stack64,
                            double stack16, double stack1, double[] blockTiers, double oreFactor, double hardnessMin, double hardnessMax,
                            Map<Item, Double> materials, Map<Fluid, Double> fluids, double bucketsPerEu) {
    private static final TagKey<Item> HIDDEN = TagKey.create(Registries.ITEM, ResourceLocation.parse("c:hidden_from_recipe_viewers"));
    private static final ResourceLocation EXCLUDED = ResourceLocation.fromNamespaceAndPath("mio_icif", "uu/scanner/excluded_namespaces.json");
    private static final ResourceLocation MATERIALS = ResourceLocation.fromNamespaceAndPath("mio_icif", "uu/scanner/base_materials.json");
    private static final ResourceLocation MACHINES = ResourceLocation.fromNamespaceAndPath("mio_icif", "uu/scanner/machine_costs.json");
    private static final ResourceLocation ESTIMATES = ResourceLocation.fromNamespaceAndPath("mio_icif", "uu/scanner/estimate_policy.json");

    /** The defaults when a pack gives no estimate policy (the shipped file holds the same values). */
    static ScannerPolicy defaults(Set<String> namespaces, List<String> prefixes) {
        return new ScannerPolicy(namespaces, prefixes, 0.1, new double[]{1, 3, 10, 30}, 1, 2, 5,
            new double[]{0.0002, 0.0011, 0.006, 0.03, 0.3}, 3, 0.5, 3, Map.of(), Map.of(), 6e-9);
    }

    /** True when neither a recipe nor an estimate gives {@code item} a price. */
    public boolean excluded(Item item) {
        var id = BuiltInRegistries.ITEM.getKey(item);
        if (namespaces.contains(id.getNamespace())) return true;
        for (String prefix : prefixes) if (id.getNamespace().startsWith(prefix)) return true;
        if (item instanceof SpawnEggItem || item instanceof GameMasterBlockItem || item instanceof DebugStickItem
                || item == Items.BARRIER || item == Items.LIGHT || item == Items.KNOWLEDGE_BOOK || item == Items.AIR) return true;
        if (item.getDefaultInstance().is(HIDDEN)) return true;
        return item instanceof BlockItem block && block.getBlock().defaultDestroyTime() < 0;
    }

    public static ScannerPolicy load(ResourceManager resources) {
        Set<String> namespaces = new HashSet<>();
        List<String> prefixes = new ArrayList<>();
        for (var resource : resources.getResourceStack(EXCLUDED)) {
            try (var reader = resource.openAsReader()) {
                JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                if (json.has("replace") && json.get("replace").getAsBoolean()) { namespaces.clear(); prefixes.clear(); }
                for (JsonElement entry : json.getAsJsonArray("namespaces")) {
                    String name = entry.getAsString().trim();
                    if (name.endsWith("*")) prefixes.add(name.substring(0, name.length() - 1));
                    else if (!name.isEmpty()) namespaces.add(name);
                }
            } catch (Exception failure) {
                LogUtils.getLogger().warn("[UU Scanner] {} in {}: {}", EXCLUDED, resource.sourcePackId(), failure.toString());
            }
        }
        Map<Item, Double> materials = prices(resources, MATERIALS, "materials", BuiltInRegistries.ITEM);
        Map<Fluid, Double> fluids = prices(resources, MACHINES, "fluids", BuiltInRegistries.FLUID);
        ScannerPolicy base = defaults(Set.copyOf(namespaces), List.copyOf(prefixes)).with(materials, fluids, rate(resources));
        var top = resources.getResource(ESTIMATES);
        if (top.isEmpty()) return base;
        try (var reader = top.get().openAsReader()) {
            JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
            double[] rarity = numbers(json, "rarity", base.rarity());
            double[] tiers = numbers(json, "block_tiers", base.blockTiers());
            JsonObject stack = json.has("stack") ? json.getAsJsonObject("stack") : new JsonObject();
            return new ScannerPolicy(base.namespaces(), base.prefixes(), number(json, "item_base", base.itemBase()), rarity,
                number(stack, "64", base.stack64()), number(stack, "16", base.stack16()), number(stack, "1", base.stack1()), tiers,
                number(json, "ore_factor", base.oreFactor()), number(json, "hardness_min", base.hardnessMin()),
                number(json, "hardness_max", base.hardnessMax()), materials, fluids, base.bucketsPerEu());
        } catch (Exception failure) {
            LogUtils.getLogger().warn("[UU Scanner] {}: {}; using the defaults", ESTIMATES, failure.toString());
            return base;
        }
    }

    private ScannerPolicy with(Map<Item, Double> materials, Map<Fluid, Double> fluids, double bucketsPerEu) {
        return new ScannerPolicy(namespaces, prefixes, itemBase, rarity, stack64, stack16, stack1, blockTiers, oreFactor, hardnessMin, hardnessMax,
            materials, fluids, bucketsPerEu);
    }

    /** 0.1.11.259: buckets of UU-matter for each EU of a machine recipe, of the highest pack that gives a valid one. */
    private static double rate(ResourceManager resources) {
        for (var resource : resources.getResourceStack(MACHINES).reversed()) {
            try (var reader = resource.openAsReader()) {
                JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                if (!json.has("mb_per_million_eu")) continue;
                double mb = json.get("mb_per_million_eu").getAsDouble();
                if (Double.isFinite(mb) && mb >= 0 && mb <= 1e6) return mb / 1e9;
                LogUtils.getLogger().warn("[UU Scanner] {} in {}: mb_per_million_eu {} skipped", MACHINES, resource.sourcePackId(), mb);
            } catch (Exception failure) {
                LogUtils.getLogger().warn("[UU Scanner] {} in {}: {}", MACHINES, resource.sourcePackId(), failure.toString());
            }
        }
        return 6e-9;
    }

    /** 0.1.11.258: the written prices of all packs, in buckets. A broken file or price is skipped with a warning. */
    private static <T> Map<T, Double> prices(ResourceManager resources, ResourceLocation path, String field, Registry<T> registry) {
        Map<T, Double> out = new HashMap<>();
        for (var resource : resources.getResourceStack(path)) {
            try (var reader = resource.openAsReader()) {
                JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                Map<T, Double> file = new HashMap<>();
                if (json.has(field)) for (var entry : json.getAsJsonObject(field).entrySet()) {
                    double mb = entry.getValue().getAsDouble();
                    var id = ResourceLocation.tryParse(entry.getKey());
                    if (id == null || !Double.isFinite(mb) || mb <= 0 || mb > 1e9) {
                        LogUtils.getLogger().warn("[UU Scanner] {} in {}: {} skipped", path, resource.sourcePackId(), entry);
                        continue;
                    }
                    registry.getOptional(id).ifPresent(entryOf -> file.put(entryOf, mb / 1000));
                }
                if (json.has("replace") && json.get("replace").getAsBoolean()) out.clear();
                out.putAll(file);
            } catch (Exception failure) {
                LogUtils.getLogger().warn("[UU Scanner] {} in {}: {}", path, resource.sourcePackId(), failure.toString());
            }
        }
        return Map.copyOf(out);
    }

    private static double number(JsonObject json, String key, double fallback) {
        if (!json.has(key)) return fallback;
        double value = json.get(key).getAsDouble();
        return Double.isFinite(value) && value > 0 ? value : fallback;
    }

    private static double[] numbers(JsonObject json, String key, double[] fallback) {
        if (!json.has(key)) return fallback;
        var array = json.getAsJsonArray(key);
        if (array.size() != fallback.length) return fallback;
        double[] out = new double[fallback.length];
        for (int i = 0; i < out.length; i++) {
            out[i] = array.get(i).getAsDouble();
            if (!Double.isFinite(out[i]) || out[i] <= 0) return fallback;
        }
        return out;
    }
}
