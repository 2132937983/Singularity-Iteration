package com.miophas.singularity_iteration.core.runtime.energy;

import com.miophas.singularity_iteration.core.api.energy.IEnergyStorageAccess;
import com.miophas.singularity_iteration.core.prefab.component.EnergyComponentHost;
import com.miophas.singularity_iteration.core.api.energy.tile.IExplosionPowerOverride;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.api.energy.storage.IEUEnergyStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyTally;
import com.miophas.singularity_iteration.core.runtime.energy.engine.NetworkCell;
import com.miophas.singularity_iteration.core.api.advancement.MioAchievements;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleConsumer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings("null")
public class CustomEUEnergyStorage implements IEUEnergyStorage, IEnergyStorageAccess {

    protected long energy;
    protected long capacity;
    protected long maxReceive;
    protected long maxExtract;
    protected final CableTier cableTier;

    protected BlockPos pos;
    protected Level level;
    
    protected long powerOutput = 0;
    protected boolean isPowerSource = false;
    protected boolean outputEnabled = true; // Redstone-controlled output switch.

    // Independent-network ownership is explicit and fixed by the containing
    // block's development policy before its saved balance is read.
    private boolean scexNetworkControlled;
    private final CustomEUEnergyStorage scexViewedStorage;
    private NetworkCell scexCell;
    /** 0.1.11.399: the last quote, given again while nothing in it changed. */
    private NetworkQuote scexQuote;
    /** 0.1.11.399: the last network commit that listed this storage (finds one listed twice). */
    private Object scexTransaction;
    private long scexFraction;
    private final InternalPaymentLedger scexPayments = new InternalPaymentLedger();

