package com.miophas.singularity_iteration.common.menu.tool;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.bastion.sight.SightService;
import com.miophas.singularity_iteration.common.energy.MachineDiagnosis;
import com.miophas.singularity_iteration.common.menu.wiring.EnergyTerminalMenu;
import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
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
 * 0.1.11.277: "why no power"; 0.1.11.446: "why does it stand". Client -> server: why the machine at {@code pos} does what it does
 * (an open machine window or the EU meter asks once a second). Server -> client: the {@link MachineDiagnosis.Answer}. A player may
 * ask about a block within 8 blocks while a window is open, within the meter's reach, in the list of the open energy terminal, or (0.1.11.470) before
 * his eyes while the lattice view is open;
 * requests are rate limited per player.
 */
public final class DiagnosisPacket {
    private DiagnosisPacket() {}

    public record Request(BlockPos pos) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "diagnosis_request"));
        public static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.of((b, p) -> b.writeBlockPos(p.pos), b -> new Request(b.readBlockPos()));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Reply(BlockPos pos, MachineDiagnosis.Answer answer) implements CustomPacketPayload {
        public static final Type<Reply> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "diagnosis_reply"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Reply> CODEC =
            StreamCodec.composite(BlockPos.STREAM_CODEC, Reply::pos, MachineDiagnosis.Answer.CODEC, Reply::answer, Reply::new);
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
            boolean near = reach > 0 && player.distanceToSqr(pos.getCenter()) <= reach * reach;
            boolean listed = player.containerMenu instanceof EnergyTerminalMenu menu && menu.blockEntity != null && menu.blockEntity.has(pos);
            if (!near && !listed && !SightService.sees(player, pos) || !level.isLoaded(pos)) return;
            MachineDiagnosis.Answer answer = MachineDiagnosis.of(level, pos);
            if (answer == null) return;
            try {
                if (player.connection != null && player.connection.hasChannel(Reply.TYPE))
                    PacketDistributor.sendToPlayer(player, new Reply(pos, answer));
            } catch (RuntimeException ignored) { }
        });
    }

    /** Client: the last answers, by position. */
    private static final Map<Long, Dated> ANSWERS = new HashMap<>();
    public record Dated(long at, MachineDiagnosis.Answer answer) {}

    public static void handleReply(Reply reply, IPayloadContext context) {
        if (FMLEnvironment.dist != Dist.CLIENT) return;
        context.enqueueWork(() -> remember(reply.pos(), reply.answer()));
    }

    /** Client: {@code answer} is the newest one for {@code pos}. */
    public static void remember(BlockPos pos, MachineDiagnosis.Answer answer) {
        if (ANSWERS.size() > 64) ANSWERS.clear();
        ANSWERS.put(pos.asLong(), new Dated(System.currentTimeMillis(), answer));
    }

    /** Client: the world is gone; the positions mean other blocks in the next one. */
    public static void forget() { ANSWERS.clear(); }

    /** Client: the last answer for {@code pos} (null before the first). */
    public static Dated answer(BlockPos pos) { return ANSWERS.get(pos.asLong()); }
}
