package com.miophas.singularity_iteration.common.recipe.canner.mix;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.neoforge.fluids.FluidStackTemplate;

/**
 * 混合模式配方序列化器
 */
@SuppressWarnings("null")
public class MixRecipeSerializer {

    public static final int DEFAULT_PROCESSING_TIME = 300;
    public static final int DEFAULT_ENERGY_PER_TICK = 15;

    public static final MapCodec<MixRecipe> CODEC = RecordCodecBuilder.mapCodec(instance ->
        instance.group(
            Codec.STRING.optionalFieldOf("group", "").forGetter(MixRecipe::group),
            FluidStackTemplate.CODEC.fieldOf("input_fluid").forGetter(MixRecipe::inputFluidTemplate),
            Ingredient.CODEC.fieldOf("material").forGetter(MixRecipe::getMaterialIngredient),
            Codec.INT.optionalFieldOf("material_count", 1).forGetter(MixRecipe::getMaterialCount),
            FluidStackTemplate.CODEC.fieldOf("result_fluid").forGetter(MixRecipe::resultFluidTemplate),
            ItemStackTemplate.CODEC.fieldOf("result_cell").forGetter(MixRecipe::resultCellTemplate),
            Codec.INT.optionalFieldOf("processingtime", DEFAULT_PROCESSING_TIME).forGetter(MixRecipe::getProcessingTime),
            Codec.INT.optionalFieldOf("energypertick", DEFAULT_ENERGY_PER_TICK).forGetter(MixRecipe::getEnergyPerTick)
        ).apply(instance, MixRecipe::new)
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, MixRecipe> STREAM_CODEC = StreamCodec.of(
        MixRecipeSerializer::toNetwork,
        MixRecipeSerializer::fromNetwork
    );

    public static RecipeSerializer<MixRecipe> create() {
        return new RecipeSerializer<>(CODEC, STREAM_CODEC);
    }

    private static MixRecipe fromNetwork(RegistryFriendlyByteBuf buffer) {
        String group = buffer.readUtf();
        FluidStackTemplate inputFluid = FluidStackTemplate.STREAM_CODEC.decode(buffer);
        Ingredient materialIngredient = Ingredient.CONTENTS_STREAM_CODEC.decode(buffer);
        int materialCount = buffer.readVarInt();
        FluidStackTemplate resultFluid = FluidStackTemplate.STREAM_CODEC.decode(buffer);
        ItemStackTemplate resultCell = ItemStackTemplate.STREAM_CODEC.decode(buffer);
        int processingTime = buffer.readVarInt();
        int energyPerTick = buffer.readVarInt();
        return new MixRecipe(group, inputFluid, materialIngredient, materialCount, resultFluid, resultCell, processingTime, energyPerTick);
    }

    private static void toNetwork(RegistryFriendlyByteBuf buffer, MixRecipe recipe) {
        buffer.writeUtf(recipe.getGroup());
        FluidStackTemplate.STREAM_CODEC.encode(buffer, recipe.inputFluidTemplate());
        Ingredient.CONTENTS_STREAM_CODEC.encode(buffer, recipe.getMaterialIngredient());
        buffer.writeVarInt(recipe.getMaterialCount());
        FluidStackTemplate.STREAM_CODEC.encode(buffer, recipe.resultFluidTemplate());
        ItemStackTemplate.STREAM_CODEC.encode(buffer, recipe.resultCellTemplate());
        buffer.writeVarInt(recipe.getProcessingTime());
        buffer.writeVarInt(recipe.getEnergyPerTick());
    }
}


