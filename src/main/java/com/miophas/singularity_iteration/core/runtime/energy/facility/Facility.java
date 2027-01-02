// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy.facility;

import com.miophas.singularity_iteration.core.api.energy.facility.EnergyFacility;
import com.miophas.singularity_iteration.core.api.energy.facility.FacilityFlow;
import com.miophas.singularity_iteration.core.api.energy.facility.FacilitySpec;
import com.miophas.singularity_iteration.core.api.energy.facility.FacilityStatus;
import com.miophas.singularity_iteration.core.api.energy.facility.IFacilityPort;
import com.miophas.singularity_iteration.core.api.energy.facility.PortMode;
import com.miophas.singularity_iteration.core.api.energy.facility.PortReading;
import com.miophas.singularity_iteration.core.prefab.component.EnergyComponent;
import com.miophas.singularity_iteration.core.prefab.component.EnergyComponentHost;
import com.miophas.singularity_iteration.core.runtime.energy.CustomEUEnergyStorage;
import com.miophas.singularity_iteration.core.runtime.energy.EnergyPool;
import com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.473: an {@link EnergyFacility} in the world: the {@link AccountLedger} with the block entities of its ports. The
 * {@link FacilityBook} of the dimension keeps and saves it.
 */
final class Facility implements EnergyFacility, EnergyPool {
    private static final int AVERAGE = 20;

    /** A member port: known by its position, and with its block entity while that is loaded. */
    private static final class Link implements AccountLedger.Store {
        final BlockPos at;
        final AccountLedger.Port port = new AccountLedger.Port(this);
        @Nullable BlockEntity tile;
        @Nullable CustomEUEnergyStorage store;
        PortMode mode = PortMode.CLOSED;

        Link(BlockPos at) { this.at = at; }
        IFacilityPort face() { return (IFacilityPort) tile; }
        EnergyComponent component() { return ((EnergyComponentHost) tile).energyComponent(); }
        @Override public EnergyAmount held() { return store == null ? EnergyAmount.ZERO : store.scexExactAmount(); }
        @Override public void lend(long amount, long capacity, long maxReceive, long maxExtract) {
            if (store != null) store.scexLend(amount, capacity, maxReceive, maxExtract);
        }
    }

    private final FacilityBook book;
    private final UUID id;
    private final ResourceLocation type;
    private final AccountLedger account;
    private final Long2ObjectLinkedOpenHashMap<Link> links = new Long2ObjectLinkedOpenHashMap<>();
    /** The last position of the controller; {@link #released} tells whether it is gone. */
    private BlockPos seat;
    private boolean released, keepsDelivering;
    private WeakReference<BlockEntity> controller = new WeakReference<>(null);
    private final double[][] history = new double[AVERAGE][4];
    private int cursor;
    private FacilityFlow last = FacilityFlow.NONE;
    private int shownFill = -1;
    private boolean dissolved;
    private @Nullable List<Member> members;

    Facility(FacilityBook book, UUID id, ResourceLocation type, BlockPos seat, boolean keepsDelivering, AccountLedger account) {
        this.book = book; this.id = id; this.type = type; this.seat = seat.immutable(); this.keepsDelivering = keepsDelivering; this.account = account;
    }

    // ------------------------------------------------------------------ identity

    @Override public UUID id() { return id; }
    @Override public ResourceLocation type() { return type; }
    @Override public ServerLevel level() { return book.level(); }
    @Override public @Nullable BlockPos controller() { return released ? null : seat; }

    boolean releasedAt(BlockPos at, ResourceLocation kind) { return released && seat.equals(at) && type.equals(kind); }

    @Override public FacilityStatus status() {
        if (released) return FacilityStatus.RELEASED;
        var tile = controller.get();
        return tile != null && !tile.isRemoved() && ticking(seat) ? FacilityStatus.RUNNING : FacilityStatus.CONTROLLER_AWAY;
    }

