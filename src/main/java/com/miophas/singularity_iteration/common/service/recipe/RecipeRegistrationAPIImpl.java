package com.miophas.singularity_iteration.common.service.recipe;

import com.miophas.singularity_iteration.common.recipe.ItemRecipeKind;
import com.miophas.singularity_iteration.common.recipe.ItemRecipes;
import com.miophas.singularity_iteration.common.recipe.SeparationRecipe;
import com.miophas.singularity_iteration.common.recipe.fermenter.FermenterRecipe;
import com.miophas.singularity_iteration.common.recipe.canner.mix.MixRecipe;
import com.miophas.singularity_iteration.common.recipe.canner.canning.CanningRecipe;
import com.miophas.singularity_iteration.common.recipe.generic.MassFabricatorRecipe;
import com.miophas.singularity_iteration.common.recipe.generic.FusionReactorRecipe;
import com.miophas.singularity_iteration.common.recipe.fluid_refining.FluidRefiningRecipe;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import com.miophas.singularity_iteration.core.api.recipe.IRecipeRegistrationAPI;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.stream.Collectors;
import com.miophas.singularity_iteration.common.item.lathe.LatheShapes;
import com.miophas.singularity_iteration.common.item.lathe.LatheTurningBlanksItem;
import com.miophas.singularity_iteration.common.recipe.FluidCellIngredient;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * 配方注册 API 实现
 *
 * <p>创建配方实例，
 * 此文件零内部配方类引用。
 */
@SuppressWarnings("null")
public class RecipeRegistrationAPIImpl implements IRecipeRegistrationAPI {

    private static final Logger LOGGER = LoggerFactory.getLogger(RecipeRegistrationAPIImpl.class);
    private final Map<ResourceLocation, RegisteredRecipe> registeredRecipes = new HashMap<>();
    /** Maintained with {@link #registeredRecipes}; avoids a full scan for UI/diagnostic counters. */
    private final Map<String, Integer> recipeTypeCounts = new HashMap<>();

    public Map<ResourceLocation, RegisteredRecipe> getRegisteredRecipes() {
        synchronized (syncLock) {
            return Collections.unmodifiableMap(new LinkedHashMap<>(registeredRecipes));
        }
    }

    public int getRecipeCount(String recipeType) {
        if (recipeType == null) return 0;
        synchronized (syncLock) { return recipeTypeCounts.getOrDefault(recipeType, 0); }
    }

    public void clearRecipes() {
        synchronized (syncLock) {
            registeredRecipes.clear();
            recipeTypeCounts.clear();
        }
        // A previous runtime sync may still be represented by RecipeAPIImpl's
        // type cache.  Clearing the registration table must invalidate it too.
        RecipeAPIImpl.invalidateStaticCache();
        LOGGER.info("All registered recipes cleared");
    }

    @Override
    public boolean registerCompressorRecipe(ResourceLocation id, Ingredient input, ItemStack output, int processTime) {
        return registerRecipe(id, "compressor", () -> ItemRecipeKind.recipe(ItemRecipes.COMPRESSOR, input, output, processTime, 10, 0));
    }

    @Override
    public boolean registerExtractorRecipe(ResourceLocation id, Ingredient input, ItemStack output, int processTime) {
        return registerRecipe(id, "extractor", () -> ItemRecipeKind.recipe(ItemRecipes.EXTRACTOR, input, output, processTime, 15, 0));
    }

    @Override
    public boolean registerElectricFurnaceRecipe(ResourceLocation id, Ingredient input, ItemStack output, int processTime, float experience) {
        return registerRecipe(id, "electric_furnace", () -> ItemRecipeKind.recipe(ItemRecipes.ELECTRIC_FURNACE, input, output, processTime, 20, experience));
    }

    @Override
    public boolean registerMaceratorRecipe(ResourceLocation id, Ingredient input, ItemStack output, int processTime) {
        return registerRecipe(id, "macerator", () -> ItemRecipeKind.recipe(ItemRecipes.POWDER, input, output, processTime, 10, 0));
    }

