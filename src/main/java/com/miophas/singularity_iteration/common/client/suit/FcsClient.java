// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.suit.rule.Figure;
import com.miophas.singularity_iteration.common.suit.Coupling;
import com.miophas.singularity_iteration.common.suit.Couplings;
import com.miophas.singularity_iteration.common.client.hud.Visor;
import com.miophas.singularity_iteration.common.client.render.WorldFxEvent;
import com.mojang.blaze3d.platform.InputConstants;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.menu.tool.MeterHudPacket;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitPackets;
import com.miophas.singularity_iteration.common.suit.SuitSensorData;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;
import com.miophas.singularity_iteration.common.client.armory.BladeFxRenderer;
import com.miophas.singularity_iteration.common.client.armory.CommandFx;
import com.miophas.singularity_iteration.common.client.armory.GateFx;
import com.miophas.singularity_iteration.common.client.armory.HoloTable;
import com.miophas.singularity_iteration.common.client.armory.WingmanFx;
import com.miophas.singularity_iteration.common.client.armory.WingmanImpactFx;
import com.miophas.singularity_iteration.common.client.armory.WingmanStrikeFx;
import com.miophas.singularity_iteration.common.client.mio_icif_ClientEvents;
import com.miophas.singularity_iteration.common.client.suit.nano.QuantumClient;
import com.miophas.singularity_iteration.common.fcs.Intercept;
import com.miophas.singularity_iteration.common.fcs.TargetTracker;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.HoloView;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * Client controller of the FCS: key bindings, per-tick sensor work, and the world pass
 * (sensor wireframes, ballistic path, predicted tracks, blast zones).
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
@SuppressWarnings("null")
public final class FcsClient {
    private FcsClient() {}

    /** 0.1.11.230: switches the FCS HUD on or off (the HUD key, the command wheel). */
    public static void toggleHud(Player player) {
        boolean next = !FcsClientConfig.hudEnabled();
        if (FcsClientConfig.loaded()) {
            FcsClientConfig.HUD_ENABLED.set(next);
            FcsClientConfig.save();
        }
        player.displayClientMessage(Component.translatable(next ? "hud.mio_icif.fcs.on" : "hud.mio_icif.fcs.off"), true);
    }

    public static KeyMapping HUD_KEY;
    public static KeyMapping LAYOUT_KEY;
    /** 0.1.11.5 (H3): held, it opens the suit's detail view (the large holomap). Left Alt by default. */
    public static KeyMapping DETAIL_KEY;
    /** 0.1.11.5: forces the detail view on (capture scenes and tests); the key is still read as well. */
    public static boolean forceDetail;
    private static int tick;
    /** 0.1.10.0: the HUD was on last tick (the boot sequence runs on the rising edge). */
    private static boolean visorOn;
    private static BlockPos telemetryPos;

