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
import com.miophas.singularity_iteration.core.runtime.processing.ItemMoves;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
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
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import org.jetbrains.annotations.Nullable;

/**
 * The ejector, pulling, fluid ejector and fluid pulling upgrades of a processing machine: what they move, between which
 * faces, and when they run again. {@link AbstractProcessingMachineBlockEntity} keeps a protected method for each step, and
 * this class calls every step through it, so a machine that overrides one step keeps the others.
 *
 * <p>0.1.11.437: one way to move items ({@link ItemMoves}) for every machine; a neighbour that says itself that it changed is
 * not told a second time, the others once a tick; a face that has nothing for an empty input slot is left alone for a while.
 *
 * <p>0.1.10.6, no items back and forth: a furnace that pulled dust from a macerator and ejected its ingots back into it fed
 * the macerator, which made dust again, forever. An ejector without a direction tries storage neighbours first (chests,
 * barrels, crates, the tag mio_icif:automation/storage), other blocks next and processing machines last (an SI machine, a
 * vanilla furnace or brewing stand, the tag mio_icif:automation/processor). Nothing goes into a machine that this one pulled
 * from in the last {@link AbstractProcessingMachineBlockEntity#PING_PONG_TICKS} ticks or whose own ejector reaches this one,
 * and nothing is pulled from a machine that this one ejected into. Storage is never restricted, so ore from a chest and
 * ingots into the same chest work.
 */
final class MachineAutomation {
    private final AbstractProcessingMachineBlockEntity machine;
    private static final Direction[] FACES = Direction.values();
    private static final List<Direction> ALL_DIRECTIONS = List.of(FACES);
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

    private Level level() { return machine.getLevel(); }
    private BlockPos pos() { return machine.getBlockPos(); }

    /** The machine's inventory changed: both kinds run at the next tick. */
    void wake() {
        itemPace.wake();
        fluidPace.wake();
    }

    /** A machine with its own item transfer moved something. */
    void noteMove() { itemPace.moves++; }

    /** After the inventory: items on their way in a save from before 0.1.11.437 go to the slots that they belong to. */
    void state(StateIO s) {
        if (s.loading()) {
            pending(s, "scex_item_output_pending", machine.getOutputSlots());
            pending(s, "scex_item_input_pending", machine.getInputSlots());
        }
        s.off(StateIO.PLACE, "scex_item_output_pending", "scex_item_input_pending");
        fluidAutomation.state(s);
    }

    private void pending(StateIO s, String key, int[] slots) {
        if (s.has(key) && slots.length > 0)
            machine.itemHandler.keep(slots[0], ItemStack.parseOptional(s.registries(), s.tag().getCompound(key).getCompound("pending")));
    }

    /**
     * The handlers beside the machine, one entry per face; NeoForge drops an entry when the neighbour changes. Only block
     * entities are targets, not blocks that offer a handler without one.
     */
    final class Neighbours<H> {
        private final BlockCapability<H, Direction> kind;
        private final Neighbour<H>[] faces;

        @SuppressWarnings("unchecked")
        private Neighbours(BlockCapability<H, Direction> kind) {
            this.kind = kind;
            this.faces = new Neighbour[FACES.length];
        }

        /** The handler at {@code at}, on its face {@code side}. */
        @Nullable H at(BlockPos at, @Nullable Direction side) {
            if (side != null && level() instanceof ServerLevel && at.equals(beside(side.getOpposite())))
                return neighbour(side.getOpposite()).handler();
            if (level() == null || !level().getChunkSource().hasChunk(at.getX() >> 4, at.getZ() >> 4)) return null;
            H found = level().getCapability(kind, at, side);
            return found != null && level().getBlockEntity(at) != null ? found : null;
        }

        /** Server only. */
        private Neighbour<H> neighbour(Direction face) {
            Neighbour<H> entry = faces[face.ordinal()];
            if (entry == null || entry.level != level())
                faces[face.ordinal()] = entry = new Neighbour<>((ServerLevel) level(), beside(face), kind, face.getOpposite());
            return entry;
        }
    }

