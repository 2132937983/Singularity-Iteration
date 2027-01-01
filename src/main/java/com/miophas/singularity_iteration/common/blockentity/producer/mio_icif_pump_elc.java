// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.common.machine.processing.SavedWork;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.runtime.NeighbourCaps;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.machine.mining.MinerBlockEntity;

import com.mojang.authlib.GameProfile;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_cells;
import com.miophas.singularity_iteration.common.menu.producer.PumpElcMenu;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.runtime.energy.ContainerToTank;
import com.miophas.singularity_iteration.core.runtime.processing.MachineActionOwner;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.area.WorkArea;
import com.miophas.singularity_iteration.common.area.WorkAreaProvider;
import com.miophas.singularity_iteration.common.registry.BlockEntityCapabilities;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.BlockSnapshot;

/**
 * Independent pump. R49 establishes the unupgraded adjacent-water 20 paid steps / next-step output.
 * Bounded connected search, lava, automation and miner requests are SI candidate behavior.
 * The excluded predecessor was archived without inspecting its implementation.
 */
public class mio_icif_pump_elc extends AbstractProcessingMachineBlockEntity implements WorkAreaProvider, BlockEntityCapabilities.FluidOwner {
    public static final int SLOT_BATTERY = 0, SLOT_UPGRADE_START = 1, SLOT_UPGRADE_COUNT = 4,
        SLOT_UPGRADE_END = 5, SLOT_EMPTY_CONTAINER = 5, SLOT_OUTPUT = 6, TOTAL_SLOTS = 7;
    public static final long DEFAULT_CAPACITY = 20, DEFAULT_MAX_RECEIVE = 32, DEFAULT_MAX_EXTRACT = 0,
        DEFAULT_ENERGY_PER_TICK = 1, ENERGY_PER_1000MB = 12;
    // 对齐原版 IC2 TileEntityPump：addTankExtract("fluid", 8000) → 8000 mB（8 桶）
    public static final int DEFAULT_WORK_TIME = 12, FLUID_CAPACITY = 8000, FLUID_PER_OPERATION = 1000;
    /** Ticks of a bucket before 0.1.11.455, for the work in older saves. */
    private static final int OLD_WORK_TIME = 20;
    public static final int IDLE_RETRY_TICKS = 20;
    /**
     * 抽取范围的长宽半宽：水平朝向时是垂直于朝向的横向 ±R，垂直朝向时是水平面的长宽 ±R。
     * 高度（Y）在两种情况下都恒为 1 格。
     */
    public static final int PUMP_RANGE_RADIUS = 8;
    /**
     * 抽取范围沿泵朝向延伸的长度：自正面方格起共 L 格（对齐 IC2 只在正面一侧工作）。
     */
    public static final int PUMP_RANGE_LENGTH = 8;
    /**
     * 流动液溯源的步数上限（IC2 {@code PumpUtil.searchFluidSource} 为 64，这里放宽以跟随更长的水流）。
     */
    public static final int TRACE_MAX_STEPS = 128;
    private static final String SAVE_KEY = "scex_pump_v1";
    private static final SlotLayout LAYOUT = SlotLayout.builder().battery().upgrade(4).input(1).output(1).build();
    private static final GameProfile LEGACY_ACTOR = new GameProfile(
        UUID.nameUUIDFromBytes("mio_icif:automated_pump".getBytes(StandardCharsets.UTF_8)), "[SI Pump]");
    private final FluidTank tank = new FluidTank(FLUID_CAPACITY) {
        @Override protected void onContentsChanged() { ContainerToTank.markUnsaved(mio_icif_pump_elc.this); }
    };
    private final IFluidHandler fluidPort;
    // 复刻 IC2 PumpUtil.searchFluidSource：一次搜源完成后缓存水源位置与流体类型。
    private BlockPos cachedSource;
    private Fluid cachedFluid = Fluids.EMPTY;
    private long retryAt, lastCompletion = Long.MIN_VALUE;
    private int paidWork;
    private boolean changing;
    private CompoundTag unmappedLegacy, uncertainRemoval;
    private MachineActionOwner actionOwner = MachineActionOwner.legacy(LEGACY_ACTOR);

    // ---- 0.1.11.7: survey, discharge, keep level, waterlogged switch, comparator
    public static final int MODE_PUMP = 0, MODE_DISCHARGE = 1;
    public static final int TARGET_MIN = -24, TARGET_MAX = 8;
    public static final int FLAG_INFINITE = 1, FLAG_CAPPED = 2, FLAG_SCANNING = 4, FLAG_HOLD = 8, FLAG_NO_BUCKET = 16,
        FLAG_NO_PLACE = 32, FLAG_BASIN_FULL = 64, FLAG_TANK_FULL = 128, FLAG_NO_BODY = 256, FLAG_RUNNING = 512;
    /** Ticks between two surveys of the same body. */
    public static final int SURVEY_PERIOD = 100;
    private int mode = MODE_PUMP, keepBuckets, targetOffset;
    private boolean includeWaterlogged = true;
    private final PumpSurvey survey = new PumpSurvey();
    private long surveyRetryAt;
    private int peak, lastSignal = -1, statusFlags;
    @Nullable private BlockPos activeCell;

