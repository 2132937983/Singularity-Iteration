package com.miophas.singularity_iteration.common.blockentity.generator;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.common.energy.EngineMachine;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.common.menu.generator.EngineMenu;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractGeneratorBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.common.block.generator.mio_icif_Block_Semifluid_Generator;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_cells;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.energy.EngineGovernor;
import com.miophas.singularity_iteration.common.energy.GeneratorOutput;
import com.miophas.singularity_iteration.common.util.FluidContainerSlots;
import com.miophas.singularity_iteration.core.api.machine.IComparatorSource;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.runtime.ComparatorSignals;
import com.miophas.singularity_iteration.core.runtime.TickMarks;
import com.miophas.singularity_iteration.core.runtime.energy.ContainerToTank;
import com.miophas.singularity_iteration.core.runtime.energy.FluidFuelGeneration;
import com.miophas.singularity_iteration.core.runtime.energy.SolarItemCharging;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ConsumableGeneration;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import java.util.List;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Unit;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * 半流质发电机方块实体
 * 通过燃烧半流质燃料（沼气）发电
 * 槽位结构：1燃料桶输入槽 + 1空桶输出槽 + 1电池充电槽 = 3
 * 燃料槽容量：10000mb
 * 输出等级：LV，发电 16 EU/t
 * 数值对齐原版 IC2 半流质发电机（沼气 32 EU/mB、输出 16 EU/t、内部储能 32000 EU）
 */
@SuppressWarnings("null")
public class mio_icif_Semifluid_generator extends AbstractGeneratorBlockEntity implements EngineMachine {

    // 槽位数量：3个槽位
    public static final int SLOT_COUNT = 3;
    // 燃料桶输入槽索引
    public static final int FUEL_BUCKET_SLOT = 0;
    // 空桶输出槽索引
    public static final int EMPTY_BUCKET_SLOT = 1;
    // 电池充电槽索引
    public static final int BATTERY_SLOT = 2;

    // 流体配置（对齐原版 IC2 半流质发电机）
    public static final int FUEL_CAPACITY = 10000; // 燃料槽 10000 mB（10 桶）
    public static final int FUEL_PER_BUCKET = 1000; // 每桶 1000 mB
    public static final long ENERGY_PER_BUCKET = 48000L; // 沼气 48 EU/mB → 每桶 48000 EU

    // 发电速率 (EU/tick)，沼气
    public static final long ENERGY_GENERATION_RATE = 24L;

    // 电能容量 - 对齐原版 IC2 半流质发电机内部储能 32000 EU
    public static final long ENERGY_CAPACITY = 32000L;
    public static final long MAX_RECEIVE = 0L; // 发电机不接受外部能量输入
    public static final long MAX_EXTRACT = 64L; // 两个 LV 包

    // 流体存储
    protected final FluidTank fuelTank;
    private long scexFuelCredit;

    // 当前正在发电的燃料量（mb）
    private int currentFuelBurning = 0;
    // 当前燃料已发电量
    private int currentFuelEnergyGenerated = 0;

    /**
     * 构造函数（用于 BlockEntityType.Builder）
     */
    public mio_icif_Semifluid_generator(BlockPos pos, BlockState state) {
        this(pos, state, null);
    }

    /**
     * 构造函数
     */
    public mio_icif_Semifluid_generator(BlockPos pos, BlockState state, BlockEntityType<?> type) {
        this(pos, state, type != null ? type : mio_icif_block_entities.SEMIFLUID_GENERATOR_ENTITY_TYPE.get(),
            FUEL_CAPACITY, ENERGY_GENERATION_RATE, ENERGY_CAPACITY, MAX_EXTRACT, CableTier.LV);
    }

    /** 0.1.10.36: a generator of the same build with its own tank, rate, buffer and tier (the steam turbine). */
    protected mio_icif_Semifluid_generator(BlockPos pos, BlockState state, BlockEntityType<?> type,
                                           int fuelCapacity, long rate, long capacity, long maxExtract, CableTier tier) {
        super(pos, state, type, SlotLayout.builder().extra(2).battery().build(), rate, capacity, MAX_RECEIVE, maxExtract, tier);

        // 初始化燃料存储，接受全部半流质燃料（沼气/生物质/原油/柴油）
        this.fuelTank = new FluidTank(fuelCapacity, fluidStack ->
            acceptsFuel(fluidStack.getFluid())) {
            @Override protected void onContentsChanged() {
                ContainerToTank.markUnsaved(mio_icif_Semifluid_generator.this);
            }
        };
    }

