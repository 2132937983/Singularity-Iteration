package com.miophas.singularity_iteration.common.recipe.fermenter;

import com.miophas.singularity_iteration.common.recipe.mio_icif_ModRecipes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The fermenter recipe type ({@code data/<namespace>/recipe/...json} with {@code "type": "mio_icif:fermenter"})
 * and the lookups the fermenter uses. As in IC2, a fluid has one fermenter recipe: the first that takes it.
 */
public final class FermenterRecipes {
    private FermenterRecipes() {}

    public static List<RecipeHolder<FermenterRecipe>> all(@Nullable Level level) {
        return level == null ? List.of() : level.getRecipeManager().getAllRecipesFor(mio_icif_ModRecipes.FERMENTER.type());
    }

    /** The recipe that ferments {@code fluid}, or null. */
    @Nullable
    public static RecipeHolder<FermenterRecipe> find(@Nullable Level level, @Nullable Fluid fluid) {
        if (fluid == null) return null;
        for (RecipeHolder<FermenterRecipe> holder : all(level)) {
            if (holder.value().accepts(fluid)) return holder;
        }
        return null;
    }

    /** Whether any recipe ferments {@code fluid} (the input tank's filter). */
    public static boolean accepts(@Nullable Level level, @Nullable Fluid fluid) {
        return find(level, fluid) != null;
    }

    /** Whether any recipe gives {@code fluid} (the output tank's filter). */
    public static boolean isOutput(@Nullable Level level, @Nullable Fluid fluid) {
        if (fluid == null) return false;
        for (RecipeHolder<FermenterRecipe> holder : all(level)) {
            if (holder.value().getOutput().getFluid() == fluid) return true;
        }
        return false;
    }

    /** The recipe with this id if it is still loaded (a datapack reload replaces the holders). */
    @Nullable
    public static RecipeHolder<FermenterRecipe> byId(@Nullable Level level, @Nullable ResourceLocation id) {
        if (level == null || id == null) return null;
        var holder = level.getRecipeManager().byKey(id).orElse(null);
        return holder != null && holder.value() instanceof FermenterRecipe ? cast(holder) : null;
    }

    @SuppressWarnings("unchecked")
    private static RecipeHolder<FermenterRecipe> cast(RecipeHolder<?> holder) {
        return (RecipeHolder<FermenterRecipe>) holder;
    }
}
