package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.core.platform.neoforge.LegacyNbt;
import com.miophas.singularity_iteration.common.block.BlockStorageData;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.util.FluidContainerSlots;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.api.upgrade.tile.UpgradableProperty;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.Set;

/**
 * <p><b>EN:</b> Cropmatron (IC2 Experimental). It scans one position of the 9 x 3 x 9 area each tick
 * ({@link com.miophas.singularity_iteration.core.runtime.crop.CropScanCursor}) and supplies the
 * crop there: fertilizer (+90 nutrients below 100), water (to 200) and Weed-EX (to 150), 10 EU each;
 * it also wets dry farmland. The scan cursor and both tanks are saved. 0.1.8.1: the WORKING state
 * stays on for {@link #WORKING_HOLD_TICKS} after the last supply.
 * <p><b>ZH:</b> 作物监护机（IC2 Experimental）。每 tick 扫描 9 × 3 × 9 区域中的一个位置并为该处作物补给：肥料（营养低于 100 时 +90）、
 * 水（补到 200）与除草剂（补到 150），各 10 EU；还会湿润干燥的耕地。扫描游标与两个储罐都会保存。0.1.8.1：最后一次补给后 WORKING 状态保持
 * {@link #WORKING_HOLD_TICKS} tick。
 * <p><b>JA:</b> 作物管理機（IC2 Experimental）。毎 tick、9 × 3 × 9 範囲の 1 か所を走査し、そこの作物に補給する：肥料（栄養 100 未満で +90）、
 * 水（200 まで）、除草剤（150 まで）、各 10 EU。乾いた耕地も湿らせる。走査カーソルと 2 つのタンクは保存される。0.1.8.1：最後の補給から
 * {@link #WORKING_HOLD_TICKS} tick の間 WORKING 状態を保つ。
 */
@SuppressWarnings("null")
public class mio_icif_matron_elc extends AbstractProcessingMachineBlockEntity implements com.miophas.singularity_iteration.common.area.WorkAreaProvider {

    // 对齐 1.7.10 TileEntityCropmatron：肥料 7 格 + 除草剂容器 7 格 + 水容器输入/输出各 1 格。
    // 1.7.10 原版不支持升级；此处升级槽 4 格与电池槽 1 格均为本项目有意保留的扩展。
    private static final SlotLayout LAYOUT = SlotLayout.builder()
        .battery()
        .extra(1)
        .extra(1)
        .extra(7)
        .extra(7)
        .upgrade(4)
        .build();
    public static final int SLOT_BATTERY = 0;
    public static final int SLOT_WATER_CELL_INPUT = 1;
    public static final int SLOT_WATER_CELL_OUTPUT = 2;
    public static final int SLOT_FERTILIZER_START = 3;
    public static final int SLOT_FERTILIZER_COUNT = 7;
    public static final int SLOT_WEEDEX_START = 10;
    public static final int SLOT_WEEDEX_COUNT = 7;
    public static final int SLOT_UPGRADE_START = 17;
    public static final int TOTAL_SLOTS = 21;
    public static final long DEFAULT_CAPACITY = 10000L; // IC2 2.8 Cropmatron: 10 000 EU, tier 1
    public static final long DEFAULT_MAX_RECEIVE = 32L;
    public static final long DEFAULT_MAX_EXTRACT = 0L;
    public static final int DEFAULT_WORK_TIME = 10;
    public static final long DEFAULT_ENERGY_PER_TICK = 1L;
    public static final int WATER_CAPACITY = 2000;
    // 对齐 IC2 2.8 自动施用 applyWeedEx：一次补到 150（手动施用上限为 100）
    public static final int WEED_CONTROL_LIMIT = 150;
    public static final int HERBICIDE_VALUE = 50;
    public static final long MIN_START_ENERGY = 31L;
    public static final int SCAN_RADIUS = com.miophas.singularity_iteration.core.runtime.crop.CropScanCursor.RADIUS;
    public static final int SCAN_VOLUME = com.miophas.singularity_iteration.core.runtime.crop.CropScanCursor.VOLUME;
    protected final FluidTank waterTank;
    protected final FluidTank weedExTank;
    private final IFluidHandler fluidPorts;
    private int scanIndex;
    public FluidTank getWeedExTank() { return weedExTank; }


