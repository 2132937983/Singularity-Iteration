// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit.quantum;

import com.miophas.singularity_iteration.common.armory.SquadRadio;
import com.miophas.singularity_iteration.common.armory.WingmanCallouts;
import com.miophas.singularity_iteration.common.suit.Couplings;
import com.miophas.singularity_iteration.common.suit.SuitProfile;
import com.miophas.singularity_iteration.common.suit.rule.Figure;
import com.miophas.singularity_iteration.common.suit.rule.Overdraft;
import com.miophas.singularity_iteration.common.suit.rule.Totality;
import com.miophas.singularity_iteration.common.suit.SyncHash;

import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.SuitPackets;
import com.miophas.singularity_iteration.common.suit.SuitRegistry;
import com.miophas.singularity_iteration.common.suit.nano.NanoPackets;
import com.miophas.singularity_iteration.core.api.suit.SuitQuantumCore;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.suit.ManeuverMode;
import com.miophas.singularity_iteration.common.suit.core.FrameCore;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
import java.util.function.Function;

/**
 * Quantum core rules (0.1.10.0): the coherence of each wearer, the decoherence lock, the running
 * actions and the state sync to the wearer.
 *
 * <p>Coherence: 0..maximum (100, +{@link QuantumConfig#capacitorBonus()} with a coherence
 * capacitor). It regains {@link QuantumConfig#coherenceRegen()} points per second (+25 % with the
 * capacitor), {@link QuantumConfig#regenDelay()} ticks after the last action, while a worn quantum
 * piece carries an action unit or the capacitor; each point costs {@link QuantumConfig#euPerCoherence()}
 * EU from the suit energy pool. No regeneration while a toggle action runs or during the lock.
 *
 * <p>Decoherence: when an action or a toggle drain takes the coherence to 0, the core decoheres for
 * {@link QuantumConfig#decoherenceTicks()} ticks: actions are refused, running ones fall, the HUD
 * glitches and the sensors refresh at half rate. Then the coherence regains as usual.
 */
public final class QuantumCore {
    private QuantumCore() {}

    public static final float BASE_MAX = 100;
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.CHEST, EquipmentSlot.HEAD, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private static boolean bootstrapped;
    /** Client side of the public view: the last synced state of the local player (set by the client set-up). */
    public static volatile Function<Player, float[]> CLIENT_VIEW;

    public static synchronized void bootstrap() {
        if (bootstrapped) return;
        bootstrapped = true;
        Couplings.bootstrap();                             // the synergies and the load view of the public API
        SuitQuantumCore.setView(new SuitQuantumCore.View() {
            @Override public float coherence(Player player) { float[] v = view(player); return v == null ? 0 : v[0]; }
            @Override public float coherenceMax(Player player) { float[] v = view(player); return v == null ? BASE_MAX : v[1]; }
            @Override public boolean decoherent(Player player) { float[] v = view(player); return v != null && v[2] > 0; }
            @Override public boolean trySpendCoherence(ServerPlayer player, float amount) { return QuantumCore.trySpend(player, amount); }
            @Nullable
            private float[] view(Player player) {
                if (player.level().isClientSide) return CLIENT_VIEW == null ? null : CLIENT_VIEW.apply(player);
                QuantumCoreState s = player.getExistingDataOrNull(SuitRegistry.QUANTUM_CORE);
                return s == null ? null : new float[]{s.coherence, max(player), s.decoherentTicks};
            }
        });
    }

    // ------------------------------------------------------------------ queries

    /** The quantum core of a player (created on first use; server side). */
    public static QuantumCoreState state(Player player) {
        return player.getData(SuitRegistry.QUANTUM_CORE);
    }

    /** True while the player is out of phase (server: exact; client: the local player's sync is not used here). */
    public static boolean phased(Player player) {
        QuantumCoreState s = player.getExistingDataOrNull(SuitRegistry.QUANTUM_CORE);
        return s != null && s.phased();
    }

