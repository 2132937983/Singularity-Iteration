package com.miophas.singularity_iteration.core.prefab.blockentity;

import com.miophas.singularity_iteration.core.api.energy.EnergyNodeRegistry;
import com.miophas.singularity_iteration.core.api.fluid.IFluidPorts;
import com.miophas.singularity_iteration.core.api.fluid.ISeparateFluidPorts;
import com.miophas.singularity_iteration.core.api.item.IItemAPI;
import com.miophas.singularity_iteration.core.api.machine.IMachineUpgradeStats;
import com.miophas.singularity_iteration.core.prefab.component.FluidAutomationComponent;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.runtime.diagnostics.QuietFailures;
import com.miophas.singularity_iteration.core.runtime.energy.ContainerToTank;
import com.miophas.singularity_iteration.core.runtime.processing.AutomationPacing;
import com.miophas.singularity_iteration.core.runtime.processing.ItemTransferBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * The ejector, pulling, fluid ejector and fluid pulling upgrades of a processing machine: what they move, between which
 * faces, and when they run again. {@link AbstractProcessingMachineBlockEntity} keeps a protected method for each step, and
 * this class calls every step through it, so a machine that overrides one step keeps the others.
 */
final class MachineAutomation {
    private final AbstractProcessingMachineBlockEntity machine;
    private static final List<Direction> ALL_DIRECTIONS = List.of(Direction.values());
    private final FluidAutomationComponent fluidAutomation = new FluidAutomationComponent(
            new FluidAutomationComponent.Host() {
                @Override public Level level() { return machine.getLevel(); }
                @Override public BlockPos worldPosition() { return pos(); }
                @Override public IFluidHandler ownFluidHandler() { return machine.getFluidHandlerCapability(null); }
                @Override public IFluidHandler adjacentFluidHandler(BlockPos pos, Direction side) {
                    return machine.getAdjacentFluidHandler(pos, side);
                }
                @Override public IMachineUpgradeStats upgradeStats() {
                    machine.recalculateUpgradeStats();
                    return machine.upgradeStats;
                }
                @Override public void markUnsaved() {
                    fluidPace.moves++;   // 0.1.10.8: fluid upgrade pacing (a move or a buffer change)
                    ContainerToTank.markUnsaved(machine);
                }
                @Override public void markNeighborUnsaved(BlockPos pos) {
                    FluidAutomationComponent.markNeighborUnsaved(level(), pos);
                }
            });
    private final ItemTransferBuffer itemsOut = new ItemTransferBuffer(() -> ContainerToTank.markUnsaved(machine()));
    private final ItemTransferBuffer itemsIn = new ItemTransferBuffer(() -> ContainerToTank.markUnsaved(machine()));
    private boolean running;
    private long retryAfter;

    /**
     * When the upgrades of one kind run next. After a run that moved something: at the next tick. After runs that moved
     * nothing: 4, 8, 16, then 20 ticks later, unless the machine's own inventory or tanks change ({@link #wake}).
     */
    private static final class Pace {
        /** Moves so far (for fluids: also changes of the buffer). */
        long moves;
        private int idleRuns;
        private long nextRun = Long.MIN_VALUE;

        void wake() { nextRun = Long.MIN_VALUE; }
        boolean due(long now) { return now >= nextRun; }

        void ran(long now, boolean busy) {
            idleRuns = busy ? 0 : Math.min(idleRuns + 1, 8);
            nextRun = busy ? Long.MIN_VALUE : now + AutomationPacing.idleDelay(idleRuns);
        }
    }

    private final Pace itemPace = new Pace(), fluidPace = new Pace();
    /** The machine's own tanks after the last fluid run. */
    private long tanksSeen;
    /**
     * Runs of the built-in fluid transfer, counted only when the built-in eject and pull ran for every installed kind:
     * a machine that overrides handleFluidUpgrades, ejectFluids or pullFluids runs its own at every tick.
     */
    private long builtInRuns, builtInEjects, builtInPulls;
    private boolean fluidsPaced = true;

    final Neighbours<IItemHandler> items = new Neighbours<>(Capabilities.ItemHandler.BLOCK);
    final Neighbours<IFluidHandler> fluids = new Neighbours<>(Capabilities.FluidHandler.BLOCK);

