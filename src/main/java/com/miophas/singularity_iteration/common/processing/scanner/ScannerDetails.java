// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.processing.scanner;

import com.miophas.singularity_iteration.common.util.RecipeResults;

import com.miophas.singularity_iteration.common.processing.UuCopyCost;
import com.miophas.singularity_iteration.common.processing.UuMachineRecipes;
import com.miophas.singularity_iteration.common.processing.UuNeverReplicated;
import com.miophas.singularity_iteration.common.processing.scanner.ScannerDetail.Kind;
import com.miophas.singularity_iteration.common.processing.scanner.ScannerDetail.Row;
import com.miophas.singularity_iteration.common.processing.scanner.ScannerDetail.Target;
import com.miophas.singularity_iteration.core.runtime.uu.IndependentUuValueIndex;
import com.miophas.singularity_iteration.core.runtime.uu.IndependentUuValueIndex.Key;
import com.miophas.singularity_iteration.core.runtime.uu.UuQuoteBook;
import com.miophas.singularity_iteration.core.runtime.uu.UuRecipeSolver.Route;
import com.miophas.singularity_iteration.core.runtime.uu.UuRecipeSolver.Rule;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.260: tells what a price is made of, one level at a time, from the recipes the solver chose for it
 * ({@link ScannerPricing}): nothing is worked out a second time, so the parts add up to the price. Server thread only.
 */
public final class ScannerDetails {
    private ScannerDetails() {}

    /** A level, and the key of each of its rows (to open it). */
    public record View(ScannerDetail detail, List<Key> keys) {}

    /** The level of an item in the Scanner: {@code form} is the stack a scan would save. */
    public static View of(MinecraftServer server, ItemStack form) {
        var quote = UuQuoteBook.quote(server, form);
        Target target = new Target(form.copyWithCount(1), FluidStack.EMPTY);
        if (UuQuoteBook.publishedQuote(server, form) != null) return plain(server, Kind.FIXED, target, quote.buckets(), true);
        var price = ScannerPricing.price(server, form);
        if (price == null) return quote == null ? unpriced(server, form.getItem(), target) : plain(server, Kind.SAVED, target, quote.buckets(), true);
        var graph = ScannerPricing.graph(server);
        Key key = null;
        for (Key row : ScannerPricing.keys(form.getItem())) if (key == null && graph.solved().getOrDefault(row, 0.0) > 0) key = row;
        double taken = quote == null ? price.buckets() : quote.buckets();
        double calculated = Math.abs(price.buckets() - taken) > 1e-6 * taken ? price.buckets() : 0;
        View view = key == null ? plain(server, estimate(form.getItem(), graph, server, price.buckets()), target, price.buckets(), true) : priced(server, graph, key, target, true);
        ScannerDetail d = view.detail();
        return new View(new ScannerDetail(d.kind(), target, taken, calculated, d.recipeCost(), true,
            UuCopyCost.eu(taken, UuQuoteBook.energy(server, form)), d.maker(), d.outputs(), d.eu(), d.euCost(), d.fee(), d.rows()), view.keys());
    }

    /** The level of an input. */
    public static View of(MinecraftServer server, Key key) {
        var graph = ScannerPricing.graph(server);
        Target target = target(key);
        if (graph.solved().containsKey(key)) {
            boolean copyable = !target.isFluid() && (UuQuoteBook.publishedQuote(server, target.item()) != null || ScannerPricing.price(server, target.item()) != null);
            return priced(server, graph, key, target, copyable);
        }
        if (target.isFluid()) return none(Kind.NO_RECIPE, target, Component.empty());
        return unpriced(server, target.item().getItem(), target);
    }

    private static View priced(MinecraftServer server, ScannerPricing.Graph graph, Key key, Target target, boolean copyable) {
        double price = graph.solved().get(key);
        var route = graph.routes().get(key);
        if (route != null) return recipe(server, graph, Kind.RECIPE, target, price, 0, copyable, route);
        if (UuMachineRecipes.isFluid(key)) return plain(server, Kind.FLUID, target, price, false);
        if (!graph.estimatedLeaves().contains(key)) return plain(server, Kind.FIXED, target, price, copyable);
        Item item = target.item().getItem();
        if (!graph.policy().materials().containsKey(item)) return plain(server, estimate(item, graph, server, price), target, price, copyable);
        route = ScannerPricing.cheapest(graph.producers().getOrDefault(key, List.of()), graph.solved(), key, graph.routes()::get);
        return route == null ? plain(server, Kind.MINIMUM, target, price, copyable)
            : recipe(server, graph, Kind.MINIMUM, target, price, route.cost(), copyable, route);
    }

    private static Kind estimate(Item item, ScannerPricing.Graph graph, MinecraftServer server, double price) {
        if (graph.policy().materials().containsKey(item)) return Kind.MINIMUM;
        Double peer = ScannerEstimates.materialPeer(item, UuQuoteBook.publishedPrices(server));
        return peer != null && peer == price ? Kind.SAME_MATERIAL : Kind.ESTIMATE;
    }

    /** A price that is not made of parts. */
    private static View plain(MinecraftServer server, Kind kind, Target target, double price, boolean copyable) {
        long eu = copyable ? UuCopyCost.eu(price, UuQuoteBook.energy(server, target.item())) : 0;
        return new View(new ScannerDetail(kind, target, price, 0, 0, copyable, eu, Component.empty(), 1, 0, 0, 0, List.of()), List.of());
    }

    private static View none(Kind kind, Target target, Component maker) {
        return new View(new ScannerDetail(kind, target, 0, 0, 0, false, 0, maker, 1, 0, 0, 0, List.of()), List.of());
    }