    /**
     * Pay from this storage before invoking an effect with foreign callbacks.
     * Both network modes use the same balance. The caller must settle the token
     * in the same synchronous server-thread operation, including exceptional paths.
     */
    public final InternalPayment scexReserveInternal(long amount) {
        scexRequireOwnedStorage();
        if (amount <= 0) throw new IllegalArgumentException("Payment must be positive");
        if (!(level instanceof ServerLevel world) || pos == null) return null;
        if (!world.getServer().isSameThread()) throw new IllegalStateException("Payment requires server thread");
        var chunk = world.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null || !world.shouldTickBlocksAt(ChunkPos.asLong(pos))) return null;
        var tile = chunk.getBlockEntity(pos, LevelChunk.EntityCreationType.CHECK);
        boolean owns = tile instanceof AbstractEnergyBlockEntity machine
            && machine.getEnergyStorageInternal() == this
            || tile instanceof EnergyComponentHost host && host.energyComponent().internalStorage() == this
            || tile instanceof DemandEnergySource demand && demand.ownedEnergy() == this;
        if (!owns || tile.isRemoved()) return null;
        var ticket = scexPayments.reserve(energy, amount);
        if (ticket == null) return null;
        scexSetWholePreservingFraction(energy - amount);
        return new InternalPayment(this, ticket, world);
    }

    public static final class InternalPayment {
        private final CustomEUEnergyStorage storage;
        private final InternalPaymentLedger.Ticket ticket;
        private final ServerLevel world;
        private InternalPayment(CustomEUEnergyStorage storage, InternalPaymentLedger.Ticket ticket, ServerLevel world) {
            this.storage = storage; this.ticket = ticket; this.world = world;
        }
        public long amount() { return ticket.amount(); }
        public boolean isPending() { return ticket.isPending(); }
        public boolean commit() {
            checkThread();
            if (!ticket.commit()) return false;
            storage.spent(ticket.amount());
            return true;
        }
        public boolean cancel() {
            checkThread();
            if (!ticket.isPending()) return false;
            long restored = Math.addExact(storage.energy, ticket.amount());
            if (!ticket.cancel()) return false;
            // Restore only this escrow, preserving every callback credit/debit and fraction.
            // Capacity shrink never deletes already owned EU, as with setCapacity itself.
            storage.scexSetWholePreservingFraction(restored);
            return true;
        }
        private void checkThread() {
            if (!world.getServer().isSameThread()) throw new IllegalStateException("Payment requires original server thread");
        }
    }

    private void scexRequireNoPayment(String operation) {
        scexRequireOwnedStorage();
        if (scexPayments.reserved() != 0) throw new IllegalStateException(operation + " during pending internal payment");
    }
    private void scexRequireOwnedStorage() {
        if (scexViewedStorage != null) throw new UnsupportedOperationException("Capability views cannot mutate owned network state");
    }
    public final boolean scexNetworkControlled() {
        return scexViewedStorage == null ? scexNetworkControlled : scexViewedStorage.scexNetworkControlled();
    }
    public final void scexSetNetworkControlled(boolean controlled) {
        if (controlled == scexNetworkControlled) return;
        scexRequireNoPayment("Ownership change");
        if (scexCell != null) { scexCell.retire(); scexCell = null; }
        scexNetworkControlled = controlled;
    }

    /** Retire the independent-network identity when its owning block entity leaves the world. */
    public final void scexRetireNetworkCell() {
        scexRequireNoPayment("Network cell retirement");
        if (scexCell != null) {
            scexCell.retire();
            scexCell = null;
        }
    }

    public record NetworkQuote(Level ownerLevel, BlockPos ownerPosition, long amount, long capacity, long maxReceive, long maxExtract,
                               long output, boolean source, boolean outputEnabled, NetworkCell.Quote cell) {
        public EnergyAmount exactAmount() { return cell == null ? EnergyAmount.of(amount) : cell.exactAmount(); }
    }
    public record NetworkWrite(CustomEUEnergyStorage storage, NetworkQuote expected, EnergyAmount next) {
        public NetworkWrite(CustomEUEnergyStorage storage, NetworkQuote expected, long nextAmount) {
            this(storage, expected, new EnergyAmount(nextAmount, expected.exactAmount().fraction()));
        }
    }

    public final NetworkQuote scexNetworkQuote() {
        scexRequireOwnedStorage();
        NetworkCell.Quote cellQuote = null;
        if (scexNetworkControlled) {
            if (!(level instanceof ServerLevel world) || !world.getServer().isSameThread())
                throw new IllegalStateException("Controlled quote requires server thread");
            if (scexCell == null) scexCell = new NetworkCell(scexExactAmount());
            cellQuote = scexCell.quote();
            if (cellQuote.amount() != energy || cellQuote.fraction() != scexFraction) throw new IllegalStateException("Independent balance mirror diverged");
        }
        long room = getCapacity();
        var last = scexQuote;
        if (last != null && last.cell == cellQuote && last.amount == energy && last.capacity == room && last.maxReceive == maxReceive
                && last.maxExtract == maxExtract && last.output == powerOutput && last.source == isPowerSource && last.outputEnabled == outputEnabled
                && last.ownerLevel == level && Objects.equals(last.ownerPosition, pos)) return last;
        return scexQuote = new NetworkQuote(level, pos == null ? null : pos.immutable(), energy, room, maxReceive, maxExtract, powerOutput, isPowerSource, outputEnabled, cellQuote);
    }

    /**
     * An independently authored, all-or-nothing main-thread balance commit.
     * Validation and conservation precede every write. The mutation loop only
     * assigns primitive fields; dirty marking follows the complete commit.
     * No old grid/API method is invoked and nominal capacity is not a clamp.
     */
    public static boolean scexCommitNetwork(List<NetworkWrite> requested,
                                            long dissipated, BooleanSupplier current) {
        return scexCommitNetwork(requested, List.of(), dissipated, current);
    }

    /**
     * Join independently owned endpoint cells to the same numeric transaction.
     * Their platform identity and policy snapshots must be covered by current;
     * NetworkCell additionally enforces thread ownership and revision validity.
     * No extra cell is wrapped through a legacy energy interface or setter.
     */
    public static boolean scexCommitNetwork(List<NetworkWrite> requested,
                                            List<NetworkCell.Write> additional,
                                            long dissipated, BooleanSupplier current) {
        return scexCommitNetwork(requested, additional, EnergyAmount.of(dissipated), current);
    }
    public static boolean scexCommitNetwork(List<NetworkWrite> requested,
                                            List<NetworkCell.Write> additional,
                                            EnergyAmount dissipated, BooleanSupplier current) {
        var writes = List.copyOf(requested);
        var extraWrites = List.copyOf(additional);
        var transaction = new Object();
        var balance = new EnergyTally().add(dissipated);
        for (var write : writes) {
            var storage = Objects.requireNonNull(write.storage());
            if (storage.scexTransaction == transaction) throw new IllegalArgumentException("Duplicate storage");
            storage.scexTransaction = transaction;
            if (storage.pos == null || !(storage.level instanceof ServerLevel serverLevel) || !serverLevel.getServer().isSameThread())
                throw new IllegalStateException("Network commit requires a server-owned storage");
            balance.add(write.next()).subtract(write.expected().exactAmount());
        }
        for (var write : extraWrites) balance.add(write.next()).subtract(write.expected().exactAmount());
        if (!balance.isZero()) throw new IllegalArgumentException("Nonconserving network commit");
        if (!current.getAsBoolean()) return false;
        // 0.1.11.438: the storages of one chunk mostly come one after the other: the chunk is looked up once for them
        LevelChunk chunk = null;
        for (var write : writes) {
            if (!write.storage().scexNetworkControlled || write.storage().scexPayments.reserved() != 0
                    || !write.storage().scexNetworkQuote().equals(write.expected())) return false;
            var storage = write.storage(); var world = (ServerLevel) storage.level;
            if (!holds(chunk, storage)) {
                chunk = world.getChunkSource().getChunkNow(storage.pos.getX() >> 4, storage.pos.getZ() >> 4);
                if (chunk == null || !world.shouldTickBlocksAt(ChunkPos.asLong(storage.pos))) return false;
            }
            var tile = chunk.getBlockEntity(storage.pos, LevelChunk.EntityCreationType.CHECK);
            boolean owns = tile instanceof AbstractEnergyBlockEntity machine
                && machine.getEnergyStorageInternal() == storage
                || tile instanceof EnergyComponentHost host && host.energyComponent().internalStorage() == storage
                || tile instanceof DemandEnergySource demand && demand.ownedEnergy() == storage;
            if (!owns || tile.isRemoved()) return false;
        }
        var cellWrites = new ArrayList<NetworkCell.Write>(writes.size() + extraWrites.size());
        for (var write : writes) cellWrites.add(new NetworkCell.Write(write.expected().cell(), write.next()));
        cellWrites.addAll(extraWrites);
        if (!NetworkCell.commit(cellWrites, dissipated, () -> true)) return false;
        // Mirror the completed owned-state transaction without invoking setters
        // or callbacks; existing save and local machine readers still use energy.
        for (var write : writes) {
            var flow = write.storage().flow;
            if (flow != null) flow.moved(write.storage().level.getGameTime(), difference(write.next(), write.expected().exactAmount()));
        }
        for (var write : writes) { write.storage().energy = write.next().whole(); write.storage().scexFraction = write.next().fraction(); }
        for (var write : writes) {
            var storage = write.storage();
            if (write.next().equals(write.expected().exactAmount())) continue;
            if (!holds(chunk, storage))
                chunk = ((ServerLevel) storage.level).getChunkSource().getChunkNow(storage.pos.getX() >> 4, storage.pos.getZ() >> 4);
            if (chunk != null) chunk.setUnsaved(true);
        }
        return true;
    }

    /** 0.1.11.455: what this source makes, gives and takes; null for a store that only feeds its own machine. */
    private EnergyFlow flow;
    public final EnergyFlow scexFlow() { return flow; }
    /** Starts the meter of a source or a storage block. */
    public final void scexMetered() { if (flow == null) flow = new EnergyFlow(); }
    /** 0.1.11.455: hears every EU that the owner of this store spends, whichever way it pays: the meter of a machine; null for nobody. */
    @Nullable private DoubleConsumer spending;
    public final void scexOnSpent(DoubleConsumer meter) { spending = meter; }
    private void spent(double eu) { if (spending != null && eu > 0) spending.accept(eu); }
    private void made(double eu) { if (flow != null && level != null) flow.made(level.getGameTime(), eu, powerOutput); }

    private static boolean holds(LevelChunk chunk, CustomEUEnergyStorage storage) {
        return chunk != null && chunk.getLevel() == storage.level
            && chunk.getPos().x == storage.pos.getX() >> 4 && chunk.getPos().z == storage.pos.getZ() >> 4;
    }

    public CustomEUEnergyStorage(long capacity, long maxReceive, long maxExtract, CableTier cableTier) {
        this.capacity = capacity;
        this.maxReceive = maxReceive;
        this.maxExtract = maxExtract;
        this.cableTier = cableTier;
        this.energy = 0;
        this.scexViewedStorage = null;
    }

    /** ABI-compatible capability shell: reads an existing balance but never owns one. */
    protected CustomEUEnergyStorage(CustomEUEnergyStorage viewedStorage) {
        this.scexViewedStorage = Objects.requireNonNull(viewedStorage);
        this.cableTier = viewedStorage.getCableTier();
    }

    public CustomEUEnergyStorage(long capacity, long maxTransfer, CableTier cableTier) {
        this(capacity, maxTransfer, maxTransfer, cableTier);
    }

    // Explicitly override to resolve duplicate default method conflict between IEnergyStorageAccess and ILongEnergyStorage
    @Override
    public int getEnergyStored() {
        return (int) Math.min(energy, Integer.MAX_VALUE);
    }

    @Override
    public int getMaxEnergyStored() {
        return (int) Math.min(getCapacity(), Integer.MAX_VALUE);
    }

    /** 0.1.11.471: {@code next - before} without the error of two rounded balances (128 EU at 10^18 EU). */
    private static double difference(EnergyAmount next, EnergyAmount before) {
        return next.compareTo(before) >= 0 ? next.subtract(before).toDouble() : -before.subtract(next).toDouble();
    }

    public void setBlockContext(Level level, BlockPos pos) {
        if (this.level != level || !Objects.equals(this.pos, pos)) scexRequireNoPayment("Owner context change");
        this.level = level;
        this.pos = pos;
    }

    public void setAsPowerSource(long powerOutput) {
        scexMetered();
        this.isPowerSource = true;
        this.powerOutput = powerOutput;
    }

    public long getPowerOutput() {
        return isPowerSource ? powerOutput : 0;
    }

    public boolean isPowerSource() {
        return isPowerSource;
    }
    
    /**
     * Sets if the energy output is enabled (redstone control).
     * @param enabled true = output is allowed, false = output is not allowed
     */
    public void setOutputEnabled(boolean enabled) {
        this.outputEnabled = enabled;
    }
    
    /**
     * Checks if the energy output is enabled.
     */
    public boolean isOutputEnabled() {
        return this.outputEnabled;
    }

    public long getPowerRating() {
        return cableTier.getPowerRating();
    }

    public long extractPowerForConsumer(long amount, boolean simulate) {
        if (!isPowerSource) {
            return 0;
        }
        return extract(amount, simulate);
    }

    public boolean isOverloaded(long gridPower) {
        return gridPower > getPowerRating();
    }

    public void triggerOverloadExplosion() {
        if (level == null || pos == null) {
            return;
        }

        if (!level.isClientSide) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof IExplosionPowerOverride override && !override.shouldExplode()) {
                return;
            }

            float explosionPower = calculateExplosionPower();
            if (be instanceof IExplosionPowerOverride override) {
                explosionPower = override.getExplosionPower(cableTier.getTierIndex(), explosionPower);
            }

            if (explosionPower > 0.0F) {
                level.explode(
                    null,
                    pos.getX() + 0.5,
                    pos.getY() + 0.5,
                    pos.getZ() + 0.5,
                    explosionPower,
                    Level.ExplosionInteraction.BLOCK
                );
            }

            level.removeBlock(pos, false);
            MioAchievements
                .at(level, pos, "industrial_accident", "machine_exploded");
        }
    }

    protected float calculateExplosionPower() {
        return (float) Math.min(cableTier.powerRating / 1024.0D, 2.0D + cableTier.tierIndex * 0.5D);
    }

    /**
     * Checks if a block that implements {@link IExplosionPowerOverride} must explode.
     * If the block does not implement that interface, this method returns true.
     */
    public static boolean shouldTileExplode(BlockEntity tile) {
        return !(tile instanceof IExplosionPowerOverride override) || override.shouldExplode();
    }

    /**
     * Gets the actual explosion power of a block that implements {@link IExplosionPowerOverride}.
     * If the block does not implement that interface, this method returns basePower.
     */
    public static float resolveTileExplosionPower(BlockEntity tile, int tier, float basePower) {
        if (tile instanceof IExplosionPowerOverride override) {
            return override.getExplosionPower(tier, basePower);
        }
        return basePower;
    }

    @Override
    public boolean canConnect(CableTier cableTier) {
        return cableTier.powerRating <= this.cableTier.powerRating;
    }

    @Override
    public long receive(long maxReceive, boolean simulate) {
        if (maxReceive <= 0) return 0;
        long energyReceived = Math.min(scexWholeRoom(), Math.min(this.maxReceive, maxReceive));
        if (!simulate) {
            scexSetWholePreservingFraction(energy + energyReceived);
        }
        return energyReceived;
    }

    @Override
    public long extract(long maxExtract, boolean simulate) {
        if (maxExtract <= 0) return 0;
        // If the output is disabled (redstone control), energy extraction is not allowed.
        if (!this.outputEnabled) {
            return 0;
        }
        long energyExtracted = Math.min(energy, Math.min(this.maxExtract, maxExtract));
        if (!simulate) {
            scexSetWholePreservingFraction(energy - energyExtracted);
        }
        return energyExtracted;
    }

    @Override
    public long getAmount() {
        return energy;
    }

    @Override
    public long getCapacity() {
        // Escrow still occupies capacity; reentrant input cannot steal its refund room.
        return scexPayments.availableCapacity(capacity);
    }

    @Override
    public void setStored(long amount) {
        setEnergy(amount);
    }

    @Override
    public boolean canExtract() {
        return maxExtract > 0;
    }

    @Override
    public boolean canReceive() {
        return maxReceive > 0;
    }

    public void setEnergy(long energy) {
        scexRequireNoPayment("Absolute balance replacement");
        long updated = Math.max(0, scexNetworkControlled ? energy : Math.min(capacity, energy));
        scexReplaceEnergy(EnergyAmount.of(updated));
    }

    public final EnergyAmount scexExactAmount() {
        if (scexViewedStorage != null) return scexViewedStorage.scexExactAmount();
        var cell = scexCell;
        if (cell != null) {
            var kept = cell.observe();
            if (kept.whole() == energy && kept.fraction() == scexFraction) return kept;
        }
        return new EnergyAmount(energy, scexFraction);
    }
    public final long scexSavedFraction() {
        if (scexViewedStorage != null) return scexViewedStorage.scexSavedFraction();
        scexRequireNoPayment("Save"); return scexFraction;
    }
    /** Missing legacy tags mean zero; malformed fractional tags cannot create EU. */
    public final void scexLoadFraction(long fraction) {
        scexRequireNoPayment("Fraction load");
        scexReplaceEnergy(new EnergyAmount(energy,
            fraction >= 0 && fraction < EnergyAmount.UNITS ? fraction : 0));
    }
    /** 0.1.11.473: the shared account that this store is a window of, or null. See {@link EnergyPool}. */
    @Nullable private EnergyPool pool;
    public final EnergyPool scexPool() { return pool; }
    public final void scexPool(@Nullable EnergyPool pool) { scexRequireOwnedStorage(); this.pool = pool; }
    /**
     * 0.1.11.473: what the shared account lends to this port for now: {@code amount} EU in a store of {@code capacity}. The account
     * is what gets saved, thus this does not mark the chunk.
     */
    public final void scexLend(long amount, long capacity, long maxReceive, long maxExtract) {
        scexRequireNoPayment("Loan");
        if (amount < 0 || capacity < amount || maxReceive < 0 || maxExtract < 0) throw new IllegalArgumentException("Invalid loan");
        this.capacity = capacity; this.maxReceive = maxReceive; this.maxExtract = maxExtract;
        if (amount == energy && scexFraction == 0) return;
        if (scexCell != null) scexCell.replace(EnergyAmount.of(amount));
        energy = amount; scexFraction = 0;
    }
    private long scexWholeRoom() {
        return scexExactAmount().roomBelow(getCapacity()).whole();
    }
    private void scexSetWholePreservingFraction(long whole) {
        scexReplaceEnergy(new EnergyAmount(whole, scexFraction));
    }
    public final EnergyAmount scexGenerateEnergy(EnergyAmount amount, boolean simulate) {
        scexRequireOwnedStorage();
        if (!scexNetworkControlled) throw new IllegalStateException("Fractional generation requires independent ownership");
        var generated = amount.min(scexExactAmount().roomBelow(getCapacity()));
        if (!simulate && !generated.isZero()) {
            scexReplaceEnergy(scexExactAmount().add(generated));
            made(generated.toDouble());
        }
        return generated;
    }
    /** Exact owned machine-fuel debit; no external callback is performed between quotation and commit. */
    public final EnergyAmount scexConsumeEnergy(EnergyAmount amount, boolean simulate) {
        scexRequireOwnedStorage();
        if (!scexNetworkControlled) throw new IllegalStateException("Fractional consumption requires independent ownership");
        var paid = amount.min(scexExactAmount());
        if (!simulate && !paid.isZero()) {
            scexReplaceEnergy(scexExactAmount().subtract(paid));
            spent(paid.toDouble());
        }
        return paid;
    }
    /** Exact standard FE adjustment; the bridge owns admission, rate and sided checks. */
    public final void scexTransferFe(int fe, boolean receive) {
        scexRequireOwnedStorage();
        var value = FeLedger.eu(fe);
        if (receive && scexPayments.reserved() != 0 && value.compareTo(scexExactAmount().roomBelow(getCapacity())) > 0)
            throw new IllegalStateException("FE input would consume internal payment escrow");
        scexReplaceEnergy(receive ? scexExactAmount().add(value) : scexExactAmount().subtract(value));
    }
    private void scexReplaceEnergy(EnergyAmount updated) {
        scexRequireOwnedStorage();
        scexPayments.checkPendingThread();
        if (updated.whole() > Long.MAX_VALUE - scexPayments.reserved())
            throw new IllegalArgumentException("Balance and internal escrow exceed representable EU");
        if (updated.whole() == energy && updated.fraction() == scexFraction) return;
        if (scexCell != null) scexCell.replace(updated);
        this.energy = updated.whole(); this.scexFraction = updated.fraction();
        // Normal chunk saves skip clean chunks. Energy changes must persist even
        // between completed operations, without serializing NBT or notifying all
        // comparators every tick. Never load a chunk merely to mark it dirty.
        if (level instanceof ServerLevel serverLevel && pos != null) {
            var chunk = serverLevel.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk != null) chunk.setUnsaved(true);
        }
    }

    public long getMaxExtract() {
        return maxExtract;
    }

    public long getMaxReceive() {
        return maxReceive;
    }

    public void setCapacity(long capacity) {
        scexPayments.checkPendingThread();
        this.capacity = Math.max(0, capacity);
        // Same as IC2: a capacity decrease (recalculateUpgradeStats decreases the capacity after energy storage or overclocker upgrades are removed) does not delete stored EU.
        // A machine can have energy > capacity for a short time. In IC2, TileEntityElectricMachine load, injectEnergy and
        // getDemandedEnergy do not clamp the stored energy. Only the GUI clamps the ratio to 1 (guiChargeLevel = min(1, e/max)).
        scexSetWholePreservingFraction(this.energy);
    }

    public void setMaxReceive(long maxReceive) {
        this.maxReceive = Math.max(0, maxReceive);
    }

    public void setMaxExtract(long maxExtract) {
        this.maxExtract = Math.max(0, maxExtract);
    }

    public CableTier getCableTier() {
        return cableTier;
    }

    public long consumeEnergyInternal(long amount, boolean simulate) {
        if (amount <= 0) {
            return 0;
        }
        long energyConsumed = Math.min(this.energy, amount);
        if (!simulate) {
            scexSetWholePreservingFraction(this.energy - energyConsumed);
            spent(energyConsumed);
        }
        return energyConsumed;
    }

    public long generateEnergyInternal(long amount, boolean simulate) {
        if (amount <= 0) {
            return 0;
        }
        long energyGenerated = Math.min(scexWholeRoom(), amount);
        if (!simulate) {
            scexSetWholePreservingFraction(this.energy + energyGenerated);
            made(energyGenerated);
        }
        return energyGenerated;
    }

    @Override
    public long useEnergy(long amount, boolean simulate) {
        return consumeEnergyInternal(amount, simulate);
    }

    @Override
    public long generateEnergy(long amount, boolean simulate) {
        return generateEnergyInternal(amount, simulate);
    }
}
