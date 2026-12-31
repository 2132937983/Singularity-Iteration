package com.miophas.singularity_iteration.common.blockentity.generator;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractGeneratorBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.area.WorkArea;
import com.miophas.singularity_iteration.common.area.WorkAreaProvider;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.WindRoseBuffer;
import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.runtime.TickMarks;
import com.miophas.singularity_iteration.core.runtime.energy.SolarItemCharging;
import com.miophas.singularity_iteration.core.runtime.world.WindSim;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Unit;
import net.minecraft.network.chat.Component;

/**
 * 风力发电机方块实体类
 * 通过风力发电，发电量取决于风力强度、高度和周围障碍物
 * 
 * 槽位结构：1个电池充电槽
 */
@SuppressWarnings("null")
public class mio_icif_wind_generator extends AbstractGeneratorBlockEntity implements WorkAreaProvider {

    // 槽位数量：1个电池槽
    public static final int SLOT_COUNT = 1;
    // 电池充电槽索引
    public static final int BATTERY_SLOT = 0;

    // 电能容量（LV 级）
    public static final long ENERGY_CAPACITY = 64000L;
    public static final long MAX_RECEIVE = 0L; // 风力发电机不接受外部能量输入
    public static final long MAX_EXTRACT = 64L; // 两个 LV 包，64 EU/tick

    // 刷新间隔：6.4秒 = 128刻
    public static final int UPDATE_INTERVAL = 128;

    // 风力强度范围：0~40（风场的实际上限）
    public static final int MIN_WIND_STRENGTH = 0;
    public static final int MAX_WIND_STRENGTH = 40;

    // 障碍检测范围：向下2格、向上4格、向四周延伸4格（9x9x7空间）
    public static final int OBSTACLE_RANGE_HORIZONTAL = 4;
    public static final int OBSTACLE_RANGE_DOWN = 2;
    public static final int OBSTACLE_RANGE_UP = 4;

    // 高度阈值
    public static final int MIN_Y_FOR_GENERATION = 64;

    // 当前风力强度 (0-40)
    private int windStrength = 15;
    // 距离下次刷新的刻数
    private int ticksUntilUpdate = UPDATE_INTERVAL;
    // 当前是否正在发电
    private boolean isGenerating = false;
    // 当前计算的发电量
    private long currentEnergyOutput = 0L;
    // 当前检测到的障碍数量
    private int obstacleCount = 0;
    // 有效高度
    private int effectiveHeight = 0;

