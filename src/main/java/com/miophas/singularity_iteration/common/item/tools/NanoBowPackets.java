// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.item.tools;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import com.miophas.singularity_iteration.common.client.item.NanoBowClient;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;

/** 0.1.11.354 (bow modes): the mode pick (client to server) and the chain marks (server to clients). */
public final class NanoBowPackets {
    private NanoBowPackets() {}

    /** The held Nano Bow (main hand first), or empty. */
    public static ItemStack heldBow(Player player) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack s = player.getItemInHand(hand);
            if (s.getItem() instanceof mio_icif_nano_bow) return s;
        }
        return ItemStack.EMPTY;
    }

    /** Sets the mode of the held bow (a drawn bow is let go first, so a half-drawn shot does not change kind). */
    public static boolean pick(Player player, NanoBowMode mode) {
        ItemStack bow = heldBow(player);
        if (bow.isEmpty()) return false;
        if (player.isUsingItem() && player.getUseItem() == bow) player.stopUsingItem();
        NanoBowMode.set(bow, mode);
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.CROSSBOW_LOADING_END.value(),
            SoundSource.PLAYERS, 0.5F, 1.4F + mode.ordinal() * 0.06F);
        player.displayClientMessage(Component.translatable("message.mio_icif.nano_bow.mode", Component.translatable(mode.key())), true);
        return true;
    }

    /** Client to server: switch the held bow to {@code mode}. */
    public record Pick(byte mode) implements CustomPacketPayload {
        public static final Type<Pick> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "nano_bow_mode"));
        public static final StreamCodec<ByteBuf, Pick> CODEC = ByteBufCodecs.BYTE.map(Pick::new, Pick::mode);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

        public static void handle(Pick pick, IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) pick(player, NanoBowMode.byId(pick.mode()));
            });
        }
    }

    /** Kinds of {@link Fx}: the mark jumps from {@code a} to {@code b}; {@code a} is marked; the marks of {@code a} burst. */
    public static final byte ARC = 0, MARK = 1, BURST = 2;

    /** Server to clients near: a chain mark (entity ids). */
    public record Fx(byte kind, int a, int b) implements CustomPacketPayload {
        public static final Type<Fx> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "nano_bow_fx"));
        public static final StreamCodec<ByteBuf, Fx> CODEC = StreamCodec.composite(
            ByteBufCodecs.BYTE, Fx::kind, ByteBufCodecs.VAR_INT, Fx::a, ByteBufCodecs.VAR_INT, Fx::b, Fx::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

        public static void handle(Fx fx, IPayloadContext context) {
            if (FMLEnvironment.dist != Dist.CLIENT) return;
            context.enqueueWork(() -> NanoBowClient.fx(fx.kind(), fx.a(), fx.b()));
        }

        /** Sends to the players within 64 blocks of {@code x y z} that have this mod. */
        public static void send(ServerLevel level, double x, double y, double z, Fx fx) {
            for (ServerPlayer sp : level.players()) {
                if (sp.distanceToSqr(x, y, z) > 64 * 64 || sp.connection == null || !sp.connection.hasChannel(TYPE)) continue;
                PacketDistributor.sendToPlayer(sp, fx);
            }
        }
    }
}
