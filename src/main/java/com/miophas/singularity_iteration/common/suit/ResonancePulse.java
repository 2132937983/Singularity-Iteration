// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import com.miophas.singularity_iteration.common.client.suit.ResonanceFieldClient;
import java.util.Arrays;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;

/**
 * 0.1.11.329 (quantum module look, the demo choice "resonance shell"): what the resonance field did this tick, for the players
 * near the wearer. A tick in which the field breaks blocks sends their positions and states; while the wearer walks with
 * the field on and nothing breaks, a bare pulse every {@link #ALIVE_EVERY} ticks keeps the shell and the hum going. The
 * client draws the shell where it meets the rock, lets each broken block tremble and crack for {@link #TREMBLE_TICKS} ticks
 * as an afterimage, then streams its shards into the wearer's waist ({@code ResonanceFieldClient}). Only the look: the
 * blocks are gone on the server at once, as before.
 */
public record ResonancePulse(int wearer, boolean mk2, long[] blocks, int[] states) implements CustomPacketPayload {
    public static final Type<ResonancePulse> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "resonance_pulse"));
    /** Players this far from the wearer get the pulse (blocks). */
    public static final double RANGE = 48;
    /** A bare pulse every this many ticks while the field is on and nothing breaks. */
    public static final int ALIVE_EVERY = 4;
    /** The afterimage of a broken block trembles this long before it shatters (0.15 s). */
    public static final int TREMBLE_TICKS = 3;
    /** At most this many blocks in one pulse (the Mk.II breaks 9 a tick). */
    public static final int MAX_BLOCKS = 16;

    public static final StreamCodec<ByteBuf, ResonancePulse> CODEC = StreamCodec.of((b, p) -> {
        FriendlyByteBuf f = new FriendlyByteBuf(b);
        f.writeVarInt(p.wearer);
        f.writeBoolean(p.mk2);
        int n = Math.min(MAX_BLOCKS, Math.min(p.blocks.length, p.states.length));
        f.writeVarInt(n);
        for (int i = 0; i < n; i++) { f.writeLong(p.blocks[i]); f.writeVarInt(p.states[i]); }
    }, b -> {
        FriendlyByteBuf f = new FriendlyByteBuf(b);
        int wearer = f.readVarInt();
        boolean mk2 = f.readBoolean();
        int n = f.readVarInt();
        if (n < 0 || n > MAX_BLOCKS) throw new IllegalArgumentException("resonance pulse with " + n + " blocks");
        long[] blocks = new long[n];
        int[] states = new int[n];
        for (int i = 0; i < n; i++) { blocks[i] = f.readLong(); states[i] = f.readVarInt(); }
        return new ResonancePulse(wearer, mk2, blocks, states);
    });

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    /** Sends the pulse of {@code wearer} to the players near it that can take it. */
    public static void send(ServerLevel level, ServerPlayer wearer, boolean mk2, long[] blocks, int[] states, int n) {
        ResonancePulse pulse = new ResonancePulse(wearer.getId(), mk2, Arrays.copyOf(blocks, n), Arrays.copyOf(states, n));
        for (ServerPlayer sp : level.players()) {
            // a client without this mod (or a test's mock player) has no channel for it
            if (sp.distanceToSqr(wearer) > RANGE * RANGE || sp.connection == null || !sp.connection.hasChannel(TYPE)) continue;
            PacketDistributor.sendToPlayer(sp, pulse);
        }
    }

    public static void handle(ResonancePulse pulse, IPayloadContext context) {
        if (FMLEnvironment.dist != Dist.CLIENT) return;
        context.enqueueWork(() -> ResonanceFieldClient.play(pulse));
    }

    /**
     * The light of the shell on a rock face {@code d} blocks from the waist, for a field of radius {@code r}: full on the
     * sphere, fading to nothing 0.9 blocks inside and 1.2 outside (the field reaches a little into the wall around the
     * tunnel). 0 outside that band.
     */
    public static float shell(double d, double r) {
        double off = d - r;
        if (off < -0.9 || off > 1.2) return 0;
        double k = off < 0 ? 1 + off / 0.9 : 1 - off / 1.2;
        return (float) (k * k);
    }

    /**
     * The Mk.II gold band: a dash on a rock face {@code d} blocks from the waist at the heading {@code angle} (radians around
     * the wearer), 0.5 to 1.3 blocks outside the shell, sixteen dashes around.
     */
    public static boolean goldDash(double d, double r, double angle) {
        double off = d - r;
        if (off < 0.5 || off > 1.3) return false;
        double seg = (angle / (Math.PI * 2) + 1) * 16;
        return ((int) Math.floor(seg)) % 2 == 0;
    }
}