    /**
     * 构造函数（用于 BlockEntityType.Builder）
     */
    public mio_icif_wind_generator(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.WIND_GENERATOR_ENTITY_TYPE.get(),
              SlotLayout.builder().battery().build(), 0L, ENERGY_CAPACITY, MAX_RECEIVE, MAX_EXTRACT, CableTier.LV);
    }

    /**
     * 更新风力强度
     * 每6.4秒（128刻）刷新一次
     * 
     * 风力强度变化规则：
     * - 当0≤s≤20时，有10%的概率使强度+1
     * - 当20≤s≤30时，有10%的概率使强度-1
     * - 当0≤s≤9时，有s%的概率使强度-1
     * - 当21≤s≤30时，有(30-s)%的概率使强度+1
     */
    private void updateWindStrength() {
        // 0.1.11.9: the dimension's wind field (the same as the kinetic wind generator and the wind meter); this machine
        // used to walk its own random wind, so two generators side by side showed different winds
        if (!(level instanceof ServerLevel server)) return;
        var sim = WindSim.get(server);
        windStrength = Math.max(MIN_WIND_STRENGTH, sim.getWindStrength());
        windBearing = sim.getWindDirection();
        rose.add(windBearing, (int) sim.getWindAt(worldPosition.getY() + 0.5));
    }

    // ---- 0.1.11.9: the wind rose and the menu data
    private int windBearing;
    private final WindRoseBuffer rose =
        new WindRoseBuffer();

    public int getWindBearing() { return windBearing; }
    public WindRoseBuffer getRose() { return rose; }

    /** The height where output starts: one block above the dimension's sea level (64 in the overworld). */
    public int baseHeight() {
        return level == null ? MIN_Y_FOR_GENERATION : level.getSeaLevel() + 1;
    }

    /** Weather factor of the wind field: rain 1.25, thunder 1.5. */
    public double weather() {
        if (level == null) return 1.0;
        return level.isThundering() ? 1.5 : level.isRaining() ? 1.25 : 1.0;
    }

    /**
     * 检测周围障碍物数量
     * 以发电机为中心，向下2格、向上下各4格所形成9x9x7空间
      * 任何非空气方块（除去发电机本身）都会被视作障碍物
     */
    private void checkObstacles(Level level, BlockPos pos) {
        int count = 0;
        
        // 遍历9x9x7空间
        for (int dx = -OBSTACLE_RANGE_HORIZONTAL; dx <= OBSTACLE_RANGE_HORIZONTAL; dx++) {
            for (int dz = -OBSTACLE_RANGE_HORIZONTAL; dz <= OBSTACLE_RANGE_HORIZONTAL; dz++) {
                for (int dy = -OBSTACLE_RANGE_DOWN; dy <= OBSTACLE_RANGE_UP; dy++) {
                    // 跳过发电机本身的位置
                    if (dx == 0 && dy == 0 && dz == 0) {
                        continue;
                    }
                    
                    BlockPos checkPos = pos.offset(dx, dy, dz);
                    // Unknown adjacent chunks are obstacles; never load them for a generator scan.
                    if (!level.isLoaded(checkPos)) { count++; continue; }
                    BlockState state = level.getBlockState(checkPos);
                    
                    // 如果不是空气方块，算作障碍物
                    if (!state.isAir()) {
                        count++;
                    }
                }
            }
        }
        
        this.obstacleCount = count;
    }

    /**
     * 计算发电量
      * 公式：p = w * s * (h - 64) / 300
      * 其中
      * - w为天气因素系数：晴天时w=1，雨天时w=1.2，雷雨天时w=1.5
      * - s为风力强度
      * - h为有效高度 = y - c（y轴坐标减去障碍数量）
      * - 若计算结果为负数则视为0
      * - y<64时无论如何都不可能产出任何能量
     */
    private int calculateEnergyOutput(Level level, BlockPos pos) {
        int y = pos.getY();
        int base = baseHeight();   // 0.1.11.9: the dimension's sea level + 1 (was always 64)
        if (y < base) {
            this.effectiveHeight = 0;
            return 0;
        }
        
        // 检测障碍物
        checkObstacles(level, pos);
        
        // 计算有效高度
        this.effectiveHeight = y - obstacleCount;
        
        // 有效高度小于64时无法发电
        if (effectiveHeight < base) {
            return 0;
        }
        
        // 获取天气系数
        double weatherFactor = weather();   // 0.1.11.9: rain 1.25 like the wind field (was 1.2)
        
        // 计算发电量：p = w * s * (h - 64) / 300
        double output = weatherFactor * windStrength * (effectiveHeight - base) / WIND_HEIGHT_PER_EU;
        
        // 返回整数发电量，负数视为0
        return Math.max(0, (int) Math.round(output));
    }

    /**
     * 生成能量
     * 根据当前计算的发电量生成能量
     */
    @Override
    protected void generateEnergy() {
        if (currentEnergyOutput <= 0) {
            return;
        }
        
         // 使用 CustomEUEnergyStorage 的 generateEnergyInternal 方法
         // 这样可以绕过 maxReceive=0 的限制
        long energyGenerated = Math.min(scaleOutput(currentEnergyOutput),   // 0.1.8.4 output multiplier
            energyStorage.getCapacity() - energyStorage.getAmount());
        if (energyGenerated > 0) {
            apiGenerateEnergy(energyGenerated, false);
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
     * 
      * 注意：先分配能量，再检查是否应该停止发电
      * 这样可以避免因内部存储满就停止发电，而实际上能量可以通过电网输出
     */
    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_wind_generator blockEntity) {
        if (level.isClientSide()) {
            return;
        }

         // 记录之前的发电状态
        boolean wasGenerating = blockEntity.isGenerating;

         // 更新倒计时
        blockEntity.ticksUntilUpdate--;
        
        // 每128刻更新一次风力强度和发电量
        if (blockEntity.ticksUntilUpdate <= 0) {
            blockEntity.ticksUntilUpdate = UPDATE_INTERVAL;
            blockEntity.updateWindStrength();
            blockEntity.currentEnergyOutput = blockEntity.calculateEnergyOutput(level, pos);
        }

        // 先给充电槽中的物品充电（电网从储能取电）
        blockEntity.chargeItems();

        // 检查能量存储是否已满：已满时停止发电
        boolean isEnergyFull = blockEntity.getEnergyStorage().getAmount() >=
                              blockEntity.getEnergyStorage().getCapacity();

        // 更新发电状态
        blockEntity.isGenerating = blockEntity.currentEnergyOutput > 0 && !isEnergyFull;

        // 如果可以发电且能量未满，则生成能量
        if (blockEntity.isGenerating) {
            blockEntity.generateEnergy();
        }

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
     * 获取燃料的燃烧时间（风力发电机不需要燃料）
     * @param fuel 燃料物品
      * @return 始终返回0，因为风力不需要燃料
     */
    @Override
    public int getFuelBurnTime(ItemStack fuel) {
        // 风力发电机不需要燃料，始终返回0
        return 0;
    }

    /**
      * 检查是否正在燃烧发电
     * 对于风力发电机，返回当前是否正在发电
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
     * <p><b>EN:</b> 0.1.8.1: the lamp is green while the rotor generates. The prefab rule
     * (green only while fuel burns) never applied to a wind generator. The status tracker
     * syncs this state, so the client loop sound can start.
     * <p><b>ZH:</b> 0.1.8.1：转子发电时指示灯为绿色。预制类规则（仅燃料燃烧时为绿色）从不适用于风力发电机。
     * 状态追踪器会同步此状态，客户端循环音效因此可以启动。
     * <p><b>JA:</b> 0.1.8.1：ローターが発電中はランプを緑にする。プレハブの規則（燃料燃焼中だけ緑）は風力発電機に
     * 当てはまらなかった。状態トラッカーがこの状態を同期するので、クライアントのループ音が始まる。
     */
    @Override
    public MachineStatus machineStatus() {
        return isGenerating ? MachineStatus.RUNNING : super.machineStatus();
    }

    /**
     * 获取当前风力强度
     */
    public int getWindStrength() {
        return windStrength;
    }

    /**
      * 获取当前发电量
     */
    @Override public double availableOutput() { return currentEnergyOutput * outputScale(); }

    public long getCurrentEnergyOutput() {
        return currentEnergyOutput;
    }

    /**
     * 获取当前障碍数量
     */
    public int getObstacleCount() {
        return obstacleCount;
    }

    /**
     * 获取有效高度
     */
    public int getEffectiveHeight() {
        return effectiveHeight;
    }

    // ==================== WorldlyContainer 接口实现 ====================

    @Override
    public int[] getSlotsForFace(Direction side) {
         // 所有方向都可以访问电池
        return new int[]{BATTERY_SLOT};
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        // 电池槽：只接受电池类物品
        if (slot == BATTERY_SLOT) {
            return isBattery(stack);
        }
        return false;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
         // 电池槽可以提取
        return slot == BATTERY_SLOT;
    }

    // ==================== NBT 数据保存 ====================

    @Override
    protected void state(StateIO s) {
        super.state(s);
        isGenerating = s.io("IsGenerating", isGenerating, StateIO.SYNC, StateIO.READING);
        windStrength = s.io("WindStrength", windStrength, StateIO.SYNC, StateIO.READING);
        ticksUntilUpdate = s.io("TicksUntilUpdate", ticksUntilUpdate, StateIO.READING);
        currentEnergyOutput = s.io("CurrentEnergyOutput", currentEnergyOutput, StateIO.SYNC, StateIO.READING);
        obstacleCount = s.io("ObstacleCount", obstacleCount, StateIO.SYNC, StateIO.READING);
        effectiveHeight = s.io("EffectiveHeight", effectiveHeight, StateIO.SYNC, StateIO.READING);
        if (s.loading()) {
            windStrength = Math.clamp(windStrength, MIN_WIND_STRENGTH, MAX_WIND_STRENGTH);
            ticksUntilUpdate = 0;
            if (!s.receiving()) currentEnergyOutput = 0;
        }
    }

    @Override
    public List<WorkArea> workAreas() {
        // Obstacles inside this box reduce the wind output.
        return List.of(WorkArea.box(worldPosition, OBSTACLE_RANGE_HORIZONTAL, OBSTACLE_RANGE_DOWN, OBSTACLE_RANGE_UP,
            OBSTACLE_RANGE_HORIZONTAL, WorkArea.FIELD));
    }

    // ---- 0.1.11.446: why it makes nothing, or less than its height allows ---------------------------------------------

    /** Wind x height for 1 EU/t. */
    private static final double WIND_HEIGHT_PER_EU = 300;   // 750 before 0.1.11.455
    /** Wind x height that makes the first EU: the output is their product over {@link #WIND_HEIGHT_PER_EU}, rounded. */
    private static final double FIRST_EU = WIND_HEIGHT_PER_EU / 2;
    /** Blocks above {@link #baseHeight()} that the strongest wind needs in clear weather. */
    private static final int CLEAR_HEIGHT = (int) Math.ceil(FIRST_EU / MAX_WIND_STRENGTH);

    /** 0.1.11.455: up to two packets a tick, for a strong wind at a great height; the voltage stays as it was. */
    @Override
    public int getPacketCount() { return 2; }

    /** The wind and the height set the output, thus there is no one figure. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        int blocks = 100;
        out.words("spec.mio_icif.output", Component.translatable("spec.mio_icif.output.wind", blocks,
            Quantity.exact(blocks * MAX_WIND_STRENGTH / WIND_HEIGHT_PER_EU * outputScale(), 1), MAX_WIND_STRENGTH), true);
    }

    @Override
    protected void explainSource(List<MachineProblem> out) {
        int base = baseHeight(), height = worldPosition.getY() - base, free = effectiveHeight - base;
        if (currentEnergyOutput > 0) {
            long unblocked = free > 0 ? Math.round(currentEnergyOutput * (double) height / free) : 0;
            if (isGenerating && unblocked > currentEnergyOutput)
                out.add(MachineProblem.of(Cause.DERATED).about(Explain.about("blocks_around", obstacleCount)).amount(currentEnergyOutput, unblocked, Unit.EU_PER_TICK));
        } else if (height < CLEAR_HEIGHT) {
            out.add(MachineProblem.of(Cause.PLACE).about(Explain.about("too_low", base + CLEAR_HEIGHT)));
        } else if (effectiveHeight == 0 && obstacleCount == 0) {   // it measures every UPDATE_INTERVAL ticks, and not at once
            out.add(MachineProblem.of(Cause.WEATHER).about(Explain.about("measuring_wind"))
                .amount((UPDATE_INTERVAL - ticksUntilUpdate) / 20.0, UPDATE_INTERVAL / 20.0, Unit.SECONDS));
        } else if (free < CLEAR_HEIGHT) {
            out.add(MachineProblem.of(Cause.PLACE).about(Explain.about("blocks_lower", obstacleCount, effectiveHeight, base + CLEAR_HEIGHT)));
        } else {
            out.add(MachineProblem.of(Cause.WEATHER).about(Component.translatable("gui.mio_icif.wind.state.weak"))
                .amount(windStrength, Math.ceil(FIRST_EU / (weather() * free)), Unit.NONE));
        }
    }

    /** 0.1.11.448: what the machine does now, for its sound. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        out.load((double) getWindStrength() / MAX_WIND_STRENGTH).speed(Math.sqrt(Math.max(0, (double) getWindStrength() / MAX_WIND_STRENGTH)));
    }
}
