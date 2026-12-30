// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit.nano;

import com.miophas.singularity_iteration.common.client.suit.SchemeClient;
import com.miophas.singularity_iteration.common.suit.rule.Figure;
import com.miophas.singularity_iteration.common.suit.SuitProfile;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.nano.NanoBursts;
import com.miophas.singularity_iteration.common.suit.nano.NanoCoreState;
import com.miophas.singularity_iteration.common.suit.nano.NanoPackets;
import com.miophas.singularity_iteration.common.suit.nano.NanoSuit;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import com.miophas.singularity_iteration.common.armory.WingmanCommands;
import com.miophas.singularity_iteration.common.client.armory.CommandWheelClient;
import com.miophas.singularity_iteration.common.client.armory.CommandWheelScreen;
import com.miophas.singularity_iteration.common.client.armory.HeldKeys;
import com.miophas.singularity_iteration.common.client.armory.SquadClient;
import com.miophas.singularity_iteration.common.client.armory.WheelAction;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.GridTelemetryFx;
import com.miophas.singularity_iteration.common.client.suit.HeatSinkFinsFx;
import com.miophas.singularity_iteration.common.client.suit.HoloViewFx;
import com.miophas.singularity_iteration.common.client.suit.JammerFx;
import com.miophas.singularity_iteration.common.client.suit.PassiveModuleFx;
import com.miophas.singularity_iteration.common.client.suit.SelfRepairClient;
import com.miophas.singularity_iteration.common.client.suit.ShockGelFx;
import com.miophas.singularity_iteration.common.client.suit.SmartGuidanceFx;
import com.miophas.singularity_iteration.common.client.suit.SuitFieldLayer;
import com.miophas.singularity_iteration.common.client.suit.SuitWheel;
import com.miophas.singularity_iteration.common.client.suit.SuitFxRules;
import com.miophas.singularity_iteration.common.client.suit.ThermalCamoFx;
import com.miophas.singularity_iteration.common.suit.SuitModuleItem;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.ModuleText;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.UnitRef;
import com.miophas.singularity_iteration.common.suit.core.CoreConfig;
import com.miophas.singularity_iteration.common.suit.core.CoreEvents;
import com.miophas.singularity_iteration.common.suit.core.FrameCore;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
import com.miophas.singularity_iteration.common.suit.nano.NanoConfig;
import com.miophas.singularity_iteration.common.suit.nano.NanoEvents;
import com.miophas.singularity_iteration.common.suit.nano.NanoPart;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumActions;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumPackets;
import java.util.Locale;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.event.entity.living.LivingEvent;

/**
 * Client controller of the nano suit (0.1.8.5): burst keys (V primary, B secondary), the synced
 * nano core state, the Kinetic Dash motion of the local player and the effect timeline that
 * {@link NanoFx} and {@link CoreHud} draw.
 */
public final class NanoClient {
    private NanoClient() {}

    public static KeyMapping PRIMARY_KEY, SECONDARY_KEY;
    /** 0.1.9.0: core burst key (arc discharge of the advanced propulsion core). */
    public static KeyMapping CORE_KEY;
    /** Tick of the last own arc discharge (cooldown display) and of the last refusal and its reason. */
    static int dischargeAt = -10_000, coreDeniedAt = -100, coreDeniedReason;

    /** Last core state from the server (null before the first sync or without a nano piece). */
    @Nullable static NanoPackets.CoreSync sync;
    /** Client tick counter (effect timeline). */
    static int ticks;
    /** Local Kinetic Dash: tick index (-1 = none), direction and length. */
    static int dashTick = -1;
    static Vec3 dashDir = Vec3.ZERO;
    static float dashDistance;
    /** HUD feedback: per burst key, the tick of the last use and of the last refusal and its reason. */
    /** Beside the reasons of the server: the finisher of the squad is not charged. */
    static final int DENY_CHARGING = 100;
    static final int[] usedAt = {-100, -100, -100}, deniedAt = {-100, -100, -100}, deniedReason = {0, 0, 0};
    /** The third way to an action beside the two keys (0.1.11.447): the ring, which opens while the second key is held. */
    public static final int RING = 2;
    /** Ticks after which a held second key opens the ring, as for the command wheel. */
    private static final int RING_TICKS = 5;
    private static int ringHold;
    private static boolean ringWait;
    /** The two keys were down in the last tick: a click is a repeat of the held key then, not a second press. */
    private static final boolean[] held = new boolean[2];
    static int lastSlot;
    static int overheatAt = -100;
    static boolean hfSync;
    static int hfSyncSince;
    /** 0.1.8.6: HF sync level of the local player (0..3). */
    static int hfLevel;
    /** Shock gel: tick of the last landing from 2 blocks or more; fall distance seen while airborne. */
    static int landedAt = -100;

