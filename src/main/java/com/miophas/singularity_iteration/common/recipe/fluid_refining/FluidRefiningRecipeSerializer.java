package com.miophas.singularity_iteration.common.recipe.fluid_refining;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStackTemplate;

import java.util.Optional;

public class FluidRefiningRecipeSerializer {

    public static final MapCodec<FluidRefiningRecipe> CODEC = RecordCodecBuilder.mapCodec(instance ->
        instance.group(
            Codec.STRING.optionalFieldOf("group", "").forGetter(FluidRefiningRecipe::group),
            Ingredient.CODEC.optionalFieldOf("ingredient").forGetter(FluidRefiningRecipeSerializer::ingredient),
            BuiltInRegistries.FLUID.byNameCodec().optionalFieldOf("input_fluid").forGetter(r -> Optional.ofNullable(r.getInputFluidTag() == null ? r.getInputFluid() : null)),
            Identifier.CODEC.optionalFieldOf("input_fluid_tag").forGetter(r -> Optional.ofNullable(r.getInputFluidTag() != null ? r.getInputFluidTag().location() : null)),
            FluidStackTemplate.CODEC.fieldOf("output_fluid").forGetter(FluidRefiningRecipe::outputTemplate),
            Codec.INT.optionalFieldOf("processingtime", FluidRefiningRecipes.DEFAULT_PROCESSING_TIME).forGetter(FluidRefiningRecipe::getProcessingTime),
            Codec.INT.optionalFieldOf("energypertick", FluidRefiningRecipes.DEFAULT_ENERGY_PER_TICK).forGetter(FluidRefiningRecipe::getEnergyPerTick)
        ).apply(instance, FluidRefiningRecipeSerializer::createRecipe)
    );

    private static Optional<Ingredient> ingredient(FluidRefiningRecipe recipe) {
        return Optional.ofNullable(recipe.getInputIngredient());
    }

    private static FluidRefiningRecipe createRecipe(String group, Optional<Ingredient> ingredient,
                                                     Optional<Fluid> inputFluid,
                                                     Optional<Identifier> inputFluidTagLoc,
                                                     FluidStackTemplate outputFluid, int processingTime, int energyPerTick) {
        TagKey<Fluid> tag = inputFluidTagLoc.map(loc -> TagKey.create(BuiltInRegistries.FLUID.key(), loc)).orElse(null);
        Fluid fluid = inputFluid.orElse(Fluids.EMPTY);
        return new FluidRefiningRecipe(group, ingredient.orElse(null), fluid, tag, outputFluid, processingTime, energyPerTick);
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, FluidRefiningRecipe> STREAM_CODEC = StreamCodec.of(
        FluidRefiningRecipeSerializer::toNetwork,
        FluidRefiningRecipeSerializer::fromNetwork
    );

    public static RecipeSerializer<FluidRefiningRecipe> create() {
        return new RecipeSerializer<>(CODEC, STREAM_CODEC);
    }

    private static FluidRefiningRecipe fromNetwork(RegistryFriendlyByteBuf buffer) {
        String group = buffer.readUtf();
        Ingredient ingredient = Ingredient.OPTIONAL_CONTENTS_STREAM_CODEC.decode(buffer).orElse(null);
        boolean hasTag = buffer.readBoolean();
        TagKey<Fluid> tag = null;
        Fluid inputFluid = Fluids.EMPTY;
        if (hasTag) {
            tag = TagKey.create(BuiltInRegistries.FLUID.key(), buffer.readIdentifier());
        } else {
            inputFluid = BuiltInRegistries.FLUID.byId(buffer.readVarInt());
        }
        FluidStackTemplate outputFluid = FluidStackTemplate.STREAM_CODEC.decode(buffer);
        int processingTime = buffer.readVarInt();
        int energyPerTick = buffer.readVarInt();
        return new FluidRefiningRecipe(group, ingredient, inputFluid, tag, outputFluid, processingTime, energyPerTick);
    }

    private static void toNetwork(RegistryFriendlyByteBuf buffer, FluidRefiningRecipe recipe) {
        buffer.writeUtf(recipe.getGroup());
        Ingredient.OPTIONAL_CONTENTS_STREAM_CODEC.encode(buffer, ingredient(recipe));
        if (recipe.getInputFluidTag() != null) {
            buffer.writeBoolean(true);
            buffer.writeIdentifier(recipe.getInputFluidTag().location());
        } else {
            buffer.writeBoolean(false);
            buffer.writeVarInt(BuiltInRegistries.FLUID.getId(recipe.getInputFluid()));
        }
        FluidStackTemplate.STREAM_CODEC.encode(buffer, recipe.outputTemplate());
        buffer.writeVarInt(recipe.getProcessingTime());
        buffer.writeVarInt(recipe.getEnergyPerTick());
    }
}