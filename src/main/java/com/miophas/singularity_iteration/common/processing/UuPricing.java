// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.processing;

import com.miophas.singularity_iteration.common.exchange.ItemMatch;
import com.miophas.singularity_iteration.common.processing.scanner.ScannerEstimates;
import com.miophas.singularity_iteration.common.processing.scanner.ScannerPolicy;
import com.miophas.singularity_iteration.core.runtime.uu.UuKey;
import com.miophas.singularity_iteration.core.runtime.uu.UuQuoteBook;
import com.miophas.singularity_iteration.core.runtime.uu.UuRecipeSolver;
import com.miophas.singularity_iteration.core.runtime.uu.UuRecipeSolver.Route;
import com.miophas.singularity_iteration.core.runtime.uu.UuRecipeSolver.Rule;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;

/**
 * What a copy of each item costs. Worked out for all items when the server starts and after /reload; machines only look it up
 * ({@link UuQuoteBook}).
 *
 * <ol>
 *   <li>A written price is the price: the raw materials ({@link ScannerPolicy#materials}) and the replication lists of data packs
 *       on top ({@link UuReplicationOverrides}). Recipes neither raise nor lower it.</li>
 *   <li>Everything else costs what its cheapest recipe costs ({@link UuRecipes}).</li>
 *   <li>What still has no price takes the lowest one of the same material (a tin ingot of another mod); if the config allows it,
 *       another mod's item is estimated. These prices, and what is made of them, are not used by the market.</li>
 * </ol>
 *
 * An item that must not be copied (denied by a list, excluded, {@link UuNeverReplicated}) still has a price here, for what is made
 * of it, but the quote book does not get it. 0.1.11.441: until then the IC2 price table came first, also for what recipes make.
 */
public final class UuPricing {
    private static final long MAX_WORK = 50_000_000;

    /**
     * All prices and where they come from.
     *
     * @param prices    by the keys of {@link UuRecipes}: buckets for one copy, or for 1000 mB of a fluid
     * @param written   the prices that are written down
     * @param peers     those taken from the same material
     * @param estimated those that are not known from a written price or a recipe alone, {@code peers} included
     * @param routes    the recipe of each price that comes from one
     * @param producers all recipes read, by what they make
     * @param denied    what the replication lists forbid
     * @param formulas  whether other mods' items were estimated
     */
    public record Graph(ScannerPolicy policy, Map<UuKey, Double> prices, Set<UuKey> written, Set<UuKey> peers, Set<UuKey> estimated,
                        Map<UuKey, Route<UuKey>> routes, Map<UuKey, List<Rule<UuKey>>> producers, Set<UuKey> denied, boolean formulas) { }

    private static final Map<MinecraftServer, Graph> GRAPHS = new HashMap<>();
    private static boolean installed;

    private UuPricing() {}