    /** Whether {@code tile} may have this account: see {@link com.miophas.singularity_iteration.core.api.energy.facility.IEnergyFacilities#claim}. */
    boolean free(BlockEntity tile, ResourceLocation kind) {
        if (dissolved || !type.equals(kind)) return false;
        if (released || seat.equals(tile.getBlockPos())) return true;
        var old = controller.get();
        if (old != null && !old.isRemoved()) return false;
        // not loaded: nobody can tell whether the old controller still stands there
        var chunk = level().getChunkSource().getChunkNow(seat.getX() >> 4, seat.getZ() >> 4);
        return chunk != null && !claims(chunk.getBlockEntity(seat, LevelChunk.EntityCreationType.CHECK), tile);
    }

    private static boolean claims(@Nullable BlockEntity there, BlockEntity candidate) {
        return there != null && there.getType() == candidate.getType();
    }

    void seat(BlockEntity tile, FacilitySpec spec) {
        controller = new WeakReference<>(tile);
        boolean changed = released || !seat.equals(tile.getBlockPos()) || keepsDelivering != spec.keepsDelivering();
        released = false; seat = tile.getBlockPos().immutable(); keepsDelivering = spec.keepsDelivering();
        if (changed) book.setDirty();
    }

    @Override public void release() {
        if (released || dissolved) return;
        account.close();
        released = true;
        controller = new WeakReference<>(null);
        account.halt(true);
        account.open();
        book.setDirty();
    }

    @Override public long dissolve() {
        if (dissolved) return 0;
        for (var at : List.copyOf(links.values())) disconnect(at.at);
        account.close();
        dissolved = released = true;
        book.forget(this);
        return account.balance().whole();
    }

    private void requireHere() {
        if (!level().getServer().isSameThread()) throw new IllegalStateException("Facility accounts belong to the server thread");
    }