    /** The level of the capacitor that works on a worn quantum piece, 0 without one. */
    public static int capacitor(Player player) {
        return QuantumConfig.enabled("coherence_capacitor") ? SuitModules.level(player, SuitModuleType.COHERENCE_CAPACITOR) : 0;
    }

    /** Coherence maximum: 100, plus the capacitor. */
    public static float max(Player player) { return BASE_MAX + Figure.COHERENCE_ROOM.f(capacitor(player)); }

    /**
     * The worn quantum piece that pays the coherence (the chestplate first), or null when the core
     * is offline: no worn quantum piece carries an action unit or a capacitor.
     */
    @Nullable
    public static ItemStack corePiece(Player player) {
        boolean propulsionFlight = ManeuverMode.isArmed(player)
            && FrameCores.active(player,
                FrameCore.PROPULSION);
        if (QuantumActions.available(player).isEmpty() && capacitor(player) == 0 && SuitModules.livingLiningCount(player) == 0 && !propulsionFlight) return null;
        for (EquipmentSlot slot : ARMOR) {
            ItemStack s = player.getItemBySlot(slot);
            if (SuitModules.isQuantumPiece(s)) return s;
        }
        return null;
    }

    // ------------------------------------------------------------------ coherence (server)

    /** Pays {@code amount} coherence (0.1.10.2: public for the quantum recall of the command wheel). */
    public static void spend(ServerPlayer player, QuantumCoreState s, float amount) {
        s.lastAction = player.level().getGameTime();
        s.sentHash = 0;
        if (s.totality || amount <= 0) return;                    // 0.1.11.447: the eclipse form pays afterwards
        s.coherence = Math.max(0, s.coherence - amount);
        if (s.coherence <= 0.001F) decohere(player, s);
    }

