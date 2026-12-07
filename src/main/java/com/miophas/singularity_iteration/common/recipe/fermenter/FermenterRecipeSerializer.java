package com.miophas.singularity_iteration.common.recipe.fermenter;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.neoforge.fluids.FluidStackTemplate;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

/** JSON and network form of {@link FermenterRecipe}. */
public class FermenterRecipeSerializer {

    public static final MapCodec<FermenterRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
        Codec.STRING.optionalFieldOf("group", "").forGetter(FermenterRecipe::group),
        SizedFluidIngredient.CODEC.fieldOf("input").forGetter(FermenterRecipe::getInput),
        ExtraCodecs.POSITIVE_INT.fieldOf("heat").forGetter(FermenterRecipe::getHeat),
        FluidStackTemplate.CODEC.fieldOf("output").forGetter(FermenterRecipe::outputTemplate),
        ExtraCodecs.optionalEmptyMap(ItemStackTemplate.CODEC).optionalFieldOf("byproduct", Optional.empty())
            .forGetter(FermenterRecipe::byproductTemplate),
        ExtraCodecs.POSITIVE_INT.optionalFieldOf("byproduct_interval", FermenterRecipe.DEFAULT_BYPRODUCT_INTERVAL)
            .forGetter(FermenterRecipe::getByproductInterval)
    ).apply(instance, FermenterRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, FermenterRecipe> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.STRING_UTF8, FermenterRecipe::group,
        SizedFluidIngredient.STREAM_CODEC, FermenterRecipe::getInput,
        ByteBufCodecs.VAR_INT, FermenterRecipe::getHeat,
        FluidStackTemplate.STREAM_CODEC, FermenterRecipe::outputTemplate,
        ByteBufCodecs.optional(ItemStackTemplate.STREAM_CODEC), FermenterRecipe::byproductTemplate,
        ByteBufCodecs.VAR_INT, FermenterRecipe::getByproductInterval,
        FermenterRecipe::new);

    public static RecipeSerializer<FermenterRecipe> create() {
        return new RecipeSerializer<>(CODEC, STREAM_CODEC);
    }
}
