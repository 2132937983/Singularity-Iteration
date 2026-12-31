package com.miophas.singularity_iteration.core.prefab.blockentity;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import com.miophas.singularity_iteration.core.runtime.sync.ClientSyncThrottle;
import net.minecraft.core.Direction;

/**
 * Base for tanks that connect when you stack them vertically.
 *
 * <p>Subclasses supply the capacity and the block entity type.
 * By default the concrete subclass decides the connected group, so tanks of different materials do not join one group.
 * The NBT still uses the {@code FluidTank} key, so old saves load directly.
 *
 * @param <T> the own type, so that {@link #getConnectedTanks()} returns the concrete subtype
 */
@SuppressWarnings("null")
public abstract class AbstractTankBlockEntity<T extends AbstractTankBlockEntity<T>> extends StatefulBlockEntity {

    public final int tankCapacity;

    protected final FluidTank fluidTank;

    protected AbstractTankBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int capacity) {
        super(type, pos, state);
        this.tankCapacity = capacity;
        this.fluidTank = new FluidTank(capacity) {
            @Override
            protected void onContentsChanged() {
                setChanged();
                meter(getFluidAmount());
                // When the contents change on the server, sync them to the client so the HUD can show the fluid
                // Merged to at most one packet per few ticks: a pipe-fed tank, or a multi-tank
                // fill touching every tank in the column, used to send one packet per change.
                if (level != null && !level.isClientSide()) {
                    ClientSyncThrottle
                        .request(AbstractTankBlockEntity.this);
                }
            }
        };
    }

    /** 0.1.11.448: what comes in and goes out, for the sound of the tank. */
    private final FlowMeter filled = new FlowMeter(), drained = new FlowMeter();
    private int metered = -1;

    private void meter(int amount) {
        // The first change after loading has nothing to compare with.
        if (metered >= 0 && level != null && !level.isClientSide()) (amount > metered ? filled : drained).add(level.getGameTime(), Math.abs(amount - metered));
        metered = amount;
    }

    /** Decides if another block entity is in the same connected group. By default it must be the same concrete tank class. */
    protected boolean sameTankGroup(@Nullable BlockEntity other) {
        return other != null && getClass() == other.getClass();
    }

    @SuppressWarnings("unchecked")
    public List<T> getConnectedTanks() {
        List<T> tanks = new ArrayList<>();
        Level level = getLevel();
        if (level == null) {
            tanks.add((T) this);
            return tanks;
        }
        BlockPos checkPos = worldPosition;
        while (true) {
            BlockEntity be = level.getBlockEntity(checkPos.below());
            if (sameTankGroup(be)) {
                checkPos = checkPos.below();
            } else break;
        }
        while (true) {
            BlockEntity be = level.getBlockEntity(checkPos);
            if (sameTankGroup(be)) {
                tanks.add((T) be);
                checkPos = checkPos.above();
            } else break;
        }
        return tanks;
    }

    public int getConnectedTankCount() {
        return getConnectedTanks().size();
    }

    public int getTotalCapacity() {
        return tankCapacity * getConnectedTankCount();
    }

    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.tank", tankCapacity, SpecSheet.Unit.MILLIBUCKETS);
    }

    public int getTotalFluidAmount() {
        int total = 0;
        for (T tank : getConnectedTanks()) {
            total += tank.fluidTank.getFluidAmount();
        }
        return total;
    }

    @Nullable
    public FluidStack getCommonFluid() {
        FluidStack found = null;
        for (T tank : getConnectedTanks()) {
            FluidStack fs = tank.fluidTank.getFluid();
            if (fs.isEmpty()) continue;
            if (found == null) {
                found = fs;
            } else if (fs.getFluid() != found.getFluid()) {
                return null;
            }
        }
        return found;
    }

    public void onBlockPlaced(Level level) {
        if (level.isClientSide()) return;
        balanceTankFluids();
    }

    public void balanceTankFluids() {
        Level level = getLevel();
        if (level == null || level.isClientSide()) return;
        List<T> tanks = getConnectedTanks();
        FluidStack commonFluid = null;
        for (T tank : tanks) {
            FluidStack held = tank.fluidTank.getFluid();
            if (held.isEmpty()) continue;
            if (commonFluid == null) {
                commonFluid = held.copy();
            } else if (held.getFluid() != commonFluid.getFluid()) {
                return;
            }
        }
        if (commonFluid == null) return;
        for (int i = 0; i < tanks.size() - 1; i++) {
            T current = tanks.get(i);
            T next = tanks.get(i + 1);
            int currentAmount = current.fluidTank.getFluidAmount();
            int nextAmount = next.fluidTank.getFluidAmount();
            if (nextAmount > 0 && currentAmount < tankCapacity) {
                int toMove = Math.min(nextAmount, tankCapacity - currentAmount);
                if (toMove > 0) {
                    current.fluidTank.fill(next.fluidTank.drain(toMove, IFluidHandler.FluidAction.EXECUTE),
                        IFluidHandler.FluidAction.EXECUTE);
                }
            }
        }
    }

    public FluidTank getFluidTank() {
        return fluidTank;
    }

    public IFluidHandler getMultiTankHandler() {
        return new MultiTankHandler();
    }

    public IFluidHandler getFluidHandlerCapability(@Nullable Direction side) {
        return getMultiTankHandler();
    }

    private final class MultiTankHandler implements IFluidHandler {
        private List<T> tanks;

        private List<T> resolveTanks() {
            if (tanks == null) {
                tanks = getConnectedTanks();
            }
            return tanks;
        }

        @Override
        public int getTanks() { return 1; }

        @Override
        public FluidStack getFluidInTank(int tank) {
            FluidStack common = getCommonFluid();
            if (common == null) return FluidStack.EMPTY;
            return common.copyWithAmount(getTotalFluidAmount());
        }

        @Override
        public int getTankCapacity(int tank) { return getTotalCapacity(); }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) { return true; }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource == null || resource.isEmpty()) return 0;
            for (T t : resolveTanks()) {
                FluidStack current = t.fluidTank.getFluid();
                if (!current.isEmpty() && current.getFluid() != resource.getFluid()) {
                    return 0;
                }
            }
            FluidStack toFill = resource.copy();
            int totalFilled = 0;
            for (T t : resolveTanks()) {
                int filled = t.fluidTank.fill(toFill, action);
                if (filled > 0) {
                    toFill.shrink(filled);
                    totalFilled += filled;
                    if (toFill.isEmpty()) break;
                }
            }
            return totalFilled;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource == null || resource.isEmpty()) return FluidStack.EMPTY;
            List<T> reversed = new ArrayList<>(resolveTanks());
            Collections.reverse(reversed);
            FluidStack totalDrained = null;
            int remaining = resource.getAmount();
            for (T t : reversed) {
                if (remaining <= 0) break;
                FluidStack toDrain = resource.copyWithAmount(remaining);
                FluidStack drained = t.fluidTank.drain(toDrain, action);
                if (!drained.isEmpty()) {
                    if (totalDrained == null) {
                        totalDrained = drained.copy();
                        totalDrained.setAmount(0);
                    }
                    totalDrained.grow(drained.getAmount());
                    remaining -= drained.getAmount();
                }
            }
            return totalDrained != null ? totalDrained : FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            if (maxDrain <= 0) return FluidStack.EMPTY;
            List<T> reversed = new ArrayList<>(resolveTanks());
            Collections.reverse(reversed);
            FluidStack totalDrained = null;
            int remaining = maxDrain;
            for (T t : reversed) {
                if (remaining <= 0) break;
                FluidStack drained = t.fluidTank.drain(remaining, action);
                if (!drained.isEmpty()) {
                    if (totalDrained == null) {
                        totalDrained = drained.copy();
                        totalDrained.setAmount(0);
                    }
                    totalDrained.grow(drained.getAmount());
                    remaining -= drained.getAmount();
                }
            }
            return totalDrained != null ? totalDrained : FluidStack.EMPTY;
        }
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        s.tank("FluidTank", fluidTank, StateIO.SYNC);
    }

    // ==================== Client sync ====================

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** 0.1.11.448: filling (0) or draining (1); 200 mB a tick is a full stream. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        long now = level == null ? 0 : level.getGameTime();
        double in = filled.perTick(now), away = drained.perTick(now);
        out.running(in + away > 0).variant(in >= away ? 0 : 1).flow(Math.ceil(Math.min(1, Math.max(in, away) / 200) * 6) / 6);
    }
}
