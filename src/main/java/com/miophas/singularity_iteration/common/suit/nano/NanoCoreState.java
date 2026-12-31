// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit.nano;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.Map;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;

/**
 * Player attachment (0.1.8.5): the nano core of one player. Saved: the heat, the two keys of the running scheme and since
 * 0.1.11.340 the burst cooldowns (a relog or death no longer clears them). Not saved: the running camouflage and the dash.
 *
 * <p>Heat is the one resource of the bursts (0.1.11.447: the reserve beside it is gone; it moved the other way and said the same
 * thing twice). Each burst heats the suit and is paid in EU; at the cap the suit overheats and the bursts lock until the heat
 * falls below the resume level.
 */
public final class NanoCoreState {
    /** Heat, 0..heat cap. */
    public float heat;
    /** 0.1.11.447: the heat cap of the last tick (0: not known yet). */
    float capWas;
    /** 0.1.11.447: game time of the last blow that carried heat away. */
    long ventAt = Long.MIN_VALUE / 2;
    public boolean overheated;
    /** Burst keys: unit key on the primary (V) and the secondary (B) key; "" = automatic. */
    public String primary = "", secondary = "";

    /** Remaining cooldown ticks by unit key. */
    public final Map<String, Integer> cooldown = new HashMap<>();
    /** Ticks the optical camouflage has run; 0 = off. */
    public int camoTicks;
    /** 0.1.11.340: the running camouflage is paid in quantum coherence (Living Nano Lining), not with heat. */
    public boolean camoLined;
    /** 0.1.11.340: game time of the last mesh hit sound (at most one every 4 ticks). */
    long meshSoundAt = -100;
    /** 0.1.11.447 coupling Momentum: the damage the mesh took since the last charged dash. */
    public float momentum;
    /** 0.1.11.447 coupling Ambush: the game time of a blow that came out of the camouflage. */
    long ambushAt = -1;
    /** 0.1.11.447: creatures the last recon cloud showed, and until when their machines answer the EMP from farther away. */
    final it.unimi.dsi.fastutil.ints.IntOpenHashSet scouted = new it.unimi.dsi.fastutil.ints.IntOpenHashSet();
    long scoutedUntil;
    /** Game time until which guidance locks on this player are broken (own EMP). */
    public long lockJamUntil;
    /** Game time until which this player's own guidance is scrambled (another player's EMP). */
    public long guidanceJamUntil;
    /** Ticks left of a Kinetic Dash (no fall damage while it runs). */
    public int dashTicks;
    /** 0.1.11.341: the fall distance at the start of the dash (it counts again after the dash). */
    public float dashFall;
    /** HF sync level last tick (0 = none). */
    int hfLevel;
    /** 0.1.11.447: part of the mining speed that the lattice adds to the electric tool in the hand; read every 5 ticks. */
    double toolDrive;
    boolean modifiersOn;

    // ---------------------------------------------------------------- 0.1.8.6
    /** Ticks the kinetic armor mesh still runs; its length when it started. */
    public int meshTicks, meshMax;
    /** Ticks the recon glow still runs (HUD); its length. */
    public int reconTicks, reconMax;
    /** Game time of the last damage taken (self-repair waits for 5 s of quiet). */
    public long lastHit;
    /** 0.1.11.330: the self-repair is under way (not saved), and the game time it started (its steps count from there). */
    public boolean repairing;
    public long repairSince;
    /** 0.1.11.450: game time of its last step: a unit switched off and on again keeps the time between two steps. */
    long repairedAt = Long.MIN_VALUE / 2;
    /** 0.1.11.331: game time of the last toxin filter event sent (not saved). */
    public long filterFxAt = -1000;
    /** 0.1.11.344: game time of the last thermoregulator heat / frost event sent (not saved). */
    public long thermoFxAt = -1000, frostFxAt = -1000;
    /** 0.1.11.345: the last fin step sent to the players near (-1 no fins; see NanoSuit.finStep) and when (not saved). */
    public int finStep = -1;
    public long finAt = -1000;
    /** 0.1.11.347: the last thermal scan sent had hostiles in it; when the wearer was last spotted (not saved). */
    public boolean thermalNear;
    /** 0.1.11.348: the jam range last sent to the wearer, in tenths of a block (0 off; not saved). */
    public int jamRangeSent = -1;
    public long spottedAt = -1000;
    /** Game time of the last landing from a fall of 2 blocks or more (shock gel rebound window). */
    public long landedAt = -100;
    /** Kinetic generator: EU not yet paid out (distance x rate), last position. */
    double walked;
    double lastX = Double.NaN, lastZ;
    /** EU the generators made in the last second (HUD), and the running sum of this second. */
    public int generatedLastSecond;
    int generatedThisSecond;
    /** Last values sent to the owner (sync only on change). */
    float sentHeat = -1;
    int sentHash;
    int syncTimer;
    /** The last sync told the client that the core is offline (no nano piece worn). */
    boolean sentOffline;

    public static final Codec<NanoCoreState> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.FLOAT.optionalFieldOf("heat", 0F).forGetter(s -> s.heat),
        Codec.BOOL.optionalFieldOf("overheated", false).forGetter(s -> s.overheated),
        Codec.STRING.optionalFieldOf("primary", "").forGetter(s -> s.primary),
        Codec.STRING.optionalFieldOf("secondary", "").forGetter(s -> s.secondary),
        Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("cooldown", Map.of()).forGetter(s -> Map.copyOf(s.cooldown)),
        // 0.1.11.450: a relog is no way round the quiet that the self-repair waits for, nor out of a scrambled guidance
        Codec.LONG.optionalFieldOf("last_hit", 0L).forGetter(s -> s.lastHit),
        Codec.LONG.optionalFieldOf("scrambled", 0L).forGetter(s -> s.guidanceJamUntil)
    ).apply(i, (heat, overheated, primary, secondary, cooldown, lastHit, scrambled) -> {
        NanoCoreState s = new NanoCoreState();
        s.heat = Math.max(0, heat);
        s.overheated = overheated;
        s.primary = primary;
        s.secondary = secondary;
        s.lastHit = lastHit;
        s.guidanceJamUntil = scrambled;
        cooldown.forEach((k, v) -> { if (v > 0 && k.length() <= 128) s.cooldown.put(k, Math.min(v, 20 * 600)); });
        return s;
    }));

    /** 0.1.11.450: times ahead of the clock come from a world with another one. */
    void check(long now) {
        if (lastHit > now) lastHit = now;
        if (guidanceJamUntil > now + 1200) guidanceJamUntil = 0;
    }

    /** 0.1.10.0: the next sync goes out at once (the quantum actions change the keys from another package). */
    public void dirty() {
        sentHash = 0;
    }

    public int cooldown(String key) {
        Integer v = cooldown.get(key);
        return v == null ? 0 : v;
    }

    public boolean camoActive() {
        return camoTicks > 0;
    }
}
