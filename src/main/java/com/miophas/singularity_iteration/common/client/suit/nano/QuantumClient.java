// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit.nano;

import com.miophas.singularity_iteration.common.suit.Couplings;
import com.miophas.singularity_iteration.core.api.suit.SuitBandwidth;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.UnitRef;
import com.miophas.singularity_iteration.common.suit.nano.NanoPackets;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumActions;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumCore;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumPackets;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.client.armory.CommandFx;
import com.miophas.singularity_iteration.common.suit.rule.Overdraft;
import java.util.List;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

/**
 * Client controller of the quantum core (0.1.10.0): the synced coherence state, the local cues of
 * the quantum actions (blink lens kick, dilation zoom), and the gate of the action keys. The keys
 * themselves are the nano burst keys ({@link NanoClient}); this class answers whether a quantum
 * action may be asked for and routes the quantum effect kinds to {@link QuantumActionFx} and
 * {@link CoreHud}. It lives next to the nano client classes because both share the effect
 * timeline and the render passes.
 */
public final class QuantumClient {
    private QuantumClient() {}

    /** Last quantum core state from the server (null before the first sync). */
    @Nullable static QuantumPackets.CoreSync sync;
    /** Client ticks of the last own blink, decoherence, recoherence, dilation start and end. */
    /** 0.1.11.335: client tick a Mk.II blink charge came back. */
    static int chargeBackAt = -1000;
    /** 0.1.11.339: the own field stopped something: when, and the side of the screen (degrees from the view, + right). */
    static int fieldHitAt = -1000;
    static float fieldHitAngle;

    /** 0.1.11.339: the direction of the nearest of the points (x, y, z triples) to the view. */
    static void fieldHit(float[] p) {
        var player = Minecraft.getInstance().player;
        if (player == null || p.length < 3) return;
        double best = Double.MAX_VALUE;
        for (int i = 0; i + 2 < p.length; i += 3) {
            double dx = p[i] - player.getX(), dz = p[i + 2] - player.getZ(), d = dx * dx + dz * dz;
            if (d >= best) continue;
            best = d;
            float yawTo = (float) Math.toDegrees(Math.atan2(-dx, dz));
            fieldHitAngle = Mth.wrapDegrees(yawTo - player.getYRot());
        }
        fieldHitAt = NanoClient.ticks;
    }
    /** 0.1.11.336: the last own volley: Wingmen that hit, and when. */
    static int volleyHits, volleyHitAt = -1000;
    static int blinkAt = -100, decohereAt = -1000, recohereAt = -1000, dilationOnAt = -1000, dilationOffAt = -1000, phaseAt = -1000;

    // ---------------------------------------------------------------- 0.1.10.1
    /** The couplings that work on the local wearer (refreshed each tick), and how much of the room of the suit runs, 0..1. */
    static List<String> activeLinks = List.of();
    private static float load;
    /** Last combo (kind, client tick) for the banner. */
    static int comboKind = -1, comboAt = -1000;
    /** Fleet Datalink: the marked creature and the creatures the Wingmen see (client tick of the last packet). */
    static int datalinkMarked = -1, datalinkAt = -1000;
    static final it.unimi.dsi.fastutil.ints.IntOpenHashSet DATALINK = ClientState.perSession(new it.unimi.dsi.fastutil.ints.IntOpenHashSet());
    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
    public static final class ModEvents {
        @SubscribeEvent
        static void setup(FMLClientSetupEvent event) {
            QuantumPackets.SYNC_HOOK = QuantumClient::acceptSync;
            QuantumPackets.DATALINK_HOOK = QuantumClient::acceptDataLink;
            QuantumCore.CLIENT_VIEW = player -> {
                QuantumPackets.CoreSync s = sync;
                if (s == null || player != Minecraft.getInstance().player) return null;
                return new float[]{s.coherence(), s.max(), s.decoherent()};
            };
        }
    }

    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
    public static final class GameEvents {
        /** Blink: a short lens kick; time dilation: a slight zoom while the field runs. */
        @SubscribeEvent
        static void fov(ComputeFovModifierEvent event) {
            float f = FcsClientConfig.quantumFx();
            float since = NanoClient.ticks - blinkAt;
            float k = 1;
            if (since >= 0 && since < 6) k *= 1 + 0.18F * (1 - since / 6F) * f;
            QuantumPackets.CoreSync s = sync;
            if (s != null && s.dilationTicks() > 0) {
                float in = Math.min(1, (NanoClient.ticks - dilationOnAt) / 8F), out = Math.min(1, s.dilationTicks() / 8F);
                k *= 1 - 0.06F * Math.min(in, out) * f;
            }
            if (k != 1) event.setNewFovModifier(event.getNewFovModifier() * k);
        }
    }

