package com.miophas.singularity_iteration.common.recipe.charge_carrying;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipePattern;

public class ChargeCarryingRecipeSerializer {

    public static final MapCodec<ChargeCarryingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance ->
        instance.group(
            Codec.STRING.optionalFieldOf("group", "").forGetter(ChargeCarryingRecipe::group),
            ShapedRecipePattern.MAP_CODEC.forGetter(ChargeCarryingRecipe::getPattern),
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(ChargeCarryingRecipe::resultTemplate),
            Codec.BOOL.optionalFieldOf("transfer_charge", true).forGetter(ChargeCarryingRecipe::shouldTransferCharge),
            Codec.BOOL.optionalFieldOf("carry_contents", false).forGetter(ChargeCarryingRecipe::shouldCarryContents)   // 0.1.11.170
        ).apply(instance, ChargeCarryingRecipe::new)
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, ChargeCarryingRecipe> STREAM_CODEC = StreamCodec.of(
        ChargeCarryingRecipeSerializer::toNetwork,
        ChargeCarryingRecipeSerializer::fromNetwork
    );

    public static RecipeSerializer<ChargeCarryingRecipe> create() {
        return new RecipeSerializer<>(CODEC, STREAM_CODEC);
    }

    private static ChargeCarryingRecipe fromNetwork(RegistryFriendlyByteBuf buffer) {
        String group = buffer.readUtf();
        ShapedRecipePattern pattern = ShapedRecipePattern.STREAM_CODEC.decode(buffer);
        ItemStackTemplate result = ItemStackTemplate.STREAM_CODEC.decode(buffer);
        boolean transferCharge = buffer.readBoolean();
        boolean carryContents = buffer.readBoolean();
        return new ChargeCarryingRecipe(group, pattern, result, transferCharge, carryContents);
    }

    private static void toNetwork(RegistryFriendlyByteBuf buffer, ChargeCarryingRecipe recipe) {
        buffer.writeUtf(recipe.group());
        ShapedRecipePattern.STREAM_CODEC.encode(buffer, recipe.getPattern());
        ItemStackTemplate.STREAM_CODEC.encode(buffer, recipe.resultTemplate());
        buffer.writeBoolean(recipe.shouldTransferCharge());
        buffer.writeBoolean(recipe.shouldCarryContents());
    }
}