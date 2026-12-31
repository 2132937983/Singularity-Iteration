package com.miophas.singularity_iteration.common.energy;

import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.EnergyNetworkSnapshot;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.NetworkWalker;
import com.miophas.singularity_iteration.core.prefab.blockentity.MultiblockEnergyCore;
import com.miophas.singularity_iteration.core.api.energy.ICableEnergyNode;
import com.miophas.singularity_iteration.core.api.energy.IColoredEnergyTile;
import com.miophas.singularity_iteration.core.api.energy.IRemoteSwitchable;
import com.miophas.singularity_iteration.core.platform.neoforge.energy.IndependentSpecialCableBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractGeneratorBlockEntity;
import com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy;
import com.miophas.singularity_iteration.core.runtime.energy.SupplyProbe;
import com.miophas.singularity_iteration.core.runtime.energy.grid.EnergyNetGlobal;
import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.core.api.energy.grid.ILoadPriority;

/**
 * 0.1.11.277: why a machine gets no power, or too little. The checks run in a fixed order and the first that holds is the
 * answer (see {@link Reason}). What the machine wanted and got comes from the network's {@link SupplyProbe} of it, which
 * the first read starts; the rest from the machine itself and a walk over the cables around it (cached for a second, and
 * shared by the machines on the same cables). Server thread only.
 */
public final class PowerDiagnosis {
    private PowerDiagnosis() {}

    /** Below this share of what it wanted, a machine is short (over the last second). */
    public static final double SHORT_SHARE = 0.9;
    /** The walk stops after this many cables. */
    static final int MAX_CONDUCTORS = 16_384;
    /** Ticks a walk is reused. */
    static final int WALK_TICKS = 20;

    /** The answers, in the order they are checked after {@code REMOTE_OFF}. */
    public enum Reason {
        /** Received at least {@link #SHORT_SHARE} of what it wanted. */
        OK(Severity.FINE),
        /** Its store is full: it takes nothing because it needs nothing. */
        FULL(Severity.FINE),
        /** The first read: the network has started measuring it. */
        MEASURING(Severity.FINE),
        /** Switched off by an energy terminal. */
        REMOTE_OFF(Severity.OFF),
        /** Left out of the network: the level reached the endpoint limit. */
        LEFT_OUT(Severity.FAULT),
        /** No cable or energy block on any face. */
        NOT_CONNECTED(Severity.FAULT),
        /** The only way to the power runs through an open breaker, a blown fuse or a switched-off cable. */
        LINE_OPEN(Severity.FAULT),
        /** Part of its network is in chunks that are not loaded, and nothing on the loaded part supplies it. */
        UNLOADED(Severity.FAULT),
        /** No generator or storage on its network. */
        NO_SOURCE(Severity.FAULT),
        /** Its generators make nothing and its storage is empty. */
        SOURCES_IDLE(Severity.SHORT),
        /** A route to it loses the whole packet on the way (proportional line loss only). */
        LINE_LOSS(Severity.SHORT),
        /** Loads of a higher priority took the power first. */
        OUTRANKED(Severity.SHORT),
        /** The power is shared out and its share is less than it wants. */
        SHORT(Severity.SHORT),
        /**
         * 0.1.11.284: the network did not reach it in most ticks: the settlement stopped early (the 8 ms cap, the 128-window
         * stop or the route budget) before the sources that would supply it had their turn. Last, so the ordinals of the
         * older reasons (sent to Jade and the terminal) stay.
         */
        NOT_REACHED(Severity.SHORT);

        public final Severity severity;
        Reason(Severity severity) { this.severity = severity; }
    }

    public enum Severity { FINE, OFF, SHORT, FAULT }

