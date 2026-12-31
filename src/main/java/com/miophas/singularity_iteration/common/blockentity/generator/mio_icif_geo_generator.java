package com.miophas.singularity_iteration.common.blockentity.generator;

import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractGeneratorBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_cells;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.energy.GeoPhysics;
import com.miophas.singularity_iteration.common.energy.TickPhase;
import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import com.miophas.singularity_iteration.common.util.FluidContainerSlots;
import com.miophas.singularity_iteration.core.api.machine.IComparatorSource;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.runtime.TickMarks;
import java.util.List;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Unit;

/**
 * 地热发电机方块实体类
 * 通过燃烧岩浆发电，每桶岩浆（1000mb）发电量10,000EU（10 EU/mB）
 * 槽位结构：1岩浆桶输入槽 + 1空桶输出槽 + 1电池充电槽 = 3
 * 岩浆槽容量：8000mb
 * 输出等级：LV，30 EU/t（每刻最多两个 32 EU 包）
 * 周围岩浆方块额外发电：1 EU/t/面（SI 自有扩展，IC2 原版无此机制）
 *
 * <p>与原版 IC2 1.12.2 {@code TileEntityGeoGenerator}（{@code super(20.0D, 1, 2400)}、
 * 8000 mB 储罐、{@code fluidPerTick = 2}）的对应关系：2 mB/tick × 20 EU/t = 10 EU/mB，
 * 即每桶 1000 mB = 15,000 EU、持续 500 tick；管网每刻最多取两个 LV 包。
 */
@SuppressWarnings("null")
public class mio_icif_geo_generator extends AbstractGeneratorBlockEntity {

    // 槽位数量：3个槽位
    public static final int SLOT_COUNT = 3;
    // 岩浆桶输入槽索引
    public static final int LAVA_BUCKET_SLOT = 0;
    // 空桶输出槽索引
    public static final int EMPTY_BUCKET_SLOT = 1;
    // 电池充电槽索引
    public static final int BATTERY_SLOT = 2;

    // 流体配置
    public static final int LAVA_CAPACITY = 8000; // 8000 mb = 8桶岩浆
    public static final int LAVA_PER_BUCKET = 1000; // 每桶岩浆1000mb
    public static final int ENERGY_PER_BUCKET = 15000; // 每桶岩浆发电 15000 EU（0.1.11.455 前为 10000）

    // 发电速率 (EU/tick)
    public static final long ENERGY_GENERATION_RATE = 30L; // 30 EU/tick

    // 单位换算：15 EU/mB
    public static final int EU_PER_MB = ENERGY_PER_BUCKET / LAVA_PER_BUCKET;
    // 满速发电时每 tick 消耗的岩浆：30 EU/t ÷ 15 EU/mB = 2 mB/t，对应原版 fluidPerTick = 2
    public static final int LAVA_MB_PER_TICK = (int) (ENERGY_GENERATION_RATE / EU_PER_MB);

 // 电能容量 - LV 级
    public static final long ENERGY_CAPACITY = 4800L; // 4,800 EU
    public static final long MAX_RECEIVE = 0L; // 发电机不接受外部能量输入
    public static final long MAX_EXTRACT = 64L; // 两个 LV 包，64 EU/tick

    // 流体存储
    protected final FluidTank lavaTank;

    // 当前这批已取出、尚未发电的岩浆量（mb）
    private int currentLavaBurning = 0;
    // 当前这批岩浆已发出的电量的零头（不足 1 mB 的部分）
    // 记账关系：剩余可发电量 = currentLavaBurning * EU_PER_MB - currentLavaEnergyGenerated。
    // 两条 tick 路径（接管／未接管）共用这两个保存到 NBT 的字段，切换路径不会丢失余料。
    private long currentLavaEnergyGenerated = 0L;

    /**
     * 构造函数（用于 BlockEntityType.Builder）
     */
    public mio_icif_geo_generator(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.GEO_GENERATOR_ENTITY_TYPE.get(),
            SlotLayout.builder().extra(2).battery().build(), ENERGY_GENERATION_RATE, ENERGY_CAPACITY, MAX_RECEIVE, MAX_EXTRACT, CableTier.LV);

