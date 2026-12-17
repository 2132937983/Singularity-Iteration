// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.split;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import java.util.Arrays;

/**
 * 0.1.11.241 (SlashBlade collab R3): entities whose models break up into small tiles that drift off and glow in {@code rgb},
 * server to client. An entity that cannot be shown so (see {@code EntitySplits}) dies as usual.
 */
public record EntityShatterPacket(int[] ids, int rgb) implements CustomPacketPayload {
    public static final Type<EntityShatterPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "entity_shatter"));

    /** Set on the client by {@code EntityShatters}. */
    public static volatile Consumer<EntityShatterPacket> HOOK;

    public static final StreamCodec<RegistryFriendlyByteBuf, EntityShatterPacket> CODEC = StreamCodec.of(
        (buf, p) -> {
            buf.writeVarIntArray(p.ids.length <= EntitySplitPacket.MAX ? p.ids : Arrays.copyOf(p.ids, EntitySplitPacket.MAX));
            buf.writeInt(p.rgb);
        },
        buf -> new EntityShatterPacket(buf.readVarIntArray(EntitySplitPacket.MAX), buf.readInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(TYPE, CODEC, (p, c) -> {
            if (FMLEnvironment.dist != Dist.CLIENT) return;
            c.enqueueWork(() -> {
                Consumer<EntityShatterPacket> hook = HOOK;
                if (hook != null) hook.accept(p);
            });
        });
    }
}
