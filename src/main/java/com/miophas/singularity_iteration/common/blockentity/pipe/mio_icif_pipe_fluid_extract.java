package com.miophas.singularity_iteration.common.blockentity.pipe;

import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.common.block.pipe.mio_icif_block_pipe_water_extract;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.api.energy.EnergyPortPolicy;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.prefab.component.EnergyComponent;
import com.miophas.singularity_iteration.core.prefab.component.EnergyComponentHost;
import com.miophas.singularity_iteration.core.runtime.processing.FluidTransferBuffer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.EmptyFluidHandler;
import org.jetbrains.annotations.Nullable;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;

@SuppressWarnings("null")
public class mio_icif_pipe_fluid_extract extends mio_icif_pipe_fluid implements EnergyComponentHost {

    public static final String PIPE_TYPE = "fluid_extract";

    private Direction extractFacing = Direction.NORTH;


    public static final int BASE_TRANSFER_RATE = 10;
    public static final int MAX_TRANSFER_RATE = Integer.MAX_VALUE;

    public static final double EU_PER_MB = 0.168;
    public static final long ENERGY_CAPACITY = 64;
    public static final long MAX_RECEIVE = 32;

    private final EnergyComponent energy = new EnergyComponent(this, ENERGY_CAPACITY, MAX_RECEIVE, 0,
            CableTier.LV, EnergyPortPolicy::consumer);
    private int currentTransferRate = BASE_TRANSFER_RATE;
    private final FluidTransferBuffer inputTransfer = new FluidTransferBuffer(this::markSaved);
    private final FluidTransferBuffer outputTransfer = new FluidTransferBuffer(this::markSaved);
    private long retryAfter;
    private boolean transferring;

    public mio_icif_pipe_fluid_extract(BlockPos pos, BlockState state) {
        this(null, pos, state);
    }

