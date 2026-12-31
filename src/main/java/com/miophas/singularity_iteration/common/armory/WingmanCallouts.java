// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.armory.mind.Frame;
import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import java.util.Locale;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import java.util.function.Consumer;

/**
 * 0.1.11.58 (gaze and Iron Man phase P6, decisions A / all four groups): short J.A.R.V.I.S.-style callouts of the
 * Wingmen, shown on the owner's screen as a subtitle line beside the squad HUD ({@code CalloutHud}) with a chirp. The
 * events: lock-on and kill; a piece badly damaged and the flight home for repairs; the reserve under a minute, the flight
 * home for low power and the escort speed it cannot pay; the owner hit, a projectile intercepted, a suit swap, an eject, a
 * catch, a deployment.
 *
 * <p>Not every event is said: one Wingman says at most one line every {@link #WINGMAN_GAP} ticks and the squad one every
 * {@link #SQUAD_GAP} ticks; urgent lines (repairs, low power, a catch, a suit-up) always go through.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
public final class WingmanCallouts {
    private WingmanCallouts() {}

    public enum Kind {
        LOCK, KILL, DAMAGED, REPAIR(true), RESERVE_LOW, LOW_POWER(true), SPEED_STARVED, OWNER_HIT, OWNER_HURT, INTERCEPT,
        SUITED(true), REJOINED, EJECTED, CAUGHT(true), RESCUE_SUIT(true), DEPLOYED,
        /** 0.1.11.304: low health, help wanted; shot down. */
        HELP(true), DOWN(true),
        /** 0.1.11.311: the squad finisher; the suit skills (arc discharge, gravity well, force field); a reserve suit flies in. */
        FINISHER(true), ARC, WELL, FIELD(true), REINFORCE(true),
        /** 0.1.11.312: promoted; the flight time is down to a minute, to 15 seconds; a piece is worn to a fifth; it finishes its fight before it goes home. */
        RANK_UP(true), POWER_60, POWER_15(true), WORN_SOON, FINISHING(true),
        /** 0.1.11.321: an energy weapon ran dry (it was a plain action bar line without the Wingman's name). */
        NO_CHARGE(true),
        /** 0.1.11.445: how an order gets on: it is there; nothing leads there; the target is lost; the friend it protects is down, or gone. */
        IN_POSITION, NO_WAY(true), LOST_TARGET(true), WARD_DOWN(true), WARD_LOST(true),
        /** 0.1.11.447: the totality of an eclipse suit. */
        TOTALITY(true),
        /** 0.1.11.450: it has a falling squadmate; its core runs again and it flies home by itself; it gives its owner of its charge. */
        GOT_MATE(true), AWAKE, FEED_YOU;

        public final boolean urgent;

        Kind() { this(false); }

        Kind(boolean urgent) { this.urgent = urgent; }

        public String key() { return "callout.mio_icif.wingman." + name().toLowerCase(Locale.ROOT); }
    }

    /** Ticks between two lines of one Wingman, and of the squad. */
    public static final int WINGMAN_GAP = 60, SQUAD_GAP = 30;
    /** 0.1.11.317 (T5): damage without an attacker (fire, a fall, drowning) said as "owner hurt" from this much on. */
    public static final float OWNER_HURT_MIN = 6;

    private static final EntityState<Long> LAST_SQUAD = EntityState.kept();

    /** True when a line may be said now. */
    public static boolean allow(long now, long lastWingman, long lastSquad, boolean urgent) {
        return urgent || now - lastWingman >= WINGMAN_GAP && now - lastSquad >= SQUAD_GAP;
    }

    /** The callout payload: the line and whether it is urgent (a sharper chirp, a warm colour). */
    public record Line(Component text, boolean urgent, int kind, int who) implements CustomPacketPayload {
        /** 0.1.11.317 (T5): {@code kind} the {@link Kind} ordinal, {@code who} the squad label number (1 for W1), so kills merge. */
        public Line(Component text, boolean urgent) { this(text, urgent, -1, 0); }

        public boolean kill() { return kind == Kind.KILL.ordinal(); }

        public static final Type<Line> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "wingman_callout"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Line> CODEC = StreamCodec.composite(
            ComponentSerialization.TRUSTED_STREAM_CODEC, Line::text, ByteBufCodecs.BOOL, Line::urgent, ByteBufCodecs.VAR_INT, Line::kind,
            ByteBufCodecs.VAR_INT, Line::who, Line::new);

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client hook (set by the client setup). */
    public static volatile Consumer<Line> HOOK;

    /** {@code w} says {@code kind} to its owner (when the limits allow); its squad label ("W1"..) is the first argument. */
    public static boolean say(WingmanEntity w, Kind kind, Object... args) {
        ServerPlayer owner = w.ownerPlayer();
        if (owner == null) return false;
        long now = w.level().getGameTime();
        if (!allow(now, w.lastCallout, LAST_SQUAD.getOrDefault(owner, Long.MIN_VALUE / 2), kind.urgent)) return false;
        return send(w, owner, kind, now, args);
    }

    /**
     * 0.1.11.302 (Wingman combat batch 1): a kill is always said, whatever the limits (before, the lock-on line just before
     * it often took its place); kills of one Wingman closer than {@link WingmanImpact#KILL_LINE_GAP} ticks are one line.
     */
    public static boolean sayKill(WingmanEntity w, Component name) {
        ServerPlayer owner = w.ownerPlayer();
        if (owner == null) return false;
        long now = w.level().getGameTime();
        if (now - w.lastKillLine < WingmanImpact.KILL_LINE_GAP) return false;
        w.lastKillLine = now;
        return send(w, owner, Kind.KILL, now, name);
    }

    /** 0.1.11.450: a part of its suit is badly worn; one that has failed is said whatever else is. */
    static void damaged(WingmanEntity w, Frame.Part part, Frame.Stage stage) {
        ServerPlayer owner = w.ownerPlayer();
        if (owner == null || w.state() != WingmanEntity.ACTIVE) return;
        long now = w.level().getGameTime();
        if (!allow(now, w.lastCallout, LAST_SQUAD.getOrDefault(owner, Long.MIN_VALUE / 2), stage.worse(Frame.Stage.LIMITED))) return;
        send(w, owner, Kind.DAMAGED, now, Component.translatable(partKey(part)));
    }

    /** The name of a part of a Wingman's suit. */
    public static String partKey(Frame.Part part) { return "gui.mio_icif.wingman.part." + part.name().toLowerCase(Locale.ROOT); }

    private static boolean send(WingmanEntity w, ServerPlayer owner, Kind kind, long now, Object... args) {
        w.lastCallout = now;
        LAST_SQUAD.put(owner, now);
        Object[] all = new Object[args.length + 1];
        int who = Math.floorMod(w.set(), 32) + 1;
        all[0] = Component.literal("W" + who);   // as the squad HUD labels it
        System.arraycopy(args, 0, all, 1, args.length);
        Line line = new Line(Component.translatable(kind.key(), all), kind.urgent, kind.ordinal(), who);
        if (owner.connection != null && owner.connection.hasChannel(Line.TYPE)) PacketDistributor.sendToPlayer(owner, line);
        return true;
    }

    /** The owner was hurt: the nearest Wingman calls it (with the attacker when there is one). */
    @SubscribeEvent
    static void onOwnerHurt(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer owner) || event.getNewDamage() <= 0) return;
        WingmanEntity nearest = null;
        double best = 48 * 48;
        for (WingmanEntity w : WingmanService.of(owner)) {
            if (w.level() != owner.level() || w.state() != WingmanEntity.ACTIVE) continue;
            double d = w.distanceToSqr(owner);
            if (d < best) { best = d; nearest = w; }
        }
        if (nearest == null) return;
        @Nullable Entity attacker = event.getSource().getEntity();
        if (attacker != null && attacker != owner) say(nearest, Kind.OWNER_HIT, attacker.getName());
        // 0.1.11.317 (T5): a burn, a fall or a drowning tick is not called unless it hurts (standing in fire it was said every 1.5 s)
        else if (event.getNewDamage() >= OWNER_HURT_MIN) say(nearest, Kind.OWNER_HURT);
    }
}
