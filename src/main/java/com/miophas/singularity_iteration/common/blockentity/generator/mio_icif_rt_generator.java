package com.miophas.singularity_iteration.common.blockentity.generator;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractGeneratorBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.energy.Recorder;
import com.miophas.singularity_iteration.common.energy.RtgPhysics;
import com.miophas.singularity_iteration.common.energy.TickPhase;
import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import com.miophas.singularity_iteration.core.runtime.TickMarks;
import com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import java.util.List;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Unit;

/**
 * 放射性同位素温差发电机(RTG) 方块实体
 *
 * 特点：
 * - 6个槽位用于放置RTG燃料靶丸
 * - 靶丸无限耐久，不需要更换
 * - 未接管的旧 SI 路径保留以下发电量：
 *   1个= 2 EU/t
 *   2个= 4 EU/t
 *   3个= 8 EU/t
 *   4个= 16 EU/t
 *   5个= 32 EU/t
 *   6个= 64 EU/t
 */
@SuppressWarnings("null")
public class mio_icif_rt_generator extends AbstractGeneratorBlockEntity {

    // 槽位数量：6个靶丸槽位
    public static final int SLOT_COUNT = 6;
    // 能量容量
    public static final long ENERGY_CAPACITY = 10000L;
    // 最大输出速率 (LV)
    /** 0.1.11.446: two packets a tick. Beside ice six pellets make 40 EU/t, and one packet of 32 EU left the rest in the machine. */
    private static final int PACKETS = 2;
    public static final long MAX_EXTRACT = PACKETS * CableTier.LV.getPowerRating();
    // 最大接收速率 (RTG不接收外部能量)
    public static final long MAX_RECEIVE = 0L;
    // 基础发电速率 (会在tick中根据靶丸数量动态调整)
    public static final long BASE_GENERATION_RATE = 0L;

 // 当前放入的靶丸数量（缓存，避免每tick重新计算）
    private int cachedPelletCount = -1;
    // 当前发电量
    private long currentGenerationRate = 0;

    /** The old grid's rates, 1.5 times the IC2 table (0.1.11.271: unused since the old grid went; kept for the test that compares them). */
    private static final long[] GENERATION_RATES = {0L, 2L, 3L, 6L, 12L, 24L, 48L};
    // 0..6 occupied fuel slots; 0.1.11.455: 1.5 times what they gave before.
    private static final long[] INDEPENDENT_GENERATION_RATES = {0L, 2L, 3L, 6L, 12L, 24L, 48L};
    private static final long INDEPENDENT_CAPACITY = 20000L;