    /** The fluids this generator burns (0.1.10.36: a hook; the steam turbine takes steam). */
    protected boolean acceptsFuel(@Nullable Fluid fluid) {
        return SemifluidFuels.accepts(fluid);
    }

    /** EU per unit and the EU/t ceiling of a fuel, or null (0.1.10.36: a hook). */
    @Nullable
    protected SemifluidFuels.GeneratorValue fuelValue(Fluid fluid) {
        return SemifluidFuels.generatorValue(fluid);
    }

    /** 0.1.11.16: called before the fuel of a tick is planned (the steam turbine looks for its condenser). */
    protected void beforeBurn() { }

    /** 0.1.11.16: called with the mB of fuel burnt in a tick (the steam turbine sends its exhaust away). */
    protected void afterBurn(int millibuckets) { }

    /** mB of fuel in one unit of {@link #fuelValue} (0.1.10.36: the steam turbine burns 2 mB for 1 EU). */
    protected int millibucketsPerUnit() {
        return 1;
    }

    /**
     * 检查物品是否是任意半流质燃料桶或燃料单元。
     */
    private boolean isFuelBucket(ItemStack stack) {
        // 0.1.10.6: also partly filled cells and containers of other mods (through the fluid capability)
        return fuelContentOf(stack) != null || FluidContainerSlots.holds(stack, this::acceptsFuel);
    }

    /**
     * 取出容器内的半流质燃料内容（整桶/整单元），非燃料容器返回 null。
     */
    @Nullable
    private FluidStack fuelContentOf(ItemStack stack) {
        if (stack.isEmpty()) return null;
        if (mio_icif_cells.isFluidCell(stack)) {
            FluidStack content = mio_icif_cells.getCellFluid(stack);
            int capacity = mio_icif_cells.getCellCapacity(stack);
            if (content.isEmpty() || capacity <= 0 || content.getAmount() < capacity
                    || !acceptsFuel(content.getFluid())) return null;
            return content.copyWithAmount(capacity);
        }
        if (stack.getItem() instanceof BucketItem bucket && acceptsFuel(bucket.content)) {
            return new FluidStack(bucket.content, FUEL_PER_BUCKET);
        }
        return null;
    }

    /** 排空后返回的空容器物品。 */
    private static ItemStack emptyContainerFor(ItemStack stack) {
        if (mio_icif_cells.isFluidCell(stack)) {
            ItemStack empty = mio_icif_cells.getEmptyCellForStack(stack);
            return empty.isEmpty() ? new ItemStack(mio_icif_cells.CELL_EMPTY.get()) : empty;
        }
        return new ItemStack(Items.BUCKET);
    }

    /**
     * 获取燃料的燃烧时间
     * @param fuel 燃料物品
     * @return 燃烧时间 (tick)，如果不是燃料桶返回0
     */
    @Override
    public int getFuelBurnTime(ItemStack fuel) {
        if (isFuelBucket(fuel)) {
            // 返回一个较大的值，实际燃烧时间由燃料量控制
            return Integer.MAX_VALUE;
        }
        return 0;
    }

    /**
     * 处理燃料桶输入槽
     * 将燃料桶/单元中的燃料转移到流体存储，空桶/空单元放入空桶输出槽
     */
    private void handleFuelBucketSlot() {
        ItemStack held = itemHandler.getStackInSlot(FUEL_BUCKET_SLOT);
        if (!held.isEmpty() && fuelContentOf(held) == null) {
            if (FluidContainerSlots.emptyInto(itemHandler, FUEL_BUCKET_SLOT, EMPTY_BUCKET_SLOT, fuelTank, this::acceptsFuel)) setChanged();
            return;
        }
        scexFillFuelContainer();
    }