    MachineAutomation(AbstractProcessingMachineBlockEntity machine) { this.machine = machine; }

    private AbstractProcessingMachineBlockEntity machine() { return machine; }
    private Level level() { return machine.getLevel(); }
    private BlockPos pos() { return machine.getBlockPos(); }

    /** The machine's inventory changed: both kinds run at the next tick. */
    void wake() {
        itemPace.wake();
        fluidPace.wake();
    }

    /** A machine with its own item transfer moved something. */
    void noteMove() { itemPace.moves++; }

    void state(StateIO s) {
        s.part("scex_item_output_pending", () -> itemsOut.save(s.registries()), t -> itemsOut.load(s.registries(), t), StateIO.PLACE);
        s.part("scex_item_input_pending", () -> itemsIn.save(s.registries()), t -> itemsIn.load(s.registries(), t), StateIO.PLACE);
        fluidAutomation.state(s);
    }

    /** The block is gone: items on their way go to {@code drop}. */
    void drop(Consumer<ItemStack> drop) {
        itemsOut.closeForRemoval(drop);
        itemsIn.closeForRemoval(drop);
    }

    /**
     * The handlers beside the machine, one cache per face; NeoForge drops an entry when the neighbour changes. Only block
     * entities are targets, not blocks that offer a handler without one.
     */
    final class Neighbours<H> {
        private final BlockCapability<H, Direction> kind;
        private final EnumMap<Direction, BlockCapabilityCache<H, Direction>> caches = new EnumMap<>(Direction.class);

        private Neighbours(BlockCapability<H, Direction> kind) { this.kind = kind; }

        /** The handler at {@code at}, on its face {@code side}. */
        @Nullable H at(BlockPos at, @Nullable Direction side) {
            H found;
            if (side != null && level() instanceof ServerLevel server && at.equals(pos().relative(side.getOpposite()))) {
                var cache = caches.get(side);
                if (cache == null) caches.put(side, cache = BlockCapabilityCache.create(kind, server, at.immutable(), side));
                found = cache.getCapability();
            } else {
                if (level() == null || !level().getChunkSource().hasChunk(at.getX() >> 4, at.getZ() >> 4)) return null;
                found = level().getCapability(kind, at, side);
            }
            return found != null && level().getBlockEntity(at) != null ? found : null;
        }
    }

    /** One tick of the upgrades. */
    void run() {
        if (level() == null || level().isClientSide) {
            return;
        }
        if (running || level().getGameTime() < retryAfter) return;
        running = true;
        try {
            // These items/fluids already belong to us; delivery must not depend on
            // the continued existence (or slot count) of the external source.
            if (itemsIn.hasPending()) {
                for (int input : machine.getInputSlots()) {
                    itemsIn.deliverPending(machine.itemHandler, input, Integer.MAX_VALUE);
                    if (!itemsIn.hasPending()) break;
                }
            }
            if (fluidAutomation.inputBuffer().hasPending()) {
                IFluidHandler target = machine instanceof ISeparateFluidPorts canner
                    ? canner.getInputFluidTank() : machine.getFluidHandlerCapability(null);
                if (target != null) fluidAutomation.inputBuffer().deliverPending(target, Integer.MAX_VALUE, () -> !machine.isRemoved());
            }
            if (machine.isRemoved()) return;
            // Fast path: most machines carry no automation upgrade. Skip the registry lookup,
            // slot scan and neighbour capability queries below entirely.
            if (!hasAutomationUpgrade()) return;
            long now = level().getGameTime();
            if (!AutomationPacing.enabled() || itemPace.due(now)) runItems(now);
            runFluidUpgrades(now);
        } catch (RuntimeException externalFailure) {
            // An untrusted handler must not crash the tile tick; the buffers have written off the open call.
            QuietFailures.report("machine-automation",
                "Item or fluid upgrade of " + machine.getBlockState().getBlock() + " at " + pos(), externalFailure);   // 0.1.11.384
            retryAfter = level().getGameTime() + 20;
        } finally { running = false; }
    }

    private void runItems(long now) {
        long movesBefore = itemPace.moves;
        if (hasMeasuredItemAutomation()) {
            transferMeasuredItems();
        } else {
            int eject = machine.upgradeStats.getEjectorCount(), pull = machine.upgradeStats.getPullingCount();
            if (eject > 0) machine.ejectItems(eject);
            if (pull > 0) machine.pullItems(pull);
            if (eject <= 0 && pull <= 0) return;
        }
        itemPace.ran(now, itemPace.moves != movesBefore || itemsOut.hasPending() || itemsIn.hasPending());
    }