    private boolean ticking(BlockPos at) {
        return level().getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4) != null && level().shouldTickBlocksAt(ChunkPos.asLong(at));
    }

    // ------------------------------------------------------------------ the account

    @Override public long stored() { return account.exactBalance().whole(); }
    @Override public long capacity() { return account.capacity(); }
    @Override public void setCapacity(long eu) {
        if (eu == account.capacity()) return;
        account.setCapacity(eu);
        book.setDirty();
    }
    @Override public long reserve() { return account.reserve(); }
    @Override public void setReserve(long eu) {
        if (eu == account.reserve()) return;
        account.setReserve(eu);
        book.setDirty();
    }

    @Override public long generate(BlockPos at, long eu, boolean simulate) {
        requireHere();
        if (released || dissolved || !ticking(at)) return 0;
        long made = account.generate(eu, simulate);
        if (made > 0 && !simulate) book.setDirty();
        return made;
    }

    @Override public long consume(BlockPos at, long eu, boolean simulate) {
        requireHere();
        if (released || dissolved || !ticking(at)) return 0;
        long paid = account.consume(eu, simulate);
        if (paid > 0 && !simulate) book.setDirty();
        return paid;
    }

    @Override public long transfer(EnergyFacility target, long eu) {
        requireHere();
        if (target == this || !(target instanceof Facility other) || released || dissolved || other.released || other.dissolved
                || other.level().getServer() != level().getServer()) return 0;
        long moved = other.account.generate(account.consume(eu, true), true);
        if (moved <= 0) return 0;
        long paid = account.consume(moved, false), put = other.account.generate(paid, false);
        if (put < paid) account.refund(paid - put);
        book.setDirty(); other.book.setDirty();
        return put;
    }

    @Override public FacilityFlow lastTick() { return last; }
    @Override public FacilityFlow average() {
        double[] sum = new double[4];
        for (var row : history) for (int i = 0; i < 4; i++) sum[i] += row[i] / AVERAGE;
        return new FacilityFlow(sum[0], sum[1], sum[2], sum[3]);
    }
    @Override public boolean wantsMore() {
        for (var link : links.values()) if (link.tile != null && link.mode.gives() && link.port.wantsMore() && !atLimit(link)) return true;
        return false;
    }
    private static boolean atLimit(Link link) { return link.port.outLimit() > 0 && link.port.gave().whole() >= link.port.outLimit(); }

    /**
     * Books what the ports did and lends again. At the start of a tick ({@code tick}) the last tick is over; before the networks
     * settle it runs once more, so that what was generated in this tick can leave in this tick.
     */
    void turn(boolean tick) {
        if (dissolved) return;
        account.close();
        if (tick) {
            account.nextTick();
            last = new FacilityFlow(account.generatedLastTick().toDouble(), account.consumedLastTick().toDouble(),
                account.gaveLastTick().toDouble(), account.tookLastTick().toDouble());
            var row = history[cursor = (cursor + 1) % AVERAGE];
            row[0] = last.generated(); row[1] = last.consumed(); row[2] = last.delivered(); row[3] = last.received();
            if (last.delivered() != 0 || last.received() != 0) book.setDirty();
        }
        for (var link : links.values()) {
            if (link.tile == null) continue;
            if (!ticking(link.at)) { link.port.limits(0, 0); continue; }
            var mode = link.face().portMode();
            if (mode != link.mode) { link.mode = mode; members = null; }
            link.port.limits(mode.gives() ? Math.max(0, link.face().outputLimit()) : 0, mode.takes() ? Math.max(0, link.face().inputLimit()) : 0);
        }
        var status = status();
        account.halt(status == FacilityStatus.RELEASED || status == FacilityStatus.CONTROLLER_AWAY && !keepsDelivering);
        account.open();
        int fill = fillPercent();
        if (fill != shownFill) { shownFill = fill; if (account.portCount() > 0) IndependentSiEnergy.stir(level()); }
    }

    /** After an error in {@link #turn}: the ports hold nothing until a turn succeeds. */
    void shut() { account.shut(); }

    // ------------------------------------------------------------------ ports

    @Override public boolean connect(BlockEntity tile) {
        requireHere();
        if (dissolved || tile.getLevel() != level() || tile.isRemoved() || !(tile instanceof IFacilityPort port) || !(tile instanceof EnergyComponentHost)) return false;
        long key = tile.getBlockPos().asLong();
        var other = port.facilityId();
        if (other != null && !other.equals(id)) {
            var holder = book.facility(other);
            if (holder != null && holder.links.containsKey(key)) return false;
        }
        var link = links.get(key);
        if (link == null) { links.put(key, link = new Link(tile.getBlockPos().immutable())); book.setDirty(); }
        if (!id.equals(other)) port.setFacilityId(id);
        attach(link, tile);
        return true;
    }

    /** A port that was saved with this facility is loaded again. */
    boolean resume(BlockEntity tile) {
        var link = links.get(tile.getBlockPos().asLong());
        if (link == null || dissolved || !(tile instanceof IFacilityPort) || !(tile instanceof EnergyComponentHost)) return false;
        attach(link, tile);
        return true;
    }

    private void attach(Link link, BlockEntity tile) {
        if (link.tile == tile) return;
        if (link.tile != null) detach(link);
        link.tile = tile;
        link.store = link.component().internalStorage();
        link.store.scexLend(0, 0, 0, 0);
        link.store.scexPool(this);
        link.mode = link.face().portMode();
        account.add(link.port);
        members = null;
    }

    private void detach(Link link) {
        if (link.tile == null) return;
        account.remove(link.port);
        link.store.scexPool(null);
        link.tile = null; link.store = null;
        members = null;
        book.setDirty();
    }

    void suspend(BlockEntity tile, boolean gone) {
        var link = links.get(tile.getBlockPos().asLong());
        if (link == null || link.tile != tile) return;
        detach(link);
        if (gone) { links.remove(link.at.asLong()); book.setDirty(); }
    }

    @Override public void disconnect(BlockPos position) {
        requireHere();
        var link = links.remove(position.asLong());
        if (link == null) return;
        var tile = link.tile;
        detach(link);
        if (tile instanceof IFacilityPort port) port.setFacilityId(null);
        book.setDirty();
    }

    @Override public Collection<BlockPos> ports() { return links.values().stream().map(link -> link.at).toList(); }

    @Override public List<PortReading> readPorts() {
        var out = new ArrayList<PortReading>(links.size());
        for (var link : links.values()) {
            if (link.tile == null) { out.add(new PortReading(link.at, PortMode.CLOSED, false, 0, 0, 0, 0, false)); continue; }
            boolean limited = link.mode.gives() && link.port.wantsMore() && !atLimit(link)
                || link.mode.takes() && link.port.offersMore() && link.port.took().whole() < link.port.inLimit();
            out.add(new PortReading(link.at, link.mode, true, link.port.outLimit(), link.port.inLimit(), link.port.gave().toDouble(), link.port.took().toDouble(), limited));
        }
        return List.copyOf(out);
    }

    // ------------------------------------------------------------------ for the distribution

    @Override public int fillPercent() {
        long capacity = account.capacity();
        return capacity <= 0 ? 0 : (int) (100.0 * Math.min(stored(), capacity) / capacity);
    }

    @Override public List<Member> members() {
        var known = members;
        if (known != null) return known;
        var out = new ArrayList<Member>(links.size());
        for (var link : links.values()) {
            if (link.tile == null) continue;
            var faces = link.component().ports();
            out.add(new Member(link.tile, link.at, faces.inputs(), faces.outputs()));
        }
        return members = List.copyOf(out);
    }

    /** A port changed its faces. */
    void facesChanged() { members = null; }

    @Override public EnergyAmount relayDemand() {
        int inputs = 0;
        var passes = EnergyAmount.ZERO;
        for (var link : links.values()) {
            if (link.tile == null) continue;
            if (link.mode.takes()) inputs++;
            if (link.mode.gives()) passes = EnergyAmount.of(passes.whole() > Long.MAX_VALUE - link.port.outLimit() ? Long.MAX_VALUE : passes.whole() + link.port.outLimit());
        }
        if (inputs == 0 || passes.isZero()) return EnergyAmount.ZERO;
        long missing = passes.whole() - Math.min(passes.whole(), stored());
        return EnergyAmount.of(missing / inputs + (missing % inputs > 0 ? 1 : 0));
    }

    // ------------------------------------------------------------------ saving

    boolean worthKeeping() { return !released || !account.exactBalance().isZero(); }

    CompoundTag save() {
        var tag = new CompoundTag();
        var exact = account.exactBalance();
        tag.putUUID("id", id);
        tag.putString("type", type.toString());
        tag.putLong("seat", seat.asLong());
        tag.putBoolean("released", released);
        tag.putBoolean("keeps_delivering", keepsDelivering);
        tag.putLong("energy", exact.whole());
        tag.putLong("fraction", exact.fraction());
        tag.putLong("capacity", account.capacity());
        tag.putLong("reserve", account.reserve());
        tag.putLongArray("ports", links.keySet().toLongArray());
        return tag;
    }

    static @Nullable Facility load(FacilityBook book, CompoundTag tag) {
        var type = ResourceLocation.tryParse(tag.getString("type"));
        if (type == null || !tag.hasUUID("id")) return null;
        long fraction = tag.getLong("fraction");
        var balance = new EnergyAmount(Math.max(0, tag.getLong("energy")), fraction >= 0 && fraction < EnergyAmount.UNITS ? fraction : 0);
        var account = new AccountLedger(balance, Math.max(0, tag.getLong("capacity")));
        account.setReserve(Math.max(0, tag.getLong("reserve")));
        var facility = new Facility(book, tag.getUUID("id"), type, BlockPos.of(tag.getLong("seat")), tag.getBoolean("keeps_delivering"), account);
        facility.released = tag.getBoolean("released");
        if (tag.contains("ports", Tag.TAG_LONG_ARRAY)) for (long at : tag.getLongArray("ports")) facility.links.put(at, new Link(BlockPos.of(at)));
        return facility;
    }

    @Override public String toString() { return "Facility[" + type + " " + id + " at " + Objects.toString(seat) + "]"; }
}
