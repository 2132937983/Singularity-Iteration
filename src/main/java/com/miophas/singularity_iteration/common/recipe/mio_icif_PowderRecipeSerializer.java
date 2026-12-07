package com.miophas.singularity_iteration.common.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;

/**
 * 打粉配方序列化器
 * 用于序列化和反序列化打粉配方
 */
@SuppressWarnings("null")
public class mio_icif_PowderRecipeSerializer {

    // 默认处理时间
    public static final int DEFAULT_PROCESSING_TIME = 200;
    // 默认每tick能量消
public static final int DEFAULT_ENERGY_PER_TICK = 10;
    // 默认输入材料数量
    public static final int DEFAULT_INGREDIENT_COUNT = 1;

    // Codec 用于 JSON 序列
public static final MapCodec<mio_icif_PowderRecipe> CODEC = RecordCodecBuilder.mapCodec(instance ->
        instance.group(
            Codec.STRING.optionalFieldOf("group", "").forGetter(mio_icif_PowderRecipe::group),
            Ingredient.CODEC.fieldOf("ingredient").forGetter(mio_icif_PowderRecipe::getIngredient),
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(mio_icif_PowderRecipe::resultTemplate),
            // 0.1.11.108: absent is -1 (the macerator times the recipe by the material's work index)
            Codec.INT.optionalFieldOf("processingtime", -1).forGetter(mio_icif_PowderRecipe::getProcessingTimeRaw),
            Codec.INT.optionalFieldOf("energypertick", DEFAULT_ENERGY_PER_TICK).forGetter(mio_icif_PowderRecipe::getEnergyPerTick),
            Codec.INT.optionalFieldOf("count", DEFAULT_INGREDIENT_COUNT).forGetter(mio_icif_PowderRecipe::getIngredientCount)
        ).apply(instance, mio_icif_PowderRecipe::new)
    );

    // StreamCodec 用于网络同步
    public static final StreamCodec<RegistryFriendlyByteBuf, mio_icif_PowderRecipe> STREAM_CODEC = StreamCodec.of(
        mio_icif_PowderRecipeSerializer::toNetwork,
        mio_icif_PowderRecipeSerializer::fromNetwork
    );

    public static RecipeSerializer<mio_icif_PowderRecipe> create() {
        return new RecipeSerializer<>(CODEC, STREAM_CODEC);
    }

    /**
 * 从网络冲区读取配方
     */
    private static mio_icif_PowderRecipe fromNetwork(RegistryFriendlyByteBuf buffer) {
        String group = buffer.readUtf();
        Ingredient ingredient = Ingredient.CONTENTS_STREAM_CODEC.decode(buffer);
        ItemStackTemplate result = ItemStackTemplate.STREAM_CODEC.decode(buffer);
        int processingTime = buffer.readVarInt() - 1;
        int energyPerTick = buffer.readVarInt();
        int ingredientCount = buffer.readVarInt();
        return new mio_icif_PowderRecipe(group, ingredient, result, processingTime, energyPerTick, ingredientCount);
    }

    /**
 * 写入配方到网络冲区
     */
    private static void toNetwork(RegistryFriendlyByteBuf buffer, mio_icif_PowderRecipe recipe) {
        buffer.writeUtf(recipe.getGroup());
        Ingredient.CONTENTS_STREAM_CODEC.encode(buffer, recipe.getIngredient());
        ItemStackTemplate.STREAM_CODEC.encode(buffer, recipe.resultTemplate());
        buffer.writeVarInt(recipe.getProcessingTimeRaw() + 1);   // 0.1.11.108: -1 (none) as 0
        buffer.writeVarInt(recipe.getEnergyPerTick());
        buffer.writeVarInt(recipe.getIngredientCount());
    }
}