    public mio_icif_pipe_fluid_extract(@Nullable BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type != null ? type : mio_icif_block_entities.PIPE_WATER_EXTRACT_ENTITY_TYPE.get(), pos, state);
    }


    @Override public EnergyComponent energyComponent() { return energy; }
    @Override public void setLevel(Level level) { super.setLevel(level); energy.setLevel(level); }
    @Override public void onLoad() { super.onLoad(); energy.onLoad(); }
    @Override public void setRemoved() { energy.setRemoved(); super.setRemoved(); }
    @Override public void clearRemoved() { super.clearRemoved(); energy.clearRemoved(); }
    @Override public void onChunkUnloaded() { energy.onChunkUnloaded(); super.onChunkUnloaded(); }

    @Override
    protected void doTransfer() {
        if (!liveOwner() || transferring) return;
        if (level.getGameTime() < retryAfter || inputTransfer.isBlocked() || outputTransfer.isBlocked()) return;

        syncFacingFromBlockState(getBlockState());
        transferring = true;
        try {
            updatePowerState();
            extractFromBack();
            if (!liveOwner()) return;
            outputToFront();
        } catch (RuntimeException failure) {
            // A recipient may commit before throwing. The transfer buffer keeps the
            // uncertain call durable and blocked; never refund or replay it here.
            deferRetryAfterFailure();
        } finally {
            transferring = false;
        }

        if (!liveOwner()) return;
        syncVisual();
    }

    private void deferRetryAfterFailure() {
        if (level instanceof ServerLevel server
                && !isRemoved() && server.getServer().isSameThread()) {
            retryAfter = server.getGameTime() + 20;
        }
    }


    private void updatePowerState() {
        long availableEnergy = Math.min(energy.stored(), ENERGY_CAPACITY);
        int speedBoost = (int) (availableEnergy / EU_PER_MB);
        currentTransferRate = Math.min(BASE_TRANSFER_RATE + speedBoost, MAX_TRANSFER_RATE);
        if (availableEnergy > 0) {
            // Rounding the boost's cost down leaves one EU powering a permanent boost.
            energy.consume(availableEnergy, false);
        }
    }


    public int getCurrentTransferRate() {
        return currentTransferRate;
    }

    public FluidStack getPendingInputFluid() { return inputTransfer.pending(); }
    public FluidStack getPendingOutputFluid() { return outputTransfer.pending(); }


    private void extractFromBack() {
        if (bufferFluid.getAmount() >= FLUID_CAPACITY) return;
        // Already extracted fluid remains ours even if its source is removed.
        BoundFluidHandler bound = inputTransfer.pending().isEmpty()
                ? getAdjacentHandler(getExtractFacing())
                : new BoundFluidHandler(EmptyFluidHandler.INSTANCE, this::liveOwner);
        if (bound == null) return;
        inputTransfer.move(bound.handler(), getFluidHandlerCapability(null),
                Math.min(FLUID_CAPACITY - bufferFluid.getAmount(), currentTransferRate), bound.current());
    }


    private void outputToFront() {
        if (bufferFluid.isEmpty() && outputTransfer.pending().isEmpty()) return;
        BoundFluidHandler bound = getAdjacentHandler(getExtractFacing().getOpposite());
        if (bound == null) return;
        outputTransfer.move(getFluidHandlerCapability(null), bound.handler(), currentTransferRate, bound.current());
    }

    @Nullable
    private BoundFluidHandler getAdjacentHandler(Direction direction) {
        if (level == null || isDirectionBlocked(direction) || !liveOwner()) return null;
        BlockPos adjacentPos = worldPosition.relative(direction);
        var server = (ServerLevel) level;
        var chunk = server.getChunkSource().getChunkNow(adjacentPos.getX() >> 4, adjacentPos.getZ() >> 4);
        if (chunk == null) return null;
        BlockEntity adjacentEntity = chunk.getBlockEntity(adjacentPos,
                LevelChunk.EntityCreationType.CHECK);
        if (adjacentEntity instanceof mio_icif_pipe_fluid_extract) return null;
        var adjacentState = chunk.getBlockState(adjacentPos);
        IFluidHandler handler = neighbourFluid(direction);
        if (handler == null || !liveOwner()) return null;
        BooleanSupplier current = () -> {
            if (!liveOwner() || isDirectionBlocked(direction)) return false;
            var now = server.getChunkSource().getChunkNow(adjacentPos.getX() >> 4, adjacentPos.getZ() >> 4);
            return now == chunk && now.getBlockState(adjacentPos) == adjacentState
                    && now.getBlockEntity(adjacentPos,
                        LevelChunk.EntityCreationType.CHECK) == adjacentEntity;
        };
        return new BoundFluidHandler(handler, current);
    }

    private record BoundFluidHandler(IFluidHandler handler, BooleanSupplier current) { }

    @Override
    protected boolean canConnectTo(BlockPos pos, Direction direction) {
        Direction extractDir = getExtractFacing();
        Direction outputDir = extractDir.getOpposite();

        if (direction != extractDir && direction != outputDir) {
            return false;
        }

        if (level == null) return false;

        BlockEntity adjacentEntity = level.getBlockEntity(pos);

        if (direction == extractDir) {
            if (adjacentEntity instanceof mio_icif_pipe_fluid_extract) {
                return false;
            }
            IFluidHandler handler = level.getCapability(
                Capabilities.FluidHandler.BLOCK, pos, direction.getOpposite()
            );
            return handler != null || adjacentEntity instanceof mio_icif_pipe_fluid;
        }

        if (direction == outputDir) {
            if (adjacentEntity instanceof mio_icif_pipe_fluid_extract) {
                return false;
            }
            IFluidHandler handler = level.getCapability(
                Capabilities.FluidHandler.BLOCK, pos, direction.getOpposite()
            );
            return handler != null || adjacentEntity instanceof mio_icif_pipe_fluid;
        }

        return false;
    }

    public Direction getExtractFacing() {
        return extractFacing;
    }

    public void setExtractFacing(Direction facing) {
        this.extractFacing = facing;
        setChanged();
    }

    @Override
    public String getPipeTypeString() {
        return PIPE_TYPE;
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        extractFacing = s.io("extract_facing", extractFacing);
        currentTransferRate = s.io("current_transfer_rate", currentTransferRate);
        s.part("scex_extract_transfer", () -> inputTransfer.save(s.registries()), t -> inputTransfer.load(s.registries(), t), StateIO.PLACE);
        s.part("scex_output_transfer", () -> outputTransfer.save(s.registries()), t -> outputTransfer.load(s.registries(), t), StateIO.PLACE);
        s.beside(energy::save, t -> energy.load(energyOf(t, ENERGY_CAPACITY)));
        s.off(StateIO.PLACE, "scex_fe_uncertain_output");
        if (s.loading()) {
            retryAfter = 0;
            // a damaged save must not make a negative request or overflow a transfer before the next tick
            currentTransferRate = Math.clamp(currentTransferRate, BASE_TRANSFER_RATE, MAX_TRANSFER_RATE);
            needsUpdate = true;
        }
    }

    public void syncFacingFromBlockState(BlockState state) {
        if (state.hasProperty(mio_icif_block_pipe_water_extract.FACING)) {
            Direction facing = state.getValue(mio_icif_block_pipe_water_extract.FACING);
            Direction expectedExtract = facing.getOpposite();
            if (this.extractFacing != expectedExtract) {
                this.extractFacing = expectedExtract;
                this.needsUpdate = true;
                setChanged();
            }
        }
    }

    /** The energy of each tick sets the rate. */
    @Override
    protected void specs(SpecSheet out) {
        out.voltage("spec.mio_icif.voltage_in", energy.tier());
        super.specs(out);
        out.main("spec.mio_icif.transfer", BASE_TRANSFER_RATE + (int) (MAX_RECEIVE / EU_PER_MB), SpecSheet.Unit.MILLIBUCKETS_PER_TICK, SpecSheet.Sense.UP_TO);
        out.main("spec.mio_icif.use", MAX_RECEIVE, SpecSheet.Unit.EU_PER_TICK, SpecSheet.Sense.UP_TO);
        out.detail("spec.mio_icif.transfer_idle", BASE_TRANSFER_RATE, SpecSheet.Unit.MILLIBUCKETS_PER_TICK);
        out.detail("spec.mio_icif.storage", energy.capacity(), SpecSheet.Unit.EU);
    }
}

