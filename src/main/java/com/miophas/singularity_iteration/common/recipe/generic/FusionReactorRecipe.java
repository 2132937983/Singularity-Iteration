package com.miophas.singularity_iteration.common.recipe.generic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import com.miophas.singularity_iteration.common.recipe.mio_icif_ModRecipes;
import com.miophas.singularity_iteration.core.api.recipe.IRecipeProcessingInfo;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.level.block.Blocks;

/**
 * 聚变反应堆配方（双输入单输出）
 */
public class FusionReactorRecipe implements Recipe<RecipeInput>, IRecipeProcessingInfo {

    private final String group;
    private final Ingredient ingredient1;
    private final Ingredient ingredient2;
    private final ItemStack result;
    private final int processingTime;
    private final long energyRequired;

    public FusionReactorRecipe(String group, Ingredient ingredient1, Ingredient ingredient2, ItemStack result, int processingTime, long energyRequired) {
        this.group = group;
        this.ingredient1 = ingredient1;
        this.ingredient2 = ingredient2;
        this.result = result;
        this.processingTime = processingTime;
        this.energyRequired = energyRequired;
    }

    @Override
    public boolean matches(RecipeInput input, Level level) {
        // 聚变反应堆不使用标准合成表，此方法不会被调用
        return false;
    }

    @Override
    public ItemStack assemble(RecipeInput input, HolderLookup.Provider registries) {
        return this.result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return this.result;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        list.add(this.ingredient1);
        list.add(this.ingredient2);
        return list;
    }

    @Override
    public String getGroup() {
        return this.group;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return mio_icif_ModRecipes.FUSION_REACTOR.serializer();
    }

    @Override
    public RecipeType<?> getType() {
        return mio_icif_ModRecipes.FUSION_REACTOR.type();
    }

    @Override
    public ItemStack getToastSymbol() {
        return new ItemStack(Blocks.END_STONE);
    }

    public Ingredient getIngredient1() {
        return ingredient1;
    }

    public Ingredient getIngredient2() {
        return ingredient2;
    }

    public ItemStack getResult() {
        return result;
    }

    public int getProcessingTime() {
        return processingTime;
    }

    public long getEnergyRequired() {
        return energyRequired;
    }

    @Override
    public int getEnergyPerTick() {
        return processingTime > 0 ? (int) (energyRequired / processingTime) : 0;
    }

    public static final class Serializer implements RecipeSerializer<FusionReactorRecipe> {
        public static final MapCodec<FusionReactorRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.STRING.optionalFieldOf("group", "").forGetter(FusionReactorRecipe::getGroup),
            Ingredient.CODEC_NONEMPTY.fieldOf("ingredient1").forGetter(FusionReactorRecipe::getIngredient1),
            Ingredient.CODEC_NONEMPTY.fieldOf("ingredient2").forGetter(FusionReactorRecipe::getIngredient2),
            ItemStack.CODEC.fieldOf("result").forGetter(FusionReactorRecipe::getResult),
            Codec.INT.optionalFieldOf("processingtime", 200).forGetter(FusionReactorRecipe::getProcessingTime),
            Codec.LONG.optionalFieldOf("energyRequired", 1000000L).forGetter(FusionReactorRecipe::getEnergyRequired)
        ).apply(instance, FusionReactorRecipe::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, FusionReactorRecipe> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, FusionReactorRecipe::getGroup,
            Ingredient.CONTENTS_STREAM_CODEC, FusionReactorRecipe::getIngredient1,
            Ingredient.CONTENTS_STREAM_CODEC, FusionReactorRecipe::getIngredient2,
            ItemStack.STREAM_CODEC, FusionReactorRecipe::getResult,
            ByteBufCodecs.VAR_INT, FusionReactorRecipe::getProcessingTime,
            ByteBufCodecs.VAR_LONG, FusionReactorRecipe::getEnergyRequired,
            FusionReactorRecipe::new);

        @Override public MapCodec<FusionReactorRecipe> codec() { return CODEC; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, FusionReactorRecipe> streamCodec() { return STREAM_CODEC; }
    }
}