        // 初始化岩浆存储，只接受岩浆
        this.lavaTank = new FluidTank(LAVA_CAPACITY, fluidStack ->
            fluidStack.getFluid() == Fluids.LAVA);
    }

    /**
     * 检查物品是否是岩浆桶或岩浆单元
     */
    private boolean isLavaBucket(ItemStack stack) {
        // 0.1.10.6: also partly filled cells and containers of other mods (through the fluid capability)
        return isKnownLavaBucket(stack) || FluidContainerSlots.holds(stack, Fluids.LAVA);
    }

    private boolean isKnownLavaBucket(ItemStack stack) {
        return stack.is(Items.LAVA_BUCKET) || mio_icif_cells.isCellContainingFluid(stack, Fluids.LAVA);
    }

    /**
     * 获取燃料的燃烧时间（地热发电机使用岩浆）
     *
     * <p>仅供父类查找式逻辑与外部判定「是否为可用燃料」；本类的 tick 不会用到这里返回的
     * 时长，实际燃烧时长由 {@code currentLavaBurning} 按 10 EU/mB 换算得到。
     *
     * @param fuel 燃料物品
     * @return 燃烧时间 (tick)，如果不是岩浆桶返回0
     */
    @Override
    public int getFuelBurnTime(ItemStack fuel) {
        if (isLavaBucket(fuel)) {
            // 返回一个非 0 值表示可当燃料；实际燃烧时长由岩浆存量与发电速率换算
            return Integer.MAX_VALUE;
        }
        return 0;
    }

    /**
     * 处理岩浆桶输入槽
     * 将岩浆桶/单元中的岩浆转移到流体存储，空桶/空单元放入空桶输出槽
     */
    private void handleLavaBucketSlot() {
        ItemStack lavaBucketStack = itemHandler.getStackInSlot(LAVA_BUCKET_SLOT);
        if (lavaBucketStack.isEmpty()) {
            return;
        }
        if (!isKnownLavaBucket(lavaBucketStack)) {
            if (FluidContainerSlots.emptyInto(itemHandler, LAVA_BUCKET_SLOT, EMPTY_BUCKET_SLOT, lavaTank, Fluids.LAVA)) setChanged();
            return;
        }

        // 检查流体存储是否还有空位
        if (lavaTank.getFluidAmount() >= lavaTank.getCapacity()) {
            return;
        }

        // 判断输入是桶还是单元
        boolean isCell = mio_icif_cells.isFluidCell(lavaBucketStack);
        ItemStack emptyContainer = isCell ? mio_icif_cells.getEmptyCellForStack(lavaBucketStack) : new ItemStack(Items.BUCKET);
        if (isCell && emptyContainer.isEmpty()) emptyContainer = new ItemStack(mio_icif_cells.CELL_EMPTY.get());

        // 检查空桶输出槽是否可以容纳
        ItemStack emptyBucketStack = itemHandler.getStackInSlot(EMPTY_BUCKET_SLOT);
        if (!emptyBucketStack.isEmpty()) {
            // 检查槽位中是否已有相同类型的空容器，且未达到最大堆叠数
            if (!ItemStack.isSameItem(emptyBucketStack, emptyContainer) || emptyBucketStack.getCount() >= emptyBucketStack.getMaxStackSize()) {
                return;
            }
        }

        // 容器只能整桶转移；容量不足时不能先写入部分岩浆。
        FluidStack bucketFluid = new FluidStack(Fluids.LAVA, LAVA_PER_BUCKET);
        if (lavaTank.fill(bucketFluid, IFluidHandler.FluidAction.SIMULATE) != LAVA_PER_BUCKET) {
            return;
        }
        int filled = lavaTank.fill(bucketFluid, IFluidHandler.FluidAction.EXECUTE);
        if (filled >= LAVA_PER_BUCKET) {
            // 消耗岩浆桶/单元
            // 0.1.11.11: written through the slots (changing the live stacks bypassed the handler)
            itemHandler.setStackInSlot(LAVA_BUCKET_SLOT, lavaBucketStack.copyWithCount(lavaBucketStack.getCount() - 1));
            // 添加空桶/空单元到空桶输出槽
            if (emptyBucketStack.isEmpty()) {
                itemHandler.setStackInSlot(EMPTY_BUCKET_SLOT, emptyContainer);
            } else {
                itemHandler.setStackInSlot(EMPTY_BUCKET_SLOT, emptyBucketStack.copyWithCount(emptyBucketStack.getCount() + 1));
            }
            setChanged();
        }
    }

    /**
     * 消耗岩浆进行发电
     * 重写父类方法，使用岩浆而不是物品燃烧
     *
     * <p>一次取出整桶（1000 mB）作为「当前这一份」待发电燃料，实际消耗量由
     * {@link #generateEnergy()} 按 10 EU/mB 记账，未发电的部分留在
     * {@code currentLavaBurning} 中；因此这里只在此前那份彻底用完时才被 tick 调用。
     */
    @Override
    protected void consumeFuel() {
        // 检查能量存储是否已满
        boolean isEnergyFull = getEnergyStorage().getAmount() >=
                              getEnergyStorage().getCapacity();

        // 如果能量已满，不消耗岩浆（对齐原版：needsFuel() 要求 freeEnergy >= production）
        if (isEnergyFull) {
            return;
        }

        // 检查是否有足够的岩浆（至少1000mb = 1桶）
        if (lavaTank.getFluidAmount() >= LAVA_PER_BUCKET) {
            // 消耗1000mb岩浆
            FluidStack drained = lavaTank.drain(LAVA_PER_BUCKET, IFluidHandler.FluidAction.EXECUTE);
            if (drained.getAmount() >= LAVA_PER_BUCKET) {
                // 开始燃烧这桶岩浆
                this.currentLavaBurning = LAVA_PER_BUCKET;
                this.currentLavaEnergyGenerated = 0;
                this.burnDuration = (int) (ENERGY_PER_BUCKET / energyGenerationRate); // 燃烧持续的tick数
                this.burnTime = this.burnDuration;
                setChanged();
            }
        }
    }

    // 基于周围岩浆方块的发电速率（每面每tick）
    private static final int LAVA_BLOCK_ENERGY_RATE = 1; // 每面每tick 1 EU

    // 当前接触的岩浆方块数量
    private int nearbyLavaBlocks = 0;

    /**
     * 生成能量
     * 重写父类方法，根据岩浆消耗计算发电量
     *
     * <p>仅当储能还有空间时才由 tick 调用（储能满时完全跳过），因此在这里被扣除的
     * 岩浆一定会换算成电能，不会产生「扣了燃料却没发电」的损耗。
     */
    @Override
    protected void generateEnergy() {
        long totalEnergyGenerated = 0L;
        
        // 1. 基于岩浆桶的发电
        if (currentLavaBurning > 0) {
            // 生成能量（每tick至多 30 EU；剩余空间不足时只发部分，差额留到后续 tick）
            long lavaBucketEnergy = Math.min(energyGenerationRate,
                getEnergyStorage().getCapacity() - getEnergyStorage().getAmount());
            
            if (lavaBucketEnergy > 0) {
                totalEnergyGenerated += lavaBucketEnergy;
                currentLavaEnergyGenerated += lavaBucketEnergy;
                
                // 按 10 EU/mB 折算扣除岩浆；不足 1 mB 的零头累计到下一次发电
                int mbToRemove = (int) Math.min((long) currentLavaBurning,
                    currentLavaEnergyGenerated / EU_PER_MB);
                if (mbToRemove > 0) {
                    currentLavaBurning -= mbToRemove;
                    currentLavaEnergyGenerated = currentLavaEnergyGenerated % EU_PER_MB;
                    
                    if (currentLavaBurning < 0) {
                        currentLavaBurning = 0;
                    }
                }
            }
        }
        
        // 2. 基于周围岩浆方块的发电
        if (nearbyLavaBlocks > 0) {
            long lavaBlockEnergy = Math.min((long) nearbyLavaBlocks * LAVA_BLOCK_ENERGY_RATE,
                Math.max(0L, getEnergyStorage().getCapacity() - getEnergyStorage().getAmount() - totalEnergyGenerated));
            
            if (lavaBlockEnergy > 0) {
                totalEnergyGenerated += lavaBlockEnergy;
            }
        }
        
        // 实际存储生成的能量（使用generateEnergyInternal绕过maxReceive限制）
        if (totalEnergyGenerated > 0) {
            apiGenerateEnergy(scaleOutput(totalEnergyGenerated), false);   // 0.1.8.4 output multiplier
        }
    }

    /**
     * 给充电槽中的物品充电
     * 重写父类方法，使用 BATTERY_SLOT
     */
    @Override
    protected void chargeItems() {
        ItemStack chargeStack = itemHandler.getStackInSlot(BATTERY_SLOT);
        if (chargeStack.isEmpty()) {
            return;
        }

        // 检查物品是否是电池
        if (getItemAPI().isBattery(chargeStack)) {
            var api = getItemAPI();
            long currentEnergy = api.getBatteryStored(chargeStack);
            long batteryMaxEnergy = api.getBatteryCapacity(chargeStack);
            long batteryChargeRate = api.getChargeRate(chargeStack);

            if (currentEnergy >= batteryMaxEnergy) {
                return;
            }

            long availableEnergy = getEnergyStorage().getAmount();
            if (availableEnergy <= 0) {
                return;
            }

            long energyToCharge = Math.min(batteryChargeRate, batteryMaxEnergy - currentEnergy);
            energyToCharge = Math.min(energyToCharge, availableEnergy);
            energyToCharge = Math.min(energyToCharge, Math.max(0, api.chargeBattery(chargeStack, energyToCharge, true)));
            long energyExtracted = energyToCharge > 0 ? apiExtractEnergy(energyToCharge, false) : 0;
            long energyStored = energyExtracted > 0 ? api.chargeBattery(chargeStack, energyExtracted, false) : 0;
            if (energyStored < energyExtracted) getEnergyStorage().generateEnergy(energyExtracted - energyStored, false);
            setChanged();
        }
    }

    /**
     * 每tick更新逻辑（未接管路径，交由 SI 自身电网与相邻方块输出）
     *
     * <p>执行顺序对齐原版 {@code TileEntityBaseGenerator.updateEntityServer()}：
     * 先用岩浆桶补液 → 尝试把能量分出去（电池、相邻方块）→ 判定储能是否还有空间 →
     * 只有还有空间才发电并消耗岩浆。先分配再判定，是为了避免内部缓存没能及时输出就停机。
     */
    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_geo_generator blockEntity) {
        if (level.isClientSide()) {
            return;
        }
        blockEntity.tickControlledGeothermal(level, pos);
    }

    /**
     * 接管（独立电网）路径 Public-game R28 contract：2 mB pays for a complete 30 EU step.
     *
     * <p>每个自然 tick 在储能还剩得下完整 30 EU、且燃料足够时消耗 2 mB 岩浆并生成 30 EU，
     * 燃料速度同原版 {@code TileEntityGeoGenerator.fluidPerTick = 2}；0.1.11.455 起每 mB 15 EU（原版 10）。
     * 余料不足一次发电时保留（{@code currentLavaBurning} / {@code currentLavaEnergyGenerated} 记账），
     * 不随等待时间过期；桶在本 tick 发电后才注入，下一 tick 起可用于发电。
     *
     * <p>注意：本方法中的邻接岩浆方块发电与 {@code SCEX-R28.md} 记录的
     * 「开启接管时相邻世界熔岩不发电」不一致，属于后续改动。若要回到 R28 契约，
     * 删除 {@code checkNearbyLavaBlocks()} 调用与下方 {@code nearbyLavaBlocks} 发电段，
     * 并让 {@code isActive} 仅等于 {@code generated} 即可。
     */
    private void tickControlledGeothermal(Level level, BlockPos pos) {
        chargeItems();
        checkNearbyLavaBlocks(level, pos);
        boolean generated = false;
        if (energyStorage.scexExactAmount().roomBelow(energyStorage.getCapacity()).whole() >= ENERGY_GENERATION_RATE) {
            // 旧存档里可能残留已扣除但未发电的岩浆，这里先用它的剩余能量抵扣本 tick 的需求
            long credit = Math.max(0L, (long) EU_PER_MB * currentLavaBurning - currentLavaEnergyGenerated);
            // 满速时换算结果恒为 2 mB；向上取整以保留不足 1 mB 的尾数
            int needed = (int) ((Math.max(0L, ENERGY_GENERATION_RATE - credit) + (EU_PER_MB - 1L)) / EU_PER_MB);
            if (lavaTank.getFluidAmount() >= needed) {
                if (needed > 0) lavaTank.drain(needed, IFluidHandler.FluidAction.EXECUTE);
                credit += (long) needed * EU_PER_MB - ENERGY_GENERATION_RATE;
                currentLavaBurning = (int) ((credit + (EU_PER_MB - 1L)) / EU_PER_MB);
                currentLavaEnergyGenerated = (long) currentLavaBurning * EU_PER_MB - credit;
                apiGenerateEnergy(scaleOutput(ENERGY_GENERATION_RATE), false);   // 0.1.8.4 output multiplier
                generated = true;
            }
        }
        // 邻接岩浆方块额外发电（SI 扩展，见本方法 Javadoc 中与 R28 契约的差异说明）
        if (nearbyLavaBlocks > 0) {
            long room = Math.max(0L, energyStorage.getCapacity() - energyStorage.getAmount());
            long lavaBlockEnergy = Math.min((long) nearbyLavaBlocks * LAVA_BLOCK_ENERGY_RATE, room);
            if (lavaBlockEnergy > 0) {
                apiGenerateEnergy(scaleOutput(lavaBlockEnergy), false);
                generated = true;
            }
        }
        handleLavaBucketSlot();
        burnDuration = 1;
        burnTime = generated ? 1 : 0;
        boolean isActive = generated || getWorldHeat() > 0;
        BlockState current = level.getBlockState(pos);
        if (current.hasProperty(StandardMachineBlock.ACTIVE)
            && current.getValue(StandardMachineBlock.ACTIVE) != isActive) {
            level.setBlock(pos, current.setValue(StandardMachineBlock.ACTIVE, isActive), 3);
        }
        // 0.1.10.10 (D1): save mark only (setChanged() every tick also updated the six neighbours)
        TickMarks.saved(this);
    }

    /**
     * 0.1.11.19: the lava around the generator. Every 20 ticks the lava within 2 blocks is weighed (GeoPhysics): touching a
     * face 1 EU/t, further 0.5, flowing lava half, times the depth (1 at Y 64 and above, 2 at Y -64) or 1.5 in the Nether,
     * at most 18 EU/t. Each tick hands out the whole EU of that rate (the fraction carried) as {@code nearbyLavaBlocks},
     * which both energy paths already turn into EU at 1 EU each. It was 1 EU/t per lava block touching a face.
     */
    private void checkNearbyLavaBlocks(Level level, BlockPos pos) {
        if (TickPhase.every(level, pos, 20) || worldHeat < 0) {
            var scan = GeoPhysics.scan(level, pos);
            worldHeat = scan.euPerTick();
            lavaSources = scan.sources();
            lavaFlowing = scan.flowing();
            depthFactor = scan.factor();
            scanRaw = scan.raw();
        }
        double v = worldHeat + worldCarry;
        int whole = (int) Math.floor(v);
        worldCarry = v - whole;
        this.nearbyLavaBlocks = whole;
    }

    private double worldHeat = -1, worldCarry, depthFactor = 1, scanRaw;
    private int lavaSources, lavaFlowing;
    public double getWorldHeat() { return Math.max(0, worldHeat); }
    public int getLavaSources() { return lavaSources; }
    public int getLavaFlowing() { return lavaFlowing; }
    public double getDepthFactor() { return depthFactor; }
    public double getScanRaw() { return scanRaw; }

    // ==================== WorldlyContainer 接口实现 ====================

    @Override
    public int[] getSlotsForFace(Direction side) {
        // 所有方向都可以访问所有槽位
        return new int[]{LAVA_BUCKET_SLOT, EMPTY_BUCKET_SLOT, BATTERY_SLOT};
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        // 岩浆桶输入槽：只接受岩浆桶
        if (slot == LAVA_BUCKET_SLOT) {
            return isLavaBucket(stack);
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
        // 岩浆桶输入槽可以提取（允许玩家取回未使用的岩浆桶）
        if (slot == LAVA_BUCKET_SLOT) {
            return true;
        }
        return false;
    }

    // ==================== 流体处理 ====================

    /**
     * 获取岩浆处理器
     */
    public IFluidHandler getLavaHandler() {
        return lavaTank;
    }

    /**
     * 获取岩浆处理器（用于特定方向）
     */
    @Nullable
    public IFluidHandler getLavaHandlerCapability(@Nullable Direction side) {
        return lavaTank;
    }

    /**
     * 获取当前岩浆储量（mb）
     */
    public int getLavaAmount() {
        return lavaTank.getFluidAmount();
    }

    /**
     * 获取最大岩浆容量（mb）
     */
    public int getLavaCapacity() {
        return lavaTank.getCapacity();
    }

    // ==================== NBT 数据保存 ====================

    @Override
    protected void state(StateIO s) {
        super.state(s);
        s.tank("LavaTank", lavaTank, StateIO.SYNC);
        currentLavaBurning = s.io("CurrentLavaBurning", currentLavaBurning, StateIO.SYNC);
        currentLavaEnergyGenerated = s.io("CurrentLavaEnergyGenerated", currentLavaEnergyGenerated, StateIO.SYNC);
    }

    /** 0.1.11.13: comparator by the fuel in the tank. */
    @Override
    public int comparatorSignal() {
        return IComparatorSource.fill(lavaTank.getFluidAmount(), lavaTank.getCapacity());
    }

    /** 0.1.11.455: up to two packets a tick, for its 30 EU/t and the lava around it; the voltage stays as it was. */
    @Override
    public int getPacketCount() { return 2; }

    /** The rated output comes from the tank; lava around the generator adds to it. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.words("spec.mio_icif.conversion", Component.translatable("spec.mio_icif.conversion.value", "1 mB", Quantity.exact(EU_PER_MB * outputScale(), 1) + " EU"), true);
        out.main("spec.mio_icif.output_lava", GeoPhysics.CAP * LAVA_BLOCK_ENERGY_RATE * outputScale(), SpecSheet.Unit.EU_PER_TICK, SpecSheet.Sense.UP_TO);
        out.detail("spec.mio_icif.fuel_use", LAVA_MB_PER_TICK, SpecSheet.Unit.MILLIBUCKETS_PER_TICK);
        out.detail("spec.mio_icif.fuel_tank", LAVA_CAPACITY, SpecSheet.Unit.MILLIBUCKETS);
    }

    /** 0.1.11.446: no lava in the tank (the lava around it still gives a part), or no room for a whole step of energy. */
    @Override
    protected void explainSource(List<MachineProblem> out) {
        long stored = energyStorage.getAmount(), cap = energyStorage.getCapacity();
        double around = getWorldHeat();
        if (currentLavaBurning <= 0 && lavaTank.getFluidAmount() < LAVA_MB_PER_TICK) {
            if (isLavaBucket(itemHandler.getStackInSlot(LAVA_BUCKET_SLOT)) && !itemHandler.getStackInSlot(EMPTY_BUCKET_SLOT).isEmpty())
                out.add(Explain.outputFull(itemHandler, EMPTY_BUCKET_SLOT));
            else if (around <= 0)
                out.add(MachineProblem.of(Cause.NO_FUEL).about(Explain.name(Fluids.LAVA)).at(LAVA_BUCKET_SLOT));
            else if (stored < cap)
                out.add(MachineProblem.of(Cause.DERATED).about(Explain.about("tank_no_lava")).at(LAVA_BUCKET_SLOT)
                    .amount(around, around + ENERGY_GENERATION_RATE, Unit.EU_PER_TICK));
        } else if (!isBurning() && stored < cap && cap - stored <= ENERGY_GENERATION_RATE) {
            out.add(MachineProblem.of(Cause.STORE_FULL).amount(stored, cap, Unit.EU));
        }
    }

    /** 0.1.11.455: the lava around it counts in full: with it the generator makes more than its tank alone gives. */
    @Override protected double reportedRating() { return (ENERGY_GENERATION_RATE + around()) * outputScale(); }

    @Override public double availableOutput() { return ((fuelSeconds() > 0 ? ENERGY_GENERATION_RATE : 0) + around()) * outputScale(); }

    /** EU/t of the lava around it. */
    private double around() { return getWorldHeat() * LAVA_BLOCK_ENERGY_RATE; }

    /** 0.1.11.455: the lava in the tank and what is left of the bucket that burns. */
    @Override
    protected double fuelSeconds() {
        double eu = (lavaTank.getFluidAmount() + currentLavaBurning) * (double) EU_PER_MB - currentLavaEnergyGenerated;
        return eu <= 0 ? -1 : eu / ENERGY_GENERATION_RATE / 20;
    }
}
