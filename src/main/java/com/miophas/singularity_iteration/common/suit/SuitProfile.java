// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

import com.miophas.singularity_iteration.common.suit.nano.NanoCoreState;
import com.miophas.singularity_iteration.common.suit.nano.NanoSuit;
import com.miophas.singularity_iteration.common.suit.rule.AutoScheme;
import com.miophas.singularity_iteration.common.suit.rule.Discipline;
import com.miophas.singularity_iteration.common.suit.rule.Overdraft;
import com.miophas.singularity_iteration.common.suit.rule.Reflex;
import com.miophas.singularity_iteration.common.suit.rule.Scheme;
import com.miophas.singularity_iteration.common.suit.rule.Totality;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * Player attachment (0.1.11.447): how the wearer runs the suit. Which scheme is on, the focus and the two action keys of each
 * scheme, and what the suit may do by itself. Which units run in a scheme is stored on the pieces ({@link SchemeBook}).
 *
 * <p>The server owns it; the wearer's client holds a copy that {@code SuitControl.Sync} fills.
 */
public final class SuitProfile {
    /** What the wearer set for one scheme; "" is the default of the scheme, or an automatic key. */
    public static final class Setup {
        public String focus = "", second = "", primary = "", secondary = "";

        private static final Codec<Setup> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("focus", "").forGetter(s -> s.focus),
            Codec.STRING.optionalFieldOf("second", "").forGetter(s -> s.second),
            Codec.STRING.optionalFieldOf("primary", "").forGetter(s -> s.primary),
            Codec.STRING.optionalFieldOf("secondary", "").forGetter(s -> s.secondary)
        ).apply(i, (focus, second, primary, secondary) -> {
            Setup s = new Setup();
            s.focus = focus;
            s.second = second;
            s.primary = primary;
            s.secondary = secondary;
            return s;
        }));
    }

    // ---------------------------------------------------------------- saved
    public Scheme scheme = Scheme.COMBAT;
    private final Setup[] setups = new Setup[Scheme.COUNT];
    public int reflexes = Reflex.defaults();
    /** The eclipse form: when it last began. */
    public final Totality totality = new Totality();
    /** 0.1.11.450: the pool of the deflector as it was left ({@link SuitShield}; below 0: never charged), and the game time of the last hit. */
    float shieldPoints = -1;
    long shieldHit = Long.MIN_VALUE / 2, shieldSeen = Long.MIN_VALUE / 2;

    // ---------------------------------------------------------------- of the session
    public final Overdraft overdraft = new Overdraft();
    final AutoScheme auto = new AutoScheme();
    /** What is around the wearer, as a mask of {@code Duty.bit()}; everything until the suit first looked. */
    public int scene = ~0;
    /** The suit saves its last energy. */
    public boolean shed;
    /** Disciplines whose units work one level higher now, as a mask. */
    int resonance;
    private long resonanceTick = Long.MIN_VALUE;
    /** Units that unfold after a change of the scheme, and the game time at which they are ready. */
    private final Map<String, Long> deploying = new HashMap<>();
    /** Game time from which the scheme or the focus may change again (0.1.11.450: saved, a relog is no way round the pause). */
    public long readyAt = Long.MIN_VALUE / 2;
    /** Client: a copy arrived from the server. */
    boolean synced;
    /** Game time until which the wearer counts as fighting. */
    long fightingUntil = Long.MIN_VALUE / 2;
    /** Game time of the last charge of the hand; true while a suit piece is on (looked at once a second and on a change). */
    long fedAt;
    boolean worn;
    double lastX = Double.NaN, lastY, lastZ;
    /** Per tick, the level of each unit on the server (index = ordinal, -1 = not read yet). */
    private final int[] levels = new int[SuitModuleType.VALUES.length];
    private long levelsTick = Long.MIN_VALUE;
    int sentHash;
    int syncTimer;

    public SuitProfile() {
        for (int i = 0; i < setups.length; i++) setups[i] = new Setup();
    }

    public static final Codec<SuitProfile> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.STRING.optionalFieldOf("scheme", Scheme.COMBAT.id).forGetter(p -> p.scheme.id),
        Codec.unboundedMap(Codec.STRING, Setup.CODEC).optionalFieldOf("setups", Map.of()).forGetter(p -> {
            Map<String, Setup> out = new HashMap<>();
            for (Scheme s : Scheme.VALUES) out.put(s.id, p.setup(s));
            return out;
        }),
        Codec.INT.optionalFieldOf("reflexes", Reflex.defaults()).forGetter(p -> p.reflexes),
        Codec.INT.optionalFieldOf("reflexes_known", 7).forGetter(p -> Reflex.VALUES.length),   // 0.1.11.450: seven before it
        Codec.LONG.optionalFieldOf("totality", Long.MIN_VALUE / 2).forGetter(p -> p.totality.start()),
        Codec.LONG.optionalFieldOf("totality_end", Long.MIN_VALUE).forGetter(p -> p.totality.end()),  // 0.1.11.450, like the rest: absent in older saves
        Codec.FLOAT.optionalFieldOf("shield", -1F).forGetter(p -> p.shieldPoints),
        Codec.LONG.optionalFieldOf("shield_hit", Long.MIN_VALUE / 2).forGetter(p -> p.shieldHit),
        Codec.LONG.optionalFieldOf("shield_seen", Long.MIN_VALUE / 2).forGetter(p -> p.shieldSeen),
        Codec.LONG.optionalFieldOf("ready_at", Long.MIN_VALUE / 2).forGetter(p -> p.readyAt)
    ).apply(i, (scheme, setups, reflexes, known, totality, ended, shield, shieldHit, shieldSeen, readyAt) -> {
        SuitProfile p = new SuitProfile();
        for (Scheme s : Scheme.VALUES) {
            if (s.id.equals(scheme)) p.scheme = s;
            Setup setup = setups.get(s.id);
            if (setup != null) p.setups[s.ordinal()] = setup;
        }
        p.reflexes = Reflex.upgraded(reflexes, known);
        p.totality.restore(totality, ended);
        p.shieldPoints = Float.isFinite(shield) ? shield : -1;
        p.shieldHit = shieldHit;
        p.shieldSeen = shieldSeen;
        p.readyAt = readyAt;
        return p;
    }));

    // ------------------------------------------------------------------ access

    /** The profile of a player (created on first use). */
    public static SuitProfile of(Player player) { return player.getData(SuitRegistry.SUIT_PROFILE); }

    /** The profile when there is one; on a client only after the server sent it. */
    @Nullable
    public static SuitProfile existing(Player player) {
        SuitProfile p = player.getExistingDataOrNull(SuitRegistry.SUIT_PROFILE);
        return p != null && player.level().isClientSide && !p.synced ? null : p;
    }

    public Setup setup(Scheme of) { return setups[of.ordinal()]; }

    /** The focus of a scheme: the wearer's choice, or the scheme's own. */
    public Discipline focus(Scheme of) { return pick(setup(of).focus, of.focus); }

    /** The second focus (it needs a compute core); never the same as the first. */
    @Nullable
    public Discipline second(Scheme of) {
        Discipline d = pick(setup(of).second, of.second);
        return d != focus(of) ? d : of.focus != d ? of.focus : null;
    }

    private static Discipline pick(String id, Discipline def) {
        Discipline d = Discipline.byId(id);
        return d == null ? def : d;
    }

    public boolean reflex(Reflex r) { return (reflexes & r.bit()) != 0; }

    // ------------------------------------------------------------------ units of the moment

    boolean deploying(String key, long now) {
        if (deploying.isEmpty()) return false;
        Long until = deploying.get(key);
        if (until == null) return false;
        if (until > now) return true;
        deploying.remove(key);
        return false;
    }

    void deploy(String key, long until) { deploying.put(key, until); }

    /** Keys that still unfold with the ticks left (for the sync and the views). */
    public Map<String, Integer> unfolding(long now) {
        if (deploying.isEmpty()) return Map.of();
        deploying.values().removeIf(until -> until <= now);
        Map<String, Integer> out = new HashMap<>();
        deploying.forEach((k, until) -> out.put(k, (int) Math.min(200, until - now)));
        return out;
    }

    /** True when the units of {@code d} work one level higher now. */
    public boolean resonates(Player player, @Nullable Discipline d) {
        return d != null && (resonance(player) & 1 << d.ordinal()) != 0;
    }

    /** The disciplines with a higher level, as a mask. The server works it out once a tick, a client takes what it was sent. */
    public int resonance(Player player) {
        if (player.level().isClientSide) return resonance;
        long now = player.level().getGameTime();
        if (resonanceTick != now) {
            resonanceTick = now;
            resonance = SuitSchemes.resonance(player, this, now);
        }
        return resonance;
    }

    /** The cached level of a unit for this tick, or -1. */
    int cachedLevel(int ordinal, long now) {
        if (levelsTick != now) {
            Arrays.fill(levels, -1);
            levelsTick = now;
        }
        return levels[ordinal];
    }

    int cacheLevel(int ordinal, int level) { return levels[ordinal] = level; }

    /** 0.1.11.450: times that lie ahead of the clock come from another world, or from one whose clock was set back: they are over. */
    void check(long now) {
        totality.check(now);
        if (shieldHit > now) shieldHit = now;
        if (shieldSeen > now) shieldSeen = now;
        if (readyAt > now + SuitSchemes.SWITCH_GAP) readyAt = now;
    }

    /** The suit changed within the tick: what was read before does not count any more. */
    public void changed() {
        levelsTick = Long.MIN_VALUE;
        resonanceTick = Long.MIN_VALUE;
        sentHash = 0;
    }

    /** A cooldown that starts at {@code now}: half as long in the totality. */
    public int cooldown(int ticks, long now) { return totality.running(now) ? Totality.cooldown(ticks) : ticks; }

    /** The wearer fights (a hit from or to somebody hostile in the last seconds). */
    public void fighting(long now) { fightingUntil = now + 100; }
    public boolean isFighting(long now) { return now < fightingUntil; }

    /** The keys of the running scheme live in the nano core state (the key code reads them there). */
    void storeKeys(Player player) {
        NanoCoreState keys = NanoSuit.state(player);
        setup(scheme).primary = keys.primary;
        setup(scheme).secondary = keys.secondary;
    }

    void loadKeys(Player player) {
        NanoCoreState keys = NanoSuit.state(player);
        keys.primary = setup(scheme).primary;
        keys.secondary = setup(scheme).secondary;
        keys.dirty();
    }

    /** Client: everything the server said. */
    void accept(SuitControl.Sync sync, long now) {
        synced = true;
        scheme = Scheme.byIndex(sync.scheme());
        List<String> text = new ArrayList<>(sync.setups());
        for (Scheme s : Scheme.VALUES) {
            int at = s.ordinal() * 4;
            if (text.size() < at + 4) break;
            Setup setup = setup(s);
            setup.focus = text.get(at);
            setup.second = text.get(at + 1);
            setup.primary = text.get(at + 2);
            setup.secondary = text.get(at + 3);
        }
        reflexes = sync.reflexes();
        scene = sync.scene();
        shed = sync.shed();
        resonance = sync.resonance();
        readyAt = now + sync.ready();
        deploying.clear();
        sync.deploying().forEach((k, left) -> deploying.put(k, now + left));
        totality.show(sync.totalityLeft(), sync.totalityDark(), sync.totalityWait(), now);
    }
}
