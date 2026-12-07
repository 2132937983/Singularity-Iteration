package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.core.platform.neoforge.LegacyNbt;
import com.miophas.singularity_iteration.common.block.BlockStorageData;
import com.miophas.singularity_iteration.core.platform.neoforge.LegacyTransfer;

import com.miophas.singularity_iteration.core.prefab.blockentity.PersistentBlockEntity;

import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.common.blockentity.MachineConversion;
import com.miophas.singularity_iteration.core.prefab.inventory.MachineItemHandler;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotType;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_cells;
import com.miophas.singularity_iteration.core.runtime.upgrade.MachineUpgradeStats;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.machine.ISlotLayout;
import com.miophas.singularity_iteration.core.runtime.processing.OwnedFluidConversion;
import com.miophas.singularity_iteration.core.runtime.energy.ContainerToTank;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.List;

import org.jetbrains.annotations.Nullable;

/**
 * Block entity for the solar distiller.
 * This machine operates only on solar energy. It uses no EU and it has no voltage tier.
 *
 * Conditions for operation:
 * - The machine is in the Overworld.
 * - The time is between 6:20 and 17:45 (game time).
 * - The weather is clear (no rain and no snow).
 * - No block is directly above the machine.
 *
 * Every 80 ticks (4 seconds), the machine uses 1 mB of water and makes 1 mB of distilled water.
 */
@SuppressWarnings("null")
public class mio_icif_solar_distiller extends PersistentBlockEntity implements MenuProvider, com.miophas.singularity_iteration.core.api.machine.IProducerBlock {
    private final com.miophas.singularity_iteration.core.prefab.component.FluidAutomationComponent fluidAutomation =
        new com.miophas.singularity_iteration.core.prefab.component.FluidAutomationComponent(
            new com.miophas.singularity_iteration.core.prefab.component.FluidAutomationComponent.Host() {
                @Override public Level level() { return level; }
                @Override public BlockPos worldPosition() { return worldPosition; }
                @Override public IFluidHandler ownFluidHandler() { return getFluidHandlerCapability(null); }
                @Override public IFluidHandler adjacentFluidHandler(BlockPos pos, Direction side) {
                    return getAdjacentFluidHandler(pos, side);
                }
                @Override public com.miophas.singularity_iteration.core.api.machine.IMachineUpgradeStats upgradeStats() {
                    return upgradeStats;
                }
                @Override public void markUnsaved() { ContainerToTank.markUnsaved(mio_icif_solar_distiller.this); }
                @Override public void markNeighborUnsaved(BlockPos pos) {
                    com.miophas.singularity_iteration.core.prefab.component.FluidAutomationComponent
                        .markNeighborUnsaved(level, pos);
                }
            });


    private static final SlotLayout LAYOUT = SlotLayout.builder()
        .extra(2)
        .output(2)
        .upgrade(2)
        .build();

    // Slot indexes, in the builder call order: EXTRA=0-1, OUTPUT=2-3, UPGRADE=4-5.
    public static final int TOTAL_SLOTS = 6;
    public static final int WATER_INPUT_SLOT = 0;      // Water input slot (EXTRA)
    public static final int DISTILLED_INPUT_SLOT = 1;  // Distilled water input slot (EXTRA)
    public static final int WATER_OUTPUT_SLOT = 2;     // Water output slot (OUTPUT)
    public static final int DISTILLED_OUTPUT_SLOT = 3; // Distilled water output slot (OUTPUT)
    public static final int UPGRADE_SLOT_1 = 4;        // Upgrade slot 1 (UPGRADE)
    public static final int UPGRADE_SLOT_2 = 5;        // Upgrade slot 2 (UPGRADE)

    // Fluid capacities
    public static final int WATER_TANK_CAPACITY = 10000;          // Water tank: 10 buckets
    public static final int DISTILLED_TANK_CAPACITY = 10000;      // Distilled water tank: 10 buckets
    // Operation parameters
    public static final int PRODUCTION_INTERVAL = 80; // Makes 1 mB every 80 ticks
    public static final int FLUID_PER_CYCLE = 1;      // 1 mB for each cycle

