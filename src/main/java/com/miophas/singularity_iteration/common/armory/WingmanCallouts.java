// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import static com.miophas.singularity_iteration.common.armory.mind.Radio.Weight.*;

import com.miophas.singularity_iteration.common.armory.mind.Frame;
import com.miophas.singularity_iteration.common.armory.mind.Radio.Weight;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import org.jetbrains.annotations.Nullable;
import java.util.function.Consumer;

/**
 * 0.1.11.58 (gaze and Iron Man phase P6): what the Wingmen say to their owner, as a line beside the squad HUD ({@code CalloutHud}).
 *
 * <p>0.1.11.451: all of it goes over the {@link SquadRadio}. Each {@link Kind} says what it is worth, how long it is news, what it is
 * about and whether it comes with a sound: most lines are only read, so that a sound on the radio means something.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
public final class WingmanCallouts {
    private WingmanCallouts() {}

    /** The short mechanical words of the radio ({@code tac.*}). */
    public enum Tone { NONE, LOW, DRIVE, JAM, HIT, PHASE, RESCUE, CAUGHT, JOIN, HOME, RELIEF, RESERVE, ENTER, EXIT, WITHDRAW, HELP, DOWN, CRITICAL, WARD_DOWN }

    public enum Kind {
        LOCK, KILL, DAMAGED(ALERT, "trouble", Tone.HIT), REPAIR(ALERT, "leaves", Tone.WITHDRAW), RESERVE_LOW(NEWS, "power", Tone.LOW),
        LOW_POWER(ALERT, "leaves", Tone.LOW), SPEED_STARVED, OWNER_HIT, OWNER_HURT, INTERCEPT,
        SUITED(NEWS, "swap", Tone.NONE), REJOINED(NEWS, "swap", Tone.JOIN), EJECTED(NEWS, "swap", Tone.NONE), CAUGHT(RESCUE, "fall", Tone.CAUGHT),
        RESCUE_SUIT(RESCUE, "suit", Tone.RESCUE), DEPLOYED,
        /** 0.1.11.304: low health, help wanted; shot down. */
        HELP(ALERT, "trouble", Tone.HELP), DOWN(RESCUE, "trouble", Tone.DOWN),
        /** 0.1.11.311: the squad finisher; the suit skills (arc discharge, gravity well, force field); a reserve suit flies in. */
        FINISHER(NEWS, "attack", Tone.NONE), ARC, WELL, FIELD(NEWS, "field", Tone.NONE), REINFORCE(NEWS, "comes", Tone.RESERVE),
        /** 0.1.11.312: promoted; the flight time is down to a minute, to 15 seconds; a piece is worn to a fifth; it finishes its fight before it goes home. */
        RANK_UP(NEWS, "rank", Tone.NONE), POWER_60, POWER_15(ALERT, "power", Tone.CRITICAL), WORN_SOON, FINISHING(NEWS, "leaves", Tone.NONE),
        /** 0.1.11.321: an energy weapon ran dry (it was a plain action bar line without the Wingman's name). */
        NO_CHARGE(NEWS, "weapon", Tone.LOW),
        /** 0.1.11.445: how an order gets on: it is there; nothing leads there; the target is lost; the friend it protects is down, or gone. */
        IN_POSITION, NO_WAY(NEWS, "order", Tone.NONE), LOST_TARGET(NEWS, "order", Tone.NONE), WARD_DOWN(ALERT, "ward", Tone.WARD_DOWN), WARD_LOST(NEWS, "ward", Tone.NONE),
        /** 0.1.11.447: the totality of an eclipse suit. */
        TOTALITY(NEWS, "totality", Tone.ENTER),
        /** 0.1.11.450: it has a falling squadmate; its core runs again and it flies home by itself; it gives its owner of its charge. */
        GOT_MATE(RESCUE, "mate", Tone.CAUGHT), AWAKE(NEWS, "trouble", Tone.NONE), FEED_YOU(NEWS, "feed", Tone.NONE),
        /** 0.1.11.451: it flies after its falling owner; a thruster or the core has failed and it breaks off; it breaks off badly hurt; a part other than those has failed. */
        RESCUING(RESCUE, "fall", Tone.RESCUE), BREAK_DRIVE(ALERT, "leaves", Tone.DRIVE), BREAK_OFF(ALERT, "leaves", Tone.WITHDRAW), PART_FAILED(ALERT, "trouble", Tone.JAM),
        DRIVE_FAILED(ALERT, "trouble", Tone.DRIVE),
        /** 0.1.11.451: it guards the owner in place of one that fell out; all are at their owner's side again; the owner's eclipse is over, and the suit is dark, or not. */
        RELIEF(NEWS, "guard", Tone.RELIEF), ALL_BACK(NEWS, "squad", Tone.HOME), ECLIPSE_DARK(ALERT, "totality", Tone.PHASE), ECLIPSE_OVER(NEWS, "totality", Tone.EXIT);

        public final Weight weight;
        /** Later words about the same thing take the place of those that still wait. */
        final String about;
        public final Tone tone;
        /** Ticks after which it is no news any more. */
        final int lasts;

        Kind() { this(ASIDE, "aside", Tone.NONE); }

        Kind(Weight weight, String about, Tone tone) {
            this.weight = weight;
            this.about = about;
            this.tone = tone;
            lasts = weight == ALERT ? 100 : 140;   // a life waits too when two are in danger: it has to outlast the words before it
        }

        public boolean urgent() { return weight.compareTo(ALERT) >= 0; }
        public String key() { return "callout.mio_icif.wingman." + name().toLowerCase(Locale.ROOT); }
    }

    /** Ticks between two small lines of one Wingman. */
    public static final int WINGMAN_GAP = 60;
    /** 0.1.11.317 (T5): damage without an attacker (fire, a fall, drowning) said as "owner hurt" from this much on. */
    public static final float OWNER_HURT_MIN = 6;

    /**
     * What goes to the owner's client.
     *
     * @param urgent a warm colour
     * @param kind   the {@link Kind} ordinal: it knows its tone, and that kills merge
     * @param who    the squad label number (1 for W1), 0 for the suit itself
     * @param body   the entity that speaks, or -1: the radio has a direction
     */
    public record Line(Component text, boolean urgent, int kind, int who, int body) implements CustomPacketPayload {
        public boolean kill() { return kind == Kind.KILL.ordinal(); }
        public Kind what() { return kind >= 0 && kind < Kind.values().length ? Kind.values()[kind] : Kind.LOCK; }
        public Tone tone() { return what().tone; }

        /** 0.1.11.454: the number in the squad of the other one it speaks of (whose guard it took over), 0 when it names none. */
        public int other() {
            if (!(text.getContents() instanceof TranslatableContents said) || said.getArgs().length < 2 || !(said.getArgs()[1] instanceof Component name)
                || !(name.getContents() instanceof TranslatableContents number)) return 0;
            for (int who = 1; who <= 4; who++) if (number.getKey().equals(UNIT + who)) return who;
            return 0;
        }

        public static final Type<Line> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "wingman_callout"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Line> CODEC = StreamCodec.composite(
            ComponentSerialization.TRUSTED_STREAM_CODEC, Line::text, ByteBufCodecs.BOOL, Line::urgent, ByteBufCodecs.VAR_INT, Line::kind,
            ByteBufCodecs.VAR_INT, Line::who, ByteBufCodecs.VAR_INT, Line::body, Line::new);

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client hook (set by the client setup). */
    public static volatile Consumer<Line> HOOK;

    /** {@code w} says {@code kind} to its owner, now or in a moment. False when it will not be said. Its name in the squad is the first argument. */
    public static boolean say(WingmanEntity w, Kind kind, Object... args) { return say(w, kind, () -> !w.isRemoved(), args); }

    /** {@code still}: asked again right before it is said. */
    static boolean say(WingmanEntity w, Kind kind, BooleanSupplier still, Object... args) { return say(w, kind, still, () -> {}, args); }

    /** {@code told}: runs when it is said; one that waited and was no news any more was never said. */
    static boolean say(WingmanEntity w, Kind kind, BooleanSupplier still, Runnable told, Object... args) {
        ServerPlayer owner = w.ownerPlayer();
        if (owner == null) return false;
        long now = w.level().getGameTime();
        if (kind.weight == ASIDE && now - w.lastCallout < WINGMAN_GAP) return false;
        if (!SquadRadio.of(owner).say(owner, kind, w.callsign(), w.getId(), still, told, named(w, args))) return false;
        w.lastCallout = now;
        return true;
    }

    private static Object[] named(WingmanEntity w, Object... args) {
        Object[] all = new Object[args.length + 1];
        all[0] = unit(w.callsign());
        System.arraycopy(args, 0, all, 1, args.length);
        return all;
    }

    private static final String UNIT = "callout.mio_icif.wingman.unit.";

    /** "Number Two", as it is said; the display has W2. */
    static Component unit(int who) { return who >= 1 && who <= 4 ? Component.translatable(UNIT + who) : Component.literal(WingmanEntity.callsign(who)); }

    /**
     * 0.1.11.302 (Wingman combat batch 1): a kill is always shown, whatever else is said (it has no sound, thus it takes no time on the
     * radio); kills of one Wingman closer than {@link WingmanImpact#KILL_LINE_GAP} ticks are one line.
     */
    public static boolean sayKill(WingmanEntity w, Component name) {
        ServerPlayer owner = w.ownerPlayer();
        if (owner == null) return false;
        long now = w.level().getGameTime();
        if (now - w.lastKillLine < WingmanImpact.KILL_LINE_GAP) return false;
        w.lastKillLine = now;
        SquadRadio.send(owner, new Line(Component.translatable(Kind.KILL.key(), named(w, name)), false, Kind.KILL.ordinal(), w.callsign(), w.getId()));
        return true;
    }

    /** 0.1.11.450: a part of its suit is badly worn, or has failed. */
    static void damaged(WingmanEntity w, Frame.Part part, Frame.Stage stage) {
        if (w.state() != WingmanEntity.ACTIVE || !w.isAlive()) return;
        Kind kind = !w.frame.parts().failed(part) ? Kind.DAMAGED : drives(part) ? Kind.DRIVE_FAILED : Kind.PART_FAILED;
        say(w, kind, () -> w.isAlive() && w.state() == WingmanEntity.ACTIVE && w.frame.stage() != Frame.Stage.SOUND, Component.translatable(partKey(part)));
    }

    /** It flies on this part. */
    static boolean drives(Frame.Part part) { return part == Frame.Part.CORE || part == Frame.Part.LEFT || part == Frame.Part.RIGHT; }

    /** 0.1.11.451: it leaves the fight, or for home, because of what is broken. */
    static boolean breaksOff(WingmanEntity w, BooleanSupplier still) {
        return say(w, w.frame.spent() && drives(w.frame.parts().worst()) ? Kind.BREAK_DRIVE : Kind.BREAK_OFF, still);
    }

    /** The name of a part of a Wingman's suit. */
    public static String partKey(Frame.Part part) { return "gui.mio_icif.wingman.part." + part.name().toLowerCase(Locale.ROOT); }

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
