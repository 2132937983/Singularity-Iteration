package com.miophas.singularity_iteration.common.recipe.canner.canning;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;

/**
 * 装罐模式配方序列化器
 */
@SuppressWarnings("null")
public class CanningRecipeSerializer {

    public static final int DEFAULT_PROCESSING_TIME = 200;
    public static final int DEFAULT_ENERGY_PER_TICK = 10;

    public static final MapCodec<CanningRecipe> CODEC = RecordCodecBuilder.mapCodec(instance ->
        instance.group(
            Codec.STRING.optionalFieldOf("group", "").forGetter(CanningRecipe::group),
            Ingredient.CODEC.fieldOf("can").forGetter(CanningRecipe::getCanIngredient),
            Ingredient.CODEC.fieldOf("food").forGetter(CanningRecipe::getFoodIngredient),
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(CanningRecipe::resultTemplate),
            Codec.INT.optionalFieldOf("processingtime", DEFAULT_PROCESSING_TIME).forGetter(CanningRecipe::getProcessingTime),
            Codec.INT.optionalFieldOf("energypertick", DEFAULT_ENERGY_PER_TICK).forGetter(CanningRecipe::getEnergyPerTick)
        ).apply(instance, CanningRecipe::new)
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, CanningRecipe> STREAM_CODEC = StreamCodec.of(
        CanningRecipeSerializer::toNetwork,
        CanningRecipeSerializer::fromNetwork
    );

    public static RecipeSerializer<CanningRecipe> create() {
        return new RecipeSerializer<>(CODEC, STREAM_CODEC);
    }

    private static CanningRecipe fromNetwork(RegistryFriendlyByteBuf buffer) {
        String group = buffer.readUtf();
        Ingredient canIngredient = Ingredient.CONTENTS_STREAM_CODEC.decode(buffer);
        Ingredient foodIngredient = Ingredient.CONTENTS_STREAM_CODEC.decode(buffer);
        ItemStackTemplate result = ItemStackTemplate.STREAM_CODEC.decode(buffer);
        int processingTime = buffer.readVarInt();
        int energyPerTick = buffer.readVarInt();
        return new CanningRecipe(group, canIngredient, foodIngredient, result, processingTime, energyPerTick);
    }

    private static void toNetwork(RegistryFriendlyByteBuf buffer, CanningRecipe recipe) {
        buffer.writeUtf(recipe.getGroup());
        Ingredient.CONTENTS_STREAM_CODEC.encode(buffer, recipe.getCanIngredient());
        Ingredient.CONTENTS_STREAM_CODEC.encode(buffer, recipe.getFoodIngredient());
        ItemStackTemplate.STREAM_CODEC.encode(buffer, recipe.resultTemplate());
        buffer.writeVarInt(recipe.getProcessingTime());
        buffer.writeVarInt(recipe.getEnergyPerTick());
    }
}