    private void runFluidUpgrades(long now) {
        if (!AutomationPacing.enabled()
                || machine.upgradeStats.getFluidEjectorCount() == 0 && machine.upgradeStats.getFluidPullingCount() == 0) {
            machine.handleFluidUpgrades();
            return;
        }
        long tanks = fluidSignature();
        if (fluidsPaced && !fluidPace.due(now) && tanks == tanksSeen) return;
        long movesBefore = fluidPace.moves, builtInBefore = builtInRuns, stampBefore = machine.sleepStamp;
        machine.handleFluidUpgrades();
        fluidsPaced = builtInRuns != builtInBefore;
        tanksSeen = fluidSignature();
        fluidPace.ran(now, !fluidsPaced || fluidPace.moves != movesBefore || tanksSeen != tanks || machine.sleepStamp != stampBefore
            || fluidAutomation.outputBuffer().hasPending() || fluidAutomation.inputBuffer().hasPending());
    }

    /** Fluid and amount of every own tank (both ports of a machine with separate ports), as one number. */
    private long fluidSignature() {
        if (machine instanceof IFluidPorts ports) {
            return tankSignature(ports.fluidPort(true, null)) * 31 + tankSignature(ports.fluidPort(false, null));
        }
        return tankSignature(machine.getFluidHandlerCapability(null));
    }

    private static long tankSignature(@Nullable IFluidHandler handler) {
        if (handler == null) return 0;
        long hash = 1;
        for (int tank = 0; tank < handler.getTanks(); tank++) {
            var fluid = handler.getFluidInTank(tank);
            hash = hash * 31 + fluid.getAmount();
            hash = hash * 31 + (fluid.isEmpty() ? 0 : System.identityHashCode(fluid.getFluid()));
        }
        return hash;
    }

    private boolean hasAutomationUpgrade() {
        return machine.upgradeStats.getEjectorCount() > 0 || machine.upgradeStats.getPullingCount() > 0
            || machine.upgradeStats.getFluidEjectorCount() > 0 || machine.upgradeStats.getFluidPullingCount() > 0;
    }

    // Observed in the normal game, for the four basic processors only: each upgrade slot acts separately, with budgets of
    // 1, 4, 16 and a full stack. Other machines and larger upgrade stacks use ejectItems and pullItems.
    /** Whether the block is one of the four; a block never changes, so it is asked once (null = not yet). */
    private @Nullable Boolean standardProcessor;

    private boolean hasMeasuredItemAutomation() {
        if (standardProcessor == null) {
            var id = BuiltInRegistries.BLOCK.getKey(machine.getBlockState().getBlock());
            standardProcessor = EnergyNodeRegistry.standardProcessor(id);
        }
        if (!standardProcessor) return false;
        for (int slot = 0; slot < machine.itemHandler.getSlots(); slot++) {
            if (machine.itemHandler.getStackInSlot(slot).getCount() > 64) return false;
        }
        return true;
    }

    private static final Direction[] OBSERVED_TRANSFER_FACES = {
        Direction.EAST, Direction.WEST, Direction.SOUTH,
        Direction.NORTH, Direction.UP, Direction.DOWN
    };

