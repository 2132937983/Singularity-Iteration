package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.common.recipe.ItemRecipes;
import com.miophas.singularity_iteration.common.recipe.SeparationRecipe;
import com.miophas.singularity_iteration.common.recipe.mio_icif_SingleItemRecipeInput;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import com.miophas.singularity_iteration.common.processing.ProcessStatus;
import com.miophas.singularity_iteration.core.runtime.TickMarks;
import com.miophas.singularity_iteration.core.runtime.processing.RecipeLookupCache;
import com.miophas.singularity_iteration.core.runtime.processing.RecipeProbe;
import com.miophas.singularity_iteration.core.runtime.processing.RecipeSlots;
import java.util.Collections;

/**
 * Block entity for the electric centrifuge.
 * It uses electricity to make heat and uses the heat to process items.
 * Slots: 1 input + 3 outputs + 1 battery + 4 upgrades = 9 slots.
 *
 * Heat rules:
 * - The machine stores a maximum of 5000 HU.
 * - 1 EU makes 1 HU.
 * - 0.1.11.455: it works from the first tick; the rotor adds up to {@link #ROTOR_BONUS} as it runs up.
 * - A recipe uses 48 EU/t and takes 300 ticks (500 before 0.1.11.455).
 * - The machine accepts MV-tier energy.
 */
@SuppressWarnings("null")
public class mio_icif_centrifuge_elc extends AbstractProcessingMachineBlockEntity {
    // Per-call-site recipe memo: canWork() runs every tick, getRecipeFor is a linear scan.
    private final RecipeLookupCache<mio_icif_SingleItemRecipeInput, SeparationRecipe> recipeCache2 = RecipeLookupCache.of(ItemRecipes.CENTRIFUGE.type());

    private static final SlotLayout LAYOUT = SlotLayout.builder()
        .input(1)
        .output(3)
        .battery()
        .upgrade(4)
        .build();

    // Total number of slots.
    public static final int SLOT_COUNT = 9;
    // Index of the input slot.
    public static final int INPUT_SLOT = 0;
    // Indexes of the 3 output slots.
    public static final int OUTPUT_SLOT_1 = 1;
    public static final int OUTPUT_SLOT_2 = 2;
    public static final int OUTPUT_SLOT_3 = 3;
    // Index of the battery slot.
    public static final int BATTERY_SLOT = 4;
    // First index of the 4 upgrade slots.
    public static final int UPGRADE_SLOT_START = 5;

    // Default energy settings. The values match the IC2 centrifuge.
    public static final long DEFAULT_CAPACITY = 24000L;
    public static final long DEFAULT_MAX_RECEIVE = 128L; // MV tier input limit
    public static final long DEFAULT_MAX_EXTRACT = 0L;
    public static final int DEFAULT_WORK_TIME = 300; // 15 seconds (500 ticks before 0.1.11.455)
    public static final long DEFAULT_ENERGY_PER_TICK = 48L; // 48 EU/t, the same as the IC2 centrifuge

    // Heat system settings.
    public static final int MAX_HEAT = 5000; // Maximum heat: 5000 HU
    public static final int HEAT_PER_EU = 1; // 1 EU makes 1 HU
    public static final int HEAT_GENERATION_RATE = 40; // Heat made per tick (HU); 4 before 0.1.11.455: a hot recipe waited 50 seconds
    public static final int HEAT_COOLING_RATE = 1; // Heat lost per tick when there is nothing to do (HU)
    public static final int MIN_HEAT_FOR_WORK = 5000; // Minimum heat to start processing (HU)

    // Current stored heat in HU.
    protected int heatStorage;

    /**
     * Constructor for the BlockEntityType.Builder.
     */
    public mio_icif_centrifuge_elc(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.CENTRIFUGE_ELC_ENTITY_TYPE.get(),
            DEFAULT_CAPACITY,
            DEFAULT_MAX_RECEIVE,
            DEFAULT_MAX_EXTRACT,
            DEFAULT_WORK_TIME,
            LAYOUT,
            DEFAULT_ENERGY_PER_TICK,
            CableTier.MV);

