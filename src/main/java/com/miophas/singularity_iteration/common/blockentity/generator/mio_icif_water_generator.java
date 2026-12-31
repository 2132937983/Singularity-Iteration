package com.miophas.singularity_iteration.common.blockentity.generator;

import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractGeneratorBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.WaterPhysics;
import com.miophas.singularity_iteration.common.energy.GeneratorOutput;
import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.runtime.TickMarks;
import com.miophas.singularity_iteration.core.runtime.energy.SolarItemCharging;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ConsumableGeneration;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import java.util.List;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import net.minecraft.network.chat.Component;

/**
 * 水力发电机方块实体类
 * 通过消耗水桶发电，每个水桶4000EU
 * 当水力发电机面前有水时也会产生微量电力
 *
 * 槽位结构：1个水桶槽 + 1个电池充电槽
 */
@SuppressWarnings("null")
public class mio_icif_water_generator extends AbstractGeneratorBlockEntity {

    // 槽位数量：2个水桶槽 + 1个电池槽
    public static final int SLOT_COUNT = 2;
    // 水桶槽索引
    public static final int BUCKET_SLOT = 0;
    // 电池充电槽索引
    public static final int BATTERY_SLOT = 1;

    // 能量容量（LV 级）
    public static final long ENERGY_CAPACITY = 64000L;
    public static final long MAX_RECEIVE = 0L; // 水力发电机不接受外部能量输入
    public static final long MAX_EXTRACT = 32L; // LV 级最大输出速率 32 EU/tick

    // 水槽容量：25000 mb
    public static final int WATER_CAPACITY = 25000;
    // 每个水桶的发电量
    public static final long ENERGY_PER_BUCKET = 6000L;   // 4000 before 0.1.11.455
    // 每个水桶的水量
    public static final int WATER_PER_BUCKET = 1000;
    // 面前有水时的微量发电量(EU/tick)
    public static final long WATER_FACE_GENERATION = 4L;   // 2 before 0.1.11.455
    /** EU/t while there is water in the tank. */
    private static final int TANK_GENERATION = 6;

    // 当前水槽中的水量 (mb)
    private int waterAmount = 0;
    // Energy owed by an already consumed millibucket when the EU buffer filled mid-unit.
    private int scexBufferedWaterEnergy;
    // 当前是否正在发电
    private boolean isGenerating = false;
    // 当前计算的发电量
    private long currentEnergyOutput = 0L;
    // 面前是否有水
    private boolean hasWaterInFront = false;
    /** 0.1.11.18: EU/t from the water in front: 2 x v^3 of its speed (WaterPhysics), 0..4; and that speed. */
    private int faceOutput;
    private double faceSpeed;
    public static final int MAX_FACE_GENERATION = 4;
    public int getFaceOutput() { return faceOutput; }
    public double getFaceSpeed() { return faceSpeed; }
    /** What moves the water in front ({@code WaterPhysics.Source}); 3 when it moves and the biome has none: it was placed. */
    public int waterSource() {
        if (level == null) return 0;
        var source = WaterPhysics.biomeSource(level, worldPosition);
        return faceSpeed > 0 && source == WaterPhysics.Source.NONE ? 3 : source.ordinal();
    }

