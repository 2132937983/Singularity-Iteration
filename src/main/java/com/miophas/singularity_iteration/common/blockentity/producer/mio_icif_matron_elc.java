package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import net.minecraft.network.chat.Component;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.util.FluidContainerSlots;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.api.upgrade.tile.UpgradableProperty;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.Set;
import com.miophas.singularity_iteration.common.area.WorkArea;
import com.miophas.singularity_iteration.common.area.WorkAreaProvider;
import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_cells;
import com.miophas.singularity_iteration.common.item.resource.MatronFertilizerItem;
import com.miophas.singularity_iteration.common.item.upgrade.mio_icif_upgrade;
import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import com.miophas.singularity_iteration.common.machine.StandardMachines;
import com.miophas.singularity_iteration.common.registry.BlockEntityCapabilities;
import com.miophas.singularity_iteration.core.api.crop.IPlanter;
import com.miophas.singularity_iteration.core.api.machine.IMachineUpgradeStats;
import com.miophas.singularity_iteration.core.prefab.fluid.FluidTankGroup;
import com.miophas.singularity_iteration.core.runtime.crop.CropScanCursor;
import java.util.List;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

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
public class mio_icif_matron_elc extends AbstractProcessingMachineBlockEntity implements WorkAreaProvider, BlockEntityCapabilities.FluidOwner {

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
    public static final long MIN_START_ENERGY = 19L;
    /** Fertilizer, water or Weed-EX for one crop or one farmland. */
    private static final long ENERGY_PER_SUPPLY = 6L;   // 10 before 0.1.11.455
    public static final int SCAN_RADIUS = CropScanCursor.RADIUS;
    public static final int SCAN_VOLUME = CropScanCursor.VOLUME;
    protected final FluidTank waterTank;
    protected final FluidTank weedExTank;
    private final IFluidHandler fluidPorts;
    private int scanIndex;
    public FluidTank getWaterTank() { return waterTank; }
    public FluidTank getWeedExTank() { return weedExTank; }

    public mio_icif_matron_elc(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.MATRON_ELC_ENTITY_TYPE.get(),
            DEFAULT_CAPACITY,
            DEFAULT_MAX_RECEIVE,
            DEFAULT_MAX_EXTRACT,
            DEFAULT_WORK_TIME,
            LAYOUT,
            DEFAULT_ENERGY_PER_TICK,
            CableTier.LV);

        this.waterTank = new FluidTank(WATER_CAPACITY, fluidStack -> 
            fluidStack.getFluid().isSame(Fluids.WATER)) {
                @Override protected void onContentsChanged() { setChanged(); }
            };
        this.weedExTank = new FluidTank(2000, fluid -> fluid.getFluid().isSame(
            mio_icif_fluids.WEED_EX.get())) {
                @Override protected void onContentsChanged() { setChanged(); }
            };
        this.fluidPorts = new FluidTankGroup(List.of(
            new FluidTankGroup.Tank(waterTank, FluidTankGroup.Role.INPUT_ONLY),
            new FluidTankGroup.Tank(weedExTank, FluidTankGroup.Role.INPUT_ONLY)));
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
        return stack.getItem() instanceof mio_icif_upgrade upgrade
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
        return MatronFertilizerItem.isFertilizer(stack);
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
    protected boolean canWork() {
        return energyStorage.getAmount() >= 31;
    }

    @Override
    protected void doWork() {
    }

