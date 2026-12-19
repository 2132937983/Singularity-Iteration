// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit.flight;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.FlightImpactClient;
import com.miophas.singularity_iteration.common.client.suit.FlightParticles;
import com.miophas.singularity_iteration.common.client.suit.ManeuverChaseCam;
import com.miophas.singularity_iteration.common.client.suit.SkimmingWakeClient;
import com.miophas.singularity_iteration.common.client.suit.nano.ThrusterFx;
import com.miophas.singularity_iteration.common.suit.FlightImpact;
import com.miophas.singularity_iteration.common.suit.FlightPoseRules;
import com.miophas.singularity_iteration.common.suit.ManeuverMode;
import com.miophas.singularity_iteration.common.suit.ManeuverRules;
import com.miophas.singularity_iteration.common.suit.QuantumNozzles;
import com.miophas.singularity_iteration.common.suit.RcsAllocator;
import com.miophas.singularity_iteration.common.suit.SuitSensorData;
import com.miophas.singularity_iteration.common.suit.WarpRules;
import com.miophas.singularity_iteration.common.suit.core.FrameCore;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * All players in maneuver flight, the local one and the others: what the pose, the particles, the sounds and the other flight
 * effects ask (0.1.11.421). The local player answers from {@link LocalFlight}; another one from the state the server relays (it
 * counts for 3 seconds) and from its moves. Sampled once a tick, after the move.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
@SuppressWarnings("null")
public final class Flyers {
    private Flyers() {}

    /** Throttle from which the pose and the thrust are those of a full cruise. */
    private static final float CRUISE = 0.35F;
    private static final FlyerState NOBODY = new FlyerState();
    private static final Int2ObjectOpenHashMap<FlyerState> STATES = ClientState.perSession(new Int2ObjectOpenHashMap<>());

    static @Nullable FlyerState find(Player p) { return STATES.get(p.getId()); }

    static FlyerState track(int id) { return STATES.computeIfAbsent(id, k -> new FlyerState()); }

    /** Its state, or one at rest; only to read. */
    private static FlyerState of(Player p) {
        FlyerState s = find(p);
        return s == null ? NOBODY : s;
    }

    private static boolean isMe(Player p) { return p == Minecraft.getInstance().player; }

    static Vec3 centre(Player p) { return p.position().add(0, p.getBbHeight() * 0.5, 0); }

    static Vec3 lastMove(Player p) { return p.position().subtract(p.xo, p.yo, p.zo); }

