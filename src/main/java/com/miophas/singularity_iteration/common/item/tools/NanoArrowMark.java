// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.item.tools;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 0.1.11.328 (bow audit B-10): a nano bow arrow's flags reach the clients. They lived in the arrow's persistent data on the
 * server only, so a client could not tell a nano arrow from any other and drew no trail. Sent to each player as it starts
 * to see the arrow (after the arrow's spawn packet). 0.1.11.354: and its bow mode.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
public record NanoArrowMark(int entity, boolean over, byte mode) implements CustomPacketPayload {
    public static final Type<NanoArrowMark> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "nano_arrow_mark"));
    public static final StreamCodec<ByteBuf, NanoArrowMark> CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, NanoArrowMark::entity, ByteBufCodecs.BOOL, NanoArrowMark::over, ByteBufCodecs.BYTE, NanoArrowMark::mode,
        NanoArrowMark::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    @SubscribeEvent
    static void onStartTracking(PlayerEvent.StartTracking event) {
        if (!(event.getTarget() instanceof AbstractArrow arrow) || !(event.getEntity() instanceof ServerPlayer player)) return;
        var data = arrow.getPersistentData();
        if (!data.getBooleanOr(mio_icif_nano_bow.ARROW_TAG, false) || player.connection == null || !player.connection.hasChannel(TYPE)) return;
        PacketDistributor.sendToPlayer(player, new NanoArrowMark(arrow.getId(), data.getBooleanOr(mio_icif_nano_bow.OVER_TAG, false),
            data.getByteOr(NanoBowMode.ARROW_TAG, (byte) 0)));
    }

    public static void handle(NanoArrowMark mark, IPayloadContext context) {
        if (net.neoforged.fml.loading.FMLEnvironment.getDist() != net.neoforged.api.distmarker.Dist.CLIENT) return;
        context.enqueueWork(() -> com.miophas.singularity_iteration.common.client.item.NanoBowClient.mark(mark.entity(), mark.over(), mark.mode()));
    }
}
