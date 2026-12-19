package com.miophas.singularity_iteration.common.service.recipe;

import com.miophas.singularity_iteration.common.recipe.ItemRecipes;
import com.miophas.singularity_iteration.common.recipe.mio_icif_ModRecipes;
import com.miophas.singularity_iteration.core.api.recipe.IRecipeAPI;
import com.miophas.singularity_iteration.core.api.recipe.IRecipeProcessingInfo;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.neoforged.neoforge.fluids.FluidStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import com.miophas.singularity_iteration.common.recipe.fermenter.FermenterRecipes;
import com.miophas.singularity_iteration.common.recipe.fluid_refining.FluidRefiningRecipe;
import com.miophas.singularity_iteration.common.recipe.fluid_refining.FluidRefiningRecipeInput;
import com.miophas.singularity_iteration.core.runtime.processing.RecipeProbe;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.world.item.Item;

/**
 * 配方 API 实现
 *
 * <p><strong>内部实现类，不应直接访问。</strong>
 * 请通过 {@link com.miophas.singularity_iteration.core.api.MioIcifAPI#getRecipeAPI()} 获取接口实例。
 */
@SuppressWarnings("null")
public class RecipeAPIImpl implements IRecipeAPI {

    private static final Logger LOGGER = LoggerFactory.getLogger(RecipeAPIImpl.class);

    // 静态实例引用，用于事件处理器访问
    private static RecipeAPIImpl instance;

    /** A cache generation owns its manager and immutable recipe catalog. */
    private record Catalog(RecipeManager manager, Collection<RecipeHolder<?>> recipes,
                           Map<RecipeType<?>, List<RecipeHolder<?>>> byType,
                           Map<RecipeType<?>, Map<StackKey, Optional<RecipeHolder<?>>>> firstMatch) {
        Catalog(RecipeManager manager, Collection<RecipeHolder<?>> recipes, Map<RecipeType<?>, List<RecipeHolder<?>>> byType) {
            this(manager, recipes, byType, new ConcurrentHashMap<>());
        }
    }

    /** Item + component patch: everything a single-ingredient test looks at (count is ignored). */
    private record StackKey(Item item, DataComponentPatch patch) {
        static StackKey of(ItemStack stack) { return new StackKey(stack.getItem(), stack.getComponentsPatch()); }
    }
    private static final int FIRST_MATCH_LIMIT = 4096;
    private volatile Catalog cachedCatalog;

    public RecipeAPIImpl() {
        instance = this;
    }

    /**
     * 获取 RecipeAPIImpl 实例（包级私有，供事件处理器使用）
     */
    static RecipeAPIImpl getInstance() {
        return instance;
    }

    /**
     * Clears the recipe cache.
     * 
     * <p>Call this method when the recipe system changes (for example, a data pack reload or a dynamic recipe registration).
 * This makes sure that the query results are correct.
     */
    public void invalidateCache() {
        cachedCatalog = null;
        RecipeProbe.clear();   // 0.1.11.300
    }

    /**
 * Static method: clears the recipe cache (for event handlers).
     */
    public static void invalidateStaticCache() {
        if (instance != null) {
            instance.invalidateCache();
        }
    }

    private List<RecipeHolder<?>> getRecipesByType(RecipeType<?> type, Level level) {
        return recipesByType(type, level.getRecipeManager());
    }

    private List<RecipeHolder<?>> recipesByType(RecipeType<?> type, RecipeManager manager) {
        return recipesByType(type, catalog(manager));
    }

    private Catalog catalog(RecipeManager manager) {
        // replaceRecipes may retain the manager but replace its immutable catalog.
        // A query keeps its own generation, so another world's query cannot clear
        // and repopulate this query's map with holders from a different manager.
        var recipes = manager.getRecipes();
        var current = cachedCatalog;
        if (current == null || current.manager() != manager || current.recipes() != recipes) {
            synchronized (this) {
                current = cachedCatalog;
                if (current == null || current.manager() != manager || current.recipes() != recipes) {
                    current = new Catalog(manager, recipes, new ConcurrentHashMap<>());
                    cachedCatalog = current;
                }
            }
        }
        return current;
    }

