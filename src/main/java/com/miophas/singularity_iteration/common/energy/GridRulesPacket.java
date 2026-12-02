package com.miophas.singularity_iteration.common.energy;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.core.runtime.energy.engine.FairShareDistributor;
import com.miophas.singularity_iteration.core.runtime.energy.engine.IndependentEnergyMode;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.279: the grid rules of the server that a client shows (for now the line loss model, which the cable tooltip
 * names). The common config is not synced by NeoForge, so without this a client on a dedicated server read its own file.
 * Sent at login and after the server's config reloads; the client forgets it at logout.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
public record GridRulesPacket(boolean proportional) implements CustomPacketPayload {
    public static final Type<GridRulesPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "grid_rules"));
    public static final StreamCodec<FriendlyByteBuf, GridRulesPacket> CODEC = StreamCodec.of(
        (b, p) -> b.writeBoolean(p.proportional), b -> new GridRulesPacket(b.readBoolean()));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    /** The server's answer on this client, or null when not connected (or before the first packet). */
    @Nullable private static volatile FairShareDistributor.LineLoss serverLineLoss;

    /** The line loss model to show: the server's when known, else the local one. */
    public static FairShareDistributor.LineLoss shownLineLoss() {
        var server = serverLineLoss;
        return server != null ? server : IndependentEnergyMode.lineLoss();
    }

    /** Client logout. */
    public static void forget() { serverLineLoss = null; }

    private static GridRulesPacket current() {
        return new GridRulesPacket(IndependentEnergyMode.lineLoss() == FairShareDistributor.LineLoss.PROPORTIONAL);
    }

    public static void handle(GridRulesPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> serverLineLoss = packet.proportional
            ? FairShareDistributor.LineLoss.PROPORTIONAL : FairShareDistributor.LineLoss.LOSSLESS);
    }

    /** Sends the rules to every player, after the config changed on a running server. */
    public static void broadcast() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        var packet = current();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) send(player, packet);
    }

    /** Only to a client with the channel (a vanilla client or a fake player has none); send errors are ignored. */
    private static void send(ServerPlayer player, GridRulesPacket packet) {
        try {
            if (player.connection != null && player.connection.hasChannel(TYPE)) PacketDistributor.sendToPlayer(player, packet);
        } catch (RuntimeException ignored) { }
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) send(player, current());
    }
}