    @Override
    public boolean registerCentrifugeRecipe(ResourceLocation id, Ingredient input, ItemStack[] outputs, int processTime) {
        if (outputs == null || outputs.length == 0) { LOGGER.error("Centrifuge recipe {} has no outputs", id); return false; }
        ItemStack primary = outputs.length > 0 ? outputs[0] : ItemStack.EMPTY;
        ItemStack secondary = outputs.length > 1 ? outputs[1] : ItemStack.EMPTY;
        ItemStack tertiary = outputs.length > 2 ? outputs[2] : ItemStack.EMPTY;
        return registerRecipe(id, "centrifuge", () -> SeparationRecipe.of(ItemRecipes.CENTRIFUGE, input, primary, secondary, tertiary, processTime, 40, 5000));
    }

    @Override
    public boolean registerRecyclerRecipe(ResourceLocation id, Ingredient input, ItemStack[] outputs, float[] chances, int processTime) {
        if (outputs == null || outputs.length != 1) { LOGGER.error("Recycler recipe {} requires exactly one output; multi-output recipes are not supported by this API", id); return false; }
        if (chances != null && chances.length > 1) { LOGGER.error("Recycler recipe {} requires at most one chance", id); return false; }
        // No chance given: the recycler's own scrap chance (1/8) applies to the recipe's output.
        float chance = chances == null || chances.length == 0 ? -1.0f : chances[0];
        if (chances != null && chances.length == 1 && (chance < 0.0f || chance > 1.0f)) { LOGGER.error("Recycler recipe {} has invalid chance {}", id, chance); return false; }
        return registerRecipe(id, "recycler", () -> ItemRecipeKind.recipe(ItemRecipes.RECYCLER, input, outputs[0], processTime, 2, chance));
    }

    @Override
    public boolean registerOreWasherRecipe(ResourceLocation id, Ingredient input, ItemStack[] outputs, int processTime) {
        if (outputs == null || outputs.length == 0) { LOGGER.error("Ore washer recipe {} has no outputs", id); return false; }
        ItemStack primary = outputs.length > 0 ? outputs[0] : ItemStack.EMPTY;
        ItemStack secondary = outputs.length > 1 ? outputs[1] : ItemStack.EMPTY;
        ItemStack tertiary = outputs.length > 2 ? outputs[2] : ItemStack.EMPTY;
        return registerRecipe(id, "washer", () -> SeparationRecipe.of(ItemRecipes.WASHER, input, primary, secondary, tertiary, processTime, -1, 1000));   // 0.1.11.117: no EU/t given: the washer's own 16
    }

    @Override
    public boolean registerThermalCentrifugeRecipe(ResourceLocation id, Ingredient input, ItemStack[] outputs, int processTime, int heatRequired) {
        if (outputs == null || outputs.length == 0) { LOGGER.error("Thermal centrifuge recipe {} has no outputs", id); return false; }
        ItemStack primary = outputs.length > 0 ? outputs[0] : ItemStack.EMPTY;
        ItemStack secondary = outputs.length > 1 ? outputs[1] : ItemStack.EMPTY;
        ItemStack tertiary = outputs.length > 2 ? outputs[2] : ItemStack.EMPTY;
        return registerRecipe(id, "thermal_centrifuge", () -> SeparationRecipe.of(ItemRecipes.CENTRIFUGE, input, primary, secondary, tertiary, processTime, 40, heatRequired));
    }

    @Override
    public boolean registerBlenderRecipe(ResourceLocation id, Ingredient input, ItemStack output, int processTime) {
        return registerRecipe(id, "blender", () -> ItemRecipeKind.recipe(ItemRecipes.BLENDER, input, output, processTime, 5, 0));
    }

    @Override
    @Deprecated(since = "0.1.10.13")
    public boolean registerFermenterRecipe(ResourceLocation id, Ingredient input, ItemStack output, int processTime) {
        LOGGER.error("Fermenter recipe {} not registered: the fermenter takes fluids and heat; use "
            + "registerFermenterRecipe(id, FluidStack input, int heat, FluidStack output)", id);
        return false;
    }

    @Override
    public boolean registerFermenterRecipe(ResourceLocation id, FluidStack input, int heat,
                                           FluidStack output) {
        if (input == null || input.isEmpty() || output == null || output.isEmpty() || heat <= 0) {
            LOGGER.error("Fermenter recipe {} needs an input fluid, an output fluid and a positive heat", id);
            return false;
        }
        return registerRecipe(id, "fermenter", () -> new FermenterRecipe("", SizedFluidIngredient.of(input), heat,
            output.copy(), ItemStack.EMPTY, FermenterRecipe.DEFAULT_BYPRODUCT_INTERVAL));
    }

