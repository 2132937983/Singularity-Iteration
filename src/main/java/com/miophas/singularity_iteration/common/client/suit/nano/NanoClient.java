// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit.nano;

import com.miophas.singularity_iteration.common.client.mio_icif_ClientEvents;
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
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * Client controller of the nano suit (0.1.8.5): burst keys (V primary, B secondary), the synced
 * nano core state, the Kinetic Dash motion of the local player and the effect timeline that
 * {@link NanoFx} and {@link NanoHud} draw.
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
    static final int[] usedAt = {-100, -100}, deniedAt = {-100, -100}, deniedReason = {0, 0};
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
        if (p == null || !p.onGround() || NanoSuit.level(p, com.miophas.singularity_iteration.common.suit.SuitModuleType.SHOCK_GEL) == 0) return -1;
        float left = com.miophas.singularity_iteration.common.suit.nano.NanoEvents.REBOUND_WINDOW - (ticks - landedAt) - partial + 1;
        return left > 0 ? left : -1;
    }
    private static double airFall;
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
        String core = com.miophas.singularity_iteration.common.suit.nano.NanoSuit.CORE_BURST;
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
        if (s.length() <= 3) return s.toUpperCase(java.util.Locale.ROOT);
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
            PRIMARY_KEY = new KeyMapping("key.siteration.nano_burst_primary", net.neoforged.neoforge.client.settings.KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, mio_icif_ClientEvents.KEY_CATEGORY);
            SECONDARY_KEY = new KeyMapping("key.siteration.nano_burst_secondary", net.neoforged.neoforge.client.settings.KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, mio_icif_ClientEvents.KEY_CATEGORY);
            // 0.1.11.230 (key consolidation): unbound by default; the core burst is an action the panel puts on V or B
            CORE_KEY = new KeyMapping("key.siteration.core_burst", net.neoforged.neoforge.client.settings.KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), mio_icif_ClientEvents.KEY_CATEGORY);
            event.register(PRIMARY_KEY);
            event.register(SECONDARY_KEY);
            event.register(CORE_KEY);
        }

        @SubscribeEvent
        static void pipelines(RegisterRenderPipelinesEvent event) {
            NanoRender.registerPipelines(event);
        }

        @SubscribeEvent
        static void layers(RegisterGuiLayersEvent event) {
            event.registerAbove(VanillaGuiLayers.CROSSHAIR, Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "nano_hud"), NanoHud::render);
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
                view.reserve = s.reserve();
                view.heat = s.heat();
                view.overheated = s.overheated();
                view.primary = s.primaryChoice();
                view.secondary = s.secondaryChoice();
                view.camoTicks = s.camoTicks();
                return view;
            };
            // 0.1.10.4: unit tooltips name the keys as they are bound now
            com.miophas.singularity_iteration.common.suit.SuitModuleItem.ACTION_KEYS = () -> fullName(PRIMARY_KEY, "V") + "/" + fullName(SECONDARY_KEY, "B");
        }

        private static String fullName(@Nullable KeyMapping key, String fallback) {
            return key == null ? fallback : key.getTranslatedKeyMessage().getString();
        }
    }

    // ------------------------------------------------------------------ packets

    static void acceptSync(NanoPackets.CoreSync s) {
        sync = s;
        syncAt = ticks;
        com.miophas.singularity_iteration.common.suit.nano.NanoConfig.serverDisabled = s.disabled();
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
                if (self && (int) fx.a() == com.miophas.singularity_iteration.common.suit.quantum.QuantumActions.DENY_BLOCKED) QuantumActionFx.blinkBlocked();
                // 0.1.11.336: a refused volley: a scan fan that finds nothing, or a thread that breaks
                if (self && (int) fx.a() == com.miophas.singularity_iteration.common.suit.quantum.QuantumActions.DENY_NO_TARGET) QuantumActionFx.volleyRefused(0);
                if (self && (int) fx.a() == com.miophas.singularity_iteration.common.suit.quantum.QuantumActions.DENY_NO_WINGMAN) QuantumActionFx.volleyRefused(1);
            }
            case NanoPackets.FX_MESH_ON -> {
                if (self) usedAt[lastSlot] = ticks;
                NanoFx.meshOn(fx.entityId(), (int) fx.a(), (int) fx.b());
            }
            case NanoPackets.FX_MESH_OFF -> NanoFx.meshOff(fx.entityId());
            case NanoPackets.FX_MESH_HIT -> NanoFx.meshHit(fx.entityId(), new Vec3(fx.a(), fx.b(), fx.c()));
            case NanoPackets.FX_ARMOR_HIT -> com.miophas.singularity_iteration.common.client.suit.SuitRippleLayer.hit(fx.entityId(),
                new Vec3(fx.a(), fx.b(), fx.c()), fx.x());
            case NanoPackets.FX_RECON -> {
                if (self) {
                    usedAt[lastSlot] = ticks;
                    NanoFx.recon(fx.targets(), (int) fx.a());
                }
            }
            case NanoPackets.FX_RECON_CLOUD -> NanoFx.reconCloud(fx);
            case NanoPackets.FX_REBOUND -> {
                NanoFx.rebound(fx);
                com.miophas.singularity_iteration.common.client.suit.ShockGelFx.rebound(fx);         // 0.1.11.350
            }
            case NanoPackets.FX_GEL_LAND -> com.miophas.singularity_iteration.common.client.suit.ShockGelFx.land(fx);
            case NanoPackets.FX_GEL_SAVED -> com.miophas.singularity_iteration.common.client.suit.ShockGelFx.saved(fx);
            case NanoPackets.FX_REPAIR -> com.miophas.singularity_iteration.common.client.suit.SelfRepairClient.event(fx, self);   // 0.1.11.330
            case NanoPackets.FX_FILTER -> com.miophas.singularity_iteration.common.client.suit.PassiveModuleFx.filtered(fx, self);   // 0.1.11.331
            case NanoPackets.FX_THERMO -> com.miophas.singularity_iteration.common.client.suit.PassiveModuleFx.thermo(fx, self);     // 0.1.11.344
            case NanoPackets.FX_FINS -> com.miophas.singularity_iteration.common.client.suit.HeatSinkFinsFx.state(fx);                // 0.1.11.345
            case NanoPackets.FX_THERMAL_SCAN -> com.miophas.singularity_iteration.common.client.suit.ThermalCamoFx.scan(fx);          // 0.1.11.347
            case NanoPackets.FX_THERMAL_SPOTTED -> com.miophas.singularity_iteration.common.client.suit.ThermalCamoFx.spotted(fx);
            case NanoPackets.FX_JAM_LOST -> com.miophas.singularity_iteration.common.client.suit.JammerFx.lost(fx);              // 0.1.11.348
            case NanoPackets.FX_JAM_RANGE -> com.miophas.singularity_iteration.common.client.suit.JammerFx.range(fx);
            case NanoPackets.FX_GUIDED -> com.miophas.singularity_iteration.common.client.suit.SmartGuidanceFx.marked(fx);   // 0.1.11.332
            case NanoPackets.FX_GUIDE_HIT -> com.miophas.singularity_iteration.common.client.suit.SmartGuidanceFx.hit(fx);
            case NanoPackets.FX_TELEMETRY_SCAN -> com.miophas.singularity_iteration.common.client.suit.GridTelemetryFx.scan(fx, self);   // 0.1.11.333
            case NanoPackets.FX_HOLO_VIEW -> com.miophas.singularity_iteration.common.client.suit.HoloViewFx.accept(fx);   // 0.1.11.338
            case NanoPackets.FX_SHIELD_BREAK -> com.miophas.singularity_iteration.common.client.suit.GridTelemetryFx.shieldBreak(fx, self);
            case NanoPackets.FX_DISCHARGE -> {
                if (self) dischargeAt = ticks;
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
                if (fx.kind() >= com.miophas.singularity_iteration.common.suit.quantum.QuantumPackets.FX_BLINK) QuantumClient.acceptFx(fx, self);
            }
        }
    }

    private static void deny(int reason) {
        deniedAt[lastSlot] = ticks;
        deniedReason[lastSlot] = reason;
        play(mio_icif_sounds.NANO_DENIED.get(), 1.0F, 0.6F);
    }

    static void play(SoundEvent sound, float pitch, float volume) {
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
            while (PRIMARY_KEY != null && PRIMARY_KEY.consumeClick()) press(mc, player, 0);
            while (SECONDARY_KEY != null && SECONDARY_KEY.consumeClick()) press(mc, player, 1);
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
         * 0.1.8.6 local movement units (the client owns its motion): gecko setae climb and cling,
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
            int gecko = NanoSuit.level(player, com.miophas.singularity_iteration.common.suit.SuitModuleType.GECKO_SETAE);
            if (gecko == 0 || player.getAbilities().flying || player.isPassenger()) return;
            Vec3 v = player.getDeltaMovement();
            if (player.isShiftKeyDown() && touchesWall(player)) {
                double climb = gecko >= 2 ? 0.3 : 0.2;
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

        /** Shock gel rebound: a jump right after a landing goes higher (Mk.I x1.5, Mk.II x1.8). */
        @SubscribeEvent
        static void jump(net.neoforged.neoforge.event.entity.living.LivingEvent.LivingJumpEvent event) {
            if (!(event.getEntity() instanceof LocalPlayer player) || ticks - landedAt > com.miophas.singularity_iteration.common.suit.nano.NanoEvents.REBOUND_WINDOW) return;
            int gel = NanoSuit.level(player, com.miophas.singularity_iteration.common.suit.SuitModuleType.SHOCK_GEL);
            if (gel == 0) return;
            landedAt = -100;
            Vec3 v = player.getDeltaMovement();
            player.setDeltaMovement(v.x * 1.15, v.y * (gel >= 2 ? 1.8 : 1.5), v.z * 1.15);
        }

        /** The view widens during a dash (space stretch). */
        @SubscribeEvent
        static void fov(ComputeFovModifierEvent event) {
            if (dashTick < 0 || dashTick > DASH_PROFILE.length) return;
            float k = DASH_PROFILE[Math.min(DASH_PROFILE.length - 1, dashTick)];
            event.setNewFovModifier(event.getNewFovModifier() * (1.0F + 0.12F * k * NanoFxIntensity.get()));
        }

        @SubscribeEvent
        static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
            clear();
        }
    }

    private static void press(Minecraft mc, LocalPlayer player, int slot) {
        if (mc.screen != null || player.isSpectator()) return;
        lastSlot = slot;
        NanoPackets.CoreSync s = sync;
        // 0.1.11.230 (key consolidation): a key set to the core burst fires the arc discharge (no nano core needed)
        if (s != null && com.miophas.singularity_iteration.common.suit.nano.NanoSuit.CORE_BURST.equals(slot == 0 ? s.primaryChoice() : s.secondaryChoice())) {
            pressCore(mc, player);
            return;
        }
        // 0.1.11.311 (P8): a key set to the squad finisher releases it (the command link is checked on the server)
        if (s != null && com.miophas.singularity_iteration.common.suit.nano.NanoSuit.SQUAD_FINISHER.equals(slot == 0 ? s.primaryChoice() : s.secondaryChoice())) {
            com.miophas.singularity_iteration.common.client.armory.SquadClient.send(com.miophas.singularity_iteration.common.armory.WingmanCommands.A_FINISHER,
                com.miophas.singularity_iteration.common.armory.WingmanCommandPackets.ALL, (byte) 0, null, -1);
            return;
        }
        // 0.1.10.0: the keys also serve the quantum actions (no nano core needed for those)
        if (s == null || !s.online() && !s.quantum()) {
            player.sendOverlayMessage(Component.translatable("hud.siteration.nano.no_core"));
            deny(NanoBursts.DENY_NONE);
            return;
        }
        String key = slot == 0 ? s.primaryKey() : s.secondaryKey();
        if (key.isEmpty()) { deny(NanoBursts.DENY_NONE); return; }
        int cd = slot == 0 ? s.primaryCooldown() : s.secondaryCooldown();
        if (com.miophas.singularity_iteration.common.suit.quantum.QuantumActions.isActionKey(key)) {
            int why = QuantumClient.gate(key);
            if (why != 0) { deny(why); return; }
            if (cd > 2 && !QuantumClient.togglesOff(key)) { deny(NanoBursts.DENY_COOLDOWN); return; }
        } else {
            // a running camouflage always accepts the key (it switches off)
            boolean camoOff = key.equals(com.miophas.singularity_iteration.common.suit.SuitModuleType.OPTICAL_CAMO.id()) && s.camoTicks() > 0;
            if (!camoOff) {
                if (s.overheated()) { deny(NanoBursts.DENY_OVERHEAT); return; }
                if (cd > 2) { deny(NanoBursts.DENY_COOLDOWN); return; }
            }
        }
        var connection = mc.getConnection();
        if (connection == null || !connection.hasChannel(NanoPackets.BurstRequest.TYPE)) return;
        ClientPacketDistributor.sendToServer(new NanoPackets.BurstRequest((byte) slot, player.zza, player.xxa));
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
        ClientPacketDistributor.sendToServer(new NanoPackets.BurstAssign((byte) slot, key));
    }

    /** First-person blade tremble: the local player is in HF sync and holds this saber in the main hand. */
    public static boolean hfJitter(LocalPlayer player, net.minecraft.world.item.ItemStack stack) {
        return hfSync && player.getMainHandItem() == stack;
    }

    /** 0.1.9.0: the core burst key. Only the advanced propulsion core has a burst. */
    private static void pressCore(Minecraft mc, LocalPlayer player) {
        if (mc.screen != null || player.isSpectator()) return;
        var chest = player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST);
        if (com.miophas.singularity_iteration.common.suit.core.FrameCores.core(chest) != com.miophas.singularity_iteration.common.suit.core.FrameCore.PROPULSION) {
            player.sendOverlayMessage(Component.translatable("hud.siteration.core.no_burst"));
            coreDeniedAt = ticks;
            coreDeniedReason = com.miophas.singularity_iteration.common.suit.core.CoreEvents.DENY_NO_CORE;
            return;
        }
        var connection = mc.getConnection();
        if (connection == null || !connection.hasChannel(NanoPackets.CoreBurst.TYPE)) return;
        ClientPacketDistributor.sendToServer(new NanoPackets.CoreBurst());
    }

    /** Ticks left of the own arc discharge cooldown (from the config value; the server decides). */
    static int dischargeCooldownLeft() {
        return Math.max(0, com.miophas.singularity_iteration.common.suit.core.CoreConfig.dischargeCooldown() - (ticks - dischargeAt));
    }

    /** 0.1.10.8: the reserve, heat and coherence that the HUD draws (eased toward the synced values). */
    static final HudLerp SHOWN_RESERVE = new HudLerp(), SHOWN_HEAT = new HudLerp(), SHOWN_COHERENCE = new HudLerp();

    private static void tickShown() {
        NanoPackets.CoreSync s = sync;
        if (s == null) { SHOWN_RESERVE.reset(); SHOWN_HEAT.reset(); }
        else { SHOWN_RESERVE.tick(s.reserve(), 100F); SHOWN_HEAT.tick(s.heat(), s.heatCap()); }
        var q = QuantumClient.sync;
        if (q == null) SHOWN_COHERENCE.reset();
        else SHOWN_COHERENCE.tick(q.coherence(), q.max());
    }

    static void clear() {
        sync = null;
        SHOWN_RESERVE.reset(); SHOWN_HEAT.reset(); SHOWN_COHERENCE.reset();
        dashTick = -1;
        hfSync = false;
        hfLevel = 0;
        NanoFx.clear();
        QuantumClient.clear();
    }

    /** Effect strength from the client config. */
    static final class NanoFxIntensity {
        static float get() {
            return com.miophas.singularity_iteration.common.client.suit.FcsClientConfig.nanoFx();
        }
    }
}
