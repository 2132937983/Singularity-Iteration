package com.miophas.singularity_iteration.common.recipe.generic;

import com.miophas.singularity_iteration.common.recipe.EnergyPerTickField;
import com.miophas.singularity_iteration.core.prefab.recipe.AbstractSingleInputRecipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.miophas.singularity_iteration.common.recipe.mio_icif_SingleItemRecipeInput;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import java.util.function.Function;

/**
 * 通用单输入配方序列化器。The sixth factory argument is one optional float: {@code "experience"} by
 * default (electric furnace XP), or another field such as the recycler's {@code "chance"}.
 */
public class GenericSingleInputRecipeSerializer implements RecipeSerializer<AbstractSingleInputRecipe<mio_icif_SingleItemRecipeInput>> {

    private final RecipeFactory factory;
    private final String extraField;
    private final float extraDefault;
    private final Function<AbstractSingleInputRecipe<mio_icif_SingleItemRecipeInput>, Float> extra;

    public GenericSingleInputRecipeSerializer() {
        this(ElectricFurnaceRecipe::new);
    }

    public GenericSingleInputRecipeSerializer(RecipeFactory factory) {
        this(factory, "experience", 0.0f, r -> r instanceof ElectricFurnaceRecipe e ? e.getExperience() : 0.0f);
    }

    /** {@code extraField}: the JSON name of the sixth factory argument; {@code extra} reads it back from a recipe. */
    public GenericSingleInputRecipeSerializer(RecipeFactory factory, String extraField, float extraDefault,
                                              Function<AbstractSingleInputRecipe<mio_icif_SingleItemRecipeInput>, Float> extra) {
        this.factory = factory;
        this.extraField = extraField;
        this.extraDefault = extraDefault;
        this.extra = extra;
    }

    @Override
    public MapCodec<AbstractSingleInputRecipe<mio_icif_SingleItemRecipeInput>> codec() {
        return RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                Codec.STRING.optionalFieldOf("group", "").forGetter(AbstractSingleInputRecipe::getGroup),
                Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(r -> r.getIngredient()),
                ItemStack.CODEC.fieldOf("result").forGetter(r -> r.getResult()),
                Codec.INT.optionalFieldOf("processingtime", 200).forGetter(r -> r.getProcessingTime()),
                EnergyPerTickField.camel(10).forGetter(r -> r.getEnergyPerTick()),
                Codec.FLOAT.optionalFieldOf(extraField, extraDefault).forGetter(extra)
            ).apply(instance, factory::create)
        );
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, AbstractSingleInputRecipe<mio_icif_SingleItemRecipeInput>> streamCodec() {
        return StreamCodec.of(
            this::toNetwork,
            this::fromNetwork
        );
    }

    private AbstractSingleInputRecipe<mio_icif_SingleItemRecipeInput> fromNetwork(RegistryFriendlyByteBuf buf) {
        String group = buf.readUtf();
        Ingredient ingredient = Ingredient.CONTENTS_STREAM_CODEC.decode(buf);
        ItemStack result = ItemStack.STREAM_CODEC.decode(buf);
        int processingTime = buf.readVarInt();
        int energyPerTick = buf.readVarInt();
        float experience = buf.readFloat();
        return factory.create(group, ingredient, result, processingTime, energyPerTick, experience);
    }

    private void toNetwork(RegistryFriendlyByteBuf buf, AbstractSingleInputRecipe<mio_icif_SingleItemRecipeInput> recipe) {
        buf.writeUtf(recipe.getGroup());
        Ingredient.CONTENTS_STREAM_CODEC.encode(buf, recipe.getIngredient());
        ItemStack.STREAM_CODEC.encode(buf, recipe.getResult());
        buf.writeVarInt(recipe.getProcessingTime());
        buf.writeVarInt(recipe.getEnergyPerTick());
        buf.writeFloat(extra.apply(recipe));
    }

    @FunctionalInterface
    public interface RecipeFactory {
        AbstractSingleInputRecipe<mio_icif_SingleItemRecipeInput> create(String group, Ingredient ingredient, ItemStack result, int processingTime, int energyPerTick, float experience);
    }
}