    /** One neighbour: its handler and its place in the order, until it changes and for at most {@link #RECHECK} ticks. */
    private final class Neighbour<H> {
        /** Ticks an answer is kept at most: a block tag can change on a reload, a provider its mind. */
        private static final int RECHECK = 200;
        private final ServerLevel level;
        private final BlockPos at;
        private final BlockCapabilityCache<H, Direction> cache;
        private boolean known;
        private @Nullable H handler;
        private int kind = -1;
        private long askedAt;

        private Neighbour(ServerLevel level, BlockPos at, BlockCapability<H, Direction> kind, Direction side) {
            this.level = level;
            this.at = at;
            this.cache = BlockCapabilityCache.create(kind, level, at, side, () -> !machine.isRemoved(), this::forget);
        }

        private void forget() {
            known = false;
            handler = null;
            kind = -1;
        }

        private void check() {
            long now = level.getGameTime();
            if (now - askedAt >= RECHECK || now < askedAt) forget();
            if (known) return;
            H found = cache.getCapability();   // also starts the reports of a change
            handler = found != null && level.getBlockEntity(at) != null ? found : null;
            known = true;
            askedAt = now;
        }

        @Nullable H handler() { check(); return handler; }

        int kind() {
            check();
            return kind >= 0 ? kind : (kind = lookUpKind(level, at));
        }
    }

    private final BlockPos[] beside = new BlockPos[FACES.length];

    /** The position on {@code face}; a block entity never moves. */
    private BlockPos beside(Direction face) {
        BlockPos at = beside[face.ordinal()];
        return at != null ? at : (beside[face.ordinal()] = pos().relative(face));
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
            if (machine.itemHandler.keeps()) machine.itemHandler.settle();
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
        IMachineUpgradeStats stats = machine.upgradeStats;
        int eject = stats.getEjectorCount(), pull = stats.getPullingCount();
        if (eject <= 0 && pull <= 0) return;
        long movesBefore = itemPace.moves;
        if (planned != stats) {
            planned = stats;
            slotSteps = slotSteps();
        }
        if (slotSteps == null) {
            if (eject > 0) machine.ejectItems(eject);
            if (pull > 0) machine.pullItems(pull);
        } else {
            boolean parallel = machine.runsParallel();   // 0.1.11.286: keep up with a parallel machine
            for (Step step : slotSteps) {
                int budget = parallel ? AbstractProcessingMachineBlockEntity.MAX_OPERATIONS_PER_TICK : step.budget;
                // 0.1.10.6: storage neighbours first, processing machines last (observed order within a kind)
                Direction[] faces = step.faces.length == 1 ? step.faces : machine.byTargetPriority(Arrays.asList(step.faces));
                if (step.eject) eject(faces, budget); else pull(faces, budget, true);
            }
        }
        for (Direction face : FACES) {
            if ((untold & 1 << face.ordinal()) == 0) continue;
            BlockEntity neighbour = level().getBlockEntity(beside(face));
            if (neighbour != null) neighbour.setChanged();
        }
        untold = 0;
        itemPace.ran(now, itemPace.moves != movesBefore || machine.itemHandler.keeps());
    }