    private static List<RecipeHolder<?>> recipesByType(RecipeType<?> type, Catalog generation) {
        return generation.byType().computeIfAbsent(type, k ->
            generation.recipes().stream()
                .filter(holder -> holder.value().getType() == type)
                .toList()
        );
    }

    @Override
    public RecipeType<?> getPowderRecipeType() {
        return ItemRecipes.POWDER.type();
    }

    @Override
    public RecipeType<?> getCompressorRecipeType() {
        return ItemRecipes.COMPRESSOR.type();
    }

    @Override
    public RecipeType<?> getExtractorRecipeType() {
        return ItemRecipes.EXTRACTOR.type();
    }

    @Override
    public RecipeType<?> getWasherRecipeType() { return ItemRecipes.WASHER.type(); }
    @Override
    public RecipeType<?> getCentrifugeRecipeType() { return ItemRecipes.CENTRIFUGE.type(); }
    @Override @Deprecated(since = "0.1.7.14")
    public RecipeType<?> getMetalFormerRecipeType() { return ItemRecipes.ROLLING.type(); }
    @Override
    public RecipeType<?> getBlastFurnaceRecipeType() { return mio_icif_ModRecipes.BLAST_FURNACE.type(); }
    @Override
    public RecipeType<?> getCannerRecipeType() { return mio_icif_ModRecipes.CANNING.type(); }
    @Override
    public RecipeType<?> getBlockCutterRecipeType() { return ItemRecipes.BLOCK_CUTTER.type(); }
    @Override
    public RecipeType<?> getCuttingRecipeType() { return ItemRecipes.CUTTING.type(); }
    @Override
    public RecipeType<?> getExtrudingRecipeType() { return ItemRecipes.EXTRUDING.type(); }
    @Override
    public RecipeType<?> getWelderRecipeType() { return ItemRecipes.WELDER.type(); }
    @Override
    public RecipeType<?> getPrecisionAssemblerRecipeType() { return ItemRecipes.PRECISION_ASSEMBLER.type(); }
    @Override
    public RecipeType<?> getFusionReactorRecipeType() { return mio_icif_ModRecipes.FUSION_REACTOR.type(); }
    @Override
    public RecipeType<?> getLatheRecipeType() { return ItemRecipes.LATHE.type(); }
    @Override
    public RecipeType<?> getLaserEngraverRecipeType() { return ItemRecipes.LASER_ENGRAVER.type(); }
    @Override
    public RecipeType<?> getMassFabricatorRecipeType() { return mio_icif_ModRecipes.MASS_FABRICATOR.type(); }
    @Override
    public RecipeType<?> getPlasmaFurnaceRecipeType() { return ItemRecipes.PLASMA_FURNACE.type(); }
    @Override
    public RecipeType<?> getReplicatorRecipeType() { return ItemRecipes.REPLICATOR.type(); }
    @Override
    public RecipeType<?> getScannerRecipeType() { return ItemRecipes.SCANNER.type(); }
    @Override
    public RecipeType<?> getVacuumFreezerRecipeType() { return ItemRecipes.VACUUM_FREEZER.type(); }
    @Override
    public RecipeType<?> getBlenderRecipeType() { return ItemRecipes.BLENDER.type(); }
    @Override
    public RecipeType<?> getElectrolyzerRecipeType() { return ItemRecipes.ELECTROLYZER.type(); }
    @Override
    public RecipeType<?> getFermenterRecipeType() { return mio_icif_ModRecipes.FERMENTER.type(); }
    @Override
    public RecipeType<?> getRecyclerRecipeType() { return ItemRecipes.RECYCLER.type(); }
    @Override
    public RecipeType<?> getNeutronPolymerizerRecipeType() { return ItemRecipes.NEUTRON_POLYMERIZER.type(); }

