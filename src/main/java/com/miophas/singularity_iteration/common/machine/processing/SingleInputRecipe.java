package com.miophas.singularity_iteration.common.machine.processing;

import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.common.recipe.mio_icif_SingleItemRecipeInput;
import com.miophas.singularity_iteration.core.runtime.processing.RecipeProbe;
import com.miophas.singularity_iteration.core.runtime.processing.RecipeLookupCache;
import com.miophas.singularity_iteration.common.recipe.ItemRecipeKind;
import com.miophas.singularity_iteration.common.recipe.ItemRecipe;
import com.miophas.singularity_iteration.common.processing.ProcessStatus;
import com.miophas.singularity_iteration.core.prefab.inventory.MachineItemHandler;
import com.miophas.singularity_iteration.core.runtime.processing.RecipeSlots;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.372 (architecture audit P3): the recipe step of a machine with one input slot and one output slot: find the
 * recipe, check that the output fits, report why it waits, and settle one operation in a single inventory commit.
 *
 * <p>Before this, each of the six pilot machines wrote these steps itself, and they had drifted: the macerator and the
 * electric furnace checked the output slot by item only, while their screens checked item and components, so a
 * machine could start an operation it could not finish. Every check here goes through {@link RecipeSlots}, which
 * compares item and components and respects the slot limit; "can work", the status and the settlement now agree.
 *
 * @param <R> the recipe value type
 */
public final class SingleInputRecipe<R extends Recipe<?>> {
    /** {@link #blocker} result when nothing stops the next operation. */
    public static final int READY = -1;

    /** Finds the recipe for the input stack (normally through a per-machine {@code RecipeLookupCache}). */
    @FunctionalInterface
    public interface Lookup<R extends Recipe<?>> {
        Optional<RecipeHolder<R>> find(Level level, ItemStack input);
    }

    /** How many input items one operation takes. */
    @FunctionalInterface
    public interface Consumed<R> {
        int of(R recipe);
    }

    /** The item stack one operation gives. Never modified by this class. */
    @FunctionalInterface
    public interface Result<R> {
        ItemStack of(R recipe, HolderLookup.Provider registries);
    }

    /** One operation of the recipe found for the current input. */
    public record Operation<R extends Recipe<?>>(RecipeHolder<R> recipe, int consumed, ItemStack result) {
        public List<ItemStack> results() {
            return List.of(result);
        }
    }

    /** Whether any recipe takes the item, whatever its count: what the input slot lets in. */
    @FunctionalInterface
    public interface Accepts {
        boolean test(Level level, ItemStack stack);
    }

    /**
     * 0.1.11.415: the step of a machine that runs one kind of {@link ItemRecipe}. It remembers the recipe of the last
     * input; the input check is shared by all machines ({@link RecipeProbe}).
     */
    public static SingleInputRecipe<ItemRecipe> of(ItemRecipeKind<ItemRecipe> kind, int inputSlot, int outputSlot) {
        RecipeLookupCache<mio_icif_SingleItemRecipeInput, ItemRecipe> memo = RecipeLookupCache.of(kind.type());
        return new SingleInputRecipe<>(inputSlot, outputSlot, (level, input) -> memo.find(level, new mio_icif_SingleItemRecipeInput(input)),
            (level, stack) -> RecipeProbe.has(level, kind.type(), stack, mio_icif_SingleItemRecipeInput::new),
            ItemRecipe::getIngredientCount, (recipe, registries) -> recipe.getResult());
    }

    private final int inputSlot;
    private final int[] outputSlots;
    private final Accepts accepts;
    private final Lookup<R> lookup;
    private final Consumed<R> consumed;
    private final Result<R> result;

    public SingleInputRecipe(int inputSlot, int outputSlot, Lookup<R> lookup, Accepts accepts, Consumed<R> consumed, Result<R> result) {
        this.accepts = accepts;
        this.inputSlot = inputSlot;
        this.outputSlots = new int[]{outputSlot};
        this.lookup = lookup;
        this.consumed = consumed;
        this.result = result;
    }

    /** True when the input slot takes {@code stack}. */
    public boolean accepts(@Nullable Level level, ItemStack stack) {
        return level != null && !stack.isEmpty() && accepts.test(level, stack);
    }

    public int inputSlot() {
        return inputSlot;
    }

    public int outputSlot() {
        return outputSlots[0];
    }

    /** The output slots as one array, shared: never modify it. */
    public int[] outputSlots() {
        return outputSlots;
    }

    /** The operation for the current input, or empty without input, without a recipe or with an empty result. */
    public Optional<Operation<R>> operation(@Nullable Level level, MachineItemHandler inventory) {
        if (level == null) return Optional.empty();
        ItemStack input = inventory.getStackInSlot(inputSlot);
        if (input.isEmpty()) return Optional.empty();
        var found = lookup.find(level, input);
        if (found.isEmpty()) return Optional.empty();
        R recipe = found.get().value();
        ItemStack out = result.of(recipe, level.registryAccess());
        if (out == null || out.isEmpty()) return Optional.empty();
        return Optional.of(new Operation<>(found.get(), Math.max(1, consumed.of(recipe)), out));
    }

    /** True when the input holds enough items and the result fits the output slot. Copies nothing. */
    public boolean fits(MachineItemHandler inventory, Operation<R> operation) {
        return RecipeSlots.fits(inventory, inputSlot, operation.consumed(), outputSlots, operation.results());
    }

    /** True when one operation can run now (energy and redstone are the machine's business). */
    public boolean ready(@Nullable Level level, MachineItemHandler inventory) {
        var operation = operation(level, inventory);
        return operation.isPresent() && fits(inventory, operation.get());
    }

    /** Why the next operation cannot run; null when nothing about the items stops it. */
    public @Nullable MachineProblem problem(@Nullable Level level, MachineItemHandler inventory) {
        ItemStack input = inventory.getStackInSlot(inputSlot);
        if (level == null || input.isEmpty()) return MachineProblem.of(MachineProblem.Cause.NO_INPUT).at(inputSlot);
        var operation = operation(level, inventory);
        if (operation.isEmpty()) return Explain.item(MachineProblem.Cause.NO_RECIPE, inventory, inputSlot);
        if (input.getCount() < operation.get().consumed()) return Explain.tooFew(inventory, inputSlot, operation.get().consumed());
        return fits(inventory, operation.get()) ? null : Explain.outputFull(inventory, outputSlots);
    }

    /** {@link #problem} as a {@link ProcessStatus} code; {@link #READY} when nothing stops the next operation. */
    public int blocker(@Nullable Level level, MachineItemHandler inventory) {
        MachineProblem problem = problem(level, inventory);
        return problem == null ? READY : ProcessStatus.of(problem.cause());
    }

    /**
     * Takes the input and puts the result in one commit. Returns the operation that ran, or empty when it could not run
     * (nothing is changed then).
     */
    public Optional<Operation<R>> finishOne(@Nullable Level level, MachineItemHandler inventory) {
        var operation = operation(level, inventory);
        if (operation.isEmpty()) return Optional.empty();
        var prepared = RecipeSlots.prepare(inventory, inputSlot, operation.get().consumed(), outputSlots, operation.get().results());
        return prepared.isPresent() && prepared.get().commit() ? operation : Optional.empty();
    }
}