    private void runFluidUpgrades(long now) {
        if (!AutomationPacing.enabled()
                || machine.upgradeStats.getFluidEjectorCount() == 0 && machine.upgradeStats.getFluidPullingCount() == 0) {
            machine.handleFluidUpgrades();
            return;
        }
        long tanks = fluidSignature();
        if (fluidsPaced && !fluidPace.due(now) && tanks == tanksSeen) return;
        long movesBefore = fluidPace.moves, builtInBefore = builtInRuns, stampBefore = machine.sleep.stamp;
        machine.handleFluidUpgrades();
        fluidsPaced = builtInRuns != builtInBefore;
        tanksSeen = fluidSignature();
        fluidPace.ran(now, !fluidsPaced || fluidPace.moves != movesBefore || tanksSeen != tanks || machine.sleep.stamp != stampBefore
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

    /**
     * What one upgrade slot does. Observed in the normal game, for the four basic processors only: each upgrade slot acts
     * separately, with budgets of 1, 4, 16 and a full stack. Other machines and larger upgrade stacks use ejectItems and
     * pullItems.
     */
    private record Step(boolean eject, int budget, Direction[] faces) {}

    /** The steps of the upgrades {@link #planned}; null for a machine that is not one of the four. */
    private Step @Nullable [] slotSteps;
    private @Nullable IMachineUpgradeStats planned;
    /** Whether the block is one of the four; a block never changes, so it is asked once (null = not yet). */
    private @Nullable Boolean standardProcessor;

    private Step @Nullable [] slotSteps() {
        if (standardProcessor == null)
            standardProcessor = EnergyNodeRegistry.standardProcessor(BuiltInRegistries.BLOCK.getKey(machine.getBlockState().getBlock()));
        if (!standardProcessor) return null;
        IItemAPI api = machine.getItemAPI();
        List<Step> steps = new ArrayList<>(4);
        int start = machine.getUpgradeSlotStart();
        int end = Math.min(start + machine.getUpgradeSlotCount(), machine.itemHandler.getSlots());
        for (int slot = start; slot < end; slot++) {
            ItemStack upgrade = machine.itemHandler.getStackInSlot(slot);
            if (upgrade.isEmpty()) continue;
            if (upgrade.getCount() > 64) return null;
            String type = api.getUpgradeType(upgrade);
            boolean eject = "ejector".equals(type);
            if (!eject && !"pulling".equals(type)) continue;
            int budget = switch (upgrade.getCount()) {
                case 1 -> 1;
                case 2 -> 4;
                case 3 -> 16;
                default -> 64;
            };
            Direction selected = api.getUpgradeDirection(upgrade);
            steps.add(new Step(eject, budget, selected == null ? OBSERVED_TRANSFER_FACES : new Direction[] {selected}));
        }
        return steps.toArray(new Step[0]);
    }

    private static final Direction[] OBSERVED_TRANSFER_FACES = {
        Direction.EAST, Direction.WEST, Direction.SOUTH,
        Direction.NORTH, Direction.UP, Direction.DOWN
    };

    private static final long NEVER = Long.MIN_VALUE / 2;
    private final long[] lastPullFrom = {NEVER, NEVER, NEVER, NEVER, NEVER, NEVER};
    private final long[] lastEjectTo = {NEVER, NEVER, NEVER, NEVER, NEVER, NEVER};

    /** See {@link AbstractProcessingMachineBlockEntity#neighbourKind}. */
    int kind(Direction face) {
        if (level() instanceof ServerLevel) return items.neighbour(face).kind();
        return level() == null ? 1 : lookUpKind(level(), beside(face));
    }

    private static int lookUpKind(Level level, BlockPos pos) {
        if (!level.isLoaded(pos)) return 1;
        BlockEntity be = level.getBlockEntity(pos);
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

    /** {@code faces} by kind, and as given within a kind. */
    Direction[] sorted(Iterable<Direction> faces) {
        List<Direction> sorted = new ArrayList<>(FACES.length);
        int[] kinds = new int[FACES.length];
        for (Direction face : faces) {
            int kind = kinds[face.ordinal()] = machine.neighbourKind(face), at = sorted.size();
            while (at > 0 && kinds[sorted.get(at - 1).ordinal()] > kind) at--;
            sorted.add(at, face);
        }
        return sorted.toArray(new Direction[0]);
    }

    /** Whether an eject or a pull on {@code face} would send items back and forth with a machine. */
    boolean returns(Direction face, boolean eject) {
        if (level() == null || machine.neighbourKind(face) != 2) return false;
        long now = level().getGameTime();
        if (eject) {
            if (now - lastPullFrom[face.ordinal()] < AbstractProcessingMachineBlockEntity.PING_PONG_TICKS) return true;
            // the neighbour's own ejector reaches this machine: what goes in comes straight back
            return level().getBlockEntity(beside(face)) instanceof AbstractProcessingMachineBlockEntity other
                && other.ejectsToward(face.getOpposite());
        }
        return now - lastEjectTo[face.ordinal()] < AbstractProcessingMachineBlockEntity.PING_PONG_TICKS;
    }

    private void noteTransfer(Direction face, boolean eject) {
        itemPace.moves++;   // 0.1.10.7: item automation pacing
        if (level() == null) return;
        (eject ? lastEjectTo : lastPullFrom)[face.ordinal()] = level().getGameTime();
    }

    /** Faces whose neighbour got or gave items and does not say so itself (bits by ordinal). */
    private int untold;
    /** Per input slot and face: game time before which the empty slot does not ask it again, and how often in a row it had nothing. */
    private long[] nothingUntil = {};
    private int[] nothingRuns = {};

    private void moved(Direction face, IItemHandler neighbour, boolean eject) {
        noteTransfer(face, eject);
        // A vanilla container and an SI machine call setChanged() themselves; a second call only repeats the updates of
        // comparators and neighbours. The handler of another mod may not notify its block entity.
        if (neighbour.getClass() != InvWrapper.class && !(neighbour instanceof AbstractProcessingMachineBlockEntity.SidedItemHandler))
            untold |= 1 << face.ordinal();
    }

    private @Nullable IItemHandler neighbour(Direction face) {
        return machine.getAdjacentItemHandler(beside(face), face.getOpposite());
    }

    /** {@code maxPerTick}: items per output slot, neighbour and run. */
    void ejectItems(int maxPerTick) {
        eject(null, maxPerTick);
    }

    /** {@code faces}: in this order; null: those of the upgrades, storage first and processing machines last (0.1.10.6). */
    private void eject(Direction @Nullable [] faces, int budget) {
        for (int slot : machine.getOutputSlots()) {
            if (machine.itemHandler.getStackInSlot(slot).isEmpty()) continue;
            if (faces == null) {   // 0.1.10.7: the order is worked out only when an output slot has something to send
                List<Direction> chosen = machine.upgradeStats.getEjectorDirections();
                faces = machine.byTargetPriority(chosen.isEmpty() ? ALL_DIRECTIONS : chosen);
            }
            for (Direction face : faces) {
                if (machine.pingPong(face, true)) continue;
                IItemHandler target = neighbour(face);
                if (target == null || ItemMoves.push(machine, machine.itemHandler, slot, target, budget) <= 0) continue;
                moved(face, target, true);
                if (machine.itemHandler.getStackInSlot(slot).isEmpty()) break;
            }
        }
    }

    /** {@code maxPerTick}: items per input slot and run. */
    void pullItems(int maxPerTick) {
        List<Direction> chosen = machine.upgradeStats.getPullingDirections();
        pull((chosen.isEmpty() ? ALL_DIRECTIONS : chosen).toArray(new Direction[0]), maxPerTick, false);
    }

    /** {@code eachFace}: the budget is per neighbour, not for all of them together. */
    private void pull(Direction[] faces, int budget, boolean eachFace) {
        long now = level().getGameTime();
        int[] slots = machine.getInputSlots();
        if (nothingUntil.length != slots.length * FACES.length) {
            nothingUntil = new long[slots.length * FACES.length];
            nothingRuns = new int[nothingUntil.length];
        }
        for (int i = 0; i < slots.length; i++) {
            int slot = slots[i], left = budget;
            for (Direction face : faces) {
                ItemStack held = machine.itemHandler.getStackInSlot(slot);
                if (held.getCount() >= Math.min(machine.itemHandler.getSlotLimit(slot), held.getMaxStackSize())) break;
                int side = i * FACES.length + face.ordinal();
                boolean empty = held.isEmpty();
                if (empty && now < nothingUntil[side] || machine.pingPong(face, false)) continue;   // 0.1.10.6
                IItemHandler source = neighbour(face);
                if (source == null) continue;
                int came = ItemMoves.pull(machine, source, machine.itemHandler, slot, left);
                if (came > 0) {
                    moved(face, source, false);
                    nothingRuns[side] = 0;
                    if (!eachFace && (left -= came) <= 0) break;
                } else if (empty && AutomationPacing.enabled()) {
                    // the search asked for a recipe for everything in there: not again in the next ticks
                    nothingUntil[side] = now + AutomationPacing.idleDelay(++nothingRuns[side]);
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
                BlockPos neighborPos = beside(face);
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
