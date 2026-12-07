package com.miophas.singularity_iteration.common.recipe.washer;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;

import java.util.Optional;

/**
 * Serializer for ore washer recipes.
 * It serializes and deserializes ore washer recipes.
 * It supports multiple outputs (3 output slots).
 */
@SuppressWarnings("null")
public class mio_icif_WasherRecipeSerializer {

    // 默认处理时间
    public static final int DEFAULT_PROCESSING_TIME = 200;
    // 默认每tick能量消
public static final int DEFAULT_ENERGY_PER_TICK = 10;
    // 默认消耗水量（mb
public static final int DEFAULT_WATER_AMOUNT = 200;
    // 默认输出数量
    public static final int DEFAULT_RESULT_COUNT = 1;

    // Codec 用于 JSON 序列
public static final MapCodec<mio_icif_WasherRecipe> CODEC = RecordCodecBuilder.mapCodec(instance ->
        instance.group(
            Codec.STRING.optionalFieldOf("group", "").forGetter(mio_icif_WasherRecipe::group),
            Ingredient.CODEC.fieldOf("ingredient").forGetter(mio_icif_WasherRecipe::getIngredient),
            // Primary output
        ItemStackTemplate.CODEC.fieldOf("primaryResult").forGetter(mio_icif_WasherRecipe::primaryResultTemplate),
            Codec.INT.optionalFieldOf("primaryCount", DEFAULT_RESULT_COUNT).forGetter(mio_icif_WasherRecipe::getPrimaryCount),
            // Secondary output
            ItemStackTemplate.CODEC.optionalFieldOf("secondaryResult").forGetter(mio_icif_WasherRecipe::secondaryResultTemplate),
            Codec.INT.optionalFieldOf("secondaryCount", 0).forGetter(mio_icif_WasherRecipe::getSecondaryCount),
            // Tertiary output
            ItemStackTemplate.CODEC.optionalFieldOf("tertiaryResult").forGetter(mio_icif_WasherRecipe::tertiaryResultTemplate),
            Codec.INT.optionalFieldOf("tertiaryCount", 0).forGetter(mio_icif_WasherRecipe::getTertiaryCount),
            // Other parameters
            // 0.1.11.117: absent is -1 (the washer then runs its stock 400 t at 16 EU/t)
            Codec.INT.optionalFieldOf("processingtime", -1).forGetter(mio_icif_WasherRecipe::getProcessingTimeRaw),
            Codec.INT.optionalFieldOf("energypertick", -1).forGetter(mio_icif_WasherRecipe::getEnergyPerTickRaw),
            Codec.INT.optionalFieldOf("wateramount", DEFAULT_WATER_AMOUNT).forGetter(mio_icif_WasherRecipe::getWaterAmount)
        ).apply(instance, mio_icif_WasherRecipe::new)
    );

    // StreamCodec 用于网络同步
    public static final StreamCodec<RegistryFriendlyByteBuf, mio_icif_WasherRecipe> STREAM_CODEC = StreamCodec.of(
        mio_icif_WasherRecipeSerializer::toNetwork,
        mio_icif_WasherRecipeSerializer::fromNetwork
    );

    private static final StreamCodec<RegistryFriendlyByteBuf, Optional<ItemStackTemplate>> OPTIONAL_ITEM_STREAM_CODEC =
            ByteBufCodecs.optional(ItemStackTemplate.STREAM_CODEC);

    public static RecipeSerializer<mio_icif_WasherRecipe> create() {
        return new RecipeSerializer<>(CODEC, STREAM_CODEC);
    }

    /**
 * 从网络冲区读取配方
     */
    private static mio_icif_WasherRecipe fromNetwork(RegistryFriendlyByteBuf buffer) {
        String group = buffer.readUtf();
        Ingredient ingredient = Ingredient.CONTENTS_STREAM_CODEC.decode(buffer);
        // Primary output
    ItemStackTemplate primaryResult = ItemStackTemplate.STREAM_CODEC.decode(buffer);
        int primaryCount = buffer.readVarInt();
        // Secondary output
        Optional<ItemStackTemplate> secondaryResult = OPTIONAL_ITEM_STREAM_CODEC.decode(buffer);
        int secondaryCount = buffer.readVarInt();
        // Tertiary output
        Optional<ItemStackTemplate> tertiaryResult = OPTIONAL_ITEM_STREAM_CODEC.decode(buffer);
        int tertiaryCount = buffer.readVarInt();
        // Other parameters
        int processingTime = buffer.readVarInt() - 1;   // 0.1.11.117: -1 (none) travels as 0
        int energyPerTick = buffer.readVarInt() - 1;
        int waterAmount = buffer.readVarInt();
        
        return new mio_icif_WasherRecipe(group, ingredient, 
            primaryResult, primaryCount,
            secondaryResult, secondaryCount,
            tertiaryResult, tertiaryCount,
            processingTime, energyPerTick, waterAmount);
    }

    /**
 * 写入配方到网络冲区
     */
    private static void toNetwork(RegistryFriendlyByteBuf buffer, mio_icif_WasherRecipe recipe) {
        buffer.writeUtf(recipe.getGroup());
        Ingredient.CONTENTS_STREAM_CODEC.encode(buffer, recipe.getIngredient());
        // Primary output
    ItemStackTemplate.STREAM_CODEC.encode(buffer, recipe.primaryResultTemplate());
        buffer.writeVarInt(recipe.getPrimaryCount());
        // Secondary output
        OPTIONAL_ITEM_STREAM_CODEC.encode(buffer, recipe.secondaryResultTemplate());
        buffer.writeVarInt(recipe.getSecondaryCount());
        // Tertiary output
        OPTIONAL_ITEM_STREAM_CODEC.encode(buffer, recipe.tertiaryResultTemplate());
        buffer.writeVarInt(recipe.getTertiaryCount());
        // Other parameters
        buffer.writeVarInt(recipe.getProcessingTimeRaw() + 1);
        buffer.writeVarInt(recipe.getEnergyPerTickRaw() + 1);
        buffer.writeVarInt(recipe.getWaterAmount());
    }
}