        this.heatStorage = 0;
    }

    @Override
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        return slot == INPUT_SLOT ? isProcessable(stack) : acceptsCommonSlot(slot, stack);
    }

    /**
     * Checks if the item can be processed.
     * The check uses the recipe system.
     */
    private boolean isProcessable(ItemStack stack) {
        if (stack.isEmpty() || level == null) {
            return false;
        }
        // 0.1.11.300: shared, any count
        return RecipeProbe.has(level, ItemRecipes.CENTRIFUGE.type(), stack, mio_icif_SingleItemRecipeInput::new);
    }

    /**
     * Gets the centrifuge recipe that matches the input item.
     */
    private Optional<SeparationRecipe> getRecipe(ItemStack input) {
        if (level == null || input.isEmpty()) {
            return Optional.empty();
        }
        mio_icif_SingleItemRecipeInput recipeInput = new mio_icif_SingleItemRecipeInput(input);
        return recipeCache2.find(level, recipeInput)
            .map(RecipeHolder::value);
    }

    /**
     * Checks if automation can insert the item into the slot.
     */
    @Override
    protected boolean canInsertItem(int slot, ItemStack stack, @Nullable Direction side) {
        // Automation cannot insert into output slots.
        if (slot >= OUTPUT_SLOT_1 && slot <= OUTPUT_SLOT_3) {
            return false;
        }

        // Battery slot: accept only batteries.
        if (slot == BATTERY_SLOT) {
            return isBattery(stack);
        }

        // Input slot: accept only items that have a recipe.
        if (slot == INPUT_SLOT) {
            return isProcessable(stack);
        }

        // Automation cannot insert into other slots, for example upgrade slots.
        return false;
    }

    /**
     * Checks if the progress must go back to zero.
     * This occurs when the input slot is empty or the input has no recipe.
     */
    @Override
    protected boolean shouldResetProgress() {
        ItemStack input = itemHandler.getStackInSlot(INPUT_SLOT);
        // Input slot is empty: reset the progress.
        if (input.isEmpty()) {
            return true;
        }
        // No recipe matches the input: reset the progress.
        return !isProcessable(input);
    }

    @Override
    protected boolean canWork() {
        var input = itemHandler.getStackInSlot(INPUT_SLOT);
        if (input.isEmpty() || !hasEnoughEnergy() || heatStorage < requiredHeat()) return false;   // 0.1.11.114: the recipe's own minimum heat
        return RecipeSlots.fits(itemHandler, INPUT_SLOT, 1,
            getOutputSlots(), getProcessingResults(input));
    }

    /**
     * Gets the output items of the recipe for the input.
     * @param input the input item
     * @return the list of output items, or an empty list if no recipe matches
     */
    private List<ItemStack> getProcessingResults(ItemStack input) {
        Optional<SeparationRecipe> recipe = getRecipe(input);
        if (recipe.isPresent()) {
            return recipe.get().getAllResults();
        }
        // No recipe matches: return an empty list.
        return Collections.emptyList();
    }

    @Override
    protected void doWork() {
        // Use energy. Stop if the machine does not have sufficient energy.
        if (!consumeEnergy()) {
            stopWork();
            return;
        }

        isWorking = true;

        // Finish the recipe when the progress is complete.
        if (progress >= maxProgress) {
            finishProcessing();
        }
    }

    /**
     * Completes the recipe and puts the outputs into the 3 output slots.
     */
    private void finishProcessing() {
        var input = itemHandler.getStackInSlot(INPUT_SLOT);
        var plan = RecipeSlots.prepare(itemHandler, INPUT_SLOT, 1,
            getOutputSlots(), getProcessingResults(input));
        if (plan.isEmpty()) { stopWork(); return; }
        int completedProgress = progress;
        progress = 0; // An inventory observer must never save completed work against the next input.
        if (!plan.get().commit()) { progress = completedProgress; stopWork(); return; }
        finishWork();
        if (canWork()) isWorking = true;
    }

    /**
     * Runs one server tick.
     */
    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_centrifuge_elc blockEntity) {
        if (level.isClientSide()) {
            return;
        }

        if (blockEntity.recipeTicks() != blockEntity.timedFor) blockEntity.updateProcessingParameters();
        // Update the heat system.
        blockEntity.updateHeat();

        // The parent tick does the processing, progress and battery slot logic.
        AbstractProcessingMachineBlockEntity.tick(level, pos, state, blockEntity);
        blockEntity.turnRotor();   // 0.1.11.114

        // Update the LIT block state to show if the machine is working.
        blockEntity.syncLit(level, pos, state, StandardMachineBlock.LIT);   // 0.1.10.38: off after LIT_OFF_DELAY idle ticks
    }

    /**
     * Updates the heat system.
     * - With power, the machine converts energy into heat until it reaches the maximum.
     * - Without power, the machine loses heat each tick.
     */
    private void updateHeat() {
        // 0.1.11.114: the heater runs only while the centrifuge has something to do (input with a recipe and room for
        // the output, not stopped by redstone or a remote switch); it used to heat whenever it had power
        int before = heatStorage;
        // 0.1.11.455: past the recipe's own heat it goes on only from a well filled buffer; on a short supply the rotor comes first
        boolean spare = energyStorage.getAmount() * 2 >= energyStorage.getCapacity();
        if (wantsHeat() && heatStorage < (spare ? MAX_HEAT : requiredHeat()) && hasEnoughEnergy()) {
            int heat = (int) Math.min(Math.min(HEAT_GENERATION_RATE, MAX_HEAT - heatStorage), energyStorage.getAmount());
            if (heat > 0) {
                apiUseEnergy(heat, false);
                heatStorage += heat;
                heatChanged(before);
            }
        } else if (!wantsHeat() && heatStorage > 0) {
            heatStorage = Math.max(0, heatStorage - HEAT_COOLING_RATE);
            heatChanged(before);
        }
    }

    // ---- 0.1.11.114 (processing overhaul M7): the recipe's heat and the centrifuge rotor ----

    /**
     * A thermal centrifuge heats the charge so its minerals separate, then spins it so they settle by density. Each
     * recipe says how hot (clay 250 HU, cobblestone 100, the crushed ores 500 to 4,000; 5,000 when it says nothing): the
     * centrifuge starts once that heat is reached. The
     * rotor has inertia like the cyclone macerator's: +10 % a second while it works, −5 % a second otherwise. 0.1.11.455:
     * it runs at its rated speed from the start and a fast rotor adds up to {@link #ROTOR_BONUS} more work at the same
     * power; before, a slow rotor took work away. At full speed it turns 12,000 rpm
     * at a 10 cm radius, about 16,000 g.
     */
    public static final double SPIN_UP_PER_TICK = 0.10 / 20, COAST_PER_TICK = 0.05 / 20, FULL_RPM = 12_000, RADIUS_M = 0.10;
    public static final double ROTOR_BONUS = 0.5;

    /** The recipe time that the present length of an operation stands for. */
    private int timedFor;

    /**
     * 0.1.11.446: the time that the recipe of the input asks for, the stock time where it names none. Every recipe ran in 500 ticks, also Heavy
     * Water, for which the recipe, its recipe page and the handbook say 1,200.
     */
    private int recipeTicks() {
        return level == null ? DEFAULT_WORK_TIME : getRecipe(itemHandler.getStackInSlot(INPUT_SLOT)).map(SeparationRecipe::getProcessingTime).orElse(DEFAULT_WORK_TIME);
    }

    @Override
    protected void updateProcessingParameters() {
        timedFor = recipeTicks();
        maxProgress = cycleScaledTicks(timedFor);
        if (level != null) progress = Math.min(progress, maxProgress);   // before the level is there, the recipe is not known
    }

    private double rotorSpeed;

    /** The heat the current input needs (HU): the recipe's minimum, 5,000 without input. */
    public int requiredHeat() {
        return getRecipe(itemHandler.getStackInSlot(INPUT_SLOT)).map(SeparationRecipe::need).orElse(MIN_HEAT_FOR_WORK);
    }

    /** Something to heat for: input with a recipe, room for the output, not stopped by redstone or a remote switch. */
    private boolean wantsHeat() {
        if (level == null || !canWorkRedstone()) return false;
        ItemStack input = itemHandler.getStackInSlot(INPUT_SLOT);
        return !input.isEmpty() && getRecipe(input).isPresent()
            && RecipeSlots.fits(itemHandler, INPUT_SLOT, 1, getOutputSlots(), getProcessingResults(input));
    }

    public double getRotorSpeed() { return rotorSpeed; }

    /** 0.1.11.286: past one operation a tick it runs several in the same tick, more with a fast rotor. */
    @Override
    protected boolean parallelCapable() {
        return true;
    }

    /** 0.1.11.295: the batch of one tick in one step (one recipe lookup, one inventory change), as the macerator does. */
    @Override
    protected int runParallelOperations(int operations, long energyPerOperation) {
        ItemStack input = itemHandler.getStackInSlot(INPUT_SLOT);
        if (input.isEmpty()) return 0;
        List<ItemStack> results = getProcessingResults(input);
        if (results.isEmpty()) return 0;
        return settleBatch(operations, energyPerOperation, INPUT_SLOT, 1, getOutputSlots(), results);
    }

    @Override
    protected double momentumBonus() { return ROTOR_BONUS; }

    @Override
    protected double momentumLevel() { return rotorSpeed; }

    /** Rotor speed (rpm). */
    public double rpm() { return FULL_RPM * rotorSpeed; }

    /** Relative centrifugal force (g): ω² r / g. */
    public double relativeCentrifugalForce() {
        double omega = rpm() * 2 * Math.PI / 60;
        return omega * omega * RADIUS_M / 9.81;
    }

    /** Once a tick after production: the rotor speeds up while the centrifuge works, coasts down otherwise. */
    private void turnRotor() {
        double before = rotorSpeed;
        rotorSpeed = isWorking() ? Math.min(1, rotorSpeed + SPIN_UP_PER_TICK) : Math.max(0, rotorSpeed - COAST_PER_TICK);
        if (rotorSpeed != before && (rotorSpeed == 0 || rotorSpeed == 1)) setChanged();
    }

    /** It heats itself before it works; the recipe sets how much heat it needs. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.time", DEFAULT_WORK_TIME, SpecSheet.Unit.TICKS, SpecSheet.Sense.BY_RECIPE);
        out.detail("spec.mio_icif.per_operation", (double) energyPerTick * DEFAULT_WORK_TIME, SpecSheet.Unit.EU, SpecSheet.Sense.BY_RECIPE);
        out.main("spec.mio_icif.heat_needed", MIN_HEAT_FOR_WORK, SpecSheet.Unit.HU, SpecSheet.Sense.UP_TO);
        out.detail("spec.mio_icif.heater", HEAT_GENERATION_RATE / (double) HEAT_PER_EU, SpecSheet.Unit.EU_PER_TICK, SpecSheet.Sense.UP_TO);
        out.detail("spec.mio_icif.spin_up", 1 / SPIN_UP_PER_TICK, SpecSheet.Unit.TICKS);
    }

    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        ItemStack input = itemHandler.getStackInSlot(INPUT_SLOT);
        if (input.isEmpty()) { out.add(MachineProblem.of(MachineProblem.Cause.NO_INPUT).at(INPUT_SLOT)); return; }
        if (getRecipe(input).isEmpty()) { out.add(Explain.item(MachineProblem.Cause.NO_RECIPE, itemHandler, INPUT_SLOT)); return; }
        if (!RecipeSlots.fits(itemHandler, INPUT_SLOT, 1, getOutputSlots(), getProcessingResults(input))) out.add(Explain.outputFull(itemHandler, getOutputSlots()));
        if (heatStorage < requiredHeat())
            out.add(MachineProblem.of(MachineProblem.Cause.WARMING).amount(heatStorage, requiredHeat(), MachineProblem.Unit.HU));
    }

    /** Why the centrifuge runs, heats or stands (a {@link com.miophas.singularity_iteration.common.processing.ProcessStatus} code). */
    public int processStatus() {
        if (level == null) return ProcessStatus.NO_INPUT;
        if (!canWorkRedstone()) return ProcessStatus.stopped(this);
        ItemStack input = itemHandler.getStackInSlot(INPUT_SLOT);
        if (input.isEmpty()) return ProcessStatus.NO_INPUT;
        if (getRecipe(input).isEmpty()) return ProcessStatus.NO_RECIPE;
        if (!RecipeSlots.fits(itemHandler, INPUT_SLOT, 1, getOutputSlots(), getProcessingResults(input)))
            return ProcessStatus.OUTPUT_FULL;
        if (heatStorage < requiredHeat()) return hasEnoughEnergy()
            ? ProcessStatus.HEATING : ProcessStatus.NO_POWER;
        if (isWorking()) return ProcessStatus.RUNNING;
        // 0.1.11.174: idle with everything ready means it starts on the next tick; "not enough power" only when it is short
        return hasEnoughEnergy() ? ProcessStatus.RUNNING : ProcessStatus.NO_POWER;
    }

    /**
     * 0.1.10.38: a heat change is saved with a light mark. The full setChanged() (comparators; it also wakes the idle machine)
     * comes only when canWork can change (MIN_HEAT_FOR_WORK crossed) or the comparator output changes. It used to run on
     * every tick of heating up and cooling down.
     */
    private void heatChanged(int before) {
        int need = requiredHeat();   // 0.1.11.114: the recipe's heat (it was the fixed 5,000), so a sleeping centrifuge wakes when it is reached
        boolean work = (before >= need) != (heatStorage >= need);
        if (work || heatSignal(before) != heatSignal(heatStorage)) setChanged();
        else TickMarks.saved(this);
    }

    /** The heat part (0-8) of the comparator output (the comparator of StandardMachines.CENTRIFUGE). */
    public static int heatSignal(int heat) {
        return heat * 8 / MAX_HEAT;
    }

    /**
     * 0.1.10.38: canWork depends on the inventory, the stored energy and the heat; heat wakes the machine when it crosses
     * MIN_HEAT_FOR_WORK (heatChanged). The heat itself keeps changing while the machine sleeps (tick runs updateHeat first).
     */
    @Override
    protected boolean idleSleepAllowed() {
        return rotorSpeed <= 0;   // 0.1.11.114: a turning rotor keeps it awake (the heat is updated every tick, asleep too)
    }

    /**
     * Gets the current stored heat in HU.
     */
    public int getHeatStorage() {
        return heatStorage;
    }

    /**
     * Gets the maximum heat in HU.
     */
    public int getMaxHeat() {
        return MAX_HEAT;
    }

    /**
     * Gets the heat as a percentage (0-100) for the GUI.
     */
    public int getHeatProgress() {
        return (heatStorage * 100) / MAX_HEAT;
    }

    /**
     * Gets the item in the input slot.
     */
    public ItemStack getInputItem() {
        return itemHandler.getStackInSlot(INPUT_SLOT);
    }

    /**
     * Gets the item in an output slot.
     * @param index the output index (0-2)
     */
    public ItemStack getOutputItem(int index) {
        if (index >= 0 && index < 3) {
            return itemHandler.getStackInSlot(OUTPUT_SLOT_1 + index);
        }
        return ItemStack.EMPTY;
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        heatStorage = s.io("heat_storage", heatStorage);
        rotorSpeed = s.io("centrifuge_speed", rotorSpeed);
        if (s.loading()) {
            rotorSpeed = Math.max(0, Math.min(1, rotorSpeed));
        }
    }

    /** 0.1.11.448: what the machine does now, for its sound. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        out.speed(getRotorSpeed());
        if (getMaxHeat() > 0) out.heat((double) getHeatStorage() / getMaxHeat());
        ItemStack input = itemHandler.getStackInSlot(INPUT_SLOT);
        var results = isWorking() ? getProcessingResults(input) : List.<ItemStack>of();   // 0.1.11.456
        if (!results.isEmpty()) showWork(out, input, 1, results.getFirst());
    }

    /** 0.1.11.455: a short supply slows it down instead of stopping it, and running on adds work. */
    @Override
    protected boolean followsSupply() { return true; }
}