    @Override
    public RecipeType<?> getFluidRefiningRecipeType() { return mio_icif_ModRecipes.FLUID_REFINING.type(); }

    @Override
    @Deprecated(since = "0.1.7.14")
    @SuppressWarnings("unchecked")
    public <T extends Recipe<?>> Optional<RecipeHolder<T>> findRecipe(RecipeType<T> type, ItemStack input, Level level) {
        if (level == null || input.isEmpty()) return Optional.empty();
 // Use the cached recipes that are grouped by type. This prevents an O(n) scan of all recipes.
        // machines call this two or three times per tick with the same input: memoise the scan per
        // catalog generation (a /reload or recipe replacement starts a new generation)
        Catalog generation = catalog(level.getRecipeManager());
        var memo = generation.firstMatch().computeIfAbsent(type, k -> new ConcurrentHashMap<>());
        StackKey key = StackKey.of(input);
        Optional<RecipeHolder<?>> known = memo.get(key);
        if (known == null) {
            known = scanFirstIngredient(recipesByType(type, generation), input);
            if (memo.size() >= FIRST_MATCH_LIMIT) memo.clear();
            memo.put(key, known);
        }
        return (Optional<RecipeHolder<T>>) (Optional<?>) known;
    }

    private static Optional<RecipeHolder<?>> scanFirstIngredient(List<RecipeHolder<?>> cached, ItemStack input) {
        for (RecipeHolder<?> holder : cached) {
            Recipe<?> recipe = holder.value();
            NonNullList<Ingredient> ingredients = recipe.getIngredients();
            if (!ingredients.isEmpty()) {
                // 注意：此方法仅适用于单原料配方查找
                // 对于多原料配方（如焊接机），只检查第一个原料，可能导致误匹配
                // 建议多原料配方使用专门的 findMultiIngredientRecipe 方法
                if (ingredients.getFirst().test(input)) return Optional.of(holder);
            }
        }
        return Optional.empty();
    }

    @Override
    public Optional<? extends RecipeHolder<?>> findPowderRecipe(ItemStack input, Level level) {
        return findRecipe(getPowderRecipeType(), input, level);
    }

    @Override
    public Optional<? extends RecipeHolder<?>> findCompressorRecipe(ItemStack input, Level level) {
        return findRecipe(getCompressorRecipeType(), input, level);
    }

    @Override
    public Optional<? extends RecipeHolder<?>> findExtractorRecipe(ItemStack input, Level level) {
        return findRecipe(getExtractorRecipeType(), input, level);
    }

    @Override
    public Optional<? extends RecipeHolder<?>> findWasherRecipe(ItemStack input, Level level) {
        return findRecipe(getWasherRecipeType(), input, level);
    }

    @Override
    public Optional<? extends RecipeHolder<?>> findCentrifugeRecipe(ItemStack input, Level level) {
        return findRecipe(getCentrifugeRecipeType(), input, level);
    }