    private static View recipe(MinecraftServer server, ScannerPricing.Graph graph, Kind kind, Target target, double price, double recipeCost,
            boolean copyable, Route<Key> route) {
        // the same input of several slots is one row (but not when one of them gives a container back)
        record Same(Key key, boolean returns) {}
        Map<Same, double[]> parts = new LinkedHashMap<>();
        for (var part : route.parts()) {
            double[] sum = parts.computeIfAbsent(new Same(part.choice().consumed(), part.choice().returned() != null), ignored -> new double[2]);
            sum[0]++;
            sum[1] += part.amount();
        }
        List<Row> rows = new ArrayList<>();
        List<Key> keys = new ArrayList<>();
        parts.forEach((same, sum) -> {
            rows.add(new Row(target(same.key()), (int) sum[0], sum[1], same.returns()));
            keys.add(same.key());
        });
        double euCost = Math.min(route.rule().overhead(), route.rule().eu() * graph.policy().bucketsPerEu());
        long copyEu = copyable ? UuCopyCost.eu(price, UuQuoteBook.energy(server, target.item())) : 0;
        return new View(new ScannerDetail(kind, target, price, 0, recipeCost, copyable, copyEu, maker(server, route.rule().id()),
            route.rule().outputCount(), route.rule().eu(), euCost, route.rule().overhead() - euCost, List.copyOf(rows)), List.copyOf(keys));
    }

    /** Why an item has no price. */
    private static View unpriced(MinecraftServer server, Item item, Target target) {
        var graph = ScannerPricing.graph(server);
        if (UuNeverReplicated.holdsFluid(target.item()) || UuNeverReplicated.holdsFluid(item.getDefaultInstance())) return none(Kind.HOLDS_FLUID, target, Component.empty());
        if (UuNeverReplicated.test(item.getDefaultInstance())) return none(Kind.NEVER, target, Component.empty());
        if (graph.policy().excluded(item)) return none(Kind.EXCLUDED, target, Component.empty());
        var denied = UuQuoteBook.publishedDenied(server);
        List<Key> keys = new ArrayList<>(ScannerPricing.keys(item));
        if (!target.item().isEmpty()) keys.addFirst(IndependentUuValueIndex.keyOf(target.item()));
        for (Key key : keys) if (denied.contains(key)) return none(Kind.DENIED, target, Component.empty());
        // the recipe that lacks the fewest
        List<Key> missing = null;
        Rule<Key> nearest = null;
        for (Key key : keys) for (Rule<Key> rule : graph.producers().getOrDefault(key, List.of())) {
            List<Key> lacks = new ArrayList<>();
            for (var slot : rule.slots())
                if (slot.stream().noneMatch(choice -> graph.solved().containsKey(choice.consumed()))) lacks.add(slot.getFirst().consumed());
            if (missing == null || lacks.size() < missing.size()) { missing = lacks; nearest = rule; }
        }
        if (missing != null) {
            Map<Key, Integer> counts = new LinkedHashMap<>();
            for (Key key : missing) counts.merge(key, 1, Integer::sum);
            List<Row> rows = new ArrayList<>();
            counts.forEach((key, count) -> rows.add(new Row(target(key), count, 0, false)));
            return new View(new ScannerDetail(missing.isEmpty() ? Kind.LOOP : Kind.MISSING, target, 0, 0, 0, false, 0,
                maker(server, nearest.id()), nearest.outputCount(), 0, 0, 0, List.copyOf(rows)), List.copyOf(counts.keySet()));
        }
        for (RecipeHolder<?> holder : server.getRecipeManager().getRecipes()) {
            try {
                if (RecipeResults.of(holder.value(), server.registryAccess()).is(item)) return none(Kind.UNREADABLE, target, maker(holder.value()));
            } catch (RuntimeException ignored) {
                // a special recipe without a fixed result
            }
        }
        return none(Kind.NO_RECIPE, target, Component.empty());
    }

    private static Target target(Key key) {
        if (UuMachineRecipes.isFluid(key)) {
            Fluid fluid = UuMachineRecipes.fluidOf(key);
            return new Target(ItemStack.EMPTY, fluid == Fluids.EMPTY ? FluidStack.EMPTY : new FluidStack(fluid, 1000));
        }
        ItemStack stack = key.stack();
        Item item = stack.isEmpty() ? ScannerPricing.item(key) : null;
        return new Target(item == null ? stack : item.getDefaultInstance(), FluidStack.EMPTY);
    }

    private static Component maker(MinecraftServer server, String id) {
        if (id.startsWith(UuMachineRecipes.FILL)) return Component.translatable("gui.siteration.scanner.filling");
        Identifier name = Identifier.tryParse(id);
        return name == null ? Component.empty() : server.getRecipeManager().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, name)).map(holder -> maker(holder.value())).orElse(Component.empty());
    }

    /** The machine of a recipe, as the recipe viewers name it; the recipe type of another mod. */
    private static Component maker(Recipe<?> recipe) {
        RecipeType<?> type = recipe.getType();
        String block = type == RecipeType.CRAFTING ? "crafting_table" : type == RecipeType.SMELTING ? "furnace" : type == RecipeType.BLASTING ? "blast_furnace"
            : type == RecipeType.SMOKING ? "smoker" : type == RecipeType.CAMPFIRE_COOKING ? "campfire" : type == RecipeType.STONECUTTING ? "stonecutter"
            : type == RecipeType.SMITHING ? "smithing_table" : null;
        if (block != null) return Component.translatable("block.minecraft." + block);
        Identifier id = BuiltInRegistries.RECIPE_TYPE.getKey(type);
        if (id == null) return Component.empty();
        return Component.translatableWithFallback("jei." + id.getNamespace() + "." + id.getPath().replace("metal_former_", ""), id.toString());
    }
}