    /** A group of idle sources: the block and how many. */
    public record Idle(String block, int count) {
        static final StreamCodec<ByteBuf, Idle> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, Idle::block, ByteBufCodecs.VAR_INT, Idle::count, Idle::new);
    }

    /**
     * The answer.
     *
     * @param got average EU a tick received over the last second
     * @param wanted average EU a tick wanted (-1 unknown)
     * @param at the open breaker, fuse or switch for {@link Reason#LINE_OPEN}, else the origin
     * @param detail for {@code LINE_OPEN}: 0 breaker tripped, 1 breaker locked out, 2 fuse blown, 3 switch off;
     *               for {@code OUTRANKED}: the machine's priority ordinal
     * @param generators generators found on its network
     * @param storages storage blocks found on its network
     * @param idleGenerators generators that made nothing in the last tick
     * @param emptyStorages storage blocks that are empty
     * @param idle the idle sources by block, most first (at most three)
     * @param spare 0.1.11.455: EU a tick the generators on its network could send beyond what they send, less what the storage gives now (more
     *              for what it takes); negative when the storage pays for more than they could
     */
    public record Result(Reason reason, float got, float wanted, BlockPos at, int detail,
                         int generators, int storages, int idleGenerators, int emptyStorages, List<Idle> idle, float spare) {
        public Result(Reason reason, float got, float wanted, BlockPos at, int detail, int generators, int storages, int idleGenerators, int emptyStorages, List<Idle> idle) {
            this(reason, got, wanted, at, detail, generators, storages, idleGenerators, emptyStorages, idle, 0);
        }

        public static final StreamCodec<ByteBuf, Result> CODEC = new StreamCodec<>() {
            @Override public Result decode(ByteBuf buf) {
                Reason reason = Reason.values()[Math.min(Reason.values().length - 1, ByteBufCodecs.VAR_INT.decode(buf))];
                float got = ByteBufCodecs.FLOAT.decode(buf), wanted = ByteBufCodecs.FLOAT.decode(buf);
                BlockPos at = BlockPos.STREAM_CODEC.decode(buf);
                int detail = ByteBufCodecs.VAR_INT.decode(buf), g = ByteBufCodecs.VAR_INT.decode(buf), s = ByteBufCodecs.VAR_INT.decode(buf),
                    ig = ByteBufCodecs.VAR_INT.decode(buf), es = ByteBufCodecs.VAR_INT.decode(buf);
                return new Result(reason, got, wanted, at, detail, g, s, ig, es, Idle.CODEC.apply(ByteBufCodecs.list(3)).decode(buf), ByteBufCodecs.FLOAT.decode(buf));
            }
            @Override public void encode(ByteBuf buf, Result r) {
                ByteBufCodecs.VAR_INT.encode(buf, r.reason.ordinal());
                ByteBufCodecs.FLOAT.encode(buf, r.got); ByteBufCodecs.FLOAT.encode(buf, r.wanted);
                BlockPos.STREAM_CODEC.encode(buf, r.at);
                ByteBufCodecs.VAR_INT.encode(buf, r.detail); ByteBufCodecs.VAR_INT.encode(buf, r.generators);
                ByteBufCodecs.VAR_INT.encode(buf, r.storages); ByteBufCodecs.VAR_INT.encode(buf, r.idleGenerators);
                ByteBufCodecs.VAR_INT.encode(buf, r.emptyStorages);
                Idle.CODEC.apply(ByteBufCodecs.list(3)).encode(buf, r.idle.size() > 3 ? r.idle.subList(0, 3) : r.idle);
                ByteBufCodecs.FLOAT.encode(buf, r.spare);
            }
        };

        static Result of(Reason reason, double got, double wanted, BlockPos at) {
            return new Result(reason, (float) got, (float) wanted, at, 0, 0, 0, 0, 0, List.of());
        }

        public boolean missing() { return reason.severity == Severity.SHORT || reason.severity == Severity.FAULT; }
    }

    /** Whether {@code be} is a machine whose power supply can be read: an SI block that takes EU from the network. The core of
     * a multiblock gets its EU through the blocks around it, so the grid at its own place says nothing. */
    public static boolean applies(@Nullable BlockEntity be) {
        return be instanceof AbstractEnergyBlockEntity machine && !machine.isPowerSource() && !(be instanceof MultiblockEnergyCore)
            && NetworkWalker.categorize(be) == EnergyNetworkSnapshot.Category.CONSUMER;
    }

    /** Why the machine at {@code pos} has the power it has; null when it is no such machine. */
    @Nullable
    public static Result diagnose(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.isLoaded(pos) ? level.getBlockEntity(pos) : null;
        if (!applies(be)) return null;
        var machine = (AbstractEnergyBlockEntity) be;
        var engine = IndependentSiEnergy.current(level.getServer());
        SupplyProbe.Reading reading = engine == null ? SupplyProbe.Reading.NONE : engine.readSupply(level, pos);
        var storage = machine.getEnergyStorage();
        long room = Math.max(0, storage.getCapacity() - storage.getAmount());
        double wanted = reading.wanted() >= 0 ? reading.wanted()
            : storage.getMaxReceive() > 0 ? Math.min(room, storage.getMaxReceive()) : room;
        double got = reading.got();

        if (be instanceof IRemoteSwitchable remote && remote.isRemotelyDisabled()) return Result.of(Reason.REMOTE_OFF, got, wanted, pos);
        if (engine != null && engine.leftOut(level, pos)) return Result.of(Reason.LEFT_OUT, got, wanted, pos);
        if (!touches(level, pos)) return Result.of(Reason.NOT_CONNECTED, got, wanted, pos);
        Walk walk = walk(level, pos);
        if (reading.ticks() == 0) return walk.result(Reason.MEASURING, got, wanted, pos);
        if (wanted < 1e-6 || room == 0 && got < 1e-6) return walk.result(Reason.FULL, got, wanted, pos);
        if (got >= SHORT_SHARE * wanted) return walk.result(Reason.OK, got, wanted, pos);
        boolean supplying = walk.generators > walk.idleGenerators || walk.storages > walk.emptyStorages;
        if (walk.generators + walk.storages == 0 || !supplying && got < 1e-6) {
            if (walk.open != null) return walk.result(Reason.LINE_OPEN, got, wanted, walk.open);
            if (walk.unloaded) return walk.result(Reason.UNLOADED, got, wanted, pos);
            if (walk.generators + walk.storages == 0) return walk.result(Reason.NO_SOURCE, got, wanted, pos);
            return walk.result(Reason.SOURCES_IDLE, got, wanted, pos);
        }
        if (reading.notReachedTicks() * 2 > reading.ticks()) return walk.result(Reason.NOT_REACHED, got, wanted, pos);
        if (reading.lossCutTicks() * 2 > reading.ticks()) return walk.result(Reason.LINE_LOSS, got, wanted, pos);
        if (reading.windowTicks() > 0 && reading.outrankedTicks() * 2 > reading.windowTicks()) {
            int priority = be instanceof ILoadPriority p ? p.loadPriority().ordinal() : 1;
            Result r = walk.result(Reason.OUTRANKED, got, wanted, pos);
            return new Result(r.reason, r.got, r.wanted, r.at, priority, r.generators, r.storages, r.idleGenerators, r.emptyStorages, r.idle, r.spare);
        }
        if (!supplying) return walk.result(Reason.SOURCES_IDLE, got, wanted, pos);
        return walk.result(Reason.SHORT, got, wanted, pos);
    }

    // ------------------------------------------------------------------ the walk

    /** Whether a cable or an energy block touches any face of {@code pos}. */
    static boolean touches(ServerLevel level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            if (!level.isLoaded(next)) continue;
            BlockEntity be = level.getBlockEntity(next);
            if (be != null && (NetworkWalker.isConductor(be) || NetworkWalker.categorize(be) != null || NetworkWalker.isProtective(be)
                || NetworkWalker.contactOwner(be, next) != null)) return true;
        }
        return false;
    }

    /** What a walk over the cables around a machine found. */
    static final class Walk {
        long at;
        boolean unloaded;
        @Nullable BlockPos open;
        int openDetail;
        int generators, storages, idleGenerators, emptyStorages;
        double spare;
        final Map<String, Integer> idle = new LinkedHashMap<>();
        final LongOpenHashSet conductors = new LongOpenHashSet();

        Result result(Reason reason, double got, double wanted, BlockPos pos) {
            var list = new ArrayList<Idle>();
            idle.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(3)
                .forEach(e -> list.add(new Idle(e.getKey(), e.getValue())));
            return new Result(reason, (float) got, (float) wanted, pos, reason == Reason.LINE_OPEN ? openDetail : 0,
                generators, storages, idleGenerators, emptyStorages, List.copyOf(list), (float) spare);
        }
    }

    private static final Map<ServerLevel, Long2ObjectOpenHashMap<Walk>> WALKS = new WeakHashMap<>();

    /** The walk around {@code pos}: a recent one through a cable it touches, or a new one. */
    static Walk walk(ServerLevel level, BlockPos pos) {
        long now = level.getGameTime();
        var cache = WALKS.computeIfAbsent(level, l -> new Long2ObjectOpenHashMap<>());
        Walk reuse = null;
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            if (!level.isLoaded(next)) continue;
            BlockEntity be = level.getBlockEntity(next);
            if (be == null) continue;
            Walk w = cache.get(next.asLong());
            if (w != null && now - w.at <= WALK_TICKS && w.at <= now) reuse = w;
        }
        if (reuse != null) return reuse;
        if (cache.size() > 50_000) cache.clear();
        Walk w = walkUncached(level, pos);
        w.at = now;
        // only cable keys are shared: a machine next to one of these cables sees the same network
        for (long c : w.conductors) cache.put(c, w);
        return w;
    }

    static Walk walkUncached(ServerLevel level, BlockPos origin) {
        Walk w = new Walk();
        LongOpenHashSet seen = new LongOpenHashSet();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        seen.add(origin.asLong());
        // the origin is expanded like a transformer: every face
        expand(level, origin, null, w, seen, queue);
        while (!queue.isEmpty()) {
            BlockPos at = queue.poll();
            expand(level, at, level.getBlockEntity(at), w, seen, queue);
        }
        return w;
    }

    private static void expand(ServerLevel level, BlockPos at, @Nullable BlockEntity from, Walk w, LongOpenHashSet seen, ArrayDeque<BlockPos> queue) {
        boolean fromConductor = NetworkWalker.isConductor(from);
        for (Direction side : Direction.values()) {
            if (from instanceof ICableEnergyNode cable && cable.isDirectionBlocked(side)) continue;
            BlockPos next = at.relative(side);
            long key = next.asLong();
            if (!level.isLoaded(next)) { if (fromConductor) w.unloaded = true; continue; }
            if (seen.contains(key)) continue;
            BlockEntity be = level.getBlockEntity(next);
            if (be == null) continue;
            if (NetworkWalker.isConductor(be)) {
                if (be instanceof ICableEnergyNode cable && cable.isDirectionBlocked(side.getOpposite())) continue;
                if (fromConductor && (from instanceof IColoredEnergyTile || be instanceof IColoredEnergyTile)
                    && !IColoredEnergyTile.connects(from, be, side)) continue;
                if (w.conductors.size() >= MAX_CONDUCTORS) continue;
                seen.add(key);
                w.conductors.add(key);
                if (!level.shouldTickBlocksAt(ChunkPos.asLong(next))) w.unloaded = true;
                queue.add(next.immutable());
                continue;
            }
            if (be instanceof IndependentSpecialCableBlockEntity special) {
                // a breaker, fuse or switch cable that does not conduct now
                seen.add(key);
                if (w.open == null) {
                    w.open = next.immutable();
                    var relay = special.relay();
                    w.openDetail = relay == null ? 3 : switch (relay.state()) {
                        case LOCKED_OUT -> 1;
                        case BLOWN -> 2;
                        default -> 0;
                    };
                }
                continue;
            }
            // only cables carry power on (a machine does not pass it to another machine beside it)
            if (!fromConductor && from != null && !NetworkWalker.isTransformer(from) && !isStore(from)) continue;
            EnergyNetworkSnapshot.Category cat = NetworkWalker.categorize(be);
            BlockEntity device = be;
            if (cat == null) {
                BlockEntity owner = NetworkWalker.contactOwner(be, next);
                if (owner == null || (cat = NetworkWalker.categorize(owner)) == null) continue;
                device = owner;
            }
            if (!seen.add(device.getBlockPos().asLong())) continue;
            seen.add(key);
            switch (cat) {
                case GENERATOR -> {
                    w.generators++;
                    var stats = EnergyNetGlobal.getNodeStats(level, device.getBlockPos());
                    if (device instanceof AbstractGeneratorBlockEntity source && !(device instanceof IRemoteSwitchable remote && remote.isRemotelyDisabled()))
                        w.spare += Math.max(0, source.availableOutput() - (stats == null ? 0 : stats.energyOut()));
                    if (stats == null || stats.energyOut() <= 0) {
                        w.idleGenerators++;
                        w.idle.merge(blockId(device), 1, Integer::sum);
                    }
                }
                case STORAGE -> {
                    w.storages++;
                    var flow = EnergyNetGlobal.getNodeStats(level, device.getBlockPos());
                    if (flow != null) w.spare -= flow.energyOut() - flow.energyIn();
                    BlockEntity owner = NetworkWalker.storageOwner(device);
                    if (owner instanceof AbstractEnergyBlockEntity store && store.getEnergyStorage().getAmount() <= 0) {
                        w.emptyStorages++;
                        w.idle.merge(blockId(owner), 1, Integer::sum);
                        // an empty store: what charges it is what this machine waits for
                        queue.add(device.getBlockPos().immutable());
                    }
                }
                case TRANSFORMER -> queue.add(device.getBlockPos().immutable());
                default -> { }
            }
        }
    }

    private static boolean isStore(BlockEntity be) {
        return NetworkWalker.categorize(be) == EnergyNetworkSnapshot.Category.STORAGE;
    }

    private static String blockId(BlockEntity be) {
        return BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()).toString();
    }
}