    // ------------------------------------------------------------------ packets

    static void acceptSync(QuantumPackets.CoreSync s) {
        QuantumPackets.CoreSync old = sync;
        sync = s;
        // 0.1.11.335: a spent Mk.II blink charge is back: a light chime, its tooth flashes (Horizon)
        if (old != null && s.blinkMax() >= 2 && old.blinkMax() == s.blinkMax() && s.blinkCharges() > old.blinkCharges()) {
            chargeBackAt = NanoClient.ticks;
            var mc = Minecraft.getInstance();
            mc.getSoundManager().play(SimpleSoundInstance.forUI(
                SoundEvents.AMETHYST_BLOCK_CHIME, 1.6F, 0.45F));
        }
        if (s.dilationTicks() > 0 && (old == null || old.dilationTicks() <= 0)) dilationOnAt = NanoClient.ticks;
        if (s.dilationTicks() <= 0 && old != null && old.dilationTicks() > 0) dilationOffAt = NanoClient.ticks;
    }

    static void acceptDataLink(QuantumPackets.DataLink d) {
        datalinkMarked = d.marked();
        DATALINK.clear();
        for (int id : d.seen()) DATALINK.add(id);
        datalinkAt = NanoClient.ticks;
    }

    /** Each client tick: the couplings that work. */
    static void tick(Minecraft mc) {
        if (mc.player == null) return;
        activeLinks = Couplings.activeKeys(mc.player);
        load = Mth.clamp(SuitBandwidth.load(mc.player) / (float) Math.max(1, SuitBandwidth.budget(mc.player)), 0, 1);
        if (NanoClient.ticks - datalinkAt > 40) { DATALINK.clear(); datalinkMarked = -1; }
    }

    /** How much of the room of the own suit runs, 0..1. */
    public static float load() { return load; }