    /** The registry ids of the SI machine recipe types (each one is in the recipe type registry). */
    @Override
    public List<ResourceLocation> getAllRecipeTypeIds() {
        return List.of(
            ResourceLocation.fromNamespaceAndPath("mio_icif", "powder"),
            ResourceLocation.fromNamespaceAndPath("mio_icif", "compressor"),
            ResourceLocation.fromNamespaceAndPath("mio_icif", "extractor"),
            ResourceLocation.fromNamespaceAndPath("mio_icif", "washer"),
            ResourceLocation.fromNamespaceAndPath("mio_icif", "centrifuge"),
            ResourceLocation.fromNamespaceAndPath("mio_icif", "metal_former_rolling"),
            ResourceLocation.fromNamespaceAndPath("mio_icif", "metal_former_cutting"),
            ResourceLocation.fromNamespaceAndPath("mio_icif", "metal_former_extruding"),
            ResourceLocation.fromNamespaceAndPath("mio_icif", "blast_furnace"),
            ResourceLocation.fromNamespaceAndPath("mio_icif", "canning"),
            ResourceLocation.fromNamespaceAndPath("mio_icif", "mix"),
            ResourceLocation.fromNamespaceAndPath("mio_icif", "block_cutter"),
            ResourceLocation.fromNamespaceAndPath("mio_icif", "molecular_transformer"),
            ResourceLocation.fromNamespaceAndPath("mio_icif", "neutron_polymerizer"),
            ResourceLocation.fromNamespaceAndPath("mio_icif", "condensator_repair"),
            ResourceLocation.fromNamespaceAndPath("mio_icif", "welder"),
            ResourceLocation.fromNamespaceAndPath("mio_icif", "precision_assembler"),
            ResourceLocation.fromNamespaceAndPath("mio_icif", "fusion_reactor"),
            ResourceLocation.fromNamespaceAndPath("mio_icif", "lathe"),
            ResourceLocation.fromNamespaceAndPath("mio_icif", "laser_engraver"),
            ResourceLocation.fromNamespaceAndPath("mio_icif", "mass_fabricator"),
            ResourceLocation.fromNamespaceAndPath("mio_icif", "plasma_furnace"),
            ResourceLocation.fromNamespaceAndPath("mio_icif", "replicator"),
            ResourceLocation.fromNamespaceAndPath("mio_icif", "scanner"),
            ResourceLocation.fromNamespaceAndPath("mio_icif", "vacuum_freezer"),
            ResourceLocation.fromNamespaceAndPath("mio_icif", "blender"),
            ResourceLocation.fromNamespaceAndPath("mio_icif", "electrolyzer"),
            ResourceLocation.fromNamespaceAndPath("mio_icif", "fermenter"),
            ResourceLocation.fromNamespaceAndPath("mio_icif", "recycler"),
            ResourceLocation.fromNamespaceAndPath("mio_icif", "fluid_refining")
        );
    }

    @Override
    public Optional<? extends RecipeHolder<?>> findFermenterRecipe(FluidStack input, Level level) {
        if (level == null || input == null || input.isEmpty()) return Optional.empty();
        return Optional.ofNullable(FermenterRecipes.find(level, input.getFluid()));
    }

    // ========== 流体精炼配方 API 实现 ==========

    @Override
    public Optional<? extends RecipeHolder<?>> findFluidRefiningRecipe(ItemStack inputItem, FluidStack inputFluid, Level level) {
        if (level == null || inputFluid.isEmpty()) return Optional.empty();
        List<RecipeHolder<?>> cached = getRecipesByType(getFluidRefiningRecipeType(), level);
        for (RecipeHolder<?> holder : cached) {
            if (holder.value() instanceof FluidRefiningRecipe recipe) {
                var recipeInput = new FluidRefiningRecipeInput(inputItem, inputFluid);
                if (recipe.matches(recipeInput, level)) {
                    return Optional.of(holder);
                }
            }
        }
        return Optional.empty();
    }

    @Override
    public Optional<? extends RecipeHolder<?>> findFluidRefiningRecipeForFluid(FluidStack fluid, Level level) {
        if (level == null || fluid.isEmpty()) return Optional.empty();
        List<RecipeHolder<?>> cached = getRecipesByType(getFluidRefiningRecipeType(), level);
        for (RecipeHolder<?> holder : cached) {
            if (holder.value() instanceof FluidRefiningRecipe recipe) {
                if (recipe.matchesFluid(fluid.getFluid())) {
                    return Optional.of(holder);
                }
            }
        }
        return Optional.empty();
    }

    @Override
    public FluidStack getFluidRefiningOutputFluid(RecipeHolder<?> recipe) {
        if (recipe == null) return FluidStack.EMPTY;
        if (recipe.value() instanceof FluidRefiningRecipe fluidRecipe) {
            return fluidRecipe.getOutputFluid().copy();
        }
        return FluidStack.EMPTY;
    }

