package com.miophas.singularity_iteration.common.menu.tool;

import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.NetworkWalker;
import com.miophas.singularity_iteration.core.runtime.energy.grid.EnergyNetGlobal;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.nano.NanoPackets;
import com.miophas.singularity_iteration.core.api.item.IEUMeterItem;

/**
 * Voltage-detector HUD. Client -> server: "what is on the network at {@code pos}" (sent at most
 * twice a second while a player holds the meter and aims at an energy block). Server -> client:
 * the answer (packet voltage, throughput, cables, endpoints, cable rating). Requests are rate
 * limited per player and limited to blocks within reach.
 */
public final class MeterHudPacket {
    private MeterHudPacket() {}

    public record Request(BlockPos pos) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "meter_hud_request"));
        public static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.of((b, p) -> b.writeBlockPos(p.pos), b -> new Request(b.readBlockPos()));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** 0.1.11.30: {@code cableFlow} / {@code cablePeak}: this cable's own EU this tick and largest packet (-1: not a cable). */
    public record Reply(BlockPos pos, float voltage, float throughput, int conductors, int endpoints, long ratedPacket, boolean network,
                        float cableFlow, float cablePeak, int idleConductors)
        implements CustomPacketPayload {
        public static final Type<Reply> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "meter_hud_reply"));
        public static final StreamCodec<FriendlyByteBuf, Reply> CODEC = StreamCodec.of(
            (b, p) -> { b.writeBlockPos(p.pos); b.writeFloat(p.voltage); b.writeFloat(p.throughput); b.writeVarInt(p.conductors);
                b.writeVarInt(p.endpoints); b.writeVarLong(Math.max(0, p.ratedPacket)); b.writeBoolean(p.network);
                b.writeFloat(p.cableFlow); b.writeFloat(p.cablePeak); b.writeVarInt(p.idleConductors); },
            b -> new Reply(b.readBlockPos(), b.readFloat(), b.readFloat(), b.readVarInt(), b.readVarInt(), b.readVarLong(), b.readBoolean(),
                b.readFloat(), b.readFloat(), b.readVarInt()));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    private static final Map<UUID, Long> LAST = new HashMap<>();
    private static final Map<String, CachedWalk> WALK_CACHE = new HashMap<>();
    private static volatile Reply latest;

    private record CachedWalk(long tick, NetworkWalker.Result result) {}

    private static NetworkWalker.Result walkCached(ServerLevel level, BlockPos pos, long now) {
        String key = level.dimension().location() + "@" + pos.asLong();
        CachedWalk cached = WALK_CACHE.get(key);
        if (cached != null && now >= cached.tick && now - cached.tick < 20) return cached.result;
        if (WALK_CACHE.size() >= 64) WALK_CACHE.clear();
        NetworkWalker.Result r = NetworkWalker.walk(level, pos, NetworkWalker.Scope.SYSTEM, 4096, 256);
        WALK_CACHE.put(key, new CachedWalk(now, r));
        return r;
    }

    /** Client: last reply (null before the first). */
    public static Reply latest() { return latest; }

    /** One request in 8 ticks. 0.1.11.412: a younger world of the same session has an earlier clock, which refused every request. */
    public static boolean tooSoon(@Nullable Long last, long now) { return last != null && last <= now && now - last < 8; }

    public static void handleRequest(Request request, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) return;
            long now = level.getGameTime();
            Long last = LAST.get(player.getUUID());
            if (tooSoon(last, now)) return;
            if (LAST.size() > 256) LAST.values().removeIf(t -> now - t > 1200 || t > now);   // players who left
            LAST.put(player.getUUID(), now);
            BlockPos pos = request.pos();
            // 0.1.11.3: only with a meter in hand (reach 16) or the suit's grid telemetry (24, Mk.II 36). Any client could
            // read the grids of other players through walls, within 64 blocks, without the tool.
            double reach = readingReach(player);
            if (reach <= 0 || !level.isLoaded(pos) || player.distanceToSqr(pos.getCenter()) > reach * reach) return;
            var be = level.getBlockEntity(pos);
            boolean network = NetworkWalker.isConductor(be) || NetworkWalker.isTransformer(be);
            if (be == null || (!network && NetworkWalker.categorize(be) == null)) return;
            scanned(player, pos);
            NetworkWalker.Result r = walkCached(level, pos, now);
            var reading = NetworkWalker.read(level, r);
            // 0.1.11.30: a cable's own flow, from the engine's per-conductor samples of this tick
            float flow = -1, peak = -1;
            if (NetworkWalker.isConductor(be)) {
                var own = EnergyNetGlobal.getNodeStats(level, pos);
                flow = own == null ? 0 : (float) own.energyIn();
                peak = own == null ? 0 : (float) own.voltage();
            }
            try {
                if (player.connection != null && player.connection.hasChannel(Reply.TYPE))
                    PacketDistributor.sendToPlayer(player, new Reply(pos, (float) reading.voltage(), (float) reading.throughput(),
                        r.conductors, r.devices.size(), reading.ratedPacket(), network, flow, peak, r.idleConductors));
            } catch (RuntimeException ignored) { }
        });
    }

    private static final Map<UUID, long[]> SCANNED = new HashMap<>();

    /**
     * 0.1.11.333: a grid telemetry wearer read a block other than the last one: the players near see a scan from the visor
     * ({@code FX_TELEMETRY_SCAN}); so does the same block after a second away. The meter in hand shows nothing. Returns true when it was a new block.
     */
    static boolean scanned(ServerPlayer player, BlockPos pos) {
        int tier = SuitModules.tier(player,
            SuitModuleType.GRID_TELEMETRY);
        if (tier <= 0 || !SuitModules.isActive(player,
            SuitModuleType.GRID_TELEMETRY)) return false;
        long now = player.level().getGameTime();
        long[] last = SCANNED.put(player.getUUID(), new long[] {pos.asLong(), now});
        // the same block read again within a second (the requests come every half second while it is in view) is no new scan
        if (last != null && last[0] == pos.asLong() && now - last[1] <= 20 && now >= last[1]) return false;
        if (SCANNED.size() > 256) SCANNED.clear();
        NanoPackets.broadcast(player, new NanoPackets.Fx(
            player.getId(), NanoPackets.FX_TELEMETRY_SCAN, pos.getX(), pos.getY(), pos.getZ(),
            tier, 0, 0, new int[0], new float[0]), 32);
        return true;
    }

    /** 0.1.11.3: the distance this player may read a grid from (0 = not at all). */
    public static double readingReach(ServerPlayer player) {
        if (player.getMainHandItem().getItem() instanceof IEUMeterItem
                || player.getOffhandItem().getItem() instanceof IEUMeterItem) return 16;
        int telemetry = SuitModules.tier(player,
            SuitModuleType.GRID_TELEMETRY);
        return telemetry >= 2 ? 38 : telemetry == 1 ? 26 : 0;
    }

    public static void handleReply(Reply reply, IPayloadContext context) {
        if (FMLEnvironment.dist != Dist.CLIENT) return;
        context.enqueueWork(() -> latest = reply);
    }
}