    @SubscribeEvent
    public static void onKeys(RegisterKeyMappingsEvent event) {
        // 0.1.11.230 (key consolidation): unbound by default; the command wheel's gear fan has the HUD and its layout, and a
        // hold of the panel key (left Alt) shows the detail view
        HUD_KEY = new KeyMapping("key.mio_icif.fcs_hud", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), "key.category.mio_icif");
        LAYOUT_KEY = new KeyMapping("key.mio_icif.hud_layout", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), "key.category.mio_icif");
        DETAIL_KEY = new KeyMapping("key.mio_icif.hud_detail", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), "key.category.mio_icif");
        event.register(HUD_KEY);
        event.register(LAYOUT_KEY);
        event.register(DETAIL_KEY);
    }

    /** 0.1.11.5 (H3): true while the detail view is held open (no screen open). */
    public static boolean detailHeld() {
        if (forceDetail) return true;
        return Minecraft.getInstance().screen == null
            && (DETAIL_KEY != null && DETAIL_KEY.isDown() || mio_icif_ClientEvents.armorFeaturesHeld());
    }

    /** 0.1.11.5 (H3): the mouse wheel zooms the detail holomap (Shift + wheel: elevation) instead of changing the slot. */
    @SubscribeEvent
    public static void onScroll(InputEvent.MouseScrollingEvent event) {
        if (!detailHeld() || !FcsState.active(SuitModuleType.HOLOMAP) || !FcsClientConfig.hudEnabled()) return;
        HoloMap.scroll(event.getScrollDeltaY(), Screen.hasShiftDown());
        event.setCanceled(true);
    }

    /** 0.1.8.0: projectiles of the local player feed the learned ballistic profiles. */
    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof Projectile p) {
            LearnedBallistics.onProjectile(p);
        }
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        // 0.1.9.1: Wingman and quantum suit effects (they read synced state; run before the HUD gates)
        WingmanFx.tick(mc);
        WingmanImpactFx.tick(mc);   // 0.1.11.302
        BladeFxRenderer.tick(mc);
        if (player != null && mc.level != null) QuantumFx.tick(mc);
        if (player == null || mc.level == null) {
            visorOn = false;
            return;
        }
        while (HUD_KEY != null && HUD_KEY.consumeClick()) toggleHud(player);
        while (LAYOUT_KEY != null && LAYOUT_KEY.consumeClick()) {
            if (mc.screen == null) mc.setScreen(new HudLayoutScreen(null));
        }
        tick++;
        LearnedBallistics.tick(player);                    // 0.1.8.0: learn the ballistics of any fired weapon
        SmartGuidanceClient.tick(mc, player);              // 0.1.8.0: smart trajectory guidance lock frame
        FcsState.update(player);
        SuitUpHud.tick(mc, player);                        // 0.1.11.289: first-person suit-up (before the visor boot check)
        boolean hud = FcsClientConfig.hudEnabled();
        // 0.1.10.0: the visor boots when the HUD comes on (helmet on, HUD key, first HUD unit)
        boolean visor = hud && FcsState.anyHud();
        if (visor && !visorOn && FcsClientConfig.visorBoot() && !SuitUpHud.ownsBoot()) {
            Visor.boot();
            SuitBoot.visor(player);                                     // 0.1.10.32 the visor lights from its centre
            play(mc, mio_icif_sounds.ARMOR_VISOR_CLOSE.get(), 1.0F, 0.6F);
            play(mc, mio_icif_sounds.VISOR_BOOT.get(), 1.0F, 0.5F);
        } else if (!visor && visorOn && player.isAlive()) play(mc, mio_icif_sounds.ARMOR_VISOR_OPEN.get(), 1.0F, 0.6F);
        visorOn = visor;
        // A decoherent quantum core refreshes the sensors at half rate 
        if (QuantumClient.decoherent() && (tick & 1) == 1) return;
        boolean esp = hud && FcsState.active(SuitModuleType.ENTITY_ESP);
        boolean predict = hud && FcsState.active(SuitModuleType.BEHAVIOR_PREDICTOR);
        boolean blast = hud && FcsState.active(SuitModuleType.THREAT_SENSOR);
        SensorTracker.tick(mc.level, player, esp, predict, blast);
        // 0.1.10.23 (P7): incoming projectile warning of the Threat Sensor
        ProjectileWatch.tick(mc, mc.level, player, hud && FcsState.active(SuitModuleType.THREAT_SENSOR));
        updateGlow(esp);

        if (hud && FcsState.active(SuitModuleType.ORE_SCANNER)) OreScanner.tick(mc.level, player.blockPosition());
        else OreScanner.reset();

        if (hud && FcsState.active(SuitModuleType.HOLOMAP)) HoloMap.tick(mc.level, player);
        HudMessages.tick(mc, player, hud && FcsState.anyHud());   // 0.1.11.5: the situational messages

        FcsState.ballistic = null;
        FcsState.spread = List.of();
        FcsState.leadTarget = null;
        FcsState.leadPoint = null;
        if (hud && FcsState.active(SuitModuleType.SMART_GUIDANCE)) solveBallistics(mc, player);
        cues(mc, player, blast);

        if (hud && FcsState.active(SuitModuleType.GRID_TELEMETRY)) {
            telemetryPos = null;
            // from level 2 on the sensor reads along the line of sight, below that the block in reach
            int level = SuitModules.level(player, SuitModuleType.GRID_TELEMETRY);
            double reach = Figure.GRID_REACH.at(level);
            HitResult look = level >= 2 ? player.pick(reach, 1.0F, false) : mc.hitResult;
            if (look instanceof BlockHitResult bhr && bhr.getType() == HitResult.Type.BLOCK
                    && mc.level.getBlockEntity(bhr.getBlockPos()) != null
                    && bhr.getBlockPos().distToCenterSqr(player.position()) < reach * reach) {
                telemetryPos = bhr.getBlockPos();
                if (tick % 10 == 0) send(new MeterHudPacket.Request(telemetryPos));
            }
            if (tick % 20 == 5) send(new SuitPackets.ChunkGridRequest());
        } else {
            telemetryPos = null;
        }
        // 0.1.11.338: tell the server when the holomap detail view starts and stops (others see a cube), again every 2 s
        boolean viewing = hud && FcsState.active(SuitModuleType.HOLOMAP) && detailHeld();
        if (viewing != holoViewing || viewing && tick % 40 == 0) {
            holoViewing = viewing;
            send(new HoloView.View(viewing));
        }
    }

    private static boolean holoViewing;

    private static boolean wasOnTarget;
    private static int beepCooldown;

    /** Audio cues: lock chirp when the ballistic path first hits a creature, blast warning beeps. */
    private static void cues(Minecraft mc, LocalPlayer player, boolean blast) {
        boolean onTarget = FcsState.ballistic != null && FcsState.ballistic.target() != null;
        if (onTarget && !wasOnTarget) play(mc, mio_icif_sounds.FCS_LOCK.get(), 1.0F, 0.45F);
        wasOnTarget = onTarget;
        if (beepCooldown > 0) beepCooldown--;
        if (!blast || beepCooldown > 0) return;
        float soonest = Float.MAX_VALUE;
        boolean close = false;
        for (SensorTracker.Blast b : SensorTracker.blasts()) {
            double d = Math.sqrt(b.entity().distanceToSqr(player));
            if (d > b.radius() * 2.5) continue;
            close = true;
            soonest = Math.min(soonest, b.timed() ? b.seconds() : 3F);   // 0.1.10.5: a charge without a timer beeps slowly
        }
        if (!close) return;
        // cadence speeds up as the fuse burns: 12 ticks apart at 3 s, 2 ticks apart near zero
        beepCooldown = Math.max(2, Math.min(12, Math.round(soonest * 4)));
        play(mc, mio_icif_sounds.FCS_BLAST_BEEP.get(), soonest < 1 ? 1.25F : 1.0F, 0.5F);
    }

    private static void play(Minecraft mc, SoundEvent sound, float pitch, float volume) {
        mc.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
    }

    private static void send(CustomPacketPayload payload) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection != null && connection.hasChannel(payload.type())) PacketDistributor.sendToServer(payload);
    }

    public static BlockPos telemetryPos() { return telemetryPos; }

    private static void updateGlow(boolean esp) {
        FcsState.GLOW.clear();
        FcsState.GLOW_COLOR.clear();
        if (!esp || !FcsClientConfig.outlines()) return;
        double range = SensorTracker.espRange();                      // 0.1.10.1 Mk.II range
        for (SensorTracker.Track t : SensorTracker.tracks()) {
            if (t.entity().distanceToSqr(Minecraft.getInstance().player) > range * range) continue;
            int threat = SuitSensorData.threatLevel(t.entity().getId());
            int color = threat == 2 ? FcsDraw.RED : threat == 1 ? FcsDraw.YELLOW : SensorTracker.color(t.kind());
            FcsState.GLOW.add(t.entity().getId());
            FcsState.GLOW_COLOR.put(t.entity().getId(), color);
        }
        // 0.1.10.1 Threat Sight synergy: every creature that hunts the wearer glows red through walls, out of ESP range too
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && Couplings.active(player, Coupling.THREAT_SIGHT)) {
            for (var e : SuitSensorData.threats().int2ByteEntrySet()) {
                if (e.getByteValue() < 2) continue;
                FcsState.GLOW.add(e.getIntKey());
                FcsState.GLOW_COLOR.put(e.getIntKey(), FcsDraw.RED);
            }
        }
    }

    /** True when {@code stack} has the multishot enchantment. */
    private static boolean multishot(LocalPlayer player, ItemStack stack) {
        try {
            var holder = player.level().registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                .getHolderOrThrow(Enchantments.MULTISHOT);
            return EnchantmentHelper.getItemEnchantmentLevel(holder, stack) > 0;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static void solveBallistics(Minecraft mc, LocalPlayer player) {
        var stack = player.getMainHandItem();
        BallisticSolver.Profile profile = BallisticSolver.profile(player, stack);
        if (profile == null) {
            stack = player.getOffhandItem();
            profile = BallisticSolver.profile(player, stack);
        }
        if (profile == null) return;
        FcsState.ballistic = BallisticSolver.solve(player, profile);
        // 0.1.10.1 Mk.II: the two side shots of a multishot weapon (vanilla spread: 10 degrees)
        FcsState.spread = List.of();
        if (SuitModules.level(player, SuitModuleType.SMART_GUIDANCE) >= 2 && multishot(player, stack)) {
            FcsState.spread = List.of(BallisticSolver.solve(player, profile, -10F), BallisticSolver.solve(player, profile, 10F));
        }
        // lead: the creature nearest the aim line within 8 degrees and 96 m
        Vec3 eye = player.getEyePosition(), look = player.getViewVector(1.0F);
        LivingEntity best = null;
        double bestDot = Math.cos(Math.toRadians(8));
        for (SensorTracker.Track t : SensorTracker.tracks()) {
            Vec3 to = t.entity().getBoundingBox().getCenter().subtract(eye);
            double d = to.length();
            if (d < 2 || d > 96) continue;
            double dot = look.dot(to.scale(1 / d));
            if (dot > bestDot) { bestDot = dot; best = t.entity(); }
        }
        if (best == null) {
            for (Entity e : mc.level.getEntities(player, player.getBoundingBox().inflate(96), e -> e instanceof LivingEntity && e.isAlive())) {
                Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
                double d = to.length();
                if (d < 2) continue;
                double dot = look.dot(to.scale(1 / d));
                if (dot > bestDot) { bestDot = dot; best = (LivingEntity) e; }
            }
        }
        if (best != null) {
            FcsState.leadTarget = best;
            FcsState.leadPoint = aimPipper(player, profile, best);
        } else {
            leadTracker = null;
        }
    }

    // ------------------------------------------------------------------ 0.1.10.20: fire control (P1, P3)

    /** The motion estimate of the lead target (one target; a new target starts a new estimate). */
    private static TargetTracker leadTracker;
    private static int leadTrackerId = Integer.MIN_VALUE;
    private static Intercept.Solution leadSolution;

    /**
     * The aim pipper: the point on the launch direction that hits {@code target} (the diamond "LEAD" of the HUD; put the
     * crosshair on it), or null when the shot cannot reach it. The solution includes gravity, drag, the player's own
     * velocity and the target motion during the flight ({@code common.fcs.Intercept}); the target motion comes from a
     * {@code TargetTracker} (three-step velocity, arcs for a circling target). Before 0.1.10.20 the diamond was the target
     * position after a flight time that ignored gravity and the needed pitch (one pass, a one-tick velocity): at 30 m with
     * a full bow it was about 2.5 blocks off, at 60 m about 10.
     */
    private static Vec3 aimPipper(LocalPlayer player, BallisticSolver.Profile profile, LivingEntity target) {
        if (leadTracker == null || leadTrackerId != target.getId()) {
            leadTracker = new TargetTracker();
            leadTrackerId = target.getId();
            leadSolution = null;
        }
        Vec3 feet = target.position();
        leadTracker.update(feet.x, feet.y, feet.z);
        double lift = target.getBbHeight() * 0.5, y0 = feet.y + lift;
        double[] v = new double[3];
        leadTracker.velocity(v);
        boolean flying = !target.onGround() && target.isNoGravity();
        double vy = flying ? v[1] : 0;
        var tracker = leadTracker;
        double[] horizontal = new double[2];
        Intercept.TargetPath path = (ticks, out) -> {
            tracker.predictHorizontal(ticks, horizontal);
            out[0] = horizontal[0]; out[1] = y0 + vy * ticks; out[2] = horizontal[1];
        };
        Vec3 own = player.getDeltaMovement();
        double[] launch = {player.getX(), player.getEyeY() - 0.1, player.getZ()};
        double[] shooter = {own.x, player.onGround() ? 0.0 : own.y, own.z};
        var solution = Intercept.solve(
            new Intercept.Profile(profile.speed(), profile.gravity(), profile.drag()),
            launch, shooter, path, leadSolution);
        leadSolution = solution;
        if (solution == null) return null;
        double[] hit = new double[3];
        path.at(solution.ticks(), hit);
        double range = Math.sqrt((hit[0] - launch[0]) * (hit[0] - launch[0]) + (hit[1] - launch[1]) * (hit[1] - launch[1])
            + (hit[2] - launch[2]) * (hit[2] - launch[2]));
        return new Vec3(launch[0] + solution.dx() * range, launch[1] + solution.dy() * range, launch[2] + solution.dz() * range);
    }

    // ------------------------------------------------------------------ world pass

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            FcsProjection.capture(new Matrix4f(event.getProjectionMatrix()), new Matrix4f(event.getModelViewMatrix()),
                event.getCamera().getPosition());
        }
    }

    /** The effects that keep an order among themselves. */
    @SubscribeEvent
    static void onWorldFx(WorldFxEvent event) {
        GateFx.render(event);            // 0.1.10.32 transfer gates
        WingmanFx.render(event);         // 0.1.9.1 Wingman lock-on, flashes, jets
        WingmanImpactFx.render(event);   // 0.1.11.302 hits, kills, wind-ups
        WingmanStrikeFx.render(event);   // 0.1.11.461 also the marks of the turrets, with the Wingmen effects off too
        BladeFxRenderer.render(event);   // collab SlashBlade 3D FX
        CommandFx.render(event);         // 0.1.10.2 orders, markers, recall
        HoloTable.render(event);         // 0.1.10.2 3D holo table
    }
}
