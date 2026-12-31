package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.runtime.NeighbourCaps;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.blockentity.MachineConversion;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractHeatBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.api.capability.IMioIcifCapabilities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import com.miophas.singularity_iteration.common.block.producer.mio_icif_block_steam_generator;
import com.miophas.singularity_iteration.common.menu.producer.SteamGeneratorMenu;
import com.miophas.singularity_iteration.common.registry.BlockEntityCapabilities;
import com.miophas.singularity_iteration.core.prefab.fluid.FluidTankGroup;
import com.miophas.singularity_iteration.core.runtime.TickMarks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Unit;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_stirling_generator;

/**
 * 蒸汽机方块实
 * 用水 + HU 热量产生蒸汽或过热蒸
 *
 * 工作原理
 * - 从除正面外的其他面接
HU 热量
 * - 消耗水/蒸馏水产生蒸
 * - 1 mB 
= 100 mB 蒸汽，消
100 HU
 * - 使用普通水会钙化，蒸馏水不
 */
@SuppressWarnings("null")
public class mio_icif_steam_generator extends AbstractHeatBlockEntity implements BlockEntityCapabilities.ItemOwner, BlockEntityCapabilities.FluidOwner, BlockEntityCapabilities.HeatOwner {

    private static final SlotLayout LAYOUT = SlotLayout.builder()
        .extra(2)
        .upgrade(2)
        .build();

    // 槽位定义
    public static final int WATER_BUCKET_SLOT = 0;   // 水桶输入
public static final int EMPTY_BUCKET_SLOT = 1;   // 空桶输出
public static final int UPGRADE_SLOT_START = 2;  // 升级槽起
public static final int UPGRADE_SLOT_COUNT = 2;  // 升级槽数
public static final int TOTAL_SLOTS = 4;

    // 流体容量
    public static final int WATER_TANK_CAPACITY = 10000;  // 水槽 10 
// 内部蒸汽罐已按原版 IC2 雪藏：IC2 产汽后直接推送给相邻容器，不缓存。
    // 容量置 0 让存储失效，同时保留 NBT 字段以兼容旧存档（残留蒸汽会被推送出去）。
    public static final int STEAM_TANK_CAPACITY = 0; // 蒸汽

    // 工作参数（原
/** °C per HU. 0.1.11.455: 4 times as fast (0.0005 before): 40,000 HU to boiling, not 160,000; what it stores comes back as steam at the same rate. */
public static final float HEAT_PER_HU = 2.0E-3F;
    public static final float COOLING_PER_TICK = 0.01F; // 不工作时
    public static final float MAX_SYSTEM_HEAT = 500.0F; // 系统热量上限（超过爆炸）
    public static final int MAX_HU_PER_TICK = 1200;     // 
    /** °C above the boiling point at which it stops taking heat. */
    public static final float THERMOSTAT = 20.0F;
    public static final int STEAM_EXPANSION = 100;      // 1mB
    public static final int MAX_PRESSURE = 300;         // 压力阀上限（bar）
    public static final int MAX_INPUT_MB = 1000;        // 给水量上限（mB/t）
    public static final int SUPERHEATED_PRESSURE = 220; // 从该压力起目标温度达到 374℃，产出过热蒸汽

    public static final int MAX_CALCIFICATION = 100000; // 钙化上限（原版）
    public static final float EPSILON = 1.0E-4F;

    // 热量配置（对齐原版 IC2：没有 HU 容器，每 tick 直接向邻居索取至多 1200 HU）
    public static final int HEAT_CAPACITY = MAX_HU_PER_TICK;
    public static final int MAX_HEAT_RECEIVE = MAX_HU_PER_TICK;
    public static final int MAX_HEAT_EXTRACT = 0;
    public static final int MAX_TEMP = 500;
    public static final float HEAT_LOSS_FACTOR = 0.0f;

    // 流体存储
    protected final FluidTank waterTank;
    protected final FluidTank steamTank;
    private final IFluidHandler combinedFluidHandler;

    // 状态
private int calcification = 0;
private boolean isWorking = false;
// 过热爆炸只能触发一次（每个 tick 内 heatup 可能被调用多次）
private boolean overheated = false;