    @Override
    public boolean registerFluidSolidRecipe(ResourceLocation id, Ingredient itemInput, String fluidInput, ItemStack output, int processTime) {
        // "namespace:path:amount" or "path:amount": the amount is after the LAST colon
        // (split(":") rejected every namespaced fluid id before 0.1.7.36)
        int colon = fluidInput == null ? -1 : fluidInput.lastIndexOf(':');
        if (colon <= 0 || colon == fluidInput.length() - 1) {
            LOGGER.error("Invalid fluid input format for recipe {}: expected 'fluid_id:amount', got '{}'", id, fluidInput);
            return false;
        }
        String[] parts = {fluidInput.substring(0, colon), fluidInput.substring(colon + 1)};
        try {
            String fluidName = parts[0];
            int fluidAmount = Integer.parseInt(parts[1]);
            if (fluidAmount <= 0) { LOGGER.error("Fluid amount must be positive in recipe {}: {}", id, fluidAmount); return false; }
            var fluidLoc = ResourceLocation.parse(fluidName);
            if (!BuiltInRegistries.FLUID.containsKey(fluidLoc)) { LOGGER.error("Fluid not found: {}", fluidName); return false; }
            var fluid = BuiltInRegistries.FLUID.get(fluidLoc);
            var fluidStack = new FluidStack(fluid, fluidAmount);
            return registerRecipe(id, "mix", () -> new MixRecipe("",
                fluidStack, itemInput, 1, FluidStack.EMPTY, output, processTime, 10));
        } catch (NumberFormatException e) {
            LOGGER.error("Invalid fluid amount in recipe {}: {}", id, parts[1]);
            return false;
        }
    }

    @Override
    public boolean registerCannerRecipe(ResourceLocation id, Ingredient input, ItemStack output, int processTime) {
        // 0.1.10.41: only a really empty cell, not an Empty Cell holding coolant or another fluid
        Ingredient canIngredient = new FluidCellIngredient(
            Fluids.EMPTY).toVanilla();
        return registerRecipe(id, "canner", () -> new CanningRecipe("", canIngredient, input, output, processTime, 10));
    }

    @Override
    public boolean registerElectrolyzerRecipe(ResourceLocation id, Ingredient input, ItemStack[] outputs, int processTime) {
        if (outputs == null || outputs.length != 1) { LOGGER.error("Electrolyzer recipe {} requires exactly one output; multi-output recipes are not supported by this API", id); return false; }
        return registerRecipe(id, "electrolyzer", () -> ItemRecipeKind.recipe(ItemRecipes.ELECTROLYZER, input, outputs[0], processTime, 20, 0));
    }

    @Override
    public boolean registerExtruderRecipe(ResourceLocation id, Ingredient input, ItemStack output, int processTime) {
        return registerRecipe(id, "extruder", () -> ItemRecipeKind.recipe(ItemRecipes.EXTRUDING, input, output, processTime, 30, 0));
    }

    @Override
    @Deprecated(since = "0.1.10.14")
    public boolean registerLatheRecipe(ResourceLocation id, Ingredient input, ItemStack output, int processTime) {
        LOGGER.error("Lathe recipe {} not registered: the lathe cuts turning blanks to profiles; name one with "
            + "registerLatheShape(id, blank, profile, part) and ask for it with a mio_icif:lathe_state ingredient", id);
        return false;
    }

    @Override
    public boolean registerLatheShape(ResourceLocation id, Item blank, int[] profile, ItemStack part) {
        if (id == null || !(blank instanceof LatheTurningBlanksItem turning)
                || part == null || part.isEmpty()) {
            LOGGER.error("Lathe shape {} not registered: it needs an id, a turning blank and a part", id);
            return false;
        }
        var shape = new LatheShapes.Shape(turning.getMaterial(),
            profile == null ? null : profile.clone(), BuiltInRegistries.ITEM.getKey(part.getItem()).toString(), id);
        var refused = LatheShapes.register(shape);
        if (refused.isPresent()) {
            LOGGER.error("Lathe shape {} not registered: {}", id, refused.get());
            return false;
        }
        LOGGER.info("Successfully registered lathe shape {} ({})", id, shape.profile());
        return true;
    }