    /**
     * 消耗燃料进行发电
     * 重写父类方法，使用燃料而不是物品燃烧
     */
    /** 燃料不走物品燃烧路径，消耗逻辑见 {@link #scexTickFuel}。 */
    @Override
    protected void consumeFuel() {
    }

    @Override
    protected void generateEnergy() {
    }

    /**
     * 给充电槽中的物品充电
     * 重写父类方法，使用 BATTERY_SLOT
     */
    @Override
    protected void chargeItems() {
        if (SolarItemCharging.chargeRange(itemHandler, BATTERY_SLOT, 1, energyStorage, getItemAPI())) setChanged();
    }

    /**
     * 每tick更新逻辑。
     * 独立电网路径与旧路径都改为 IC2 的连续耗液模型：储能满时暂停燃烧且不丢弃燃料。
     */
    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_Semifluid_generator blockEntity) {
        ComparatorSignals.refresh(blockEntity);   // 0.1.11.13
        if (level.isClientSide()) {
            return;
        }
        // 0.1.11.15: the engine model, in both energy modes (the steam turbine keeps its own turbine behaviour)
        if (!(blockEntity instanceof mio_icif_steam_turbine)) { blockEntity.engineTick(level, pos); return; }
        blockEntity.scexTickFuel(level, pos);
    }

    // ==================== WorldlyContainer 接口实现 ====================

    @Override
    public int[] getSlotsForFace(Direction side) {
        // 所有方向都可以访问所有槽位
        return new int[]{FUEL_BUCKET_SLOT, EMPTY_BUCKET_SLOT, BATTERY_SLOT};
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        // 燃料桶输入槽：只接受燃料桶
        if (slot == FUEL_BUCKET_SLOT) {
            return isFuelBucket(stack);
        }
        // 空桶输出槽：不允许放入
        if (slot == EMPTY_BUCKET_SLOT) {
            return false;
        }
        // 电池槽：只接受电池类物品
        if (slot == BATTERY_SLOT) {
            return isBattery(stack);
        }
        return false;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        // 空桶输出槽可以提取
        if (slot == EMPTY_BUCKET_SLOT) {
            return true;
        }
        // 电池槽可以提取（电池充满后可以取出）
        if (slot == BATTERY_SLOT) {
            return true;
        }
        // 燃料桶输入槽可以提取（允许玩家取回未使用的燃料桶）
        if (slot == FUEL_BUCKET_SLOT) {
            return true;
        }
        return false;
    }

    // ==================== 流体处理 ====================

    /**
     * 获取燃料处理器
     */
    public IFluidHandler getFuelHandler() {
        return fuelTank;
    }

    /**
     * 获取燃料处理器（用于特定方向）
     */
    @Nullable
    public IFluidHandler getFuelHandlerCapability(@Nullable Direction side) {
        return fuelTank;
    }

    /**
     * 获取当前燃料储量（mb）
     */
    public int getFuelAmount() {
        return fuelTank.getFluidAmount();
    }

    /**
     * 获取最大燃料容量（mb）
     */
    public int getFuelCapacity() {
        return fuelTank.getCapacity();
    }

    /**
     * 获取当前燃料
     */
    public FluidStack getFuel() {
        return fuelTank.getFluid();
    }

    /**
     * 获取燃料储量百分比（用于GUI显示）
     */
    public int getFuelProgress() {
        if (fuelTank.getCapacity() <= 0) {
            return 0;
        }
        return (fuelTank.getFluidAmount() * 100) / fuelTank.getCapacity();
    }

    /**
     * 获取燃料桶数量（用于GUI显示)
     */
    public int getFuelBuckets() {
        return fuelTank.getFluidAmount() / FUEL_PER_BUCKET;
    }

    // ==================== NBT 数据保存 ====================

    @Override
    protected void state(StateIO s) {
        super.state(s);
        s.tank("FuelTank", fuelTank, StateIO.SYNC);
        currentFuelBurning = s.io("CurrentFuelBurning", currentFuelBurning, StateIO.SYNC);
        currentFuelEnergyGenerated = s.io("CurrentFuelEnergyGenerated", currentFuelEnergyGenerated, StateIO.SYNC);
        scexFuelCredit = s.io("scex_fuel_credit_eu", scexFuelCredit, StateIO.SYNC);
        if (s.loading()) scexReadFuelCredit(s.tag());
        // 0.1.11.15: older saves start cold with their fuel credit
        s.beside(engine::save, tag -> engine.load(tag, scexFuelCredit));
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    // ==================== MenuProvider 接口实现 ====================

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.mio_icif.semifluid_generator");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new EngineMenu<>(mio_icif_menus.SEMIFLUID_GENERATOR_MENU_TYPE.get(), containerId, playerInventory, this, SemifluidFuels::accepts);   // 0.1.11.15
    }

    // ==================== 流体能力注册 ====================

    /**
     * 注册流体能力
     */
    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(
            Capabilities.FluidHandler.BLOCK,
            mio_icif_block_entities.SEMIFLUID_GENERATOR_ENTITY_TYPE.get(),
            (be, side) -> be.getFuelHandlerCapability(side)
        );
    }

    private void scexFillFuelContainer() {
        var input = itemHandler.getStackInSlot(FUEL_BUCKET_SLOT);
        FluidStack contents = fuelContentOf(input);
        if (contents == null) return;
        ItemStack empty = emptyContainerFor(input);
        if (empty.isEmpty()) return;
        if (ContainerToTank.transfer(itemHandler, FUEL_BUCKET_SLOT, EMPTY_BUCKET_SLOT, fuelTank, contents, empty)) setChanged();
    }

    private void scexTickFuel(Level level, BlockPos pos) {
        boolean wasBurning = burnTime > 0;
        handleFuelBucketSlot();
        chargeItems();
        beforeBurn();
        FluidStack fuel = fuelTank.getFluid();
        SemifluidFuels.GeneratorValue value = fuel.isEmpty() ? null : fuelValue(fuel.getFluid());
        if (value != null && outputScale() > 0) {
            var step = FluidFuelGeneration.tick(fuelTank, energyStorage,
                scexFuelCredit, millibucketsPerUnit(), GeneratorOutput.rate(this, value.energyPerMb()), GeneratorOutput.rate(this, value.energyPerTick()));   // 0.1.8.4 output multiplier
            scexFuelCredit = step.bufferedEnergy();
            if (step.fuelConsumed() > 0) afterBurn((int) step.fuelConsumed() * millibucketsPerUnit());
            burnTime = step.generated() > 0 ? 1 : 0;
        } else {
            burnTime = 0;
        }
        burnDuration = 1;
        if (wasBurning != (burnTime > 0)) {
            var state = level.getBlockState(pos);
            if (state.hasProperty(mio_icif_Block_Semifluid_Generator.ACTIVE)) level.setBlock(pos, state.setValue(mio_icif_Block_Semifluid_Generator.ACTIVE, burnTime > 0), 3);
        }
        setChanged();
    }

    private void scexReadFuelCredit(CompoundTag tag) {
        if (tag.contains("scex_fuel_credit_eu", Tag.TAG_LONG)) {
            scexFuelCredit = Math.clamp(tag.getLong("scex_fuel_credit_eu"), 0L, ENERGY_PER_BUCKET);
        } else {
            scexFuelCredit = ConsumableGeneration.legacyCredit(currentFuelBurning,
                currentFuelEnergyGenerated, ENERGY_PER_BUCKET / FUEL_PER_BUCKET, FUEL_PER_BUCKET);
            currentFuelBurning = 0;
            currentFuelEnergyGenerated = 0;
        }
    }

    /** 0.1.11.13: comparator by the fuel in the tank. */
    @Override
    public int comparatorSignal() {
        return IComparatorSource.fill(fuelTank.getFluidAmount(), fuelTank.getCapacity());
    }

    // ---- 0.1.11.15: the engine -----------------------------------------------------------------------------------------

    protected final EngineGovernor engine = new EngineGovernor(4);

    /** Full output in EU/t of the fuel in the tank (multiplier included); 0 without fuel. */
    public double engineRated() {
        SemifluidFuels.GeneratorValue v = fuelTank.isEmpty() ? null : fuelValue(fuelTank.getFluid().getFluid());
        return v == null ? 0 : v.energyPerTick() * outputScale();
    }

    /** EU per mB of the fuel in the tank at full load (multiplier included). */
    public double engineEuPerMb() {
        SemifluidFuels.GeneratorValue v = fuelTank.isEmpty() ? null : fuelValue(fuelTank.getFluid().getFluid());
        return v == null ? 0 : v.energyPerMb() * outputScale();
    }

    public FluidTank getFuelTank() { return fuelTank; }

    public EngineGovernor getEngine() { return engine; }

    private void engineTick(Level level, BlockPos pos) {
        boolean wasBurning = burnTime > 0;
        handleFuelBucketSlot();
        chargeItems();
        double made = engine.tick(energyStorage.getAmount(), energyStorage.getCapacity(), engineRated(), engineEuPerMb(),
            n -> fuelTank.drain(n, IFluidHandler.FluidAction.EXECUTE).getAmount(), this::produce);
        burnTime = made > 0 ? 1 : 0;
        burnDuration = 1;
        if (wasBurning != burnTime > 0) {
            BlockState now = level.getBlockState(pos);
            if (now.getBlock().getStateDefinition().getProperty("active") instanceof BooleanProperty active
                    && now.getValue(active) != burnTime > 0)
                level.setBlock(pos, now.setValue(active, burnTime > 0), 3);
        }
        TickMarks.saved(this);
    }

    // ---- 0.1.11.446: why it makes nothing ------------------------------------------------------------------------------

    /** 0.1.11.455: up to three packets a tick, for its 24 EU/t; the voltage stays as it was. */
    @Override
    public int getPacketCount() { return 3; }

    /** The fuel sets the output; the best one is the limit. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        long best = 0;
        for (Fluid fuel : SemifluidFuels.acceptedFluids()) best = Math.max(best, SemifluidFuels.generatorValue(fuel).energyPerTick());
        out.main("spec.mio_icif.output", best * outputScale(), SpecSheet.Unit.EU_PER_TICK, SpecSheet.Sense.UP_TO);
        out.detail("spec.mio_icif.fuel_tank", fuelTank.getCapacity(), SpecSheet.Unit.MILLIBUCKETS);
    }

    @Override
    protected void explainSource(List<MachineProblem> out) {
        explainEngine(out, this, fuelTank, engine, Explain.about("semifluid_fuel"));
    }

    /** The engines (this one, the advanced one, diesel): no fuel, or the governor waits until the storage went down. */
    static void explainEngine(List<MachineProblem> out, AbstractGeneratorBlockEntity machine, FluidTank tank, EngineGovernor engine, Component fuel) {
        if (machine.isBurning()) return;
        if (tank.isEmpty()) out.add(noFuel(machine, fuel));
        long stored = machine.getEnergyStorage().getAmount(), cap = machine.getEnergyStorage().getCapacity();
        if (!engine.running() && stored < cap) out.add(MachineProblem.of(Cause.STORE_FULL)
            .about(Explain.about("restarts_below", Math.round(EngineGovernor.START_BELOW * 100) + "%")).amount(stored, cap, Unit.EU));
    }

    /** The tank is empty: a full container waits for room in the slot of the empty ones, or there is no fuel. */
    static MachineProblem noFuel(AbstractGeneratorBlockEntity machine, Component fuel) {
        IItemHandler items = machine.getItemHandler();
        return machine.getFuelBurnTime(items.getStackInSlot(FUEL_BUCKET_SLOT)) > 0 && !items.getStackInSlot(EMPTY_BUCKET_SLOT).isEmpty()
            ? Explain.outputFull(items, EMPTY_BUCKET_SLOT) : MachineProblem.of(Cause.NO_FUEL).about(fuel).at(FUEL_BUCKET_SLOT);
    }

    /** 0.1.11.448: what the machine does now, for its sound. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        engine.vitals(out);
        out.fluid(fuelTank.getFluid());   // 0.1.11.456
    }

    @Override protected double fuelSeconds() { return EngineMachine.secondsLeft(this); }

    /** 0.1.11.455: full load with the fuel in the tank, which sets the output. */
    @Override protected double reportedRating() { return engineRated() > 0 ? engineRated() : super.reportedRating(); }

    @Override public double availableOutput() { return engineRated(); }
}
