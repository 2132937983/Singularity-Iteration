package com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractHeatGeneratorBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.inventory.MachineItemHandler;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import com.miophas.singularity_iteration.core.api.capability.IMioIcifCapabilities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.energy.Recorder;
import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import com.miophas.singularity_iteration.common.registry.BlockEntityCapabilities;
import com.miophas.singularity_iteration.core.runtime.energy.ThermalOutput;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import java.util.List;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;

/**
 * Block entity for the radioisotope thermoelectric heat generator (RTG Heat Generator).
 *
 * Features:
 * - 6 slots hold RTG fuel pellets.
 * - The pellets have infinite durability. You do not need to replace them.
 * - The generator outputs heat only from the front face.
 * - The generator outputs heat only when a machine that accepts heat is at the front face.
 * - The heat output depends on the number of pellets:
 *   1 pellet = 3 HU/t (0.1.11.455: 2, 4, 8, 16, 32, 64 before)
 *   2 pellets = 6 HU/t
 *   3 pellets = 12 HU/t
 *   4 pellets = 24 HU/t
 *   5 pellets = 48 HU/t
 *   6 pellets = 96 HU/t
 */
@SuppressWarnings("null")
public class mio_icif_rt_heat_generator extends AbstractHeatGeneratorBlockEntity implements BlockEntityCapabilities.ItemOwner, BlockEntityCapabilities.HeatOwner {

    // Number of slots: 6 pellet slots.
public static final int SLOT_COUNT = 6;
    // Heat capacity matches the original IC2. The heat buffer limit is the maximum heat output in one tick (6 pellets = 96 HU).
    public static final int HEAT_CAPACITY = 96;
    // 最大输出速率
    public static final int MAX_EXTRACT = 96;
    // 最高温
public static final int MAX_TEMP = 200;

 // 当前放入的靶丸数量（存，避免每tick重新计算
private int cachedPelletCount = -1;
    // 当前产热
private int currentHeatRate = 0;

    // 产热量表 - 根据靶丸数量对应的产热量 (HU/t)
    private static final int[] HEAT_RATES = {0, 3, 6, 12, 24, 48, 96};

    private static final SlotLayout RTG_LAYOUT = SlotLayout.builder()
        .rtgPellet(SLOT_COUNT)
        .build();

    /**
     * 构造函数
 */
    public mio_icif_rt_heat_generator(BlockPos pos, BlockState state) {
        super(mio_icif_block_entities.RT_HEAT_GENERATOR.get(), pos, state,
              RTG_LAYOUT, 0, HEAT_CAPACITY, MAX_EXTRACT, MAX_TEMP);

        this.itemHandler.setValidator((slot, stack, slotType) -> stack.is(mio_icif_resources.RTG_PELLET.get()));
    }

    /**
     * 每tick更新逻辑
     */
    /** 0.1.10.42: the heat is offered on the front face only (where the machine it heats sits). */
    @Nullable
    @Override
    public IMioIcifCapabilities.IHeatStorage getHeatStorageCapability(@Nullable Direction side) {
        return side == null || side == getBlockState().getValue(BlockStateProperties.FACING) ? this : null;
    }

    /** 0.1.11.20: the chart of the heat offered (HU/t) for the screen. */
    private final Recorder chart = new Recorder();
    public Recorder getChart() { return chart; }
    public int getPellets() { return Math.max(0, cachedPelletCount); }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_rt_heat_generator blockEntity) {
        if (level.isClientSide()) {
            return;
        }
        blockEntity.chart.tick(level.getGameTime(), blockEntity.currentHeatRate);

        int count = blockEntity.countPellets();
        boolean changed = count != blockEntity.cachedPelletCount;
        blockEntity.cachedPelletCount = count;
        blockEntity.currentHeatRate = HEAT_RATES[count];
        long taken = ThermalOutput.offer(ThermalOutput.front(blockEntity), blockEntity.currentHeatRate);
        blockEntity.untaken = taken > 0 ? 0 : blockEntity.untaken + 1;
        // 对齐原版 IC2：激活状态只看“是否有靶丸在产热”，不看本 tick 是否真的输出出去了
        boolean active = blockEntity.currentHeatRate > 0;
        var property = StandardMachineBlock.ACTIVE;
        if (state.getValue(property) != active) { level.setBlock(pos, state.setValue(property, active), 3); changed = true; }
        if (changed) blockEntity.setChanged();
    }

    /**
     * 统计放入的RTG靶丸数量
     */
    private int countPellets() {
        int count = 0;
        for (int i = 0; i < SLOT_COUNT; i++) {
            ItemStack stack = itemHandler.getStackInSlot(i);
            if (!stack.isEmpty() && stack.is(mio_icif_resources.RTG_PELLET.get())) {
                count++;
            }
        }
        return count;
    }

    /**
     * 获取当前产热
 */
    public int getCurrentHeatRate() {
        return currentHeatRate;
    }

    /**
     * 获取燃料燃烧时间 - RTG不使用传统燃料燃烧机
 */
    @Override
    public int getFuelBurnTime(ItemStack fuel) {
        // RTG不使用传统燃料燃烧机制，返回0
        return 0;
    }

    /**
     * 获取当前放入的靶丸数
 */
    public int getPelletCount() {
        return cachedPelletCount >= 0 ? cachedPelletCount : countPellets();
    }

    /**
     * 获取物品处理器
 */
    public MachineItemHandler getItemHandler() {
        return itemHandler;
    }

    /**
     * 获取物品处理器（用于Capability
 */
    public IItemHandler getItemHandlerCapability(@Nullable Direction direction) {
        return itemHandler;
    }

    // ==================== WorldlyContainer 实现 ====================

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
        return stack.is(mio_icif_resources.RTG_PELLET.get());
    }

    @Override
    public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction direction) {
        // 允许取出
        return true;
    }

    // ==================== NBT 数据保存/读取 ====================

    @Override
    protected void state(StateIO s) {
        super.state(s);
        s.off(StateIO.READING, "CachedPelletCount", "CurrentHeatRate");
        if (s.loading()) {
            cachedPelletCount = -1;
            currentHeatRate = 0;
        }
        if (s.has("RTGItems") && !s.has("Items")) itemHandler.deserializeNBT(s.registries(), s.tag().getCompound("RTGItems"));
    }

    // ==================== IHeatGeneratorBlock 接口实现 ====================

    @Override
    public int getHeatOutput() {
        return currentHeatRate;
    }

    @Override
    public boolean isGenerating() {
        return currentHeatRate > 0;
    }

    @Override
    public int getBurnTime() {
        return 0;
    }

    @Override
    public int getBurnDuration() {
        return 0;
    }

    @Override
    public int getHeatGenerationRate() {
        return currentHeatRate;
    }

    /** 0.1.11.446: ticks in a row in which nothing took the heat (not saved). */
    private int untaken;

    /** The heat of each tick goes out or is lost. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.without("spec.mio_icif.heat_buffer");
        out.detail("spec.mio_icif.fuel_slots", SLOT_COUNT, SpecSheet.Unit.COUNT);
    }

    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        if (countPellets() == 0) out.add(MachineProblem.of(Cause.NO_FUEL).about(Explain.name(mio_icif_resources.RTG_PELLET.get())).at(0));
        else mio_icif_fluid_heat_generator.explainFront(out, this, untaken);
    }

    /** 0.1.11.448: what the machine does now, for its sound. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        out.load((double) getHeatOutput() / HEAT_CAPACITY);
    }
}