    /**
     * 构造函数（用于 BlockEntityType.Builder）
     */
    public mio_icif_rt_generator(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.RT_GENERATOR_ENTITY_TYPE.get(),
              SlotLayout.builder().rtgPellet(6).build(), BASE_GENERATION_RATE,
              IndependentSiEnergy.controls(state) ? INDEPENDENT_CAPACITY : ENERGY_CAPACITY,
              MAX_RECEIVE, MAX_EXTRACT, CableTier.LV);
    }

    /**
     * 每tick更新逻辑
     */
    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_rt_generator blockEntity) {
        if (level.isClientSide()) {
            return;
        }

        if (blockEntity.energyStorage.scexExactAmount().compareTo(EnergyAmount.of(blockEntity.energyStorage.getCapacity())) > 0) {
            // R29 forward save-input observation: this generator normalizes an
            // oversized balance on its next natural tick, before generation.
            blockEntity.energyStorage.setEnergy(blockEntity.energyStorage.getCapacity());
        }

        // 计算当前放入的靶丸数量
        int pelletCount = blockEntity.countPellets();

        // 如果靶丸数量改变，更新发电量
        if (pelletCount != blockEntity.cachedPelletCount) {
            blockEntity.cachedPelletCount = pelletCount;
            blockEntity.currentGenerationRate = INDEPENDENT_GENERATION_RATES[pelletCount];
            // 更新电源输出功率
            blockEntity.setAsPowerSource(blockEntity.currentGenerationRate);
        }

        // 如果有靶丸且能量未满，生成能量
        blockEntity.lastEu = 0;
        blockEntity.coldSide();
        if (blockEntity.currentGenerationRate > 0 &&
            blockEntity.getEnergyStorage().getAmount() < blockEntity.getEnergyStorage().getCapacity()) {
            blockEntity.generateEnergyInternal();
        }

        blockEntity.chart.tick(level.getGameTime(), blockEntity.lastEu * 10);   // x10: tenths of an EU/t


        // 更新方块active状态（用于模型切换）
        boolean shouldBeActive = blockEntity.currentGenerationRate > 0;
        boolean currentActive = state.getValue(StandardMachineBlock.ACTIVE);
        if (currentActive != shouldBeActive) {
            level.setBlock(pos, state.setValue(StandardMachineBlock.ACTIVE, shouldBeActive), 3);
        }

        // 标记方块实体已更新
        // 0.1.10.10 (D1): save mark only (setChanged() every tick also updated the six neighbours)
        TickMarks.saved(blockEntity);
    }

    /**
     * 生成能量（内部方法）
     * <p>0.1.11.20: the pellet table times the cold side (RtgPhysics: water, ice, a hot biome, the Nether, lava).
     */
    private void generateEnergyInternal() {
        if (currentGenerationRate > 0) {
            double eu = currentGenerationRate * coldSide().factor() * outputScale();
            produce(eu);   // 0.1.8.4 multiplier; 0.1.11.13: the framework's sink
            lastEu = eu;
        }
    }

    /** 0.1.11.20: the cold side, looked at every 20 ticks; the EU of the last tick; the chart for the screen. */
    private RtgPhysics.ColdSide cold;
    private double lastEu;
    private long coldTick = Long.MIN_VALUE;
    private final Recorder chart = new Recorder();
    public RtgPhysics.ColdSide coldSide() {
        // 0.1.11.22: once per 20 ticks, spread by position (it was worked out 2 to 3 times on every 20th tick)
        long now = level == null ? 0 : level.getGameTime();
        if (cold == null || level != null && now != coldTick && TickPhase.every(level, worldPosition, 20)) {
            coldTick = now;
            cold = level == null ? new RtgPhysics.ColdSide(1, 18, 0, false)
                : RtgPhysics.coldSide(level, worldPosition);
        }
        return cold;
    }
    public double getLastEu() { return lastEu; }
    public int getBaseRate() { return (int) currentGenerationRate; }
    public Recorder getChart() { return chart; }

    /**
     * 统计放入的RTG靶丸数量
     */
    private int countPellets() {
        int count = 0;
        for (int i = 0; i < itemHandler.getSlots(); i++) {
            ItemStack stack = itemHandler.getStackInSlot(i);
            if (!stack.isEmpty() && stack.is(mio_icif_resources.RTG_PELLET.get())) {
                count++;
            }
        }
        return count;
    }

    /**
     * 获取当前放入的靶丸数量
     */
    public int getPelletCount() {
        return cachedPelletCount >= 0 ? cachedPelletCount : countPellets();
    }

    /**
     * RTG不使用燃烧机制，始终返回0
     */
    @Override
    public int getFuelBurnTime(ItemStack fuel) {
        // RTG不使用传统燃料燃烧机制，返回0
        return 0;
    }

    /**
     * 检查物品是否是RTG靶丸（用于漏斗交互等）
     */
    public boolean isPellet(ItemStack stack) {
        return stack.is(mio_icif_resources.RTG_PELLET.get());
    }

    // ==================== WorldlyContainer 重写 ====================

    @Override
    public int[] getSlotsForFace(Direction side) {
        // 所有面都可以访问所有槽位
        int[] slots = new int[SLOT_COUNT];
        for (int i = 0; i < SLOT_COUNT; i++) {
            slots[i] = i;
        }
        return slots;
    }

    @Override
    public boolean canPlaceItemThroughFace(int index, ItemStack stack, @Nullable Direction direction) {
        // 只允许放入RTG靶丸
        return isPellet(stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction direction) {
        // 允许取出
        return true;
    }

    @Override
    public int getMaxStackSize() {
        return 1; // 每个槽位只能放一个靶丸
    }

    // ==================== NBT 数据保存/读取 ====================

    @Override
    protected void state(StateIO s) {
        super.state(s);
        cachedPelletCount = s.io("CachedPelletCount", cachedPelletCount, StateIO.READING);
        currentGenerationRate = s.io("CurrentGenerationRate", currentGenerationRate, StateIO.READING);
        if (s.loading()) {
            // Inventory is authoritative after loading, including older SI caches: recompute on the next server tick without
            // consuming or replacing fuel. 0.1.11.11: in both energy modes (a save from the other mode kept its rate table).
            this.cachedPelletCount = -1;
            this.currentGenerationRate = 0;
        }
    }

    /** 0.1.11.13: rated output = the rate of the pellets in it (the nameplate rate is 0). */
    @Override
    public long ratedOutput() {
        return Math.round(Math.max(0, currentGenerationRate) * outputScale());
    }

    @Override
    public int getPacketCount() { return PACKETS; }

    /** The output with all pellet slots full, and ice beside it. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.output", Math.min(MAX_EXTRACT, INDEPENDENT_GENERATION_RATES[SLOT_COUNT] * RtgPhysics.ICE * outputScale()), SpecSheet.Unit.EU_PER_TICK, SpecSheet.Sense.UP_TO);
        out.detail("spec.mio_icif.fuel_slots", SLOT_COUNT, SpecSheet.Unit.COUNT);
    }

    /** 0.1.11.446: no pellets, or a warm cold side (the last reading: {@link #coldSide()} may read the world again). */
    @Override
    protected void explainSource(List<MachineProblem> out) {
        if (countPellets() == 0) {
            out.add(MachineProblem.of(Cause.NO_FUEL).about(Explain.name(mio_icif_resources.RTG_PELLET.get())).at(0));
            return;
        }
        RtgPhysics.ColdSide side = cold;
        if (side != null && side.factor() < 1 && lastEu > 0)
            out.add(MachineProblem.of(Cause.DERATED).about(Explain.about(side.lava() ? "lava_beside" : "hot_surroundings"))
                .amount(currentGenerationRate * side.factor(), currentGenerationRate, Unit.EU_PER_TICK));
    }

    /** 0.1.11.448: what the machine does now, for its sound. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        if (ratedOutput() > 0) out.load(getLastEu() / ratedOutput());
    }
}
