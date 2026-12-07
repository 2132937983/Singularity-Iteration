// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.processing.scanner;

import com.miophas.singularity_iteration.common.util.RecipeResults;

import com.miophas.singularity_iteration.common.processing.UuCraftingRecipes;
import com.miophas.singularity_iteration.common.processing.UuMachineRecipes;
import com.miophas.singularity_iteration.common.processing.UuNeverReplicated;
import com.miophas.singularity_iteration.common.processing.UuProcessingRecipes;
import com.miophas.singularity_iteration.core.runtime.uu.IndependentUuValueIndex;
import com.miophas.singularity_iteration.core.runtime.uu.UuProcessingPolicy;
import com.miophas.singularity_iteration.core.runtime.uu.UuQuoteBook;
import com.miophas.singularity_iteration.core.runtime.uu.UuRecipeSolver;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.10.36: the Scanner's own UU pricing for items the published generation neither prices nor denies (above all other
 * mods' items). The Replicator and the published pricing ({@code UuPricingLifecycle}) are not changed: a price found here is
 * registered in {@link UuQuoteBook} as a Scanner price, which the Replicator reads as it reads any price.
 *
 * <p>Order: (1) recipes - the published prices are fixed points, inputs that no recipe makes (a mod's ores, plants, mob drops)
 * get an estimate ({@link ScannerEstimates}), and the existing recipe solver (cheapest route, cycle-safe) prices everything
 * craftable from them, so an item whose recipes hold no vanilla item at all still gets a price; (2) an estimate for an item
 * no recipe reaches. Items of the excluded namespaces (magic mods) and creative-only items are never priced. The recipe graph
 * is built once per recipe set and published generation (start, /reload), on the first scan that needs it.
 *
 * <p>0.1.11.218: (a) SI's electric ingredient and charge-carrying recipes are read ({@link UuCraftingRecipes#readForScanner});
 * (b) an item the published generation denies (an MFSU, a machine casing: IC2 observed them as not replicable) stays not
 * replicable, but takes the cost of its own recipes where another item uses it, so an EESU is priced from its parts instead
 * of falling back to an estimate; (c) a block that a crafting recipe makes is never estimated as a natural block.
 *
 * <p>0.1.11.258: an item without a known source has no price. Estimates came from a formula that knew neither the machine
 * recipes nor what is inside (a proton fuel rod or a cell of 1000 mB UU-matter: 100 mB). Inputs start from a written base
 * material ({@link ScannerPolicy#materials}) or a priced item of the same material; the formula is for other mods' items
 * only, and off by default. {@link UuNeverReplicated} items have no price of their own but still count as ingredients.
 */
public final class ScannerPricing {
    private ScannerPricing() {}

    public enum Source { RECIPE, ESTIMATE }

    public record Price(double buckets, Source source) { }

    private static final Identifier PROCESSING = Identifier.fromNamespaceAndPath("siteration", "uu/processing_policy.json");

    /** {@code crafted}: the items a crafting recipe makes (of any kind), which the estimate never treats as natural blocks.
     * 0.1.11.260 {@code routes}: the recipe each price from recipes comes from; {@code producers}: all recipes read, by what they make.
     */
    record Graph(RecipeManager recipes, long generation, boolean formulas, ScannerPolicy policy, Map<IndependentUuValueIndex.Key, Double> solved,
                 Set<IndependentUuValueIndex.Key> estimatedLeaves, Set<Item> crafted,
                 Map<IndependentUuValueIndex.Key, UuRecipeSolver.Route<IndependentUuValueIndex.Key>> routes,
                 Map<IndependentUuValueIndex.Key, List<UuRecipeSolver.Rule<IndependentUuValueIndex.Key>>> producers) { }

    private static final Map<MinecraftServer, Graph> GRAPHS = new HashMap<>();

    /**
     * The price of {@code item} (its default form), or null: excluded, creative-only, denied, or nothing to estimate from.
     * Server thread only.
     */
    public static @Nullable Price price(MinecraftServer server, ItemStack item) {
        if (server == null || !server.isSameThread() || item == null || item.isEmpty()) return null;
        Graph graph = graph(server);
        if (graph.policy().excluded(item.getItem()) || UuNeverReplicated.test(item) || UuNeverReplicated.test(item.getItem().getDefaultInstance())) return null;
        // 0.1.11.218: the default form (a Super Lapotron Crystal comes fully charged) and the plain stack, which the catalogs
        // and the recipe results use; a denial of either form stands
        var keys = keys(item.getItem());
        var denied = UuQuoteBook.publishedDenied(server);
        for (var key : keys) if (denied.contains(key)) return null;
        for (var key : keys) {
            Double solved = graph.solved().get(key);
            if (solved != null && solved > 0)
                return new Price(solved, graph.estimatedLeaves().contains(key) ? Source.ESTIMATE : Source.RECIPE);
        }
        Double estimate = ScannerEstimates.estimate(item.getItem(), graph.policy(), UuQuoteBook.publishedPrices(server),
            graph.crafted().contains(item.getItem()));
        return estimate == null ? null : new Price(estimate, Source.ESTIMATE);
    }

    /** The keys of an item's default form and of its plain stack (one key when they are the same). */
    static List<IndependentUuValueIndex.Key> keys(Item item) {
        ItemStack fallback = item.getDefaultInstance(), plain = new ItemStack(item);
        var first = IndependentUuValueIndex.keyOf(fallback);
        return ItemStack.isSameItemSameComponents(fallback, plain) ? List.of(first) : List.of(first, IndependentUuValueIndex.keyOf(plain));
    }

    /** True when the Scanner never prices {@code item} (an excluded namespace, a creative-only item, money, a filled container). */
    public static boolean excluded(MinecraftServer server, ItemStack item) {
        return server != null && server.isSameThread() && item != null && !item.isEmpty()
            && (graph(server).policy().excluded(item.getItem()) || UuNeverReplicated.test(item));
    }

    /** Drops the cached graph of a stopping server. */
    public static void forget(MinecraftServer server) {
        GRAPHS.remove(server);
    }

    static Graph graph(MinecraftServer server) {
        long generation = UuQuoteBook.generation(server);
        Graph graph = GRAPHS.get(server);
        if (graph != null && graph.recipes() == server.getRecipeManager() && graph.generation() == generation
            && graph.formulas() == ScannerEstimates.allowed()) return graph;
        graph = build(server, generation);
        GRAPHS.put(server, graph);
        return graph;
    }

    private static Graph build(MinecraftServer server, long generation) {
        long started = System.nanoTime();
        ScannerPolicy policy = ScannerPolicy.load(server.getResourceManager());
        Map<IndependentUuValueIndex.Key, Double> published = UuQuoteBook.publishedPrices(server);
        Set<IndependentUuValueIndex.Key> denied = UuQuoteBook.publishedDenied(server);
        List<UuRecipeSolver.Rule<IndependentUuValueIndex.Key>> rules = new ArrayList<>();
        try {
            rules.addAll(UuCraftingRecipes.readForScanner(server.getRecipeManager(), server.registryAccess()).rules());
        } catch (RuntimeException failure) {
            LogUtils.getLogger().warn("[UU Scanner] crafting recipes skipped: {}", failure.toString());
        }
        try {
            var resource = server.getResourceManager().getResource(PROCESSING);
            if (resource.isPresent()) try (var reader = resource.get().openAsReader()) {
                rules.addAll(UuProcessingRecipes.read(server.getRecipeManager(), server.registryAccess(), UuProcessingPolicy.read(reader)).rules());
            }
        } catch (Exception failure) {
            LogUtils.getLogger().warn("[UU Scanner] machine recipes skipped: {}", failure.toString());
        }
        // 0.1.11.259: all other machines, with their EU and fluids
        try {
            Set<String> known = new HashSet<>();
            for (var rule : rules) known.add(rule.id());
            var machines = UuMachineRecipes.read(server.getRecipeManager().getRecipes(), server.registryAccess(), known, policy.bucketsPerEu());
            rules.addAll(machines.rules());
            LogUtils.getLogger().info("[UU Scanner] {} more machine recipes; not read: {}", machines.read().size(), machines.unread());
        } catch (RuntimeException failure) {
            LogUtils.getLogger().warn("[UU Scanner] more machine recipes skipped: {}", failure.toString());
        }
        // An excluded or creative-only item is neither made nor used here: a recipe touching one cannot price anything.
        rules.removeIf(rule -> excludedKey(rule.output(), policy)
            || rule.slots().stream().allMatch(slot -> slot.stream().allMatch(choice -> excludedKey(choice.consumed(), policy))));
        Set<IndependentUuValueIndex.Key> outputs = new HashSet<>();
        for (var rule : rules) outputs.add(rule.output());
        Set<Item> crafted = craftedItems(server);
        // Fixed points: the published prices, and an estimate for each input that no recipe makes.
        Map<IndependentUuValueIndex.Key, Double> fixed = new HashMap<>();
        for (var row : published.entrySet()) if (!denied.contains(row.getKey())) fixed.put(row.getKey(), row.getValue());
        for (var row : policy.fluids().entrySet()) fixed.put(UuMachineRecipes.fluid(row.getKey()), row.getValue());
        Set<IndependentUuValueIndex.Key> leaves = new HashSet<>();
        // 0.1.11.259: every written material, also when no recipe needs it: its price is a minimum
        for (var row : policy.materials().entrySet()) if (!policy.excluded(row.getKey()))
            for (var key : keys(row.getKey())) if (fixed.putIfAbsent(key, row.getValue()) == null) leaves.add(key);
        for (var rule : rules) for (var slot : rule.slots()) for (var choice : slot) {
            var key = choice.consumed();
            if (fixed.containsKey(key) || UuMachineRecipes.isFluid(key) || excludedKey(key, policy)) continue;
            Item item = item(key);
            // 0.1.11.258: a material with a written price starts from it, also when recipes make it (from each other) or when
            // it is denied (lithium dust: an ingredient only, price() refuses it)
            if ((outputs.contains(key) || denied.contains(key)) && !policy.materials().containsKey(item)) continue;
            Double estimate = item == null ? null : ScannerEstimates.estimate(item, policy, published, crafted.contains(item));
            if (estimate != null && estimate > 0) { fixed.put(key, estimate); leaves.add(key); }
        }
        // 0.1.11.218: the denied items are not excluded from the solve: one made from priced parts takes their cost where
        // another item uses it (price() still refuses the denied item itself). A denied item no recipe makes gets no seed but a written one.
        Map<IndependentUuValueIndex.Key, UuRecipeSolver.Route<IndependentUuValueIndex.Key>> routes = new HashMap<>();
        Map<IndependentUuValueIndex.Key, Double> solved = solve(fixed, rules, routes);
        // Items made only from each other (amethyst shard <-> block) have no outside source: after a pass, every input still
        // unpriced gets an estimate and the recipes are solved again (at most three passes).
        for (int pass = 0; pass < 3; pass++) {
            boolean seeded = false;
            for (var rule : rules) for (var slot : rule.slots()) for (var choice : slot) {
                var key = choice.consumed();
                if (solved.containsKey(key) || UuMachineRecipes.isFluid(key) || excludedKey(key, policy)) continue;
                Item item = item(key);
                if (denied.contains(key) && !policy.materials().containsKey(item)) continue;
                Double estimate = item == null ? null : ScannerEstimates.conservative(item, policy, published, crafted.contains(item));
                if (estimate != null && estimate > 0) { fixed.put(key, estimate); solved.put(key, estimate); leaves.add(key); seeded = true; }
            }
            if (!seeded) break;
            solved = solve(fixed, rules, routes);
        }
        // A seed is never below its own recipes: a seeded item that recipes make takes their cost when that is higher, and
        // then counts as priced from recipes (a seed set too low would let the Replicator copy it too cheaply).
        Map<IndependentUuValueIndex.Key, List<UuRecipeSolver.Rule<IndependentUuValueIndex.Key>>> producers = new HashMap<>();
        for (var rule : rules) producers.computeIfAbsent(rule.output(), ignored -> new ArrayList<>()).add(rule);
        Map<IndependentUuValueIndex.Key, UuRecipeSolver.Route<IndependentUuValueIndex.Key>> raisedBy = new HashMap<>();
        for (int round = 0; round < 3; round++) {
            boolean raised = false;
            for (var key : List.copyOf(leaves)) {
                var best = cheapest(producers.getOrDefault(key, List.of()), solved, key, input -> raisedBy.getOrDefault(input, routes.get(input)));
                if (best != null && best.cost() > fixed.get(key)) {
                    fixed.put(key, best.cost());
                    raisedBy.put(key, best);
                    leaves.remove(key);
                    raised = true;
                }
            }
            if (!raised) break;
            solved = solve(fixed, rules, routes);
        }
        raisedBy.forEach(routes::putIfAbsent);
        long deniedParts = solved.keySet().stream().filter(denied::contains).count();
        LogUtils.getLogger().info("[UU Scanner] {} recipes, {} published, {} estimated inputs, {} priced ({} not-replicable parts costed from recipes) in {} ms",
            rules.size(), published.size(), leaves.size(), solved.size(), deniedParts, (System.nanoTime() - started) / 1_000_000);
        return new Graph(server.getRecipeManager(), generation, ScannerEstimates.allowed(), policy, Map.copyOf(solved), Set.copyOf(leaves), Set.copyOf(crafted),
            Map.copyOf(routes), producers);
    }

    /** The items any crafting recipe makes, of any recipe class (smelting and stonecutting outputs stay natural blocks). */
    private static Set<Item> craftedItems(MinecraftServer server) {
        Set<Item> out = new HashSet<>();
        for (var holder : server.getRecipeManager().recipeMap().byType(net.minecraft.world.item.crafting.RecipeType.CRAFTING)) {
            try {
                ItemStack result = RecipeResults.of(holder.value(), server.registryAccess());
                if (!result.isEmpty()) out.add(result.getItem());
            } catch (RuntimeException ignored) {
                // a special recipe without a fixed result
            }
        }
        return out;
    }

    /** The fixed points and what the recipe solver derives from them (a cut-off solve keeps what it found); {@code routes}: how. */
    private static Map<IndependentUuValueIndex.Key, Double> solve(Map<IndependentUuValueIndex.Key, Double> fixed,
            List<UuRecipeSolver.Rule<IndependentUuValueIndex.Key>> rules,
            Map<IndependentUuValueIndex.Key, UuRecipeSolver.Route<IndependentUuValueIndex.Key>> routes) {
        routes.clear();
        Map<IndependentUuValueIndex.Key, Double> solved = new HashMap<>(fixed);
        if (fixed.size() > 16384 || rules.size() > 32768) {
            LogUtils.getLogger().warn("[UU Scanner] {} fixed points / {} recipes exceed the solver bounds; scanned items are estimated",
                fixed.size(), rules.size());
            return solved;
        }
        try {
            var solution = new UuRecipeSolver<IndependentUuValueIndex.Key>(16384, 2_000_000).solve(fixed, Set.of(), rules);
            routes.putAll(solution.routes());
            solved.putAll(solution.values());   // each value is the cost of a real route
            if (!solution.complete()) LogUtils.getLogger().warn("[UU Scanner] recipe solve stopped at its work limit; the rest is estimated");
        } catch (RuntimeException failure) {
            LogUtils.getLogger().warn("[UU Scanner] recipe solve failed, scanned items are estimated: {}", failure.toString());
        }
        return solved;
    }

    /** Whether a price comes from {@code self}, by the recipes that {@code routes} knows. */
    private static boolean comesFrom(IndependentUuValueIndex.Key key, IndependentUuValueIndex.Key self,
            Function<IndependentUuValueIndex.Key, UuRecipeSolver.Route<IndependentUuValueIndex.Key>> routes, Set<IndependentUuValueIndex.Key> seen) {
        if (key.equals(self)) return true;
        if (!seen.add(key)) return false;
        var route = routes.apply(key);
        if (route == null) return false;
        for (var part : route.parts()) if (comesFrom(part.choice().consumed(), self, routes, seen)) return true;
        return false;
    }

    /**
     * The cheapest of the recipes of {@code self}, with the cheapest priced choice for each slot, or null. 0.1.11.260: no
     * choice may come from {@code self}. Raw titanium and its block are made from each other, so its minimum had raised itself.
     */
    static @Nullable UuRecipeSolver.Route<IndependentUuValueIndex.Key> cheapest(List<UuRecipeSolver.Rule<IndependentUuValueIndex.Key>> rules,
            Map<IndependentUuValueIndex.Key, Double> values, IndependentUuValueIndex.Key self,
            Function<IndependentUuValueIndex.Key, UuRecipeSolver.Route<IndependentUuValueIndex.Key>> routes) {
        UuRecipeSolver.Route<IndependentUuValueIndex.Key> best = null;
        for (var rule : rules) {
            List<UuRecipeSolver.Part<IndependentUuValueIndex.Key>> parts = new ArrayList<>(rule.slots().size());
            for (var slot : rule.slots()) {
                UuRecipeSolver.Part<IndependentUuValueIndex.Key> cheapest = null;
                for (var choice : slot) {
                    Double value = values.get(choice.consumed());
                    // what the grid gives back is not counted here: this cost may only be too high
                    if (value != null && (cheapest == null || value < cheapest.amount()) && !comesFrom(choice.consumed(), self, routes, new HashSet<>()))
                        cheapest = new UuRecipeSolver.Part<>(new UuRecipeSolver.Choice<>(choice.consumed(), null), value);
                }
                if (cheapest == null) break;
                parts.add(cheapest);
            }
            if (parts.size() < rule.slots().size()) continue;
            var route = new UuRecipeSolver.Route<>(rule, parts);
            if (best == null || route.cost() < best.cost()) best = route;
        }
        return best;
    }

    static @Nullable Item item(IndependentUuValueIndex.Key key) {
        var id = Identifier.tryParse(key.itemId());
        return id == null ? null : BuiltInRegistries.ITEM.getOptional(id).orElse(null);
    }

    private static boolean excludedKey(IndependentUuValueIndex.Key key, ScannerPolicy policy) {
        if (UuMachineRecipes.isFluid(key)) return false;
        Item item = item(key);
        return item == null || policy.excluded(item);
    }
}