    private void transferMeasuredItems() {
        if (machine.upgradeStats.getEjectorCount() == 0 && machine.upgradeStats.getPullingCount() == 0) return;
        IItemAPI api = machine.getItemAPI();
        int start = machine.getUpgradeSlotStart();
        int end = Math.min(start + machine.getUpgradeSlotCount(), machine.itemHandler.getSlots());
        // 0.1.10.6: storage neighbours first, processing machines last (observed order within a kind)
        Direction[] faces = machine.byTargetPriority(Arrays.asList(OBSERVED_TRANSFER_FACES));
        for (int slot = start; slot < end; slot++) {
            ItemStack upgrade = machine.itemHandler.getStackInSlot(slot);
            if (upgrade.isEmpty()) continue;
            String type = api.getUpgradeType(upgrade);
            boolean eject = "ejector".equals(type);
            if (!eject && !"pulling".equals(type)) continue;
            int budget = switch (upgrade.getCount()) {
                case 1 -> 1;
                case 2 -> 4;
                case 3 -> 16;
                default -> 64;
            };
            if (machine.runsParallel()) budget = AbstractProcessingMachineBlockEntity.MAX_OPERATIONS_PER_TICK;   // 0.1.11.286: keep up with a parallel machine
            Direction selected = api.getUpgradeDirection(upgrade);
            for (Direction face : faces) {
                if (selected != null && selected != face) continue;
                if (machine.pingPong(face, eject)) continue;
                IItemHandler adjacent = machine.getAdjacentItemHandler(pos().relative(face), face.getOpposite());
                if (adjacent == null) continue;
                if (eject) {
                    for (int output : machine.getOutputSlots()) {
                        if (itemsOut.move(machine.itemHandler, output, adjacent, -1, budget) > 0) {
                            markItemTransferSaved(pos().relative(face));
                            noteTransfer(face, true);
                        }
                    }
                } else {
                    // a pass that found nothing to pull waits a second before scanning the neighbour again
                    if (level() != null && level().getGameTime() < pullIdleUntil) continue;
                    int remaining = budget;
                    for (int sourceSlot = 0; sourceSlot < adjacent.getSlots() && remaining > 0; sourceSlot++) {
                        if (adjacent.getStackInSlot(sourceSlot).isEmpty()) continue;
                        for (int input : machine.getInputSlots()) {
                            int moved = itemsIn.move(adjacent, sourceSlot, machine.itemHandler, input, remaining);
                            if (moved <= 0) continue;
                            remaining -= moved;
                            markItemTransferSaved(pos().relative(face));
                            noteTransfer(face, false);
                            break;
                        }
                    }
                    if (remaining == budget && level() != null) pullIdleUntil = level().getGameTime() + PULL_IDLE_TICKS;
                }
            }
        }
    }

    private static final long NEVER = Long.MIN_VALUE / 2;
    private final long[] lastPullFrom = {NEVER, NEVER, NEVER, NEVER, NEVER, NEVER};
    private final long[] lastEjectTo = {NEVER, NEVER, NEVER, NEVER, NEVER, NEVER};

    /** 0.1.10.7: neighbour kinds per face (-1: unknown), when they were worked out, and the caches that invalidate them. */
    private final int[] cachedKinds = {-1, -1, -1, -1, -1, -1};
    private final long[] kindsCheckedAt = new long[6];
    @SuppressWarnings({"unchecked", "rawtypes"})
    private final BlockCapabilityCache<IItemHandler, Direction>[] kindWatches =
        new BlockCapabilityCache[6];
    /** Ticks a neighbour kind is kept at most (block tags can change on a reload). */
    private static final int KIND_RECHECK = 200;

