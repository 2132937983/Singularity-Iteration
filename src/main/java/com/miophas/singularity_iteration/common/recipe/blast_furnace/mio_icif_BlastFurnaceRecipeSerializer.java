package com.miophas.singularity_iteration.common.recipe.blast_furnace;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;

/**
 * 高炉配方列化器
 * 用于序列化和反序列化高配方
 */
@SuppressWarnings("null")
public class mio_icif_BlastFurnaceRecipeSerializer {

    // 默认值
public static final int DEFAULT_DURATION = 2400;
public static final int DEFAULT_AIR_COST = 1;
public static final int DEFAULT_INGREDIENT_COUNT = 1;

    // Codec 用于 JSON 序列化
public static final MapCodec<mio_icif_BlastFurnaceRecipe> CODEC = RecordCodecBuilder.mapCodec(instance ->
        instance.group(
            Codec.STRING.optionalFieldOf("group", "").forGetter(mio_icif_BlastFurnaceRecipe::group),
            Ingredient.CODEC.fieldOf("ingredient").forGetter(mio_icif_BlastFurnaceRecipe::getIngredient),
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(mio_icif_BlastFurnaceRecipe::resultTemplate),
            ItemStackTemplate.CODEC.fieldOf("secondary_result").forGetter(mio_icif_BlastFurnaceRecipe::secondaryResultTemplate),
            Codec.INT.optionalFieldOf("duration", DEFAULT_DURATION).forGetter(mio_icif_BlastFurnaceRecipe::getDuration),
            Codec.INT.optionalFieldOf("air_cost", DEFAULT_AIR_COST).forGetter(mio_icif_BlastFurnaceRecipe::getAirCostPerTick),
            Codec.INT.optionalFieldOf("count", DEFAULT_INGREDIENT_COUNT).forGetter(mio_icif_BlastFurnaceRecipe::getIngredientCount)
        ).apply(instance, mio_icif_BlastFurnaceRecipe::new)
    );

    // StreamCodec 用于网络同步
    public static final StreamCodec<RegistryFriendlyByteBuf, mio_icif_BlastFurnaceRecipe> STREAM_CODEC = StreamCodec.of(
        mio_icif_BlastFurnaceRecipeSerializer::toNetwork,
        mio_icif_BlastFurnaceRecipeSerializer::fromNetwork
    );

    public static RecipeSerializer<mio_icif_BlastFurnaceRecipe> create() {
        return new RecipeSerializer<>(CODEC, STREAM_CODEC);
    }

    private static mio_icif_BlastFurnaceRecipe fromNetwork(RegistryFriendlyByteBuf buffer) {
        String group = buffer.readUtf();
        Ingredient ingredient = Ingredient.CONTENTS_STREAM_CODEC.decode(buffer);
        ItemStackTemplate result = ItemStackTemplate.STREAM_CODEC.decode(buffer);
        ItemStackTemplate secondaryResult = ItemStackTemplate.STREAM_CODEC.decode(buffer);
        int duration = buffer.readVarInt();
        int airCost = buffer.readVarInt();
        int ingredientCount = buffer.readVarInt();
        return new mio_icif_BlastFurnaceRecipe(group, ingredient, result, secondaryResult, duration, airCost, ingredientCount);
    }

    private static void toNetwork(RegistryFriendlyByteBuf buffer, mio_icif_BlastFurnaceRecipe recipe) {
        buffer.writeUtf(recipe.getGroup());
        Ingredient.CONTENTS_STREAM_CODEC.encode(buffer, recipe.getIngredient());
        ItemStackTemplate.STREAM_CODEC.encode(buffer, recipe.resultTemplate());
        ItemStackTemplate.STREAM_CODEC.encode(buffer, recipe.secondaryResultTemplate());
        buffer.writeVarInt(recipe.getDuration());
        buffer.writeVarInt(recipe.getAirCostPerTick());
        buffer.writeVarInt(recipe.getIngredientCount());
    }
}