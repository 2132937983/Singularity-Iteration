package com.miophas.singularity_iteration.common.energy;

import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.EnergyNetworkSnapshot;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.NetworkWalker;
import com.miophas.singularity_iteration.core.prefab.blockentity.MultiblockEnergyCore;
import com.miophas.singularity_iteration.core.api.energy.IRemoteSwitchable;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy;
import com.miophas.singularity_iteration.core.runtime.energy.SupplyProbe;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.core.api.energy.grid.ILoadPriority;
import com.miophas.singularity_iteration.core.api.energy.grid.LoadPriority;

/**
 * 0.1.11.277: why a machine gets no power, or too little. The checks run in a fixed order and the first that holds is the
 * answer (see {@link Reason}). What the machine wanted and got comes from the network's {@link SupplyProbe} of it, which
 * the first read starts; the rest from the machine itself and the cables around it ({@link SupplyLines}), followed the way
 * that energy comes ({@link SupplyChain}). Server thread only.
 */
public final class PowerDiagnosis {
    private PowerDiagnosis() {}

    /** Below this share of what it wanted, a machine is short (over the last second). */
    public static final double SHORT_SHARE = 0.9;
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
         * stop or the route budget) before the sources that would supply it had their turn. New reasons go to the end, so the
         * ordinals of the older ones (sent to Jade and the terminal) stay.
         */
        NOT_REACHED(Severity.SHORT),
        /** 0.1.11.474: a transformer on the way passes all it can while the other side has more; {@code at}: the transformer. */
        TRANSFORMER_FULL(Severity.SHORT),
        /** 0.1.11.474: the storage has energy, but sends all it can in a tick, and no generator has more; {@code at}: one of them. */
        STORAGE_RATE(Severity.SHORT),
        /** 0.1.11.474: there is power behind a transformer or storage block whose output side looks the other way; {@code at}: it. */
        TRANSFORMER_TURNED(Severity.FAULT),
        /** 0.1.11.475: the storage is almost empty, and the smart order keeps the rest for critical loads. */
        RESERVED(Severity.SHORT);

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
     * @param at the block that the reason is about (an open breaker, a full or turned transformer), else the machine
     * @param detail for {@code LINE_OPEN}: 0 breaker tripped, 1 breaker locked out, 2 fuse blown, 3 switch off, 4 a tripped breaker that closes again by itself;
     *               for {@code OUTRANKED}: the machine's priority ordinal
     * @param generators generators found on its network
     * @param storages storage blocks found on its network
     * @param idleGenerators generators that made nothing in the last tick
     * @param emptyStorages storage blocks that are empty
     * @param idle the idle sources by block, most first (at most three)
     * @param spare 0.1.11.455: EU a tick the generators on its network could send beyond what they send, less what the storage gives now (more
     *              for what it takes); negative when the storage pays for more than they could
     * @param off 0.1.11.474: sources among them that are switched off (by a terminal, a redstone signal or their own window)
     */
    public record Result(Reason reason, double got, double wanted, BlockPos at, int detail,
                         int generators, int storages, int idleGenerators, int emptyStorages, List<Idle> idle, double spare, int off) {
        public Result(Reason reason, double got, double wanted, BlockPos at, int detail, int generators, int storages, int idleGenerators, int emptyStorages, List<Idle> idle) {
            this(reason, got, wanted, at, detail, generators, storages, idleGenerators, emptyStorages, idle, 0, 0);
        }

        public static final StreamCodec<ByteBuf, Result> CODEC = new StreamCodec<>() {
            @Override public Result decode(ByteBuf buf) {
                Reason reason = Reason.values()[Math.min(Reason.values().length - 1, ByteBufCodecs.VAR_INT.decode(buf))];
                double got = ByteBufCodecs.DOUBLE.decode(buf), wanted = ByteBufCodecs.DOUBLE.decode(buf);
                BlockPos at = BlockPos.STREAM_CODEC.decode(buf);
                int detail = ByteBufCodecs.VAR_INT.decode(buf), g = ByteBufCodecs.VAR_INT.decode(buf), s = ByteBufCodecs.VAR_INT.decode(buf),
                    ig = ByteBufCodecs.VAR_INT.decode(buf), es = ByteBufCodecs.VAR_INT.decode(buf);
                return new Result(reason, got, wanted, at, detail, g, s, ig, es, Idle.CODEC.apply(ByteBufCodecs.list(3)).decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf), ByteBufCodecs.VAR_INT.decode(buf));
            }
            @Override public void encode(ByteBuf buf, Result r) {
                ByteBufCodecs.VAR_INT.encode(buf, r.reason.ordinal());
                ByteBufCodecs.DOUBLE.encode(buf, r.got); ByteBufCodecs.DOUBLE.encode(buf, r.wanted);
                BlockPos.STREAM_CODEC.encode(buf, r.at);
                ByteBufCodecs.VAR_INT.encode(buf, r.detail); ByteBufCodecs.VAR_INT.encode(buf, r.generators);
                ByteBufCodecs.VAR_INT.encode(buf, r.storages); ByteBufCodecs.VAR_INT.encode(buf, r.idleGenerators);
                ByteBufCodecs.VAR_INT.encode(buf, r.emptyStorages);
                Idle.CODEC.apply(ByteBufCodecs.list(3)).encode(buf, r.idle.size() > 3 ? r.idle.subList(0, 3) : r.idle);
                ByteBufCodecs.DOUBLE.encode(buf, r.spare); ByteBufCodecs.VAR_INT.encode(buf, r.off);
            }
        };

        static Result of(Reason reason, double got, double wanted, BlockPos at) {
            return new Result(reason, got, wanted, at, 0, 0, 0, 0, 0, List.of());
        }

        static Result of(Reason reason, double got, double wanted, BlockPos at, int detail, SupplyChain.Found f) {
            var idle = f.idle.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(3).map(e -> new Idle(e.getKey(), e.getValue())).toList();
            return new Result(reason, got, wanted, at, detail, f.generators, f.storages, f.idleGenerators, f.emptyStorages, idle, f.spare, f.off);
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
        var lines = new SupplyLines(level, engine);
        var found = lines.around(pos);
        if (reading.ticks() == 0) return Result.of(Reason.MEASURING, got, wanted, pos, 0, found);
        if (wanted < 1e-6 || room == 0 && got < 1e-6) return Result.of(Reason.FULL, got, wanted, pos, 0, found);
        if (got >= SHORT_SHARE * wanted) return Result.of(Reason.OK, got, wanted, pos, 0, found);
        boolean critical = be instanceof ILoadPriority p && p.loadPriority() == LoadPriority.CRITICAL;
        Reason reason = !critical && reserved(found, got, wanted) ? Reason.RESERVED : why(found, got, wanted);
        if (reason == null) reason = reading.notReachedTicks() * 2 > reading.ticks() ? Reason.NOT_REACHED
            : reading.lossCutTicks() * 2 > reading.ticks() ? Reason.LINE_LOSS
            : reading.windowTicks() > 0 && reading.outrankedTicks() * 2 > reading.windowTicks() ? Reason.OUTRANKED : Reason.SHORT;
        // a source behind a block that looks the other way: only when there is none on this side
        if (reason == Reason.NO_SOURCE && found.turned != SupplyChain.NOWHERE) {
            var behind = lines.around(BlockPos.of(found.turned));
            if (behind.generators + behind.storages > 0) return Result.of(Reason.TRANSFORMER_TURNED, got, wanted, BlockPos.of(found.turned), 0, behind);
        }
        long at = reason == Reason.LINE_OPEN ? found.open : reason == Reason.TRANSFORMER_FULL ? found.full : reason == Reason.STORAGE_RATE ? found.limited : SupplyChain.NOWHERE;
        int detail = reason == Reason.LINE_OPEN ? found.openDetail : reason == Reason.OUTRANKED ? be instanceof ILoadPriority p ? p.loadPriority().ordinal() : 1 : 0;
        return Result.of(reason, got, wanted, at == SupplyChain.NOWHERE ? pos : BlockPos.of(at), detail, found);
    }

    /** Whether every storage block with energy keeps it for critical loads, and no generator has more. */
    static boolean reserved(SupplyChain.Found found, double got, double wanted) {
        return found.kept > 0 && found.kept == found.giving && found.room <= 0.05 * (wanted - got);
    }

    /** What the sources and the way to them say about a machine that lacks power; null when they are fine and only too small. */
    static @Nullable Reason why(SupplyChain.Found found, double got, double wanted) {
        int sources = found.generators + found.storages;
        if (sources == 0 || !found.supplying() && got < 1e-6)
            return found.open != SupplyChain.NOWHERE ? Reason.LINE_OPEN : found.unloaded ? Reason.UNLOADED : sources == 0 ? Reason.NO_SOURCE : Reason.SOURCES_IDLE;
        boolean more = found.room > 0.05 * (wanted - got);
        if (found.full != SupplyChain.NOWHERE && (more || found.giving > found.atLimit)) return Reason.TRANSFORMER_FULL;
        if (found.giving > 0 && found.giving == found.atLimit && !more) return Reason.STORAGE_RATE;
        return found.supplying() ? null : Reason.SOURCES_IDLE;
    }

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
}