    /** Every 5 seconds: players who left the level go. */
    @SubscribeEvent
    static void prune(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || STATES.isEmpty() || level.getGameTime() % 100 != 0) return;
        STATES.keySet().removeIf((int id) -> !(level.getEntity(id) instanceof Player));
    }

    // ------------------------------------------------------------------ what a flyer does

    /** In maneuver flight. The flight of another player cannot be seen: armed, off the ground and a fresh state. */
    public static boolean inManeuver(Player p) {
        return isMe(p) ? LocalFlight.isFlying()
            : ManeuverMode.isArmed(p) && !p.onGround() && !p.isPassenger() && SuitSensorData.maneuver(p.getId()) != null;
    }

    /** A mode the server relays ({@link ManeuverRules} flag). */
    private static boolean relayed(Player p, byte flag) {
        var s = SuitSensorData.maneuverV2(p.getId());
        return s != null && (s.flags() & flag) != 0;
    }

    /** Plunging in a graviton slam. */
    public static boolean isSlammingOf(Player p) {
        return isMe(p) ? LocalFlight.FLIGHT.slamming() : relayed(p, ManeuverRules.FLAG_GRAVITON_SLAM);
    }

    static boolean airBraking(Player p) {
        return isMe(p) ? LocalFlight.FLIGHT.airBraking() : relayed(p, ManeuverRules.FLAG_AIR_BRAKE);
    }

    /** Plunging, or in the crouch of the impact. */
    public static boolean slamPoseActive(Player p) { return isSlammingOf(p) || of(p).slamLandTimer > 0.01F; }

    /** Compression of the own impact crouch, 0..1. */
    public static float localSlamCrouch() {
        LocalPlayer me = Minecraft.getInstance().player;
        return me == null ? 0F : FlightPoseRules.slamCrouchEnvelope(of(me).slamLandTimer);
    }

    /** Throttle 0..1; between two ticks only for the local player. */
    public static float throttleOf(Player p, float partial) {
        if (isMe(p)) return LocalFlight.isFlying() ? LocalFlight.FLIGHT.throttle(partial) : 0;
        var s = SuitSensorData.maneuver(p.getId());
        return s == null ? 0 : s.throttle();
    }

    static float cruiseOf(float throttle) { return Mth.clamp(throttle / CRUISE, 0, 1); }

    /** {forward, sideways}, each -1..1. */
    static float[] stickOf(Player p) {
        if (isMe(p)) return new float[]{LocalFlight.FLIGHT.stickForward(), LocalFlight.FLIGHT.stickSideways()};
        var s = SuitSensorData.maneuver(p.getId());
        return s == null ? new float[]{0, 0} : new float[]{s.forward(), s.sideways()};
    }

    /** The slipstream, 0..1. */
    public static float slipBlendOf(Player p) {
        if (isMe(p)) return LocalFlight.isFlying() ? LocalFlight.FLIGHT.slipBlend() : 0F;
        return relayed(p, ManeuverRules.FLAG_SLIPSTREAM) ? 1.0F : 0F;
    }

    /** Past the barrier (measured speed, with hysteresis). */
    public static boolean supersonic(Player p) { return of(p).wasShock; }

    /** Mach number of the smoothed speed. */
    public static double machOf(Player p) { return ManeuverMode.mach(of(p).speed); }

    /** Turn rate in degrees per second, smoothed. */
    public static float turnSpeedOf(Player p) { return of(p).turnSpeed; }

    /** The great wings of light, 0..1; only past the barrier. */
    public static float giantWingOf(Player p) { return of(p).giantWing; }

    /** Blend of the flight pose, 0..1. */
    public static float transitionOf(Player p) { return of(p).transition; }

    /** The air brake of the pose, 0..1, smoothed. */
    public static float brakeOf(Player p) { return of(p).brakeFlare; }

    /** The brake of the thrust, 0..1: how fast the speed or the throttle falls. */
    public static float brake(Player p) { return of(p).brake; }

    /** The move per tick, smoothed. */
    public static Vec3 flow(Player p) { return of(p).flow; }

    /** Seconds of flight, for the waves of the effects. */
    public static float visualTime(Player p) { return of(p).heave; }

    /** In the air and nearly still. */
    public static boolean hovering(Player p) {
        FlyerState s = of(p);
        return s.transition > 0.6F && !s.grounded && !p.onGround() && s.speed < 0.15;
    }

    /** The gather before the barrier, 0..1; never out of flight. */
    public static float warpGather(Player p, float partial) {
        int from = of(p).gatherTick;
        return from == FlyerState.NONE || !inManeuver(p) ? 0F : WarpRules.gather(p.tickCount - from + partial);
    }

    /** Ticks since the last barrier crossing; large for never. */
    public static float warpSince(Player p, float partial) {
        FlyerState s = find(p);
        return s == null ? 1.0E6F : p.tickCount - s.crossTick + partial;
    }

    /** The stretch of the main thrust in the 8 ticks after a boost, 1..0. */
    public static float boostKick(Player p) {
        FlyerState s = find(p);
        int age = s == null ? 8 : p.tickCount - s.boostTick;
        if (age < 0 || age >= 8) return 0F;
        float left = 1 - age / 8F;
        return left * left;
    }

    /** Strength of the deflection field, 0..1, in cruise only. */
    public static float deflectionField(Player p, float partial) {
        float x = Mth.clamp((throttleOf(p, partial) - 0.3F) / 0.4F, 0, 1);
        return x * x * (3 - 2 * x) * of(p).transition;
    }

    // ------------------------------------------------------------------ thrust

    /** Output of the thrusters of right hand, left hand, right foot, left foot, 0..1; null out of the flight pose. */
    public static float @Nullable [] thrusterOutput(Player p) {
        FlyerState s = of(p);
        float t = s.transition;
        if (t <= 0.001F) return null;
        float thr = throttleOf(p, 1.0F), cruise = cruiseOf(thr), turn = Mth.clamp(s.turnSpeed / 120F, -1, 1);
        float[] stick = stickOf(p);
        float hover = 0.45F + 0.25F * Math.abs(stick[0]), burn = 0.35F + 0.4F * thr;
        float right = Mth.lerp(cruise, hover + 0.3F * Math.max(stick[1], 0), burn + 0.3F * Math.max(turn, 0));
        float left = Mth.lerp(cruise, hover + 0.3F * Math.max(-stick[1], 0), burn + 0.3F * Math.max(-turn, 0));
        float feet = Mth.lerp(cruise, 0.75F, 0.5F + 0.5F * thr);
        return new float[]{Math.min(1, right) * t, Math.min(1, left) * t, feet * t, feet * t};
    }

    /** Output of each nozzle, in the order of {@code nozzles} ({@link RcsAllocator}); null out of the flight pose. */
    public static float @Nullable [] nozzleOutput(Player p, List<QuantumNozzles.Nozzle> nozzles, float partial) {
        float[] limbs = thrusterOutput(p);
        if (limbs == null) return null;
        FlyerState s = of(p);
        float thr = throttleOf(p, partial);
        float[] stick = stickOf(p);
        var command = RcsAllocator.command(cruiseOf(thr), stick[0], stick[1], s.viewVelocity, s.turnSpeed, s.pitchRate, s.brake);
        float[] out = RcsAllocator.allocate(nozzles, command, limbs, thr, s.brake, p.tickCount);
        for (int i = 0; i < out.length; i++) out[i] *= s.transition;
        return out;
    }

    // ------------------------------------------------------------------ once a tick, after the move

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player p = event.getEntity();
        if (!p.level().isClientSide) return;
        if (p instanceof LocalPlayer me) {
            BreachFx.thunder(me);
            LocalFlight.afterMove(me);
        }
        if (inManeuver(p)) fly(p, track(p.getId()), p instanceof LocalPlayer);
        else land(p, find(p));
    }

    private static void land(Player p, @Nullable FlyerState s) {
        if (s == null) return;
        s.trail.clear();
        if (s.wasFlying && p.onGround()) {
            // a hard landing cracks the ground and shakes the camera, once; the plain ring is only for a soft one
            float hard = FlightImpact.landing((float) s.lastVy);
            if (hard > 0 && p.tickCount - s.hardTick > 10) hit(p, s, hard);
            if (p.tickCount - s.hardTick > 10) ThrusterFx.landing(p, (float) Mth.clamp(0.55 + Math.abs(s.lastVy) * 1.6, 0.55, 1.4));
        }
        s.wasFlying = s.wasShock = false;
        s.gatherTick = FlyerState.NONE;   // 0.1.11.185: the ring of a gather stayed for good after a landing during it
        s.lastMach = s.speed = 0;
    }

    private static void hit(Player p, FlyerState s, float hard) {
        FlightImpactClient.hardLanding(p, hard);
        s.hardTick = p.tickCount;
    }

    private static void fly(Player p, FlyerState s, boolean local) {
        float thr = throttleOf(p, 1.0F);
        Vec3 moved = lastMove(p);
        impacts(p, s, moved, local);
        throttleEvents(p, s, moved, thr, local);
        s.wasFlying = true;
        s.lastVy = moved.y;
        barrier(p, s, moved, local);
        if (ClassicVapourFx.enabled()) ClassicVapourFx.tick(p, s, moved, thr);
        else s.trail.clear();
        if (!FcsClientConfig.classicFlightFx() && p.level() instanceof ClientLevel level) {
            double mach = machOf(p);
            float slip = slipBlendOf(p);
            boolean ownView = local && LocalFlight.firstPerson();
            FlightParticles.spawnFlightWakeMist(level, centre(p), moved, mach, slip, ownView);
            FlightParticles.spawnWingFeatherEmbers(level, centre(p), moved, mach, s.giantWing, slip, ownView);
            SkimmingWakeClient.tickPlayer(p, moved, mach);
        }
    }

    /** 0.1.11.68 (R2): a hard touchdown (the fall of the last tick), or a wall hit (its speed lost against a block ahead). */
    private static void impacts(Player p, FlyerState s, Vec3 moved, boolean local) {
        float hard = p.onGround() && !s.grounded && s.wasFlying ? FlightImpact.landing((float) s.lastVy) : 0;
        if (hard > 0) hit(p, s, hard);
        s.grounded = p.onGround();
        float raw = (float) moved.length();
        if (s.wasFlying && hard <= 0 && s.lastMove.lengthSqr() > 1.0E-6) {   // a dive into the ground is no wall hit
            Vec3 dir = s.lastMove.normalize(), centre = centre(p);
            BlockPos ahead = BlockPos.containing(centre.add(dir.scale(0.9)));
            boolean solid = !p.level().getBlockState(ahead).getCollisionShape(p.level(), ahead).isEmpty();
            float force = FlightImpact.wallHit(s.rawSpeed, raw, solid && (!local || p.horizontalCollision || p.verticalCollision));
            if (force > 0) {
                var ray = p.level().clip(new ClipContext(centre, centre.add(dir.scale(2)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
                boolean face = ray.getType() == HitResult.Type.BLOCK;
                FlightImpactClient.wallHit(p, face ? ray.getLocation() : centre.add(dir.scale(0.3)),
                    face ? Vec3.atLowerCornerOf(ray.getDirection().getNormal()) : dir.scale(-1), force);
                s.hardTick = p.tickCount;
            }
        }
        s.rawSpeed = raw;
        s.lastMove = moved;
        s.flow = s.flow.lerp(moved, 0.4);
    }

    /** The start of a boost (the throttle opens from closed) and a hard brake. */
    private static void throttleEvents(Player p, FlyerState s, Vec3 moved, float thr, boolean local) {
        if (s.wasFlying && s.tickThrottle < 0.05F && thr > s.tickThrottle + 0.005F) {
            s.boostTick = p.tickCount;
            FlightImpactClient.boost(p);
            if (local) ManeuverChaseCam.kickDistance(1.20F);
        }
        s.tickThrottle = thr;
        sampleThrust(p, s, moved, thr);
        if (s.brake >= RcsAllocator.HARD_BRAKE && !s.braking) {
            s.braking = true;
            FlightImpactClient.brake(p, s.brake);
        } else if (s.brake < 0.3F) s.braking = false;
    }

    /** 0.1.11.67 (R1): the inputs of the reaction control. The brake is the fall of speed or throttle, fading over a few ticks. */
    private static void sampleThrust(Player p, FlyerState s, Vec3 v, float thr) {
        if (s.rcsTick == p.tickCount) return;
        boolean first = s.rcsTick == FlyerState.NONE || p.tickCount - s.rcsTick > 5;
        s.rcsTick = p.tickCount;
        double yaw = Math.toRadians(p.getYRot()), cos = Math.cos(yaw), sin = Math.sin(yaw);
        s.viewVelocity = new float[]{(float) (v.x * cos + v.z * sin), (float) -v.y, (float) (v.x * sin - v.z * cos)};
        float speed = (float) v.length(), look = p.getXRot();
        if (!first) {
            s.pitchRate += ((s.rcsLookPitch - look) * 20F - s.pitchRate) * 0.5F;
            float fall = Math.max((s.rcsSpeed - speed) * 4F, (s.rcsThrottle - thr) / ManeuverMode.THROTTLE_DOWN);
            s.brake = Math.max(airBraking(p) ? 1F : Mth.clamp(fall, 0, 1), s.brake * 0.7F);
        }
        s.rcsSpeed = speed;
        s.rcsThrottle = thr;
        s.rcsLookPitch = look;
    }

    /**
     * The barrier is the measured speed, not the throttle (0.1.11.5). Before it, on the way up, the gather (0.1.11.72): a rising
     * hum, called off when the flight falls back or takes too long. The graviton core has no barrier.
     */
    private static void barrier(Player p, FlyerState s, Vec3 moved, boolean local) {
        s.speed = Mth.lerp(0.45, s.speed, moved.length());
        boolean graviton = FrameCores.core(p.getItemBySlot(EquipmentSlot.CHEST)) == FrameCore.GRAVITON;
        boolean shock = !graviton && ManeuverRules.breached(s.wasShock, s.speed);
        if (graviton) {
            s.gatherTick = FlyerState.NONE;
        } else {
            double phase = ManeuverRules.phaseIndex(s.speed);
            if (s.gatherTick != FlyerState.NONE) {
                if (WarpRules.gatherCancels(phase, p.tickCount - s.gatherTick)) s.gatherTick = FlyerState.NONE;
            } else if (!shock && WarpRules.gatherStarts(s.lastMach, phase)) {
                s.gatherTick = p.tickCount;
                if (!FcsClientConfig.classicFlightFx()) {
                    p.level().playLocalSound(p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, local ? 0.7F : 1.2F, 1.6F, false);
                    FlightImpactClient.gather(p);
                }
            }
            s.lastMach = phase;
        }
        if (shock && !s.wasShock) {
            s.crossTick = p.tickCount;
            s.gatherTick = FlyerState.NONE;
            s.coneAt = System.currentTimeMillis();
            BreachFx.boom(p, moved, local);
        }
        s.wasShock = shock;
    }
}