    public mio_icif_pump_elc(BlockPos pos, BlockState state) {
        this(pos, state, mio_icif_block_entities.PUMP_ELC_ENTITY_TYPE.get());
    }
    public mio_icif_pump_elc(BlockPos pos, BlockState state, BlockEntityType<?> type) {
        super(pos, state, type, DEFAULT_CAPACITY, DEFAULT_MAX_RECEIVE, DEFAULT_MAX_EXTRACT,
            DEFAULT_WORK_TIME, LAYOUT, DEFAULT_ENERGY_PER_TICK, CableTier.LV);
        fluidPort = new IFluidHandler() {
            private void check(int index) { if (index != 0) throw new IndexOutOfBoundsException(index); }
            @Override public int getTanks() { return 1; }
            @Override public FluidStack getFluidInTank(int index) { check(index); return tank.getFluid().copy(); }
            @Override public int getTankCapacity(int index) { check(index); return FLUID_CAPACITY; }
            @Override public boolean isFluidValid(int index, FluidStack fluid) { check(index); return discharging(); }
            // 0.1.11.7: when discharging, pipes fill the tank and nothing drains it
            @Override public int fill(FluidStack fluid, FluidAction action) {
                if (!discharging() || !mayTransfer() || fluid.isEmpty()) return 0;
                int accepted = tank.fill(fluid, action);
                if (accepted > 0 && action.execute()) ContainerToTank.markUnsaved(mio_icif_pump_elc.this);
                return accepted;
            }
            @Override public FluidStack drain(FluidStack fluid, FluidAction action) {
                return mayTransfer() && !discharging() ? tank.drain(fluid, action) : FluidStack.EMPTY;
            }
            @Override public FluidStack drain(int amount, FluidAction action) {
                return mayTransfer() && !discharging() ? tank.drain(amount, action) : FluidStack.EMPTY;
            }
        };
    }
    protected boolean operational() {
        return level instanceof ServerLevel server && server.getServer().isSameThread() && !isRemoved()
            && available(server, worldPosition) && server.getBlockEntity(worldPosition) == this;
    }
    private static boolean available(ServerLevel server, BlockPos pos) {
        return !server.isOutsideBuildHeight(pos) && server.getWorldBorder().isWithinBounds(pos)
            && server.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null;
    }
    private boolean mayTransfer() { return actionOwner.canAct() && !changing && !hasHeldState() && operational(); }
    public boolean hasUnmappedLegacy() { return unmappedLegacy != null; }
    public boolean hasUncertainRemoval() { return uncertainRemoval != null; }
    private boolean hasHeldState() { return hasUnmappedLegacy() || hasUncertainRemoval(); }
    protected long currentTick() { return level == null ? 0 : level.getGameTime(); }
    protected Direction getFacing() {
        var property = BlockStateProperties.FACING;
        if (getBlockState().hasProperty(property)) return getBlockState().getValue(property);
        var horizontal = BlockStateProperties.HORIZONTAL_FACING;
        return getBlockState().hasProperty(horizontal) ? getBlockState().getValue(horizontal) : Direction.DOWN;
    }
    protected BlockState sourceState(BlockPos pos) {
        return level instanceof ServerLevel server && available(server, pos) ? server.getBlockState(pos) : Blocks.AIR.defaultBlockState();
    }
    /**
     * 可被桶/单元吸取的流体方块所对应的流体类型（源与流动都算，用于搜索与归类）。
     * 对齐原版 IC2：既覆盖原版水/岩浆，也覆盖任意实现了 {@link BucketPickup} 的流体方块
     * （对应 IC2 的 {@code IFluidBlock} 泛化抽取）。
     * <p>注意：这里只做“类型”判定，<b>是否水源</b>由调用方用 {@code getFluidState().isSource()} 单独判断，
     * 否则流动水会被误判为不可通行，搜索将无法沿水流爬向水源。
     */
    private Fluid sourceFluid(BlockState state) {
        if (!(state.getBlock() instanceof BucketPickup) || !fluidBlockAllowed(state)) return Fluids.EMPTY;
        var fluidState = state.getFluidState();
        if (fluidState.isEmpty()) return Fluids.EMPTY;
        return fluidState.getType();
    }
    /** 0.1.11.7: waterlogged blocks (stairs, slabs, ...) count only while the switch allows them. */
    private boolean fluidBlockAllowed(BlockState state) {
        return includeWaterlogged || state.getBlock() instanceof LiquidBlock
            || !state.hasProperty(BlockStateProperties.WATERLOGGED);
    }
    /**
     * 复刻 IC2 {@code PumpUtil.getFlowDecay}：水源/可抽取流体方块 = 0，流动液按液位换算为 1..7，
     * 非流体方块 = -1。
     */
    private int flowDecay(BlockState state, BlockPos pos) {
        if (!(state.getBlock() instanceof BucketPickup) || !fluidBlockAllowed(state)) return -1;
        var fluidState = state.getFluidState();
        if (fluidState.isEmpty()) return -1;
        if (fluidState.isSource()) return 0;
        return Math.max(1, 8 - fluidState.getAmount());
    }
    private int flowDecay(BlockPos pos) {
        return flowDecay(sourceState(pos), pos);
    }
    /**
     * 复刻 IC2 {@code PumpUtil.moveUp}：探测正上方十字（中心 + 四邻）的流体，返回其 decay；
     * 全部不可通行时把 pos 还原并返回 -1。
     */
    private int moveUp(BlockPos.MutableBlockPos pos) {
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        int newDecay = flowDecay(pos.set(x, y + 1, z));
        if (newDecay >= 0) return newDecay;
        newDecay = flowDecay(pos.set(x + 1, y + 1, z));
        if (newDecay >= 0) return newDecay;
        newDecay = flowDecay(pos.set(x - 1, y + 1, z));
        if (newDecay >= 0) return newDecay;
        newDecay = flowDecay(pos.set(x, y + 1, z + 1));
        if (newDecay >= 0) return newDecay;
        newDecay = flowDecay(pos.set(x, y + 1, z - 1));
        if (newDecay >= 0) return newDecay;
        pos.set(x, y, z);
        return -1;
    }
    /**
     * 复刻 IC2 {@code PumpUtil.moveSideways}：同层探测 decay 更低的相邻流体；全部失败时还原并返回 -1。
     */
    private int moveSideways(BlockPos.MutableBlockPos pos, int decay) {
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        int newDecay = flowDecay(pos.set(x - 1, y, z));
        if (newDecay >= 0 && newDecay < decay) return newDecay;
        newDecay = flowDecay(pos.set(x, y, z + 1));
        if (newDecay >= 0 && newDecay < decay) return newDecay;
        newDecay = flowDecay(pos.set(x, y, z - 1));
        if (newDecay >= 0 && newDecay < decay) return newDecay;
        newDecay = flowDecay(pos.set(x + 1, y, z));
        if (newDecay >= 0 && newDecay < decay) return newDecay;
        pos.set(x, y, z);
        return -1;
    }
    /**
     * 流动液溯源（IC2 语义）：从流动液起点出发，每步优先向上十字、其次在同层走向 decay 更小的邻格，
     * 命中 {@code decay == 0} 的源即返回。超过 {@link #TRACE_MAX_STEPS} 步或断流则放弃。
     * 只接受与储罐兼容的流体；纯只读。
     */
    @Nullable
    private BlockPos traceToSource(BlockPos start, Fluid held) {
        BlockPos.MutableBlockPos pos = start.mutable();
        int decay = flowDecay(pos);
        if (decay < 0) return null;
        if (decay == 0) return pos.immutable();
        for (int step = 0; step < TRACE_MAX_STEPS; step++) {
            int next = moveUp(pos);
            if (next < 0) next = moveSideways(pos, decay);
            if (next < 0) return null;
            decay = next;
            if (decay == 0) {
                Fluid fluid = sourceFluid(sourceState(pos));
                if (fluid == Fluids.EMPTY || (held != Fluids.EMPTY && fluid != held)) return null;
                return pos.immutable();
            }
        }
        return null;
    }
    /**
     * 抽取范围的轴对齐包围盒。共同点是<b>高度（Y）恒为 1 格</b>：不会吸到与泵不同层、且不连通的流体。
     * <ul>
     *   <li>水平朝向（东南西北）：正面方格所在层，沿朝向延伸 {@link #PUMP_RANGE_LENGTH} 格、横向
     *       ±{@link #PUMP_RANGE_RADIUS} 格（即与泵同层的一块薄板）；</li>
     *   <li>垂直朝向（上/下）：正面方格所在层，长宽各 ±{@link #PUMP_RANGE_RADIUS} 格
     *       （即泵正上方/正下方的一个平面）。</li>
     * </ul>
     * 落在范围之外、但与范围内流体连通的源仍会被取到：{@link #traceToSource} 会顺着流动液溯源命中
     * （例如泵朝上时，正上方的整片岩浆一边被抽走、一边流入这一层，于是被逐个溯源抽干）。
     */
    private AABB forwardRangeBox() {
        Direction facing = getFacing();
        BlockPos front = worldPosition.relative(facing);
        int r = PUMP_RANGE_RADIUS;
        int span = PUMP_RANGE_LENGTH - 1;
        int x1 = front.getX(), x2 = front.getX() + facing.getStepX() * span;
        int y1 = front.getY(), y2 = front.getY() + facing.getStepY() * span;
        int z1 = front.getZ(), z2 = front.getZ() + facing.getStepZ() * span;
        if (facing.getStepX() != 0) {
            // 东西朝向：同层沿 Z 展开 ±R，高度保持 1 格
            z1 -= r; z2 += r;
        } else if (facing.getStepZ() != 0) {
            // 南北朝向：同层沿 X 展开 ±R，高度保持 1 格
            x1 -= r; x2 += r;
        } else {
            // 垂直朝向：高度压成 1 格（Y 不延伸），长宽各展开 ±R
            y2 = y1;
            x1 -= r; x2 += r; z1 -= r; z2 += r;
        }
        return new AABB(
            Math.min(x1, x2), Math.min(y1, y2), Math.min(z1, z2),
            Math.max(x1, x2) + 1, Math.max(y1, y2) + 1, Math.max(z1, z2) + 1);
    }
    private void forgetSearch(boolean idle) {
        cachedSource = null; cachedFluid = Fluids.EMPTY;
        retryAt = idle ? currentTick() + IDLE_RETRY_TICKS + Math.floorMod(worldPosition.asLong(), 5) : 0;
    }
    /**
     * 在"正面前方空间"内寻源，必要时沿流动液溯源（IC2 语义）：
     * <ol>
     *   <li>范围（{@link #forwardRangeBox()}）内最近的<b>源</b>方块优先，保证范围内的源会被逐个抽干；</li>
     *   <li>范围内没有源时，取范围内最近的<b>流动液</b>，用 {@link #traceToSource} 沿水流溯源到真正的源头
     *       （源头可能位于范围之外的上游，与 IC2 行为一致）；</li>
     *   <li>储罐为空时接受任意流体；罐内已有流体时只接受同种流体，避免反复盯上装不下的源。</li>
     * </ol>
     * 纯只读扫描，不修改世界。
     */
    @Nullable
    private BlockPos findSourceInRange() {
        if (!(level instanceof ServerLevel server)) return null;
        Fluid held = tank.isEmpty() ? Fluids.EMPTY : tank.getFluid().getFluid();
        AABB box = forwardRangeBox();
        BlockPos min = BlockPos.containing(box.minX, box.minY, box.minZ);
        BlockPos max = BlockPos.containing(box.maxX - 1.0E-4, box.maxY - 1.0E-4, box.maxZ - 1.0E-4);
        BlockPos bestSource = null;
        double bestSourceDistance = Double.MAX_VALUE;
        BlockPos bestFlow = null;
        double bestFlowDistance = Double.MAX_VALUE;
        for (BlockPos candidate : BlockPos.betweenClosed(min, max)) {
            if (!available(server, candidate)) continue;
            BlockState state = server.getBlockState(candidate);
            int decay = flowDecay(state, candidate);
            if (decay < 0) continue;
            Fluid fluid = sourceFluid(state);
            if (fluid == Fluids.EMPTY) continue;
            if (held != Fluids.EMPTY && fluid != held) continue;
            double distance = worldPosition.distSqr(candidate);
            if (decay == 0) {
                if (distance < bestSourceDistance) {
                    bestSourceDistance = distance;
                    bestSource = candidate.immutable();
                }
            } else if (distance < bestFlowDistance) {
                bestFlowDistance = distance;
                bestFlow = candidate.immutable();
            }
        }
        if (bestSource != null) return bestSource;
        if (bestFlow != null) return traceToSource(bestFlow, held);
        return null;
    }