    /**
     * 构造函数（用于 BlockEntityType.Builder）
     */
    public mio_icif_water_generator(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.WATER_GENERATOR_ENTITY_TYPE.get(),
              SlotLayout.builder().extra(1).battery().build(), 0L, ENERGY_CAPACITY, MAX_RECEIVE, MAX_EXTRACT, CableTier.LV);
    }

    /**
     * 检查面前是否有水
     */
    @org.jetbrains.annotations.Nullable
    private WaterPhysics.Source biomeSource;

    private void checkWaterInFront(Level level, BlockPos pos, BlockState state) {
        // 获取方块朝向
        Direction facing = state.getValue(StandardMachineBlock.FACING);
        // 检查朝向的方块是否是水
        BlockPos frontPos = pos.relative(facing);
        if (!level.isLoaded(frontPos)) { this.hasWaterInFront = false; return; }
        BlockState frontState = level.getBlockState(frontPos);
        this.hasWaterInFront = frontState.is(Blocks.WATER);
        // 0.1.11.18: the water's speed sets the output (a river, the tide, a canal or a waterfall; still water gives nothing)
        // 0.1.11.22: the biome once (it does not change), and nothing more without water in front
        if (biomeSource == null) biomeSource = WaterPhysics.biomeSource(level, pos);
        if (hasWaterInFront) {
            double biome = WaterPhysics.biomeSpeed(level, pos, biomeSource);
            faceSpeed = WaterPhysics.cellSpeed(level, frontPos, facing, biome);
        } else faceSpeed = 0;
        faceOutput = (int) Math.min(MAX_FACE_GENERATION, Math.round(WATER_FACE_GENERATION * faceSpeed * faceSpeed * faceSpeed));
    }

    /**
     * 尝试消耗水桶
     * 返回是否成功消耗
     */
    private boolean tryConsumeBucket() {
        ItemStack bucketStack = itemHandler.getStackInSlot(BUCKET_SLOT);
        if (bucketStack.isEmpty()) {
            return false;
        }

        // 检查是否是水桶
        if (bucketStack.is(Items.WATER_BUCKET)) {
            // 0.1.11.13: one bucket at a time in both energy modes (the old grid shrank a stack and lost its empty buckets)
            if (bucketStack.getCount() != 1) return false;
            // 检查水槽是否有足够空间
            int spaceAvailable = WATER_CAPACITY - waterAmount;
            if (spaceAvailable < WATER_PER_BUCKET) {
                return false;
            }

            // 消耗水桶，添加水量
            waterAmount += WATER_PER_BUCKET;
            itemHandler.setStackInSlot(BUCKET_SLOT, new ItemStack(Items.BUCKET));   // written through the slot

            setChanged();
            return true;
        }

        return false;
    }

    /**
     * 计算发电量
     */
    private long calculateEnergyOutput(Level level, BlockPos pos, BlockState state) {
        long output = 0;

        // 检查面前是否有水，产生微量电力
        checkWaterInFront(level, pos, state);
        if (hasWaterInFront) {
            output += faceOutput;
        }

        // 如果有水在水槽中，根据水量发电
        if (waterAmount > 0 || scexBufferedWaterEnergy > 0) {
            // 计算可以发多少电（每1000mb水发6000EU）
            // 每tick消耗1mb水，产生6EU
            output += TANK_GENERATION;
        }

        return output;
    }

    /**
     * 生成能量
     */
    @Override
    protected void generateEnergy() {
        if (outputScale() == 0) return;                                  // 0.1.8.4: switched off in the config
        long room = energyStorage.scexExactAmount().roomBelow(energyStorage.getCapacity()).whole();
        var step = ConsumableGeneration.plan(waterAmount, scexBufferedWaterEnergy,
            GeneratorOutput.rate(this, ENERGY_PER_BUCKET / WATER_PER_BUCKET), GeneratorOutput.rate(this, TANK_GENERATION), room,
            hasWaterInFront && faceOutput > 0 ? GeneratorOutput.rate(this, faceOutput) : 0);   // 0.1.8.4 output multiplier
        if (step.generated() > 0) {
            long generated = apiGenerateEnergy(step.generated(), false);
            if (generated != step.generated()) throw new IllegalStateException("Stable water-generation capacity changed");
            waterAmount = Math.toIntExact(step.fuelRemaining());
            scexBufferedWaterEnergy = Math.toIntExact(step.bufferedEnergy());
        }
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
     * 每tick更新逻辑
     */
    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_water_generator blockEntity) {
        if (level.isClientSide()) {
            return;
        }

        // 记录之前的发电状态
        boolean wasGenerating = blockEntity.isGenerating;

        // 尝试消耗水桶（如果槽位有水桶且水槽有空间）
        blockEntity.tryConsumeBucket();

        // 计算发电量
        blockEntity.currentEnergyOutput = blockEntity.calculateEnergyOutput(level, pos, state);

        // 检查能量存储是否已满
        boolean isEnergyFull = blockEntity.getEnergyStorage().getAmount() >=
                              blockEntity.getEnergyStorage().getCapacity();

        // 更新发电状态
        blockEntity.isGenerating = blockEntity.currentEnergyOutput > 0 && !isEnergyFull;

        // 如果可以发电且能量未满，则生成能量
        if (blockEntity.isGenerating) {
            blockEntity.generateEnergy();
        }

        // 先给充电槽中的物品充电（电网从储能取电）
        blockEntity.chargeItems();

        // 检查发电状态是否改变
        if (wasGenerating != blockEntity.isGenerating) {
            // 更新方块状态
            BlockState newState = level.getBlockState(pos);
            if (newState.hasProperty(StandardMachineBlock.ACTIVE)) {
                newState = newState.setValue(StandardMachineBlock.ACTIVE, blockEntity.isGenerating);
                level.setBlock(pos, newState, 3);
            }
        }

        // 标记方块实体已更新
        // 0.1.10.10 (D1): save mark only (setChanged() every tick also updated the six neighbours)
        TickMarks.saved(blockEntity);
    }

    /**
     * 获取燃料的燃烧时间（水力发电机不需要传统燃料）
     * @param fuel 燃料物品
     * @return 始终返回0，因为水力发电机使用水桶而非燃料
     */
    @Override
    public int getFuelBurnTime(ItemStack fuel) {
        // 水力发电机不使用传统燃料机制
        return 0;
    }

    /**
     * 检查是否正在燃烧/发电
     * 对于水力发电机，返回当前是否正在发电
     */
    @Override
    public boolean isBurning() {
        return isGenerating;
    }

    /**
     * 获取当前发电状态
     */
    public boolean isGenerating() {
        return isGenerating;
    }

    /**
     * <p><b>EN:</b> 0.1.8.1: green lamp (and loop sound) while the water generator generates.
     * <p><b>ZH:</b> 0.1.8.1：水力发电机发电时指示灯为绿色（并播放循环音效）。
     * <p><b>JA:</b> 0.1.8.1：水力発電機の発電中はランプを緑にする（ループ音も鳴る）。
     */
    @Override
    public MachineStatus machineStatus() {
        return isGenerating ? MachineStatus.RUNNING : super.machineStatus();
    }

    /**
     * 获取当前水量
     */
    public int getWaterAmount() {
        return waterAmount;
    }

    /**
     * 获取最大水量
     */
    public int getMaxWaterAmount() {
        return WATER_CAPACITY;
    }

    /**
     * 获取当前发电量
     */
    @Override public double availableOutput() { return currentEnergyOutput * outputScale(); }

    public long getCurrentEnergyOutput() {
        return currentEnergyOutput;
    }

    /**
     * 获取面前是否有水
     */
    public boolean hasWaterInFront() {
        return hasWaterInFront;
    }

    // ==================== WorldlyContainer 接口实现 ====================

    @Override
    public int[] getSlotsForFace(Direction side) {
        // 所有方向都可以访问水桶槽和电池槽
        return new int[]{BUCKET_SLOT, BATTERY_SLOT};
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        // 水桶槽：只接受水桶
        if (slot == BUCKET_SLOT) {
            return stack.is(Items.WATER_BUCKET);
        }
        // 电池槽：只接受电池类物品
        if (slot == BATTERY_SLOT) {
            return isBattery(stack);
        }
        return false;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        // 水桶槽可以提取（空桶）
        if (slot == BUCKET_SLOT) {
            return stack.is(Items.BUCKET);
        }
        // 电池槽可以提取
        if (slot == BATTERY_SLOT) {
            return true;
        }
        return false;
    }

    // ==================== NBT 数据保存 ====================

    @Override
    protected void state(StateIO s) {
        super.state(s);
        isGenerating = s.io("IsGenerating", isGenerating, StateIO.SYNC, StateIO.READING);
        waterAmount = s.io("WaterAmount", waterAmount, StateIO.SYNC);
        currentEnergyOutput = s.io("CurrentEnergyOutput", currentEnergyOutput, StateIO.SYNC, StateIO.READING);
        hasWaterInFront = s.io("HasWaterInFront", hasWaterInFront, StateIO.SYNC, StateIO.READING);
        scexBufferedWaterEnergy = s.io("scex_buffered_water_eu", scexBufferedWaterEnergy, StateIO.SYNC);
        if (s.loading()) {
            scexBufferedWaterEnergy = Math.clamp(scexBufferedWaterEnergy, 0, 3);
            waterAmount = Math.clamp(waterAmount, 0, WATER_CAPACITY);
        }
    }

    // ---- 0.1.11.13: pipes can fill the water tank (it took water buckets only) ----------------------------------------

    private final IFluidHandler waterHandler = new IFluidHandler() {
        @Override public int getTanks() { return 1; }
        @Override public FluidStack getFluidInTank(int tank) {
            return waterAmount > 0 ? new FluidStack(Fluids.WATER, waterAmount)
                : FluidStack.EMPTY;
        }
        @Override public int getTankCapacity(int tank) { return WATER_CAPACITY; }
        @Override public boolean isFluidValid(int tank, FluidStack stack) {
            return stack.getFluid().isSame(Fluids.WATER);
        }
        @Override public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || !isFluidValid(0, resource)) return 0;
            int filled = Math.min(resource.getAmount(), Math.max(0, WATER_CAPACITY - waterAmount));
            if (filled > 0 && action.execute()) { waterAmount += filled; setChanged(); }
            return filled;
        }
        @Override public FluidStack drain(FluidStack resource, FluidAction action) {
            return FluidStack.EMPTY;
        }
        @Override public FluidStack drain(int maxDrain, FluidAction action) {
            return FluidStack.EMPTY;
        }
    };

    public IFluidHandler getWaterHandler(Direction side) {
        return waterHandler;
    }

    /** The water in the tank and the current in front of it work together. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.output", GeneratorOutput.rate(this, TANK_GENERATION) + GeneratorOutput.rate(this, MAX_FACE_GENERATION), SpecSheet.Unit.EU_PER_TICK, SpecSheet.Sense.UP_TO);
        out.words("spec.mio_icif.conversion", Component.translatable("spec.mio_icif.conversion.value", "1 mB",
            Quantity.exact(GeneratorOutput.rate(this, ENERGY_PER_BUCKET / WATER_PER_BUCKET)) + " EU"), false);
        out.detail("spec.mio_icif.output_flow", GeneratorOutput.rate(this, MAX_FACE_GENERATION), SpecSheet.Unit.EU_PER_TICK, SpecSheet.Sense.UP_TO);
        out.detail("spec.mio_icif.water_tank", WATER_CAPACITY, SpecSheet.Unit.MILLIBUCKETS);
    }

    /** 0.1.11.446: neither moving water in front nor water in the tank. */
    @Override
    protected void explainSource(List<MachineProblem> out) {
        if (currentEnergyOutput > 0) return;
        if (!hasWaterInFront) out.add(MachineProblem.of(Cause.PLACE).about(Explain.about("no_water_in_front")));
        else if (biomeSource == WaterPhysics.Source.OCEAN) out.add(MachineProblem.of(Cause.WEATHER).about(Explain.about("slack_tide")));
        else out.add(MachineProblem.of(Cause.PLACE).about(Component.translatable("gui.mio_icif.water.source.none")));
        out.add(MachineProblem.of(Cause.NO_FLUID).about(Explain.name(Fluids.WATER)).at(BUCKET_SLOT));
    }
}
