package com.miophas.singularity_iteration.common.recipe.block_cutter;

import com.miophas.singularity_iteration.common.recipe.MachineRecipe;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.core.api.recipe.IRecipeProcessingInfo;

@SuppressWarnings("null")
public class mio_icif_BlockCutterRecipe implements MachineRecipe<mio_icif_BlockCutterRecipeInput>, IRecipeProcessingInfo {

    private final String group;
    private final Ingredient ingredient;
    private final @Nullable ItemStackTemplate result;
    private final int processingTime;
    private final int energyPerTick;
    private final int ingredientCount;
    private final int hardness;
    /** 0.1.10.29: the result is the planks of the input log ({@link WoodPlanks}); the result count is planks per 4 crafted. */
    private final boolean wood;

    public mio_icif_BlockCutterRecipe(String group, Ingredient ingredient, ItemStack result,
                                      int processingTime, int energyPerTick, int ingredientCount, int hardness) {
        this(group, ingredient, result, processingTime, energyPerTick, ingredientCount, hardness, false);
    }

    public mio_icif_BlockCutterRecipe(String group, Ingredient ingredient, ItemStack result,
                                      int processingTime, int energyPerTick, int ingredientCount, int hardness, boolean wood) {
        this(group, ingredient, result.isEmpty() ? null : ItemStackTemplate.fromNonEmptyStack(result), processingTime,
            energyPerTick, ingredientCount, hardness, wood);
    }

    mio_icif_BlockCutterRecipe(String group, Ingredient ingredient, @Nullable ItemStackTemplate result,
                              int processingTime, int energyPerTick, int ingredientCount, int hardness, boolean wood) {
        this.group = group;
        this.ingredient = ingredient;
        this.result = result;
        this.processingTime = processingTime;
        this.energyPerTick = energyPerTick;
        this.ingredientCount = ingredientCount;
        this.hardness = hardness;
        this.wood = wood;
    }

    @Override
    public boolean matches(mio_icif_BlockCutterRecipeInput input, Level level) {
        if (!this.ingredient.test(input.item()) || input.item().getCount() < this.ingredientCount) return false;
        return !this.wood || !resultFor(level, input.item()).isEmpty();
    }

    /** The output for {@code input}: the result, or for a wood recipe the planks of that log (empty when it has none). */
    public ItemStack resultFor(@Nullable Level level, ItemStack input) {
        if (!this.wood) return getResult();
        return level != null && level.recipeAccess() instanceof RecipeManager manager
            ? WoodPlanks.planks(manager, level.registryAccess(), input, resultCount()) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack assemble(mio_icif_BlockCutterRecipeInput input) {
        if (this.wood) {
            var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
            if (server != null) {
                ItemStack planks = WoodPlanks.planks(server.getRecipeManager(), server.registryAccess(), input.item(), resultCount());
                if (!planks.isEmpty()) return planks;
            }
        }
        return getResult();
    }

    /**
     * Recipes for JEI / EMI: a wood recipe becomes one recipe per planks crafting recipe (the logs it takes and the cutter's
     * planks), id {@code <recipe>/<crafting namespace>/<crafting path>}; other recipes are kept.
     */
    public static List<RecipeHolder<mio_icif_BlockCutterRecipe>> displays(RecipeManager manager, @Nullable HolderLookup.Provider access,
                                                                          List<RecipeHolder<mio_icif_BlockCutterRecipe>> recipes) {
        List<RecipeHolder<mio_icif_BlockCutterRecipe>> out = new ArrayList<>();
        for (RecipeHolder<mio_icif_BlockCutterRecipe> h : recipes) {
            mio_icif_BlockCutterRecipe r = h.value();
            if (!r.wood) { out.add(h); continue; }
            for (WoodPlanks.Source s : WoodPlanks.sources(manager, access)) {
                var logs = r.ingredient.items().map(holder -> holder.value().getDefaultInstance())
                    .filter(s.ingredient()).map(ItemStack::getItem).toList();
                if (logs.isEmpty()) continue;
                ItemStack planks = s.planks().copyWithCount(WoodPlanks.count(s.planks().getCount(), r.resultCount()));
                Identifier cutterId = h.id().identifier();
                Identifier craftingId = s.recipe().id().identifier();
                Identifier id = Identifier.fromNamespaceAndPath(cutterId.getNamespace(), cutterId.getPath() + "/"
                    + craftingId.getNamespace() + "/" + craftingId.getPath());
                out.add(new RecipeHolder<>(ResourceKey.create(Registries.RECIPE, id),
                    new mio_icif_BlockCutterRecipe(r.group, Ingredient.of(logs.stream()), planks,
                    r.processingTime, r.energyPerTick, r.ingredientCount, r.hardness)));
            }
        }
        return out;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return getResult();
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        list.add(this.ingredient);
        return list;
    }

    @Override
    public String getGroup() {
        return this.group;
    }

    @Override
    public RecipeSerializer<? extends Recipe<mio_icif_BlockCutterRecipeInput>> getSerializer() {
        return mio_icif_BlockCutterRecipes.BLOCK_CUTTER_SERIALIZER.get();
    }

    @Override
    public RecipeType<? extends Recipe<mio_icif_BlockCutterRecipeInput>> getType() {
        return mio_icif_BlockCutterRecipes.BLOCK_CUTTER_TYPE.get();
    }

    public ItemStack getToastSymbol() {
        return new ItemStack(net.minecraft.world.level.block.Blocks.CRAFTING_TABLE);
    }

    @Override
    public int getProcessingTime() {
        return processingTime < 0 ? mio_icif_BlockCutterRecipeSerializer.DEFAULT_PROCESSING_TIME : processingTime;
    }

    /** 0.1.11.115: the time as written, -1 when the recipe gives none (what the serializer writes). */
    public int getProcessingTimeRaw() { return processingTime; }

    /** 0.1.11.115: the EU/t as written, -1 when the recipe gives none. */
    public int getEnergyPerTickRaw() { return energyPerTick; }

    /** 0.1.11.115 (processing overhaul M8): the time the recipe sets, if any. */
    public java.util.OptionalInt processingTimeOverride() {
        return processingTime > 0 ? java.util.OptionalInt.of(processingTime) : java.util.OptionalInt.empty();
    }

    /** 0.1.11.115 (processing overhaul M8): the EU/t the recipe sets, if any. */
    public java.util.OptionalInt energyPerTickOverride() {
        return energyPerTick > 0 ? java.util.OptionalInt.of(energyPerTick) : java.util.OptionalInt.empty();
    }

    @Override
    public int getEnergyPerTick() {
        return energyPerTick < 0 ? mio_icif_BlockCutterRecipeSerializer.DEFAULT_ENERGY_PER_TICK : energyPerTick;
    }

    public Ingredient getIngredient() {
        return ingredient;
    }

    public ItemStack getResult() {
        return result == null ? ItemStack.EMPTY : result.create();
    }

    @Nullable ItemStackTemplate resultTemplate() { return result; }

    private int resultCount() { return result == null ? 0 : result.count(); }

    @Override
    public int getIngredientCount() {
        return ingredientCount;
    }

    public int getHardness() {
        return hardness;
    }

    public boolean isWood() {
        return wood;
    }
}
