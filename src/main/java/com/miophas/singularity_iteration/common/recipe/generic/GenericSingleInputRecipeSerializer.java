package com.miophas.singularity_iteration.common.recipe.generic;

import com.miophas.singularity_iteration.core.prefab.recipe.AbstractSingleInputRecipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.miophas.singularity_iteration.common.recipe.mio_icif_SingleItemRecipeInput;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;

/**
 * 通用单输入配方序列化器。The sixth factory argument is one optional float: {@code "experience"} by
 * default (electric furnace XP), or another field such as the recycler's {@code "chance"}.
 */
public class GenericSingleInputRecipeSerializer {

    private final RecipeFactory factory;
    private final String extraField;
    private final float extraDefault;
    private final java.util.function.Function<AbstractSingleInputRecipe<mio_icif_SingleItemRecipeInput>, Float> extra;

    public GenericSingleInputRecipeSerializer() {
        this(ElectricFurnaceRecipe::new);
    }

    public GenericSingleInputRecipeSerializer(RecipeFactory factory) {
        this(factory, "experience", 0.0f, r -> r instanceof ElectricFurnaceRecipe e ? e.getExperience() : 0.0f);
    }

    /** {@code extraField}: the JSON name of the sixth factory argument; {@code extra} reads it back from a recipe. */
    public GenericSingleInputRecipeSerializer(RecipeFactory factory, String extraField, float extraDefault,
                                              java.util.function.Function<AbstractSingleInputRecipe<mio_icif_SingleItemRecipeInput>, Float> extra) {
        this.factory = factory;
        this.extraField = extraField;
        this.extraDefault = extraDefault;
        this.extra = extra;
    }

    public RecipeSerializer<AbstractSingleInputRecipe<mio_icif_SingleItemRecipeInput>> asSerializer() {
        return new RecipeSerializer<>(codec(), streamCodec());
    }

    private MapCodec<AbstractSingleInputRecipe<mio_icif_SingleItemRecipeInput>> codec() {
        return RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                Codec.STRING.optionalFieldOf("group", "").forGetter(AbstractSingleInputRecipe::group),
                Ingredient.CODEC.fieldOf("ingredient").forGetter(r -> r.getIngredient()),
                ItemStackTemplate.CODEC.fieldOf("result").forGetter(AbstractSingleInputRecipe::getResultTemplate),
                Codec.INT.optionalFieldOf("processingtime", 200).forGetter(r -> r.getProcessingTime()),
                Codec.INT.optionalFieldOf("energyPerTick", 10).forGetter(r -> r.getEnergyPerTick()),
                Codec.FLOAT.optionalFieldOf(extraField, extraDefault).forGetter(extra)
            ).apply(instance, factory::create)
        );
    }

    private StreamCodec<RegistryFriendlyByteBuf, AbstractSingleInputRecipe<mio_icif_SingleItemRecipeInput>> streamCodec() {
        return StreamCodec.of(
            this::toNetwork,
            this::fromNetwork
        );
    }

    private AbstractSingleInputRecipe<mio_icif_SingleItemRecipeInput> fromNetwork(RegistryFriendlyByteBuf buf) {
        String group = buf.readUtf();
        Ingredient ingredient = Ingredient.CONTENTS_STREAM_CODEC.decode(buf);
        ItemStackTemplate result = ItemStackTemplate.STREAM_CODEC.decode(buf);
        int processingTime = buf.readVarInt();
        int energyPerTick = buf.readVarInt();
        float experience = buf.readFloat();
        return factory.create(group, ingredient, result, processingTime, energyPerTick, experience);
    }

    private void toNetwork(RegistryFriendlyByteBuf buf, AbstractSingleInputRecipe<mio_icif_SingleItemRecipeInput> recipe) {
        buf.writeUtf(recipe.getGroup());
        Ingredient.CONTENTS_STREAM_CODEC.encode(buf, recipe.getIngredient());
        ItemStackTemplate.STREAM_CODEC.encode(buf, recipe.getResultTemplate());
        buf.writeVarInt(recipe.getProcessingTime());
        buf.writeVarInt(recipe.getEnergyPerTick());
        buf.writeFloat(extra.apply(recipe));
    }

    @FunctionalInterface
    public interface RecipeFactory {
        AbstractSingleInputRecipe<mio_icif_SingleItemRecipeInput> create(String group, Ingredient ingredient, ItemStackTemplate result, int processingTime, int energyPerTick, float experience);
    }
}