    @Override
    public boolean registerRollingMachineRecipe(ResourceLocation id, Ingredient input, ItemStack output, int processTime) {
        return registerRecipe(id, "rolling", () -> ItemRecipeKind.recipe(ItemRecipes.ROLLING, input, output, processTime, 20, 0));
    }

    @Override
    public boolean registerCutterRecipe(ResourceLocation id, Ingredient input, ItemStack output, int processTime) {
        return registerRecipe(id, "cutting", () -> ItemRecipeKind.recipe(ItemRecipes.CUTTING, input, output, processTime, 25, 0));
    }

    @Override
    public boolean registerWelderRecipe(ResourceLocation id, Ingredient input, ItemStack output, int processTime) {
        return registerRecipe(id, "welder", () -> ItemRecipeKind.recipe(ItemRecipes.WELDER, input, output, processTime, 10, 0));
    }

    @Override
    public boolean registerWelderRecipe(ResourceLocation id, Ingredient[] inputs, ItemStack output, int processTime) {
        if (inputs == null || inputs.length != 1) { LOGGER.error("Welder recipe {} requires exactly one input; multi-input recipes are not supported by this API", id); return false; }
        return registerRecipe(id, "welder", () -> ItemRecipeKind.recipe(ItemRecipes.WELDER, inputs[0], output, processTime, 10, 0));
    }

    @Override
    public boolean registerLaserEngraverRecipe(ResourceLocation id, Ingredient input, ItemStack output, int processTime) {
        return registerRecipe(id, "laser_engraver", () -> ItemRecipeKind.recipe(ItemRecipes.LASER_ENGRAVER, input, output, processTime, 20, 0));
    }

    @Override
    public boolean registerPrecisionAssemblerRecipe(ResourceLocation id, Ingredient input, ItemStack output, int processTime) {
        return registerRecipe(id, "precision_assembler", () -> ItemRecipeKind.recipe(ItemRecipes.PRECISION_ASSEMBLER, input, output, processTime, 10, 0));
    }

    @Override
    public boolean registerPrecisionAssemblerRecipe(ResourceLocation id, Ingredient[] inputs, ItemStack output, int processTime) {
        if (inputs == null || inputs.length != 1) { LOGGER.error("Precision assembler recipe {} requires exactly one input; multi-input recipes are not supported by this API", id); return false; }
        return registerRecipe(id, "precision_assembler", () -> ItemRecipeKind.recipe(ItemRecipes.PRECISION_ASSEMBLER, inputs[0], output, processTime, 10, 0));
    }

    @Override
    public boolean registerVacuumFreezerRecipe(ResourceLocation id, Ingredient input, ItemStack output, int processTime) {
        return registerRecipe(id, "vacuum_freezer", () -> ItemRecipeKind.recipe(ItemRecipes.VACUUM_FREEZER, input, output, processTime, 30, 0));
    }

    @Override
    public boolean registerPlasmaFurnaceRecipe(ResourceLocation id, Ingredient input, ItemStack output, int processTime) {
        return registerRecipe(id, "plasma_furnace", () -> ItemRecipeKind.recipe(ItemRecipes.PLASMA_FURNACE, input, output, processTime, 100, 0));
    }

    @Override
    public boolean registerFusionReactorRecipe(ResourceLocation id, Ingredient input1, Ingredient input2, ItemStack output, long energyRequired, int processTime) {
        return registerRecipe(id, "fusion_reactor", () -> new FusionReactorRecipe("", input1, input2, output, processTime, energyRequired));
    }

    @Override
    @Deprecated(since = "0.1.10.14")
    public boolean registerMassFabricatorRecipe(ResourceLocation id, Ingredient input, ItemStack output, int processTime) {
        LOGGER.error("Mass fabricator recipe {} not registered: the Mass Fabricator makes UU-matter from EU and takes "
            + "items only as amplifiers; use registerMassFabricatorAmplifier(id, amplifier, euCredit)", id);
        return false;
    }

    @Override
    public boolean registerMassFabricatorAmplifier(ResourceLocation id, Ingredient amplifier, int euCredit) {
        if (amplifier == null || amplifier.isEmpty() || euCredit <= 0) {
            LOGGER.error("Mass fabricator amplifier {} needs amplifier items and a positive EU credit", id);
            return false;
        }
        return registerRecipe(id, "mass_fabricator", () -> new MassFabricatorRecipe("", amplifier, euCredit));
    }

