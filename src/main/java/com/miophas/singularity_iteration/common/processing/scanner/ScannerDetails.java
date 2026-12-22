// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.processing.scanner;

import com.miophas.singularity_iteration.common.processing.UuCopyCost;
import com.miophas.singularity_iteration.common.processing.UuNeverReplicated;
import com.miophas.singularity_iteration.common.processing.UuPricing;
import com.miophas.singularity_iteration.common.processing.UuRecipes;
import com.miophas.singularity_iteration.common.processing.scanner.ScannerDetail.Kind;
import com.miophas.singularity_iteration.common.processing.scanner.ScannerDetail.Row;
import com.miophas.singularity_iteration.common.processing.scanner.ScannerDetail.Target;
import com.miophas.singularity_iteration.core.runtime.uu.UuKey;
import com.miophas.singularity_iteration.core.runtime.uu.UuQuoteBook;
import com.miophas.singularity_iteration.core.runtime.uu.UuRecipeSolver.Route;
import com.miophas.singularity_iteration.core.runtime.uu.UuRecipeSolver.Rule;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.260: tells what a price is made of, one level at a time, from the recipes the solver chose for it ({@link UuPricing}):
 * nothing is worked out a second time, so the parts add up to the price. Server thread only.
 */
public final class ScannerDetails {
    private ScannerDetails() {}

    /** A level, and the key of each of its rows (to open it). */
    public record View(ScannerDetail detail, List<UuKey> keys) {}

    /** The level of an item in the Scanner: {@code form} is the stack a scan would save. */
    public static View of(MinecraftServer server, ItemStack form) {
        UuKey key = UuRecipes.key(form);
        var graph = UuPricing.graph(server);
        return graph != null && UuQuoteBook.quote(server, form) == null ? unpriced(server, graph, key, target(key)) : of(server, key);
    }

    /** The level of an input. It may have a price and still not be copied. */
    public static View of(MinecraftServer server, UuKey key) {
        Target target = target(key);
        var graph = UuPricing.graph(server);
        if (graph == null) return none(Kind.NO_RECIPE, target, Component.empty());
        Double price = graph.prices().get(key);
        if (price == null) return unpriced(server, graph, key, target);
        boolean copyable = !target.isFluid() && UuQuoteBook.quote(server, target.item()) != null;
        long eu = copyable ? UuCopyCost.eu(price, UuQuoteBook.energy(server, target.item())) : 0;
        var route = graph.routes().get(key);
        if (route != null) return recipe(server, graph, target, price, copyable, eu, route);
        Kind kind = target.isFluid() ? Kind.FLUID : graph.written().contains(key) ? Kind.FIXED : graph.peers().contains(key) ? Kind.SAME_MATERIAL : Kind.ESTIMATE;
        return new View(new ScannerDetail(kind, target, price, copyable, eu, Component.empty(), 1, 0, 0, 0, List.of()), List.of());
    }

    private static View none(Kind kind, Target target, Component maker) {
        return new View(new ScannerDetail(kind, target, 0, false, 0, maker, 1, 0, 0, 0, List.of()), List.of());
    }

    private static View recipe(MinecraftServer server, UuPricing.Graph graph, Target target, double price, boolean copyable, long copyEu, Route<UuKey> route) {
        // the same input of several slots is one row (but not when one of them gives a container back)
        record Same(UuKey key, boolean returns) {}
        Map<Same, double[]> parts = new LinkedHashMap<>();
        for (var part : route.parts()) {
            double[] sum = parts.computeIfAbsent(new Same(part.choice().consumed(), part.choice().returned() != null), ignored -> new double[2]);
            sum[0]++;
            sum[1] += part.amount();
        }
        List<Row> rows = new ArrayList<>();
        List<UuKey> keys = new ArrayList<>();
        parts.forEach((same, sum) -> {
            rows.add(new Row(target(same.key()), (int) sum[0], sum[1], same.returns()));
            keys.add(same.key());
        });
        double euCost = Math.min(route.rule().overhead(), route.rule().eu() * graph.policy().bucketsPerEu());
        return new View(new ScannerDetail(Kind.RECIPE, target, price, copyable, copyEu, maker(server, route.rule().id()),
            route.rule().outputCount(), route.rule().eu(), euCost, route.rule().overhead() - euCost, List.copyOf(rows)), List.copyOf(keys));
    }

