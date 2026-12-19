package com.miophas.singularity_iteration.common.recipe;

import java.util.stream.Stream;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.recipe.blast_furnace.mio_icif_BlastFurnaceRecipe;
import com.miophas.singularity_iteration.common.recipe.blast_furnace.mio_icif_BlastFurnaceRecipeSerializer;
import com.miophas.singularity_iteration.common.recipe.canner.canning.CanningRecipe;
import com.miophas.singularity_iteration.common.recipe.canner.canning.CanningRecipeSerializer;
import com.miophas.singularity_iteration.common.recipe.canner.canning.DynamicCanningRecipe;
import com.miophas.singularity_iteration.common.recipe.canner.canning.DynamicCanningRecipeSerializer;
import com.miophas.singularity_iteration.common.recipe.canner.mix.MixRecipe;
import com.miophas.singularity_iteration.common.recipe.canner.mix.MixRecipeSerializer;
import com.miophas.singularity_iteration.common.recipe.charge_carrying.ChargeCarryingRecipe;
import com.miophas.singularity_iteration.common.recipe.charge_carrying.ChargeCarryingRecipeSerializer;
import com.miophas.singularity_iteration.common.recipe.charge_carrying.ChargeCarryingShapelessRecipe;
import com.miophas.singularity_iteration.common.recipe.charge_carrying.ChargeCarryingShapelessRecipeSerializer;
import com.miophas.singularity_iteration.common.recipe.charge_carrying.GradualChargeRecipe;
import com.miophas.singularity_iteration.common.recipe.charge_carrying.GradualChargeRecipeSerializer;
import com.miophas.singularity_iteration.common.recipe.fermenter.FermenterRecipe;
import com.miophas.singularity_iteration.common.recipe.fermenter.FermenterRecipeSerializer;
import com.miophas.singularity_iteration.common.recipe.fluid_refining.FluidRefiningRecipe;
import com.miophas.singularity_iteration.common.recipe.fluid_refining.FluidRefiningRecipeSerializer;
import com.miophas.singularity_iteration.common.recipe.generic.FusionReactorRecipe;
import com.miophas.singularity_iteration.common.recipe.generic.MassFabricatorRecipe;
import com.miophas.singularity_iteration.common.recipe.molecular_transformer.mio_icif_MolecularTransformerRecipe;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 配方注册器：本模组的全部配方类型和序列化器都在这里注册。
 * 只有一个物品输入的配方在 {@link ItemRecipes} 里，每种一行；这里是其余有自己配方类的种类。
 */
public final class mio_icif_ModRecipes {
    private mio_icif_ModRecipes() {}

    private static final DeferredRegister<RecipeType<?>> TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, Singularity_Iteration.MOD_ID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, Singularity_Iteration.MOD_ID);

    /** A recipe type and its serializer, under one id. */
    public record Entry<R extends Recipe<?>>(DeferredHolder<RecipeType<?>, RecipeType<R>> typeHolder,
                                             DeferredHolder<RecipeSerializer<?>, ? extends RecipeSerializer<R>> serializerHolder) {
        public RecipeType<R> type() { return typeHolder.get(); }
        public RecipeSerializer<R> serializer() { return serializerHolder.get(); }
    }

    private static <R extends Recipe<?>> Entry<R> entry(String id, Supplier<? extends RecipeSerializer<R>> serializer) {
        return new Entry<>(TYPES.register(id, name -> RecipeType.simple(name)), SERIALIZERS.register(id, serializer));
    }

    public static final Entry<CanningRecipe> CANNING = entry("canning", CanningRecipeSerializer::new);
    public static final Entry<DynamicCanningRecipe> DYNAMIC_CANNING = entry("dynamic_canning", DynamicCanningRecipeSerializer::new);
    public static final Entry<MixRecipe> MIX = entry("mix", MixRecipeSerializer::new);
    public static final Entry<mio_icif_BlastFurnaceRecipe> BLAST_FURNACE = entry("blast_furnace", mio_icif_BlastFurnaceRecipeSerializer::new);
    public static final Entry<mio_icif_MolecularTransformerRecipe> MOLECULAR_TRANSFORMER =
        entry("molecular_transformer", mio_icif_MolecularTransformerRecipe.Serializer::new);
    public static final Entry<FluidRefiningRecipe> FLUID_REFINING = entry("fluid_refining", FluidRefiningRecipeSerializer::new);
    public static final Entry<FermenterRecipe> FERMENTER = entry("fermenter", FermenterRecipeSerializer::new);
    /** Items that raise the Mass Fabricator's yield. */
    public static final Entry<MassFabricatorRecipe> MASS_FABRICATOR = entry("mass_fabricator", MassFabricatorRecipe.Serializer::new);
    public static final Entry<FusionReactorRecipe> FUSION_REACTOR = entry("fusion_reactor", FusionReactorRecipe.Serializer::new);
    public static final Entry<mio_icif_CondensatorRepairRecipe> CONDENSATOR_REPAIR =
        entry("condensator_repair", mio_icif_CondensatorRepairRecipeSerializer::new);
    /** Crafting that keeps the charge of the electric items put in. */
    public static final Entry<ChargeCarryingRecipe> CHARGE_CARRYING = entry("charge_carrying", ChargeCarryingRecipeSerializer::new);
    public static final Entry<ChargeCarryingShapelessRecipe> CHARGE_CARRYING_SHAPELESS =
        entry("charge_carrying_shapeless", ChargeCarryingShapelessRecipeSerializer::new);
    public static final Entry<GradualChargeRecipe> GRADUAL_CHARGE = entry("gradual_charge", GradualChargeRecipeSerializer::new);

    /** Every recipe type of the mod. */
    public static Stream<RecipeType<?>> types() { return TYPES.getEntries().stream().map(DeferredHolder::get); }

    public static void register(IEventBus eventBus) {
        for (ItemRecipeKind<?> kind : ItemRecipes.ALL) {
            TYPES.register(kind.id().getPath(), kind::type);
            SERIALIZERS.register(kind.id().getPath(), () -> kind);
        }
        TYPES.register(eventBus);
        SERIALIZERS.register(eventBus);
    }
}