    /**
     * 0.1.11.447: an action that the coherence did not cover, by {@code missing} points. The eclipse suit goes into its totality
     * when it can; any other suit decoheres, longer the more was missing.
     */
    public static void overdraw(ServerPlayer player, QuantumCoreState s, SuitProfile profile, float missing, long now) {
        s.lastAction = now;
        if (FrameCores.eclipse(player) && profile.totality.begin(now)) {
            s.totality = true;
            s.sentHash = 0;
            NanoPackets.broadcast(player, NanoPackets.Fx.simple(player, NanoPackets.FX_TOTALITY, Totality.LENGTH, 0, 0), 128);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), mio_icif_sounds.TOTALITY_ON.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
            return;
        }
        decohere(player, s, Overdraft.lock(QuantumConfig.decoherenceTicks(), missing));
    }

    /** The eclipse form runs its time, ends early when the suit comes apart, and leaves the core dark, also across a relog. */
    /**
     * 0.1.11.450: the wearer leaves, or dies, in the middle of the totality: it ends here, and what it owes is owed at once. Before, the
     * clock of the world ran on without them, and whoever came back late enough found the dark over and the coherence untouched.
     */
    static void leave(ServerPlayer player, QuantumCoreState s) {
        SuitProfile p = player.getExistingDataOrNull(SuitRegistry.SUIT_PROFILE);
        if (p == null) return;
        long now = player.level().getGameTime();
        if (!s.totality && !p.totality.running(now)) return;
        p.totality.stop(now);
        s.totality = false;
        s.coherence = 0;
        s.decoherentTicks = s.decoherentMax = Math.max(s.decoherentTicks, p.totality.darkLeft(now));
        s.sentHash = 0;
    }

    private static void totality(ServerPlayer player, QuantumCoreState s) {
        SuitProfile p = player.getExistingDataOrNull(SuitRegistry.SUIT_PROFILE);
        if (p == null) return;
        long now = player.level().getGameTime();
        if (p.totality.running(now) && !FrameCores.eclipse(player)) p.totality.stop(now);
        boolean runs = p.totality.running(now), ended = s.totality && !runs;
        if (runs != s.totality) {
            s.totality = runs;
            s.sentHash = 0;
            if (!runs) {
                NanoPackets.broadcast(player, NanoPackets.Fx.simple(player, NanoPackets.FX_TOTALITY, 0, 0, 0), 128);
                player.level().playSound(null, player.getX(), player.getY(), player.getZ(), mio_icif_sounds.TOTALITY_OFF.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
            }
        }
        // 0.1.11.450: from its real end, however early that was
        if (p.totality.dark(now) && s.decoherentTicks <= 0) decohere(player, s, p.totality.darkLeft(now));
        // 0.1.11.451: only what really came after it is said
        if (ended) SquadRadio.suit(player, s.decoherentTicks > 0 ? WingmanCallouts.Kind.ECLIPSE_DARK : WingmanCallouts.Kind.ECLIPSE_OVER, () -> !s.totality);
    }

    /**
     * 0.1.11.2 public API ({@code SuitQuantumCore.trySpendCoherence}): spends {@code amount} (finite, 0 or more) when the
     * player wears a quantum piece, the core is not decoherent and holds at least that much (in the totality nothing is taken). Uses {@link #spend}, so
     * the regeneration waits and a coherence of 0 decoheres. A player without a quantum piece gets no core state.
     */
    public static boolean trySpend(ServerPlayer player, float amount) {
        if (!Float.isFinite(amount) || amount < 0 || !wearsQuantum(player)) return false;
        QuantumCoreState s = state(player);
        if (s.decoherentTicks > 0 || !s.totality && s.coherence < amount) return false;
        if (amount > 0) spend(player, s, amount);
        return true;
    }

    /** Drains a toggle action for one tick. False when the coherence ran out (the core decohered). */
    static boolean drain(ServerPlayer player, QuantumCoreState s, float amount) {
        s.lastAction = player.level().getGameTime();
        if (s.totality) return true;
        s.coherence = Math.max(0, s.coherence - amount);
        if (s.coherence > 0.001F) return true;
        decohere(player, s);
        return false;
    }

    /** Drains coherence for one tick of Metric Slipstream flight; returns false when decohered or unable to sustain. */
    public static boolean drainSlipstream(ServerPlayer player, float amount) {
        if (!wearsQuantum(player)) return false;
        QuantumCoreState s = state(player);
        if (s.decoherentTicks > 0) {
            s.slipstreamOn = false;
            return false;
        }
        return drain(player, s, amount);
    }

    /** The coherence collapses: actions lock, running ones fall. */
    static void decohere(ServerPlayer player, QuantumCoreState s) { decohere(player, s, QuantumConfig.decoherenceTicks()); }

    static void decohere(ServerPlayer player, QuantumCoreState s, int ticks) {
        s.coherence = 0;
        s.decoherentTicks = s.decoherentMax = ticks;
        if (s.fieldOn) QuantumField.stop(player, s, 2);
        if (s.slipstreamOn) {
            s.slipstreamOn = false;
            ManeuverMode.onSlipstreamCollapsed(player);
        }
        if (!s.addonKey.isEmpty()) QuantumActions.endAddon(player, s, false);
        s.sentHash = 0;
        NanoPackets.broadcast(player, NanoPackets.Fx.simple(player, QuantumPackets.FX_DECOHERE, ticks, 0, 0), QuantumPackets.DECOHERE_RANGE);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), mio_icif_sounds.DECOHERENCE.get(), SoundSource.PLAYERS, 0.9F, 1.0F);
    }

    // ------------------------------------------------------------------ server tick

    /** Called from {@code SuitServer.onPlayerTick} for every server player. */
    public static void tick(ServerPlayer player) {
        QuantumCoreState existing = player.getExistingDataOrNull(SuitRegistry.QUANTUM_CORE);
        ItemStack core = existing == null && !wearsQuantum(player) ? null : corePiece(player);
        if (core == null && existing == null) return;
        QuantumCoreState s = existing != null ? existing : state(player);
        boolean online = core != null;
        if (!online && s.idle() && s.sentOffline) return;
        if (s.lastAction > player.level().getGameTime()) s.lastAction = -1000;   // 0.1.11.450: from a world with another clock
        totality(player, s);
        float max = max(player);
        if (s.coherence > max) s.coherence = max;               // a capacitor came off
        if (s.decoherentTicks > 0 && --s.decoherentTicks == 0) {
            s.sentHash = 0;
            SuitPackets.send(player, NanoPackets.Fx.simple(player, QuantumPackets.FX_RECOHERE, 0, 0, 0));
        }
        // 0.1.11.447: both end with their unit, like the field, the mesh and the camouflage
        if (s.phaseTicks > 0 && (--s.phaseTicks == 0 || SuitModules.level(player, SuitModuleType.PHASE_MODULATOR) == 0)) QuantumActions.endPhase(player, s);
        if (s.blinkSafeTicks > 0) {
            s.blinkSafeTicks--;
            player.resetFallDistance();
        }
        if (s.fieldOn) QuantumField.tick(player, s);
        else if (!s.frozen.isEmpty()) QuantumField.release(player, s);
        if (s.dilationTicks > 0 && SuitModules.level(player, QuantumActions.Kind.DILATION.unit) > 0) QuantumDilation.tick(player, s);
        else if (s.dilationTicks > 0 || !s.slowed.isEmpty() || !s.projectileSpeed.isEmpty() || s.realSlow) QuantumDilation.end(player, s, false);
        if (!s.addonKey.isEmpty()) QuantumActions.tickAddon(player, s);
        int blinkMax = blinkCharges(player, s);   // 0.1.10.8: once per tick (also for the sync)
        QuantumSynergies.tickDecoy(player, s);             // 0.1.10.1 Afterimage Decoy
        if (online || s.markedTarget != -1) QuantumSynergies.tickDatalink(player, s);   // 0.1.10.1 Fleet Datalink
        regen(player, s, core, max);
        sync(player, s, online, max, blinkMax);
    }

    private static boolean wearsQuantum(Player player) {
        for (EquipmentSlot slot : ARMOR) if (SuitModules.isQuantumPiece(player.getItemBySlot(slot))) return true;
        return false;
    }

    private static int recharge(QuantumCoreState s) {
        return Math.max(1, s.totality ? Totality.cooldown(QuantumConfig.blinkCooldown()) : QuantumConfig.blinkCooldown());
    }

    /** Charges that a stowed drive may gather: as many as the best one holds. */
    private static final int BLINK_STOWED = Math.round(Figure.BLINK_CHARGES.f(3));

    /** Recharges the blink charges; returns the maximum charges of the worn phase jump drive. */
    private static int blinkCharges(ServerPlayer player, QuantumCoreState s) {
        int max = QuantumActions.blinkMaxCharges(player);
        // 0.1.11.447: a stowed drive recharges at its usual pace; before, stowing and starting it again filled it up
        int room = max > 0 ? max : BLINK_STOWED;
        if (s.blinkCharges < 0 && max == 0) return max;
        if (s.blinkCharges < 0 || s.blinkCharges > room) s.blinkCharges = room;
        if (s.blinkCharges >= room) {
            s.blinkRecharge = 0;
            return max;
        }
        if (s.blinkRecharge <= 0) s.blinkRecharge = recharge(s);
        if (--s.blinkRecharge <= 0) {
            s.blinkCharges++;
            s.blinkRecharge = s.blinkCharges < room ? recharge(s) : 0;
            s.sentHash = 0;
        }
        return max;
    }

    private static void regen(ServerPlayer player, QuantumCoreState s, @Nullable ItemStack core, float max) {
        if (core == null) return;
        int linings = SuitModules.livingLiningCount(player);
        // Bio-neural gentle cellular regeneration when wearing Living-Nano-lined quantum pieces (out of combat)
        if (linings > 0 && player.tickCount % 80 == 0 && player.getHealth() < player.getMaxHealth()
                && player.tickCount - player.getLastHurtByMobTimestamp() > 100
                && SuitModules.canPay(player, core, 1_000L)) {
            SuitModules.extract(player, core, 1_000L);
            player.heal(0.5F * Math.min(2, linings));
        }
        if (s.decoherentTicks > 0 || s.sustaining() || s.coherence >= max) return;
        if (player.level().getGameTime() - s.lastAction < QuantumConfig.regenDelay() || player.tickCount % 5 != 0) return;
        // 0.1.11.447: a second compute core on another piece is a spare, as with every other unit
        // Living Nano Lining bio-neural coupling: +10 % coherence regeneration per lined piece (up to +40 %)
        double coreBoost = 1.0 + Figure.COMPUTE_GAIN.at(SuitModules.level(player, SuitModuleType.COMPUTE_CORE));
        double rate = QuantumConfig.coherenceRegen() * (1 + Figure.COHERENCE_GAIN.at(capacitor(player))) * coreBoost
            * (1.0 + 0.10 * linings);
        float points = (float) Math.min(max - s.coherence, rate / 4.0);
        long cost = (long) Math.ceil(points * QuantumConfig.euPerCoherence());
        if (points <= 0 || cost > 0 && !SuitModules.canPay(player, core, cost)) return;
        if (cost > 0) SuitModules.extract(player, core, cost);
        s.coherence = Math.min(max, s.coherence + points);
    }

    /** True while the coherence regains (HUD). */
    private static boolean regenerating(ServerPlayer player, QuantumCoreState s, boolean online, float max) {
        return online && s.decoherentTicks <= 0 && !s.sustaining() && s.coherence < max
            && player.level().getGameTime() - s.lastAction >= QuantumConfig.regenDelay();
    }

    // ------------------------------------------------------------------ sync

    static void sync(ServerPlayer player, QuantumCoreState s, boolean online, float max, int blinkMax) {
        if (++s.syncTimer < 2) return;
        boolean regen = regenerating(player, s, online, max);
        // 0.1.10.8: the values of Objects.hash(...) without the array and the boxing
        int hash = SyncHash.START;
        hash = SyncHash.add(hash, online);
        hash = SyncHash.add(hash, regen);
        hash = SyncHash.add(hash, s.decoherentTicks > 0);
        hash = SyncHash.add(hash, s.phaseTicks > 0);
        hash = SyncHash.add(hash, s.fieldOn);
        hash = SyncHash.add(hash, s.slipstreamOn);
        hash = SyncHash.add(hash, s.dilationTicks > 0);
        hash = SyncHash.add(hash, s.blinkCharges);
        hash = SyncHash.add(hash, blinkMax);
        hash = SyncHash.add(hash, max);
        boolean running = s.phaseTicks > 0 || s.fieldOn || s.slipstreamOn || s.dilationTicks > 0 || s.decoherentTicks > 0 || s.blinkRecharge > 0;
        boolean changed = hash != s.sentHash || Math.abs(s.coherence - s.sentCoherence) >= 0.5F || running;
        if (!changed && s.syncTimer < 20) return;
        s.syncTimer = 0;
        s.sentHash = hash;
        s.sentCoherence = s.coherence;
        s.sentOffline = !online;
        SuitPackets.send(player, new QuantumPackets.CoreSync(s.coherence, max, s.decoherentTicks, Math.max(1, s.decoherentMax), online, regen,
            s.phaseTicks, Math.max(1, s.phaseMax), s.fieldOn, s.fieldTicks, s.dilationTicks, Math.max(1, s.dilationMax),
            Math.max(0, s.blinkCharges), blinkMax, s.blinkRecharge, Math.max(1, QuantumConfig.blinkCooldown()),
            Figure.BLINK_RANGE.i(QuantumActions.potential(player, SuitModuleType.PHASE_JUMP_DRIVE)), QuantumConfig.blinkCost()));
    }
}