    // 原版 IC2 核心参数
    private static final float INITIAL_TEMPERATURE = 20.0F;
    private float systemHeat = INITIAL_TEMPERATURE; // 系统热量/温度（从环境温度开始）
    private int pressure = 0;         // 压力阀 0-300
    private int inputMB = 0;          // 水流量设

    // 输出类型记录（供 GUI 显示
@SuppressWarnings("null")
public enum OutputType { NONE, WATER, DISTILLEDWATER, STEAM, SUPERHEATEDSTEAM }
    private OutputType outputFluid = OutputType.NONE;
    private int outputMB = 0;

    // 上一 tick 的输入输出速率，供 GUI 显示（IC2 风格
private int lastWaterInput = 0;   // mB/t
    private int lastSteamOutput = 0;  // mB/t
    private long lastHeatInput = 0;


    public mio_icif_steam_generator(BlockPos pos, BlockState state) {
        this(pos, state, mio_icif_block_entities.STEAM_GENERATOR_ENTITY_TYPE.get());
    }

    public mio_icif_steam_generator(BlockPos pos, BlockState state, BlockEntityType<?> type) {
        super(type, pos, state, HEAT_CAPACITY, MAX_HEAT_RECEIVE, MAX_HEAT_EXTRACT,
              20, MAX_TEMP, HEAT_LOSS_FACTOR);

        this.waterTank = new FluidTank(WATER_TANK_CAPACITY, fluidStack -> {
            if (fluidStack.isEmpty()) return true;
            return fluidStack.getFluid() == Fluids.WATER || fluidStack.getFluid() == mio_icif_fluids.DISTILLEDWATER.get();
        });

        this.steamTank = new FluidTank(STEAM_TANK_CAPACITY, fluidStack -> {
            if (fluidStack.isEmpty()) return true;
            return fluidStack.getFluid() == mio_icif_fluids.STEAM.get()
                || fluidStack.getFluid() == mio_icif_fluids.SUPERHEATEDSTEAM.get();
        });
        this.combinedFluidHandler = FluidTankGroup
            .inputOutput(waterTank, steamTank);

        // 初始化槽位布局和物品处理器
        this.slotLayout = LAYOUT;
        this.itemHandler = createItemHandler(LAYOUT);
        this.itemHandler.setValidator((slot, stack, slotType) -> mio_icif_steam_generator.this.isItemValidForSlot(slot, stack));
    }

    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        return false;   // 原版 IC2 的蒸汽机没有物品槽；槽位和 NBT 只为旧存档保留
    }

    /**
     * 
tick 更新逻辑（原
IC2 风格
 */
    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_steam_generator blockEntity) {
        if (level.isClientSide()) return;

        // 原版 IC2（L67）：systemHeat 每 tick 的下限 = 生物群系温度
        blockEntity.systemHeat = Math.max(blockEntity.systemHeat, blockEntity.biomeTemperature());

        boolean calcified = blockEntity.isCalcified();

        // 原版 IC2：钙化时 work() 不会被调用，因此也不会向邻居索取热量（本 tick 不取热）
        if (!calcified) {
            blockEntity.receiveHeatFromSides();
        }

        boolean wasWorking = blockEntity.isWorking;

        if (calcified) {
            // 原版 IC2：钙化时只停机，冷却由下面统一的 !isWorking 分支处理（避免双重冷却）
            blockEntity.isWorking = false;
        } else {
            blockEntity.isWorking = blockEntity.work();
            // 原版 IC2 没有 HU 缓冲：本 tick 没用完的热量统一注入系统热量，不跨 tick 留存
            long leftoverHeat = blockEntity.heatStorage.getHeatStored();
            if (leftoverHeat > 0) {
                blockEntity.heatStorage.consumeHeatInternal(leftoverHeat, false);
                blockEntity.heatup((int) leftoverHeat);
            }
        }

        if (!blockEntity.isWorking) {
            blockEntity.cooldown(COOLING_PER_TICK);
        }

        if (wasWorking != blockEntity.isWorking) {
            blockEntity.updateBlockState(blockEntity.isWorking);
        }

        // 0.1.10.10 (D1): save mark only (setChanged() every tick also updated the six neighbours)
        TickMarks.saved(blockEntity);
    }

    /** IC2 requestHeat: inspect all six neighbours; each heat source restricts its output face. */
    private void receiveHeatFromSides() {
        if (level == null || level.isClientSide()) return;

        lastHeatInput = 0;
        // 0.1.11.455: the thermostat. Above what it needs it takes no more heat: a boiler that ran out of water, or whose pressure was
        // turned down, heated on until it blew up.
        if (hotEnough()) return;
        long heatNeeded = HEAT_CAPACITY - heatStorage.getHeatStored();
        if (heatNeeded <= 0) return;

        // 原版 IC2（TileEntitySteamGenerator#requestHeat）：遍历全部 6 面找热源，不排除正面
        for (Direction direction : Direction.values()) {
            if (heatNeeded <= 0) return;

            BlockPos neighborPos = worldPosition.relative(direction);
            IMioIcifCapabilities.IHeatStorage adjacentHeat = NeighbourCaps.get(this, IMioIcifCapabilities.HEAT_STORAGE_BLOCK, direction);

            if (adjacentHeat != null && adjacentHeat.canExtractHeat()) {
                long heatToExtract = Math.min(heatNeeded, adjacentHeat.getHeatStored());
                long extracted = adjacentHeat.extractHeat(heatToExtract, false);
                if (extracted > 0) {
                    heatStorage.receiveHeat(extracted, false);
                    lastHeatInput += extracted;
                    heatNeeded -= extracted;
                }
            }
        }
    }

    /** IC2 steam cycle: account for each received HU once, including fractional steam costs. */
    private boolean work() {
        lastWaterInput = 0;
        lastSteamOutput = 0;
        outputMB = 0;
        outputFluid = OutputType.NONE;

        // 原版 IC2（TileEntitySteamGenerator#work L83-85）：requestHeat(1200) 取不到热量
        // → 直接停机，既不产汽也不积热。热量缓冲不会跨 tick 留存（见 tick 末尾的统一注入）。
        if (heatStorage.getHeatStored() <= 0) {
            lastHeatInput = 0;
            return false;
        }

        // 没有水或流量
    if (waterTank.getFluidAmount() <= 0 || inputMB <= 0) {
            // 原版 IC2（L91-94）：只把本 tick 抽到的 HU 全部注入 systemHeat，仍算“工作”
            long stored = heatStorage.getHeatStored();
            if (stored > 0) {
                heatStorage.consumeHeatInternal(stored, false);
                lastHeatInput = stored;
                heatup((int) stored);
            } else {
                lastHeatInput = 0;
            }
            return true;
        }

        Fluid inputFluid = waterTank.getFluid().getFluid();
        boolean hasDistilledWater = inputFluid == mio_icif_fluids.DISTILLEDWATER.get();
        int maxAmount = Math.min(inputMB, waterTank.getFluidAmount());

        // 压力=0 且温
        if (pressure == 0 && systemHeat < 99.9999F) {
            lastWaterInput = maxAmount;
            outputMB = maxAmount;
            outputFluid = hasDistilledWater ? OutputType.DISTILLEDWATER : OutputType.WATER;
            int transferred = outputFluidToNeighbors(inputFluid, maxAmount);
            if (transferred > 0) {
                waterTank.drain(transferred, IFluidHandler.FluidAction.EXECUTE);
            }
            // 仍需要加
        // 原版 IC2（L108-121）：热量不足以烧开时，把本 tick 抽到的 HU 全部注入系统热量
            // （不再限流到 500 HU/tick，也不再在 90℃ 提前停止加热）
            long heatingHu = heatStorage.getHeatStored();
            if (heatingHu > 0) {
                heatStorage.consumeHeatInternal(heatingHu, false);
                lastHeatInput = heatingHu;
                heatup((int) heatingHu);
            } else {
                lastHeatInput = 0;
            }
            return true;
        }

        float hUneeded = huPerMb(pressure);
        float targetTemp = targetTemperature();
        float reqHeat = targetTemp - systemHeat;

        // === 先计算实际需要的 HU ===
        int huForHeating = 0;
        if (reqHeat > EPSILON) {
            huForHeating = (int) Math.ceil(reqHeat / HEAT_PER_HU);
        }

        // 原版 IC2（L83-85）：每 tick 无条件索取至多 1200 HU（有多少要多少，不做"按需"限流），
        // Debit the whole received batch exactly once. Remaining HU below is a local
        // balance, not heat left in storage for tick() to inject a second time.
        long heatInput = heatStorage.consumeHeatInternal(Math.min(heatStorage.getHeatStored(), MAX_HU_PER_TICK), false);

        if (heatInput <= 0) {
            lastHeatInput = 0;
            return false;
        }

        lastHeatInput = heatInput;

        float remainingHu = heatInput;

        if (huForHeating > 0 && remainingHu > 0) {
            if (heatInput <= huForHeating) {
                heatup(heatInput);
                return true;
            }
            heatup(huForHeating);
            remainingHu -= huForHeating;
            reqHeat = targetTemp - systemHeat;
        }

        // === 用剩
        // 原版 IC2（L136-138）：系统热可预支 availableSystemHu（可能为负，从而减少产汽量）
        float availableSystemHu = Math.min(-reqHeat / HEAT_PER_HU, (float) (MAX_HU_PER_TICK - heatInput));
        int activeAmount = Math.min(maxAmount, (int) ((remainingHu + availableSystemHu) / hUneeded));
        if (activeAmount < 0) activeAmount = 0;
        if (activeAmount > 0) {
            // IC2 keeps the fractional HU cost (221 bar is not an integer HU/mB).
            remainingHu -= activeAmount * hUneeded;
            // 原版 IC2（L146-148）：抵扣后为负 → 不足部分由系统热支付，随即冷却
            if (remainingHu < 0) {
                cooldown(-remainingHu * HEAT_PER_HU);
                reqHeat = targetTemp - systemHeat;
            }
        }

        // === 如果温度高于目标，用冷却水生产蒸汽来降温 ===
        int coolingAmount = 0;
        if (reqHeat <= -0.1001F) {
            coolingAmount = Math.min(maxAmount, (int) (-reqHeat / 0.1F));
            coolingAmount = Math.min(coolingAmount, 20);
            // 原版 IC2（L157-158）：降温消耗的水同时直接冷却系统热
            cooldown(coolingAmount * 0.1F);
        }

        // 原版 IC2（L164-165）：没用完的 HU 注入系统热
        if (remainingHu > 0) {
            heatup(remainingHu);
        }

        int totalAmount = Math.max(activeAmount, coolingAmount);
        // 原版 IC2（L169）：totalAmount <= 0 直接 return，return 前不再降温
        // （该降温已由上面的 coolingAmount 分支按 L157-158 做过）。
        if (totalAmount <= 0) return true;

        // 钙化（普通水
    if (!hasDistilledWater) {
            calcification += totalAmount;
        }

        waterTank.drain(totalAmount, IFluidHandler.FluidAction.EXECUTE);
        lastWaterInput = totalAmount;

        // 温度高于目标时，这部分降温消耗的水不计入蒸汽产量
        // 原版 IC2（L181）：直接 return，不再额外降温。
        if (activeAmount <= 0) return true;

        outputMB = activeAmount * STEAM_EXPANSION;

        Fluid outputFluidType;
        if (systemHeat >= 373.9999F) {
            outputFluidType = mio_icif_fluids.SUPERHEATEDSTEAM.get();
            outputFluid = OutputType.SUPERHEATEDSTEAM;
        } else {
            outputFluidType = mio_icif_fluids.STEAM.get();
            outputFluid = OutputType.STEAM;
        }

        // 1. 先填内部蒸汽
    FluidStack steamStack = new FluidStack(outputFluidType, outputMB);
        int filledInternal = steamTank.fill(steamStack, IFluidHandler.FluidAction.EXECUTE);
        int remainingOutput = outputMB - filledInternal;

        // 2. 内部满了才往外推
        int transferredToNeighbors = 0;
        if (remainingOutput > 0) {
            transferredToNeighbors = outputSteamToNeighbors(outputFluidType, remainingOutput);
            remainingOutput -= transferredToNeighbors;
        }

        // 3. 内外都满了才处理溢出
        if (remainingOutput > 0) {
            if (level.random.nextInt(10) == 0) {
                // 原版 IC2（L199-201）：余汽溢出时低强度热爆炸
                level.explode(null, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, 1.0F, Level.ExplosionInteraction.NONE);
            } else if (remainingOutput >= STEAM_EXPANSION) {
                waterTank.fill(new FluidStack(inputFluid, remainingOutput / STEAM_EXPANSION), IFluidHandler.FluidAction.EXECUTE);
            }
        }

        lastSteamOutput = filledInternal + transferredToNeighbors;
        return true;
    }

    /** 在 {@code pressure} bar 下烧开 1 mB 水所需的 HU（IC2：0 bar 100 HU，220 bar 200 HU）。 */
    public static float huPerMb(int pressure) {
        return 100.0F + pressure / 220.0F * 100.0F;
    }

    /**
     * 供 JEI 展示的产汽转换：1 mB 水膨胀为 100 mB 蒸汽，低于 {@link #SUPERHEATED_PRESSURE} 出普通蒸汽，
     * 达到后出过热蒸汽。
     */
    public static List<MachineConversion> conversions() {
        var machine = mio_icif_blocks.STEAM_GENERATOR.get();
        Fluid[] water = {Fluids.WATER, mio_icif_fluids.DISTILLEDWATER.get()};
        return List.of(
            MachineConversion.of(machine).fluidIn(1, water).fluidOut(mio_icif_fluids.STEAM.get(), STEAM_EXPANSION)
                .note("conversion.mio_icif.steam_generator.below", SUPERHEATED_PRESSURE)
                .note("conversion.mio_icif.steam_generator.heat", huPerMb(0), huPerMb(SUPERHEATED_PRESSURE))
                .note("conversion.mio_icif.steam_generator.calcification")
                .build(),
            MachineConversion.of(machine).fluidIn(1, water).fluidOut(mio_icif_fluids.SUPERHEATEDSTEAM.get(), STEAM_EXPANSION)
                .note("conversion.mio_icif.steam_generator.pressure", SUPERHEATED_PRESSURE, MAX_PRESSURE)
                .note("conversion.mio_icif.steam_generator.heat", huPerMb(SUPERHEATED_PRESSURE), huPerMb(MAX_PRESSURE))
                .note("conversion.mio_icif.steam_generator.calcification")
                .build());
    }

    private void heatup(float huInput) {
        if (huInput < 0) return;
        systemHeat += huInput * HEAT_PER_HU;
        // 对齐原版 IC2（TileEntitySteamGenerator L210-220）：
        //   world.setBlockToAir(pos) + ExplosionIC2(power=10, dropRate=0.01F, Type.Heat)
        // 用 vanilla 的等价热爆实现：ExplosionInteraction.NONE = 不破坏方块、仅伤害实体，
        // 本机则显式 removeBlock 摧毁。overheated 旗标避免同一 tick 内多次 heatup 重复引爆。
        if (systemHeat > MAX_SYSTEM_HEAT && level != null && !overheated) {
            overheated = true;
            level.removeBlock(worldPosition, false);
            level.explode(null, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5,
                    10.0F, Level.ExplosionInteraction.NONE);
            systemHeat = MAX_SYSTEM_HEAT;
        }
    }

    private void cooldown(float cool) {
        if (cool < 0) return;
        // 对齐原版 IC2 BiomeUtil.getBiomeTemperature：温度下限 = 生物群系温度
        systemHeat = Math.max(systemHeat - cool, biomeTemperature());
    }

    /** 对齐原版 IC2 BiomeUtil.getBiomeTemperature：炎热生物群系 45、寒冷 0、其余 25。 */
    private int biomeTemperature() {
        if (level == null) return 25;
        float base = level.getBiome(worldPosition).value().getBaseTemperature();
        if (base >= 1.0F) return 45;
        if (base <= 0.15F) return 0;
        return 25;
    }

    private boolean isCalcified() {
        return calcification >= MAX_CALCIFICATION;
    }

    /**
     * 将指定流体输出到相邻容器（尝试所
6 个方向，原版 IC2 风格），返回实际传输
 */
    private int outputFluidToNeighbors(Fluid fluid, int amount) {
        if (level == null || amount <= 0) return 0;
        int totalTransferred = 0;
        for (Direction dir : Direction.values()) {
            BlockPos neighborPos = worldPosition.relative(dir);
            IFluidHandler neighborHandler = NeighbourCaps.at(this,
                Capabilities.FluidHandler.BLOCK,
                neighborPos, dir.getOpposite());
            if (neighborHandler != null) {
                // 原版 IC2（LiquidUtil.distribute）：把剩余量一次性全部分发给该邻居，
                // 不做每面 1000 mB/tick 的人为限流（接收量只由邻居自己的罐容量决定）
                FluidStack toDrain = new FluidStack(fluid, amount - totalTransferred);
                int filled = neighborHandler.fill(toDrain, IFluidHandler.FluidAction.EXECUTE);
                if (filled > 0) {
                    totalTransferred += filled;
                    if (totalTransferred >= amount) return totalTransferred;
                }
            }
        }
        return totalTransferred;
    }

    /**
     * 将蒸汽输出到相邻流体容器，返回实际传输量
     */
    private int outputSteamToNeighbors(Fluid fluid, int amount) {
        return outputFluidToNeighbors(fluid, amount);
    }

    private void updateBlockState(boolean working) {
        if (level == null || level.isClientSide()) return;
        BlockState state = getBlockState();
        if (state.hasProperty(mio_icif_block_steam_generator.LIT)) {
            level.setBlock(worldPosition, state.setValue(
                mio_icif_block_steam_generator.LIT, working), 3);
        }
    }

    /**
     * 0.1.11.455: the boiler's heat port as its neighbours see it. A source that pushes its heat (an electric or a fluid heater, a heat
     * exchanger) meets the same thermostat as one that is asked for it: past the line nothing goes in, and nothing is lost.
     */
    private final IMioIcifCapabilities.IHeatStorage thermostat = new IMioIcifCapabilities.IHeatStorage() {
        @Override public long receiveHeat(long maxReceive, boolean simulate) { return hotEnough() ? 0 : heatStorage.receiveHeat(maxReceive, simulate); }
        @Override public long extractHeat(long maxExtract, boolean simulate) { return heatStorage.extractHeat(maxExtract, simulate); }
        @Override public long getHeatStored() { return heatStorage.getHeatStored(); }
        @Override public long getMaxHeatStored() { return heatStorage.getMaxHeatStored(); }
        @Override public long getMaxReceive() { return heatStorage.getMaxReceive(); }
        @Override public long getMaxExtract() { return heatStorage.getMaxExtract(); }
        @Override public boolean canExtractHeat() { return heatStorage.canExtractHeat(); }
        @Override public boolean canReceiveHeat() { return heatStorage.canReceiveHeat() && !hotEnough(); }
        @Override public int getTemperature() { return heatStorage.getTemperature(); }
        @Override public boolean isOverheated() { return heatStorage.isOverheated(); }
        @Override public long getHeatLossPerTick() { return heatStorage.getHeatLossPerTick(); }
        @Override public void setHeat(long heat) { heatStorage.setHeat(heat); }
        @Override public void setCapacity(long capacity) { heatStorage.setCapacity(capacity); }
    };

    /** Above what its pressure needs by more than the thermostat's margin. */
    private boolean hotEnough() { return systemHeat > targetTemperature() + THERMOSTAT; }

    // ==================== Capability ====================

    public IItemHandler getItemHandlerCapability(@Nullable Direction side) {
        return itemHandler;
    }

    @Override
    public IFluidHandler getFluidHandlerCapability(@Nullable Direction side) {
        return combinedFluidHandler;
    }

    @Override
    public IMioIcifCapabilities.IHeatStorage getHeatStorageCapability(@Nullable Direction side) {
        if (side == null) return heatStorage;
        Direction facing = getBlockState().getValue(BlockStateProperties.FACING);
        if (side == facing) return null;
        return thermostat;
    }

    // ==================== NBT ====================

    @Override
    protected void state(StateIO s) {
        super.state(s);
        s.tank("waterTank", waterTank);
        s.tank("steamTank", steamTank);
        s.items("items", itemHandler);
        calcification = s.io("calcification", calcification, StateIO.PLACE);   // 0.1.11.446: gone when the boiler is taken down, as in IC2
        isWorking = s.io("isWorking", isWorking, StateIO.READING);
        systemHeat = s.io("systemHeat", systemHeat);
        pressure = s.io("pressure", pressure);
        inputMB = s.io("inputMB", inputMB);
    }

    // ==================== MenuProvider ====================

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.mio_icif.steam_generator");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new SteamGeneratorMenu(containerId, playerInventory, this);
    }

    // ==================== Getters & Setters ====================

    public FluidTank getWaterTank() { return waterTank; }
    public FluidTank getSteamTank() { return steamTank; }
    /** 合并后的流体端口（水槽只进 / 蒸汽槽只出），供右击容器交互使用。 */
    public IFluidHandler getCombinedFluidHandler() { return combinedFluidHandler; }
    public ItemStackHandler getItemHandler() { return itemHandler; }
    public int getCalcification() { return calcification; }
    public int getOutputTypeOrdinal() { return outputFluid.ordinal(); }
    public int getMaxCalcification() { return MAX_CALCIFICATION; }
    public boolean isWorking() { return isWorking; }
    public int getPressure() { return pressure; }
    public int getInputMB() { return inputMB; }
    public int getOutputMB() { return outputMB; }

    // 上一 tick 输入输出速率（供 GUI 显示
