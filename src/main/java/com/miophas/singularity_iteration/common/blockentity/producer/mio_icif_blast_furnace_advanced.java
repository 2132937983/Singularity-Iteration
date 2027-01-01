package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.common.machine.processing.WarmRun;
import com.miophas.singularity_iteration.core.runtime.machine.RunReport;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.common.recipe.mio_icif_ModRecipes;
import com.miophas.singularity_iteration.core.runtime.NeighbourCaps;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractHeatBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.core.api.capability.IMioIcifCapabilities;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_cells;
import com.miophas.singularity_iteration.common.recipe.blast_furnace.mio_icif_BlastFurnaceRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.item.upgrade.mio_icif_upgrade;
import com.miophas.singularity_iteration.common.recipe.blast_furnace.mio_icif_BlastFurnaceRecipeInput;
import com.miophas.singularity_iteration.common.registry.BlockEntityCapabilities;
import com.miophas.singularity_iteration.core.runtime.TickMarks;
import com.miophas.singularity_iteration.core.runtime.processing.RecipeLookupCache;
import com.miophas.singularity_iteration.core.runtime.processing.RecipeSlots;
import java.util.List;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.items.IItemHandler;

@SuppressWarnings("null")
public class mio_icif_blast_furnace_advanced extends AbstractHeatBlockEntity implements BlockEntityCapabilities.ItemOwner, BlockEntityCapabilities.FluidOwner, BlockEntityCapabilities.HeatOwner {
    // Per-call-site recipe memo: canWork() runs every tick, getRecipeFor is a linear scan.
    private final RecipeLookupCache<mio_icif_BlastFurnaceRecipeInput, mio_icif_BlastFurnaceRecipe> recipeCache1 = new RecipeLookupCache<>(mio_icif_ModRecipes.BLAST_FURNACE.typeHolder());
    private final RecipeLookupCache<mio_icif_BlastFurnaceRecipeInput, mio_icif_BlastFurnaceRecipe> recipeCache2 = new RecipeLookupCache<>(mio_icif_ModRecipes.BLAST_FURNACE.typeHolder());

    private static final SlotLayout LAYOUT = SlotLayout.builder()
        .input(1)
        .output(2)
        .extra(2)
        .upgrade(2)
        .build();

    public static final int INPUT_SLOT = 0;
    public static final int OUTPUT_SLOT_1 = 1;
    public static final int OUTPUT_SLOT_2 = 2;
    public static final int AIR_CELL_SLOT = 3;
    public static final int EMPTY_CELL_SLOT = 4;
    public static final int UPGRADE_SLOT_START = 5;
    public static final int UPGRADE_SLOT_COUNT = 2;
    public static final int TOTAL_SLOTS = 7;

    public static final int HEAT_CAPACITY = 50000;
    public static final int HEAT_STORAGE_CAPACITY = 50100;
    public static final int MAX_HEAT_RECEIVE = 1000;
    public static final int MAX_HEAT_EXTRACT = 0;
    public static final int MAX_TEMP = 1000;
    public static final float HEAT_LOSS_FACTOR = 0.0f;

    public static final int AIR_TANK_CAPACITY = 8000;
    public static final int AIR_PER_TICK = 1;

    public static final int BASE_OPERATION_TICKS = 6000;
    public static final int AIR_PER_OPERATION = 6000;

    public static final int BLAST_PROCESS_SPEED = 7;   // 3 before 0.1.11.455: twice as fast, for half the air
    private final WarmRun run = new WarmRun();

    protected final FluidTank airTank;

    private int progress;
    private int maxProgress;

    private boolean isWorking;