    @Override
    @Deprecated(since = "0.1.10.14")
    public boolean registerReplicatorRecipe(ResourceLocation id, Ingredient input, ItemStack output, int processTime) {
        LOGGER.error("Replicator recipe {} not registered: the replicator copies scanned patterns for their UU-matter "
            + "price; set prices with a replication list, data/<namespace>/uu_replication/*.json", id);
        return false;
    }

    @Override
    @Deprecated(since = "0.1.10.14")
    public boolean registerScannerRecipe(ResourceLocation id, Ingredient input, ItemStack output, int processTime) {
        LOGGER.error("Scanner recipe {} not registered: the scanner records any item with a UU-matter price; prices "
            + "come from replication lists, data/<namespace>/uu_replication/*.json", id);
        return false;
    }

    @Override
    public boolean registerFluidRefiningRecipe(ResourceLocation id, Ingredient ingredient, FluidStack inputFluid, FluidStack outputFluid, int processTime, int energyPerTick) {
        return registerRecipe(id, "fluid_refining", () -> new FluidRefiningRecipe("", ingredient, inputFluid.getFluid(), null, outputFluid, processTime, energyPerTick));
    }

    private final Object syncLock = new Object();
    private volatile boolean isSyncing = false;

    @Override
    public void syncToRecipeManager() {
        synchronized (syncLock) {
            if (isSyncing) { LOGGER.debug("Recipe sync already in progress, skipping"); return; }
            isSyncing = true;
            try {
                MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
                if (server == null) { LOGGER.debug("Server not available, skipping recipe sync"); return; }
                RecipeManager recipeManager = server.getRecipeManager();
                if (recipeManager == null) { LOGGER.debug("RecipeManager is not available, skipping recipe sync"); return; }
                if (registeredRecipes.isEmpty()) return;
                Set<ResourceLocation> runtimeIds = registeredRecipes.keySet();
                List<RecipeHolder<?>> existingRecipes = recipeManager.getRecipes().stream()
                    .filter(h -> !runtimeIds.contains(h.id()))
                    .collect(Collectors.toList());
                int addedCount = 0;
                for (var entry : registeredRecipes.entrySet()) {
                    Recipe<?> recipe = entry.getValue().recipe();
                    if (recipe != null) { existingRecipes.add(new RecipeHolder<>(entry.getKey(), recipe)); addedCount++; }
                }
                recipeManager.replaceRecipes(existingRecipes);
                RecipeAPIImpl.invalidateStaticCache();
                LOGGER.info("Synced {} runtime recipes to RecipeManager (total: {})", addedCount, existingRecipes.size());
            } catch (Exception e) {
                LOGGER.error("Failed to sync recipes to RecipeManager: {}", e.getMessage(), e);
            } finally {
                isSyncing = false;
            }
        }
    }

    private boolean registerRecipe(ResourceLocation id, String type, RecipeFactory recipeFactory) {
        if (id == null) { LOGGER.error("Recipe ID cannot be null"); return false; }
        synchronized (syncLock) {
            if (registeredRecipes.containsKey(id)) { LOGGER.warn("Recipe {} is already registered, overwriting", id); }
            try {
                var recipe = recipeFactory.create();
                if (recipe == null) { LOGGER.warn("Recipe {} factory returned null, registration skipped", id); return false; }
                var previous = registeredRecipes.put(id, new RegisteredRecipe(type, recipe));
                if (previous == null) {
                    recipeTypeCounts.merge(type, 1, Integer::sum);
                } else if (!Objects.equals(previous.recipeType(), type)) {
                    decrementRecipeType(previous.recipeType());
                    recipeTypeCounts.merge(type, 1, Integer::sum);
                }
                LOGGER.info("Successfully registered {} recipe: {}", type, id);
                return true;
            } catch (Exception e) {
                LOGGER.error("Failed to register recipe {}: {}", id, e.getMessage(), e);
                return false;
            }
        }
    }

    private void decrementRecipeType(String type) {
        if (type == null) return;
        recipeTypeCounts.computeIfPresent(type, (ignored, count) -> count <= 1 ? null : count - 1);
    }

    @FunctionalInterface
    private interface RecipeFactory { Recipe<?> create(); }

    public record RegisteredRecipe(String recipeType, Recipe<?> recipe) {}
}