    /** Quantum kinds of the shared effect payload (32 and up). */
    static void acceptFx(NanoPackets.Fx fx, boolean self) {
        switch (fx.kind()) {
            case QuantumPackets.FX_COMBO -> {
                if (self) { comboKind = (int) fx.a(); comboAt = NanoClient.ticks; }
                QuantumActionFx.combo(fx.entityId(), (int) fx.a());
            }
            case QuantumPackets.FX_RESONANCE -> QuantumActionFx.resonance(fx);
            case QuantumPackets.FX_DECOY -> QuantumActionFx.decoy(fx);
            case QuantumPackets.FX_DECOY_END -> QuantumActionFx.decoyEnd(fx.entityId());
            case QuantumPackets.FX_BARRAGE -> QuantumActionFx.barrage(fx);
            // 0.1.10.2 quantum command
            case QuantumPackets.FX_ORDER -> { if (self) CommandFx.order(fx); }
            case QuantumPackets.FX_RECALL -> CommandFx.recall(fx);
            case QuantumPackets.FX_BLINK -> {
                if (self) { blinkAt = NanoClient.ticks; NanoClient.usedAt[NanoClient.lastSlot] = NanoClient.ticks; }
                QuantumActionFx.blink(fx, self);
            }
            case QuantumPackets.FX_PHASE_ON -> {
                if (self) { phaseAt = NanoClient.ticks; NanoClient.usedAt[NanoClient.lastSlot] = NanoClient.ticks; }
                QuantumActionFx.phaseOn(fx.entityId(), (int) fx.a(), (int) fx.b());
            }
            case QuantumPackets.FX_PHASE_OFF -> QuantumActionFx.phaseOff(fx);
            case QuantumPackets.FX_PHASE_PASS -> QuantumActionFx.phasePass(fx);   // 0.1.11.334
            case QuantumPackets.FX_VOLLEY_HIT -> {                                  // 0.1.11.336: own hit count
                if (self) {
                    volleyHits = (int) fx.a();
                    volleyHitAt = NanoClient.ticks;
                    if (fx.b() > 0) NanoClient.play(SoundEvents.AMETHYST_BLOCK_CHIME, 1.25F, 0.7F);
                }
            }
            case QuantumPackets.FX_FIELD_ON -> {
                if (self) NanoClient.usedAt[NanoClient.lastSlot] = NanoClient.ticks;
                QuantumActionFx.fieldOn(fx.entityId(), fx.a(), (int) fx.b(), true, 0);
            }
            case QuantumPackets.FX_FIELD_KEEP -> QuantumActionFx.fieldOn(fx.entityId(), fx.a(), (int) fx.b(), false, (int) fx.c());
            case QuantumPackets.FX_FIELD_OFF -> QuantumActionFx.fieldOff(fx.entityId(), (int) fx.a());
            case QuantumPackets.FX_FIELD_CATCH -> {
                QuantumActionFx.fieldCatch(fx);
                if (self) fieldHit(fx.points());
            }
            case QuantumPackets.FX_FIELD_PUSH -> QuantumActionFx.fieldPush(fx);          // 0.1.11.339
            case QuantumPackets.FX_FIELD_BURST -> {                                      // 0.1.11.339
                QuantumActionFx.fieldBurst(fx);
                if (self) fieldHit(fx.points());
            }
            case QuantumPackets.FX_DILATION_ON -> {
                if (self) { dilationOnAt = NanoClient.ticks; NanoClient.usedAt[NanoClient.lastSlot] = NanoClient.ticks; }
                QuantumActionFx.dilationOn(fx.entityId(), fx.a(), (int) fx.b(), (int) fx.c(), true);
            }
            case QuantumPackets.FX_DILATION_KEEP -> QuantumActionFx.dilationOn(fx.entityId(), fx.a(), (int) fx.b(), (int) fx.c(), false);
            case QuantumPackets.FX_DILATION_OFF -> {
                if (self) dilationOffAt = NanoClient.ticks;
                QuantumActionFx.dilationOff(fx.entityId());
            }
            case QuantumPackets.FX_VOLLEY -> {
                if (self) NanoClient.usedAt[NanoClient.lastSlot] = NanoClient.ticks;
                QuantumActionFx.volley(fx, self);
            }
            case QuantumPackets.FX_DECOHERE -> {
                if (self) decohereAt = NanoClient.ticks;
                QuantumActionFx.decohere(fx.entityId(), (int) fx.a());
            }
            case QuantumPackets.FX_RECOHERE -> {
                if (self) {
                    recohereAt = NanoClient.ticks;
                    NanoClient.play(mio_icif_sounds.VISOR_BOOT.get(), 1.35F, 0.35F);
                    QuantumActionFx.recohere(fx.entityId());
                }
            }
            default -> { }
        }
    }

    // ------------------------------------------------------------------ queries

    /** Last synced state, or null. */
    @Nullable
    public static QuantumPackets.CoreSync sync() {
        return sync;
    }

    /** 0.1.11.444: how sharp the own field is, 0..1: full down to half of the coherence, and a mere blur in decoherence. */
    public static float sharpness() {
        QuantumPackets.CoreSync s = sync;
        if (s == null || s.max() <= 0) return 1;
        return s.decoherent() > 0 ? 0.12F : 0.30F + 0.70F * Math.min(1, s.coherence() / s.max() / 0.5F);
    }

