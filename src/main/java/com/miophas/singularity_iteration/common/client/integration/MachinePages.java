// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.integration;

import com.miophas.singularity_iteration.common.client.integration.MachineRecipeViews.ItemMachine;
import com.miophas.singularity_iteration.common.client.integration.MachineRecipeViews.Separation;
import com.miophas.singularity_iteration.common.recipe.ItemRecipe;
import com.miophas.singularity_iteration.common.recipe.ItemRecipeKind;
import com.miophas.singularity_iteration.common.recipe.ItemRecipes;
import com.miophas.singularity_iteration.common.recipe.SeparationRecipe;
import com.miophas.singularity_iteration.common.recipe.block_cutter.BlockCutterRecipe;
import com.miophas.singularity_iteration.common.recipe.mio_icif_ModRecipes;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.ItemLike;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.413: the recipe pages of the processing machines, one entry each; JEI and EMI both build their category, machines and
 * recipes from this list (each had its own copy of all three). What a page shows comes from {@link MachineRecipeViews}.
 * Like it, this references neither viewer.
 */
public final class MachinePages {
    private MachinePages() {}

    /** @param id the page's id in both viewers; its title is {@code jei.mio_icif.<id>} */
    public sealed interface Page<R extends Recipe<?>> {
        String id();
        /** The machines that run it; the first is the page's icon. */
        List<Supplier<? extends ItemLike>> machines();
        BiFunction<RecipeManager, HolderLookup.Provider, List<RecipeHolder<R>>> recipes();

        default ItemLike icon() { return machines().getFirst().get(); }
        default String title() { return "jei.mio_icif." + id(); }
    }

    /** One item in, one item out. {@code lines} is the number of text lines under the slots. */
    public record ItemPage<R extends Recipe<?>>(String id, int lines, Function<R, ItemMachine> view,
            BiFunction<RecipeManager, HolderLookup.@Nullable Provider, List<RecipeHolder<R>>> recipes,
            List<Supplier<? extends ItemLike>> machines) implements Page<R> {}

    /** One item in, up to three out, with the places (x) of the input, the water (unused without water), the arrow and the results. */
    public record SeparationPage(String id, int inX, int waterX, int arrowX, int outX, Function<SeparationRecipe, Separation> view,
            BiFunction<RecipeManager, HolderLookup.@Nullable Provider, List<RecipeHolder<SeparationRecipe>>> recipes,
            List<Supplier<? extends ItemLike>> machines) implements Page<SeparationRecipe> {}

    private static <R extends ItemRecipe> BiFunction<RecipeManager, HolderLookup.Provider, List<RecipeHolder<R>>> all(ItemRecipeKind<R> kind) {
        return (manager, registries) -> manager.getAllRecipesFor(kind.type());
    }

    private static ItemPage<ItemRecipe> former(String mode, ItemRecipeKind<ItemRecipe> kind) {
        return new ItemPage<>(mode, 1, MachineRecipeViews::metalFormer, all(kind),
            List.of(mio_icif_blocks.METAL_FORMER, mio_icif_blocks.METAL_FORMER_ADVANCED));
    }

    public static final List<Page<?>> ALL = List.of(
        new ItemPage<>("powder", 1, MachineRecipeViews::powder, all(ItemRecipes.POWDER),
            List.of(mio_icif_blocks.POWDER_ELC, mio_icif_blocks.POWDER_ADVANCED_ELC)),
        new SeparationPage("washer", 13, 31, 55, 85, MachineRecipeViews::washer, all(ItemRecipes.WASHER), List.of(mio_icif_blocks.WASHER_ELC)),
        new SeparationPage("centrifuge", 20, 0, 44, 76, MachineRecipeViews::centrifuge, all(ItemRecipes.CENTRIFUGE),
            List.of(mio_icif_blocks.CENTRIFUGE_ELC)),
        new ItemPage<>("extractor", 1, MachineRecipeViews::extractor, all(ItemRecipes.EXTRACTOR), List.of(mio_icif_blocks.EXTRACTOR_ELC)),
        new ItemPage<>("compressor", 1, MachineRecipeViews::compressor, all(ItemRecipes.COMPRESSOR),
            List.of(mio_icif_blocks.COMPRESSOR_ELC, mio_icif_blocks.COMPRESSOR_ADVANCED_ELC)),
        // 0.1.10.29: the wood recipe is shown once per planks recipe (spruce logs -> spruce planks ...)
        new ItemPage<>("block_cutter", 2, MachineRecipeViews::blockCutter, BlockCutterRecipe::displays, List.of(mio_icif_blocks.BLOCK_CUTTER)),
        former("rolling", ItemRecipes.ROLLING), former("cutting", ItemRecipes.CUTTING), former("extruding", ItemRecipes.EXTRUDING),
        new ItemPage<>("molecular_transformer", 1, MachineRecipeViews::molecularTransformer,
            (manager, registries) -> manager.getAllRecipesFor(mio_icif_ModRecipes.MOLECULAR_TRANSFORMER.type()),
            List.of(mio_icif_blocks.MOLECULAR_TRANSFORMER)),
        new ItemPage<>("neutron_polymerizer", 2, MachineRecipeViews::neutronPolymerizer, all(ItemRecipes.NEUTRON_POLYMERIZER),
            List.of(mio_icif_blocks.NEUTRON_POLYMERIZER)));
}