    private final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> (int) energyStorage.getAmount();
                case 1 -> (int) energyStorage.getCapacity();
                case 2 -> waterTank.getFluidAmount();
                case 3 -> waterTank.getCapacity();
                case 4 -> weedExTank.getFluidAmount();
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {}

        @Override
        public int getCount() {
            return 5;
        }
    };

    public mio_icif_matron_elc(BlockPos pos, BlockState state) {
        this(pos, state, mio_icif_block_entities.MATRON_ELC_ENTITY_TYPE.get());
    }

    public mio_icif_matron_elc(BlockPos pos, BlockState state, BlockEntityType<?> type) {
        super(pos, state, type,
            DEFAULT_CAPACITY,
            DEFAULT_MAX_RECEIVE,
            DEFAULT_MAX_EXTRACT,
            DEFAULT_WORK_TIME,
            LAYOUT,
            DEFAULT_ENERGY_PER_TICK,
            CableTier.LV);

        this.waterTank = new FluidTank(WATER_CAPACITY, fluidStack -> 
            fluidStack.getFluid().isSame(net.minecraft.world.level.material.Fluids.WATER)) {
                @Override protected void onContentsChanged() { setChanged(); }
            };
        this.weedExTank = new FluidTank(2000, fluid -> fluid.getFluid().isSame(
            com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids.WEED_EX.get())) {
                @Override protected void onContentsChanged() { setChanged(); }
            };
        this.fluidPorts = new com.miophas.singularity_iteration.core.prefab.fluid.FluidTankGroup(java.util.List.of(
            new com.miophas.singularity_iteration.core.prefab.fluid.FluidTankGroup.Tank(waterTank, com.miophas.singularity_iteration.core.prefab.fluid.FluidTankGroup.Role.INPUT_ONLY),
            new com.miophas.singularity_iteration.core.prefab.fluid.FluidTankGroup.Tank(weedExTank, com.miophas.singularity_iteration.core.prefab.fluid.FluidTankGroup.Role.INPUT_ONLY)));
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.siteration.matron");
    }

    public ContainerData getContainerData() {
        return dataAccess;
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new com.miophas.singularity_iteration.common.menu.producer.MatronElcMenu(
            containerId, playerInventory, this);
    }

    @Override
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        if (slot == SLOT_BATTERY) return isBattery(stack);
        if (slot == SLOT_WATER_CELL_INPUT) return isWaterCell(stack);
        if (slot == SLOT_WATER_CELL_OUTPUT) return false;
        if (slot >= SLOT_FERTILIZER_START && slot < SLOT_FERTILIZER_START + SLOT_FERTILIZER_COUNT) {
            return isFertilizerItem(stack);
        }
        if (slot >= SLOT_WEEDEX_START && slot < SLOT_WEEDEX_START + SLOT_WEEDEX_COUNT) {
            return isWeedExCell(stack);
        }
        if (slot >= SLOT_UPGRADE_START && slot < TOTAL_SLOTS) {
            return isSuitableUpgrade(stack);
        }
        return false;
    }

    /** 扩展：升级插件必须声明适用于本机属性（1.7.10 原版监护机无升级槽）。 */
    private boolean isSuitableUpgrade(ItemStack stack) {
        return stack.getItem() instanceof com.miophas.singularity_iteration.common.item.upgrade.mio_icif_upgrade upgrade
            && upgrade.isSuitableFor(stack, getUpgradableProperties());
    }

    /** 扩展：监护机可用升级类型（沿用 1.12.2 原版属性集）。 */
    @Override
    public Set<UpgradableProperty> getUpgradableProperties() {
        return EnumSet.of(UpgradableProperty.TRANSFORMER,
            UpgradableProperty.ENERGY_STORAGE,
            UpgradableProperty.ITEM_CONSUMING,
            UpgradableProperty.FLUID_CONSUMING);
    }

    /** 对齐原版：仅接受专用作物肥料物品，不接受骨粉/通用肥料标签。 */
    private boolean isFertilizerItem(ItemStack stack) {
        return com.miophas.singularity_iteration.common.item.resource.MatronFertilizerItem.isFertilizer(stack);
    }

    @Override
    protected int[] getSlotsForDirection(Direction side) {
        // 对齐原版：升级槽不对自动化开放
        int[] slots = new int[SLOT_UPGRADE_START];
        for (int i = 0; i < SLOT_UPGRADE_START; i++) slots[i] = i;
        return slots;
    }

    @Override
    protected boolean canInsertItem(int slot, ItemStack stack, @Nullable Direction side) {
        boolean supplySlot = slot == SLOT_WATER_CELL_INPUT
            || (slot >= SLOT_FERTILIZER_START && slot < SLOT_FERTILIZER_START + SLOT_FERTILIZER_COUNT)
            || (slot >= SLOT_WEEDEX_START && slot < SLOT_WEEDEX_START + SLOT_WEEDEX_COUNT);
        if (supplySlot) {
            // 0.1.10.6：肥料/除草剂/水容器可从任意面自动化输入。此前按原版 InvSide.TOP 只认顶面，
            // 从侧面接入的物品管道送不进任何东西（玩家报告的“自动搬入失败”）。
            return isItemValidForSlot(slot, stack);
        }
        return super.canInsertItem(slot, stack, side);
    }

    @Override
    protected boolean canExtractItem(int slot, @Nullable Direction side) {
        return slot == SLOT_WATER_CELL_OUTPUT;
    }

    @Override
    protected int getBatterySlot() {
        return SLOT_BATTERY;
    }

    @Override
    protected boolean canWork() {
        return energyStorage.getAmount() >= 31;
    }

    @Override
    protected void doWork() {
    }

    /** 0.1.10.6：任何能放出水的容器（水桶、满或半满的单元、其他模组的容器）。此前只认水桶与满的 SI 水单元。 */
    private boolean isWaterCell(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(net.minecraft.world.item.Items.WATER_BUCKET)) return true;
        return FluidContainerSlots.holds(stack, net.minecraft.world.level.material.Fluids.WATER);
    }

    private boolean isWeedExCell(ItemStack stack) {
        if (stack.isEmpty()) return false;
        return FluidContainerSlots.holds(stack, weedEx());
    }

    private static net.minecraft.world.level.material.Fluid weedEx() {
        return com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids.WEED_EX.get();
    }

    @SuppressWarnings("unused")
    private boolean isEmptyCell(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(net.minecraft.world.item.Items.BUCKET)) return true;
        return com.miophas.singularity_iteration.common.item.cell.mio_icif_cells.isEmptyCell(stack);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_matron_elc blockEntity) {
        if (level.isClientSide()) {
            return;
        }
        AbstractProcessingMachineBlockEntity.tick(level, pos, state, blockEntity);
        blockEntity.processWaterCell();
        blockEntity.processWeedExCell();
        // 对齐 1.7.10：每 tick 扫描一次，门槛 31 EU
        if (!blockEntity.canWork()) {
            // EN: 0.1.8.1: count the hold down also without power, so the state turns off.
            // ZH: 0.1.8.1：无电时也递减保持计数，使状态能够关闭。
            // JA: 0.1.8.1：電力がなくても保持カウントを減らし、状態が消えるようにする。
            blockEntity.updateWorkingState(level, pos, false);
            return;
        }
        blockEntity.processCrops();
    }

    /** EN: Ticks the WORKING state stays on after a supply. ZH: 供给后 WORKING 状态保持的 tick 数。JA: 供給後に WORKING 状態を保つ tick 数。 */
    public static final int WORKING_HOLD_TICKS = 40;
    private int workingHold;
    /** EN: Ticks a visit keeps a crop tended (two scan passes + 40). ZH: 一次访问使作物保持被照料的 tick 数（两个扫描周期 + 40）。JA: 1 回の訪問で管理状態が続く tick 数（走査 2 周 + 40）。 */
    public static final int TEND_TICKS = 2 * com.miophas.singularity_iteration.core.runtime.crop.CropScanCursor.VOLUME + 40;

    private void processWaterCell() {
        if (FluidContainerSlots.emptyInto(itemHandler, SLOT_WATER_CELL_INPUT, SLOT_WATER_CELL_OUTPUT, waterTank,
                net.minecraft.world.level.material.Fluids.WATER)) setChanged();
    }

    /**
     * 除草剂罐（耐久型）每次放出 50 mB，耗尽后直接消失。0.1.10.6：桶和单元这类会留下空容器的除草剂容器，
     * 空容器改放进空容器输出槽（与水共用），此前空容器会被直接删除。
     */
    private void processWeedExCell() {
        for (int i = 0; i < SLOT_WEEDEX_COUNT; i++) {
            if (FluidContainerSlots.emptyInto(itemHandler, SLOT_WEEDEX_START + i, SLOT_WATER_CELL_OUTPUT, weedExTank, weedEx())) {
                setChanged();
                break;
            }
        }
    }

    /**
     * 0.1.10.6: the fluid pulling upgrade asks each neighbour for water and for Weed-EX by name.
     * The generic pull drains whatever the neighbour offers first, so a neighbour whose first tank
     * held another fluid (or water while only Weed-EX was missing) gave nothing.
     */
    @Override
    protected void pullFluids(IFluidHandler own, int upgradeCount) {
        if (upgradeCount <= 0 || level == null) return;
        var configured = upgradeStats.getFluidPullingDirections();
        for (Direction direction : configured.isEmpty() ? java.util.List.of(Direction.values()) : configured) {
            int budget = upgradeStats.getFluidPullingCount() == upgradeCount
                ? upgradeStats.getFluidPullingTransferLimit(direction)
                : com.miophas.singularity_iteration.core.api.machine.IMachineUpgradeStats.fluidTransferPerStack(upgradeCount);
            if (budget <= 0) continue;
            BlockPos at = worldPosition.relative(direction);
            IFluidHandler neighbour = getAdjacentFluidHandler(at, direction.getOpposite());
            if (neighbour == null) continue;
            int moved = FluidContainerSlots.pull(neighbour, waterTank, net.minecraft.world.level.material.Fluids.WATER, budget);
            moved += FluidContainerSlots.pull(neighbour, weedExTank, weedEx(), budget - moved);
            if (moved > 0) {
                setChanged();
                var neighbourEntity = level.getBlockEntity(at);
                if (neighbourEntity != null) neighbourEntity.setChanged();
            }
        }
    }

    private void processCrops() {
        Level world = getLevel();
        if (world == null || energyStorage.getAmount() < MIN_START_ENERGY) return;
        scanIndex = com.miophas.singularity_iteration.core.runtime.crop.CropScanCursor.next(scanIndex);
        apiUseEnergy(1, false);
        setChanged();
        // 水平 ±5（11 格）、垂直 -1..1（3 层）：与原版 scanX/scanY/scanZ 相同的推进顺序
        BlockPos target = com.miophas.singularity_iteration.core.runtime.crop.CropScanCursor.target(worldPosition, scanIndex);
        boolean worked = false;
        if (world.isLoaded(target)) {
            if (world.getBlockEntity(target) instanceof com.miophas.singularity_iteration.core.api.crop.IPlanter crop) {
                // EN: 0.1.8.2: tending lasts two full scan passes, so a crop stays tended between visits.
                // ZH: 0.1.8.2：照料持续两个完整扫描周期，作物在两次访问之间保持被照料状态。
                // JA: 0.1.8.2：管理状態は走査 2 周分続くので、訪問と訪問の間も管理下のままになる。
                crop.markTended(world.getGameTime() + TEND_TICKS);
                if (tryFertilize(crop)) { apiUseEnergy(10, false); worked = true; }
                if (tryHydrate(crop)) { apiUseEnergy(10, false); worked = true; }
                if (tryRemoveWeed(crop)) { apiUseEnergy(10, false); worked = true; }
            } else if (tryHydrateFarmland(world, target)) { apiUseEnergy(10, false); worked = true; }
        }
        updateWorkingState(world, worldPosition, worked);
    }

    /**
     * <p><b>EN:</b> 0.1.8.1: the WORKING state stays on for {@link #WORKING_HOLD_TICKS} after the
     * last supply. Before, it was true only in the tick of a supply. This flipped the block state
     * (and re-meshed the chunk section) up to every tick.
     * <p><b>ZH:</b> 0.1.8.1：最后一次供给后 WORKING 状态保持 {@link #WORKING_HOLD_TICKS} tick。此前只在供给的那一 tick 为真，
     * 方块状态（及区块网格重建）最多每 tick 切换一次。
     * <p><b>JA:</b> 0.1.8.1：最後の供給から {@link #WORKING_HOLD_TICKS} tick の間 WORKING 状態を保つ。以前は供給した tick だけ真で、
     * ブロックステート（とチャンクセクションの再メッシュ）が最大で毎 tick 切り替わっていた。
     */
    private void updateWorkingState(Level level, BlockPos pos, boolean working) {
        if (working) workingHold = WORKING_HOLD_TICKS;
        else if (workingHold > 0) workingHold--;
        boolean shown = workingHold > 0;
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof com.miophas.singularity_iteration.common.block.producer.mio_icif_block_matron) {
            boolean currentWorking = state.getValue(com.miophas.singularity_iteration.common.block.producer.mio_icif_block_matron.WORKING);
            if (currentWorking != shown) {
                level.setBlock(pos, state.setValue(com.miophas.singularity_iteration.common.block.producer.mio_icif_block_matron.WORKING, shown), 3);
            }
        }
    }

    private boolean tryHydrateFarmland(Level level, BlockPos center) {
        BlockState state = level.getBlockState(center);
        if (!state.is(net.minecraft.world.level.block.Blocks.FARMLAND)) return false;
        int moisture = state.getValue(net.minecraft.world.level.block.FarmlandBlock.MOISTURE);
        int amount = Math.min(waterTank.getFluidAmount(), 7 - moisture);
        if (amount <= 0 || !level.setBlock(center, state.setValue(net.minecraft.world.level.block.FarmlandBlock.MOISTURE, moisture + amount), 2)) return false;
        waterTank.drain(amount, IFluidHandler.FluidAction.EXECUTE);
        return true;
    }

    private boolean tryRemoveWeed(com.miophas.singularity_iteration.core.api.crop.IPlanter cropEntity) {
        // IC2 2.8 automated application: top the crop's Weed-EX storage up to the
        // automated cap in one operation (manual application caps lower). The
        // previous fixed +50 step followed 1.7.10 and needed three scans.
        int missing = WEED_CONTROL_LIMIT - cropEntity.getWeedControl();
        if (missing <= 0) return false;
        FluidStack drained = weedExTank.drain(missing, IFluidHandler.FluidAction.EXECUTE);
        if (drained.isEmpty()) return false;
        cropEntity.setWeedControl(cropEntity.getWeedControl() + drained.getAmount());
        cropEntity.updateState();
        return true;
    }

    private boolean tryFertilize(com.miophas.singularity_iteration.core.api.crop.IPlanter cropEntity) {
        if (cropEntity.getNutrients() >= 100) {
            return false;
        }
        for (int i = 0; i < SLOT_FERTILIZER_COUNT; i++) {
            int slot = SLOT_FERTILIZER_START + i;
            ItemStack fertilizerStack = itemHandler.getStackInSlot(slot);
            if (!fertilizerStack.isEmpty() && isFertilizerItem(fertilizerStack)) {
                cropEntity.setNutrients(cropEntity.getNutrients() + 90);
                cropEntity.updateState();
                fertilizerStack.shrink(1);
                if (fertilizerStack.isEmpty()) {
                    itemHandler.setStackInSlot(slot, ItemStack.EMPTY);
                }
                return true;
            }
        }
        return false;
    }

    private boolean tryHydrate(com.miophas.singularity_iteration.core.api.crop.IPlanter cropEntity) {
        if (cropEntity.getWater() >= 200) {
            return false;
        }
        int waterNeeded = 200 - cropEntity.getWater();
        FluidStack drained = waterTank.drain(waterNeeded, net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        if (drained.isEmpty() || drained.getAmount() <= 0) {
            return false;
        }
        cropEntity.setWater(cropEntity.getWater() + drained.getAmount());
        cropEntity.updateState();
        return true;
    }

    @Override
    public net.neoforged.neoforge.fluids.capability.IFluidHandler getFluidHandlerCapability(@Nullable Direction direction) {
        return fluidPorts;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("WaterTank", BlockStorageData.saveInventory(waterTank, registries));
        tag.putInt("CropScanIndex", scanIndex);
        tag.put("WeedExTank", BlockStorageData.saveInventory(weedExTank, registries));
        tag.putInt(SLOT_LAYOUT_KEY, SLOT_LAYOUT_VERSION);
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("WaterTank")) {
            LegacyNbt.readTank(waterTank, registries, tag.getCompoundOrEmpty("WaterTank"));
        }
        scanIndex = com.miophas.singularity_iteration.core.runtime.crop.CropScanCursor.restore(tag.getIntOr("CropScanIndex", 0));
        if (tag.contains("WeedExTank")) LegacyNbt.readTank(weedExTank, registries, tag.getCompoundOrEmpty("WeedExTank"));
        if (tag.getIntOr(SLOT_LAYOUT_KEY, 0) < SLOT_LAYOUT_VERSION) migrateLegacySlotLayout();
    }

    /*
     * Saves up to 0.1.7.14 kept Weed-EX containers in slots 3-9 and fertilizer in
     * 10-16; 0.1.7.15 swapped the groups (IC2 order: fertilizer first) without a
     * migration, so upgraded machines silently ignored both. An unmarked save
     * whose contents only fit the old arrangement has the two groups swapped back.
     */
    private static final String SLOT_LAYOUT_KEY = "MatronSlotLayout";
    private static final int SLOT_LAYOUT_VERSION = 2;

    private void migrateLegacySlotLayout() {
        boolean misplaced = false;
        for (int i = 0; i < SLOT_FERTILIZER_COUNT && !misplaced; i++) {
            ItemStack inFertilizerSlot = itemHandler.getStackInSlot(SLOT_FERTILIZER_START + i);
            ItemStack inWeedExSlot = itemHandler.getStackInSlot(SLOT_WEEDEX_START + i);
            misplaced = (!inFertilizerSlot.isEmpty() && !isFertilizerItem(inFertilizerSlot))
                || (!inWeedExSlot.isEmpty() && !isWeedExCell(inWeedExSlot));
        }
        if (!misplaced) return;
        for (int i = 0; i < SLOT_FERTILIZER_COUNT; i++) {
            ItemStack a = itemHandler.getStackInSlot(SLOT_FERTILIZER_START + i).copy();
            ItemStack b = itemHandler.getStackInSlot(SLOT_WEEDEX_START + i).copy();
            itemHandler.setStackInSlot(SLOT_FERTILIZER_START + i, b);
            itemHandler.setStackInSlot(SLOT_WEEDEX_START + i, a);
        }
    }

    @Override
    public java.util.List<com.miophas.singularity_iteration.common.area.WorkArea> workAreas() {
        int r = com.miophas.singularity_iteration.core.runtime.crop.CropScanCursor.RADIUS;
        return java.util.List.of(com.miophas.singularity_iteration.common.area.WorkArea.box(worldPosition, r, 1, 1, r, com.miophas.singularity_iteration.common.area.WorkArea.FARM));
    }
}