    /** For recipe viewers: in daylight, {@link #FLUID_PER_CYCLE} mB of water becomes distilled water every {@link #PRODUCTION_INTERVAL} ticks. */
    public static List<MachineConversion> conversions() {
        return List.of(MachineConversion.of(mio_icif_blocks.SOLAR_DISTILLER.get())
            .fluidIn(FLUID_PER_CYCLE, Fluids.WATER).fluidOut(mio_icif_fluids.DISTILLEDWATER.get(), FLUID_PER_CYCLE)
            .time(PRODUCTION_INTERVAL)
            .note("conversion.siteration.solar_distiller.rate", FLUID_PER_CYCLE, MachineConversion.seconds(PRODUCTION_INTERVAL)).build());
    }

    // Operation time window. It is the same as the time window of the solar generator.
    public static final int GENERATION_START_TIME = 333;
    public static final int GENERATION_END_TIME = 11750;

    // Fluid storage
    protected final FluidTank waterTank;
    protected final FluidTank distilledTank;

    // Slot layout and item storage
    protected final SlotLayout slotLayout;
    protected MachineItemHandler itemHandler;

    // Progress
    private int progress = 0;
    // True when the machine operates
    protected boolean isWorking = false;

    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> isWorking ? 1 : 0;
                case 1 -> progress;
                case 2 -> waterTank.getFluidAmount();
                case 3 -> distilledTank.getFluidAmount();
                // 0.1.11.266: the group (see SolarDistillerMenu)
                case 4 -> getGroupSize();
                case 5 -> getGroupWorking();
                case 6, 7 -> half(getGroupWater(), index - 6);
                case 8, 9 -> half(getGroupWaterCapacity(), index - 8);
                case 10, 11 -> half(getGroupDistilled(), index - 10);
                case 12, 13 -> half(getGroupDistilledCapacity(), index - 12);
                case com.miophas.singularity_iteration.common.menu.producer.SolarDistillerMenu.SELF -> map()[0];
                case com.miophas.singularity_iteration.common.menu.producer.SolarDistillerMenu.REASON -> reason;
                default -> index > com.miophas.singularity_iteration.common.menu.producer.SolarDistillerMenu.SELF
                    && index < com.miophas.singularity_iteration.common.menu.producer.SolarDistillerMenu.REASON
                    ? map()[index - com.miophas.singularity_iteration.common.menu.producer.SolarDistillerMenu.SELF] : 0;
            };
        }

        @Override
        public void set(int index, int value) {}

        @Override
        public int getCount() { return com.miophas.singularity_iteration.common.menu.producer.SolarDistillerMenu.DATA_COUNT; }

        private int half(int value, int which) { return which == 0 ? value & 0xFFFF : value >>> 16; }
    };

    // Upgrade slot configuration
    @SuppressWarnings("unused")
    private int upgradeSlotStart = -1;
    @SuppressWarnings("unused")
    private int upgradeSlotCount = 0;
    private MachineUpgradeStats upgradeStats = MachineUpgradeStats.empty();

    public mio_icif_solar_distiller(BlockPos pos, BlockState state) {
        this(pos, state, mio_icif_block_entities.SOLAR_DISTILLER_ENTITY_TYPE.get());
    }

    public mio_icif_solar_distiller(BlockPos pos, BlockState state, BlockEntityType<?> type) {
        super(type, pos, state);

        this.slotLayout = LAYOUT;

        this.waterTank = new FluidTank(WATER_TANK_CAPACITY, fluidStack -> {
            if (fluidStack.isEmpty()) return true;
            return fluidStack.getFluid() == Fluids.WATER;
        }) {
            @Override protected void onContentsChanged() { ContainerToTank.markUnsaved(mio_icif_solar_distiller.this); }
        };

        this.distilledTank = new FluidTank(DISTILLED_TANK_CAPACITY, fluidStack -> {
            if (fluidStack.isEmpty()) return true;
            return fluidStack.getFluid() == mio_icif_fluids.DISTILLEDWATER.get();
        }) {
            @Override protected void onContentsChanged() { ContainerToTank.markUnsaved(mio_icif_solar_distiller.this); }
        };

        this.itemHandler = new MachineItemHandler(LAYOUT) {
            @Override
            protected void onContentsChanged(int slot) { setChanged(); }
        };
        this.itemHandler.setValidator((slot, stack, slotType) -> mio_icif_solar_distiller.this.isItemValidForSlot(slot, stack));

        setUpgradeSlots(UPGRADE_SLOT_1, 2);
    }

    private void setUpgradeSlots(int start, int count) {
        this.upgradeSlotStart = start;
        this.upgradeSlotCount = count;
    }

    private boolean isUpgradeSlot(int slot) {
        return slotLayout.isType(slot, SlotType.UPGRADE);
    }

    public MachineUpgradeStats getUpgradeStats() {
        return upgradeStats;
    }

    private void recalculateUpgradeStats() {
        int start = slotLayout.getStart(SlotType.UPGRADE);
        int count = slotLayout.getCount(SlotType.UPGRADE);
        this.upgradeStats = MachineUpgradeStats.fromInventory(itemHandler, start, count);
    }

    /**
     * Updates the machine logic one time each tick.
     */
    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_solar_distiller blockEntity) {
        if (!(level instanceof net.minecraft.server.level.ServerLevel server)
                || !server.getServer().isSameThread() || blockEntity.isRemoved()) return;

        blockEntity.recalculateUpgradeStats();
        // 0.1.11.266: the group shares its water and distilled water
        if (blockEntity.group == null || !blockEntity.group.valid()) DistillerGroup.build(blockEntity);
        blockEntity.group.tick(level.getGameTime());

        blockEntity.handleWaterBucketSlot();
        blockEntity.handleDistilledBucketSlot();

        boolean wasWorking = blockEntity.isWorking;
        blockEntity.isWorking = blockEntity.canWork(level, pos);

        if (blockEntity.isWorking) {
            blockEntity.progress = Math.min(PRODUCTION_INTERVAL, blockEntity.progress + 1);
            if (blockEntity.progress >= PRODUCTION_INTERVAL) {
                blockEntity.produceDistilledWater();
            }
        } else {
            blockEntity.progress = 0;
        }

        if (wasWorking != blockEntity.isWorking) {
            blockEntity.updateBlockState(blockEntity.isWorking);
        }

        blockEntity.handleFluidUpgrades();

        // 0.1.10.10 (D1): save mark only (setChanged() every tick also updated the six neighbours)
        com.miophas.singularity_iteration.core.runtime.TickMarks.saved(blockEntity);
    }

    /**
     * Checks if the machine can operate.
     */
    private boolean canWork(Level level, BlockPos pos) {
        reason = why(level, pos);
        return reason == REASON_WORKING;
    }

    /** 0.1.11.266: why it does not work (shown on the screen), or {@link #REASON_WORKING}. */
    public static final int REASON_WORKING = 0, REASON_DRY = 1, REASON_FULL = 2, REASON_DIMENSION = 3, REASON_WEATHER = 4, REASON_NIGHT = 5, REASON_COVERED = 6;
    private int reason = REASON_WORKING;
    public int getReason() { return reason; }

    private int why(Level level, BlockPos pos) {
        if (prepareDistillation().isEmpty()) return waterTank.getFluidAmount() < FLUID_PER_CYCLE ? REASON_DRY : REASON_FULL;

        // Check the dimension.
        if (level.dimension() != Level.OVERWORLD) return REASON_DIMENSION;

        // Check the weather.
        if (level.isRaining() || level.isThundering()) return REASON_WEATHER;

        // Check the time of day.
        long timeOfDay = level.getOverworldClockTime() % 24000;
        if (timeOfDay < GENERATION_START_TIME || timeOfDay > GENERATION_END_TIME) return REASON_NIGHT;

        // Check if a block blocks the sky.
        return level.canSeeSky(pos.above()) ? REASON_WORKING : REASON_COVERED;
    }

    /**
     * Prepares one cycle of distilled water production.
     */
    private java.util.Optional<OwnedFluidConversion.Prepared> prepareDistillation() {
        return OwnedFluidConversion.prepare(waterTank, new FluidStack(Fluids.WATER, FLUID_PER_CYCLE),
            distilledTank, new FluidStack(mio_icif_fluids.DISTILLEDWATER.get(), FLUID_PER_CYCLE), itemHandler, -1, ItemStack.EMPTY);
    }

    private void produceDistilledWater() {
        var operation = prepareDistillation();
        if (operation.isEmpty()) return;
        int before = progress;
        progress = 0;
        if (!operation.get().commit()) progress = before;
    }

    /**
     * Handles the water input slot. Moves the water from a water bucket or a water cell into the water tank. Moves the empty container to the water output slot.
     */
    private void handleWaterBucketSlot() {
        var input = itemHandler.getStackInSlot(WATER_INPUT_SLOT);
        if (input.isEmpty()) return;
        boolean cell = mio_icif_cells.isCellContainingFluid(input, Fluids.WATER);
        if (!cell && !input.is(Items.WATER_BUCKET)) {
            // 0.1.10.6: partly filled cells and water containers of other mods
            if (com.miophas.singularity_iteration.common.util.FluidContainerSlots.emptyInto(itemHandler, WATER_INPUT_SLOT, WATER_OUTPUT_SLOT, pooled() ? group.water() : waterTank, Fluids.WATER)) setChanged();
            return;
        }
        var single = input.copyWithCount(1);
        var content = cell ? mio_icif_cells.getCellFluid(single) : new FluidStack(Fluids.WATER, 1000);
        var empty = cell ? mio_icif_cells.getEmptyCellForStack(single) : new ItemStack(Items.BUCKET);
        // 0.1.11.266: in a group, the others take some of its water first, so the container fits when the group has room
        if (pooled()) group.makeRoom(this, mio_icif_solar_distiller::getWaterTank, content.getAmount());
        if (ContainerToTank.transfer(itemHandler, WATER_INPUT_SLOT, WATER_OUTPUT_SLOT, waterTank, content, empty)) setChanged();
    }

    /**
     * Handles the distilled water input slot. Fills an empty cell or an empty bucket from the distilled water tank. Moves the filled container to the distilled water output slot.
     */
    private void handleDistilledBucketSlot() {
        var input = itemHandler.getStackInSlot(DISTILLED_INPUT_SLOT);
        if (input.isEmpty()) return;
        boolean cell = mio_icif_cells.isEmptyCell(input);
        if (!cell && !input.is(Items.BUCKET)) return;
        var filled = cell ? mio_icif_cells.getFilledCellForFluidStack(mio_icif_fluids.DISTILLEDWATER.get())
            : new ItemStack(mio_icif_fluids.DISTILLEDWATER_BUCKET.get());
        if (filled.isEmpty()) return;
        var content = cell ? mio_icif_cells.getCellFluid(filled.copyWithCount(1)) : new FluidStack(mio_icif_fluids.DISTILLEDWATER.get(), 1000);
        // 0.1.11.266: in a group, the container is filled from the whole group
        if (pooled()) group.gather(this, mio_icif_solar_distiller::getDistilledTank, content.getAmount());
        if (ContainerToTank.drainToContainer(itemHandler, DISTILLED_INPUT_SLOT, DISTILLED_OUTPUT_SLOT, distilledTank, content, filled)) setChanged();
    }





    private void updateBlockState(boolean working) {
        if (level == null || level.isClientSide()) return;
        BlockState state = getBlockState();
        if (state.hasProperty(com.miophas.singularity_iteration.common.block.producer.mio_icif_block_solar_distiller.LIT)) {
            level.setBlock(worldPosition, state.setValue(
                com.miophas.singularity_iteration.common.block.producer.mio_icif_block_solar_distiller.LIT, working), 3);
        }
    }

    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        if (isUpgradeSlot(slot)) {
            return MioIcifAPI.instance().getItemAPI().isUpgrade(stack);
        }
        return switch (slot) {
            case WATER_INPUT_SLOT -> stack.is(Items.WATER_BUCKET) || mio_icif_cells.isCellContainingFluid(stack, Fluids.WATER)
                || com.miophas.singularity_iteration.common.util.FluidContainerSlots.holds(stack, Fluids.WATER);
            case DISTILLED_INPUT_SLOT -> stack.is(Items.BUCKET) || mio_icif_cells.isEmptyCell(stack);
            case WATER_OUTPUT_SLOT -> false; // Output only. Manual insertion is not permitted.
            case DISTILLED_OUTPUT_SLOT -> false; // Output only. Manual insertion is not permitted.
            default -> false;
        };
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.siteration.solar_distiller");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player player) {
        return new com.miophas.singularity_iteration.common.menu.producer.SolarDistillerMenu(id, playerInventory, this);
    }

    public ContainerData getContainerData() { return containerData; }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        fluidAutomation.save(tag, registries);
        tag.put("waterTank", BlockStorageData.saveInventory(waterTank, registries));
        tag.put("distilledTank", BlockStorageData.saveInventory(distilledTank, registries));
        tag.put("inventory", itemHandler.serializeNBT(registries));
        tag.putInt("progress", progress);
        tag.putBoolean("isWorking", isWorking);
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        fluidAutomation.load(tag, registries);
        if (tag.contains("waterTank")) LegacyNbt.readTank(waterTank, registries, tag.getCompoundOrEmpty("waterTank"));
        if (tag.contains("distilledTank")) LegacyNbt.readTank(distilledTank, registries, tag.getCompoundOrEmpty("distilledTank"));
        if (tag.contains("inventory")) itemHandler.deserializeNBT(registries, tag.getCompoundOrEmpty("inventory"));
        progress = Math.max(0, Math.min(PRODUCTION_INTERVAL, tag.getIntOr("progress", 0)));
        isWorking = tag.getBooleanOr("isWorking", false);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        // 0.1.10.17 (E-2): no client data. This used to send the whole save (inventory, tanks); the screen
        // gets those from its menu data, and nothing else reads them on the client.
        return new CompoundTag();
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) { loadAdditional(tag, registries); }

    // ==================== Capability ====================

    public IItemHandler getItemHandlerCapability(@Nullable Direction side) {
        return itemHandler;
    }

    public IItemHandler getItemHandler() {
        return itemHandler;
    }

    public IFluidHandler getFluidHandlerCapability(@Nullable Direction side) {
        return fluidHandler;
    }

    // ==================== 0.1.11.266: the group ====================

    /** The group this one is in (server; rebuilt when it is invalid). */
    DistillerGroup group;
    private IFluidHandler ownHandler;
    private DistillerGroup handlerGroup;
    private IFluidHandler groupHandler;

    /** Its own tanks alone, or the group's when it is in one: water in, distilled water out. */
    private IFluidHandler target() {
        DistillerGroup g = group;
        if (g == null || !g.valid() || g.size() < 2) {
            if (ownHandler == null) ownHandler = com.miophas.singularity_iteration.core.prefab.fluid.FluidTankGroup.inputOutput(waterTank, distilledTank);
            return ownHandler;
        }
        if (handlerGroup != g) {
            handlerGroup = g;
            groupHandler = com.miophas.singularity_iteration.core.prefab.fluid.FluidTankGroup.inputOutput(g.water(), g.distilled());
        }
        return groupHandler;
    }

    /** One handler for pipes to keep: it always goes to {@link #target()}, so a pipe that cached it follows the group. */
    private final IFluidHandler fluidHandler = new IFluidHandler() {
        @Override public int getTanks() { return target().getTanks(); }
        @Override public FluidStack getFluidInTank(int tank) { return target().getFluidInTank(tank); }
        @Override public int getTankCapacity(int tank) { return target().getTankCapacity(tank); }
        @Override public boolean isFluidValid(int tank, FluidStack stack) { return target().isFluidValid(tank, stack); }
        @Override public int fill(FluidStack resource, FluidAction action) { return target().fill(resource, action); }
        @Override public FluidStack drain(FluidStack resource, FluidAction action) { return target().drain(resource, action); }
        @Override public FluidStack drain(int maxDrain, FluidAction action) { return target().drain(maxDrain, action); }
    };

    /** 0.1.11.266: map cells: nothing, a member at rest, one at work, one with no open sky above. */
    public static final int CELL_NONE = 0, CELL_IDLE = 1, CELL_WORKING = 2, CELL_COVERED = 3;
    private long mapAt = Long.MIN_VALUE;
    private final int[] mapWords = new int[1 + com.miophas.singularity_iteration.common.menu.producer.SolarDistillerMenu.MAP_WORDS];

    /**
     * The map of the group for the screen, worked out once a tick: word 0 is this one's cell (x + 16 y), then two bits a
     * cell, {@link com.miophas.singularity_iteration.common.menu.producer.SolarDistillerMenu#MAP_W} by
     * {@link com.miophas.singularity_iteration.common.menu.producer.SolarDistillerMenu#MAP_H}, north up. The whole group
     * when it fits, else the cells round this one.
     */
    private int[] map() {
        long now = level == null ? 0 : level.getGameTime();
        if (now == mapAt) return mapWords;
        mapAt = now;
        java.util.Arrays.fill(mapWords, 0);
        int mw = com.miophas.singularity_iteration.common.menu.producer.SolarDistillerMenu.MAP_W, mh = com.miophas.singularity_iteration.common.menu.producer.SolarDistillerMenu.MAP_H;
        DistillerGroup g = group;
        List<mio_icif_solar_distiller> all = g != null && g.valid() ? g.members() : List.of(this);
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (var m : all) {
            minX = Math.min(minX, m.worldPosition.getX()); maxX = Math.max(maxX, m.worldPosition.getX());
            minZ = Math.min(minZ, m.worldPosition.getZ()); maxZ = Math.max(maxZ, m.worldPosition.getZ());
        }
        int ox = maxX - minX < mw ? minX : worldPosition.getX() - mw / 2 + 1;
        int oz = maxZ - minZ < mh ? minZ : worldPosition.getZ() - mh / 2 + 1;
        mapWords[0] = (worldPosition.getX() - ox) + mw * (worldPosition.getZ() - oz);
        for (var m : all) {
            int cx = m.worldPosition.getX() - ox, cz = m.worldPosition.getZ() - oz;
            if (cx < 0 || cz < 0 || cx >= mw || cz >= mh) continue;
            int cell = m.isWorking ? CELL_WORKING : m.reason == REASON_COVERED ? CELL_COVERED : CELL_IDLE;
            int i = cx + mw * cz;
            mapWords[1 + i / 8] |= cell << (2 * (i % 8));
        }
        return mapWords;
    }

    private boolean pooled() { DistillerGroup g = group; return g != null && g.valid() && g.size() > 1; }

    /** How many are in its group (1 alone). */
    public int getGroupSize() { DistillerGroup g = group; return g != null && g.valid() ? g.size() : 1; }
    /** How many of its group worked in the last tick. */
    public int getGroupWorking() { DistillerGroup g = group; return g != null && g.valid() && g.size() > 1 ? g.working() : isWorking ? 1 : 0; }
    public @Nullable DistillerGroup getGroup() { return group; }
    /** The group's water and distilled water, and room for how much (its own alone). */
    public int getGroupWater() { return target().getFluidInTank(0).getAmount(); }
    public int getGroupWaterCapacity() { return target().getTankCapacity(0); }
    public int getGroupDistilled() { return target().getFluidInTank(1).getAmount(); }
    public int getGroupDistilledCapacity() { return target().getTankCapacity(1); }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide()) regroup();
    }

    @Override
    public void setRemoved() {
        if (group != null) group.invalidate();
        super.setRemoved();
    }

    /** Its group and its neighbours' groups are looked for again on their next tick. */
    private void regroup() {
        if (group != null) group.invalidate();
        group = null;
        for (Direction side : DistillerGroup.SIDES) {
            BlockPos next = worldPosition.relative(side);
            if (level.isLoaded(next) && level.getBlockEntity(next) instanceof mio_icif_solar_distiller other && other.group != null) other.group.invalidate();
        }
    }

    /**
     * Runs the fluid automation upgrades.
     */
    private void handleFluidUpgrades() {
        fluidAutomation.runAutomation();
    }

    /**
     * Gets the fluid handler at the adjacent position.
     */
    @Nullable
    private IFluidHandler getAdjacentFluidHandler(BlockPos pos, @Nullable Direction side) {
        if (level == null || !level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) {
            return null;
        }
        BlockEntity target = level.getBlockEntity(pos);
        if (target == null) {
            return null;
        }
        return LegacyTransfer.legacyFluid(level.getCapability(Capabilities.Fluid.BLOCK, pos, side));
    }

    /**
     * Ejects fluids for the fluid ejector upgrade.
     */
    private void ejectFluids(IFluidHandler own, int upgradeCount) {
        fluidAutomation.ejectFluids(own, upgradeCount);
    }

    /**
     * Pulls fluids for the fluid pulling upgrade.
     */
    private void pullFluids(IFluidHandler own, int upgradeCount) {
        fluidAutomation.pullFluids(own, upgradeCount);
    }

    public FluidTank getWaterTank() { return waterTank; }
    public FluidTank getDistilledTank() { return distilledTank; }
    public int getProgress() { return progress; }
    public int getMaxProgress() { return PRODUCTION_INTERVAL; }
    public boolean isWorking() { return isWorking; }

    // ==================== IProducerBlock API ====================

    @Override
    public void forceStartWork() {
        this.isWorking = true;
        this.progress = Math.min(progress + 1, PRODUCTION_INTERVAL);
    }

    @Override
    public void forceStopWork() {
        this.isWorking = false;
        this.progress = 0;
    }

    @Override
    public int getUpgradeSlotStart() {
        return UPGRADE_SLOT_1;
    }

    @Override
    public int getUpgradeSlotCount() {
        return 2;
    }

    @Override
    public java.util.List<ItemStack> getUpgrades() {
        java.util.List<ItemStack> upgrades = new java.util.ArrayList<>();
        for (int i = UPGRADE_SLOT_1; i <= UPGRADE_SLOT_2; i++) {
            ItemStack stack = itemHandler.getStackInSlot(i);
            if (!stack.isEmpty()) {
                upgrades.add(stack);
            }
        }
        return upgrades;
    }

    @Override
    public int getBaseMaxProgress() {
        return PRODUCTION_INTERVAL;
    }

    @Override
    public long getEnergyPerTick() {
        return 0;
    }

    @Override
    public ISlotLayout getSlotLayout() {
        return slotLayout;
    }

    @Override
    public int getContainerSize() {
        return itemHandler.getSlots();
    }

    @Override
    public com.miophas.singularity_iteration.core.api.energy.IEnergyStorageAccess getEnergyStorage() {
        return null;
    }

    @Override
    public com.miophas.singularity_iteration.core.api.machine.IWorkCompleteCallback getWorkCompleteCallback() {
        return null;
    }

    @Override
    public long getEffectiveEnergyPerTick() {
        return 0;
    }

    @Override
    public long getTotalProcessed() {
        return 0;
    }

    /**
     * Combined fluid handler.
     */
}