    public static synchronized void install() {
        if (installed) return;
        installed = true;
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> rebuild(event.getServer()));
        NeoForge.EVENT_BUS.addListener((OnDatapackSyncEvent event) -> { if (event.getPlayer() == null) rebuild(event.getPlayerList().getServer()); });
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent event) -> forget(event.getServer()));
    }

    /** The prices that count now, or null without any. Server thread only. */
    public static @Nullable Graph graph(MinecraftServer server) { return server != null && server.isSameThread() ? GRAPHS.get(server) : null; }

    /** The config was read again: other prices when other mods' items are estimated now, or not any more. */
    public static void configChanged() {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) server.execute(() -> {
            var graph = graph(server);
            if (graph != null && graph.formulas() != ScannerEstimates.allowed()) rebuild(server);
        });
    }

    /** Works out all prices again. When that fails, there are none: old prices do not fit new recipes. Server thread only. */
    public static void rebuild(MinecraftServer server) {
        if (server == null || !server.isSameThread()) throw new IllegalStateException("Prices are worked out on the server thread");
        long started = System.nanoTime();
        try {
            var lists = UuReplicationOverrides.load(server.getResourceManager(), server.registryAccess());
            var graph = build(server, lists);
            int copyable = publish(server, graph, lists);
            GRAPHS.put(server, graph);
            LogUtils.getLogger().info("[UU] {} items can be copied: {} prices ({} written, {} estimated) from {} recipes in {} ms", copyable, graph.prices().size(),
                graph.written().size(), graph.estimated().size(), graph.producers().values().stream().mapToInt(List::size).sum(), (System.nanoTime() - started) / 1_000_000);
        } catch (RuntimeException failure) {
            forget(server);
            LogUtils.getLogger().error("[UU] No prices: nothing can be copied until the next /reload", failure);
        }
    }

    private static void forget(MinecraftServer server) {
        UuQuoteBook.remove(server);
        GRAPHS.remove(server);
    }

    private static Graph build(MinecraftServer server, UuReplicationOverrides.Overrides lists) {
        var policy = ScannerPolicy.load(server.getResourceManager());
        Map<UuKey, Double> written = new HashMap<>();
        policy.fluids().forEach((fluid, price) -> written.put(UuRecipes.fluid(fluid), price));
        policy.materials().forEach((item, price) -> written.put(UuKey.of(item), price));
        written.putAll(lists.prices());
        var catalog = UuRecipes.read(server.getRecipeManager().getRecipes(), server.registryAccess(), policy.bucketsPerEu());
        LogUtils.getLogger().debug("[UU] Recipes without a rule: {}", catalog.unread());
        Map<UuKey, List<Rule<UuKey>>> producers = new HashMap<>();
        // an excluded item only has a written price
        for (var rule : catalog.rules()) if (UuRecipes.isFluid(rule.output()) || !policy.excluded(rule.output().item()))
            producers.computeIfAbsent(rule.output(), ignored -> new ArrayList<>()).add(rule);
        List<Rule<UuKey>> rules = producers.values().stream().flatMap(List::stream).toList();

        Map<UuKey, Route<UuKey>> routes = new HashMap<>();
        Map<UuKey, Double> prices = solve(written, rules, routes);
        Set<UuKey> known = prices.keySet();
        Map<TagKey<Item>, Double> materials = materials(prices);
        Set<Item> crafted = craftedItems(server);
        Set<UuKey> peers = new HashSet<>();
        boolean formulas = ScannerEstimates.allowed();
        // what no recipe makes, then what recipes make from each other only (a gem and its block): first the gem, then the rest
        for (int pass = 0; pass < 3; pass++) {
            Map<UuKey, Double> seeds = new HashMap<>();
            for (Item item : BuiltInRegistries.ITEM) {
                if (item == Items.AIR) continue;
                UuKey key = UuKey.of(item);
                boolean made = producers.containsKey(key);
                if (prices.containsKey(key) || pass != (!made ? 0 : item instanceof BlockItem ? 2 : 1)
                    || lists.denied().contains(key) || policy.excluded(item) || UuNeverReplicated.test(item.getDefaultInstance())) continue;
                Double price = null;
                for (var tag : ItemMatch.materialTags(item)) price = least(price, materials.get(tag));
                if (price != null) peers.add(key);
                else if (formulas) price = ScannerEstimates.formula(item, policy, made || crafted.contains(item));
                if (price != null) seeds.put(key, price);
            }
            if (seeds.isEmpty()) continue;
            seeds.putAll(prices);
            prices = solve(seeds, rules, routes);
        }
        Set<UuKey> estimated = new HashSet<>(prices.keySet());
        estimated.removeAll(known);
        return new Graph(policy, prices, Set.copyOf(written.keySet()), peers, estimated, routes, producers, lists.denied(), formulas);
    }

    /** The set prices and all that the recipes make of them; {@code routes} gets the recipe of each new price. */
    private static Map<UuKey, Double> solve(Map<UuKey, Double> fixed, List<Rule<UuKey>> rules, Map<UuKey, Route<UuKey>> routes) {
        var solution = new UuRecipeSolver<UuKey>(MAX_WORK).solve(fixed, rules);
        if (!solution.complete()) LogUtils.getLogger().warn("[UU] Too many recipes: some items may cost too much or have no price");
        routes.putAll(solution.routes());
        return solution.values();
    }

    /** The lowest price of each material. */
    private static Map<TagKey<Item>, Double> materials(Map<UuKey, Double> prices) {
        Map<TagKey<Item>, Double> out = new HashMap<>();
        prices.forEach((key, price) -> { if (key.plain()) for (var tag : ItemMatch.materialTags(key.item())) out.merge(tag, price, Math::min); });
        return out;
    }

    private static @Nullable Double least(@Nullable Double a, @Nullable Double b) { return a == null ? b : b == null ? a : Double.valueOf(Math.min(a, b)); }

    /** What any crafting recipe makes, also one that cannot be read: not a block found in the world. */
    private static Set<Item> craftedItems(MinecraftServer server) {
        Set<Item> out = new HashSet<>();
        for (var holder : server.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            try {
                out.add(holder.value().getResultItem(server.registryAccess()).getItem());
            } catch (RuntimeException ignored) {
                // a special recipe without a fixed result
            }
        }
        return out;
    }

    /**
     * Hands the quote book the prices of what may be copied. An item is copied in its default form: the plain stack of a battery
     * counts as a full one.
     */
    private static int publish(MinecraftServer server, Graph graph, UuReplicationOverrides.Overrides lists) {
        Map<UuKey, Double> prices = new HashMap<>();
        Set<UuKey> estimated = new HashSet<>();
        Map<UuKey, Long> energy = new HashMap<>();
        graph.prices().forEach((key, price) -> {
            if (UuRecipes.isFluid(key)) return;
            ItemStack form = form(key);
            if (graph.denied().contains(UuKey.of(key.item())) || !lists.prices().containsKey(key) && UuNeverReplicated.test(form)) return;
            UuKey copy = UuKey.of(form);
            prices.put(copy, price);
            if (graph.estimated().contains(key)) estimated.add(copy);
            Long eu = lists.energy().get(key);
            if (eu != null) energy.put(copy, eu);
        });
        UuQuoteBook.install(server, prices, estimated, energy);
        return prices.size();
    }

    /** The stack that a key of the graph stands for. */
    public static ItemStack form(UuKey key) { return key.plain() ? key.item().getDefaultInstance() : key.stack(); }
}
