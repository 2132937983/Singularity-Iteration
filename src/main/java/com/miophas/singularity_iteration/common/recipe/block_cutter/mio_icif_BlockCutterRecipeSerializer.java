package com.miophas.singularity_iteration.common.recipe.block_cutter;

import com.miophas.singularity_iteration.common.recipe.EnergyPerTickField;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;

/**
 * Block cutter recipe serializer. */
@SuppressWarnings("null")
public class mio_icif_BlockCutterRecipeSerializer implements RecipeSerializer<mio_icif_BlockCutterRecipe> {

    public static final int DEFAULT_PROCESSING_TIME = 450;
    public static final int DEFAULT_ENERGY_PER_TICK = 4;
    public static final int DEFAULT_INGREDIENT_COUNT = 1;
    public static final int DEFAULT_HARDNESS = 2;

    public static final MapCodec<mio_icif_BlockCutterRecipe> CODEC = RecordCodecBuilder.mapCodec(instance ->
        instance.group(
            Codec.STRING.optionalFieldOf("group", "").forGetter(mio_icif_BlockCutterRecipe::getGroup),
            Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(mio_icif_BlockCutterRecipe::getIngredient),
            ItemStack.CODEC.fieldOf("result").forGetter(mio_icif_BlockCutterRecipe::getResult),
            // 0.1.11.115: absent is -1 (the block cutter then runs its own 900 t at 48 EU/t)
            Codec.INT.optionalFieldOf("processingtime", -1).forGetter(mio_icif_BlockCutterRecipe::getProcessingTimeRaw),
            EnergyPerTickField.lower(-1).forGetter(mio_icif_BlockCutterRecipe::getEnergyPerTickRaw),
            Codec.INT.optionalFieldOf("count", DEFAULT_INGREDIENT_COUNT).forGetter(mio_icif_BlockCutterRecipe::getIngredientCount),
            Codec.INT.optionalFieldOf("hardness", DEFAULT_HARDNESS).forGetter(mio_icif_BlockCutterRecipe::getHardness),
            Codec.BOOL.optionalFieldOf("wood", false).forGetter(mio_icif_BlockCutterRecipe::isWood)
        ).apply(instance, mio_icif_BlockCutterRecipe::new)
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, mio_icif_BlockCutterRecipe> STREAM_CODEC = StreamCodec.of(
        mio_icif_BlockCutterRecipeSerializer::toNetwork,
        mio_icif_BlockCutterRecipeSerializer::fromNetwork
    );

    @Override
    public MapCodec<mio_icif_BlockCutterRecipe> codec() {
        return CODEC;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, mio_icif_BlockCutterRecipe> streamCodec() {
        return STREAM_CODEC;
    }

    private static mio_icif_BlockCutterRecipe fromNetwork(RegistryFriendlyByteBuf buffer) {
        String group = buffer.readUtf();
        Ingredient ingredient = Ingredient.CONTENTS_STREAM_CODEC.decode(buffer);
        ItemStack result = ItemStack.STREAM_CODEC.decode(buffer);
        int processingTime = buffer.readVarInt() - 1;   // 0.1.11.115: -1 (none) travels as 0
        int energyPerTick = buffer.readVarInt() - 1;
        int ingredientCount = buffer.readVarInt();
        int hardness = buffer.readVarInt();
        boolean wood = buffer.readBoolean();
        return new mio_icif_BlockCutterRecipe(group, ingredient, result, processingTime, energyPerTick, ingredientCount, hardness, wood);
    }

    private static void toNetwork(RegistryFriendlyByteBuf buffer, mio_icif_BlockCutterRecipe recipe) {
        buffer.writeUtf(recipe.getGroup());
        Ingredient.CONTENTS_STREAM_CODEC.encode(buffer, recipe.getIngredient());
        ItemStack.STREAM_CODEC.encode(buffer, recipe.getResult());
        buffer.writeVarInt(recipe.getProcessingTimeRaw() + 1);
        buffer.writeVarInt(recipe.getEnergyPerTickRaw() + 1);
        buffer.writeVarInt(recipe.getIngredientCount());
        buffer.writeVarInt(recipe.getHardness());
        buffer.writeBoolean(recipe.isWood());
    }
}