    public mio_icif_blast_furnace_advanced(BlockPos pos, BlockState state) {
        super(mio_icif_block_entities.BLAST_FURNACE_ADVANCED_ENTITY_TYPE.get(), pos, state, HEAT_STORAGE_CAPACITY, MAX_HEAT_RECEIVE, MAX_HEAT_EXTRACT,
              20, MAX_TEMP, HEAT_LOSS_FACTOR);

        this.progress = 0;
        this.maxProgress = BASE_OPERATION_TICKS;
        this.isWorking = false;

        this.slotLayout = LAYOUT;
        this.itemHandler = createItemHandler(LAYOUT);
        this.itemHandler.setValidator((slot, stack, slotType) -> mio_icif_blast_furnace_advanced.this.isItemValidForSlot(slot, stack));

        this.airTank = new FluidTank(AIR_TANK_CAPACITY, fluidStack ->
            fluidStack.getFluid() == mio_icif_fluids.AIR.get());
    }

    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        if (isUpgradeSlot(slot)) {
            return stack.getItem() instanceof mio_icif_upgrade;
        }
        return switch (slot) {
            case INPUT_SLOT -> isValidBlastFurnaceInput(stack);
            case OUTPUT_SLOT_1, OUTPUT_SLOT_2 -> false;
            case AIR_CELL_SLOT -> mio_icif_cells.isCellContainingFluid(stack, mio_icif_fluids.AIR.get());
            case EMPTY_CELL_SLOT -> false;
            default -> false;
        };
    }

    private boolean isValidBlastFurnaceInput(ItemStack stack) {
        if (level == null || stack.isEmpty()) return false;
        var recipeManager = level.getRecipeManager();
        var input = new mio_icif_BlastFurnaceRecipeInput(stack);
        return recipeCache1.find(level, input).isPresent();
    }

    private Direction getFrontSide() {
        BlockState state = getBlockState();
        if (state.hasProperty(BlockStateProperties.FACING)) {
            return state.getValue(BlockStateProperties.FACING);
        }
        return Direction.NORTH;
    }

    @Override
    public IMioIcifCapabilities.IHeatStorage getHeatStorageCapability(@Nullable Direction side) {
        if (side == null || side == getFrontSide()) {
            return heatStorage;
        }
        return null;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_blast_furnace_advanced blockEntity) {
        if (level.isClientSide()) {
            return;
        }

        blockEntity.recalculateUpgradeStats();

        blockEntity.heatup();

        blockEntity.handleAirCellSlot();

        mio_icif_BlastFurnaceRecipe recipe = blockEntity.getMatchingRecipe();
        int airPerTick = recipe != null ? blockEntity.airPerTick(recipe) : 0;

        if (blockEntity.canWorkRedstone() && recipe != null && blockEntity.isHot() && blockEntity.canOperate(recipe, airPerTick)) {
            blockEntity.isWorking = true;
            blockEntity.progress += blockEntity.run.step(level.getGameTime(), blockEntity.progressPerTick());
            blockEntity.maxProgress = recipe.getDuration();

            blockEntity.airTank.drain(airPerTick, IFluidHandler.FluidAction.EXECUTE);

            if (blockEntity.progress >= recipe.getDuration()) {
                blockEntity.progress = 0;
                blockEntity.run.finished();
                blockEntity.operate(recipe);
            }
        } else {
            blockEntity.isWorking = false;
            if (recipe == null || !blockEntity.isHot()) {
                blockEntity.progress = 0;
            }
        }

        blockEntity.syncLit(blockEntity.isWorking);   // 0.1.11.362: off only after a pause (LitLamp)

        blockEntity.handleAutomationUpgrades();

        // 0.1.10.10 (D1): save mark only (setChanged() every tick also updated the six neighbours)
        TickMarks.saved(blockEntity);
    }

    private void heatup() {
        int heatRequested = 0;
        int gainHU = 0;

        boolean hasInput = !itemHandler.getStackInSlot(INPUT_SLOT).isEmpty();
        boolean hasProgress = progress >= 1;
        boolean hasRedstone = isRedstonePowered();

        if ((hasInput || hasProgress || hasRedstone) && heatStorage.getHeatStored() <= HEAT_CAPACITY) {
            heatRequested = (int) (HEAT_CAPACITY - heatStorage.getHeatStored() + 100);
        }

        if (heatRequested > 0) {
            Direction frontDir = getFrontSide();
            BlockPos frontPos = worldPosition.relative(frontDir);

            IMioIcifCapabilities.IHeatStorage frontHeat = NeighbourCaps.at(this,
                IMioIcifCapabilities.HEAT_STORAGE_BLOCK, frontPos, frontDir.getOpposite());

            if (frontHeat != null && frontHeat.canExtractHeat()) {
                long available = frontHeat.getHeatStored();
                long toDraw = Math.min(heatRequested, available);
                long drawn = frontHeat.extractHeat(toDraw, false);
                if (drawn > 0) {
                    long received = heatStorage.receiveHeat(drawn, false);
                    gainHU = (int) received;
                    if (received < drawn) {
                        frontHeat.receiveHeat(drawn - received, false);
                    }
                }
            }

            if (gainHU == 0) {
                heatStorage.consumeHeatInternal(1, false);
            }
        } else {
            heatStorage.consumeHeatInternal(1, false);
        }
        heating = gainHU > 0;
    }

    /** Heat came in during the last tick (not saved). */
    private boolean heating;

    private int airPerTick(mio_icif_BlastFurnaceRecipe recipe) {
        return Math.max(1, (int) Math.ceil(recipe.getAirCostPerTick() * getProcessingCostMultiplier()));
    }

    private int progressPerTick() {
        return (1 + BLAST_PROCESS_SPEED) * getProcessingSpeedMultiplier();
    }

    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.redstone("heats");
        out.main("spec.mio_icif.heat_needed", HEAT_CAPACITY, SpecSheet.Unit.HU);
        out.main("spec.mio_icif.time", BASE_OPERATION_TICKS / (double) (1 + BLAST_PROCESS_SPEED), SpecSheet.Unit.TICKS, SpecSheet.Sense.BY_RECIPE);
        out.detail("spec.mio_icif.air_use", AIR_PER_TICK, SpecSheet.Unit.MILLIBUCKETS_PER_TICK, SpecSheet.Sense.BY_RECIPE);
        out.detail("spec.mio_icif.air_tank", AIR_TANK_CAPACITY, SpecSheet.Unit.MILLIBUCKETS);
    }

    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        if (!canWorkRedstone())
            out.add(MachineProblem.of(upgradeStats.isRedstoneInverted() ? MachineProblem.Cause.REDSTONE_WAIT : MachineProblem.Cause.REDSTONE_STOP));
        var recipe = getMatchingRecipe();
        if (recipe == null) {
            out.add(mio_icif_blast_furnace.noRecipe(level, itemHandler, INPUT_SLOT));
            return;
        }
        if (!isHot()) out.add(MachineProblem.of(heating ? MachineProblem.Cause.WARMING : MachineProblem.Cause.NO_HEAT)
            .amount(getHeatStored(), HEAT_CAPACITY, MachineProblem.Unit.HU));
        int air = airPerTick(recipe), step = Math.max(1, progressPerTick());
        if (airTank.getFluidAmount() < air) {
            long ticks = Math.max(1, (recipe.getDuration() - progress + step - 1) / step);
            out.add(Explain.noFluid(Explain.name(mio_icif_fluids.AIR.get()), airTank.getFluidAmount(), air * ticks));
        }
        if (!RecipeSlots.fits(itemHandler, INPUT_SLOT, recipe.getIngredientCount(), OUTPUTS, results(recipe)))
            out.add(Explain.outputFull(itemHandler, OUTPUTS));
    }

    private void handleAirCellSlot() {
        ItemStack cellStack = itemHandler.getStackInSlot(AIR_CELL_SLOT);
        if (cellStack.isEmpty() || !mio_icif_cells.isCellContainingFluid(cellStack, mio_icif_fluids.AIR.get())) {
            return;
        }

        int fillable = airTank.fill(new FluidStack(mio_icif_fluids.AIR.get(), 1000), IFluidHandler.FluidAction.SIMULATE);
        if (fillable < 1000) {
            return;
        }

        ItemStack currentEmptyCellSlot = itemHandler.getStackInSlot(EMPTY_CELL_SLOT);
        ItemStack emptyCell = mio_icif_cells.getEmptyCellForStack(cellStack);
        if (emptyCell.isEmpty()) emptyCell = new ItemStack(mio_icif_cells.CELL_EMPTY.get());
        if (!currentEmptyCellSlot.isEmpty()) {
            if (!ItemStack.isSameItemSameComponents(currentEmptyCellSlot, emptyCell) ||   // 0.1.11.375: components too
                currentEmptyCellSlot.getCount() >= currentEmptyCellSlot.getMaxStackSize()) {
                return;
            }
        }

        int filled = airTank.fill(new FluidStack(mio_icif_fluids.AIR.get(), 1000), IFluidHandler.FluidAction.EXECUTE);
        if (filled >= 1000) {
            cellStack.shrink(1);
            if (currentEmptyCellSlot.isEmpty()) {
                itemHandler.setStackInSlot(EMPTY_CELL_SLOT, emptyCell);
            } else {
                currentEmptyCellSlot.grow(1);
            }
            setChanged();
        }
    }

    private boolean isRedstonePowered() {
        if (level == null) return false;
        return level.hasNeighborSignal(worldPosition);
    }

    public boolean isHot() {
        return heatStorage.getHeatStored() >= HEAT_CAPACITY;
    }

    @Nullable
    private mio_icif_BlastFurnaceRecipe getMatchingRecipe() {
        ItemStack input = itemHandler.getStackInSlot(INPUT_SLOT);
        if (input.isEmpty() || level == null) {
            return null;
        }

        var recipeManager = level.getRecipeManager();
        var recipeInput = new mio_icif_BlastFurnaceRecipeInput(input);
        return recipeCache2.find(level, recipeInput).map(r -> r.value()).orElse(null);
    }

    private boolean canOperate(mio_icif_BlastFurnaceRecipe recipe, int airPerTick) {
        if (airTank.getFluidAmount() < airPerTick) {
            return false;
        }

        // 0.1.11.375: item and components, the slot limit and the input count, as the settlement below checks them
        return RecipeSlots.fits(itemHandler, INPUT_SLOT, recipe.getIngredientCount(), OUTPUTS, results(recipe));
    }

    private static final int[] OUTPUTS = {OUTPUT_SLOT_1, OUTPUT_SLOT_2};

    private static List<ItemStack> results(mio_icif_BlastFurnaceRecipe recipe) {
        return List.of(recipe.getResult(), recipe.getSecondaryResult());
    }

    private void operate(mio_icif_BlastFurnaceRecipe recipe) {
        // 0.1.11.375: input and both outputs in one commit. Before, an output of the same item with other components (a
        // renamed stack, say) was grown, so the steel took that stack's name.
        var operation = RecipeSlots.prepare(itemHandler, INPUT_SLOT, recipe.getIngredientCount(), OUTPUTS, results(recipe));
        if (operation.isPresent() && operation.get().commit()) setChanged();
    }

    @Override
    protected int[] getOutputSlots() {
        return new int[]{OUTPUT_SLOT_1, OUTPUT_SLOT_2, EMPTY_CELL_SLOT};
    }

    public ItemStackHandler getItemHandler() {
        return itemHandler;
    }

    public IFluidHandler getAirTank() {
        return airTank;
    }

    public int getAirAmount() {
        return airTank.getFluidAmount();
    }

    public int getAirCapacity() {
        return airTank.getCapacity();
    }

    public int getProgress() {
        return progress;
    }

    public int getMaxProgress() {
        return maxProgress;
    }

    public long getHeatStored() {
        return Math.min(heatStorage.getHeatStored(), HEAT_CAPACITY);
    }

    public int getHeatCapacity() {
        return HEAT_CAPACITY;
    }

    public boolean isWorking() {
        return isWorking;
    }

    public IItemHandler getItemHandlerCapability(@Nullable Direction side) {
        return new SidedItemHandler(side);
    }

    private boolean canInsertItem(int slot, ItemStack stack, @Nullable Direction side) {
        if (side == null) return true;

        if (side == getFrontSide()) return false;

        if (side == Direction.DOWN) return false;

        if (slot == INPUT_SLOT && isValidBlastFurnaceInput(stack)) {
            return true;
        }

        if (side.getAxis().isHorizontal() && slot == AIR_CELL_SLOT && mio_icif_cells.isCellContainingFluid(stack, mio_icif_fluids.AIR.get())) {
            return true;
        }

        return false;
    }

    private boolean canExtractItem(int slot, @Nullable Direction side) {
        if (side == null) return true;

        if (side == getFrontSide()) return false;

        if (slot == OUTPUT_SLOT_1 || slot == OUTPUT_SLOT_2) {
            return true;
        }

        if (slot == EMPTY_CELL_SLOT) {
            return true;
        }

        return false;
    }

    @Override
    public IFluidHandler getFluidHandlerCapability(@Nullable Direction side) {
        return airTank;
    }

    private class SidedItemHandler implements IItemHandler {
        private final Direction side;

        public SidedItemHandler(@Nullable Direction side) {
            this.side = side;
        }

        @Override
        public int getSlots() {
            return itemHandler.getSlots();
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            return itemHandler.getStackInSlot(slot);
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            if (!canInsertItem(slot, stack, side)) {
                return stack;
            }
            return itemHandler.insertItem(slot, stack, simulate);
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (!canExtractItem(slot, side)) {
                return ItemStack.EMPTY;
            }
            return itemHandler.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return itemHandler.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return itemHandler.isItemValid(slot, stack);
        }
    }

    /** 0.1.11.455: the time left, the operations a minute and what running on adds. */
    @Override
    public RunReport runReport() {
        return run.report(level == null ? 0 : level.getGameTime(), progress, maxProgress, isWorking ? progressPerTick() : 0);
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        run.state(s);
        s.items("inventory", itemHandler);
        s.tank("airTank", airTank);
        progress = s.io("progress", progress, StateIO.PLACE);
        isWorking = s.io("isWorking", isWorking);
    }

    /** 0.1.11.456: what is seen in its window. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        mio_icif_BlastFurnaceRecipe recipe = isWorking ? getMatchingRecipe() : null;
        if (recipe == null) return;
        ItemStack input = itemHandler.getStackInSlot(INPUT_SLOT);
        out.work(input, recipe.getResult(), (double) progress / Math.max(1, recipe.getDuration()), recipe.getDuration() / (progressPerTick() * (1 + run.bonus(level.getGameTime()))),
            input.getCount() < 2 * recipe.getIngredientCount());
    }
}