    /** 0.1.11.350: ticks left of the own shock gel rebound window (with the partial tick taken off), or -1 when it is not open. */
    public static float gelWindowLeft(float partial) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || !p.onGround() || NanoSuit.level(p, SuitModuleType.SHOCK_GEL) == 0) return -1;
        float left = NanoEvents.REBOUND_WINDOW - (ticks - landedAt) - partial + 1;
        return left > 0 ? left : -1;
    }
    private static float airFall;
    private static boolean wasOnGround = true;

    /**
     * 0.1.10.4: HUD label of a key as it is bound now (Controls screen), not its default letter.
     * Short names stay as they are ("V", "F4"); longer names become the initials of their words
     * plus their digits ("Left Alt" = LA, "Mouse Button 4" = MB4, "Keypad 1" = K1), else their
     * first three characters. An unbound key reads "-"; {@code fallback} is used before the key
     * mappings are registered.
     */
    /** 0.1.11.230: the key that fires the core burst: V or B when the panel put it there, else its own key (unbound by default). */
    public static String coreKeyLabel() {
        NanoPackets.CoreSync s = sync;
        String core = NanoSuit.CORE_BURST;
        if (s != null && core.equals(s.primaryChoice())) return keyLabel(PRIMARY_KEY, "V");
        if (s != null && core.equals(s.secondaryChoice())) return keyLabel(SECONDARY_KEY, "B");
        return keyLabel(CORE_KEY, "-");
    }

    public static String keyLabel(@Nullable KeyMapping key, String fallback) {
        if (key == null) return fallback;
        if (key.isUnbound()) return "-";
        return compactKey(key.getTranslatedKeyMessage().getString());
    }

    static String compactKey(String name) {
        String s = name.trim();
        if (s.isEmpty()) return "?";
        if (s.length() <= 3) return s.toUpperCase(Locale.ROOT);
        String[] words = s.split("[\\s_\\-]+");
        if (words.length > 1) {
            StringBuilder out = new StringBuilder();
            for (String w : words) {
                if (w.isEmpty()) continue;
                if (w.chars().allMatch(Character::isDigit)) out.append(w);
                else out.append(Character.toUpperCase(w.charAt(0)));
            }
            if (out.length() > 0) return out.length() > 3 ? out.substring(0, 3) : out.toString();
        }
        return s.substring(0, 3);
    }

    /** Speed profile of the dash over {@link NanoBursts#DASH_TICKS} ticks (sum normalised at use). */
    private static final float[] DASH_PROFILE = {1.0F, 1.0F, 0.92F, 0.78F, 0.56F, 0.34F};

    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
    public static final class ModEvents {
        @SubscribeEvent
        static void keys(RegisterKeyMappingsEvent event) {
            PRIMARY_KEY = new KeyMapping("key.mio_icif.nano_burst_primary", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "key.category.mio_icif");
            SECONDARY_KEY = new KeyMapping("key.mio_icif.nano_burst_secondary", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, "key.category.mio_icif");
            // 0.1.11.230 (key consolidation): unbound by default; the core burst is an action the panel puts on V or B
            CORE_KEY = new KeyMapping("key.mio_icif.core_burst", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), "key.category.mio_icif");
            event.register(PRIMARY_KEY);
            event.register(SECONDARY_KEY);
            event.register(CORE_KEY);
        }

        @SubscribeEvent
        static void setup(FMLClientSetupEvent event) {
            NanoPackets.SYNC_HOOK = NanoClient::acceptSync;
            NanoPackets.FX_HOOK = NanoClient::acceptFx;
            NanoSuit.CLIENT_VIEW = player -> {
                Minecraft mc = Minecraft.getInstance();
                NanoPackets.CoreSync s = sync;
                if (s == null || player != mc.player) return null;
                NanoCoreState view = new NanoCoreState();
                view.heat = s.heat();
                view.overheated = s.overheated();
                view.primary = s.primaryChoice();
                view.secondary = s.secondaryChoice();
                view.camoTicks = s.camoTicks();
                return view;
            };
        }

    }

    // ------------------------------------------------------------------ packets

    static void acceptSync(NanoPackets.CoreSync s) {
        sync = s;
        syncAt = ticks;
        NanoConfig.serverDisabled = s.disabled();
    }

    /** 0.1.11.340: client tick of the last sync; the camouflage and mesh timers count on between syncs (sent every 10 ticks). */
    static int syncAt;

    static int camoNow() {
        NanoPackets.CoreSync s = sync;
        return s == null || s.camoTicks() <= 0 ? 0 : s.camoTicks() + Math.max(0, ticks - syncAt);
    }

    static int meshNow() {
        NanoPackets.CoreSync s = sync;
        return s == null || s.meshTicks() <= 0 ? 0 : Math.max(1, s.meshTicks() - Math.max(0, ticks - syncAt));
    }

    static void acceptFx(NanoPackets.Fx fx) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        NanoModuleSignals.onFx(fx);
        boolean self = mc.player != null && fx.entityId() == mc.player.getId();
        switch (fx.kind()) {
            case NanoPackets.FX_DASH -> {
                if (self) {
                    dashDir = new Vec3(fx.a(), 0, fx.b());
                    dashDistance = fx.c();
                    dashTick = 0;
                    usedAt[lastSlot] = ticks;
                }
                NanoFx.startDash(fx, self);
            }
            case NanoPackets.FX_EMP -> {
                if (self) usedAt[lastSlot] = ticks;
                NanoFx.startEmp(fx, self);
            }
            case NanoPackets.FX_CAMO_ON -> {
                if (self) usedAt[lastSlot] = ticks;
                NanoFx.camoOn(fx.entityId(), fx.a() > 0.5F, true);
            }
            case NanoPackets.FX_CAMO_KEEP -> NanoFx.camoOn(fx.entityId(), fx.a() > 0.5F, false);
            case NanoPackets.FX_CAMO_OFF -> NanoFx.camoOff(fx.entityId(), (int) fx.a());
            case NanoPackets.FX_OVERHEAT -> {
                if (self) overheatAt = ticks;
                NanoFx.overheat(fx.entityId());
            }
            case NanoPackets.FX_DENIED -> {
                if (self) deny((int) fx.a());
                // 0.1.11.335: a blocked blink shows a ripple breaking on what is in the way
                if (self && (int) fx.a() == QuantumActions.DENY_BLOCKED) QuantumActionFx.blinkBlocked();
                // 0.1.11.336: a refused volley: a scan fan that finds nothing, or a thread that breaks
                if (self && (int) fx.a() == QuantumActions.DENY_NO_TARGET) QuantumActionFx.volleyRefused(0);
                if (self && (int) fx.a() == QuantumActions.DENY_NO_WINGMAN) QuantumActionFx.volleyRefused(1);
            }
            case NanoPackets.FX_MESH_ON -> {
                if (self) usedAt[lastSlot] = ticks;
                NanoFx.meshOn(fx.entityId(), (int) fx.a(), (int) fx.b());
            }
            case NanoPackets.FX_MESH_OFF -> NanoFx.meshOff(fx.entityId());
            case NanoPackets.FX_MESH_HIT -> NanoFx.meshHit(fx.entityId(), new Vec3(fx.a(), fx.b(), fx.c()));
            case NanoPackets.FX_ARMOR_HIT -> SuitFieldLayer.hit(fx.entityId(), new Vec3(fx.a(), fx.b(), fx.c()),
                SuitFxRules.rippleStrength(fx.x()), -0.6F);
            case NanoPackets.FX_RECON -> {
                if (self) {
                    usedAt[lastSlot] = ticks;
                    NanoFx.recon(fx.targets(), (int) fx.a());
                }
            }
            case NanoPackets.FX_RECON_CLOUD -> NanoFx.reconCloud(fx);
            case NanoPackets.FX_REBOUND -> {
                NanoFx.rebound(fx);
                ShockGelFx.rebound(fx);         // 0.1.11.350
            }
            case NanoPackets.FX_GEL_LAND -> ShockGelFx.land(fx);
            case NanoPackets.FX_GEL_SAVED -> ShockGelFx.saved(fx);
            case NanoPackets.FX_REPAIR -> SelfRepairClient.event(fx, self);   // 0.1.11.330
            case NanoPackets.FX_FILTER -> PassiveModuleFx.filtered(fx, self);   // 0.1.11.331
            case NanoPackets.FX_THERMO -> PassiveModuleFx.thermo(fx, self);     // 0.1.11.344
            case NanoPackets.FX_FINS -> HeatSinkFinsFx.state(fx);                // 0.1.11.345
            case NanoPackets.FX_THERMAL_SCAN -> ThermalCamoFx.scan(fx);          // 0.1.11.347
            case NanoPackets.FX_THERMAL_SPOTTED -> ThermalCamoFx.spotted(fx);
            case NanoPackets.FX_JAM_LOST -> JammerFx.lost(fx);              // 0.1.11.348
            case NanoPackets.FX_JAM_RANGE -> JammerFx.range(fx);
            case NanoPackets.FX_GUIDED -> SmartGuidanceFx.marked(fx);   // 0.1.11.332
            case NanoPackets.FX_GUIDE_HIT -> SmartGuidanceFx.hit(fx);
            case NanoPackets.FX_TELEMETRY_SCAN -> GridTelemetryFx.scan(fx, self);   // 0.1.11.333
            case NanoPackets.FX_HOLO_VIEW -> HoloViewFx.accept(fx);   // 0.1.11.338
            case NanoPackets.FX_SHIELD_BREAK -> GridTelemetryFx.shieldBreak(fx, self);
            case NanoPackets.FX_DISCHARGE -> {
                if (self) coreActed(FrameCore.PROPULSION);
                NanoFx.startDischarge(fx, self);
            }
            case NanoPackets.FX_CORE_DENIED -> {
                if (self) {
                    coreDeniedAt = ticks;
                    coreDeniedReason = (int) fx.a();
                    play(mio_icif_sounds.NANO_DENIED.get(), 0.85F, 0.6F);
                }
            }
            default -> {
                // 0.1.10.0: quantum action effects share this payload (kinds 32 and up)
                if (fx.kind() >= NanoPackets.FX_SCHEME) SchemeClient.acceptFx(fx, self);
                else if (fx.kind() >= QuantumPackets.FX_BLINK) QuantumClient.acceptFx(fx, self);
            }
        }
    }

    private static void deny(int reason) {
        deniedAt[lastSlot] = ticks;
        deniedReason[lastSlot] = reason;
        var player = Minecraft.getInstance().player;
        if (lastSlot == RING && player != null) player.displayClientMessage(CoreHud.refusal(reason), true);   // no slot of the HUD says it
        play(mio_icif_sounds.NANO_DENIED.get(), 1.0F, 0.6F);
    }

    public static void play(SoundEvent sound, float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
    }

    // ------------------------------------------------------------------ ticks

    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
    public static final class GameEvents {
        @SubscribeEvent
        static void tick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer player = mc.player;
            if (player == null || mc.level == null) {
                clear();
                return;
            }
            ticks++;
            tickShown();
            boolean first = false, second = false;
            while (PRIMARY_KEY != null && PRIMARY_KEY.consumeClick()) first = true;
            while (SECONDARY_KEY != null && SECONDARY_KEY.consumeClick()) second = true;
            if (first && !held[0]) press(mc, player, 0);
            secondKey(mc, player, second && !held[1]);
            held[0] = HeldKeys.down(PRIMARY_KEY);
            held[1] = HeldKeys.down(SECONDARY_KEY);
            SchemeClient.tick();
            while (CORE_KEY != null && CORE_KEY.consumeClick()) pressCore(mc, player);
            int level = NanoSuit.hfLevel(player);
            if (level > hfLevel) hfSyncSince = ticks;
            hfLevel = level;
            hfSync = level > 0;
            NanoFx.tick(mc, ticks);
            QuantumActionFx.tick(mc, ticks);                  // 0.1.10.0 quantum action effects
            QuantumClient.tick(mc);                           // 0.1.10.1 bandwidth and synergies
        }

        /** The local Kinetic Dash: the client drives its own motion (smooth, no rubber band). */
        @SubscribeEvent
        static void playerTick(PlayerTickEvent.Pre event) {
            if (!(event.getEntity() instanceof LocalPlayer player) || dashTick < 0) return;
            if (dashTick >= DASH_PROFILE.length || player.isPassenger() || player.getAbilities().flying) {
                dashTick = -1;
                return;
            }
            float sum = 0;
            for (float w : DASH_PROFILE) sum += w;
            float speed = dashDistance * DASH_PROFILE[dashTick] / sum;
            Vec3 v = player.getDeltaMovement();
            double vy = player.onGround() ? 0.0 : Math.max(v.y, -0.04);
            player.setDeltaMovement(dashDir.x * speed, vy, dashDir.z * speed);
            player.fallDistance = 0;
            dashTick++;
        }

        /**
         * 0.1.8.6 local movement units (the client owns its motion): the adaptive soles climb and cling,
         * ice grip, and the shock gel landing window.
         */
        @SubscribeEvent
        static void playerTickPost(PlayerTickEvent.Post event) {
            if (!(event.getEntity() instanceof LocalPlayer player)) return;
            // shock gel: remember a landing from 2 blocks or more
            if (!player.onGround()) airFall = Math.max(airFall, player.fallDistance);
            else {
                if (!wasOnGround && airFall >= 2) landedAt = ticks;
                airFall = 0;
            }
            wasOnGround = player.onGround();
            int gecko = NanoSuit.level(player, NanoPart.GECKO_SETAE);
            if (gecko == 0 || player.getAbilities().flying || player.isPassenger()) return;
            Vec3 v = player.getDeltaMovement();
            if (player.isShiftKeyDown() && touchesWall(player)) {
                double climb = Figure.CLIMB.at(gecko) / 20;
                if (player.horizontalCollision) player.setDeltaMovement(v.x, climb, v.z);
                else player.setDeltaMovement(v.x, gecko >= 2 ? 0.0 : Math.max(v.y, -0.08), v.z);   // Mk.II clings, Mk.I slides slowly
                player.fallDistance = 0;
            } else if (player.onGround()) {
                // grip: on slippery blocks the feet hold like on stone
                var below = player.getBlockPosBelowThatAffectsMyMovement();
                float friction = player.level().getBlockState(below).getFriction(player.level(), below, player);
                if (friction > 0.7F) player.setDeltaMovement(v.x * 0.6 / friction, v.y, v.z * 0.6 / friction);
            }
        }

        /** Shock gel rebound: a jump right after a landing goes higher ({@link Figure#REBOUND}). */
        @SubscribeEvent
        static void jump(LivingEvent.LivingJumpEvent event) {
            if (!(event.getEntity() instanceof LocalPlayer player) || ticks - landedAt > NanoEvents.REBOUND_WINDOW) return;
            int gel = NanoSuit.level(player, SuitModuleType.SHOCK_GEL);
            if (gel == 0) return;
            landedAt = -100;
            Vec3 v = player.getDeltaMovement();
            player.setDeltaMovement(v.x * 1.15, v.y * (1 + Figure.REBOUND.at(gel)), v.z * 1.15);
        }

        /** The view widens during a dash (space stretch). */
        @SubscribeEvent
        static void fov(ComputeFovModifierEvent event) {
            if (dashTick < 0 || dashTick > DASH_PROFILE.length) return;
            float k = DASH_PROFILE[Math.min(DASH_PROFILE.length - 1, dashTick)];
            event.setNewFovModifier(event.getNewFovModifier() * (1.0F + 0.12F * k * NanoFxIntensity.get()));
        }
    }

    /**
     * The second key: a tap does its action, holding it opens the ring of all actions. While the two keys hold everything the
     * suit can do there is no ring, and the key acts at once.
     */
    private static void secondKey(Minecraft mc, LocalPlayer player, boolean clicked) {
        boolean down = HeldKeys.down(SECONDARY_KEY);
        if (ringWait) {
            if (down) return;
            ringWait = false;
        }
        if (mc.screen != null || player.isSpectator()) { ringHold = 0; return; }
        if (ringHold == 0) {
            if (!clicked) return;
            if (!down || SuitWheel.actions().size() <= 2) press(mc, player, 1);
            else ringHold = 1;
        } else if (!down) {
            ringHold = 0;
            press(mc, player, 1);
        } else if (++ringHold > RING_TICKS) {
            ringHold = 0;
            mc.setScreen(CommandWheelScreen.ring(CommandWheelClient.capture(player), SECONDARY_KEY));
        }
    }

    /** The ring closed: the key that is still held must not open it again. */
    public static void waitForRelease() {
        ringWait = HeldKeys.down(SECONDARY_KEY);
        ringHold = 0;
    }

    private static void press(Minecraft mc, LocalPlayer player, int slot) {
        if (mc.screen != null || player.isSpectator()) return;
        NanoPackets.CoreSync s = sync;
        String choice = s == null ? "" : slot == 0 ? s.primaryChoice() : s.secondaryChoice();
        boolean fixed = NanoSuit.CORE_BURST.equals(choice) || NanoSuit.SQUAD_FINISHER.equals(choice);
        act(slot, fixed ? choice : s == null ? "" : slot == 0 ? s.primaryKey() : s.secondaryKey(), false);
    }

    /**
     * Does an action: a unit, the core ({@link NanoSuit#CORE_BURST}) or the finisher of the squad. {@code slot}: the key it is on,
     * or {@link #RING}. {@code force}: also when the heat or the coherence does not cover it.
     */
    public static void act(int slot, String key, boolean force) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || player.isSpectator()) return;
        lastSlot = slot;
        NanoPackets.CoreSync s = sync;
        // 0.1.11.230 (key consolidation): the core action needs no nano core
        if (NanoSuit.CORE_BURST.equals(key)) {
            pressCore(mc, player);
            return;
        }
        // 0.1.11.311 (P8): the finisher of the squad (the command link is checked on the server)
        if (NanoSuit.SQUAD_FINISHER.equals(key)) {
            var finisher = SquadClient.finisher();   // the server decides; the slot answers at once
            if (!SquadClient.commander()) deny(NanoBursts.DENY_NONE);
            else if (finisher.cooldown() > 0) deny(NanoBursts.DENY_COOLDOWN);
            else if (finisher.charge() < 100) deny(DENY_CHARGING);
            else usedAt[slot] = ticks;
            SquadClient.send(WingmanCommands.A_FINISHER, 0);
            return;
        }
        // 0.1.10.0: the keys also serve the quantum actions (no nano core needed for those)
        // 0.1.11.447: nor for a nano unit in a lined quantum piece
        if (s == null || !s.online() && !s.quantum() && key.isEmpty() && slot != RING) {
            player.displayClientMessage(Component.translatable("hud.mio_icif.nano.no_core"), true);
            deny(NanoBursts.DENY_NONE);
            return;
        }
        if (key.isEmpty()) { deny(NanoBursts.DENY_NONE); return; }
        int cd = cooldown(key);
        if (QuantumActions.isActionKey(key)) {
            int why = QuantumClient.gate(key);
            if (why != 0) { deny(why); return; }
            if (cd > 2 && !QuantumClient.togglesOff(key)) { deny(NanoBursts.DENY_COOLDOWN); return; }
        } else {
            // a running camouflage always accepts the key (it switches off)
            boolean camoOff = key.equals(SuitModuleType.OPTICAL_CAMO.id()) && s.camoTicks() > 0;
            if (!camoOff) {
                if (lined(UnitRef.byKey(key))) {
                    if (QuantumClient.sync != null && QuantumClient.sync.decoherent() > 0) { deny(QuantumActions.DENY_DECOHERENT); return; }
                } else if (s.overheated()) { deny(NanoBursts.DENY_OVERHEAT); return; }
                if (cd > 2) { deny(NanoBursts.DENY_COOLDOWN); return; }
            }
        }
        var connection = mc.getConnection();
        if (connection == null || !connection.hasChannel(NanoPackets.BurstRequest.TYPE)) return;
        PacketDistributor.sendToServer(new NanoPackets.BurstRequest((byte) slot, player.zza, player.xxa, slot == RING ? key : "", force));
    }

    /** "V Quantum Blink": a key with the name of what it does now. */
    public static Component keyAction(int slot) {
        NanoPackets.CoreSync s = sync;
        String choice = s == null ? "" : slot == 0 ? s.primaryChoice() : s.secondaryChoice();
        boolean fixed = NanoSuit.CORE_BURST.equals(choice) || NanoSuit.SQUAD_FINISHER.equals(choice);
        String key = fixed ? choice : s == null ? "" : slot == 0 ? s.primaryKey() : s.secondaryKey();
        return Component.literal(slot == 0 ? keyLabel(PRIMARY_KEY, "V") : keyLabel(SECONDARY_KEY, "B")).append(" ")
            .append(key.isEmpty() ? Component.literal("-") : SuitWheel.name(key));
    }

    /** Ticks until {@code key} can act again; the server says it now and then, the client counts on. */
    static int cooldown(String key) {
        NanoPackets.CoreSync s = sync;
        if (s == null || key.isEmpty()) return 0;
        int left = key.equals(s.primaryKey()) ? s.primaryCooldown() : key.equals(s.secondaryKey()) ? s.secondaryCooldown() : s.cooldowns().getOrDefault(key, 0);
        return Math.max(0, left - (ticks - syncAt));
    }

    /**
     * An action as the ring shows it. {@code open}: a press does something now; {@code charged}: 0..1 of the wait that is over or
     * of the price that is there; {@code line}: what it does and costs, or why it does not work.
     */
    public record Offer(boolean open, boolean running, float charged, Component line) {}

    public static Offer offer(String key) {
        LocalPlayer player = Minecraft.getInstance().player;
        NanoPackets.CoreSync s = sync;
        if (player == null) return new Offer(false, false, 0, Component.empty());
        if (NanoSuit.CORE_BURST.equals(key)) {
            int left = coreCooldownLeft();
            boolean well = actingCore(player) == FrameCore.GRAVITON;
            return left > 0 ? waiting(left, coreCooldown()) : new Offer(true, false, 1, Component.translatable("gui.mio_icif.command.desc.core_" + (well ? "well" : "arc")));
        }
        if (NanoSuit.SQUAD_FINISHER.equals(key)) {
            boolean ready = WheelAction.FINISHER.enabled(true, false);
            return new Offer(ready, false, WheelAction.FINISHER.charged(), ready ? WheelAction.FINISHER.describe() : WheelAction.FINISHER.refusal());
        }
        UnitRef unit = UnitRef.byKey(key);
        if (unit == null || s == null) return new Offer(false, false, 0, CoreHud.refusal(NanoBursts.DENY_NONE));
        Component what = unit.builtin() == null ? unit.description() : ModuleText.action(unit.builtin());
        int left = cooldown(key);
        if (QuantumActions.isAction(unit)) {
            if (QuantumClient.runs(key)) return new Offer(true, true, 1, what);
            if (left > 2) return waiting(left, NanoSuit.cooldownMax(unit));
            int why = QuantumClient.gate(key);
            var spec = QuantumActions.spec(unit);
            return coherent(why, spec == null ? 0 : (float) spec.coherenceCost(), what);
        }
        SuitModuleType type = unit.builtin();
        if (type == SuitModuleType.OPTICAL_CAMO && camoNow() > 0 || type == SuitModuleType.KINETIC_MESH && meshNow() > 0) return new Offer(type == SuitModuleType.OPTICAL_CAMO, true, 1, what);
        if (left > 2) return waiting(left, NanoSuit.cooldownMax(unit));
        var spec = NanoSuit.burstSpec(unit);
        if (lined(unit)) {
            float cost = spec == null ? 0 : NanoBursts.linedCost(spec);
            return coherent(QuantumClient.refuses(cost, spec != null && spec.sustained()), cost, what);
        }
        if (s.overheated()) return new Offer(false, false, 0, CoreHud.refusal(NanoBursts.DENY_OVERHEAT));
        float room = s.heatCap() - s.heat(), price = spec == null ? 0 : spec.heat(), share = price <= 0 ? 1 : Math.min(1, room / price);
        return new Offer(true, false, share, share < 1 && !spec.sustained() ? Component.translatable("gui.mio_icif.command.force.heat", Math.round(s.heat() + price), Math.round(s.heatCap())) : what);
    }

    /** An action that is paid with coherence and does not wait any more. */
    private static Offer coherent(int refused, float price, Component what) {
        float have = QuantumClient.sync == null ? 0 : QuantumClient.sync.coherence();
        float share = price <= 0 || totality() ? 1 : Math.min(1, have / price);
        if (refused != 0) return new Offer(false, false, share, CoreHud.refusal(refused));
        return new Offer(true, false, share, QuantumClient.covers(price) ? what
            : Component.translatable("gui.mio_icif.command.force.coherence", Math.round(have), Math.round(price)));
    }

    /** A nano unit that works in a quantum piece with a Living Nano Lining: its action costs coherence and makes no heat, as on the server. */
    static boolean lined(@Nullable UnitRef unit) {
        LocalPlayer player = Minecraft.getInstance().player;
        return unit != null && player != null && SuitModules.hasLivingLining(SuitModules.wornPieceWith(player, unit));
    }

    private static Offer waiting(int left, int of) {
        return new Offer(false, false, 1 - Math.min(1, left / (float) Math.max(1, of)), Component.translatable("gui.mio_icif.command.waits", String.format(Locale.ROOT, "%.1f", left / 20F)));
    }

    /** True when a solid block touches the side of the player (a wall to climb or cling to). */
    static boolean touchesWall(LocalPlayer player) {
        return !player.level().noCollision(player, player.getBoundingBox().inflate(0.08, -0.1, 0.08));
    }

    /** HF sync level of the local player (blade tremble, HUD). */
    public static int hfLevel() {
        return hfLevel;
    }

    /** Last synced core state, or null. */
    @Nullable
    public static NanoPackets.CoreSync sync() {
        return sync;
    }

    /** Panel: assigns burst key {@code slot} ("" = automatic, "-" = nothing). */
    public static void assign(int slot, String key) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null || !connection.hasChannel(NanoPackets.BurstAssign.TYPE)) return;
        PacketDistributor.sendToServer(new NanoPackets.BurstAssign((byte) slot, key));
    }

    /** First-person blade tremble: the local player is in HF sync and holds this saber in the main hand. */
    public static boolean hfJitter(LocalPlayer player, ItemStack stack) {
        return hfSync && player.getMainHandItem() == stack;
    }

    /** The core that acts on the core key: the advanced propulsion core or the graviton bulwark; null without one. */
    @Nullable
    public static FrameCore actingCore(LocalPlayer player) {
        FrameCore core = FrameCores.core(player.getItemBySlot(EquipmentSlot.CHEST));
        return core == FrameCore.PROPULSION || core == FrameCore.GRAVITON ? core : null;
    }

    /** The core action key: arc discharge or gravity well. */
    private static void pressCore(Minecraft mc, LocalPlayer player) {
        if (mc.screen != null || player.isSpectator()) return;
        if (actingCore(player) == null) {
            player.displayClientMessage(Component.translatable("hud.mio_icif.core.no_burst"), true);
            coreDeniedAt = ticks;
            coreDeniedReason = CoreEvents.DENY_NO_CORE;
            return;
        }
        var connection = mc.getConnection();
        if (connection == null || !connection.hasChannel(NanoPackets.CoreBurst.TYPE)) return;
        PacketDistributor.sendToServer(new NanoPackets.CoreBurst());
    }

    /** Ticks of the last core action (the config value; the server decides), and what is left of them. */
    static int coreCooldown() { return lastCoreAction == FrameCore.GRAVITON ? CoreConfig.wellCooldown() : CoreConfig.dischargeCooldown(); }
    static int coreCooldownLeft() { return cooldown(CoreEvents.DISCHARGE_KEY); }
    private static FrameCore lastCoreAction = FrameCore.PROPULSION;
    /** The own core acted: its cooldown runs. */
    public static void coreActed(FrameCore core) {
        lastCoreAction = core;
        dischargeAt = ticks;
    }

    /** The own suit is in its totality. */
    public static boolean totality() {
        LocalPlayer p = Minecraft.getInstance().player;
        SuitProfile profile = p == null ? null : SuitProfile.existing(p);
        return profile != null && profile.totality.running(p.level().getGameTime());
    }

    /** 0.1.10.8: the heat and coherence that the HUD draws (eased toward the synced values). */
    static final HudLerp SHOWN_HEAT = new HudLerp(), SHOWN_COHERENCE = new HudLerp();

    private static void tickShown() {
        NanoPackets.CoreSync s = sync;
        if (s == null) SHOWN_HEAT.reset();
        else SHOWN_HEAT.tick(s.heat(), s.heatCap());
        var q = QuantumClient.sync;
        if (q == null) SHOWN_COHERENCE.reset();
        else SHOWN_COHERENCE.tick(q.coherence(), q.max());
    }

    static {
        ClientState.onSessionEnd(NanoClient::clear);
    }

    private static void clear() {
        sync = null;
        ringHold = 0;
        ringWait = false;
        dischargeAt = -10_000;
        SHOWN_HEAT.reset(); SHOWN_COHERENCE.reset();
        dashTick = -1;
        hfSync = false;
        hfLevel = 0;
    }

    /** Effect strength from the client config. */
    static final class NanoFxIntensity {
        static float get() {
            return FcsClientConfig.nanoFx();
        }
    }
}
