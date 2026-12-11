// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.mio_icif_ClientEvents;
import com.miophas.singularity_iteration.common.client.render.SiRenderTypes;
import com.miophas.singularity_iteration.common.client.suit.nano.QuantumClient;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.ManeuverMode;
import com.miophas.singularity_iteration.common.suit.ManeuverRules;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.SuitPackets;
import com.miophas.singularity_iteration.common.suit.SuitSensorData;
import com.miophas.singularity_iteration.common.suit.core.FrameCore;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
import com.miophas.singularity_iteration.core.prefab.item.AbstractElectricArmor;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * Special Maneuver Mode, client half (0.1.7.34). Original SI implementation. The one console
 * switch arms all parts of this class. When the switch is on and the player flies, all parts apply.
 *
 * <ul>
 *   <li><b>Throttle flight model.</b> The sprint or boost key opens a throttle (0..1). When the key
 *       is released, the throttle closes two times as fast. A tap on sneak locks the throttle. The
 *       target speed is throttle x {@link ManeuverMode#MAX_SPEED}. Each tick the mode moves the
 *       velocity of the player towards the view axis by the grip fraction (see
 *       {@link ManeuverMode#grip}). Thus the momentum continues through turns, and the flyer drifts
 *       wide at high speed. At throttle 0 the mode also controls the hover movement. The hover
 *       starts and stops smoothly. Vanilla creative flight stops at once.</li>
 *   <li><b>Take-off.</b> When flight starts within 4 ticks after the player was on the ground (a
 *       double jump), the mode launches the player upwards with a ground shock (dust ring and
 *       sound).</li>
 *   <li><b>Pose.</b> Hover: the body leans a little forward and moves up and down slowly (heave).
 *       The arms are low and back, the fists out. The mixin {@code PlayerManeuverPoseMixin} sets the
 *       limbs. Cruise: the body lines up with the flight path and banks into turns. At full throttle
 *       one arm points forward.</li>
 *   <li><b>Effects.</b> Speed FOV, camera bank, wake trails from hands and feet, a vapour cone near
 *       the shock barrier, a shock ring and boom when the throttle crosses
 *       {@link ManeuverMode#SHOCK_THROTTLE}, a wind sound loop, and the aircraft-style flight HUD.</li>
 * </ul>
 *
 * <p><b>Ownership.</b> The local client owns the motion of the local player. It sends the throttle
 * and stick to the server ({@link #sendState}). The server relays them to other clients. This class
 * uses the relayed state of remote players only for the pose and the effects.
 *
 * <p><b>Timing.</b> Movement and trails run per client tick (20 Hz). The pose, the cone, the
 * rings and the HUD run per frame. The pose uses wall-clock time steps, so it is the same at all
 * frame rates.
 *
 * <p><b>Thread.</b> All methods run on the client thread. The level and the local player must not
 * be null, unless a method tests for null itself.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
@SuppressWarnings("null")
public final class ManeuverModeClient {
    private ManeuverModeClient() {}

    /**
     * Hover model, per tick. HOVER_ACCEL: added velocity in blocks per tick along the stick.
     * HOVER_DRAG: horizontal velocity multiplier. HOVER_MAX: horizontal speed limit in blocks per
     * tick. With full stick, the speed settles at {@code HOVER_ACCEL / (1 - HOVER_DRAG)} = 0.54
     * blocks per tick. Thus HOVER_MAX applies only when the flyer comes into hover faster than that.
     */
    private static final double HOVER_ACCEL = 0.075, HOVER_DRAG = 0.86, HOVER_MAX = 0.62;
    /**
     * Sideways velocity in blocks per tick that the strafe keys add in cruise. The grip pulls it
     * back. Thus the steady sideways speed is about LATERAL / grip.
     */
    private static final double LATERAL = 0.035;

    // ---- local flyer
    /** True while the local player is in maneuver flight. */
    private static boolean flying;
    /**
     * Velocity of the local flyer in blocks per tick. The mode keeps its own copy, because vanilla
     * travel applies flight friction to the delta movement after each move. This copy does not get
     * that friction.
     */
    private static Vec3 velocity = Vec3.ZERO;
    /** Throttle of this tick and of the previous tick, 0..1. The HUD and the pose interpolate them. */
    private static float throttle, prevThrottle;
    private static boolean locked, sneakWasDown;
    /** Stick input of this tick: the sign of the forward and strafe impulses, -1, 0 or 1. */
    private static float stickForward, stickSideways;
    /** takeoffTicks: launch ticks left. groundTicks: ticks left in which a flight start counts as take-off. */
    private static int takeoffTicks, groundTicks;
    /** Measured speed (distance moved in the tick) of this tick and of the previous tick, in blocks per tick. */
    private static double speed, prevSpeed;
    /** Camera roll in degrees, smoothed. */
    private static float roll;
    /** View yaw of the last camera frame, in degrees. */
    private static float lastYaw = Float.NaN;
    /** FOV increase as a fraction, smoothed. 0..0.38. */
    private static float fovBlend;
    /** Ticks since the last state packet. */
    private static int sendTimer, sendV2Timer;
    private static SuitPackets.ManeuverInput lastSent;
    private static SuitPackets.ManeuverControl lastSentV2;
    private static WindSound wind;
    private static EmHumSound emHum;

    // ---- Special Maneuver V2 local state (4-stage physics, context gestures, autopilot, 3D telemetry)
    private static int clientTicks;
    private static boolean slipstream, airBraking, autopilot, gravitonSlamming, chunkBuffered;
    private static float slipBlend;
    private static boolean boostWasDown, apIgnoreForwardUntilRelease;
    private static int lastBoostPressTick = -100, lastSneakPressTick = -100, brakeStopPauseTicks;
    private static double lockedSpeed, apAltitude, lastAheadGroundY = Double.NaN, slamSpeed, radarAlt = 128.0;
    private static float apYaw, currentG = 1.0F, camYawRate;
    private static long lastCamNs, ownSlipstreamAt;
    private static Vec3 prevTickVel = Vec3.ZERO;

    private record TransitFlash(Vec3 pos, Vec3 axis, byte kind, long startMs, boolean own) { }
    private static final List<TransitFlash> TRANSIT_FLASHES = new ArrayList<>();
    private record PendingThunder(long dueGameTime, Vec3 pos, byte kind, double distance) { }
    private static final List<PendingThunder> PENDING_THUNDERS = new ArrayList<>();

    static {
        SuitSensorData.MANEUVER_V2_HOOK = ManeuverModeClient::onManeuverV2Packet;
        SuitSensorData.TRANSIT_HOOK = ManeuverModeClient::onTransitCue;
    }

    /**
     * One shock ring in the world.
     *
     * @param pos   the ring start position, at the body centre of the flyer.
     * @param axis  the unit flight direction at the time of the boom.
     * @param start the wall-clock start time in milliseconds.
     * @param own   true for the boom of the local player (no flash at the camera in first person).
     */
    private record Boom(Vec3 pos, Vec3 axis, long start, boolean own, int entity) { }
    /** Live shock rings. At most 8. A ring lives 900 ms. */
    private static final List<Boom> BOOMS = new ArrayList<>();

    /**
     * Visual state of one flyer (local or remote player).
     *
     * <p>pitch, roll: body rotation in degrees, smoothed. turnSpeed: yaw rate in degrees per
     * second, smoothed. lastYaw: render yaw of the last frame in degrees. heave: time in seconds for
     * the heave and breath waves. transition: blend from 0 (normal pose) to 1 (maneuver pose).
     * lean: hover lean in degrees, smoothed. wasShock: throttle was at or above the shock barrier in
     * the last tick. trail: wake emitter points, oldest first, one entry (4 points) per tick, at
     * most 28. lastTick: wall-clock time of the last pose frame in milliseconds, 0 before the first
     * frame.
     */
    static final class Visual {
        float pitch, roll, turnSpeed, turnLag, lastYaw, heave, transition, lean, brakeFlare, giantWing;
        float settleAngle, settleVel, peakBrakeFlare;
        boolean wasSlamming;
        float slamDiveSec, slamLandTimer;
        boolean wasShock;
        /** 0.1.11.5: measured speed in blocks per tick, smoothed. */
        double speed;
        /** 0.1.10.4: wall-clock time of the last barrier crossing (start of the vapour-cone burst), 0 none. */
        long coneAt;
        /** 0.1.10.2: in maneuver flight in the last tick (for the landing ring); the last fall speed. */
        boolean wasFlying;
        double lastVy;
        final ArrayDeque<Vec3[]> trail = new ArrayDeque<>();
        long lastTick;
        /** 0.1.11.67 (R1): the inputs of the reaction control, sampled once per game tick (see {@link #rcsSample}). */
        int rcsTick = Integer.MIN_VALUE;
        float rcsSpeed, rcsThrottle, rcsLookPitch, pitchRate, brake;
        float[] viewVelocity = new float[3];
        /** 0.1.11.68 (R2): on the ground in the last tick; the distance and the move of the last tick; the throttle of the
         *  last tick; the tick of the last boost; a hard brake under way. */
        boolean grounded;
        float rawSpeed, tickThrottle;
        Vec3 lastMove = Vec3.ZERO;
        int boostTick = Integer.MIN_VALUE / 2;
        boolean braking;
        /** 0.1.11.68: the tick of the last hard landing or wall hit (the plain landing ring stays away right after). */
        int hardTick = Integer.MIN_VALUE / 2;
        /** 0.1.11.71: the move per tick, smoothed. */
        Vec3 flow = Vec3.ZERO;
        /** 0.1.11.72 (W2): the tick the gather began (MIN_VALUE: none), the tick of the last barrier crossing, the last Mach. */
        int gatherTick = Integer.MIN_VALUE, crossTick = Integer.MIN_VALUE / 2;
        double lastMach;
    }
    /**
     * Visual state per entity id. {@link #pruneVisuals} removes the entries of players that are
     * no longer in the client level (0.1.7.36; before, the map only grew).
     */
    static final Int2ObjectOpenHashMap<Visual> VISUALS = new Int2ObjectOpenHashMap<>();

    /**
     * Removes the visual state of entity ids that are not a player in {@code level}. With a
     * null level (no world) it removes all entries. Called by {@code ClientSessionCleanup}.
     */
    public static void pruneVisuals(@org.jetbrains.annotations.Nullable net.minecraft.client.multiplayer.ClientLevel level) {
        if (level == null) {
            VISUALS.clear();
            BOOMS.clear();
            TRANSIT_FLASHES.clear();
            PENDING_THUNDERS.clear();
            SkimmingWakeClient.clear();
            AfterimageFx.clear();
            POSED_RIG_ENTITIES.clear();
            resetV2Local();
            return;
        }
        if (VISUALS.isEmpty()) return;
        VISUALS.keySet().removeIf((int id) -> !(level.getEntity(id) instanceof Player));
    }

    private static void resetV2Local() {
        slipstream = airBraking = autopilot = gravitonSlamming = chunkBuffered = false;
        slipBlend = 0F;
        brakeStopPauseTicks = 0;
        slamSpeed = 0;
        currentG = 1.0F;
        prevTickVel = Vec3.ZERO;
        lastSentV2 = null;
        ManeuverChaseCam.reset();
    }

    /** True while the local player is sustaining Stage 4 Metric Slipstream. */
    public static boolean isSlipstream() { return flying && slipstream; }
    /** True while Geodesic Autopilot is holding heading and altitude. */
    public static boolean isAutopilot() { return flying && autopilot; }
    /** True while Palm Electromagnetic Air-Brake is firing. */
    public static boolean isAirBraking() { return flying && airBraking; }
    /** True while Graviton Collapse Slam is plunging toward ground impact. */
    public static boolean isGravitonSlamming() { return flying && gravitonSlamming; }

    /** True while {@code p} (local or remote) is plunging in a Graviton Collapse Slam. */
    public static boolean isSlammingOf(Player p) {
        if (p == Minecraft.getInstance().player) return isGravitonSlamming();
        SuitPackets.ManeuverV2State s = SuitSensorData.maneuverV2(p.getId());
        return s != null && (s.flags() & ManeuverRules.FLAG_GRAVITON_SLAM) != 0;
    }

    /** True while {@code p} is either plunging in a Graviton Slam or executing its ground-planted impact crouch. */
    public static boolean slamPoseActive(Player p) {
        if (isSlammingOf(p)) return true;
        Visual vis = VISUALS.get(p.getId());
        return vis != null && vis.slamLandTimer > 0.01F;
    }

    /** Normalized 0..1 compression of the local player's Graviton Slam landing crouch (0 when inactive). */
    public static float localSlamCrouch() {
        LocalPlayer me = Minecraft.getInstance().player;
        if (me == null) return 0F;
        Visual vis = VISUALS.get(me.getId());
        return vis == null ? 0F : com.miophas.singularity_iteration.common.suit.FlightPoseRules.slamCrouchEnvelope(vis.slamLandTimer);
    }
    /** Preserves or updates client maneuver velocity across a Quantum Blink (Momentum Tunneling). */
    public static void preserveMomentum(Vec3 nextVel) {
        if (flying && nextVel != null) velocity = nextVel;
    }

    /** True while the local player is in maneuver flight. */
    public static boolean isFlying() { return flying; }
    /** Measured speed of the local player in the last tick, in blocks per tick. */
    public static double speed() { return speed; }
    /** 0.1.11.5: true while a flyer is past the shock barrier (measured speed, with hysteresis). */
    public static boolean supersonic(Player p) {
        Visual vis = VISUALS.get(p.getId());
        return vis != null && vis.wasShock;
    }

    /** 0.1.11.5: smoothed Mach number of a flyer, 0 when unknown. */
    public static double machOf(Player p) {
        Visual vis = VISUALS.get(p.getId());
        return vis == null ? 0 : ManeuverMode.mach(vis.speed);
    }

    /** Current Metric Slipstream blend (0..1) for local or remote flyer. */
    public static float slipBlendOf(Player p) {
        if (p == Minecraft.getInstance().player) return flying ? slipBlend : 0F;
        SuitPackets.ManeuverV2State s = SuitSensorData.maneuverV2(p.getId());
        return (s != null && (s.flags() & ManeuverRules.FLAG_SLIPSTREAM) != 0) ? 1.0F : 0F;
    }

    /** Smoothed yaw turn rate (deg/s) of a flyer, 0 when unknown. */
    public static float turnSpeedOf(Player p) {
        Visual vis = VISUALS.get(p.getId());
        return vis == null ? 0F : vis.turnSpeed;
    }

    /** Local camera yaw turn rate (deg/s) for Anthem-style chase camera lateral framing. */
    public static float camYawRate() {
        return camYawRate;
    }

    /** Smoothed 0..1 unfurl of the 10-block Giant Wings of Light (snaps open ONLY past Phase Breach > 230 km/h). */
    public static float giantWingOf(Player p) {
        Visual vis = VISUALS.get(p.getId());
        return vis == null ? 0F : vis.giantWing;
    }

    /** Throttle of the local player, 0..1. */
    public static float throttle() { return throttle; }
    /** True when the throttle of the local player is locked. */
    public static boolean locked() { return locked; }
    /** Commanded velocity of the local player, in blocks per tick. */
    public static Vec3 velocity() { return velocity; }

    static boolean armedChest(Player player) {
        return ManeuverMode.isArmed(player);
    }

    /**
     * True when the local player can use the mode now: vanilla flight is on, the player is not a
     * spectator and not a passenger, the chestplate is armed, and the chestplate has at least
     * {@link ManeuverMode#MIN_ENERGY} (not tested in creative mode).
     */
    private static boolean active(LocalPlayer player) {
        return player.getAbilities().flying && !player.isSpectator() && !player.isPassenger() && armedChest(player)
            && (player.isCreative() || SuitModules.energy(player, player.getItemBySlot(EquipmentSlot.CHEST)) >= ManeuverMode.MIN_ENERGY);
    }

    /**
     * Throttle of a player, 0..1. For the local player: the interpolated local value. For other
     * players: the last relayed value, with no interpolation. It is 0 when the player does not fly
     * or when the relayed state is older than 3 seconds.
     */
    public static float throttleOf(Player p, float partial) {
        if (p == Minecraft.getInstance().player) return flying ? Mth.lerp(partial, prevThrottle, throttle) : 0;
        SuitPackets.ManeuverState s = SuitSensorData.maneuver(p.getId());
        return s == null ? 0 : s.throttle();
    }

    /**
     * True when a player (local or remote) is in maneuver flight now. For a remote player, the
     * client cannot see the flight state. Thus it uses this test: the chestplate is armed, the
     * player is not on the ground, and a relayed state is less than 3 seconds old.
     */
    public static boolean inManeuver(Player p) {
        if (p == Minecraft.getInstance().player) return flying;
        return armedChest(p) && !p.onGround() && !p.isPassenger() && SuitSensorData.maneuver(p.getId()) != null;
    }

    /** Stick of a player as {forward, sideways}, each -1..1. {0, 0} when no state is known. */
    static float[] stickOf(Player p) {
        if (p == Minecraft.getInstance().player) return new float[]{stickForward, stickSideways};
        SuitPackets.ManeuverState s = SuitSensorData.maneuver(p.getId());
        return s == null ? new float[]{0, 0} : new float[]{s.forward(), s.sideways()};
    }

    // ------------------------------------------------------------------ movement

    /**
     * Velocity rewrite of the local flyer, one time per client tick.
     *
     * <p>Timing: vanilla fires this event in {@code LocalPlayer.aiStep}, after it reads the keys and
     * before it calls {@code travel}. Thus the velocity that this method sets is the velocity of the
     * move in this tick. The LOW priority lets other handlers change the input first.
     *
     * <p>Order of the steps:
     * <ol>
     *   <li>Start and stop: at flight start, the method copies the vanilla velocity and resets the
     *       throttle. It launches when the player was on the ground in the last 4 ticks. At flight
     *       end, it resets the throttle and sends the state at once.</li>
     *   <li>Throttle: a sneak tap at a throttle above 0.2 toggles the lock. A horizontal collision
     *       closes the throttle at once and unlocks it. Otherwise, when the throttle is not locked,
     *       the boost key opens it by {@link ManeuverMode#THROTTLE_UP} and its release closes it by
     *       {@link ManeuverMode#THROTTLE_DOWN}.</li>
     *   <li>Velocity, one of three modes:
     *     <ul>
     *       <li>Take-off (4 ticks): vertical speed 1.25 blocks per tick. The horizontal speed falls
     *           by 40 % per tick.</li>
     *       <li>Cruise (throttle above 0): {@code v = v + (target - v) * grip}, with
     *           {@code target = look * throttle * MAX_SPEED}. The strafe keys add
     *           {@link #LATERAL} sideways. Jump and sneak do not change the height in cruise.</li>
     *       <li>Hover (throttle 0): drag, then stick acceleration, then the speed limits. Vertical:
     *           drag 0.8, jump or sneak adds 0.09 per tick, limit 0.55 blocks per tick. When there is
     *           no input and the speed is below 0.01 blocks per tick, the velocity becomes zero.</li>
     *     </ul>
     *   </li>
     *   <li>Hand-off to vanilla: the method clears the horizontal input. Thus vanilla adds no
     *       walk acceleration. Vanilla flight adds {@code 3 x flyingSpeed} to the vertical speed for
     *       jump and removes it for sneak, later in aiStep. The method removes that step here in
     *       advance. Then it sets the delta movement and sends the state.</li>
     * </ol>
     */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onInput(MovementInputUpdateEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer player)) return;
        clientTicks++;
        boolean now = active(player);
        if (now && !flying) {
            velocity = player.getDeltaMovement();
            throttle = prevThrottle = 0;
            locked = false;
            resetV2Local();
            if (groundTicks > 0) launch(player);
        }
        if (!now && flying) {
            throttle = prevThrottle = 0;
            locked = false;
            resetV2Local();
            sendState(true);
            sendV2Control(true);
        }
        flying = now;
        // take-off window: 4 ticks after the player leaves the ground
        if (player.onGround()) groundTicks = 4; else if (groundTicks > 0) groundTicks--;
        if (!flying) return;

        Input input = event.getInput();
        float forward = input.forwardImpulse, strafe = input.leftImpulse;
        boolean up = input.jumping, down = input.shiftKeyDown;
        stickForward = Math.signum(forward);
        stickSideways = Math.signum(strafe);
        boolean accelerate = (mio_icif_ClientEvents.BOOST_KEY != null && mio_icif_ClientEvents.BOOST_KEY.isDown())
            || Minecraft.getInstance().options.keySprint.isDown();

        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        FrameCore core = FrameCores.core(chest);
        boolean graviton = core == FrameCore.GRAVITON;
        boolean propulsion = core == FrameCore.PROPULSION;
        double baseTop = ManeuverRules.topSpeed(graviton, propulsion, false);
        var qSync = QuantumClient.sync();
        float coherence = player.isCreative() ? 100F : (qSync != null ? qSync.coherence() : 100F);
        boolean decoherent = !player.isCreative() && qSync != null && qSync.decoherent() > 0;

        // 1. Double-tap & hold Boost/Sprint -> Stage 4 Metric Slipstream (Propulsion core exclusive)
        if (accelerate && !boostWasDown) {
            if (!slipstream && clientTicks - lastBoostPressTick <= ManeuverRules.DOUBLE_TAP_TICKS
                    && ManeuverRules.canIgniteSlipstream(propulsion, graviton, Math.max(speed, velocity.length()), coherence, decoherent)) {
                slipstream = true;
                airBraking = gravitonSlamming = locked = autopilot = false;
                throttle = Math.max(throttle, 0.85F);
                ownSlipstreamAt = System.currentTimeMillis();
                FlightImpactClient.jump(player);
                ManeuverChaseCam.kickDistance(4.10F);
                if (!FcsClientConfig.classicFlightFx() && player.level() instanceof net.minecraft.client.multiplayer.ClientLevel cl) {
                    Vec3 slipAxis = velocity.lengthSqr() > 1.0E-3 ? velocity.normalize() : player.getViewVector(1.0F);
                    FlightParticles.spawnBreachCloudRing(cl, player.position().add(0, player.getBbHeight() * 0.5, 0),
                        slipAxis, true, Minecraft.getInstance().options.getCameraType().isFirstPerson());
                }
                player.level().playLocalSound(player.getX(), player.getY(), player.getZ(),
                    mio_icif_sounds.PHASE_ON.get(), SoundSource.PLAYERS, 0.85F, 1.25F, false);
                player.level().playLocalSound(player.getX(), player.getY(), player.getZ(),
                    mio_icif_sounds.WINGMAN_BOOST.get(), SoundSource.PLAYERS, 0.90F, 0.80F, false);
            }
            lastBoostPressTick = clientTicks;
        }
        boostWasDown = accelerate;
        if (slipstream && (!accelerate || !propulsion || graviton || decoherent || player.horizontalCollision
                || (!player.isCreative() && qSync != null && qSync.coherence() <= 0.2F))) {
            slipstream = false;
        }

        // 2. Shift single-tap vs double-tap context gestures (Vector Speed Lock, Geodesic Autopilot, Graviton Collapse Slam)
        if (down && !sneakWasDown) {
            boolean doubleTapShift = clientTicks - lastSneakPressTick <= ManeuverRules.DOUBLE_TAP_TICKS;
            lastSneakPressTick = clientTicks;
            double curSpd = Math.max(speed, velocity.length());
            if (graviton && !gravitonSlamming && throttle < 0.20F && curSpd < 1.1 && doubleTapShift) {
                if (computeRadarAltitude(player) >= ManeuverRules.SLAM_MIN_ALTITUDE) {
                    gravitonSlamming = true;
                    slamSpeed = ManeuverRules.SLAM_START_SPEED;
                    throttle = 0F;
                    locked = autopilot = slipstream = airBraking = false;
                    FlightImpactClient.boost(player);
                    player.level().playLocalSound(player.getX(), player.getY(), player.getZ(),
                        mio_icif_sounds.AIR_CANNON_CHARGE.get(), SoundSource.PLAYERS, 0.85F, 0.75F, false);
                }
            } else if (throttle > 0.2F || curSpd >= ManeuverRules.LOCK_MIN_SPEED) {
                if (doubleTapShift) {
                    autopilot = !autopilot;
                    if (autopilot) {
                        locked = true;
                        lockedSpeed = Mth.clamp(curSpd, ManeuverRules.LOCK_MIN_SPEED, baseTop);
                        throttle = Mth.clamp((float) (lockedSpeed / baseTop), 0.22F, 1.0F);
                        apYaw = player.getYRot();
                        apAltitude = player.getY();
                        apIgnoreForwardUntilRelease = forward > 0.1F;
                        player.level().playLocalSound(player.getX(), player.getY(), player.getZ(),
                            mio_icif_sounds.FCS_LOCK.get(), SoundSource.PLAYERS, 0.75F, 1.25F, false);
                    } else {
                        locked = false;
                        player.level().playLocalSound(player.getX(), player.getY(), player.getZ(),
                            mio_icif_sounds.UI_TOGGLE.get(), SoundSource.PLAYERS, 0.6F, 0.85F, false);
                    }
                } else if (autopilot) {
                    autopilot = false;
                    locked = false;
                    player.level().playLocalSound(player.getX(), player.getY(), player.getZ(),
                        mio_icif_sounds.UI_TOGGLE.get(), SoundSource.PLAYERS, 0.6F, 0.85F, false);
                } else {
                    locked = !locked;
                    if (locked) {
                        lockedSpeed = Mth.clamp(curSpd, ManeuverRules.LOCK_MIN_SPEED, baseTop);
                        throttle = Mth.clamp((float) (lockedSpeed / baseTop), 0.22F, 1.0F);
                    }
                    player.level().playLocalSound(player.getX(), player.getY(), player.getZ(),
                        mio_icif_sounds.UI_TOGGLE.get(), SoundSource.PLAYERS, 0.6F, locked ? 1.3F : 0.9F, false);
                }
            }
        }
        sneakWasDown = down;

        // Seamless manual override for Geodesic Autopilot on WASD / Jump
        if (autopilot) {
            if (forward <= 0.1F) apIgnoreForwardUntilRelease = false;
            boolean manualStick = (!apIgnoreForwardUntilRelease && forward > 0.1F) || forward < -0.1F || Math.abs(strafe) > 0.1F || up;
            if (manualStick || player.horizontalCollision || accelerate) {
                autopilot = false;
                if (forward < -0.1F || player.horizontalCollision) locked = false;
            }
        }

        // 3. Release Boost + hold S in cruise -> Palm Electromagnetic Air-Brake
        boolean wantAirBrake = !accelerate && forward < -0.1F && !gravitonSlamming
            && (airBraking ? velocity.length() > ManeuverRules.AIR_BRAKE_HANDOFF_SPEED
                           : (velocity.length() > 0.55 || throttle > 0.12F));
        if (wantAirBrake && !airBraking) {
            airBraking = true;
            slipstream = locked = autopilot = false;
            FlightImpactClient.brake(player, Mth.clamp((float) (velocity.length() / 4.5), 0.35F, 1.0F));
            player.level().playLocalSound(player.getX(), player.getY(), player.getZ(),
                mio_icif_sounds.ARMORY_BRAKE.get(), SoundSource.PLAYERS, 0.85F, 1.15F, false);
        } else if (!wantAirBrake && airBraking) {
            airBraking = false;
            if (velocity.length() <= ManeuverRules.AIR_BRAKE_HANDOFF_SPEED + 0.05) {
                velocity = Vec3.ZERO;
                throttle = 0F;
                brakeStopPauseTicks = 6;
            }
        }
        if (forward >= -0.05F) brakeStopPauseTicks = 0;
        else if (brakeStopPauseTicks > 0) brakeStopPauseTicks--;

        prevThrottle = throttle;
        if (player.horizontalCollision && throttle > 0) {
            throttle = 0;
            locked = autopilot = slipstream = false;
        } else if (airBraking) {
            throttle = Math.max(0F, throttle - ManeuverMode.THROTTLE_DOWN * 3.2F);
        } else if (!locked) {
            float spool = propulsion ? 1.35F : (graviton ? 1.15F : 1.0F);
            throttle = accelerate ? Math.min(1F, throttle + ManeuverMode.THROTTLE_UP * spool)
                                  : Math.max(0F, throttle - ManeuverMode.THROTTLE_DOWN);
        }
        slipBlend = slipstream ? Math.min(1F, slipBlend + 0.045F) : Math.max(0F, slipBlend - 0.075F);

        Vec3 look = player.getViewVector(1.0F);
        float yaw = (float) Math.toRadians(player.getYRot());
        Vec3 fwdFlat = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        Vec3 right = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw));
        Vec3 v = velocity;

        if (gravitonSlamming) {
            if (player.onGround() || !graviton || player.isInWater() || up) {
                gravitonSlamming = false;
                slamSpeed = 0;
            } else {
                slamSpeed = Math.min(ManeuverRules.SLAM_MAX_SPEED, slamSpeed + ManeuverRules.SLAM_ACCEL);
                v = new Vec3(0, -slamSpeed, 0);
            }
        } else if (takeoffTicks > 0) {
            takeoffTicks--;
            v = new Vec3(v.x * 0.6, 1.25, v.z * 0.6);
        } else if (airBraking) {
            v = ManeuverRules.applyAirBrake(v);
            if (v.lengthSqr() == 0) {
                throttle = 0F;
                airBraking = false;
                brakeStopPauseTicks = 6;
            }
        } else if (throttle > 0 || slipBlend > 0.01F || autopilot) {
            double stageTop = ManeuverRules.topSpeed(graviton, propulsion, slipstream);
            double desiredSpeed = locked
                ? Math.min(lockedSpeed, baseTop)
                : Mth.lerp(slipBlend, throttle * baseTop, ManeuverRules.SLIPSTREAM_TOP_SPEED);
            Vec3 probeDir = autopilot
                ? new Vec3(-Math.sin(Math.toRadians(apYaw)), 0, Math.cos(Math.toRadians(apYaw)))
                : (v.lengthSqr() > 0.04 ? v : look);
            int clearChunks = loadedChunksAhead(player, probeDir);
            double safeLimit = ManeuverRules.chunkBufferLimit(stageTop, clearChunks);
            chunkBuffered = desiredSpeed > safeLimit + 0.05;
            double effectiveSpeed = Math.min(desiredSpeed, safeLimit);

            if (autopilot) {
                double apRad = Math.toRadians(apYaw);
                Vec3 apDir = new Vec3(-Math.sin(apRad), 0, Math.cos(apRad));
                lastAheadGroundY = probeAheadGroundY(player, apDir);
                double vyTarget = ManeuverRules.autopilotVertical(player.getY(), apAltitude, lastAheadGroundY, v.y);
                Vec3 target = apDir.scale(effectiveSpeed).add(0, vyTarget, 0);
                v = v.add(target.subtract(v).scale(0.28));
            } else {
                lastAheadGroundY = Double.NaN;
                Vec3 target = look.scale(effectiveSpeed);
                double grip = graviton ? ManeuverRules.GRAVITON_CRUISE_GRIP
                    : (slipstream ? 0.16 : Math.min(0.6, ManeuverMode.grip(throttle) * propulsionVectoring(player)));
                v = v.add(target.subtract(v).scale(grip));
                if (strafe != 0) v = v.add(right.scale(-strafe * LATERAL));
            }
        } else {
            chunkBuffered = false;
            lastAheadGroundY = Double.NaN;
            float effForward = brakeStopPauseTicks > 0 && forward < 0 ? 0F : forward;
            Vec3 wish = fwdFlat.scale(effForward).add(right.scale(-strafe));
            if (wish.lengthSqr() > 1) wish = wish.normalize();
            double vy = (up ? 1 : 0) - (down ? 1 : 0);
            if (graviton && wish.lengthSqr() == 0 && vy == 0) {
                // Graviton Anchor zero-drift stop: rapidly locks stationary in mid-air
                v = v.scale(ManeuverRules.GRAVITON_STOP_DRAG);
                if (v.lengthSqr() < 4.0E-4) v = Vec3.ZERO;
            } else {
                v = new Vec3(v.x * HOVER_DRAG, v.y * 0.8, v.z * HOVER_DRAG).add(wish.scale(HOVER_ACCEL)).add(0, vy * 0.09, 0);
                double h = v.horizontalDistance();
                if (h > HOVER_MAX) v = new Vec3(v.x / h * HOVER_MAX, v.y, v.z / h * HOVER_MAX);
                v = new Vec3(v.x, Mth.clamp(v.y, -0.55, 0.55), v.z);
                if (wish.lengthSqr() == 0 && vy == 0 && v.lengthSqr() < 1.0E-4) v = Vec3.ZERO;
            }
        }
        velocity = v;

        // give the motion to vanilla travel with no change: no horizontal input. Also cancel in
        // advance the vertical step that aiStep adds for jump and sneak in flight.
        input.forwardImpulse = 0;
        input.leftImpulse = 0;
        input.up = input.down = input.left = input.right = false;
        double fs = player.getAbilities().getFlyingSpeed() * 3.0;
        double vy = v.y - (up ? fs : 0) + (down ? fs : 0);
        player.setDeltaMovement(v.x, vy, v.z);
        player.hasImpulse = true;
        sendState(false);
        sendV2Control(false);
    }

    /**
     * Take-off. It sets 4 launch ticks (see {@link #onInput}). It plays the take-off sound and
     * makes a ring of 40 cloud particles and 40 block particles of the block below. The particles
     * are local to this client.
     */
    private static void launch(LocalPlayer player) {
        takeoffTicks = 4;
        FlightImpactClient.takeoff(player);   // 0.1.11.68 (R2): the take-off burst and a light shake
        var level = player.level();
        level.playLocalSound(player.getX(), player.getY(), player.getZ(), mio_icif_sounds.MANEUVER_TAKEOFF.get(), SoundSource.PLAYERS, 1.0F, 1.0F, false);
        BlockPos below = player.blockPosition().below();
        var state = level.getBlockState(below);
        if (!FcsClientConfig.classicFlightFx()) {   // 0.1.11.74 (W4): the take-off is one ring of light, no dust or cloud
            com.miophas.singularity_iteration.common.client.render.PhaseBursts.ground(player.position(), 1F, true);
            return;
        }
        for (int i = 0; i < 40; i++) {
            double a = i * Math.PI * 2 / 40;
            double c = Math.cos(a), s = Math.sin(a);
            if (!state.isAir()) level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, state), player.getX() + c * 0.6, player.getY() + 0.05,
                player.getZ() + s * 0.6, c * 0.45, 0.12, s * 0.45);
            level.addParticle(ParticleTypes.CLOUD, player.getX() + c * 0.5, player.getY() + 0.1, player.getZ() + s * 0.5, c * 0.32, 0.02, s * 0.32);
        }
    }

    /**
     * Sends the throttle and stick to the server. Rate: one packet every 20 ticks (1 second) as a
     * heartbeat. Also one packet when the state changes, at most every 2 ticks. A change is a
     * throttle change of more than 0.04, a stick change or a lock change. The heartbeat keeps the
     * relayed state on other clients younger than their 3-second limit. The method sends nothing
     * when the server does not have the channel.
     *
     * @param force true to send now, for example at flight end.
     */
    private static void sendState(boolean force) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null || !connection.hasChannel(SuitPackets.ManeuverInput.TYPE)) return;
        var msg = new SuitPackets.ManeuverInput(flying ? throttle : 0, stickForward, stickSideways, locked);
        boolean changed = lastSent == null || Math.abs(lastSent.throttle() - msg.throttle()) > 0.04F
            || lastSent.forward() != msg.forward() || lastSent.sideways() != msg.sideways() || lastSent.locked() != msg.locked();
        if (++sendTimer >= 20 || force || (changed && sendTimer >= 2)) {
            sendTimer = 0;
            lastSent = msg;
            PacketDistributor.sendToServer(msg);
        }
    }

    private static void sendV2Control(boolean force) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null || !connection.hasChannel(SuitPackets.ManeuverControl.TYPE)) return;
        byte flags = 0;
        if (flying) {
            if (slipstream) flags |= ManeuverRules.FLAG_SLIPSTREAM;
            if (airBraking) flags |= ManeuverRules.FLAG_AIR_BRAKE;
            if (locked) flags |= ManeuverRules.FLAG_SPEED_LOCK;
            if (autopilot) flags |= ManeuverRules.FLAG_AUTOPILOT;
            if (gravitonSlamming) flags |= ManeuverRules.FLAG_GRAVITON_SLAM;
        }
        var msg = new SuitPackets.ManeuverControl(flags, flying ? (float) Math.max(speed, velocity.length()) : 0F, flying ? roll : 0F);
        boolean flagsChanged = lastSentV2 == null || lastSentV2.flags() != msg.flags();
        boolean telemetryChanged = lastSentV2 == null || Math.abs(lastSentV2.speed() - msg.speed()) > 0.20F
            || Math.abs(lastSentV2.bankRoll() - msg.bankRoll()) > 4.0F;
        sendV2Timer++;
        if (force || flagsChanged || sendV2Timer >= 20 || (telemetryChanged && sendV2Timer >= 3)) {
            sendV2Timer = 0;
            lastSentV2 = msg;
            PacketDistributor.sendToServer(msg);
        }
    }

    private static void onManeuverV2Packet(SuitPackets.ManeuverV2State state) {
        LocalPlayer me = Minecraft.getInstance().player;
        if (me != null && state.entityId() == me.getId()) {
            if (slipstream && (state.flags() & ManeuverRules.FLAG_SLIPSTREAM) == 0) {
                slipstream = false;
                FlightImpactClient.brake(me, 0.7F);
            }
            if (gravitonSlamming && (state.flags() & ManeuverRules.FLAG_GRAVITON_SLAM) == 0) {
                gravitonSlamming = false;
                slamSpeed = 0;
            }
        }
    }

    private static void onTransitCue(SuitPackets.PhaseTransitCue cue) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer me = mc.player;
        if (me == null || mc.level == null) return;
        Vec3 pos = new Vec3(cue.x(), cue.y(), cue.z());
        Vec3 axis = new Vec3(cue.dx(), cue.dy(), cue.dz());
        if (axis.lengthSqr() < 1.0E-4) axis = new Vec3(0, 0, 1); else axis = axis.normalize();
        boolean own = cue.entityId() == me.getId();
        if (cue.kind() == ManeuverRules.CUE_GRAVITON_SLAM) {
            Visual slamVis = VISUALS.computeIfAbsent(cue.entityId(), k -> new Visual());
            slamVis.slamLandTimer = com.miophas.singularity_iteration.common.suit.FlightPoseRules.SLAM_LAND_SECONDS;
            slamVis.wasSlamming = false;
            slamVis.slamDiveSec = 0F;
        }
        if (!(own && cue.kind() == ManeuverRules.CUE_PHASE_BREACH)) {
            TRANSIT_FLASHES.add(new TransitFlash(pos, axis, cue.kind(), System.currentTimeMillis(), own));
            if (TRANSIT_FLASHES.size() > 16) TRANSIT_FLASHES.remove(0);
        }
        if (!FcsClientConfig.classicFlightFx()) {
            if (cue.kind() == ManeuverRules.CUE_GRAVITON_SLAM && me.position().distanceToSqr(pos) <= 128 * 128) {
                FlightParticles.spawnGravitonSlamCloud(mc.level, pos);
            } else if (!own && (cue.kind() == ManeuverRules.CUE_PHASE_BREACH || cue.kind() == ManeuverRules.CUE_SLIPSTREAM_IGNITE)
                    && me.position().distanceToSqr(pos) <= 128 * 128) {
                FlightParticles.spawnBreachCloudRing(mc.level, pos, axis, cue.kind() == ManeuverRules.CUE_SLIPSTREAM_IGNITE, false);
            }
        }
        if (own) {
            if (cue.kind() == ManeuverRules.CUE_DECOHERENCE_COLLAPSE) {
                slipstream = false;
                FlightImpactClient.brake(me, 0.85F);
                me.level().playLocalSound(me.getX(), me.getY(), me.getZ(),
                    mio_icif_sounds.MANEUVER_BOOM.get(), SoundSource.PLAYERS, 0.9F, 0.55F, false);
            }
            return;
        }
        double dist = me.getEyePosition().distanceTo(pos);
        if (dist > ManeuverRules.TRANSIT_SYNC_RANGE) return;
        int delay = ManeuverRules.soundDelayTicks(dist);
        PENDING_THUNDERS.add(new PendingThunder(mc.level.getGameTime() + delay, pos, cue.kind(), dist));
        if (PENDING_THUNDERS.size() > 24) PENDING_THUNDERS.remove(0);
    }

    private static void tickPendingThunders(LocalPlayer me) {
        if (PENDING_THUNDERS.isEmpty()) return;
        long nowTick = me.level().getGameTime();
        Vec3 eye = me.getEyePosition();
        for (Iterator<PendingThunder> it = PENDING_THUNDERS.iterator(); it.hasNext(); ) {
            PendingThunder pt = it.next();
            if (nowTick < pt.dueGameTime) continue;
            it.remove();
            float vol = ManeuverRules.distantThunderVolume(pt.distance);
            if (vol <= 0.02F) continue;
            float pitch = ManeuverRules.distantThunderPitch(pt.distance);
            Vec3 toSrc = pt.pos.subtract(eye);
            Vec3 soundPos = toSrc.lengthSqr() > 1.0 ? eye.add(toSrc.normalize().scale(Math.min(12.0, pt.distance))) : pt.pos;
            var snd = pt.kind == ManeuverRules.CUE_GRAVITON_SLAM
                ? mio_icif_sounds.RESONANCE_BURST.get()
                : mio_icif_sounds.MANEUVER_BOOM.get();
            me.level().playLocalSound(soundPos.x, soundPos.y, soundPos.z, snd, SoundSource.PLAYERS, vol, pitch, false);
        }
    }

    private static int loadedChunksAhead(LocalPlayer player, Vec3 dir) {
        Vec3 flat = new Vec3(dir.x, 0, dir.z);
        if (flat.lengthSqr() < 1.0E-4) return 3;
        Vec3 unit = flat.normalize();
        var src = player.level().getChunkSource();
        int clear = 0;
        for (int step = 1; step <= 3; step++) {
            int cx = Mth.floor(player.getX() + unit.x * (step * 16.0)) >> 4;
            int cz = Mth.floor(player.getZ() + unit.z * (step * 16.0)) >> 4;
            if (src.getChunkNow(cx, cz) == null) break;
            clear++;
        }
        return clear;
    }

    private static double computeRadarAltitude(LocalPlayer player) {
        Vec3 start = player.position().add(0, 0.1, 0);
        Vec3 end = start.add(0, -128.0, 0);
        var hit = player.level().clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
        return hit.getType() == HitResult.Type.MISS ? 128.0 : Math.max(0.0, player.getY() - hit.getLocation().y);
    }

    private static double probeAheadGroundY(LocalPlayer player, Vec3 horizUnit) {
        double highest = Double.NaN;
        double topProbeY = Math.max(player.getY(), apAltitude) + 18.0;
        double botProbeY = Math.min(player.getY(), apAltitude) - 24.0;
        var src = player.level().getChunkSource();
        for (double dist : new double[]{12.0, 24.0, 38.0}) {
            double px = player.getX() + horizUnit.x * dist;
            double pz = player.getZ() + horizUnit.z * dist;
            if (src.getChunkNow(Mth.floor(px) >> 4, Mth.floor(pz) >> 4) == null) continue;
            var hit = player.level().clip(new ClipContext(
                new Vec3(px, topProbeY, pz), new Vec3(px, botProbeY, pz),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
            if (hit.getType() != HitResult.Type.MISS) {
                highest = Double.isNaN(highest) ? hit.getLocation().y : Math.max(highest, hit.getLocation().y);
            }
        }
        return highest;
    }

    /**
     * Client tick of each player, after the move.
     *
     * <p>For the local player: a vertical collision stops the vertical velocity (not during the
     * take-off). The speed is the distance moved in this tick. On the ground at throttle 0, the
     * flight ends. The wind sound runs while the player flies.
     *
     * <p>For each player in maneuver flight: the boom starts when the throttle crosses
     * {@link ManeuverMode#SHOCK_THROTTLE} upwards. The trail gets a new entry. Above throttle 0.55,
     * vapour puffs can appear.
     */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player p = event.getEntity();
        if (!p.level().isClientSide) return;
        boolean local = p instanceof LocalPlayer;
        if (local) {
            tickPendingThunders((LocalPlayer) p);
            if (!flying) {
                prevSpeed = speed = 0;
                currentG = 1.0F;
                prevTickVel = Vec3.ZERO;
                stopWind();
            } else {
                // stop the commanded vertical speed at a floor or a ceiling. Otherwise it stays and pushes into the block.
                if (p.verticalCollision && takeoffTicks == 0) velocity = new Vec3(velocity.x, 0, velocity.z);
                Vec3 localMoved = p.position().subtract(p.xo, p.yo, p.zo);
                prevSpeed = speed;
                speed = localMoved.length();
                currentG = Mth.lerp(0.35F, currentG, ManeuverRules.gLoad(prevTickVel, localMoved));
                prevTickVel = localMoved;
                radarAlt = computeRadarAltitude((LocalPlayer) p);
                if (p.onGround()) {
                    gravitonSlamming = false;
                    slamSpeed = 0;
                    if (throttle == 0 && !slipstream) flying = false;
                }
                startWind((LocalPlayer) p);
            }
        }
        if (!inManeuver(p)) {
            Visual vis = VISUALS.get(p.getId());
            if (vis != null) {
                vis.trail.clear();
                // 0.1.10.2: a touchdown from maneuver flight raises a dust ring
                if (vis.wasFlying && p.onGround()) {
                    // 0.1.11.68 (R2): a hard landing cracks the ground and shakes the camera
                    float hard = com.miophas.singularity_iteration.common.suit.FlightImpact.landing((float) vis.lastVy);
                    // (not again when the touchdown tick in flight already had it)
                    if (hard > 0 && p.tickCount - vis.hardTick > 10) { FlightImpactClient.hardLanding(p, hard); vis.hardTick = p.tickCount; }
                    float strength = (float) Mth.clamp(0.55 + Math.abs(vis.lastVy) * 1.6, 0.55, 1.4);
                    // the plain landing ring only for a soft landing (a hard one has its cracks and heavy ring)
                    if (p.tickCount - vis.hardTick > 10) com.miophas.singularity_iteration.common.client.suit.nano.ThrusterFx.landing(p, strength);
                }
                vis.wasFlying = false;
                // 0.1.11.185: a gather (the ring closing on the flyer before the barrier) ends with the flight; it was only
                // called off in flight, so a landing during it left the ring drawn at full strength for good
                vis.gatherTick = Integer.MIN_VALUE;
                vis.lastMach = 0;
                vis.speed = 0;
                vis.wasShock = false;
            }
            return;
        }
        Visual vis = VISUALS.computeIfAbsent(p.getId(), k -> new Visual());
        float thr = throttleOf(p, 1.0F);
        impacts(p, vis, thr, local);
        vis.wasFlying = true;
        vis.lastVy = p.getY() - p.yo;
        // 0.1.11.5: the barrier is the measured speed (smoothed over ~3 ticks against the jitter of relayed positions),
        // not the throttle; re-armed below Mach 0.9
        Vec3 moved = p.position().subtract(p.xo, p.yo, p.zo);
        vis.speed = Mth.lerp(0.45, vis.speed, moved.length());
        boolean graviton = FrameCores.core(p.getItemBySlot(EquipmentSlot.CHEST)) == FrameCore.GRAVITON;
        double phaseIdx = ManeuverRules.phaseIndex(vis.speed);
        boolean shock = !graviton && ManeuverRules.breached(vis.wasShock, vis.speed);
        if (!graviton) warpTick(p, vis, phaseIdx, shock, local);
        else vis.gatherTick = Integer.MIN_VALUE;
        if (shock && !vis.wasShock) {
            vis.crossTick = p.tickCount;                       // 0.1.11.72 (W2): the warp
            vis.gatherTick = Integer.MIN_VALUE;
            boom(p, moved, local);
            vis.coneAt = System.currentTimeMillis();           // 0.1.10.4: the vapour cone bursts only now
        }
        vis.wasShock = shock;
        recordTrail(p, vis, thr);
        if (!FcsClientConfig.classicFlightFx() && p.level() instanceof net.minecraft.client.multiplayer.ClientLevel cl) {
            double curMach = machOf(p);
            float curSlip = slipBlendOf(p);
            boolean ownFp = local && Minecraft.getInstance().options.getCameraType().isFirstPerson();
            Vec3 bodyCenter = p.position().add(0, p.getBbHeight() * 0.5, 0);
            FlightParticles.spawnFlightWakeMist(cl, bodyCenter, moved, curMach, curSlip, ownFp);
            FlightParticles.spawnWingFeatherEmbers(cl, bodyCenter, moved, curMach, vis.giantWing, curSlip, ownFp);
            SkimmingWakeClient.tickPlayer(p, moved, curMach);
        }
        // condensation puffs only during the burst (they used to stream all the time above throttle 0.55)
        if (FcsClientConfig.vaporEffects() && coneAge(vis, System.currentTimeMillis()) < 0.45F) vapour(p, thr);
    }

    /**
     * 0.1.11.68 (quantum flight phase R2): the impact events of a flyer in one tick, before its state of the last tick is
     * overwritten: a hard touchdown (fall of the last tick), a wall hit at speed (the speed of the last tick lost against a
     * solid block ahead), the start of a boost (the throttle opening from closed) and a hard brake (see {@link #rcsSample}).
     */
    private static void impacts(Player p, Visual vis, float thr, boolean local) {
        boolean ground = p.onGround(), landed = false;
        if (ground && !vis.grounded && vis.wasFlying) {
            float hard = com.miophas.singularity_iteration.common.suit.FlightImpact.landing((float) vis.lastVy);
            if (hard > 0) { FlightImpactClient.hardLanding(p, hard); landed = true; vis.hardTick = p.tickCount; }
        }
        vis.grounded = ground;
        Vec3 moved = p.position().subtract(p.xo, p.yo, p.zo);
        float raw = (float) moved.length();
        Vec3 dir = vis.lastMove.lengthSqr() > 1.0E-6 ? vis.lastMove.normalize() : Vec3.ZERO;
        if (vis.wasFlying && !landed && dir != Vec3.ZERO) {   // a dive into the ground is a landing, not a wall hit
            Vec3 ahead = p.position().add(0, p.getBbHeight() * 0.5, 0).add(dir.scale(0.9));
            boolean solid = !p.level().getBlockState(net.minecraft.core.BlockPos.containing(ahead)).getCollisionShape(p.level(),
                net.minecraft.core.BlockPos.containing(ahead)).isEmpty();
            float hit = com.miophas.singularity_iteration.common.suit.FlightImpact.wallHit(vis.rawSpeed, raw, solid && (!local || p.horizontalCollision || p.verticalCollision));
            if (hit > 0) {
                // the face of the wall: a ray from the body centre along the last move
                Vec3 centre = p.position().add(0, p.getBbHeight() * 0.5, 0);
                var ray = p.level().clip(new net.minecraft.world.level.ClipContext(centre, centre.add(dir.scale(2)),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
                boolean face = ray.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK;
                Vec3 normal = face ? Vec3.atLowerCornerOf(ray.getDirection().getNormal()) : dir.scale(-1);
                FlightImpactClient.wallHit(p, face ? ray.getLocation() : centre.add(dir.scale(0.3)), normal, hit);
                vis.hardTick = p.tickCount;
            }
        }
        vis.rawSpeed = raw;
        vis.lastMove = moved;
        vis.flow = vis.flow.lerp(moved, 0.4);   // 0.1.11.71 (W1): the smoothed flight, for the star streams
        if (vis.wasFlying && vis.tickThrottle < 0.05F && thr > vis.tickThrottle + 0.005F) {
            vis.boostTick = p.tickCount;
            FlightImpactClient.boost(p);
            if (local) ManeuverChaseCam.kickDistance(1.20F);
        }
        vis.tickThrottle = thr;
        rcsSample(p, vis, thr);
        if (vis.brake >= com.miophas.singularity_iteration.common.suit.RcsAllocator.HARD_BRAKE && !vis.braking) {
            vis.braking = true;
            FlightImpactClient.brake(p, vis.brake);
        } else if (vis.brake < 0.3F) vis.braking = false;
    }

    /**
     * 0.1.11.72 (phase warp W2): the gather before the barrier. It starts when the Mach number passes
     * {@link com.miophas.singularity_iteration.common.suit.WarpRules#GATHER_FROM} on the way up (a rising hum; the own
     * view narrows a little) and is called off when the flight falls back or takes too long.
     */
    private static void warpTick(Player p, Visual vis, double mach, boolean shock, boolean local) {
        if (vis.gatherTick == Integer.MIN_VALUE) {
            if (!shock && com.miophas.singularity_iteration.common.suit.WarpRules.gatherStarts(vis.lastMach, mach)) {
                vis.gatherTick = p.tickCount;
                if (!FcsClientConfig.classicFlightFx()) {
                    p.level().playLocalSound(p.getX(), p.getY(), p.getZ(), net.minecraft.sounds.SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS,
                        local ? 0.7F : 1.2F, 1.6F, false);
                    FlightImpactClient.gather(p);
                }
            }
        } else if (com.miophas.singularity_iteration.common.suit.WarpRules.gatherCancels(mach, p.tickCount - vis.gatherTick)) {
            vis.gatherTick = Integer.MIN_VALUE;
        }
        vis.lastMach = mach;
    }

    /** 0.1.11.72 (W2): the strength of a flyer's gather, 0..1 (0: none). */
    public static float warpGather(Player p, float partial) {
        Visual vis = VISUALS.get(p.getId());
        if (vis == null || vis.gatherTick == Integer.MIN_VALUE || !inManeuver(p)) return 0F;   // 0.1.11.185: never out of flight
        return com.miophas.singularity_iteration.common.suit.WarpRules.gather(p.tickCount - vis.gatherTick + partial);
    }

    /** 0.1.11.72 (W2): ticks since a flyer's last barrier crossing (large when long ago or never). */
    public static float warpSince(Player p, float partial) {
        Visual vis = VISUALS.get(p.getId());
        return vis == null ? 1.0E6F : p.tickCount - vis.crossTick + partial;
    }

    /** 0.1.11.71 (W1): the smoothed flight of a flyer (blocks per tick), zero when unknown. */
    public static Vec3 flow(Player p) {
        Visual vis = VISUALS.get(p.getId());
        return vis == null ? Vec3.ZERO : vis.flow;
    }

    /** 0.1.11.71 (W1): the brake of a flyer, 0..1 (see {@link #rcsSample}). */
    public static float brake(Player p) {
        Visual vis = VISUALS.get(p.getId());
        return vis == null ? 0F : vis.brake;
    }

    /** 0.1.11.68 (R2): the stretch of the main thrust of a flyer just after a boost, 0..1 (1 at the start, 0 after 8 ticks). */
    public static float boostKick(Player p) {
        Visual vis = VISUALS.get(p.getId());
        if (vis == null) return 0F;
        int age = p.tickCount - vis.boostTick;
        if (age < 0 || age >= 8) return 0F;
        float left = 1 - age / 8F;
        return left * left;
    }

    /** 0.1.10.4: life of the vapour-cone burst at a barrier crossing, in milliseconds. */
    private static final long CONE_BURST_MS = 650;

    /** Age of the vapour-cone burst of a flyer, 0..1, or 1 when there is none. */
    private static float coneAge(Visual vis, long now) {
        if (vis.coneAt == 0) return 1F;
        float age = (now - vis.coneAt) / (float) CONE_BURST_MS;
        return age < 0 ? 1F : Math.min(1F, age);
    }

    // ------------------------------------------------------------------ effects

    /**
     * Starts a shock ring and plays the boom sound. The ring axis is the flight direction, or the
     * view direction when the player does not move. A remote boom plays at volume 2. Volume above 1
     * makes the sound audible from further away.
     *
     * @param dir the movement in the last tick, in blocks.
     */
    private static void boom(Player player, Vec3 dir, boolean local) {
        Vec3 axis = dir.lengthSqr() > 1.0E-4 ? dir.normalize() : player.getViewVector(1.0F);
        Vec3 centre = player.position().add(0, player.getBbHeight() * 0.5, 0);
        BOOMS.add(new Boom(centre, axis, System.currentTimeMillis(), local, player.getId()));
        if (BOOMS.size() > 8) BOOMS.remove(0);
        if (local) {
            ownBoomAt = System.currentTimeMillis();
            ManeuverChaseCam.kickDistance(3.45F);
        }
        boolean ownView = local && Minecraft.getInstance().options.getCameraType().isFirstPerson();
        // 0.1.11.63 (Q2): the constructivist boom: one white ring across the flight with a black one behind it, no puffs
        if (!FcsClientConfig.classicFlightFx()) {
            if (player.level() instanceof net.minecraft.client.multiplayer.ClientLevel cl) {
                FlightParticles.spawnBreachCloudRing(cl, centre, axis, local && slipstream, ownView);
            }
            player.level().playLocalSound(player.getX(), player.getY(), player.getZ(), net.minecraft.sounds.SoundEvents.ILLUSIONER_MIRROR_MOVE,
                SoundSource.PLAYERS, local ? 1.0F : 1.6F, 0.6F, false);
            FlightImpactClient.jump(player);
        } else
        // 0.1.8.3: a burst of condensation around the ring plane, thrown outward and left behind
        // (0.1.11.5: 14 puffs, none around the own camera)
        if (FcsClientConfig.vaporEffects() && !ownView) {
            var level = player.level();
            Vec3 t = perp(axis), b = axis.cross(t).normalize();
            int n = 14;
            for (int i = 0; i < n; i++) {
                double a = (i + level.random.nextDouble() * 0.6) * Math.PI * 2 / n;
                Vec3 radial = t.scale(Math.cos(a)).add(b.scale(Math.sin(a)));
                Vec3 at = centre.subtract(axis.scale(0.6)).add(radial.scale(0.9 + level.random.nextDouble() * 0.3));
                Vec3 vel = radial.scale(0.22 + level.random.nextDouble() * 0.12).subtract(axis.scale(0.08));
                level.addParticle(i % 3 == 0 ? ParticleTypes.POOF : ParticleTypes.CLOUD, at.x, at.y, at.z, vel.x, vel.y, vel.z);
            }
        }
        player.level().playLocalSound(player.getX(), player.getY(), player.getZ(), mio_icif_sounds.MANEUVER_BOOM.get(), SoundSource.PLAYERS,
            local ? 1.0F : 2.0F, 0.95F + player.level().random.nextFloat() * 0.1F, false);
    }

    /**
     * Condensation puffs that come off the cone edge during the burst at the barrier crossing
     * (0.1.10.4; before, they streamed all the time above throttle 0.55). They need a speed of at
     * least 0.5 blocks per tick. In each tick of the burst, two puffs appear with a probability of
     * 70 %. A puff is on a circle of radius 0.9..1.3 blocks around the flight axis, 0.8 blocks behind
     * the body centre.
     */
    private static void vapour(Player p, float thr) {
        if (!FcsClientConfig.classicFlightFx()) return;   // 0.1.11.63 (Q2): no condensation puffs in the constructivist style
        var level = p.level();
        Vec3 v = p.position().subtract(p.xo, p.yo, p.zo);
        if (v.lengthSqr() < 0.25) return;
        Vec3 axis = v.normalize();
        Vec3 t = perp(axis), b = axis.cross(t).normalize();
        if (level.random.nextFloat() > 0.7F) return;
        for (int i = 0; i < 2; i++) {
            double a = level.random.nextDouble() * Math.PI * 2;
            double r = 0.9 + level.random.nextDouble() * 0.4;
            Vec3 at = p.position().add(0, p.getBbHeight() * 0.55, 0).subtract(axis.scale(0.8)).add(t.scale(Math.cos(a) * r)).add(b.scale(Math.sin(a) * r));
            level.addParticle(ParticleTypes.POOF, at.x, at.y, at.z, v.x * 0.1, v.y * 0.1, v.z * 0.1);
        }
    }

    /**
     * Adds one trail entry: 4 emitter points (right hand, left hand, right foot, left foot) in world
     * blocks. The points are fixed offsets in a frame aligned with the flight direction. They do not
     * come from the rendered limb pose. Below throttle 0.45, the method removes the oldest entry
     * per tick, so the trail shrinks from its tail. The trail holds at most 28 entries (1.4 s).
     */
    private static void recordTrail(Player p, Visual vis, float thr) {
        if (thr < 0.45F) {
            if (!vis.trail.isEmpty()) vis.trail.removeFirst();
            return;
        }
        Vec3 v = p.position().subtract(p.xo, p.yo, p.zo);
        Vec3 axis = v.lengthSqr() > 1.0E-4 ? v.normalize() : p.getViewVector(1.0F);
        Vec3 side = perp(axis);
        Vec3 up = axis.cross(side).normalize();
        Vec3 centre = p.position().add(0, p.getBbHeight() * 0.5, 0);
        // a flyer lies along the path: hands forward and out, feet behind
        Vec3[] pts = {
            centre.add(side.scale(0.42)).add(axis.scale(0.15)),
            centre.add(side.scale(-0.42)).add(axis.scale(0.15)),
            centre.add(side.scale(0.13)).subtract(axis.scale(0.95)).add(up.scale(-0.05)),
            centre.add(side.scale(-0.13)).subtract(axis.scale(0.95)).add(up.scale(-0.05))};
        vis.trail.addLast(pts);
        while (vis.trail.size() > 28) vis.trail.removeFirst();
    }

    /**
     * A unit vector at 90 degrees to a unit axis. It uses world up as the helper vector. When the
     * axis is almost vertical (|y| >= 0.95), it uses world +X, because the cross product with up is
     * then too short.
     */
    static Vec3 perp(Vec3 axis) {
        return Math.abs(axis.y) < 0.95 ? axis.cross(new Vec3(0, 1, 0)).normalize() : axis.cross(new Vec3(1, 0, 0)).normalize();
    }

    // ------------------------------------------------------------------ sound

    private static void startWind(LocalPlayer p) {
        if (wind == null || wind.isStopped()) {
            wind = new WindSound(p);
            Minecraft.getInstance().getSoundManager().play(wind);
        }
        if (emHum == null || emHum.isStopped()) {
            emHum = new EmHumSound(p);
            Minecraft.getInstance().getSoundManager().play(emHum);
        }
    }

    private static void stopWind() {
        if (wind != null) wind.end();
        wind = null;
        if (emHum != null) emHum.end();
        emHum = null;
    }

    /**
     * Wind loop, relative to the listener. Dips toward near-silence during pre-breach medium evacuation
     * ("vacuum hush") right before Phase Breach snaps open.
     */
    static final class WindSound extends AbstractTickableSoundInstance {
        private final LocalPlayer player;
        WindSound(LocalPlayer player) {
            super(mio_icif_sounds.MANEUVER_WIND.get(), SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            this.player = player;
            this.looping = true;
            this.delay = 0;
            this.volume = 0.01F;
            this.relative = true;
        }
        void end() { stop(); }
        @Override public void tick() {
            if (player.isRemoved() || !flying) { stop(); return; }
            float s = (float) Math.min(1.35, speed / ManeuverRules.STANDARD_TOP_SPEED);
            float gather = warpGather(player, 1.0F);
            float hush = 1.0F - 0.80F * gather;
            volume = (0.08F + Math.min(1.0F, s) * 0.88F) * hush;
            pitch = (0.68F + s * 0.60F) * (1.0F - 0.25F * gather) * (slipstream ? 1.15F : 1.0F);
        }
    }

    /**
     * Subtle reactionless electromagnetic harmonic drive hum (rises in harmonic pitch during pre-breach gather
     * and Metric Slipstream while aerodynamic wind evacuates).
     */
    static final class EmHumSound extends AbstractTickableSoundInstance {
        private final LocalPlayer player;
        EmHumSound(LocalPlayer player) {
            super(mio_icif_sounds.SUIT_EM_HUM.get(), SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            this.player = player;
            this.looping = true;
            this.delay = 0;
            this.volume = 0.01F;
            this.relative = true;
        }
        void end() { stop(); }
        @Override public void tick() {
            if (player.isRemoved() || !flying) { stop(); return; }
            float s = (float) Math.min(1.5, speed / ManeuverRules.PHASE_BREACH_SPEED);
            float gather = warpGather(player, 1.0F);
            volume = Math.min(0.65F, 0.05F + 0.16F * s + 0.26F * gather + 0.22F * slipBlend);
            pitch = 0.80F + 0.30F * s + 0.35F * gather + 0.30F * slipBlend;
        }
    }

    // ------------------------------------------------------------------ camera

    /**
     * Speed FOV: widens cleanly with speed up to +30 % in Phase Breach and +38 % in Metric Slipstream,
     * with a subtle inward vacuum-gather pull right before Phase Breach.
     */
    @SubscribeEvent
    public static void onFov(ComputeFovModifierEvent event) {
        float target = 0F;
        if (flying && FcsClientConfig.speedFov()) {
            float cap = 0.30F + 0.08F * slipBlend;
            float gatherPull = Minecraft.getInstance().player != null ? 0.045F * warpGather(Minecraft.getInstance().player, 1.0F) : 0F;
            target = Math.max(-0.03F, (float) Math.min(cap, speed * 0.068) - gatherPull);
        }
        fovBlend += (target - fovBlend) * 0.14F;
        if (Math.abs(fovBlend) > 0.001F) event.setNewFovModifier(event.getNewFovModifier() * (1 + fovBlend));
    }

    /**
     * Frame-rate-independent first-person camera bank roll using wall-clock {@code dt} and exponential smoothing
     * {@code 1 - exp(-rate * dt)}. Identical response across 30, 60, 144 and 360 FPS.
     */
    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        long nowNs = System.nanoTime();
        float dt = lastCamNs == 0L ? 0.016F : Math.min(0.1F, Math.max(1.0E-4F, (nowNs - lastCamNs) * 1.0E-9F));
        lastCamNs = nowNs;
        float currentYaw = player.getViewYRot((float) event.getPartialTick());
        if (Float.isNaN(lastYaw)) lastYaw = currentYaw;
        float yawDegPerSec = Mth.wrapDegrees(currentYaw - lastYaw) / dt;
        lastYaw = currentYaw;
        camYawRate += (yawDegPerSec - camYawRate) * ManeuverRules.expAlpha(14.0F, dt);

        float target = 0F;
        if (flying && FcsClientConfig.cameraRoll()) {
            float cruise = Math.min(1F, Math.max(throttle, slipBlend) / 0.35F);
            float maxBank = slipstream ? 28F : 22F;
            target = Mth.clamp(camYawRate * 0.024F, -maxBank, maxBank) * cruise - stickSideways * 2.5F * (1F - cruise);
        }
        roll += (target - roll) * ManeuverRules.expAlpha(7.5F, dt);
        if (Math.abs(roll) > 0.03F) event.setRoll(event.getRoll() + roll);
    }

    // ------------------------------------------------------------------ body pose

    /**
     * Whole-body transform: hover lean and heave, or cruise alignment and bank. It runs per frame
     * for each rendered player.
     *
     * <p>Time step: {@code dt} is the wall-clock time since the last frame of this player, in
     * seconds, at most 0.1. The smoothing uses {@code 1 - exp(-rate * dt)} or
     * {@code min(1, rate * dt)}. Thus the result is the same at all frame rates.
     *
     * <p>Pose math, in degrees:
     * <ul>
     *   <li>transition: 0..1 at 2.2 per second (about 0.45 s to blend in or out).</li>
     *   <li>cruise factor: {@code clamp(throttle / 0.35, 0, 1)}. 0 = hover pose, 1 = cruise pose.</li>
     *   <li>Hover pitch (lean): {@code 7 + 9 x forward stick}, so -2..16. Hover roll:
     *       {@code -10 x sideways stick}.</li>
     *   <li>Cruise pitch: {@code 90 + view pitch}. A level view gives a horizontal body. A view
     *       straight down (+90) gives 180, head first down. A view straight up (-90) gives 0, upright.</li>
     *   <li>Cruise roll (bank): {@code -0.28 x yaw rate} in degrees per second, limited to +-38.</li>
     *   <li>Heave: {@code (0.35 h^3 + 0.65 h) x 0.055} blocks, with {@code h = sin(1.7 t)}. The period
     *       is about 3.7 s. It applies only in hover.</li>
     * </ul>
     *
     * <p>Rotation: the pivot is at 0.55 x body height. The quaternion is
     * {@code Ry(b) * Rx(pitch) * Rz(roll) * Ry(-b)}, with {@code b} the body yaw. JOML post-multiplies,
     * so a vertex gets the rightmost rotation first. Ry(-b) turns the vertex into the body frame
     * (body forward = +Z). Then roll turns around the body Z axis, and pitch turns around the body X
     * axis. A positive pitch tips the head forward. Ry(b) turns the vertex back to the world frame.
     * Because roll comes before pitch, the roll axis also turns with the pitch. At a cruise pitch near
     * 90 degrees, the body Z axis points down. Then the roll turns the body around the vertical axis.
     *
     * <p>The method pushes the pose stack. {@link #onRenderPlayerPost} pops it. {@link #POSED}
     * records the push.
     */
    @SubscribeEvent
    public static void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
        Player p = event.getEntity();
        Visual vis = VISUALS.get(p.getId());
        boolean flyingNow = inManeuver(p);
        boolean slammingNow = isSlammingOf(p);
        if (vis == null) {
            if (!flyingNow && !slammingNow) return;
            vis = VISUALS.computeIfAbsent(p.getId(), k -> new Visual());
        }
        float partial = event.getPartialTick();
        long nowMs = System.currentTimeMillis();
        float dt = vis.lastTick == 0 ? 0.05F : Math.min(0.1F, (nowMs - vis.lastTick) / 1000F);
        vis.lastTick = nowMs;

        // Track Graviton Collapse Slam dive timer & instant touchdown trigger into Phase C Heavy Impact Crouch
        if (slammingNow) {
            vis.slamDiveSec = vis.wasSlamming ? (vis.slamDiveSec + dt) : 0.001F;
            vis.slamLandTimer = 0F;
        } else {
            if (vis.wasSlamming && (p.onGround() || p.verticalCollision || vis.slamDiveSec > 0.08F)) {
                vis.slamLandTimer = Math.max(vis.slamLandTimer,
                    com.miophas.singularity_iteration.common.suit.FlightPoseRules.SLAM_LAND_SECONDS);
            }
            vis.slamDiveSec = 0F;
            if (vis.slamLandTimer > 0F) {
                vis.slamLandTimer = Math.max(0F, vis.slamLandTimer - dt);
            }
        }
        vis.wasSlamming = slammingNow;

        vis.transition = Mth.clamp(vis.transition + (flyingNow ? dt * 2.4F : -dt * 2.4F), 0, 1);
        float crouchEnv = com.miophas.singularity_iteration.common.suit.FlightPoseRules.slamCrouchEnvelope(vis.slamLandTimer);
        if (vis.transition <= 0.001F && !slammingNow && crouchEnv <= 0.001F) return;

        float thr = throttleOf(p, partial);
        float cruise = Mth.clamp(thr / 0.35F, 0, 1);
        float[] stick = stickOf(p);
        float yaw = Mth.lerp(partial, p.yRotO, p.getYRot());
        float yawDelta = Mth.wrapDegrees(yaw - vis.lastYaw);
        vis.lastYaw = yaw;
        float turn = dt > 0 ? yawDelta / dt : 0;
        vis.turnSpeed += (turn - vis.turnSpeed) * Math.min(1F, dt * 10.0F);
        float turnNorm = Mth.clamp(vis.turnSpeed / 115.0F, -1.0F, 1.0F);
        // Secondary G-load lag for lower-body follow-through whip when entering and exiting high-G turns
        vis.turnLag += (turnNorm - vis.turnLag) * Math.min(1F, dt * 3.8F);

        float leanTarget = 7.0F + 9.5F * stick[0];
        vis.lean += (leanTarget - vis.lean) * Math.min(1F, dt * 5.5F);

        float lookPitch = Mth.lerp(partial, p.xRotO, p.getXRot());
        boolean activeV2Brake = p == Minecraft.getInstance().player ? isAirBraking()
            : (SuitSensorData.maneuverV2(p.getId()) != null
                && (SuitSensorData.maneuverV2(p.getId()).flags() & ManeuverRules.FLAG_AIR_BRAKE) != 0);
        float rawBrake = activeV2Brake ? 1.0F : Mth.clamp((vis.brake - 0.18F) / 0.62F, 0F, 1F) * cruise;
        float brakeRate = rawBrake > vis.brakeFlare ? 13.5F : 7.0F;
        vis.brakeFlare += (rawBrake - vis.brakeFlare) * Math.min(1F, dt * brakeRate);
        if (vis.brakeFlare > vis.peakBrakeFlare) {
            vis.peakBrakeFlare = vis.brakeFlare;
        } else if (vis.peakBrakeFlare >= 0.28F && vis.brakeFlare < 0.22F) {
            // Fire stop-to-hover inertial settle overshoot rock!
            vis.settleVel += com.miophas.singularity_iteration.common.suit.FlightPoseRules.brakeSettleImpulse(vis.peakBrakeFlare);
            vis.peakBrakeFlare = 0F;
        } else if (vis.brakeFlare < 0.05F) {
            vis.peakBrakeFlare = 0F;
        }

        var spring = com.miophas.singularity_iteration.common.suit.FlightPoseRules.stepSettleSpring(vis.settleAngle, vis.settleVel, dt);
        vis.settleAngle = spring.angleDeg();
        vis.settleVel = spring.velDegPerSec();

        // Giant Wings of Light snap open violently when breaching 230 km/h (Phase Breach / Metric Slipstream)
        float wingTarget = com.miophas.singularity_iteration.common.suit.FlightVfxRules.giantWingTarget(
            vis.wasShock, slipBlendOf(p)) * (1.0F - 0.62F * vis.brakeFlare);
        float wingRate = wingTarget > vis.giantWing ? 13.5F : 4.8F;
        vis.giantWing += (wingTarget - vis.giantWing) * Math.min(1F, dt * wingRate);

        float gather = warpGather(p, partial);
        var poseIn = new com.miophas.singularity_iteration.common.suit.FlightPoseRules.PoseInput(
            cruise, vis.giantWing, slipBlendOf(p), gather, vis.brakeFlare, vis.settleAngle,
            vis.lean, lookPitch, stick[0], stick[1], (float) (p.getY() - p.yo),
            turnNorm, vis.turnLag, vis.heave, slammingNow, vis.slamDiveSec, vis.slamLandTimer
        );
        var wb = com.miophas.singularity_iteration.common.suit.FlightPoseRules.computeWholeBody(poseIn, vis.transition);

        float trackRate = (slammingNow || crouchEnv > 0.02F) ? 26.0F : (vis.brakeFlare > 0.15F ? 14.0F : 6.2F);
        float k = 1.0F - (float) Math.exp(-trackRate * dt);
        vis.pitch += (wb.pitchDeg() - vis.pitch) * k;
        vis.roll += (wb.rollDeg() - vis.roll) * k;
        vis.heave += dt;

        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        float mid = p.getBbHeight() * 0.55F;
        pose.translate(0, wb.yShiftBlocks(), 0);
        pose.translate(0, mid, 0);
        float bodyYaw = (float) Math.toRadians(-Mth.lerp(partial, p.yBodyRotO, p.yBodyRot));
        pose.mulPose(new Quaternionf()
            .rotateY(bodyYaw)
            .rotateX((float) Math.toRadians(vis.pitch))
            .rotateZ((float) Math.toRadians(vis.roll))
            .rotateY(-bodyYaw));
        pose.translate(0, -mid, 0);
        POSED.add(p.getId());
    }

    /** Entity ids of the players with a pushed pose. Each id is removed in the Post event. */
    private static final it.unimi.dsi.fastutil.ints.IntOpenHashSet POSED = new it.unimi.dsi.fastutil.ints.IntOpenHashSet();

    /** Pops the pose that {@link #onRenderPlayerPre} pushed. It does nothing when no push was made. */
    @SubscribeEvent
    public static void onRenderPlayerPost(RenderPlayerEvent.Post event) {
        if (POSED.remove(event.getEntity().getId())) event.getPoseStack().popPose();
    }

    /**
     * Limb pose (0.1.8.0: thrust-vector attitude control, "Iron Man" style).
     * PlayerManeuverPoseMixin calls it after vanilla {@code setupAnim}. Angles are in radians.
     * The method blends from the vanilla angles to the maneuver angles by the transition value.
     *
     * <p>The palms and the soles carry the thrusters. Each limb points its thruster against the
     * motion that it makes:
     * <ul>
     *   <li><b>Hover.</b> The legs point straight down (lift). The arms hang a little out, palms
     *       down. Forward stick swings both arms back (thrust to the rear) and the legs trail; back
     *       stick swings the arms forward (brake). A strafe to one side opens the arm of the other
     *       side (side thrust). Climbing brings the arms in; sinking opens them. Small fast motions
     *       of the arms show the attitude corrections of the thrusters.</li>
     *   <li><b>Cruise.</b> The body lies along the path (see {@link #onRenderPlayerPre}). The arms
     *       lie along the body, palms aft; the legs are straight back and together. In a turn, the
     *       arm on the inside of the turn opens as a control surface; the other arm stays in. A
     *       strafe opens the arm on the far side.</li>
     *   <li><b>Full burn</b> (throttle above 0.75): the arms press against the body and move a
     *       little back, the legs close fully. The 0.1.7.x "lead arm" (one arm above the head) is
     *       removed.</li>
     *   <li>The head turns up by 1.25 rad in cruise, so the flyer looks forward while it lies flat.</li>
     * </ul>
     */
    /** 0.1.11.229 (AN1 part 3): true while {@code p} hovers in maneuver flight (in the air, nearly still). */
    public static boolean hovering(Player p) {
        Visual vis = VISUALS.get(p.getId());
        return vis != null && vis.transition > 0.6F && !vis.grounded && !p.onGround() && vis.speed < 0.15;
    }

    /** Entity ids whose humanoid pivots were offset by maneuver/keyframe posing in the previous frame. */
    private static final it.unimi.dsi.fastutil.ints.IntOpenHashSet POSED_RIG_ENTITIES = new it.unimi.dsi.fastutil.ints.IntOpenHashSet();

    /**
     * Restores initial rest pivots before vanilla {@code HumanoidModel.setupAnim} runs so non-vanilla pivot axes
     * ({@code body.x/z/yRot/zRot}, {@code head.x/z/zRot}, {@code leg.x}) never leak after exiting flight or slam recovery.
     */
    public static void prepareModelForSetup(net.minecraft.client.model.HumanoidModel<?> model, Player p) {
        if (!POSED_RIG_ENTITIES.remove(p.getId())) return;
        restoreInitialPivot(model.head);
        restoreInitialPivot(model.body);
        restoreInitialPivot(model.rightArm);
        restoreInitialPivot(model.leftArm);
        restoreInitialPivot(model.rightLeg);
        restoreInitialPivot(model.leftLeg);
    }

    private static void restoreInitialPivot(net.minecraft.client.model.geom.ModelPart part) {
        var init = part.getInitialPose();
        part.x = init.x;
        part.y = init.y;
        part.z = init.z;
        part.yRot = init.yRot;
        part.zRot = init.zRot;
    }

    /** Marks that {@code SuitKeyframes} modified pivots on {@code p} so the next frame restores clean rest pivots first. */
    public static void markRigTouched(Player p) {
        POSED_RIG_ENTITIES.add(p.getId());
    }

    public static void applyLimbPose(net.minecraft.client.model.HumanoidModel<?> model, Player p) {
        Visual vis = VISUALS.get(p.getId());
        if (vis == null) return;
        boolean slammingNow = isSlammingOf(p);
        float crouchEnv = com.miophas.singularity_iteration.common.suit.FlightPoseRules.slamCrouchEnvelope(vis.slamLandTimer);
        float slamWeight = slammingNow
            ? com.miophas.singularity_iteration.common.suit.FlightVfxRules.smoothstep(0.0F, 0.06F, Math.max(0.01F, vis.slamDiveSec))
            : crouchEnv;
        float w = Math.max(vis.transition, slamWeight);
        if (w <= 0.001F) return;

        POSED_RIG_ENTITIES.add(p.getId());

        float thr = throttleOf(p, 1.0F);
        float cruise = Mth.clamp(thr / 0.35F, 0, 1);
        float[] stick = stickOf(p);
        float turnNorm = Mth.clamp(vis.turnSpeed / 115.0F, -1.0F, 1.0F);
        float gather = warpGather(p, 1.0F);

        var poseIn = new com.miophas.singularity_iteration.common.suit.FlightPoseRules.PoseInput(
            cruise, vis.giantWing, slipBlendOf(p), gather, vis.brakeFlare, vis.settleAngle,
            vis.lean, p.getXRot(), stick[0], stick[1], (float) (p.getY() - p.yo),
            turnNorm, vis.turnLag, vis.heave, slammingNow, vis.slamDiveSec, vis.slamLandTimer
        );
        var parts = com.miophas.singularity_iteration.common.suit.FlightPoseRules.computeRigPose(
            poseIn, model.head.yRot, model.head.xRot);

        mixPart(model.body, parts[com.miophas.singularity_iteration.common.armory.WingmanRig.BODY], 0F, 0F, 0F, w);
        mixPart(model.head, parts[com.miophas.singularity_iteration.common.armory.WingmanRig.HEAD], 0F, 0F, 0F, w);
        mixPart(model.rightArm, parts[com.miophas.singularity_iteration.common.armory.WingmanRig.RIGHT_ARM], -5F, 2F, 0F, w);
        mixPart(model.leftArm, parts[com.miophas.singularity_iteration.common.armory.WingmanRig.LEFT_ARM], 5F, 2F, 0F, w);
        mixPart(model.rightLeg, parts[com.miophas.singularity_iteration.common.armory.WingmanRig.RIGHT_LEG], -1.9F, 12F, 0F, w);
        mixPart(model.leftLeg, parts[com.miophas.singularity_iteration.common.armory.WingmanRig.LEFT_LEG], 1.9F, 12F, 0F, w);
    }

    /** Syncs outer skin layers and snapshots the final blended pose into {@link AfterimageFx}. */
    public static void finishPoseAndCaptureAfterimage(net.minecraft.client.model.HumanoidModel<?> model, Player p) {
        model.hat.copyFrom(model.head);
        if (model instanceof net.minecraft.client.model.PlayerModel<?> pm) {
            pm.jacket.copyFrom(pm.body);
            pm.rightSleeve.copyFrom(pm.rightArm);
            pm.leftSleeve.copyFrom(pm.leftArm);
            pm.rightPants.copyFrom(pm.rightLeg);
            pm.leftPants.copyFrom(pm.leftLeg);
        }
        Visual vis = VISUALS.get(p.getId());
        if (vis != null && (vis.transition > 0.05F || isSlammingOf(p))) {
            AfterimageFx.captureFromPose(p, vis.pitch, vis.roll, vis.giantWing, slipBlendOf(p), vis.turnSpeed, model);
        }
    }

    private static void mixPart(net.minecraft.client.model.geom.ModelPart part,
                                com.miophas.singularity_iteration.common.armory.WingmanRig.Part target,
                                float refX, float refY, float refZ, float w) {
        var init = part.getInitialPose();
        float tx = init.x + (target.x() - refX);
        float ty = init.y + (target.y() - refY);
        float tz = init.z + (target.z() - refZ);
        part.x = Mth.lerp(w, part.x, tx);
        part.y = Mth.lerp(w, part.y, ty);
        part.z = Mth.lerp(w, part.z, tz);
        part.xRot = Mth.lerp(w, part.xRot, target.xRot());
        part.yRot = Mth.lerp(w, part.yRot, target.yRot());
        part.zRot = Mth.lerp(w, part.zRot, target.zRot());
    }

    /**
     * Thruster output of each limb for the flight layer, 0..1: right hand, left hand, right foot,
     * left foot. It follows the same rules as {@link #applyLimbPose}.
     */
    public static float[] thrusterOutput(Player p) {
        Visual vis = VISUALS.get(p.getId());
        if (vis == null || vis.transition <= 0.001F) return null;
        float thr = throttleOf(p, 1.0F);
        float cruise = Mth.clamp(thr / 0.35F, 0, 1);
        float[] stick = stickOf(p);
        float turn = Mth.clamp(vis.turnSpeed / 120F, -1, 1);
        float hoverHands = 0.45F + 0.25F * Math.abs(stick[0]);
        float hoverFeet = 0.75F;
        float right = Mth.lerp(cruise, hoverHands + 0.3F * Math.max(stick[1], 0), 0.35F + 0.4F * thr + 0.3F * Math.max(turn, 0));
        float left = Mth.lerp(cruise, hoverHands + 0.3F * Math.max(-stick[1], 0), 0.35F + 0.4F * thr + 0.3F * Math.max(-turn, 0));
        float feet = Mth.lerp(cruise, hoverFeet, 0.5F + 0.5F * thr);
        float t = vis.transition;
        return new float[]{Math.min(1, right) * t, Math.min(1, left) * t, feet * t, feet * t};
    }

    /**
     * 0.1.11.67 (R1): once per game tick, the inputs of the reaction control: the velocity in the frame of the view
     * ({left, down, back}, blocks per tick), the pitch rate of the view (nose up, degrees per second, smoothed) and the
     * brake (0..1: the speed or the throttle falling, held and fading over a few ticks).
     */
    private static void rcsSample(Player p, Visual vis, float thr) {
        if (vis.rcsTick == p.tickCount) return;
        boolean first = vis.rcsTick == Integer.MIN_VALUE || p.tickCount - vis.rcsTick > 5;
        vis.rcsTick = p.tickCount;
        Vec3 v = p.position().subtract(p.xo, p.yo, p.zo);
        double yaw = Math.toRadians(p.getYRot());
        vis.viewVelocity = new float[]{(float) (v.x * Math.cos(yaw) + v.z * Math.sin(yaw)), (float) -v.y,
            (float) (v.x * Math.sin(yaw) - v.z * Math.cos(yaw))};
        float speed = (float) v.length(), look = p.getXRot();
        if (!first) {
            float rate = -(look - vis.rcsLookPitch) * 20F;
            vis.pitchRate += (rate - vis.pitchRate) * 0.5F;
            float decel = Math.max((vis.rcsSpeed - speed) * 4F, (vis.rcsThrottle - thr) / ManeuverMode.THROTTLE_DOWN);
            boolean v2Brake = p == Minecraft.getInstance().player ? airBraking
                : (SuitSensorData.maneuverV2(p.getId()) != null
                    && (SuitSensorData.maneuverV2(p.getId()).flags() & ManeuverRules.FLAG_AIR_BRAKE) != 0);
            if (v2Brake) decel = Math.max(decel, 1.0F);
            vis.brake = Math.max(Mth.clamp(decel, 0, 1), vis.brake * 0.7F);
        }
        vis.rcsSpeed = speed;
        vis.rcsThrottle = thr;
        vis.rcsLookPitch = look;
    }

    /**
     * 0.1.11.67 (R1): the output of each nozzle of a flyer, in the order of {@code nozzles}, by {@link
     * com.miophas.singularity_iteration.common.suit.RcsAllocator}: null when the flyer has no flight visual.
     */
    public static float[] nozzleOutput(Player p, java.util.List<com.miophas.singularity_iteration.common.suit.QuantumNozzles.Nozzle> nozzles, float partial) {
        Visual vis = VISUALS.get(p.getId());
        float[] limbs = thrusterOutput(p);
        if (vis == null || limbs == null) return null;
        float thr = throttleOf(p, partial);
        float[] stick = stickOf(p);
        var command = com.miophas.singularity_iteration.common.suit.RcsAllocator.command(Mth.clamp(thr / 0.35F, 0, 1),
            stick[0], stick[1], vis.viewVelocity, vis.turnSpeed, vis.pitchRate, vis.brake);
        float[] out = com.miophas.singularity_iteration.common.suit.RcsAllocator.allocate(nozzles, command, limbs, thr, vis.brake, p.tickCount);
        for (int i = 0; i < out.length; i++) out[i] *= vis.transition;
        return out;
    }

    /** Strength of the aerodynamic deflection field, 0..1 (cruise only). */
    public static float deflectionField(Player p, float partial) {
        Visual vis = VISUALS.get(p.getId());
        if (vis == null) return 0;
        float thr = throttleOf(p, partial);
        float x = Mth.clamp((thr - 0.3F) / 0.4F, 0, 1);
        return x * x * (3 - 2 * x) * vis.transition;
    }

    /** Animation time of a flyer in seconds (for the flight layer). */
    public static float visualTime(Player p) {
        Visual vis = VISUALS.get(p.getId());
        return vis == null ? 0 : vis.heave;
    }

    /** Current maneuver transition blend (0..1) for a flyer (for {@link PhaseEnergyWings}). */
    static float transitionOf(Player p) {
        Visual vis = VISUALS.get(p.getId());
        return vis == null ? 0 : vis.transition;
    }

    /** Current smoothed air-brake intensity (0..1) for a flyer (for {@link PhaseEnergyWings}). */
    static float brakeOf(Player p) {
        Visual vis = VISUALS.get(p.getId());
        return vis == null ? 0 : vis.brakeFlare;
    }

    // ------------------------------------------------------------------ world pass

    /**
     * World pass of the effects. {@code FcsClient} calls it at the {@code AFTER_PARTICLES} stage, so
     * the effects draw over the particles. The pose matrix moves world coordinates to camera-relative
     * coordinates. Draw order: wake trails, vapour cones (additive glow), shock rings. The method
     * does not draw the cone of the local player in first person, because the cone would cover the
     * view.
     */
    static void renderWorld(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        boolean vapour = FcsClientConfig.vaporEffects() && FcsClientConfig.classicFlightFx();
        if (!vapour && BOOMS.isEmpty() && TRANSIT_FLASHES.isEmpty()) return;
        long now = System.currentTimeMillis();
        Vec3 cam = event.getCamera().getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = pose.last().pose();
        boolean firstPerson = mc.options.getCameraType().isFirstPerson();
        alphaScale = FcsClientConfig.vaporIntensity();

        if (!TRANSIT_FLASHES.isEmpty()) {
            TRANSIT_FLASHES.removeIf(tf -> (now - tf.startMs) >= (tf.kind == ManeuverRules.CUE_GRAVITON_SLAM ? 950L : 1150L));
        }
        if (!vapour && !BOOMS.isEmpty()) {
            BOOMS.removeIf(b -> (now - b.start) >= PHASE_BOOM_LIFE_MS);
        }

        if (!TRANSIT_FLASHES.isEmpty() || (!vapour && !BOOMS.isEmpty())) {
            // Pass A: Soft 3D cupped SHOCK_HALO_TEX shockwave bells (world-anchored at breach/slam point)
            VertexConsumer haloVc = com.miophas.singularity_iteration.common.client.render.SiFxBuffers.texturedGlow(
                buffers, SiRenderTypes.SHOCK_HALO_TEX);
            for (TransitFlash tf : TRANSIT_FLASHES) {
                if (tf.own && firstPerson && tf.kind != ManeuverRules.CUE_GRAVITON_SLAM) continue;
                long life = tf.kind == ManeuverRules.CUE_GRAVITON_SLAM ? 950L : 1150L;
                renderTransitHalo(haloVc, m, tf, (now - tf.startMs) / (float) life);
            }
            if (!vapour) {
                for (Boom b : BOOMS) {
                    if (b.own && firstPerson) continue;
                    float age = (now - b.start) / (float) PHASE_BOOM_LIFE_MS;
                    // World-anchored at the sky crossing point with slight aerodynamic momentum drift
                    phaseBoom(haloVc, m, b, age, b.pos.add(b.axis.scale(0.55 * age)));
                }
            }
            com.miophas.singularity_iteration.common.client.render.SiFxBuffers.endTexturedGlow(
                buffers, SiRenderTypes.SHOCK_HALO_TEX);

            // Pass B: Volumetric PLASMA_STREAM_TEX crossed Doppler beams & Graviton collapse pillars
            if (!TRANSIT_FLASHES.isEmpty()) {
                VertexConsumer streamVc = com.miophas.singularity_iteration.common.client.render.SiFxBuffers.texturedGlow(
                    buffers, SiRenderTypes.PLASMA_STREAM_TEX);
                for (TransitFlash tf : TRANSIT_FLASHES) {
                    if (tf.own && firstPerson && tf.kind != ManeuverRules.CUE_GRAVITON_SLAM) continue;
                    long life = tf.kind == ManeuverRules.CUE_GRAVITON_SLAM ? 950L : 1150L;
                    renderTransitStream(streamVc, m, tf, (now - tf.startMs) / (float) life, (now % 100_000L) * 0.001F);
                }
                com.miophas.singularity_iteration.common.client.render.SiFxBuffers.endTexturedGlow(
                    buffers, SiRenderTypes.PLASMA_STREAM_TEX);

                // Pass C (Drawn AFTER additive flashes!): Pitch-Black Singularity Event Horizon Void Sphere!
                VertexConsumer voidVc = com.miophas.singularity_iteration.common.client.render.SiFxBuffers.translucent(buffers);
                for (TransitFlash tf : TRANSIT_FLASHES) {
                    if (tf.own && firstPerson && tf.kind != ManeuverRules.CUE_GRAVITON_SLAM) continue;
                    if (tf.kind != ManeuverRules.CUE_SLIPSTREAM_IGNITE && tf.kind != ManeuverRules.CUE_GRAVITON_SLAM) continue;
                    long life = tf.kind == ManeuverRules.CUE_GRAVITON_SLAM ? 950L : 1150L;
                    renderSingularityVoidSphere(voidVc, m, tf, (now - tf.startMs) / (float) life, cam);
                }
                com.miophas.singularity_iteration.common.client.render.SiFxBuffers.endTranslucent(buffers);
            }
        }

        if (!vapour) {
            pose.popPose();
            return;
        }

        VertexConsumer vc = buffers.getBuffer(SiRenderTypes.VAPOR);
        for (Player p : mc.level.players()) {
            Visual vis = VISUALS.get(p.getId());
            if (vis == null) continue;
            if (!vis.trail.isEmpty() && com.miophas.singularity_iteration.common.client.render.FxBudget.tier(p) != com.miophas.singularity_iteration.common.client.render.FxLodRules.FAR) wake(vc, m, vis, cam);     // 0.1.10.32 (P-3)
        }
        buffers.endBatch(SiRenderTypes.VAPOR);
        // 0.1.8.0: the condensation cone is an alpha-blended white veil, so it shows on a bright sky.
        // (0.1.7.x drew it as an additive glow at about 6 % alpha at full throttle: it was not visible.)
        // In first person the own cone fades near the camera and shows only at the edge of the view.
        // 0.1.10.4: the cone is a short burst at the barrier crossing, not a lasting cloud.
        VertexConsumer veil = buffers.getBuffer(SiRenderTypes.VAPOR);
        for (Player p : mc.level.players()) {
            Visual vis = VISUALS.get(p.getId());
            if (vis == null) continue;
            float age = coneAge(vis, now);
            if (age < 1F && !(p == mc.player && firstPerson)) cone(veil, m, p, age, partial, now, null);   // 0.1.11.5: not over the own camera
        }
        buffers.endBatch(SiRenderTypes.VAPOR);
        // supersonic shock shell (additive) and the first-person rim of the deflection field
        VertexConsumer glowCone = buffers.getBuffer(SiRenderTypes.FIELD_GLOW);
        for (Player p : mc.level.players()) {
            if (!VISUALS.containsKey(p.getId()) || p == mc.player && firstPerson) continue;
            if (supersonic(p)) machShell(glowCone, m, p, machOf(p), partial, now);
        }
        // 0.1.11.5: no first-person rim of the deflection field any more (a disc 1.5 blocks ahead of the eye that sat in the
        // middle of the view for the whole cruise); the field shows on the body in third person and for other players
        buffers.endBatch(SiRenderTypes.FIELD_GLOW);

        if (!BOOMS.isEmpty()) {
            // 0.1.11.5: the own boom is not drawn in the world in first person (the camera sits in the disc); the HUD
            // gives it a short edge flash instead
            VertexConsumer veilRing = buffers.getBuffer(SiRenderTypes.VAPOR);
            for (Iterator<Boom> it = BOOMS.iterator(); it.hasNext(); ) {
                Boom b = it.next();
                float age = (now - b.start) / (float) BOOM_LIFE_MS;
                if (age >= 1) { it.remove(); continue; }
                if (b.own && firstPerson) continue;
                shockRing(veilRing, m, b, age, boomCentre(mc, b, age, partial));
            }
            buffers.endBatch(SiRenderTypes.VAPOR);
            VertexConsumer front = buffers.getBuffer(SiRenderTypes.FIELD_GLOW);
            for (Boom b : BOOMS) {
                if (b.own && firstPerson) continue;
                float age = (now - b.start) / (float) BOOM_LIFE_MS;
                shockFront(front, m, b, age, boomCentre(mc, b, age, partial));
            }
            buffers.endBatch(SiRenderTypes.FIELD_GLOW);
        }
        pose.popPose();
    }

    /**
     * Wake trails: ribbons that face the camera. A ribbon gets wider and fainter with age. The
     * half width is 0.028 blocks (hands) or 0.02 blocks (feet) at the newest point. It grows by
     * 0.09 blocks at the oldest point. The alpha is {@code (1 - age)^2 x 0.18}. The side vector is
     * {@code segment x toCamera}, so the ribbon is flat to the view.
     */
    private static void wake(VertexConsumer vc, Matrix4f m, Visual vis, Vec3 cam) {
        Vec3[][] pts = vis.trail.toArray(new Vec3[0][]);
        int n = pts.length;
        for (int e = 0; e < 4; e++) {
            float width0 = e < 2 ? 0.028F : 0.02F;
            for (int i = 1; i < n; i++) {
                Vec3 a = pts[i - 1][e], b = pts[i][e];
                float ageA = (n - i) / (float) n, ageB = (n - 1 - i) / (float) n;
                Vec3 dir = b.subtract(a);
                if (dir.lengthSqr() < 1.0E-6) continue;
                Vec3 toCam = cam.subtract(a).normalize();
                Vec3 side = dir.cross(toCam).normalize();
                float wa = width0 + ageA * 0.09F, wb = width0 + ageB * 0.09F;
                float aa = (1 - ageA) * (1 - ageA) * 0.30F, ab = (1 - ageB) * (1 - ageB) * 0.30F;
                // fade out near the camera (from 7.5 blocks to 1.5 blocks), where the ribbon would cover the view
                aa *= (float) Mth.clamp((a.distanceTo(cam) - 1.5) / 6.0, 0, 1);
                ab *= (float) Mth.clamp((b.distanceTo(cam) - 1.5) / 6.0, 0, 1);
                put(vc, m, a.add(side.scale(wa)), 0.95F, 0.97F, 1F, aa * 0.6F);
                put(vc, m, a.subtract(side.scale(wa)), 0.95F, 0.97F, 1F, aa * 0.6F);
                put(vc, m, b.subtract(side.scale(wb)), 0.95F, 0.97F, 1F, ab * 0.6F);
                put(vc, m, b.add(side.scale(wb)), 0.95F, 0.97F, 1F, ab * 0.6F);
            }
        }
    }

    /**
     * Vapour cone (0.1.8.3 redesign): a condensation bell behind a bright collar.
     *
     * <p>0.1.8.0 drew a noisy veil of even density: it read as a grey lump. The cone now has
     * the structure of a real Prandtl-Glauert cloud:
     * <ul>
     *   <li>Collar: the densest part is the leading edge just behind the apex,
     *       {@code exp(-z / 0.22)}; the shell then thins out toward the tail,
     *       {@code 0.32 (1 - z / L)^1.6}.</li>
     *   <li>Shape: radius {@code 0.18 + 1.1 (1 - exp(-2.4 z))}, so the bell opens quickly and then
     *       runs almost parallel. Length L = 2.2 blocks, 10 rings (denser at the front), 40 segments.</li>
     *   <li>Striations: fine bright streaks run back along the shell
     *       ({@code cos(14 a + drift)}), broken up by the slow noise of {@link #soft}.</li>
     *   <li>Two shells: the outer one white, an inner one at 0.82 of the radius with a third of the
     *       alpha and a cold blue tint, which gives the cloud depth.</li>
     * </ul>
     *
     * <p>Strength (0.1.10.4): a burst of {@link #CONE_BURST_MS} at the barrier crossing. It snaps
     * in over the first 10 % of its life, then fades with {@code (1 - t)^1.8} while the bell opens
     * 50 % wider and 60 % longer and drifts back along the path, so the cloud is torn off behind the
     * flyer. Up to 0.1.10.3 the cone peaked at throttle 0.66 and kept a thin veil at any higher
     * throttle: at cruise it hung in front of the view all the time. The axis is the movement from
     * the last tick position to the interpolated position, or the view vector below 0.2 blocks of
     * movement.
     *
     * @param age    age of the burst, 0..1
     * @param camera the camera position for the own cone in first person (near fade), else null
     */
    private static void cone(VertexConsumer vc, Matrix4f m, Player p, float age, float partial, long now, Vec3 camera) {
        Vec3 v = p.getPosition(partial).subtract(p.xo, p.yo, p.zo);
        Vec3 axis = v.lengthSqr() > 0.04 ? v.normalize() : p.getViewVector(partial);
        Vec3 t = perp(axis), b = axis.cross(t).normalize();
        float open = 1 - (float) Math.pow(1 - age, 2);
        Vec3 apex = p.getPosition(partial).add(0, p.getBbHeight() * 0.55, 0).add(axis.scale(0.5 - 1.6 * open));
        float strength = age < 0.1F ? age / 0.1F : (float) Math.pow(1 - (age - 0.1F) / 0.9F, 1.8);
        if (strength <= 0.01F) return;
        int seg = 40, rings = 10;
        double length = 2.2 * (1 + 0.6 * open);
        double widen = 1 + 0.5 * open;
        // wrap the clock to 600 s: noise() floors its input to int, and epoch seconds x 2 overflow it
        double time = (now % 600_000L) / 1000.0;
        for (int shell = 0; shell < 2; shell++) {
            double scaleR = (shell == 0 ? 1.0 : 0.82) * widen;
            float shellAlpha = shell == 0 ? 1.0F : 0.34F;
            float cr = shell == 0 ? 1.0F : 0.82F, cg = shell == 0 ? 1.0F : 0.92F;
            for (int r = 0; r < rings; r++) {
                double z0 = length * Math.pow(r / (double) rings, 1.5), z1 = length * Math.pow((r + 1) / (double) rings, 1.5);
                double rad0 = scaleR * (0.18 + 1.1 * (1 - Math.exp(-2.4 * z0))), rad1 = scaleR * (0.18 + 1.1 * (1 - Math.exp(-2.4 * z1)));
                float den0 = coneDensity(z0, length), den1 = coneDensity(z1, length);
                for (int s = 0; s < seg; s++) {
                    double a0 = s * Math.PI * 2 / seg, a1 = (s + 1) * Math.PI * 2 / seg;
                    Vec3 d0 = t.scale(Math.cos(a0)).add(b.scale(Math.sin(a0))), d1 = t.scale(Math.cos(a1)).add(b.scale(Math.sin(a1)));
                    Vec3 p0 = apex.subtract(axis.scale(z0)).add(d0.scale(rad0)), p1 = apex.subtract(axis.scale(z0)).add(d1.scale(rad0));
                    Vec3 p2 = apex.subtract(axis.scale(z1)).add(d1.scale(rad1)), p3 = apex.subtract(axis.scale(z1)).add(d0.scale(rad1));
                    float base = 0.5F * strength * shellAlpha;
                    put(vc, m, p0, cr, cg, 1, base * den0 * streak(a0, z0, time) * near(p0, camera));
                    put(vc, m, p1, cr, cg, 1, base * den0 * streak(a1, z0, time) * near(p1, camera));
                    put(vc, m, p2, cr, cg, 1, base * den1 * streak(a1, z1, time) * near(p2, camera));
                    put(vc, m, p3, cr, cg, 1, base * den1 * streak(a0, z1, time) * near(p3, camera));
                }
            }
        }
    }

    /** Density along the cone: a bright collar right behind the apex, then a thin, fading veil. */
    private static float coneDensity(double z, double length) {
        double collar = Math.exp(-z / 0.22);
        double veil = 0.32 * Math.pow(Math.max(0, 1 - z / length), 1.6);
        double lead = Mth.clamp(z / 0.05, 0, 1);   // the apex itself is open
        return (float) Math.min(1.0, (collar + veil) * lead);
    }

    /** Streaks that run back along the shell, broken up by the slow noise. Range about 0.25..1. */
    private static float streak(double angle, double z, double time) {
        double lines = 0.5 + 0.5 * Math.cos(angle * 14 + time * 0.8 + z * 1.4);
        return (float) (0.25 + 0.75 * (0.55 * lines + 0.45 * soft(angle, z, time)));
    }

    /** First-person near fade: 0 within 0.7 blocks of the camera, 1 beyond 2.2 blocks. 1 without a camera. */
    private static float near(Vec3 point, Vec3 camera) {
        if (camera == null) return 1;
        return (float) Mth.clamp((point.distanceTo(camera) - 0.7) / 1.5, 0, 1);
    }

    /**
     * Supersonic shock shell: a thin additive cone that starts at the nose and opens backwards. Its half angle follows
     * the Mach angle {@code asin(1 / M)}. 0.1.11.5: M is the measured Mach number; the shell fades in over the first
     * M 0.15 past the barrier; the bands drift back slowly (0.8 cycles a second instead of a flicker at 14 rad/s).
     */
    private static void machShell(VertexConsumer vc, Matrix4f m, Player p, double machNow, float partial, long now) {
        Vec3 v = p.getPosition(partial).subtract(p.xo, p.yo, p.zo);
        if (v.lengthSqr() < 0.25) return;
        Vec3 axis = v.normalize();
        Vec3 t = perp(axis), b = axis.cross(t).normalize();
        double mach = Math.max(1.02, machNow);
        double half = Math.asin(1.0 / mach);
        double length = 2.4, radiusEnd = Math.min(Math.tan(half) * length, 2.8);
        Vec3 nose = p.getPosition(partial).add(0, p.getBbHeight() * 0.55, 0).add(axis.scale(0.95));
        float strength = 0.11F * Mth.clamp((float) (machNow - 1.0) / 0.15F, 0, 1);
        if (strength <= 0.005F) return;
        double time = (now % 600_000L) / 1000.0;
        int seg = 28, rings = 6;
        for (int r = 0; r < rings; r++) {
            double z0 = length * r / rings, z1 = length * (r + 1) / rings;
            double r0 = radiusEnd * z0 / length, r1 = radiusEnd * z1 / length;
            float band0 = 0.6F + 0.4F * (float) (0.5 + 0.5 * Math.cos(z0 * 2.6 - time * 5.0));
            float band1 = 0.6F + 0.4F * (float) (0.5 + 0.5 * Math.cos(z1 * 2.6 - time * 5.0));
            float fade0 = (float) Math.pow(1 - z0 / length, 1.4), fade1 = (float) Math.pow(1 - z1 / length, 1.4);
            for (int s = 0; s < seg; s++) {
                double a0 = s * Math.PI * 2 / seg, a1 = (s + 1) * Math.PI * 2 / seg;
                Vec3 d0 = t.scale(Math.cos(a0)).add(b.scale(Math.sin(a0))), d1 = t.scale(Math.cos(a1)).add(b.scale(Math.sin(a1)));
                put(vc, m, nose.subtract(axis.scale(z0)).add(d0.scale(r0)), 0.8F, 0.92F, 1, strength * fade0 * band0);
                put(vc, m, nose.subtract(axis.scale(z0)).add(d1.scale(r0)), 0.8F, 0.92F, 1, strength * fade0 * band0);
                put(vc, m, nose.subtract(axis.scale(z1)).add(d1.scale(r1)), 0.8F, 0.92F, 1, strength * fade1 * band1);
                put(vc, m, nose.subtract(axis.scale(z1)).add(d0.scale(r1)), 0.8F, 0.92F, 1, strength * fade1 * band1);
            }
        }
    }

    /**
     * Cone density at an angle and a distance along the axis. The value is smooth and moves
     * slowly. It is in the range 0.35..1, so the cone is never fully empty.
     */
    private static float soft(double angle, double z, double time) {
        // sample the noise on a circle, so the value at angle 0 and at angle 2 pi is the same (no seam)
        double cx = Math.cos(angle) * 1.6, cy = Math.sin(angle) * 1.6;
        float n = noise(cx + z * 1.3 - time * 2.2, cy + 7.1) * 0.6F + noise(cy * 2 + 3.3, cx * 2 - time * 3.1 + z) * 0.4F;
        return 0.35F + 0.65F * n;
    }

    /**
     * Smooth 2D value noise in 0..1. The same inputs always give the same value. It interpolates the
     * hash values of the 4 grid corners with the smoothstep curve {@code 3t^2 - 2t^3}.
     */
    private static float noise(double x, double y) {
        int xi = Mth.floor(x), yi = Mth.floor(y);
        double fx = x - xi, fy = y - yi;
        double u = fx * fx * (3 - 2 * fx), w = fy * fy * (3 - 2 * fy);
        double a = hash(xi, yi), b = hash(xi + 1, yi), c = hash(xi, yi + 1), d = hash(xi + 1, yi + 1);
        return (float) Mth.clamp(a + (b - a) * u + (c - a) * w + (a - b - c + d) * u * w, 0, 1);
    }

    /** Integer hash of a grid corner, in 0..1. */
    private static double hash(int x, int y) {
        int h = x * 374761393 + y * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65535.0;
    }

    /** Life of a boom (condensation disc and pressure wave) in milliseconds. */
    private static final long BOOM_LIFE_MS = 700;
    private static final long PHASE_BOOM_LIFE_MS = 1150;

    /**
     * 0.1.11.5: centre of a boom at {@code age}. The disc rides on the body of the flyer and slips back along the axis
     * (0.6 blocks behind the body centre, up to 2.4 at the end); a disc left at the crossing point fell behind a
     * third-person camera within two ticks. Without the flyer the crossing point.
     */
    private static Vec3 boomCentre(Minecraft mc, Boom b, float age, float partial) {
        net.minecraft.world.entity.Entity e = mc.level.getEntity(b.entity());
        Vec3 body = e != null ? e.getPosition(partial).add(0, e.getBbHeight() * 0.5, 0) : b.pos;
        return body.subtract(b.axis.scale(0.6 + 1.8 * age));
    }

    /**
     * Condensation disc of a boom (0.1.11.5 redesign): a tight, slightly cupped disc of vapour around the body where the
     * flyer crossed the barrier. The outer radius eases out from 1.2 to 3 blocks ({@code 1 - (1 - age)^2.2}); the flyer
     * leaves it behind. Across the disc the alpha is 0 at the rim, peaks at 0.82 of the radius and falls to 0 at 0.5, so
     * there is no hard edge; noise along the ring breaks it up. Alpha {@code (1 - age)^1.5 x 0.5}. Up to 0.1.11.5 a
     * 9-block torus, a 16-block cyan front and a flash disc stacked up into one large circle across the view.
     */
    private static void shockRing(VertexConsumer vc, Matrix4f m, Boom b, float age, Vec3 c) {
        Vec3 t = perp(b.axis), bn = b.axis.cross(t).normalize();
        float ease = 1 - (float) Math.pow(1 - age, 2.2);
        float rOut = 1.2F + 1.8F * ease;
        float[] radius = {rOut, rOut * 0.82F, rOut * 0.66F, rOut * 0.5F};
        float[] weight = {0F, 1F, 0.5F, 0F};
        float[] cup = {0F, 0.16F, 0.28F, 0.34F};        // the inner part trails behind: a shallow cup
        float alpha = (float) Math.pow(1 - age, 1.5) * 0.5F;
        int steps = 56;
        for (int i = 0; i < steps; i++) {
            double a0 = i * Math.PI * 2 / steps, a1 = (i + 1) * Math.PI * 2 / steps;
            Vec3 d0 = t.scale(Math.cos(a0)).add(bn.scale(Math.sin(a0))), d1 = t.scale(Math.cos(a1)).add(bn.scale(Math.sin(a1)));
            float n0 = 0.5F + 0.5F * noise(a0 * 3.2 + 11, age * 5), n1 = 0.5F + 0.5F * noise(a1 * 3.2 + 11, age * 5);
            for (int k = 0; k < 3; k++) {
                Vec3 o0 = c.add(d0.scale(radius[k])).add(b.axis.scale(cup[k])), o1 = c.add(d1.scale(radius[k])).add(b.axis.scale(cup[k]));
                Vec3 i1 = c.add(d1.scale(radius[k + 1])).add(b.axis.scale(cup[k + 1])), i0 = c.add(d0.scale(radius[k + 1])).add(b.axis.scale(cup[k + 1]));
                put(vc, m, o0, 1, 1, 1, alpha * weight[k] * n0);
                put(vc, m, o1, 1, 1, 1, alpha * weight[k] * n1);
                put(vc, m, i1, 0.92F, 0.96F, 1, alpha * weight[k + 1] * n1);
                put(vc, m, i0, 0.92F, 0.96F, 1, alpha * weight[k + 1] * n0);
            }
        }
    }

    /**
     * Pressure wave of a boom (0.1.11.5, additive): one thin pale ring that runs out ahead of the disc, from 1.5 to
     * 7 blocks over the first half of the life, with a soft inner edge. No flash disc.
     */
    private static void shockFront(VertexConsumer vc, Matrix4f m, Boom b, float age, Vec3 c) {
        if (age >= 0.5F) return;
        Vec3 t = perp(b.axis), bn = b.axis.cross(t).normalize();
        float f = age / 0.5F;
        float ease = 1 - (1 - f) * (1 - f) * (1 - f);
        float r = 1.5F + 5.5F * ease, w = 0.06F + 0.2F * f;
        float a = (1 - f) * (1 - f) * 0.32F;
        int steps = 64;
        for (int i = 0; i < steps; i++) {
            double a0 = i * Math.PI * 2 / steps, a1 = (i + 1) * Math.PI * 2 / steps;
            Vec3 d0 = t.scale(Math.cos(a0)).add(bn.scale(Math.sin(a0))), d1 = t.scale(Math.cos(a1)).add(bn.scale(Math.sin(a1)));
            put(vc, m, c.add(d0.scale(r - w)), 0.7F, 0.85F, 1, 0);
            put(vc, m, c.add(d1.scale(r - w)), 0.7F, 0.85F, 1, 0);
            put(vc, m, c.add(d1.scale(r)), 0.9F, 0.97F, 1, a);
            put(vc, m, c.add(d0.scale(r)), 0.9F, 0.97F, 1, a);
            put(vc, m, c.add(d0.scale(r)), 0.9F, 0.97F, 1, a);
            put(vc, m, c.add(d1.scale(r)), 0.9F, 0.97F, 1, a);
            put(vc, m, c.add(d1.scale(r + 0.04F)), 1, 1, 1, 0);
            put(vc, m, c.add(d0.scale(r + 0.04F)), 1, 1, 1, 0);
        }
    }

    /**
     * World-anchored 3D Cupped Ionized Phase Breach Shock Bell (0.1.11.364): pairs with {@link FlightParticles#spawnBreachCloudRing}
     * to leave an expanding multi-layered cyan -> electric violet cupped FBM shockwave halo in the sky where the flyer crossed.
     */
    private static void phaseBoom(VertexConsumer haloVc, Matrix4f m, Boom b, float age, Vec3 c) {
        float ease = 1F - (1F - age) * (1F - age) * (1F - age);
        float fade = (float) Math.pow(1F - age, 1.65) * alphaScale;
        float rot = ((b.start % 3600L) * 0.0017F) + age * 0.85F;

        // 1. Man of Steel scale Monumental Cupped Shock Bells (expanding out to 10.6m and 14.8m radius!)
        float rPrimary = 1.45F + 9.20F * ease;
        com.miophas.singularity_iteration.common.client.render.WarpFx.drawSoftCuppedHalo(
            haloVc, m, c, b.axis, rPrimary, -0.85F - 1.15F * ease,
            new float[]{0.32F, 0.92F, 1.0F}, fade * 0.88F, rot);

        // 2. Colossal Outer Electric-Violet Decompression Wall expanding to 14.8m radius (nearly 30 blocks across!)
        float outerAge = Mth.clamp((age - 0.03F) / 0.97F, 0F, 1F);
        if (outerAge > 0F) {
            float oEase = 1F - (1F - outerAge) * (1F - outerAge);
            float oFade = (float) Math.pow(1F - outerAge, 1.65) * alphaScale;
            Vec3 cOuter = c.subtract(b.axis.scale(0.55 + 1.25 * outerAge));
            com.miophas.singularity_iteration.common.client.render.WarpFx.drawSoftCuppedHalo(
                haloVc, m, cOuter, b.axis, 2.05F + 12.75F * oEase, -1.15F - 1.45F * oEase,
                new float[]{0.64F, 0.36F, 1.0F}, oFade * 0.78F, -rot * 0.8F);
        }
    }

    /** Opacity scale of the flight effects for this frame (client option vapor_intensity). */
    private static float alphaScale = 1.0F;

    /** Adds one vertex at a world point. The alpha is scaled by {@link #alphaScale} and clamped to 0..1. */
    private static void put(VertexConsumer vc, Matrix4f m, Vec3 p, float r, float g, float b, float a) {
        vc.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setColor(r, g, b, Math.max(0, Math.min(1, a * alphaScale)));
    }

    // ------------------------------------------------------------------ HUD (aircraft style)

    /**
     * Flight HUD. Call it in the HUD pass, after {@link FcsProjection#capture} for this frame.
     *
     * <p>Parts: boresight, flight path marker, horizon and pitch ladder that roll with the camera
     * (first person only), airspeed tape (km/h) on the left, altitude tape (m) on the right, and
     * Mach, G and throttle read-outs. The colour is the FCS palette colour. Thin strokes, no panels.
     *
     * <p>Units: 1 block = 1 m and 20 ticks = 1 s. Thus km/h = blocks per tick x 20 x 3.6.
     * Mach = speed / {@link ManeuverMode#BOOM_SPEED}. G = 1 + speed change per tick x 20 x 20 / 9.81.
     * G shows only the change of speed. A turn at constant speed shows 1 G.
     *
     * <p>Pitch ladder: one line every 10 degrees, {@code h / 70} GUI pixels per degree. This is
     * near the vanilla mapping at the default vertical FOV of 70 degrees, at the screen centre.
     *
     * @param w       the GUI width in pixels.
     * @param h       the GUI height in pixels.
     * @param primary the HUD colour, 0xRRGGBB.
     * @param partial the partial tick.
     */
    /**
     * Long-range (up to 512 blocks) soft-textured 3D cupped shock halos for Phase Transit &amp; Graviton Collapse Slam.
     */
    private static void renderTransitHalo(VertexConsumer haloVc, Matrix4f m, TransitFlash tf, float age) {
        float ease = 1F - (1F - age) * (1F - age);
        float fade = (float) Math.pow(1F - age, 1.6) * alphaScale;
        float rot = ((tf.startMs % 3600L) * 0.0018F) + age * 0.9F;
        if (tf.kind == ManeuverRules.CUE_GRAVITON_SLAM) {
            Vec3 up = new Vec3(0, 1, 0);
            float r = 1.6F + 8.8F * ease;
            com.miophas.singularity_iteration.common.client.render.WarpFx.drawSoftCuppedHalo(
                haloVc, m, tf.pos.add(0, 0.14, 0), up, r, 0.35F * ease,
                new float[]{1.0F, 0.80F, 0.42F}, fade * 0.90F, rot);
            com.miophas.singularity_iteration.common.client.render.WarpFx.drawSoftCuppedHalo(
                haloVc, m, tf.pos.add(0, 0.42 + 0.75 * ease, 0), up, r * 0.65F, 0.55F * ease,
                new float[]{0.68F, 0.38F, 1.0F}, fade * 0.75F, -rot);
            return;
        }
        if (tf.kind == ManeuverRules.CUE_DECOHERENCE_COLLAPSE) {
            float r = 5.2F * (1F - ease) + 0.55F;
            com.miophas.singularity_iteration.common.client.render.WarpFx.drawSoftCuppedHalo(
                haloVc, m, tf.pos, tf.axis, r, 0.45F * (1F - ease),
                new float[]{1.0F, 0.24F, 0.52F}, fade * 0.88F, -rot * 1.4F);
            return;
        }
        boolean slip = tf.kind == ManeuverRules.CUE_SLIPSTREAM_IGNITE;
        float rRing = (slip ? 2.2F : 1.55F) + (slip ? 10.5F : 8.2F) * ease;
        float[] col = slip ? new float[]{1.0F, 0.30F, 0.88F} : new float[]{0.28F, 0.92F, 1.0F};
        com.miophas.singularity_iteration.common.client.render.WarpFx.drawSoftCuppedHalo(
            haloVc, m, tf.pos, tf.axis, rRing, -0.85F - 1.15F * ease, col, fade * 0.92F, rot);
    }

    /** Draws a camera-facing pitch-black Singularity Event Horizon Void Disc inside Slipstream Ignition &amp; Graviton Slam. */
    private static void renderSingularityVoidSphere(VertexConsumer voidVc, Matrix4f m, TransitFlash tf, float age, Vec3 cam) {
        if (age >= 0.78F) return;
        float norm = age / 0.78F;
        float pop = norm < 0.12F ? (norm / 0.12F) : (1.0F - (norm - 0.12F) / 0.88F);
        float radius = (tf.kind == ManeuverRules.CUE_GRAVITON_SLAM ? 2.85F : 2.35F) * (float) Math.sqrt(Math.max(0F, pop));
        float alpha = 0.95F * pop * alphaScale;
        if (radius <= 0.08F || alpha <= 0.02F) return;

        Vec3 center = tf.kind == ManeuverRules.CUE_GRAVITON_SLAM ? tf.pos.add(0, 0.55, 0) : tf.pos;
        Vec3 toCam = cam.subtract(center);
        Vec3 normal = toCam.lengthSqr() > 1.0E-4 ? toCam.normalize() : new Vec3(0, 0, 1);
        Vec3 u = perp(normal).scale(radius);
        Vec3 v = normal.cross(u).normalize().scale(radius);
        int segs = 20;
        for (int i = 0; i < segs; i++) {
            double a0 = i * Math.PI * 2.0 / segs, a1 = (i + 1) * Math.PI * 2.0 / segs;
            Vec3 d0 = u.scale(Math.cos(a0)).add(v.scale(Math.sin(a0)));
            Vec3 d1 = u.scale(Math.cos(a1)).add(v.scale(Math.sin(a1)));
            // Dense pitch-black event horizon inner 78% -> smooth feather out to 100%
            Vec3 i0 = center.add(d0.scale(0.78)), i1 = center.add(d1.scale(0.78));
            put(voidVc, m, center, 0.008F, 0.002F, 0.018F, alpha);
            put(voidVc, m, i0, 0.012F, 0.004F, 0.028F, alpha * 0.94F);
            put(voidVc, m, i1, 0.012F, 0.004F, 0.028F, alpha * 0.94F);
            put(voidVc, m, center, 0.008F, 0.002F, 0.018F, alpha);

            put(voidVc, m, i0, 0.012F, 0.004F, 0.028F, alpha * 0.94F);
            put(voidVc, m, center.add(d0), 0.02F, 0.005F, 0.05F, 0F);
            put(voidVc, m, center.add(d1), 0.02F, 0.005F, 0.05F, 0F);
            put(voidVc, m, i1, 0.012F, 0.004F, 0.028F, alpha * 0.94F);
        }
    }

    /**
     * Volumetric crossed {@link SiRenderTypes#PLASMA_STREAM_TEX} axial Doppler plumes &amp; Graviton collapse pillars.
     */
    private static void renderTransitStream(VertexConsumer streamVc, Matrix4f m, TransitFlash tf, float age, float timeSec) {
        if (tf.kind == ManeuverRules.CUE_DECOHERENCE_COLLAPSE) return;
        float ease = 1F - (1F - age) * (1F - age);
        float fade = (float) Math.pow(1F - age, 1.65) * alphaScale;
        if (fade <= 0.008F) return;

        if (tf.kind == ManeuverRules.CUE_GRAVITON_SLAM) {
            Vec3 up = new Vec3(0, 1, 0), hx = new Vec3(1, 0, 0), hz = new Vec3(0, 0, 1);
            float pillarH = 7.5F * (1F - age * 0.35F);
            float pw = 0.65F * (1F - 0.55F * age);
            float u0 = -timeSec * 2.2F, u1 = u0 + 1.8F;
            for (Vec3 s : new Vec3[]{hx.scale(pw), hz.scale(pw)}) {
                emitTexturedQuad(streamVc, m,
                    tf.pos.subtract(s), tf.pos.add(up.scale(pillarH)).subtract(s),
                    tf.pos.add(up.scale(pillarH)).add(s), tf.pos.add(s),
                    u0, u1, new float[]{1.0F, 0.86F, 0.48F}, new float[]{0.68F, 0.36F, 1.0F}, fade * 0.82F, 0F);
            }
            return;
        }

        Vec3 t = perp(tf.axis), bn = tf.axis.cross(t).normalize();
        boolean slip = tf.kind == ManeuverRules.CUE_SLIPSTREAM_IGNITE;
        double len = (slip ? 24.0 : 15.0) * (0.45 + 0.55 * ease);
        double width = (slip ? 0.68 : 0.48) * (1.0 - 0.45 * age);
        Vec3 tail = tf.pos.subtract(tf.axis.scale(len * 0.35));
        Vec3 head = tf.pos.add(tf.axis.scale(len * 0.65));
        float[] midCol = slip ? new float[]{1.0F, 0.42F, 0.90F} : new float[]{0.36F, 0.94F, 1.0F};
        float[] endCol = new float[]{0.52F, 0.30F, 1.0F};
        float uBase = -timeSec * 3.0F;
        for (Vec3 s : new Vec3[]{t.scale(width), bn.scale(width)}) {
            emitTexturedQuad(streamVc, m, tail.subtract(s), tf.pos.subtract(s), tf.pos.add(s), tail.add(s),
                uBase, uBase + 1.4F, endCol, midCol, 0F, fade * 0.86F);
            emitTexturedQuad(streamVc, m, tf.pos.subtract(s), head.subtract(s), head.add(s), tf.pos.add(s),
                uBase + 1.4F, uBase + 3.2F, midCol, new float[]{1.0F, 0.96F, 1.0F}, fade * 0.86F, 0F);
        }
    }

    private static void emitTexturedQuad(VertexConsumer vc, Matrix4f m,
                                         Vec3 p0L, Vec3 p1L, Vec3 p1R, Vec3 p0R,
                                         float u0, float u1, float[] c0, float[] c1, float a0, float a1) {
        com.miophas.singularity_iteration.common.client.render.SiFxBuffers.uvVertex(
            vc, m, (float) p0L.x, (float) p0L.y, (float) p0L.z, u0, 0.02F, c0[0], c0[1], c0[2], a0, true);
        com.miophas.singularity_iteration.common.client.render.SiFxBuffers.uvVertex(
            vc, m, (float) p1L.x, (float) p1L.y, (float) p1L.z, u1, 0.02F, c1[0], c1[1], c1[2], a1, true);
        com.miophas.singularity_iteration.common.client.render.SiFxBuffers.uvVertex(
            vc, m, (float) p1R.x, (float) p1R.y, (float) p1R.z, u1, 0.98F, c1[0], c1[1], c1[2], a1, true);
        com.miophas.singularity_iteration.common.client.render.SiFxBuffers.uvVertex(
            vc, m, (float) p0R.x, (float) p0R.y, (float) p0R.z, u0, 0.98F, c0[0], c0[1], c0[2], a0, true);
    }

    static void renderHud(GuiGraphics g, int w, int h, int primary, float partial) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        double s = Mth.lerp(partial, prevSpeed, speed);
        float thr = Mth.lerp(partial, prevThrottle, throttle);
        double kmh = s * 20 * 3.6;
        double mach = s / ManeuverMode.BOOM_SPEED;
        double phaseIdx = ManeuverRules.phaseIndex(s);
        double vs = (player.getY() - player.yo) * 20;
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        FrameCore core = FrameCores.core(chest);
        boolean graviton = core == FrameCore.GRAVITON;
        ManeuverRules.Stage stg = ManeuverRules.stage(s, thr, graviton, slipstream, supersonic(player));
        boolean highPhase = stg == ManeuverRules.Stage.PHASE_BREACH || stg == ManeuverRules.Stage.METRIC_SLIPSTREAM;
        int acc = switch (stg) {
            case METRIC_SLIPSTREAM -> 0xFF5AE8;
            case PHASE_BREACH -> VisorHudPrimitives.AMBER;
            default -> graviton ? VisorHudPrimitives.GOLD : primary;
        };
        float cx = w / 2F, cy = h / 2F;
        float rollRad = (float) Math.toRadians(-roll);

        boolean cockpit = Minecraft.getInstance().options.getCameraType().isFirstPerson();
        long now = System.currentTimeMillis();
        if (thr > 0 || slipBlend > 0.02F || autopilot || kmh > 3 || Math.abs(vs) > 1) movingAtMs = now;
        boolean folded = now - movingAtMs > 3000;

        // 0. Geodesic Autopilot 3D Holographic Flight Guide Path on First-Person Visor
        if (cockpit && autopilot) {
            double apRad = Math.toRadians(apYaw);
            Vec3 apDir = new Vec3(-Math.sin(apRad), 0, Math.cos(apRad));
            double guideY = Double.isFinite(lastAheadGroundY)
                ? Math.max(apAltitude, lastAheadGroundY + ManeuverRules.AUTOPILOT_SAFE_CLEARANCE)
                : apAltitude;
            float[] prevPt = null;
            double[] dists = {14.0, 28.0, 44.0, 64.0};
            for (int i = 0; i < dists.length; i++) {
                Vec3 wp = new Vec3(player.getX() + apDir.x * dists[i],
                    Mth.lerp(Math.min(1.0, dists[i] / 28.0), player.getEyeY() - 0.35, guideY),
                    player.getZ() + apDir.z * dists[i]);
                float[] pt = FcsProjection.project(wp);
                if (pt == null) continue;
                float px = Mth.clamp(pt[0], 24, w - 24), py = Mth.clamp(pt[1], 24, h - 24);
                float aSeg = 0.78F - i * 0.14F;
                if (prevPt != null) {
                    VisorHudPrimitives.opticalLine(g, prevPt[0], prevPt[1], px, py, 1.0F, VisorHudPrimitives.CYAN, aSeg);
                }
                float ch = 5.5F - i * 0.9F;
                VisorHudPrimitives.opticalLine(g, px - ch * 1.4F, py + ch * 0.55F, px, py - ch * 0.45F, 1.0F, VisorHudPrimitives.CYAN, aSeg);
                VisorHudPrimitives.opticalLine(g, px, py - ch * 0.45F, px + ch * 1.4F, py + ch * 0.55F, 1.0F, VisorHudPrimitives.CYAN, aSeg);
                prevPt = new float[]{px, py};
            }
        }

        // 1. Center Boresight (- v -) + Live Flight Path Marker (FPM) + Subtle Bank-Tilted Horizon Wings
        if (cockpit) {
            VisorHudPrimitives.opticalLine(g, cx - 10, cy, cx - 4, cy, 1.2F, VisorHudPrimitives.WHITE, 0.92F);
            VisorHudPrimitives.opticalLine(g, cx + 4, cy, cx + 10, cy, 1.2F, VisorHudPrimitives.WHITE, 0.92F);
            VisorHudPrimitives.opticalLine(g, cx - 4, cy, cx - 2, cy + 3, 1.2F, VisorHudPrimitives.WHITE, 0.92F);
            VisorHudPrimitives.opticalLine(g, cx + 4, cy, cx + 2, cy + 3, 1.2F, VisorHudPrimitives.WHITE, 0.92F);
            Vec3 vel = velocity;
            if (vel.lengthSqr() > 1.0E-3) {
                Vec3 eye = player.getEyePosition(partial);
                float[] fpm = FcsProjection.project(eye.add(vel.normalize().scale(40)));
                if (fpm != null) {
                    float x = Mth.clamp(fpm[0], 30, w - 30), y = Mth.clamp(fpm[1], 30, h - 30);
                    VisorHudPrimitives.opticalArc(g, x, y, 4.5F, 0F, (float) (Math.PI * 2), 1.2F, acc, 0.92F);
                    VisorHudPrimitives.opticalLine(g, x - 11, y, x - 4.5F, y, 1.1F, acc, 0.90F);
                    VisorHudPrimitives.opticalLine(g, x + 4.5F, y, x + 11, y, 1.1F, acc, 0.90F);
                    VisorHudPrimitives.opticalLine(g, x, y - 4.5F, x, y - 8.5F, 1.1F, acc, 0.90F);
                }
            }
            if (!folded) {
                float cr = (float) Math.cos(rollRad), sr = (float) Math.sin(rollRad);
                for (int side : new int[]{-1, 1}) {
                    float x0 = cx + side * 36F * cr, y0 = cy + side * 36F * sr;
                    float x1 = cx + side * 54F * cr, y1 = cy + side * 54F * sr;
                    VisorHudPrimitives.opticalLine(g, x0, y0, x1, y1, 0.9F, acc, 0.55F);
                    VisorHudPrimitives.opticalLine(g, x0, y0, x0 - 3.5F * sr, y0 + 3.5F * cr, 0.9F, acc, 0.55F);
                }
            }

            // Radar terrain clearance & pull-up warning chevrons
            int warn = gravitonSlamming ? 0 : ManeuverRules.terrainWarning(radarAlt, s, player.getY() - player.yo);
            if (warn > 0) {
                float pulse = warn == 2 ? (0.55F + 0.45F * Math.abs((float) Math.sin(now * 0.014))) : 0.85F;
                int wCol = warn == 2 ? VisorHudPrimitives.RED : VisorHudPrimitives.AMBER;
                float wy = cy + 20F;
                VisorHudPrimitives.opticalLine(g, cx - 14F, wy + 5F, cx, wy, 1.3F, wCol, pulse);
                VisorHudPrimitives.opticalLine(g, cx, wy, cx + 14F, wy + 5F, 1.3F, wCol, pulse);
                AsciiHud.centred(g, warn == 2 ? "hud.mio_icif.flight.pull_up" : "hud.mio_icif.flight.terrain",
                    cx, wy + 7F, FcsDraw.argb(wCol, pulse), 0.58F);
            }
        }

        // Own Phase Breach / Metric Slipstream edge flash
        long sinceBoom = now - ownBoomAt;
        if (cockpit && sinceBoom >= 0 && sinceBoom < EDGE_FLASH_MS && FcsClientConfig.vaporEffects()) {
            float f = sinceBoom / (float) EDGE_FLASH_MS;
            float ease = 1 - (1 - f) * (1 - f);
            float r = Mth.lerp(ease, (float) Math.hypot(cx, cy), Math.min(cx, cy) * 0.9F);
            float a = (1 - f) * (1 - f);
            FcsDraw.circle(g, cx, cy, r, 10F, FcsDraw.argb(0xEAF6FF, 0.10F * a));
            FcsDraw.circle(g, cx, cy, r - 6, 1.5F, FcsDraw.argb(0xF4FBFF, 0.45F * a));
        }
        long sinceSlip = now - ownSlipstreamAt;
        if (cockpit && sinceSlip >= 0 && sinceSlip < 550 && FcsClientConfig.vaporEffects()) {
            float f = sinceSlip / 550F;
            float r = Mth.lerp(1 - (1 - f) * (1 - f), (float) Math.hypot(cx, cy), Math.min(cx, cy) * 0.84F);
            float a = (1 - f) * (1 - f);
            FcsDraw.circle(g, cx, cy, r, 12F, FcsDraw.argb(0xFF5AE8, 0.14F * a));
            FcsDraw.circle(g, cx, cy, r - 7, 1.6F, FcsDraw.argb(0x78EEFF, 0.50F * a));
        }

        // High-Phase / Metric Slipstream outer visor refraction streaks
        if (cockpit && (phaseIdx >= 0.80 || slipBlend > 0.05F) && FcsClientConfig.vaporEffects()) {
            float str = Mth.clamp(Math.max((float) ((phaseIdx - 0.80) / 0.35), slipBlend), 0F, 1F);
            int streakCol = slipBlend > 0.25F ? 0xF5B8FF : 0xDCEEFF;
            float r0 = Math.min(w, h) * 0.42F, r1 = Math.min(w, h) * (0.54F + 0.05F * slipBlend);
            for (int side : new int[]{-1, 1}) {
                for (int k = 0; k < 5; k++) {
                    double ang = Math.toRadians(-28 + k * 14);
                    float x0 = cx + side * (float) Math.cos(ang) * r0, y0 = cy + (float) Math.sin(ang) * r0 * 0.72F;
                    float x1 = cx + side * (float) Math.cos(ang) * r1, y1 = cy + (float) Math.sin(ang) * r1 * 0.72F;
                    VisorHudPrimitives.opticalLine(g, x0, y0, x1, y1, 1.0F + 0.4F * slipBlend, streakCol, 0.44F * str);
                }
            }
        }

        // 2. Top Curved Visor Mode & Heading Brow (always shown in flight; sole element when folded)
        String modeKey = graviton ? "graviton" : stg.hudKey;
        float yaw = Mth.wrapDegrees(player.getViewYRot(partial) + 180F);
        int hdg = Math.round(Math.floorMod((int) yaw, 360));
        var brow = Component.literal(String.format(Locale.ROOT, "%03d°  |  ", hdg))
            .append(Component.translatable("hud.mio_icif.flight.mode." + modeKey));
        if (highPhase) brow.append(Component.literal(String.format(Locale.ROOT, " \u03A6 %.2f \u25B2", phaseIdx)));
        if (autopilot) brow.append(Component.literal("  |  ")).append(Component.translatable("hud.mio_icif.flight.autopilot"));
        else if (locked) brow.append(Component.literal("  |  ")).append(Component.translatable("hud.mio_icif.flight.slock"));
        if (chunkBuffered) brow.append(Component.literal("  |  ")).append(Component.translatable("hud.mio_icif.flight.buffer"));
        VisorHudPrimitives.topBrowPill(g, cx, 7F, w, brow, acc, 0.95F);

        if (folded) return;

        // 3. Left & Right Curved Aerospace Wings (Speed/Phase Arc on Left, Altitude/Energy Arc on Right)
        float wingR = Math.min(w * 0.21F, 92F);
        float aL0 = (float) Math.toRadians(235), aL1 = (float) Math.toRadians(305);
        VisorHudPrimitives.opticalArc(g, cx, cy, wingR, aL0, aL1, 2.2F, acc, 0.22F);
        float arcFill = slipstream ? Mth.clamp((float) (s / ManeuverRules.SLIPSTREAM_TOP_SPEED), 0F, 1F) : Mth.clamp(thr, 0F, 1F);
        if (arcFill > 0.01F) {
            VisorHudPrimitives.opticalArc(g, cx, cy, wingR, aL0, Mth.lerp(arcFill, aL0, aL1), 2.2F, acc, 0.92F);
        }
        // Phase Breach notch on left arc
        double topForNotch = ManeuverRules.topSpeed(graviton, core == FrameCore.PROPULSION, slipstream);
        float breachFrac = Mth.clamp((float) (ManeuverRules.PHASE_BREACH_SPEED / Math.max(0.1, topForNotch)), 0.1F, 1.0F);
        float shockAng = Mth.lerp(breachFrac, aL0, aL1);
        VisorHudPrimitives.opticalLine(g,
            cx + (float) Math.sin(shockAng) * (wingR - 4F), cy - (float) Math.cos(shockAng) * (wingR - 4F),
            cx + (float) Math.sin(shockAng) * (wingR + 4F), cy - (float) Math.cos(shockAng) * (wingR + 4F),
            1.1F, VisorHudPrimitives.AMBER, 0.85F);

        if (slipBlend > 0.05F) {
            VisorHudPrimitives.curvedWave(g, cx, cy + 38F, cx - 44F, cx + 44F, 4.5F, 44F,
                1.6F * slipBlend, 22F, (now % 100_000L) * 0.018F, 0.15F, 0xFF5AE8, 0.72F * slipBlend, 20);
        }

        long e = SuitModules.energy(chest), max = chest.getItem() instanceof AbstractElectricArmor a ? a.getMaxEnergy(chest) : 1;
        float euFrac = Mth.clamp((float) ((double) e / Math.max(1L, max)), 0F, 1F);
        float aR0 = (float) Math.toRadians(125), aR1 = (float) Math.toRadians(55);
        VisorHudPrimitives.opticalArc(g, cx, cy, wingR, aR1, aR0, 2.2F, primary, 0.22F);
        if (euFrac > 0.01F) {
            VisorHudPrimitives.opticalArc(g, cx, cy, wingR, Mth.lerp(euFrac, aR0, aR1), aR0, 2.2F, primary, 0.90F);
        }

        // Translucent chamfered Speed/G-Load & Altitude/Radar-Clearance telemetry cards
        float sc = 0.62F, big = 1.42F;
        float cardW = 64F, cardH = 35F;
        float lx0 = Math.max(8F, cx - wingR - 8F - cardW), rx0 = Math.min(w - 8F - cardW, cx + wingR + 8F);
        float cardY = cy - cardH / 2F;

        int gCol = currentG >= 6.5F ? VisorHudPrimitives.RED : currentG >= 3.5F ? VisorHudPrimitives.AMBER : AsciiHud.DIM;
        VisorHudPrimitives.glassCard(g, lx0, cardY, cardW, cardH, acc, 0.55F, 0.56F);
        AsciiHud.text(g, Component.translatable("hud.mio_icif.flight.speed").getString(), lx0 + 4F, cardY + 3F, AsciiHud.DIM, sc);
        AsciiHud.text(g, String.format(Locale.ROOT, "%.1fG", currentG), lx0 + cardW - 22F, cardY + 3F, gCol, 0.56F);
        AsciiHud.text(g, String.format(Locale.ROOT, "%.0f", kmh), lx0 + 4F, cardY + 11F, VisorHudPrimitives.WHITE, big);
        AsciiHud.text(g, String.format(Locale.ROOT, "\u03A6 %.2f · M %.2f", phaseIdx, mach),
            lx0 + 4F, cardY + 26F, highPhase ? acc : primary, 0.52F);

        String raltStr = radarAlt >= 127.5 ? "R>128m" : String.format(Locale.ROOT, "R %.0fm", radarAlt);
        int raltCol = radarAlt < 10.0 && s > 1.2 ? VisorHudPrimitives.AMBER : AsciiHud.DIM;
        VisorHudPrimitives.glassCard(g, rx0, cardY, cardW, cardH, primary, 0.55F, 0.56F);
        AsciiHud.text(g, Component.translatable("hud.mio_icif.flight.alt").getString(), rx0 + 4F, cardY + 3F, AsciiHud.DIM, sc);
        AsciiHud.text(g, raltStr, rx0 + cardW - 28F, cardY + 3F, raltCol, 0.54F);
        AsciiHud.text(g, String.format(Locale.ROOT, "%.0f", player.getY()), rx0 + 4F, cardY + 11F, VisorHudPrimitives.WHITE, big);
        String vsStr = String.format(Locale.ROOT, "%s%.0f · %.0f EU/t", vs < -0.5 ? "\u2193" : vs > 0.5 ? "\u2191" : "=",
            Math.abs(vs), ManeuverMode.costPerTick(s));
        AsciiHud.text(g, vsStr, rx0 + 4F, cardY + 26F, vs < -15 ? VisorHudPrimitives.RED : primary, 0.50F);
    }

    /** 0.1.11.5: wall-clock time the wearer last moved in flight (the flight HUD folds after 3 s of hover). */
    private static long movingAtMs;
    /** 0.1.11.5: wall-clock time of the local player's last barrier crossing, for the first-person edge flash. */
    private static long ownBoomAt;
    /** Life of the first-person edge flash of the own boom, in milliseconds. */
    private static final long EDGE_FLASH_MS = 450;

    /** 0.1.9.0: vectoring multiplier of the worn chestplate (the advanced propulsion core sharpens the vectors). */
    static double propulsionVectoring(net.minecraft.world.entity.player.Player player) {
        var chest = player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST);
        return com.miophas.singularity_iteration.common.suit.core.FrameCores.core(chest) == com.miophas.singularity_iteration.common.suit.core.FrameCore.PROPULSION
            ? com.miophas.singularity_iteration.common.suit.core.FrameCores.PROPULSION_VECTORING : 1.0;
    }
}