    /** True while the local core is locked by decoherence. */
    public static boolean decoherent() {
        QuantumPackets.CoreSync s = sync;
        return s != null && s.decoherent() > 0;
    }

    /** Glitch strength of the HUD 0..1: strong at the collapse, fading over the lock; a flicker at the recovery. */
    public static float glitch(float partial) {
        QuantumPackets.CoreSync s = sync;
        float t = NanoClient.ticks + partial;
        float g = 0;
        if (s != null && s.decoherent() > 0) {
            float since = t - decohereAt;
            g = since < 10 ? 1F : 0.35F + 0.25F * (s.decoherent() / (float) Math.max(1, s.decoherentMax()));
        }
        float rec = t - recohereAt;
        if (rec >= 0 && rec < 8) g = Math.max(g, 0.5F * (1 - rec / 8F));
        return g * (FcsClientConfig.decoherenceGlitch() ? 1F : 0.25F);
    }

    /**
     * Local gate of an action key: refusal reason, or 0 when the press goes to the server.
     * The server checks again; this only gives an instant answer.
     */
    static int gate(String key) {
        QuantumPackets.CoreSync s = sync;
        if (s == null) return 0;
        UnitRef unit = UnitRef.byKey(key);
        // a running force field always takes the key (it switches off)
        if (QuantumActions.kind(unit) == QuantumActions.Kind.FIELD && s.field()) return 0;
        var spec = QuantumActions.spec(unit);
        // a single action goes to the server also without the coherence for it: the second press is an overdraft
        return spec == null ? 0 : refuses(spec.coherenceCost(), spec.sustained());
    }

    /** Why a price in coherence is refused at once, or 0. */
    static int refuses(float price, boolean sustained) {
        QuantumPackets.CoreSync s = sync;
        if (s == null) return 0;
        if (s.decoherent() > 0) return QuantumActions.DENY_DECOHERENT;
        return sustained && !covers(price) ? QuantumActions.DENY_COHERENCE : 0;
    }

    /** True when the coherence covers a price, or nothing is asked for it now. */
    static boolean covers(float price) {
        QuantumPackets.CoreSync s = sync;
        return s == null || NanoClient.totality() || Overdraft.covers(s.coherence(), price);
    }

    /** True when the key switches a running toggle action off (it then takes no cooldown check). */
    static boolean togglesOff(String key) {
        QuantumPackets.CoreSync s = sync;
        return s != null && s.field() && QuantumActions.kind(UnitRef.byKey(key)) == QuantumActions.Kind.FIELD;
    }

    /** The action runs now. */
    static boolean runs(String key) {
        QuantumPackets.CoreSync s = sync;
        QuantumActions.Kind kind = QuantumActions.kind(UnitRef.byKey(key));
        return s != null && kind != null && switch (kind) {
            case FIELD -> s.field();
            case PHASE -> s.phaseTicks() > 0;
            case DILATION -> s.dilationTicks() > 0;
            default -> false;
        };
    }

    /** True when the action on {@code key} could fire now (chip glow). */
    static boolean ready(String key, int cooldown) {
        var spec = QuantumActions.spec(UnitRef.byKey(key));
        return cooldown <= 0 && gate(key) == 0 && (spec == null || covers(spec.coherenceCost()));
    }

    static {
        ClientState.onSessionEnd(QuantumClient::clear);
    }

    private static void clear() {
        sync = null;
        datalinkMarked = -1;
        activeLinks = List.of();
        load = 0;
    }

    /** 0.1.10.2: the hostile creatures the Wingmen see (data link or Fleet Datalink), for the maps and the holo table. */
    public static it.unimi.dsi.fastutil.ints.IntSet datalinkSeen() {
        return it.unimi.dsi.fastutil.ints.IntSets.unmodifiable(DATALINK);
    }

    /** 0.1.10.1: the working synergies of the local wearer (HUD, panel). */
    public static List<String> activeLinks() {
        return activeLinks;
    }
}
