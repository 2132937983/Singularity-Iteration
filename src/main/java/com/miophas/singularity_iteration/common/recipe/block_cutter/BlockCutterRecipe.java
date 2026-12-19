// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.recipe.block_cutter;

import com.miophas.singularity_iteration.common.recipe.ItemRecipe;
import com.miophas.singularity_iteration.common.recipe.ItemRecipeKind;
import com.miophas.singularity_iteration.common.recipe.ItemRecipes;
import com.miophas.singularity_iteration.common.recipe.mio_icif_SingleItemRecipeInput;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;

/** The block cutter's recipe: an {@link ItemRecipe} with the blade hardness it needs, and the one recipe for every wood. */
public final class BlockCutterRecipe extends ItemRecipe {
    private final int hardness;
    /** 0.1.10.29: the result is the planks of the input log ({@link WoodPlanks}); the result count is planks per 4 crafted. */
    private final boolean wood;

    private BlockCutterRecipe(ItemRecipeKind<BlockCutterRecipe> kind, Written written, int hardness, boolean wood) {
        super(kind, written);
        this.hardness = hardness;
        this.wood = wood;
    }

    private record More(int hardness, boolean wood) {}

    private static final StreamCodec<RegistryFriendlyByteBuf, More> MORE =
        StreamCodec.composite(ByteBufCodecs.VAR_INT, More::hardness, ByteBufCodecs.BOOL, More::wood, More::new);

    /** 0.1.11.115: a recipe without its own time and power runs at the cutter's 900 t and 48 EU/t, not at these defaults. */
    public static ItemRecipeKind<BlockCutterRecipe> newKind() {
        return new ItemRecipeKind<>("block_cutter", 450, 4, Blocks.CRAFTING_TABLE,
            kind -> RecordCodecBuilder.mapCodec(i -> i.group(
                ItemRecipeKind.COUNTED.forGetter(ItemRecipe::written),
                Codec.INT.optionalFieldOf("hardness", 2).forGetter(BlockCutterRecipe::getHardness),
                Codec.BOOL.optionalFieldOf("wood", false).forGetter(BlockCutterRecipe::isWood)
            ).apply(i, (written, hardness, wood) -> new BlockCutterRecipe(kind, written, hardness, wood))),
            kind -> ItemRecipeKind.stream(MORE, (written, more) -> new BlockCutterRecipe(kind, written, more.hardness, more.wood),
                r -> new More(r.hardness, r.wood)));
    }

    public int getHardness() { return hardness; }

    public boolean isWood() { return wood; }

    @Override
    public boolean matches(mio_icif_SingleItemRecipeInput input, Level level) {
        return super.matches(input, level) && (!wood || !resultFor(level, input.item()).isEmpty());
    }

    /** The output for {@code input}: the result, or for a wood recipe the planks of that log (empty when it has none). */
    public ItemStack resultFor(@Nullable Level level, ItemStack input) {
        if (!wood) return result;
        return level == null ? ItemStack.EMPTY
            : WoodPlanks.planks(level.getRecipeManager(), level.registryAccess(), input, result.getCount());
    }

    @Override
    public ItemStack assemble(mio_icif_SingleItemRecipeInput input, HolderLookup.Provider registries) {
        var server = wood ? ServerLifecycleHooks.getCurrentServer() : null;
        if (server != null) {
            ItemStack planks = WoodPlanks.planks(server.getRecipeManager(), registries, input.item(), result.getCount());
            if (!planks.isEmpty()) return planks;
        }
        return result.copy();
    }

    /**
     * Recipes for JEI / EMI: a wood recipe becomes one recipe per planks crafting recipe (the logs it takes and the cutter's
     * planks), id {@code <recipe>/<crafting namespace>/<crafting path>}; other recipes are kept.
     */
    public static List<RecipeHolder<BlockCutterRecipe>> displays(RecipeManager manager, @Nullable HolderLookup.Provider access) {
        List<RecipeHolder<BlockCutterRecipe>> out = new ArrayList<>();
        for (RecipeHolder<BlockCutterRecipe> h : manager.getAllRecipesFor(ItemRecipes.BLOCK_CUTTER.type())) {
            BlockCutterRecipe r = h.value();
            if (!r.wood) { out.add(h); continue; }
            for (WoodPlanks.Source s : WoodPlanks.sources(manager, access)) {
                ItemStack[] logs = Arrays.stream(r.ingredient.getItems()).filter(s.ingredient())
                    .map(ItemStack::copy).toArray(ItemStack[]::new);
                if (logs.length == 0) continue;
                ItemStack planks = s.planks().copyWithCount(WoodPlanks.count(s.planks().getCount(), r.result.getCount()));
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath(h.id().getNamespace(), h.id().getPath() + "/"
                    + s.recipe().id().getNamespace() + "/" + s.recipe().id().getPath());
                out.add(new RecipeHolder<>(id, new BlockCutterRecipe(ItemRecipes.BLOCK_CUTTER, new Written(r.group, Ingredient.of(logs), planks,
                    r.processingTime, r.energyPerTick, r.getIngredientCount(), 0F), r.hardness, false)));
            }
        }
        return out;
    }
}