    /** 0.1.10.6：任何能放出水的容器（水桶、满或半满的单元、其他模组的容器）。此前只认水桶与满的 SI 水单元。 */
    private boolean isWaterCell(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(Items.WATER_BUCKET)) return true;
        return FluidContainerSlots.holds(stack, Fluids.WATER);
    }

    private boolean isWeedExCell(ItemStack stack) {
        if (stack.isEmpty()) return false;
        return FluidContainerSlots.holds(stack, weedEx());
    }

    private static Fluid weedEx() {
        return mio_icif_fluids.WEED_EX.get();
    }

    @SuppressWarnings("unused")
    private boolean isEmptyCell(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(Items.BUCKET)) return true;
        return mio_icif_cells.isEmptyCell(stack);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_matron_elc blockEntity) {
        if (level.isClientSide()) {
            return;
        }
        AbstractProcessingMachineBlockEntity.tick(level, pos, state, blockEntity);
        blockEntity.processWaterCell();
        blockEntity.processWeedExCell();
        // 对齐 1.7.10：每 tick 扫描一次，门槛 31 EU
        if (blockEntity.isRemotelyDisabled() || !blockEntity.canWork()) {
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
    public static final int TEND_TICKS = 2 * CropScanCursor.VOLUME + 40;

    private void processWaterCell() {
        if (FluidContainerSlots.emptyInto(itemHandler, SLOT_WATER_CELL_INPUT, SLOT_WATER_CELL_OUTPUT, waterTank,
                Fluids.WATER)) setChanged();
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
        for (Direction direction : configured.isEmpty() ? List.of(Direction.values()) : configured) {
            int budget = upgradeStats.getFluidPullingCount() == upgradeCount
                ? upgradeStats.getFluidPullingTransferLimit(direction)
                : IMachineUpgradeStats.fluidTransferPerStack(upgradeCount);
            if (budget <= 0) continue;
            BlockPos at = worldPosition.relative(direction);
            IFluidHandler neighbour = getAdjacentFluidHandler(at, direction.getOpposite());
            if (neighbour == null) continue;
            int moved = FluidContainerSlots.pull(neighbour, waterTank, Fluids.WATER, budget);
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
        scanIndex = CropScanCursor.next(scanIndex);
        apiUseEnergy(1, false);
        setChanged();
        // 水平 ±4（9 格）、垂直 -1..1（3 层）：与原版 scanX/scanY/scanZ 相同的推进顺序
        BlockPos target = CropScanCursor.target(worldPosition, scanIndex);
        boolean worked = false;
        if (world.isLoaded(target)) {
            if (world.getBlockEntity(target) instanceof IPlanter crop) {
                // EN: 0.1.8.2: tending lasts two full scan passes, so a crop stays tended between visits.
                // ZH: 0.1.8.2：照料持续两个完整扫描周期，作物在两次访问之间保持被照料状态。
                // JA: 0.1.8.2：管理状態は走査 2 周分続くので、訪問と訪問の間も管理下のままになる。
                crop.markTended(world.getGameTime() + TEND_TICKS);
                if (tryFertilize(crop)) { apiUseEnergy(ENERGY_PER_SUPPLY, false); worked = true; }
                if (tryHydrate(crop)) { apiUseEnergy(ENERGY_PER_SUPPLY, false); worked = true; }
                if (tryRemoveWeed(crop)) { apiUseEnergy(ENERGY_PER_SUPPLY, false); worked = true; }
            } else if (tryHydrateFarmland(world, target)) { apiUseEnergy(ENERGY_PER_SUPPLY, false); worked = true; }
        }
        updateWorkingState(world, worldPosition, worked);
    }

    /** It looks at one block a tick and pays extra for what it gives. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.redstone("ignored");
        out.without("spec.mio_icif.time", "spec.mio_icif.per_operation");
        out.main("spec.mio_icif.per_supply", ENERGY_PER_SUPPLY, SpecSheet.Unit.EU);
        out.words("spec.mio_icif.range", Component.translatable("spec.mio_icif.range.box",
            CropScanCursor.WIDTH, CropScanCursor.VOLUME / (CropScanCursor.WIDTH * CropScanCursor.WIDTH), CropScanCursor.WIDTH), true);
        out.detail("spec.mio_icif.scan_time", SCAN_VOLUME, SpecSheet.Unit.TICKS);
        out.detail("spec.mio_icif.min_storage", MIN_START_ENERGY, SpecSheet.Unit.EU);
        out.detail("spec.mio_icif.water_tank", waterTank.getCapacity(), SpecSheet.Unit.MILLIBUCKETS);
        out.detail("spec.mio_icif.tank_weedex", weedExTank.getCapacity(), SpecSheet.Unit.MILLIBUCKETS);
    }

    /** It takes no overclockers, thus there is no share of them to set. */
    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        out.without("setting.mio_icif.overclock");
    }

    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        // the scan in tick() looks neither at redstone nor at the work cycle, and it needs MIN_START_ENERGY
        out.removeIf(p -> p.cause() != MachineProblem.Cause.REMOTE_OFF);
        long stored = energyStorage.getAmount();
        if (stored < MIN_START_ENERGY) out.add(MachineProblem.of(MachineProblem.Cause.NO_POWER).amount(stored, MIN_START_ENERGY, MachineProblem.Unit.EU));
        if (!hasField()) out.add(MachineProblem.of(MachineProblem.Cause.NO_TARGET).about(Explain.about("crops")));
        boolean fertilizer = false;
        for (int i = 0; i < SLOT_FERTILIZER_COUNT; i++) fertilizer |= isFertilizerItem(itemHandler.getStackInSlot(SLOT_FERTILIZER_START + i));
        if (!fertilizer && waterTank.isEmpty() && weedExTank.isEmpty()) {
            out.add(MachineProblem.of(MachineProblem.Cause.NO_INPUT).about(Explain.about("crop_supplies")).at(SLOT_FERTILIZER_START));
            return;
        }
        // it works with one supply, but the crops do not get the others
        if (!fertilizer) out.add(lacks(Explain.name(mio_icif_resources.FERTILIZER.get())).at(SLOT_FERTILIZER_START));
        if (waterTank.isEmpty()) out.add(lacks(Explain.name(Fluids.WATER)).at(SLOT_WATER_CELL_INPUT));
        if (weedExTank.isEmpty()) out.add(lacks(Explain.name(weedEx())).at(SLOT_WEEDEX_START));
    }

    private static MachineProblem lacks(Component supply) {
        return MachineProblem.of(MachineProblem.Cause.DERATED).about(Explain.about("missing", supply));
    }

    /** A crop stick or farmland in the scanned area. */
    private boolean hasField() {
        if (level == null) return false;
        for (int i = 0; i < SCAN_VOLUME; i++) {
            BlockPos at = CropScanCursor.target(worldPosition, i);
            if (level.isLoaded(at) && (level.getBlockState(at).is(Blocks.FARMLAND) || level.getBlockEntity(at) instanceof IPlanter)) return true;
        }
        return false;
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
        if (StandardMachineBlock.is(state, StandardMachines.CROP_MATRON)) {
            boolean currentWorking = state.getValue(StandardMachineBlock.WORKING);
            if (currentWorking != shown) {
                level.setBlock(pos, state.setValue(StandardMachineBlock.WORKING, shown), 3);
            }
        }
    }

    private boolean tryHydrateFarmland(Level level, BlockPos center) {
        BlockState state = level.getBlockState(center);
        if (!state.is(Blocks.FARMLAND)) return false;
        int moisture = state.getValue(FarmBlock.MOISTURE);
        int amount = Math.min(waterTank.getFluidAmount(), 7 - moisture);
        if (amount <= 0 || !level.setBlock(center, state.setValue(FarmBlock.MOISTURE, moisture + amount), 2)) return false;
        waterTank.drain(amount, IFluidHandler.FluidAction.EXECUTE);
        return true;
    }

    private boolean tryRemoveWeed(IPlanter cropEntity) {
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

    private boolean tryFertilize(IPlanter cropEntity) {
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

    private boolean tryHydrate(IPlanter cropEntity) {
        if (cropEntity.getWater() >= 200) {
            return false;
        }
        int waterNeeded = 200 - cropEntity.getWater();
        FluidStack drained = waterTank.drain(waterNeeded, IFluidHandler.FluidAction.EXECUTE);
        if (drained.isEmpty() || drained.getAmount() <= 0) {
            return false;
        }
        cropEntity.setWater(cropEntity.getWater() + drained.getAmount());
        cropEntity.updateState();
        return true;
    }

    @Override
    public IFluidHandler getFluidHandlerCapability(@Nullable Direction direction) {
        return fluidPorts;
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        s.tank("WaterTank", waterTank);
        scanIndex = s.io("CropScanIndex", scanIndex, StateIO.READING);
        s.tank("WeedExTank", weedExTank);
        if (s.loading()) {
            CompoundTag tag = s.tag();
            scanIndex = CropScanCursor.restore(scanIndex);
            if (tag.getInt(SLOT_LAYOUT_KEY) < SLOT_LAYOUT_VERSION) migrateLegacySlotLayout();
        }
        if (s.saving()) {
            CompoundTag tag = s.tag();
            tag.putInt(SLOT_LAYOUT_KEY, SLOT_LAYOUT_VERSION);
        }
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
    public List<WorkArea> workAreas() {
        int r = CropScanCursor.RADIUS;
        return List.of(WorkArea.box(worldPosition, r, 1, 1, r, WorkArea.FARM));
    }
}
