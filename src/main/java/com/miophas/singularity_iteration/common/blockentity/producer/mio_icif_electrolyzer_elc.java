package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.common.recipe.ItemRecipe;
import com.miophas.singularity_iteration.common.recipe.ItemRecipes;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_cells;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.api.energy.storage.EUApi;
import com.miophas.singularity_iteration.core.api.energy.storage.IEUEnergyStorage;
import com.miophas.singularity_iteration.core.runtime.processing.RecipeSlots;
import com.miophas.singularity_iteration.core.runtime.energy.ContainerToTank;
import java.util.Optional;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.recipe.mio_icif_SingleItemRecipeInput;
import com.miophas.singularity_iteration.core.runtime.processing.RecipeLookupCache;
import com.miophas.singularity_iteration.core.runtime.processing.RecipeProbe;
import net.minecraft.world.level.material.Fluids;

/**
 * Block entity for the electrolyzer.
 * It extends AbstractProcessingMachineBlockEntity.
 *
 * Behavior:
 * 1. It uses electricity to electrolyze water cells. It outputs empty cells.
 *    Electrolyzer recipes (recipe API, datapacks) add inputs: each gives its recipe output and
 *    stores ENERGY_PER_WATER_CELL like a water cell (the machine keeps its IC2 rate).
 * 2. It stores the energy as chemical energy, up to DEFAULT_CAPACITY EU.
 * 3. It outputs the chemical energy to adjacent blocks at a maximum of 32 EU/t.
 * 4. It sends energy to an adjacent machine only when that machine is not full.
 */
@SuppressWarnings("null")
public class mio_icif_electrolyzer_elc extends AbstractProcessingMachineBlockEntity {

    // Slot indexes. They must match the slot indexes in the GUI.
    public static final int INPUT_SLOT = 0; // Input: water cells
    public static final int OUTPUT_SLOT = 1; // Output: empty cells
    // Default energy settings. The values match the IC2 electrolyzer.
    public static final long DEFAULT_CAPACITY = 400L; // 10 EU/t x 20 ticks = 200 EU for one cell. The buffer holds 2 cells.
    public static final long DEFAULT_MAX_RECEIVE = 32L; // Maximum input: 32 EU/t
    public static final long DEFAULT_MAX_EXTRACT = 32L; // Maximum output: 32 EU/t
    public static final long ENERGY_PER_WATER_CELL = 200L; // One water cell uses 200 EU
    public static final long DEFAULT_ENERGY_PER_TICK = 10L; // Uses 10 EU per tick, the same as IC2

    // Stored chemical energy in EU.
    protected long chemicalEnergy = 0;

    /** electrolyzer recipes (recipe API, datapacks): more inputs, each stored like a water cell */
    private final RecipeLookupCache<
        mio_icif_SingleItemRecipeInput,
        ItemRecipe> recipes =
        RecipeLookupCache.of(ItemRecipes.ELECTROLYZER.type());

    // Energy paid toward the current water cell, in EU.
    protected long energyAccumulator = 0;
    // Legacy accumulator energy was already in ChemicalEnergy or had already been emitted.
    // It still owes cell consumption but must not be published as chemical energy a second time.
    protected long legacyCellCredit;
    private long uncertainOutput;
    private boolean scexProcessing, scexOutputting;