public int getLastWaterInput() { return lastWaterInput; }
    public int getLastSteamOutput() { return lastSteamOutput; }
    public long getLastHeatInput() { return lastHeatInput; }

    /**
     * 系统热量温度（供 GUI 显示，IC2 风格，保
1 位小数）
     */
    public float getSystemHeat() { return Math.round(systemHeat * 10.0F) / 10.0F; }

    /** The local biome temperature is supplied automatically and need not travel with the block item. */
    public float getSystemHeatForPickup() {
        return level != null && systemHeat == biomeTemperature() ? INITIAL_TEMPERATURE : systemHeat;
    }

    /**
     * 液体条缩放（原版 IC2 风格
 */
    public int gaugeLiquidScaled(int i, int tank) {
        if (tank == 0) {
            if (waterTank.getFluidAmount() <= 0) return 0;
            return waterTank.getFluidAmount() * i / waterTank.getCapacity();
        }
        return 0;
    }

    /**
     * 处理 GUI 按钮事件（原
IC2 压力/流量调节
 */
    public void onButtonEvent(int eventId) {
        if (eventId >= 2000) setPressure(pressure + eventId - 2000);
        else if (eventId <= -2000) setPressure(pressure + eventId + 2000);
        else setInputMB(inputMB + eventId);
    }

    /** The pressure valve, 0 to {@link #MAX_PRESSURE} bar. */
    public void setPressure(int bar) {
        int next = Math.clamp(bar, 0, MAX_PRESSURE);
        if (next == pressure) return;
        pressure = next;
        setChanged();
    }

    /** The feed water, 0 to {@link #MAX_INPUT_MB} mB per tick. */
    public void setInputMB(int mb) {
        int next = Math.clamp(mb, 0, MAX_INPUT_MB);
        if (next == inputMB) return;
        inputMB = next;
        setChanged();
    }

    /**
     * 当前输出流体名称的翻译键（原
IC2 风格，根
outputtyp
 */
    public String getOutputFluidTranslationKey() {
        switch (outputFluid) {
            case WATER: return "gui.mio_icif.steam_generator.output.water";
            case DISTILLEDWATER: return "gui.mio_icif.steam_generator.output.destiwater";
            case STEAM: return "gui.mio_icif.steam_generator.output.steam";
            case SUPERHEATEDSTEAM: return "gui.mio_icif.steam_generator.output.hotsteam";
            default: return "";
        }
    }

    /**
     * 组合流体处理
 */

    /** The limits are those of the full heat. The upgrade slots are only there for old saves and take nothing. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.without("spec.mio_icif.heat_buffer", "spec.mio_icif.upgrades");
        out.main("spec.mio_icif.steam_out", Math.floor(MAX_HU_PER_TICK / huPerMb(0)) * STEAM_EXPANSION, SpecSheet.Unit.MILLIBUCKETS_PER_TICK, SpecSheet.Sense.UP_TO);
        out.detail("spec.mio_icif.steam_out_hot", Math.floor(MAX_HU_PER_TICK / huPerMb(SUPERHEATED_PRESSURE)) * STEAM_EXPANSION, SpecSheet.Unit.MILLIBUCKETS_PER_TICK, SpecSheet.Sense.UP_TO);
        out.detail("spec.mio_icif.superheat_pressure", SUPERHEATED_PRESSURE, SpecSheet.Unit.BAR, SpecSheet.Sense.FROM);
        out.detail("setting.mio_icif.pressure_valve", MAX_PRESSURE, SpecSheet.Unit.BAR, SpecSheet.Sense.UP_TO);
        out.detail("spec.mio_icif.water_tank", WATER_TANK_CAPACITY, SpecSheet.Unit.MILLIBUCKETS);
        out.detail("spec.mio_icif.scale_limit", MAX_CALCIFICATION, SpecSheet.Unit.MILLIBUCKETS);
    }

    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        // its own value as the first one: "back to the first settings" must not cut the water of a hot boiler, which would burst
        out.number("setting.mio_icif.feed_water", inputMB, inputMB, 0, MAX_INPUT_MB, v -> setInputMB((int) v), v -> Component.literal(Quantity.exact(v) + " mB/t"));
        out.number("setting.mio_icif.pressure_valve", pressure, 0, 0, MAX_PRESSURE, v -> setPressure((int) v), v -> Component.literal(v + " bar"));
    }

    /** 0.1.11.446: scale, heat, water and its flow; the boiler warms up first, and steam that nothing takes escapes. */
    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        if (isCalcified()) {
            out.add(MachineProblem.of(Cause.TRIPPED).about(Explain.about("scale")).amount(calcification / (double) MAX_CALCIFICATION, 1, Unit.PERCENT));
            return;
        }
        float target = targetTemperature();
        boolean fed = !waterTank.isEmpty() && inputMB > 0;
        if (lastHeatInput <= 0) out.add(mio_icif_stirling_generator.noHeat(this, side -> true));
        if (waterTank.isEmpty()) out.add(MachineProblem.of(Cause.NO_FLUID).about(Explain.name(Fluids.WATER)));
        if (inputMB <= 0) out.add(MachineProblem.of(Cause.SETTING).about(Explain.about("feed_water")));
        // the thermostat holds the heat; only a save from before 0.1.11.455 can still be this hot
        if (systemHeat > target + 20 && systemHeat > MAX_SYSTEM_HEAT * 0.8F)
            out.add(MachineProblem.of(Cause.OVERHEATED).amount(systemHeat, MAX_SYSTEM_HEAT, Unit.CELSIUS));
        if (outputFluid == OutputType.STEAM || outputFluid == OutputType.SUPERHEATEDSTEAM) {
            if (lastSteamOutput < outputMB) out.add(MachineProblem.of(Cause.NO_TAKER).about(Explain.about("steam_no_room"))
                .amount(lastSteamOutput, outputMB, Unit.MILLIBUCKETS_PER_TICK));
        } else if (lastHeatInput > 0 && fed && systemHeat < target - 1) {
            out.add(MachineProblem.of(Cause.WARMING).amount(systemHeat, target, Unit.CELSIUS));
        }
    }

    /** The temperature at which water boils at the set pressure. */
    private float targetTemperature() { return 100.0F + pressure / 220.0F * 100.0F * 2.74F; }

    /** 0.1.11.448: what the machine does now, for its sound. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        out.load((double) getLastHeatInput() / MAX_HU_PER_TICK).heat((getSystemHeat() - 20) / 480).flow((double) getLastHeatInput() / MAX_HU_PER_TICK);
    }
}
