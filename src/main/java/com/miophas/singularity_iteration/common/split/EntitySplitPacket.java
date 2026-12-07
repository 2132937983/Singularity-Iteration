// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.split;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * 0.1.11.239 (SlashBlade collab R1): a cut through entities, server to client, as a plane (a point and its normal).
 * {@code killed}: entities the cut killed; their models split along the plane (bosses, and models that cannot be cut, show a
 * glowing seam instead). {@code wounded}: entities that live on; they show the seam.
 */
public record EntitySplitPacket(Vec3 point, Vec3 normal, int[] killed, int[] wounded) implements CustomPacketPayload {
    public static final Type<EntitySplitPacket> TYPE =
        new Type<>(Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "entity_split"));

    /** At most this many entities in each list. */
    public static final int MAX = 32;

    /** Set on the client by {@code EntitySplits}. */
    public static volatile Consumer<EntitySplitPacket> HOOK;

    public static final StreamCodec<RegistryFriendlyByteBuf, EntitySplitPacket> CODEC = StreamCodec.of(
        (buf, p) -> {
            Vec3.STREAM_CODEC.encode(buf, p.point);
            Vec3.STREAM_CODEC.encode(buf, p.normal);
            ids(buf, p.killed);
            ids(buf, p.wounded);
        },
        buf -> new EntitySplitPacket(Vec3.STREAM_CODEC.decode(buf), Vec3.STREAM_CODEC.decode(buf), buf.readVarIntArray(MAX), buf.readVarIntArray(MAX)));

    private static void ids(RegistryFriendlyByteBuf buf, int[] ids) {
        buf.writeVarIntArray(ids.length <= MAX ? ids : java.util.Arrays.copyOf(ids, MAX));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(TYPE, CODEC, (p, c) -> {
            if (FMLEnvironment.getDist() != Dist.CLIENT) return;
            c.enqueueWork(() -> {
                Consumer<EntitySplitPacket> hook = HOOK;
                if (hook != null) hook.accept(p);
            });
        });
    }
}
