package com.miophas.singularity_iteration.common.menu.tool;

import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.energy.PowerDiagnosis;
import java.util.HashMap;
import java.util.Map;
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

/**
 * 0.1.11.277: "why no power". Client -> server: why the machine at {@code pos} has the power it has (an open machine screen
 * or the EU meter asks once a second). Server -> client: the {@link PowerDiagnosis.Result}. A player may ask about a block
 * within 8 blocks while a screen is open, or within the meter's reach; requests are rate limited per player.
 */
public final class PowerReasonPacket {
    private PowerReasonPacket() {}

    public record Request(BlockPos pos) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "power_reason_request"));
        public static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.of((b, p) -> b.writeBlockPos(p.pos), b -> new Request(b.readBlockPos()));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Reply(BlockPos pos, PowerDiagnosis.Result result) implements CustomPacketPayload {
        public static final Type<Reply> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "power_reason_reply"));
        public static final StreamCodec<FriendlyByteBuf, Reply> CODEC = StreamCodec.of(
            (b, p) -> { b.writeBlockPos(p.pos); PowerDiagnosis.Result.CODEC.encode(b, p.result); },
            b -> new Reply(b.readBlockPos(), PowerDiagnosis.Result.CODEC.decode(b)));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Requests a player may send a second (a screen and the meter at once, with room to spare). */
    static final int PER_SECOND = 4;
    private static final EntityState<long[]> LAST = EntityState.kept();

    public static void handleRequest(Request request, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) return;
            long now = level.getGameTime();
            long[] window = LAST.getOrCreate(player, () -> new long[] {Long.MIN_VALUE, 0});
            if (window[0] == Long.MIN_VALUE || now - window[0] >= 20 || now < window[0]) { window[0] = now; window[1] = 0; }
            if (++window[1] > PER_SECOND) return;
            BlockPos pos = request.pos();
            double reach = Math.max(MeterHudPacket.readingReach(player), player.containerMenu != player.inventoryMenu ? 8 : 0);
            if (reach <= 0 || !level.isLoaded(pos) || player.distanceToSqr(pos.getCenter()) > reach * reach) return;
            PowerDiagnosis.Result result = PowerDiagnosis.diagnose(level, pos);
            if (result == null) return;
            try {
                if (player.connection != null && player.connection.hasChannel(Reply.TYPE))
                    PacketDistributor.sendToPlayer(player, new Reply(pos, result));
            } catch (RuntimeException ignored) { }
        });
    }

    /** Client: the last answers, by position. */
    private static final Map<Long, Answer> ANSWERS = new HashMap<>();
    public record Answer(long at, PowerDiagnosis.Result result) {}

    public static void handleReply(Reply reply, IPayloadContext context) {
        if (FMLEnvironment.dist != Dist.CLIENT) return;
        context.enqueueWork(() -> {
            if (ANSWERS.size() > 64) ANSWERS.clear();
            ANSWERS.put(reply.pos().asLong(), new Answer(System.currentTimeMillis(), reply.result()));
        });
    }

    /** Client: the world is gone; the positions mean other blocks in the next one. */
    public static void forget() { ANSWERS.clear(); }

    /** Client: the last answer for {@code pos} (null before the first). */
    public static Answer answer(BlockPos pos) { return ANSWERS.get(pos.asLong()); }
}
