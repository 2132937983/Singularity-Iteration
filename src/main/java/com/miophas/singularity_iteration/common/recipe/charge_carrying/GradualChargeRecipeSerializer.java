package com.miophas.singularity_iteration.common.recipe.charge_carrying;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;

public class GradualChargeRecipeSerializer {

    public static final MapCodec<GradualChargeRecipe> CODEC = RecordCodecBuilder.mapCodec(instance ->
        instance.group(
            Codec.STRING.optionalFieldOf("group", "").forGetter(GradualChargeRecipe::group),
            ItemStackTemplate.CODEC.fieldOf("target").forGetter(r -> new ItemStackTemplate(r.getTargetItem())),
            Ingredient.CODEC.fieldOf("charge_material").forGetter(GradualChargeRecipe::getChargeMaterial),
            Codec.LONG.fieldOf("charge_per_material").forGetter(GradualChargeRecipe::getChargePerMaterial)
        ).apply(instance, (group, target, chargeMaterial, chargePerMaterial) ->
            new GradualChargeRecipe(group, target.item().value(), chargeMaterial, chargePerMaterial))
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, GradualChargeRecipe> STREAM_CODEC = StreamCodec.of(
        GradualChargeRecipeSerializer::toNetwork,
        GradualChargeRecipeSerializer::fromNetwork
    );

    public static RecipeSerializer<GradualChargeRecipe> create() {
        return new RecipeSerializer<>(CODEC, STREAM_CODEC);
    }

    private static GradualChargeRecipe fromNetwork(RegistryFriendlyByteBuf buffer) {
        String group = buffer.readUtf();
        ItemStackTemplate target = ItemStackTemplate.STREAM_CODEC.decode(buffer);
        Ingredient chargeMaterial = Ingredient.CONTENTS_STREAM_CODEC.decode(buffer);
        long chargePerMaterial = buffer.readLong();
        return new GradualChargeRecipe(group, target.item().value(), chargeMaterial, chargePerMaterial);
    }

    private static void toNetwork(RegistryFriendlyByteBuf buffer, GradualChargeRecipe recipe) {
        buffer.writeUtf(recipe.group());
        ItemStackTemplate.STREAM_CODEC.encode(buffer, new ItemStackTemplate(recipe.getTargetItem()));
        Ingredient.CONTENTS_STREAM_CODEC.encode(buffer, recipe.getChargeMaterial());
        buffer.writeLong(recipe.getChargePerMaterial());
    }
}