    // ========== 配方信息访问 API 实现 ==========

    @Override
    public ItemStack getRecipeOutput(RecipeHolder<?> recipe) {
        if (recipe == null) return ItemStack.EMPTY;
        try {
            return recipe.value().getResultItem(null).copy();
        } catch (Exception e) {
            return ItemStack.EMPTY;
        }
    }

    @Override
    public int getRecipeProcessTime(RecipeHolder<?> recipe) {
        if (recipe == null) return 200;
        Recipe<?> r = recipe.value();
        if (r instanceof IRecipeProcessingInfo processingInfo) {
            return processingInfo.getProcessingTime();
        }
        LOGGER.debug("Recipe {} does not implement IRecipeProcessingInfo, using default value 200", recipe.id());
        return 200;
    }

    @Override
    public long getRecipeEnergyCost(RecipeHolder<?> recipe) {
        if (recipe == null) return 0;
        Recipe<?> r = recipe.value();
        if (r instanceof IRecipeProcessingInfo processingInfo) {
            return processingInfo.getTotalEnergyCost();
        }
        LOGGER.debug("Recipe {} does not implement IRecipeProcessingInfo, returning 0", recipe.id());
        return 0;
    }

    @Override
    public long getRecipeEnergyPerTick(RecipeHolder<?> recipe) {
        if (recipe == null) return 0;
        Recipe<?> r = recipe.value();
        if (r instanceof IRecipeProcessingInfo processingInfo) {
            return processingInfo.getEnergyPerTick();
        }
        LOGGER.debug("Recipe {} does not implement IRecipeProcessingInfo, returning 0", recipe.id());
        return 0;
    }

    @Override
    public int getRecipeIngredientCount(RecipeHolder<?> recipe) {
        if (recipe == null) return 1;
        Recipe<?> r = recipe.value();
        if (r instanceof IRecipeProcessingInfo processingInfo) {
            return processingInfo.getIngredientCount();
        }
        return 1;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends Recipe<?>> Optional<RecipeHolder<T>> findRecipeMultiInput(RecipeType<T> type, ItemStack[] inputs, Level level) {
        if (level == null || inputs == null || inputs.length == 0) return Optional.empty();
        
        List<RecipeHolder<?>> cached = getRecipesByType(type, level);
        for (RecipeHolder<?> holder : cached) {
            Recipe<?> recipe = holder.value();
            NonNullList<Ingredient> ingredients = recipe.getIngredients();
            
            // 如果配方需要的原料数量大于提供的输入数量，跳过
            if (ingredients.size() > inputs.length) continue;
            
            boolean allMatch = true;
            for (int i = 0; i < ingredients.size(); i++) {
                Ingredient ingredient = ingredients.get(i);
                // 检查原料是否为空（可选原料）
                if (ingredient.isEmpty()) continue;
                // 检查输入是否匹配原料
                if (i >= inputs.length || !ingredient.test(inputs[i])) {
                    allMatch = false;
                    break;
                }
            }
            
            if (allMatch) {
                try {
                    return Optional.of((RecipeHolder<T>) holder);
                } catch (ClassCastException e) {
                    continue;
                }
            }
        }
        return Optional.empty();
    }

    @Override
    public Optional<? extends RecipeHolder<?>> findWelderRecipe(ItemStack[] inputs, Level level) {
        return findRecipeMultiInput(getWelderRecipeType(), inputs, level);
    }

    @Override
    public Optional<? extends RecipeHolder<?>> findPrecisionAssemblerRecipe(ItemStack[] inputs, Level level) {
        return findRecipeMultiInput(getPrecisionAssemblerRecipeType(), inputs, level);
    }

    @Override
    public Optional<? extends RecipeHolder<?>> findFusionReactorRecipe(ItemStack[] inputs, Level level) {
        return findRecipeMultiInput(getFusionReactorRecipeType(), inputs, level);
    }
}