    private boolean findSource() {
        if (cachedSource != null) {
            BlockState state = sourceState(cachedSource);
            Fluid fluid = sourceFluid(state);
            boolean stillUsable = fluid != Fluids.EMPTY && state.getFluidState().isSource()
                && (tank.isEmpty() || tank.getFluid().getFluid() == fluid);
            if (stillUsable) {
                cachedFluid = fluid;
                return true;
            }
            // 当前源已被抽干/移除，或罐内流体已换成别的种类：立即解除节流并在范围内重新就近寻源。
            forgetSearch(false);
        }
        if (currentTick() < retryAt) return false;
        BlockPos found = findSourceInRange();
        if (found == null) { forgetSearch(true); return false; }
        cachedSource = found;
        cachedFluid = sourceFluid(sourceState(found));
        return true;
    }
    private boolean room(Fluid fluid, int amount) {
        return fluid != Fluids.EMPTY && amount > 0 && amount <= FLUID_CAPACITY
            && tank.fill(new FluidStack(fluid, amount), IFluidHandler.FluidAction.SIMULATE) == amount;
    }
    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_pump_elc pump) {
        // 0.1.11.3: a removal left open by an exception (or saved in the middle of one) is closed without a credit
        // instead of holding the pump for good, across reloads and when wrenched
        if (pump.uncertainRemoval != null && !pump.changing) { pump.uncertainRemoval = null; ContainerToTank.markUnsaved(pump); }
        if (!pump.operational() || pump.hasHeldState() || !pump.actionOwner.canAct()) return;
        AbstractProcessingMachineBlockEntity.tick(level, pos, state, pump);
        pump.syncLit();   // 0.1.11.361: off 20 ticks after the work, as the other machines
        pump.surveyTick();
        if (level.getGameTime() % 10 == 0) {
            int signal = pump.comparatorSignal();
            if (signal != pump.lastSignal) { pump.lastSignal = signal; level.updateNeighbourForOutputSignal(pos, state.getBlock()); }
        }
    }
    @Override protected void tickProduction() {
        stopWork();
        if (discharging()) { dischargeTick(); return; }
        statusFlags &= ~(FLAG_HOLD | FLAG_TANK_FULL);
        if (tank.getFluidAmount() > FLUID_CAPACITY - FLUID_PER_OPERATION) statusFlags |= FLAG_TANK_FULL;
        if (!mayTransfer() || lastCompletion == currentTick()
                || tank.getFluidAmount() > FLUID_CAPACITY - FLUID_PER_OPERATION) return;
        long cost = getEffectiveEnergyPerTick();
        if (paidWork < DEFAULT_WORK_TIME && (cost <= 0 || energyStorage.consumeEnergyInternal(cost, true) != cost)) return;
        // 对齐原版 IC2：优先从正面相邻的流体容器抽取，其次才退回液源搜索。
        boolean handlerSource = frontHandlerDrainable();
        if (!handlerSource) {
            if (!findSource()) return;
            if (!room(cachedFluid, FLUID_PER_OPERATION)) { forgetSearch(true); return; }
            // 0.1.11.7: keep a set number of buckets in a pool that does not refill itself
            if (keepBuckets > 0 && survey.hasResult() && survey.resultKind() == PumpSurvey.Kind.POOL && !survey.infinite()
                    && !survey.capped() && survey.count() <= keepBuckets) { statusFlags |= FLAG_HOLD; return; }
        }
        if (paidWork >= DEFAULT_WORK_TIME) {
            BlockPos taken = cachedSource;
            boolean done = handlerSource ? collectFromFrontHandler() : collect(cachedSource, cachedFluid);
            if (done && !handlerSource) { survey.tookOne(); activeCell = taken; }
            forgetSearch(!done); return;
        }
        changing = true;
        try {
            if (energyStorage.consumeEnergyInternal(cost, false) != cost) return;
            noteWork(1);
            paidWork += Math.min(DEFAULT_WORK_TIME - paidWork, takeProgressStep());   // 0.1.11.455: the exact step, 12 ticks (20 before)
            progress = paidWork; isWorking = true; ContainerToTank.markUnsaved(this);
        } finally { changing = false; }
    }
    /** The conditions of {@link #tick}, {@link #tickProduction} and {@link #dischargeTick}, in their order. */
    @Override protected void explain(List<MachineProblem> out) {
        super.explain(out);
        if (hasUnmappedLegacy()) { out.add(MachineProblem.of(Cause.TRIPPED).about(Explain.about("saved_state"))); return; }
        if (!actionOwner.canAct()) { out.add(MachineProblem.of(Cause.PERMISSION).about(Explain.about("unknown_placer"))); return; }
        if (isWorking) return;
        boolean paid = paidWork >= DEFAULT_WORK_TIME;
        if (paid) out.removeIf(p -> p.cause() == Cause.NO_POWER);   // this bucket is paid already
        Component held = tank.isEmpty() ? null : tank.getFluid().getHoverName();
        if (discharging()) {
            if (tank.getFluidAmount() < FLUID_PER_OPERATION) out.add(Explain.noFluid(held, tank.getFluidAmount(), FLUID_PER_OPERATION));
            else if ((statusFlags & FLAG_NO_BUCKET) != 0) out.add(MachineProblem.of(Cause.WRONG_FLUID).about(held));
            else if ((statusFlags & FLAG_NO_PLACE) != 0) out.add(MachineProblem.of(Cause.PERMISSION));
            else if ((statusFlags & FLAG_BASIN_FULL) != 0) out.add(MachineProblem.of(Cause.DONE).about(Explain.about("pump_basin")));
            return;
        }
        if (tank.getFluidAmount() > FLUID_CAPACITY - FLUID_PER_OPERATION) out.add(Explain.tankFull(tank));
        else if ((statusFlags & FLAG_HOLD) != 0) out.add(MachineProblem.of(Cause.DONE).about(Explain.about("pump_keep", keepBuckets)));
        else if (cachedSource == null && currentTick() < retryAt && !frontHandlerDrainable()) {   // the last search or removal failed
            // a paid bucket and a pool that still has some: a claim refused the removal
            boolean refused = paid && survey.hasResult() && survey.resultKind() == PumpSurvey.Kind.POOL && survey.count() > 0;
            out.add(refused ? MachineProblem.of(Cause.PERMISSION)
                : MachineProblem.of(Cause.NO_TARGET).about(held == null ? Explain.about("pump_source") : held));
        }
    }
    @Override protected boolean canWork() {
        return mayTransfer() && (room(cachedFluid, FLUID_PER_OPERATION) || frontHandlerDrainable());
    }
    /** 正面相邻方块的流体处理器（对齐 IC2 抽取正面流体容器）。 */
    @Nullable
    private IFluidHandler frontFluidHandler() {
        if (!(level instanceof ServerLevel server) || !mayTransfer()) return null;
        Direction facing = getFacing();
        BlockPos pos = worldPosition.relative(facing);
        if (!available(server, pos)) return null;
        return NeighbourCaps.at(this, Capabilities.FluidHandler.BLOCK, pos, facing.getOpposite());
    }
    /** 正面容器是否有可被完整承认（≤1000 mB）的流体。 */
    private boolean frontHandlerDrainable() {
        IFluidHandler front = frontFluidHandler();
        if (front == null) return false;
        FluidStack offered = front.drain(FLUID_PER_OPERATION, IFluidHandler.FluidAction.SIMULATE);
        return !offered.isEmpty() && room(offered.getFluid(), offered.getAmount());
    }
    /** 抽取正面流体容器：按原版语义最多取 1000 mB，实际取到量写入自有储罐。 */
    private boolean collectFromFrontHandler() {
        if (!mayTransfer() || paidWork < DEFAULT_WORK_TIME) return false;
        IFluidHandler front = frontFluidHandler();
        if (front == null) return false;
        FluidStack offered = front.drain(FLUID_PER_OPERATION, IFluidHandler.FluidAction.SIMULATE);
        if (offered.isEmpty() || !room(offered.getFluid(), offered.getAmount())) return false;
        changing = true;
        try {
            FluidStack drained = front.drain(offered, IFluidHandler.FluidAction.EXECUTE);
            if (drained.isEmpty()) return false;
            if (tank.fill(drained, IFluidHandler.FluidAction.EXECUTE) != drained.getAmount())
                throw new IllegalStateException("Owned pump output admission changed during tank drain");
            paidWork -= DEFAULT_WORK_TIME; progress = paidWork; uncertainRemoval = null;
            lastCompletion = currentTick(); ContainerToTank.markUnsaved(this); return true;
        } finally { changing = false; }
    }
    @Override protected void doWork() { tickProduction(); }
    @Override protected void updateProgress() { progress = paidWork; }
    @Override protected boolean shouldResetProgress() { return false; }
    @Override protected void checkInputChanged() { /* Container changes cannot erase paid work. */ }

    /** The pump owns removal and output together; callers must never remove the source again. */
    public boolean tryCollectForMiner(MinerBlockEntity miner, BlockPos pos) {
        if (discharging() || !mayTransfer() || !(level instanceof ServerLevel server) || miner.getLevel() != server
                || !actionOwner.canShareAutomationWith(miner.getActionOwner())
                || !available(server, miner.getBlockPos()) || server.getBlockEntity(miner.getBlockPos()) != miner
                || worldPosition.distManhattan(miner.getBlockPos()) != 1 || !canWorkRedstone()
                || lastCompletion == currentTick() || paidWork > 0 && paidWork < DEFAULT_WORK_TIME) return false;
        var state = sourceState(pos); var fluid = sourceFluid(state);
        if (!state.getFluidState().isSource() || !room(fluid, FLUID_PER_OPERATION)) return false;
        if (paidWork == 0) {
            if (energyStorage.consumeEnergyInternal(ENERGY_PER_1000MB, true) != ENERGY_PER_1000MB) return false;
            changing = true;
            try {
                if (energyStorage.consumeEnergyInternal(ENERGY_PER_1000MB, false) != ENERGY_PER_1000MB) return false;
                paidWork = DEFAULT_WORK_TIME; progress = paidWork; ContainerToTank.markUnsaved(this);
            } finally { changing = false; }
        }
        boolean result = collect(pos, fluid); forgetSearch(!result); return result;
    }
    private boolean collect(BlockPos pos, Fluid fluid) {
        if (!mayTransfer() || paidWork < DEFAULT_WORK_TIME || !room(fluid, FLUID_PER_OPERATION)) return false;
        var expected = sourceState(pos);
        if (sourceFluid(expected) != fluid || !expected.getFluidState().isSource()) return false;
        changing = true;
        try {
            if (!removeSource(pos, expected, fluid)) return false;
            // Owned tank and accounting have no externally callable mutation window here.
            if (tank.fill(new FluidStack(fluid, FLUID_PER_OPERATION), IFluidHandler.FluidAction.EXECUTE) != FLUID_PER_OPERATION)
                throw new IllegalStateException("Owned pump output admission changed during removal");
            paidWork -= DEFAULT_WORK_TIME; progress = paidWork; uncertainRemoval = null;
            lastCompletion = currentTick(); ContainerToTank.markUnsaved(this); return true;
        } finally { changing = false; }
    }
    /** Vanilla liquid pickup plus the public protection event; no IC2 types or internals. */
    protected boolean removeSource(BlockPos pos, BlockState expected, Fluid fluid) {
        if (!(level instanceof ServerLevel server) || !operational() || sourceState(pos) != expected) return false;
        var actor = FakePlayerFactory.get(server, actionOwner.actorProfile());
        var oldHand = actor.getMainHandItem().copy(); var oldPosition = actor.position();
        try {
            actor.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
            actor.setPos(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5);
            var event = new BlockEvent.BreakEvent(server, pos, expected, actor); NeoForge.EVENT_BUS.post(event);
            if (event.isCanceled() || !operational() || sourceState(pos) != expected || !room(fluid, FLUID_PER_OPERATION)) return false;
            uncertainRemoval = new CompoundTag(); uncertainRemoval.putLong("Position", pos.asLong());
            uncertainRemoval.putString("Fluid", BuiltInRegistries.FLUID.getKey(fluid).toString());
            ContainerToTank.markUnsaved(this);
            var result = ((BucketPickup) expected.getBlock()).pickupBlock(actor, server, pos, expected);
            // 1.21.1 LiquidBlock returns a bucket even if its setBlock call returns false.
            // Require a loaded, observably changed source before publishing owned fluid.
            if (result.getItem() instanceof BucketItem bucket && bucket.content == fluid && result.getCount() == 1) {
                return available(server, pos) && sourceState(pos) != expected;
            }
            // 0.1.11.3: the pickup has returned, so nothing is uncertain any more. Either the source is still there
            // (nothing happened) or another mod's pickup took it without the matching bucket; no fluid is credited for
            // that. The flag used to stay set when the result was not empty, and a pump with the flag never ticked again.
            uncertainRemoval = null;
            ContainerToTank.markUnsaved(this); return false;
        } finally {
            actor.setItemInHand(InteractionHand.MAIN_HAND, oldHand);
            actor.setPos(oldPosition.x, oldPosition.y, oldPosition.z);
        }
    }
    /** Compatibility entry for already supplied material. World callers use tryCollectForMiner. */
    public boolean injectFluid(Fluid fluid, int amount) {
        if (!mayTransfer() || !room(fluid, amount)) return false;
        long cost = ((long) amount * ENERGY_PER_1000MB + FLUID_PER_OPERATION - 1) / FLUID_PER_OPERATION;
        if (energyStorage.consumeEnergyInternal(cost, true) != cost) return false;
        changing = true;
        try {
            if (energyStorage.consumeEnergyInternal(cost, false) != cost) return false;
            int accepted = tank.fill(new FluidStack(fluid, amount), IFluidHandler.FluidAction.EXECUTE);
            if (accepted != amount) throw new IllegalStateException("Owned pump injection changed");
            ContainerToTank.markUnsaved(this); return true;
        } finally { changing = false; }
    }
    public boolean canAcceptFluid(Fluid fluid) { return mayTransfer() && room(fluid, FLUID_PER_OPERATION); }
    @Override protected int getBatterySlot() { return SLOT_BATTERY; }
    @Override protected int[] getSlotsForDirection(Direction side) { return new int[]{SLOT_EMPTY_CONTAINER, SLOT_OUTPUT}; }
    @Override protected boolean canExtractItem(int slot, @Nullable Direction side) { return slot == SLOT_OUTPUT; }
    @Override public boolean isItemValidForSlot(int slot, ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (slot == SLOT_EMPTY_CONTAINER) return discharging() ? filledContent(stack) != null
            : stack.is(Items.BUCKET) || mio_icif_cells.isEmptyCell(stack);
        if (slot == SLOT_BATTERY) return isBattery(stack);
        if (slot >= SLOT_UPGRADE_START && slot < SLOT_UPGRADE_END) {
            var type = getItemAPI().getUpgradeType(stack); return type != null && !type.isEmpty();
        }
        return false;
    }
    @Override protected void onTick() {
        if (discharging()) { emptyContainerIntoTank(); return; }
        if (!mayTransfer() || tank.getFluidAmount() < FLUID_PER_OPERATION) return;
        var input = itemHandler.getStackInSlot(SLOT_EMPTY_CONTAINER);
        if (input.isEmpty()) return;
        var fluid = tank.getFluid().getFluid(); ItemStack filled;
        if (input.is(Items.BUCKET)) filled = new ItemStack(fluid.getBucket());
        else if (mio_icif_cells.isEmptyCell(input)) filled = mio_icif_cells.getFilledCellForFluidStack(fluid);
        else return;
        if (filled.isEmpty() || filled.is(Items.BUCKET)) return;
        var content = input.is(Items.BUCKET) ? new FluidStack(fluid, FLUID_PER_OPERATION) : mio_icif_cells.getCellFluid(filled.copyWithCount(1));
        if (content.getFluid() != fluid || content.getAmount() <= 0) return;
        changing = true;
        try { ContainerToTank.drainToContainer(itemHandler, SLOT_EMPTY_CONTAINER, SLOT_OUTPUT, tank, content, filled); }
        finally { changing = false; }
    }
    @Override protected void handleAutomationUpgrades() {
        if (actionOwner.canAct() && !hasHeldState() && !changing) super.handleAutomationUpgrades();
    }
    public IFluidHandler getFluidHandler() { return fluidPort; }
    @Override public IFluidHandler getFluidHandlerCapability(@Nullable Direction side) { return fluidPort; }
    public int getFluidAmount() { return tank.getFluidAmount(); }
    public int getFluidCapacity() { return FLUID_CAPACITY; }
    public FluidStack getFluid() { return tank.getFluid().copy(); }
    public int getFluidProgress() { return getFluidAmount() * 100 / FLUID_CAPACITY; }
    public String getFluidTypeName() { return tank.isEmpty() ? "" : tank.getFluid().getHoverName().getString(); }
    public MachineActionOwner getActionOwner() { return actionOwner; }
    public void setActionOwnerFromPlacer(@Nullable LivingEntity placer) {
        actionOwner = MachineActionOwner.fromPlacer(placer);
        ContainerToTank.markUnsaved(this);
    }
    public int surveyFluidId() {
        // discharging: the tank's fluid, or the one last poured once the tank is dry (the basin stays in view)
        if (discharging() && !tank.isEmpty()) return BuiltInRegistries.FLUID.getId(tank.getFluid().getFluid());
        return surveyFluid == Fluids.EMPTY ? -1 : BuiltInRegistries.FLUID.getId(surveyFluid);
    }
    public int currentFlags() {
        boolean running = isWorking || lastCompletion >= 0 && currentTick() - lastCompletion <= 1;   // the tick that takes the bucket pays nothing
        int f = running ? statusFlags | FLAG_RUNNING : statusFlags;   // 0.1.11.446: a bucket half paid is not a pump at work
        if (!survey.hasResult()) f |= survey.running() ? FLAG_SCANNING : FLAG_NO_BODY;
        else {
            if (survey.infinite()) f |= FLAG_INFINITE;
            if (survey.capped()) f |= FLAG_CAPPED;
        }
        return f;
    }

    // ------------------------------------------------------------------ 0.1.11.7: survey, discharge, settings

    private Fluid surveyFluid = Fluids.EMPTY;

    public boolean discharging() { return mode == MODE_DISCHARGE; }

    /** Starts or advances the survey of the pool (pumping) or the basin (discharging). */
    private void surveyTick() {
        if (!(level instanceof ServerLevel server)) return;
        long now = server.getGameTime();
        if (survey.running()) {
            if (survey.step(server, now)) afterSurvey();
            return;
        }
        // an empty result (a pool caught while it changed) is checked again after a second, a full one every five
        if (survey.hasResult() && now - survey.finishedAt() < (survey.count() == 0 && survey.filled() == 0 ? 20 : SURVEY_PERIOD)) return;
        if (now < surveyRetryAt) return;
        Direction facing = getFacing();
        if (discharging()) {
            // the basin stays in view after the tank runs dry (with the fluid it last held)
            Fluid poured = tank.isEmpty() ? surveyFluid : tank.getFluid().getFluid();
            if (poured == Fluids.EMPTY) { survey.clear(); surveyRetryAt = now + 20; return; }
            var box = forwardRangeBox();
            int target = worldPosition.getY() + targetOffset;
            survey.startBasin(worldPosition, facing, worldPosition.relative(facing), poured, target,
                worldPosition.getY() - 32, (int) box.minX, (int) box.maxX - 1, (int) box.minZ, (int) box.maxZ - 1);
            surveyFluid = poured;
            return;
        }
        BlockPos seed = cachedSource != null ? cachedSource : findSourceInRange();
        Fluid fluid = seed == null ? Fluids.EMPTY : sourceFluid(sourceState(seed));
        if (fluid == Fluids.EMPTY) {
            survey.clear(); surveyFluid = Fluids.EMPTY; peak = 0;
            surveyRetryAt = now + 40 + Math.floorMod(worldPosition.asLong(), 7);
            return;
        }
        if (fluid != surveyFluid) peak = 0;
        surveyFluid = fluid;
        survey.startPool(worldPosition, facing, seed, fluid, this::fluidBlockAllowed);
    }

    private void afterSurvey() {
        if (survey.resultKind() == PumpSurvey.Kind.POOL) {
            if (survey.count() == 0) peak = 0;
            else peak = Math.max(peak, survey.count());
        } else {
            peak = survey.count() + survey.filled();
            statusFlags = survey.count() == 0 ? statusFlags | FLAG_BASIN_FULL : statusFlags & ~FLAG_BASIN_FULL;
        }
    }

    /** Discharge: pays the work like pumping, then pours one bucket into the lowest free cell of the basin. */
    private void dischargeTick() {
        statusFlags &= ~(FLAG_NO_BUCKET | FLAG_HOLD | FLAG_TANK_FULL);
        if (!mayTransfer() || lastCompletion == currentTick() || tank.getFluidAmount() < FLUID_PER_OPERATION) return;
        Fluid fluid = tank.getFluid().getFluid();
        if (!(fluid.getBucket() instanceof BucketItem)) { statusFlags |= FLAG_NO_BUCKET; return; }
        if (!survey.hasResult() || survey.resultKind() != PumpSurvey.Kind.BASIN) return;
        int target = worldPosition.getY() + targetOffset;
        BlockPos cell = survey.nextFree(p -> freeCell(p, fluid, target));
        if (cell == null) { statusFlags |= FLAG_BASIN_FULL; return; }
        statusFlags &= ~FLAG_BASIN_FULL;
        long cost = getEffectiveEnergyPerTick();
        if (paidWork < DEFAULT_WORK_TIME) {
            if (cost <= 0 || energyStorage.consumeEnergyInternal(cost, true) != cost) return;
            changing = true;
            try {
                if (energyStorage.consumeEnergyInternal(cost, false) != cost) return;
                noteWork(1);
                paidWork += Math.min(DEFAULT_WORK_TIME - paidWork, takeProgressStep());
                progress = paidWork; isWorking = true; ContainerToTank.markUnsaved(this);
            } finally { changing = false; }
            return;
        }
        changing = true;
        try {
            if (!pour(cell, fluid)) { survey.usedFree(); statusFlags |= FLAG_NO_PLACE; return; }
            statusFlags &= ~FLAG_NO_PLACE;
            tank.drain(FLUID_PER_OPERATION, IFluidHandler.FluidAction.EXECUTE);
            survey.usedFree(); survey.filledOne(); activeCell = cell;
            paidWork -= DEFAULT_WORK_TIME; progress = paidWork; lastCompletion = currentTick();
            ContainerToTank.markUnsaved(this);
        } finally { changing = false; }
    }

    private boolean freeCell(BlockPos p, Fluid fluid, int target) {
        if (!(level instanceof ServerLevel server) || !available(server, p) || p.getY() > target) return false;
        BlockState state = server.getBlockState(p);
        var fs = state.getFluidState();
        if (!fs.isEmpty()) return fs.getType().isSame(fluid) && !fs.isSource();
        if (state.hasProperty(BlockStateProperties.WATERLOGGED)) return false;
        return state.isAir() || state.canBeReplaced(fluid);
    }

    /** Pours one bucket at {@code cell} as a player emptying a bucket would, after the claim and protection checks. */
    protected boolean pour(BlockPos cell, Fluid fluid) {
        if (!(level instanceof ServerLevel server) || !(fluid.getBucket() instanceof BucketItem bucket)) return false;
        var actor = FakePlayerFactory.get(server, actionOwner.actorProfile());
        if (server.getServer().isUnderSpawnProtection(server, cell, actor)) return false;
        var snapshot = BlockSnapshot.create(server.dimension(), server, cell);
        var event = new BlockEvent.EntityPlaceEvent(snapshot, server.getBlockState(cell.below()), actor);
        if (NeoForge.EVENT_BUS.post(event).isCanceled()) return false;
        var oldPosition = actor.position();
        try {
            actor.setPos(cell.getX() + .5, cell.getY() + .5, cell.getZ() + .5);
            return bucket.emptyContents(actor, server, cell, null, new ItemStack(bucket));
        } finally {
            actor.setPos(oldPosition.x, oldPosition.y, oldPosition.z);
        }
    }

    /** The fluid in a filled bucket or cell (1 bucket), or null. */
    @Nullable
    private static FluidStack filledContent(ItemStack stack) {
        if (stack.getItem() instanceof BucketItem bucket && bucket.content != Fluids.EMPTY) return new FluidStack(bucket.content, FLUID_PER_OPERATION);
        if (!stack.isEmpty() && !mio_icif_cells.isEmptyCell(stack)) {
            var content = mio_icif_cells.getCellFluid(stack.copyWithCount(1));
            if (!content.isEmpty()) return content;
        }
        return null;
    }

    /** Discharge: a filled bucket or cell in the container slot is emptied into the tank; the empty one goes out. */
    private void emptyContainerIntoTank() {
        if (!mayTransfer()) return;
        var input = itemHandler.getStackInSlot(SLOT_EMPTY_CONTAINER);
        FluidStack content = filledContent(input);
        if (content == null) return;
        ItemStack empty = input.getItem() instanceof BucketItem ? new ItemStack(Items.BUCKET) : new ItemStack(mio_icif_cells.CELL_EMPTY.get());
        changing = true;
        try { ContainerToTank.transfer(itemHandler, SLOT_EMPTY_CONTAINER, SLOT_OUTPUT, tank, content, empty); }
        finally { changing = false; }
    }

    /**
     * Redstone comparator: pumping, the share of the pool still there (15 for a pool that refills or is too large to
     * count, 0 when there is none); discharging, the share of the basin already full.
     */
    public int comparatorSignal() {
        if (!survey.hasResult()) return 0;
        if (survey.resultKind() == PumpSurvey.Kind.BASIN) {
            int total = survey.count() + survey.filled();
            return total <= 0 ? 15 : (int) Math.ceil(15.0 * survey.filled() / total);
        }
        if (survey.infinite() || survey.capped()) return 15;
        if (survey.count() <= 0 || peak <= 0) return 0;
        return Math.max(1, (int) Math.ceil(15.0 * survey.count() / peak));
    }

    /** Menu buttons: 0 mode, 1 waterlogged switch, 2/3 keep -/+1, 4/5 keep -/+10, 6/7 keep -/+100, 8/9 target -/+1. */
    public boolean handleButton(int id) {
        switch (id) {
            case 0 -> setMode(discharging() ? MODE_PUMP : MODE_DISCHARGE);
            case 1 -> setIncludeWaterlogged(!includeWaterlogged);
            case 2, 3, 4, 5, 6, 7 -> {
                int step = id < 4 ? 1 : id < 6 ? 10 : 100;
                setKeepBuckets(keepBuckets + (id % 2 == 0 ? -step : step));
            }
            case 8, 9 -> setTargetOffset(targetOffset + (id == 8 ? -1 : 1));
            default -> { return false; }
        }
        return true;
    }

    /** {@link #MODE_DISCHARGE}, or {@link #MODE_PUMP} for any other value. */
    public void setMode(int value) {
        int next = value == MODE_DISCHARGE ? MODE_DISCHARGE : MODE_PUMP;
        if (next == mode) return;
        mode = next;
        restartWork();
        settingChanged();
    }

    public void setIncludeWaterlogged(boolean on) {
        if (on == includeWaterlogged) return;
        includeWaterlogged = on;
        restartWork();
        settingChanged();
    }

    public void setKeepBuckets(int buckets) {
        int next = Math.clamp(buckets, 0, PumpSurvey.CAP);
        if (next == keepBuckets) return;
        keepBuckets = next;
        settingChanged();
    }

    public void setTargetOffset(int offset) {
        int next = Math.clamp(offset, TARGET_MIN, TARGET_MAX);
        if (next == targetOffset) return;
        targetOffset = next;
        survey.clear();
        settingChanged();
    }

    private void settingChanged() {
        ContainerToTank.markUnsaved(this);
        setChanged();
    }

    /** What an operation moves, and the tank. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.fluid_per_operation", FLUID_PER_OPERATION, SpecSheet.Unit.MILLIBUCKETS);
        out.detail("spec.mio_icif.tank", FLUID_CAPACITY, SpecSheet.Unit.MILLIBUCKETS);
    }

    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        out.choice("setting.mio_icif.pump_mode", discharging() ? MODE_DISCHARGE : MODE_PUMP, MODE_PUMP, 2, this::setMode,
            i -> Component.translatable("gui.mio_icif.pump.mode." + (i == MODE_DISCHARGE ? "discharge" : "pump")));
        out.flag("setting.mio_icif.pump_waterlogged", includeWaterlogged, true, this::setIncludeWaterlogged);
        out.number("setting.mio_icif.pump_keep", keepBuckets, 0, 0, PumpSurvey.CAP, v -> setKeepBuckets((int) v),
            v -> Component.translatable("setting.mio_icif.buckets", Quantity.exact(v)));
        out.number("setting.mio_icif.pump_target", targetOffset, 0, TARGET_MIN, TARGET_MAX, v -> setTargetOffset((int) v),
            v -> Component.translatable("gui.mio_icif.pump.target.value", (v >= 0 ? "+" : "") + v));
    }

    private void restartWork() {
        forgetSearch(false);
        survey.clear();
        surveyFluid = Fluids.EMPTY;
        peak = 0;
        activeCell = null;
        statusFlags = 0;
        surveyRetryAt = 0;
    }

    public int getMode() { return mode; }
    public int getKeepBuckets() { return keepBuckets; }
    public int getTargetOffset() { return targetOffset; }
    public boolean includesWaterlogged() { return includeWaterlogged; }
    public PumpSurvey getSurvey() { return survey; }
    @Override
    protected void state(StateIO s) {
        if (s.loading() && changing) throw new IllegalStateException("Cannot load an active pump transaction");
        super.state(s);
        CompoundTag tag = s.tag();
        if (s.saving()) {
            var own = new CompoundTag(); own.putInt("PaidWork", paidWork); own.putInt("WorkTime", DEFAULT_WORK_TIME);
            own.put("Tank", tank.writeToNBT(s.registries(), new CompoundTag()));
            own.put("ActionOwner", actionOwner.save());
            own.putInt("Mode", mode); own.putInt("Keep", keepBuckets); own.putInt("Target", targetOffset);
            own.putBoolean("Waterlogged", includeWaterlogged);
            if (unmappedLegacy != null) own.put("UnmappedLegacy", unmappedLegacy.copy());
            if (uncertainRemoval != null) own.put("UncertainRemoval", uncertainRemoval.copy());
            tag.put(SAVE_KEY, own);
        }
        if (s.loading() && !s.receiving()) {
                    paidWork = 0; tank.setFluid(FluidStack.EMPTY); unmappedLegacy = null; uncertainRemoval = null;
            forgetSearch(false); lastCompletion = Long.MIN_VALUE;
            if (tag.contains(SAVE_KEY, Tag.TAG_COMPOUND)) {
                var own = tag.getCompound(SAVE_KEY);
                actionOwner = MachineActionOwner.load(own, "ActionOwner", LEGACY_ACTOR);
                mode = own.getInt("Mode") == MODE_DISCHARGE ? MODE_DISCHARGE : MODE_PUMP;
                keepBuckets = Math.max(0, Math.min(PumpSurvey.CAP, own.getInt("Keep")));
                targetOffset = Math.max(TARGET_MIN, Math.min(TARGET_MAX, own.getInt("Target")));
                includeWaterlogged = !own.contains("Waterlogged") || own.getBoolean("Waterlogged");
                survey.clear(); peak = 0; activeCell = null; statusFlags = 0;
                // 0.1.11.455: a bucket takes 12 ticks; a save without the length is of the 20 before
                int work = !own.contains("PaidWork", Tag.TAG_INT) ? -1
                    : SavedWork.scaled(own.getInt("PaidWork"), own.contains("WorkTime", Tag.TAG_INT) ? own.getInt("WorkTime") : OLD_WORK_TIME, DEFAULT_WORK_TIME);
                if (work < 0
                        || !own.contains("Tank", Tag.TAG_COMPOUND)
                        || own.contains("UnmappedLegacy") && !own.contains("UnmappedLegacy", Tag.TAG_COMPOUND)
                        || own.contains("UncertainRemoval") && !own.contains("UncertainRemoval", Tag.TAG_COMPOUND)) unmappedLegacy = tag.copy();
                else {
                    paidWork = work; tank.readFromNBT(s.registries(), own.getCompound("Tank"));
                    boolean invalidTank = (!own.getCompound("Tank").isEmpty() && tank.isEmpty()) || tank.getFluidAmount() > FLUID_CAPACITY;
                    if (invalidTank) unmappedLegacy = tag.copy();
                    else if (own.contains("UnmappedLegacy", Tag.TAG_COMPOUND)) unmappedLegacy = own.getCompound("UnmappedLegacy").copy();
                    if (own.contains("UncertainRemoval", Tag.TAG_COMPOUND)) uncertainRemoval = own.getCompound("UncertainRemoval").copy();
                }
            } else {
                actionOwner = MachineActionOwner.legacy(LEGACY_ACTOR);
                if (!tag.isEmpty()) unmappedLegacy = tag.copy();
            }
            isWorking = false; progress = paidWork;
        }
    }

    // 将方块实体的完整数据序列化为网络同步标签，供客户端渲染/显示使用
    @Override
    public List<WorkArea> workAreas() {
        List<WorkArea> out = new ArrayList<>();
        // 主区域：泵正面前方的抽取空间（沿朝向延伸 L 格、横截面 ±R），供区域预览显示。
        out.add(new WorkArea(
            forwardRangeBox(),
            WorkArea.FLUID,
            WorkArea.PRIMARY));
        // 标记：当前正在抽取的源方块。
        if (cachedSource != null) {
            out.add(WorkArea.cell(
                cachedSource, WorkArea.FLUID));
        }
        return out;
    }

    /** 0.1.11.111: keeps its own progress model (not the processing machines' exact 0.7^n) for the work cycle time. */
    @Override
    protected double exactProgressPerTick() {
        return Math.max(1, getProgressPerTick());
    }

    // ---- what the screen shows ----

    public int getPaidWork() { return paidWork; }
    public int getPeak() { return peak; }
    public int getWorkPerTick() { return Math.max(1, getProgressPerTick()); }
    /** The height of the source at work over the pump, {@code Integer.MIN_VALUE} for none. */
    public int activeLift() { return activeCell == null ? Integer.MIN_VALUE : activeCell.getY() - worldPosition.getY(); }
    /** The survey column of the pump, and in the second byte the one at work (0xFF: none). */
    public int markedColumns() { return survey.pumpColumn() | (activeCell == null || !survey.hasResult() ? 0xFF00 : survey.columnOf(activeCell) << 8); }

    @Override public Component getDisplayName() { return Component.translatable("container.mio_icif.pump_elc"); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) { return new PumpElcMenu(id, inventory, this); }

    /** 0.1.11.456: what is seen in its window. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        out.fluid(tank.getFluid());
    }
}