    public mio_icif_electrolyzer_elc(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.ELECTROLYZER.get(),
            DEFAULT_CAPACITY,
            DEFAULT_MAX_RECEIVE,
            DEFAULT_MAX_EXTRACT,
            20,
            LAYOUT,
            DEFAULT_ENERGY_PER_TICK,
            CableTier.LV);
    }

    private static final SlotLayout LAYOUT = SlotLayout.builder()
        .input(1)
        .output(1)
        .build();

    private static final Object ELECTROLYZABLE = new Object();

    @Override
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        return switch (slot) {
            case INPUT_SLOT -> mio_icif_cells.isCellContainingFluid(stack, Fluids.WATER)
                || RecipeProbe.test(level, ELECTROLYZABLE, stack, (l, s) -> {
                    // 0.1.11.300: shared per recipe generation; the work keeps its own memo (recipes)
                    var recipe = l.getRecipeManager().getRecipeFor(ItemRecipes.ELECTROLYZER.type(),
                        new mio_icif_SingleItemRecipeInput(s.copyWithCount(1)), l);
                    return recipe.isPresent() && !recipe.get().value().getResult().isEmpty();
                });
            case OUTPUT_SLOT -> false; // Players cannot put items into the output slot
            default -> false;
        };
    }

    @Override
    protected boolean canInsertItem(int slot, ItemStack stack, @Nullable Direction side) {
        if (!isItemValidForSlot(slot, stack)) {
            return false;
        }
        // Automation can insert only into the input slot.
        return slot == INPUT_SLOT;
    }

    /**
     * Checks if the electrolyzer can work.
     * Conditions:
     * 1. Energy is available in the buffer or from paid credit.
     * 2. The input slot contains a water cell.
     * 3. The output slot can accept the empty cell.
     * 4. The chemical energy storage has space for one cell of energy.
     */
    @Override
    protected boolean canWork() {
        if (scexProcessing || scexOutputting || uncertainOutput > 0 || prepareCell().isEmpty()) return false;
        long freshNeeded = freshNeeded();
        if (freshNeeded > chemicalRoom()) return false;
        return energyAccumulator >= freshNeeded || apiGetStoredEnergy() > 0;
    }

    /** EU that the current cell still adds to the chemical energy. */
    private long freshNeeded() { return ENERGY_PER_WATER_CELL - Math.min(ENERGY_PER_WATER_CELL, legacyCellCredit); }

    private long chemicalRoom() { return Math.max(0, DEFAULT_CAPACITY - chemicalEnergy); }

    /** It stores the energy of the water as chemical energy and gives it to the blocks next to it. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.output", DEFAULT_MAX_EXTRACT, SpecSheet.Unit.EU_PER_TICK, SpecSheet.Sense.UP_TO);
        out.detail("spec.mio_icif.per_operation", ENERGY_PER_WATER_CELL, SpecSheet.Unit.EU);
        out.detail("spec.mio_icif.chemical_storage", DEFAULT_CAPACITY, SpecSheet.Unit.EU);
    }

    /** No upgrade slots, thus no share of overclockers to set. */
    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        out.without("setting.mio_icif.overclock");
    }

    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        if (uncertainOutput > 0) {
            out.add(MachineProblem.of(MachineProblem.Cause.TRIPPED).about(Explain.about("saved_state")));
            return;
        }
        // any stored EU advances a cell: it does not wait for a full tick
        if (apiGetStoredEnergy() > 0) out.removeIf(p -> p.cause() == MachineProblem.Cause.NO_POWER);
        ItemStack input = itemHandler.getStackInSlot(INPUT_SLOT);
        if (input.isEmpty()) out.add(MachineProblem.of(MachineProblem.Cause.NO_INPUT).at(INPUT_SLOT));
        else if (prepareCell().isEmpty()) out.add(isItemValidForSlot(INPUT_SLOT, input) ? Explain.outputFull(itemHandler, OUTPUT_SLOT)
            : Explain.item(MachineProblem.Cause.NO_RECIPE, itemHandler, INPUT_SLOT));
        if (freshNeeded() > chemicalRoom()) out.add(MachineProblem.of(MachineProblem.Cause.STORE_FULL)
            .amount(chemicalEnergy, DEFAULT_CAPACITY, MachineProblem.Unit.EU));
    }

    /** The output of an electrolyzer recipe for {@code single}, if one matches. */
    protected Optional<ItemStack> recipeOutput(ItemStack single) {
        if (level == null || single.isEmpty()) return Optional.empty();
        var recipe = recipes.findValue(level, new mio_icif_SingleItemRecipeInput(single));
        return recipe == null || recipe.getResult().isEmpty() ? Optional.empty() : Optional.of(recipe.getResult().copy());
    }

    protected Optional<RecipeSlots.Prepared> prepareCell() {
        var input = itemHandler.getStackInSlot(INPUT_SLOT);
        if (input.isEmpty()) return Optional.empty();
        var single = input.copyWithCount(1);
        // A recipe for the item comes first (an add-on may electrolyze water cells differently).
        var output = recipeOutput(single);
        if (output.isPresent()) return RecipeSlots.prepare(itemHandler, INPUT_SLOT, 1, new int[]{OUTPUT_SLOT}, List.of(output.get()));
        if (!mio_icif_cells.isCellContainingFluid(single, Fluids.WATER)) return Optional.empty();
        var contents = mio_icif_cells.getCellFluid(single);
        if (contents.isEmpty()) return Optional.empty();
        var empty = mio_icif_cells.getEmptyCellForStack(single);
        if (empty.isEmpty() || empty.getCount() != 1) return Optional.empty();
        return RecipeSlots.prepare(itemHandler, INPUT_SLOT, 1, new int[]{OUTPUT_SLOT}, List.of(empty));
    }

    /**
     * Uses electricity to process a water cell.
     * The machine adds energy to the accumulator each tick.
     * At 200 EU it converts one water cell into an empty cell and stores the energy as chemical energy.
     */
    @Override
    protected void doWork() {
        if (!canWork()) { stopWork(); return; }
        var prepared = prepareCell();
        if (prepared.isEmpty()) { stopWork(); return; }
        scexProcessing = true;
        try {
            long legacyUsed = Math.min(ENERGY_PER_WATER_CELL, legacyCellCredit);
            long freshNeeded = ENERGY_PER_WATER_CELL - legacyUsed;
            if (energyAccumulator < freshNeeded) {
                long debit = Math.min(freshNeeded - energyAccumulator,
                    Math.min(DEFAULT_ENERGY_PER_TICK, Math.max(0, apiGetStoredEnergy())));
                if (debit <= 0 || apiUseEnergy(debit, true) != debit) { stopWork(); return; }
                long paid = apiUseEnergy(debit, false);
                if (paid < 0 || paid > debit) throw new IllegalStateException("Invalid owned electrolyzer debit");
                energyAccumulator += paid;
                ContainerToTank.markUnsaved(this);
            }
            isWorking = true;
            if (energyAccumulator < freshNeeded) return;
            long oldChemical = chemicalEnergy, oldCredit = energyAccumulator, oldLegacy = legacyCellCredit;
            chemicalEnergy += freshNeeded; energyAccumulator -= freshNeeded; legacyCellCredit -= legacyUsed;
            progress = 0;
            // All account state is visible before owned inventory notifications.
            if (!prepared.get().commit()) {
                chemicalEnergy = oldChemical; energyAccumulator = oldCredit; legacyCellCredit = oldLegacy;
                stopWork();
            } else {
                countFinishedOperation();   // 0.1.11.3: closes the work cycle with its completion callbacks
            }
            ContainerToTank.markUnsaved(this);
        } finally { scexProcessing = false; }
    }

    @Override
    protected void updateProgress() {
        // The paid credit, rather than the generic scheduler, defines progress.
        long legacy = Math.min(ENERGY_PER_WATER_CELL, legacyCellCredit);
        long fresh = Math.min(ENERGY_PER_WATER_CELL - legacy, energyAccumulator);
        progress = (int) ((legacy + fresh) * 20 / ENERGY_PER_WATER_CELL);
    }

    /**
     * Runs one server tick.
     */
    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_electrolyzer_elc blockEntity) {
        if (level.isClientSide()) {
            return;
        }

        // The parent tick does the energy input and processing logic.
        AbstractProcessingMachineBlockEntity.tick(level, pos, state, blockEntity);

        // Send chemical energy to adjacent machines.
        blockEntity.outputChemicalEnergy();

    }

    /**
     * Sends chemical energy to adjacent machines.
     * The machine sends energy only to neighbors that are not full.
     */
    private void outputChemicalEnergy() {
        if (!(level instanceof ServerLevel server) || !server.getServer().isSameThread()
                || scexOutputting || scexProcessing || uncertainOutput > 0 || chemicalEnergy <= 0
                || !canWorkRedstone()) return;   // 0.1.11.446: a stopped machine gives nothing out
        long budget = DEFAULT_MAX_EXTRACT;
        for (Direction direction : Direction.values()) {
            if (budget <= 0 || chemicalEnergy <= 0) break;
            var adjacent = worldPosition.relative(direction);
            if (!server.getChunkSource().hasChunk(adjacent.getX() >> 4, adjacent.getZ() >> 4)) continue;
            var target = server.getCapability(EUApi.SIDED, adjacent, direction.getOpposite());
            if (target == null || target == energyStorage) continue;
            long capacity = target.getCapacity(), stored = target.getAmount();
            if (stored < 0 || capacity <= stored) continue;
            long delivered = offerChemical(target, Math.min(budget, capacity - stored));
            budget -= delivered;
            if (delivered > 0) {
                var neighbor = server.getBlockEntity(adjacent);
                if (neighbor != null) ContainerToTank.markUnsaved(neighbor);
            }
        }
    }

    protected long offerChemical(IEUEnergyStorage target, long limit) {
        if (scexOutputting || scexProcessing || uncertainOutput > 0 || limit <= 0 || chemicalEnergy <= 0) return 0;
        long offered = Math.min(chemicalEnergy, limit);
        scexOutputting = true;
        chemicalEnergy -= offered; uncertainOutput = offered;
        ContainerToTank.markUnsaved(this);
        try {
            long accepted = target.receive(offered, false);
            if (accepted < 0 || accepted > offered) throw new IllegalStateException("Invalid electrolyzer target acceptance");
            chemicalEnergy += offered - accepted; uncertainOutput = 0;
            ContainerToTank.markUnsaved(this);
            return accepted;
        } finally { scexOutputting = false; }
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        chemicalEnergy = s.io("ChemicalEnergy", chemicalEnergy);
        uncertainOutput = s.io("scex_uncertain_output", uncertainOutput);
        if (s.loading()) {
            CompoundTag tag = s.tag();
            chemicalEnergy = Math.max(0, chemicalEnergy);
            uncertainOutput = Math.max(0, uncertainOutput);
            if (tag.contains("scex_electrolysis_version")) {
                energyAccumulator = Math.max(0, tag.getLong("EnergyAccumulator"));
                legacyCellCredit = Math.max(0, tag.getLong("scex_legacy_cell_credit"));
            } else {
                energyAccumulator = 0;
                legacyCellCredit = Math.max(0, tag.getLong("EnergyAccumulator"));
            }
            updateProgress();
        }
        if (s.saving()) {
            CompoundTag tag = s.tag();
            tag.putLong("EnergyAccumulator", energyAccumulator);
            tag.putInt("scex_electrolysis_version", 1);
            tag.putLong("scex_legacy_cell_credit", legacyCellCredit);
        }
    }

    // ==================== Getters ====================

    public long getChemicalEnergy() {
        return chemicalEnergy;
    }

    public long getMaxChemicalEnergy() {
        return DEFAULT_CAPACITY;
    }

    public boolean isCharging() {
        return isWorking;
    }

    public boolean isDischarging() {
        return chemicalEnergy > 0;
    }
}