    /** See {@link AbstractProcessingMachineBlockEntity#neighbourKind}. */
    int kind(Direction face) {
        int i = face.ordinal();
        if (!(level() instanceof ServerLevel server)) return lookUpKind(face);
        long now = server.getGameTime();
        if (cachedKinds[i] >= 0 && now - kindsCheckedAt[i] < KIND_RECHECK) return cachedKinds[i];
        int kind = lookUpKind(face);
        var watch = kindWatches[i];
        if (watch == null || watch.level() != server) {
            watch = BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK, server,
                pos().relative(face), face.getOpposite(), () -> !machine.isRemoved(), () -> cachedKinds[i] = -1);
            kindWatches[i] = watch;
        }
        watch.getCapability();   // arms the invalidation listener
        cachedKinds[i] = kind;
        kindsCheckedAt[i] = now;
        return kind;
    }

    private int lookUpKind(Direction face) {
        if (level() == null) return 1;
        BlockPos pos = pos().relative(face);
        if (!level().isLoaded(pos)) return 1;
        BlockEntity be = level().getBlockEntity(pos);
        if (be == null) return 1;
        BlockState state = be.getBlockState();
        if (state.is(AbstractProcessingMachineBlockEntity.AUTOMATION_PROCESSOR) || be instanceof AbstractProcessingMachineBlockEntity
                || be instanceof AbstractFurnaceBlockEntity
                || be instanceof BrewingStandBlockEntity) return 2;
        if (state.is(AbstractProcessingMachineBlockEntity.AUTOMATION_STORAGE) || be instanceof ChestBlockEntity
                || be instanceof BarrelBlockEntity
                || be instanceof ShulkerBoxBlockEntity) return 0;
        return 1;
    }

    Direction[] sorted(Iterable<Direction> faces) {
        List<Direction> list = new ArrayList<>(6);
        for (Direction face : faces) list.add(face);
        list.sort(Comparator.comparingInt(machine::neighbourKind));
        return list.toArray(new Direction[0]);
    }

    /** Whether an eject or a pull on {@code face} would send items back and forth with a machine. */
    boolean returns(Direction face, boolean eject) {
        if (level() == null || machine.neighbourKind(face) != 2) return false;
        long now = level().getGameTime();
        if (eject) {
            if (now - lastPullFrom[face.ordinal()] < AbstractProcessingMachineBlockEntity.PING_PONG_TICKS) return true;
            // the neighbour's own ejector reaches this machine: what goes in comes straight back
            return level().getBlockEntity(pos().relative(face)) instanceof AbstractProcessingMachineBlockEntity other
                && other.ejectsToward(face.getOpposite());
        }
        return now - lastEjectTo[face.ordinal()] < AbstractProcessingMachineBlockEntity.PING_PONG_TICKS;
    }

    private void noteTransfer(Direction face, boolean eject) {
        itemPace.moves++;   // 0.1.10.7: item automation pacing
        if (level() == null) return;
        (eject ? lastEjectTo : lastPullFrom)[face.ordinal()] = level().getGameTime();
    }

    private static final int PULL_IDLE_TICKS = 20;
    /** Game time before which a pulling upgrade does not rescan a neighbour that had nothing to give. */
    private long pullIdleUntil;

    private void markItemTransferSaved(BlockPos neighborPos) {
        // Also mark the neighbor: third-party inventory handlers may not notify their owner.
        // 0.1.10.38: this machine's own inventory already ran setChanged() (onContentsChanged); a second one updated the
        // neighbours and comparators again for nothing.
        BlockEntity neighbor = level().getBlockEntity(neighborPos);
        if (neighbor != null) neighbor.setChanged();
    }

    /** {@code maxPerTick}: items per output slot and run. */
    void ejectItems(int maxPerTick) {
        List<Direction> dirs = machine.upgradeStats.getEjectorDirections();
        // 0.1.10.6: storage first, processing machines last; no ping-pong with a machine
        // 0.1.10.7: the order is worked out only when an output slot has something to send
        Direction[] targetDirs = null;
        for (int outputSlot : machine.getOutputSlots()) {
            ItemStack stack = machine.itemHandler.getStackInSlot(outputSlot);
            if (stack.isEmpty() && !itemsOut.hasPending()) {
                continue;
            }
            if (targetDirs == null) targetDirs = machine.byTargetPriority(!dirs.isEmpty() ? dirs : ALL_DIRECTIONS);
            for (Direction dir : targetDirs) {
                if (machine.pingPong(dir, true)) continue;
                IItemHandler target = machine.getAdjacentItemHandler(pos().relative(dir), dir.getOpposite());
                if (target == null) {
                    continue;
                }
                int moved = itemsOut.move(machine.itemHandler, outputSlot, target, -1, maxPerTick);
                if (moved > 0) {
                    markItemTransferSaved(pos().relative(dir));
                    noteTransfer(dir, true);
                    stack = machine.itemHandler.getStackInSlot(outputSlot);
                    if (stack.isEmpty() && !itemsOut.hasPending()) {
                        break;
                    }
                }
            }
        }
    }

    void pullItems(int maxPerTick) {
        List<Direction> dirs = machine.upgradeStats.getPullingDirections();
        Iterable<Direction> targetDirs = !dirs.isEmpty() ? dirs : ALL_DIRECTIONS;
        for (int inputSlot : machine.getInputSlots()) {
            ItemStack current = machine.itemHandler.getStackInSlot(inputSlot);
            if (current.getCount() >= machine.itemHandler.getSlotLimit(inputSlot)) {
                continue;
            }
            for (Direction dir : targetDirs) {
                if (machine.pingPong(dir, false)) continue;   // 0.1.10.6
                IItemHandler source = machine.getAdjacentItemHandler(pos().relative(dir), dir.getOpposite());
                if (source == null) {
                    continue;
                }
                boolean pulled = false;
                for (int i = 0; i < source.getSlots(); i++) {
                    if (itemsIn.move(source, i, machine.itemHandler, inputSlot, maxPerTick) > 0) {
                        markItemTransferSaved(pos().relative(dir));
                        noteTransfer(dir, false);
                        pulled = true;
                        break;
                    }
                }
                if (pulled) {
                    break;
                }
            }
        }
    }

    void runFluids() {
        if (level() == null || level().isClientSide) {
            return;
        }
        if (machine instanceof IFluidPorts ports) {
            transferMeasuredCannerFluids(ports);
            builtInRuns++;
            return;
        }
        IFluidHandler own = machine.getFluidHandlerCapability(null);
        if (own == null || own.getTanks() == 0) {
            builtInRuns++;
            return;
        }

        long ejectsBefore = builtInEjects, pullsBefore = builtInPulls;
        int ejectorCount = machine.upgradeStats.getFluidEjectorCount();
        if (ejectorCount > 0) {
            machine.ejectFluids(own, ejectorCount);
        }
        int pullingCount = machine.upgradeStats.getFluidPullingCount();
        if (pullingCount > 0) {
            machine.pullFluids(own, pullingCount);
        }
        if ((ejectorCount <= 0 || builtInEjects != ejectsBefore) && (pullingCount <= 0 || builtInPulls != pullsBefore))
            builtInRuns++;   // 0.1.10.8: the built-in transfer ran (see runFluidUpgrades)
    }

    // R27: the observed canner input reservoir is never a source for automation.
    // Work through its separate reservoirs, not the historical combined capability.
    private void transferMeasuredCannerFluids(IFluidPorts canner) {
        if (machine.upgradeStats.getFluidEjectorCount() == 0 && machine.upgradeStats.getFluidPullingCount() == 0) return;
        int start = machine.getUpgradeSlotStart();
        int end = Math.min(start + machine.getUpgradeSlotCount(), machine.itemHandler.getSlots());
        IItemAPI api = machine.getItemAPI();
        for (int slot = start; slot < end; slot++) {
            ItemStack upgrade = machine.itemHandler.getStackInSlot(slot);
            if (upgrade.isEmpty()) continue;
            String type = api.getUpgradeType(upgrade);
            boolean eject = "fluid_ejector".equals(type);
            if (!eject && !"fluid_pulling".equals(type)) continue;
            // 50, 200, 800 mB observed; later quantities require forward validation.
            int budget = 50 << (2 * (Math.min(upgrade.getCount(), 5) - 1));
            Direction selected = api.getUpgradeDirection(upgrade);
            for (Direction face : OBSERVED_TRANSFER_FACES) {
                if (selected != null && selected != face) continue;
                BlockPos neighborPos = pos().relative(face);
                IFluidHandler adjacent = machine.getAdjacentFluidHandler(neighborPos, face.getOpposite());
                if (adjacent == null) continue;
                BlockEntity neighbor = level().getBlockEntity(neighborPos);
                if (neighbor instanceof IFluidPorts other) {
                    // 0.1.10.11: ejecting goes into the neighbour's input port (the left tank of a
                    // canner), pulling takes from its output port. Before, the ports were swapped: a
                    // canner ejecting into the next canner filled that canner's right (output) tank.
                    adjacent = other.fluidPort(eject, face.getOpposite());
                }
                IFluidHandler from = eject ? canner.fluidPort(false, null) : adjacent;
                IFluidHandler to = eject ? adjacent : canner.fluidPort(true, null);
                int moved = (eject ? fluidAutomation.outputBuffer() : fluidAutomation.inputBuffer()).move(from, to, budget);
                if (moved > 0) {
                    fluidPace.moves++;   // 0.1.10.8: fluid upgrade pacing
                    machine.setChanged();
                    if (neighbor != null) neighbor.setChanged();
                }
            }
        }
    }

    void ejectFluids(IFluidHandler own, int upgradeCount) {
        builtInEjects++;
        fluidAutomation.ejectFluids(own, upgradeCount);
    }

    void pullFluids(IFluidHandler own, int upgradeCount) {
        builtInPulls++;
        fluidAutomation.pullFluids(own, upgradeCount);
    }
}
