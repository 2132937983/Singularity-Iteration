// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.suit.rule.Discipline;
import com.miophas.singularity_iteration.common.suit.rule.Autonomy;
import com.miophas.singularity_iteration.common.suit.rule.Reflex;
import com.miophas.singularity_iteration.common.suit.rule.Scheme;
import com.miophas.singularity_iteration.common.util.PacketRateLimit;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Payloads of the scheme, the focus and the reflexes (0.1.11.447). The client asks, the server decides; everything a request
 * can change is a setting of the wearer and is checked again when it is used.
 */
public final class SuitControl {
    private SuitControl() {}

    /** SCHEME: switch to scheme {@code index}. */
    public static final byte SCHEME = 0;
    /** FOCUS, SECOND: {@code text} is a discipline id ("" the default of the scheme), {@code index} the scheme. */
    public static final byte FOCUS = 1, SECOND = 2;
    /** REFLEX: reflex {@code index}, text "1" on, "0" off. */
    public static final byte REFLEX = 3;
    /** ARRANGE: the suit arranges scheme {@code index} again on every worn piece (a change by hand is given up). */
    public static final byte ARRANGE = 4;
    /** UNIT: a unit of the armor slot {@code index} (0 head .. 3 feet) starts or stops; text = "1" or "0" + key. */
    public static final byte UNIT = 5;
    /** AUTONOMY: the level {@code index} (0.1.11.450). */
    public static final byte AUTONOMY = 6;

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, path); }

    public record Request(byte op, byte index, String text) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(id("suit_control"));
        public static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.of((b, p) -> {
            b.writeByte(p.op); b.writeByte(p.index); b.writeUtf(p.text, 280);
        }, b -> new Request(b.readByte(), b.readByte(), b.readUtf(280)));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

        public static Request scheme(Scheme s) { return new Request(SCHEME, (byte) s.ordinal(), ""); }
        public static Request focus(Scheme s, Discipline d) { return new Request(FOCUS, (byte) s.ordinal(), d.id); }
        public static Request second(Scheme s, Discipline d) { return new Request(SECOND, (byte) s.ordinal(), d.id); }
        public static Request reflex(Reflex r, boolean on) { return new Request(REFLEX, (byte) r.ordinal(), on ? "1" : "0"); }
        public static Request autonomy(Autonomy a) { return new Request(AUTONOMY, (byte) a.ordinal(), ""); }
        public static Request unit(int slot, String key, boolean on) { return new Request(UNIT, (byte) slot, (on ? "1" : "0") + key); }
        public static Request arrange(Scheme s) { return new Request(ARRANGE, (byte) s.ordinal(), ""); }
    }

    /**
     * Server to client (the wearer): the profile. Sent on change and every 2 s while a suit piece is worn.
     *
     * @param setups      focus, second focus, primary and secondary key of each scheme, in a row
     * @param ready       ticks until the scheme may change again
     * @param deploying   units that unfold, with the ticks left
     * @param totalityDark ticks the suit stays dark after it (0.1.11.450)
     * @param totalityWait ticks until the eclipse form may begin again (0 while it runs)
     */
    public record Sync(int scheme, List<String> setups, int reflexes, int scene, boolean shed, int resonance, int ready, Map<String, Integer> deploying,
                       int totalityLeft, int totalityDark, int totalityWait) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(id("suit_profile"));
        private static final StreamCodec<ByteBuf, List<String>> TEXTS = ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(32));
        private static final StreamCodec<ByteBuf, Map<String, Integer>> UNITS = ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT, 64);
        public static final StreamCodec<FriendlyByteBuf, Sync> CODEC = StreamCodec.of((b, p) -> {
            b.writeVarInt(p.scheme); TEXTS.encode(b, p.setups); b.writeVarInt(p.reflexes); b.writeVarInt(p.scene & 0xFFFF); b.writeBoolean(p.shed);
            b.writeVarInt(p.resonance); b.writeVarInt(p.ready); UNITS.encode(b, p.deploying); b.writeVarInt(p.totalityLeft); b.writeVarInt(p.totalityDark); b.writeVarInt(p.totalityWait);
        }, b -> new Sync(b.readVarInt(), TEXTS.decode(b), b.readVarInt(), b.readVarInt(), b.readBoolean(), b.readVarInt(), b.readVarInt(), UNITS.decode(b),
            b.readVarInt(), b.readVarInt(), b.readVarInt()));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToServer(Request.TYPE, Request.CODEC, (p, c) -> c.enqueueWork(() -> {
            if (c.player() instanceof ServerPlayer player && PacketRateLimit.allow(player, PacketRateLimit.SUIT_CONTROL)) handle(player, p);
        }));
        registrar.playToClient(Sync.TYPE, Sync.CODEC, (p, c) -> {
            if (FMLEnvironment.dist != Dist.CLIENT) return;
            c.enqueueWork(() -> SuitProfile.of(c.player()).accept(p, c.player().level().getGameTime()));
        });
    }

    static void handle(ServerPlayer player, Request p) {
        switch (p.op()) {
            case SCHEME -> { if (inRange(p.index(), Scheme.COUNT)) SuitSchemes.select(player, Scheme.byIndex(p.index()), true); }
            case FOCUS, SECOND -> { if (inRange(p.index(), Scheme.COUNT)) SuitSchemes.focus(player, Scheme.byIndex(p.index()), p.text(), p.op() == SECOND); }
            case REFLEX -> { if (inRange(p.index(), Reflex.VALUES.length)) SuitSchemes.reflex(player, Reflex.VALUES[p.index()], "1".equals(p.text())); }
            case AUTONOMY -> { if (inRange(p.index(), Autonomy.VALUES.length)) SuitSchemes.autonomy(player, Autonomy.VALUES[p.index()]); }
            case ARRANGE -> { if (inRange(p.index(), Scheme.COUNT)) SuitSchemes.arrange(player, Scheme.byIndex(p.index())); }
            case UNIT -> {
                if (inRange(p.index(), SuitEnergyPool.ARMOR_SLOTS.length) && p.text().length() > 1)
                    SuitSchemes.unit(player, SuitEnergyPool.ARMOR_SLOTS[p.index()], p.text().substring(1), p.text().charAt(0) == '1');
            }
            default -> { }
        }
    }

    private static boolean inRange(int index, int count) { return index >= 0 && index < count; }

    /** Server, each tick: the profile to the wearer when something changed. */
    static void sync(ServerPlayer player, SuitProfile p, long now) {
        if (++p.syncTimer < 2) return;
        Map<String, Integer> deploying = p.unfolding(now);
        int hash = SyncHash.START;
        hash = SyncHash.add(hash, p.scheme.ordinal());
        hash = SyncHash.add(hash, p.reflexes);
        hash = SyncHash.add(hash, p.scene & 0xFFFF);
        hash = SyncHash.add(hash, p.shed);
        hash = SyncHash.add(hash, p.resonance(player));
        hash = SyncHash.add(hash, deploying.size());
        hash = SyncHash.add(hash, p.totality.phase(now).ordinal());
        if (hash == p.sentHash && p.syncTimer < 40) return;
        p.syncTimer = 0;
        p.sentHash = hash;
        List<String> setups = new ArrayList<>(Scheme.COUNT * 4);
        for (Scheme s : Scheme.VALUES) {
            var setup = p.setup(s);
            setups.add(setup.focus);
            setups.add(setup.second);
            setups.add(setup.primary);
            setups.add(setup.secondary);
        }
        SuitPackets.send(player, new Sync(p.scheme.ordinal(), setups, p.reflexes, p.scene, p.shed, p.resonance(player),
            (int) Math.max(0, Math.min(1200, p.readyAt - now)), deploying, p.totality.left(now), p.totality.darkLeft(now), p.totality.running(now) ? 0 : p.totality.untilReady(now)));
    }
}