    /** What forbids to copy an item, or null. */
    public static @Nullable Kind forbidden(UuPricing.Graph graph, ItemStack item) {
        return UuNeverReplicated.holdsFluid(item) ? Kind.HOLDS_FLUID : UuNeverReplicated.test(item) ? Kind.NEVER
            : graph.policy().excluded(item.getItem()) ? Kind.EXCLUDED : graph.denied().contains(UuKey.of(item.getItem())) ? Kind.DENIED : null;
    }

    /** Why an item cannot be copied. */
    private static View unpriced(MinecraftServer server, UuPricing.Graph graph, UuKey item, Target target) {
        if (target.isFluid()) return none(Kind.NO_RECIPE, target, Component.empty());
        Kind forbidden = forbidden(graph, target.item());
        if (forbidden != null) return none(forbidden, target, Component.empty());
        // the recipe that lacks the fewest
        List<UuKey> missing = null;
        Rule<UuKey> nearest = null;
        for (Rule<UuKey> rule : graph.producers().getOrDefault(item, List.of())) {
            List<UuKey> lacks = new ArrayList<>();
            for (var slot : rule.slots())
                if (slot.stream().noneMatch(choice -> graph.prices().containsKey(choice.consumed()))) lacks.add(slot.getFirst().consumed());
            if (missing == null || lacks.size() < missing.size()) { missing = lacks; nearest = rule; }
        }
        if (missing != null) {
            Map<UuKey, Integer> counts = new LinkedHashMap<>();
            for (UuKey key : missing) counts.merge(key, 1, Integer::sum);
            List<Row> rows = new ArrayList<>();
            counts.forEach((key, count) -> rows.add(new Row(target(key), count, 0, false)));
            return new View(new ScannerDetail(missing.isEmpty() ? Kind.LOOP : Kind.MISSING, target, 0, false, 0,
                maker(server, nearest.id()), nearest.outputCount(), 0, 0, 0, List.copyOf(rows)), List.copyOf(counts.keySet()));
        }
        for (RecipeHolder<?> holder : server.getRecipeManager().getRecipes()) {
            try {
                if (holder.value().getResultItem(server.registryAccess()).is(item.item())) return none(Kind.UNREADABLE, target, maker(holder.value()));
            } catch (RuntimeException ignored) {
                // a special recipe without a fixed result
            }
        }
        return none(Kind.NO_RECIPE, target, Component.empty());
    }

    private static Target target(UuKey key) {
        if (UuRecipes.isFluid(key)) {
            Fluid fluid = UuRecipes.fluidOf(key);
            return new Target(ItemStack.EMPTY, fluid == Fluids.EMPTY ? FluidStack.EMPTY : new FluidStack(fluid, 1000));
        }
        return new Target(UuPricing.form(key), FluidStack.EMPTY);
    }

    private static Component maker(MinecraftServer server, String id) {
        if (id.startsWith(UuRecipes.FILL)) return Component.translatable("gui.mio_icif.scanner.filling");
        if (id.startsWith(UuRecipes.HARDEN)) return Component.translatable("gui.mio_icif.scanner.hardening");
        ResourceLocation name = ResourceLocation.tryParse(id);
        return name == null ? Component.empty() : server.getRecipeManager().byKey(name).map(holder -> maker(holder.value())).orElse(Component.empty());
    }

    /** The machine of a recipe, as the recipe viewers name it; the recipe type of another mod. */
    private static Component maker(Recipe<?> recipe) {
        RecipeType<?> type = recipe.getType();
        String block = type == RecipeType.CRAFTING ? "crafting_table" : type == RecipeType.SMELTING ? "furnace" : type == RecipeType.BLASTING ? "blast_furnace"
            : type == RecipeType.SMOKING ? "smoker" : type == RecipeType.CAMPFIRE_COOKING ? "campfire" : type == RecipeType.STONECUTTING ? "stonecutter"
            : type == RecipeType.SMITHING ? "smithing_table" : null;
        if (block != null) return Component.translatable("block.minecraft." + block);
        ResourceLocation id = BuiltInRegistries.RECIPE_TYPE.getKey(type);
        if (id == null) return Component.empty();
        return Component.translatableWithFallback("jei." + id.getNamespace() + "." + id.getPath().replace("metal_former_", ""), id.toString());
    }
}
