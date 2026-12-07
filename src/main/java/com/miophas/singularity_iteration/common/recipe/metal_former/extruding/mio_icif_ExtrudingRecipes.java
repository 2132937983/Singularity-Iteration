package com.miophas.singularity_iteration.common.recipe.metal_former.extruding;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@SuppressWarnings("null")
public class mio_icif_ExtrudingRecipes {

    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES =
        DeferredRegister.create(BuiltInRegistries.RECIPE_TYPE, Singularity_Iteration.MOD_ID);

    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
        DeferredRegister.create(BuiltInRegistries.RECIPE_SERIALIZER, Singularity_Iteration.MOD_ID);

    public static final DeferredHolder<RecipeType<?>, RecipeType<mio_icif_ExtrudingRecipe>> EXTRUDING_TYPE =
        RECIPE_TYPES.register("metal_former_extruding", () -> new RecipeType<mio_icif_ExtrudingRecipe>() {
            @Override
            public String toString() {
                return "metal_former_extruding";
            }
        });

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<mio_icif_ExtrudingRecipe>> EXTRUDING_SERIALIZER =
        RECIPE_SERIALIZERS.register("metal_former_extruding", mio_icif_ExtrudingRecipeSerializer::create);

    public static void register(IEventBus eventBus) {
        RECIPE_TYPES.register(eventBus);
        RECIPE_SERIALIZERS.register(eventBus);
    }
}


