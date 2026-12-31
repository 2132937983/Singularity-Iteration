// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit.flight;

import com.miophas.singularity_iteration.common.client.field.ActionField;
import com.miophas.singularity_iteration.common.client.field.FieldFrame;
import com.miophas.singularity_iteration.common.client.field.FieldMoments;
import com.miophas.singularity_iteration.common.client.field.FieldPipeline;
import com.miophas.singularity_iteration.common.client.field.FlightField;
import com.miophas.singularity_iteration.common.client.field.FlightLook;
import com.miophas.singularity_iteration.common.client.field.Wake;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.nano.QuantumClient;
import com.miophas.singularity_iteration.common.suit.ManeuverRules;
import com.miophas.singularity_iteration.common.suit.SuitPackets;
import com.miophas.singularity_iteration.common.suit.core.FrameCore;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumPackets;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Gives every flyer its light (0.1.11.444): what {@link Flyers} and a Wingman know of their flight goes into a {@link FlightLook},
 * once a tick into the {@link Wake}, and {@link FlightField} makes light of it. The things that happen once (the barrier, a
 * landing) go straight to {@link FieldMoments}.
 */
@SuppressWarnings("null")
public final class FlightLight {
    private FlightLight() {}

    /** One flyer: what is shown runs after what is, so that a relayed state that comes in steps does not jump. */
    private static final class Trace {
        final FlightLook look = new FlightLook();
        final Wake wake = new Wake();
        float present, hover, breach, slip, brake, slam, index;
        float wasPresent, wasHover, wasBreach, wasSlip, wasBrake, wasSlam, wasIndex;
        double ground = Double.NaN, wasGround = Double.NaN;
        Vec3 v = Vec3.ZERO, wasV = Vec3.ZERO;
        double slipAt = -99, breachAt = -99, seen;
        boolean graviton, over, slipping;
        /** Where it was seen last, and for how many ticks it has jumped. */
        @Nullable Vec3 at;
        int jumps;

        /** True when it got here in one jump and not in flight. */
        boolean jumped(Vec3 now) {
            boolean jump = at != null && jumps < JUMP_TICKS && isJump(now.distanceTo(at), v.length());
            jumps = jump ? jumps + 1 : 0;
            at = now;
            if (jump) wake.tear();
            return jump;
        }

        void step() {
            wasPresent = present;
            wasHover = hover;
            wasBreach = breach;
            wasSlip = slip;
            wasBrake = brake;
            wasSlam = slam;
            wasIndex = index;
            wasGround = ground;
            wasV = v;
        }
    }

    private static final Int2ObjectOpenHashMap<Trace> TRACES = ClientState.perLevel(new Int2ObjectOpenHashMap<>());
    private static final FieldMoments MOMENTS = new FieldMoments();

    static {
        ClientState.onLevelEnd(MOMENTS::clear);
    }

    /** A client spreads a jump over three ticks; what lasts longer is flight after all. */
    static final int JUMP_TICKS = 4;

    /** So far in one tick, at that speed before (blocks a tick), is a teleport, a pearl, a blink. */
    static boolean isJump(double step, double speed) { return step > Math.min(16, 2.5 + 2.2 * speed); }

    // ------------------------------------------------------------------ once a tick

    /** After the move of a player that flies or has just stopped. */
    static void tick(Player p, FlyerState s, boolean flying) {
        Trace t = TRACES.get(p.getId());
        if (t == null) {
            if (!flying) return;
            TRACES.put(p.getId(), t = new Trace());
        }
        if (!flying && t.present < 0.01F && t.wake.isDark(FieldPipeline.now(), FlightField.SCAR_SECONDS)) {
            TRACES.remove(p.getId());
            return;
        }
        t.step();
        t.jumped(Flyers.centre(p));
        boolean slipping = flying && Flyers.slipBlendOf(p) > 0.05F;
        float speed = (float) s.speed;
        t.graviton = FrameCores.core(p.getItemBySlot(EquipmentSlot.CHEST)) == FrameCore.GRAVITON;
        t.present += ((flying ? 1 : 0) - t.present) * 0.4F;
        t.hover += ((flying && !p.onGround() ? 1 - FieldFrame.smooth(0.15F, 0.55F, speed) : 0) - t.hover) * 0.35F;
        t.breach += ((flying && s.wasShock ? 1 : 0) - t.breach) * (s.wasShock ? 0.7F : 0.35F);
        t.slip += ((slipping ? Math.max(0.6F, Flyers.slipBlendOf(p)) : 0) - t.slip) * 0.3F;
        float braking = Flyers.airBraking(p) ? 1 : Mth.clamp((s.brake - 0.18F) / 0.62F, 0, 1) * Flyers.cruiseOf(Flyers.throttleOf(p, 1));
        t.brake += ((flying ? braking : 0) - t.brake) * 0.5F;
        t.slam += ((flying && Flyers.isSlammingOf(p) ? 1 : 0) - t.slam) * 0.5F;
        t.index = (float) ManeuverRules.phaseIndex(speed);
        t.v = flying ? s.flow : t.v.scale(0.6);
        probe(p, t, flying);
        events(p, t, s.wasShock && flying, slipping);
        if (flying) stir(p, t, speed);
        Vector3f right = right(p, s, 1);
        Vec3 at = Flyers.centre(p);
        t.wake.push(at.x, at.y, at.z, right.x, right.y, right.z, t.index, t.slip, light(t, speed), FieldPipeline.now(1));
        t.seen = FieldPipeline.now();
    }

    /** The light a flyer leaves at that speed. The graviton core pushes nothing away and leaves none. */
    private static float light(Trace t, float speed) { return t.graviton ? 0 : t.present * Mth.clamp((speed - 0.3F) / 0.8F, 0, 1); }

    private static void probe(Entity e, Trace t, boolean flying) {
        t.ground = Double.NaN;
        if (!flying || e.distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()) > 128 * 128) return;
        Vec3 from = e.position().add(0, 0.3, 0);
        double reach = t.slam > 0.1F ? 64 : 16;
        var hit = e.level().clip(new ClipContext(from, from.add(0, -reach, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, e));
        if (hit.getType() != HitResult.Type.MISS) t.ground = hit.getLocation().y;
    }

    /** What can be told from the state alone: slower than the waves again, and the slipstream begins or ends. */
    private static void events(Entity e, Trace t, boolean over, boolean slipping) {
        double now = FieldPipeline.now();
        Vec3 at = e.position().add(0, e.getBbHeight() * 0.5, 0), v = t.v;
        boolean own = eyes(e);
        if (t.over && !over) FlightField.fallback(MOMENTS, now, at.x, at.y, at.z, (float) v.x, (float) v.y, (float) v.z);
        if (over && !t.over) t.breachAt = now;
        if (slipping && !t.slipping) {
            Vec3 d = direction(v, e);
            FlightField.slipIn(MOMENTS, now, at.x, at.y, at.z, (float) d.x, (float) d.y, (float) d.z, own);
            t.slipAt = now;
        }
        if (!slipping && t.slipping) FlightField.slipOut(MOMENTS, now, at.x, at.y, at.z, (float) v.x, (float) v.y, (float) v.z, own);
        t.over = over;
        t.slipping = slipping;
    }

    /**
     * What low flight does to the world itself: the water rises to both sides, dust leaves the ground. Only the particles of the
     * world, without a colour of their own; the light is the business of the field.
     */
    private static void stir(Entity e, Trace t, float speed) {
        if (!FcsClientConfig.vaporEffects() || Double.isNaN(t.ground) || !(e.level() instanceof ClientLevel level)) return;
        double height = e.getY() - t.ground;
        float force = (1 - FieldFrame.smooth(1, 6, (float) height)) * FieldFrame.smooth(0.9F, 3, speed) * Math.min(1.5F, FcsClientConfig.vaporIntensity());
        if (force < 0.05F) return;
        Vec3 flat = new Vec3(t.v.x, 0, t.v.z);
        if (flat.lengthSqr() < 0.04) return;
        Vec3 d = flat.normalize();
        BlockPos below = BlockPos.containing(e.getX(), t.ground - 0.05, e.getZ());
        boolean water = level.getFluidState(below).is(FluidTags.WATER);
        var block = level.getBlockState(below);
        if (!water && block.isAir()) return;
        var random = level.random;
        int n = Math.round(force * (water ? 7 : 4));
        for (int i = 0; i < n; i++) for (int side = -1; side <= 1; side += 2) {
            double back = random.nextDouble() * speed, out = 0.5 + 0.35 * back + random.nextDouble() * 0.4, push = side * (0.18 + 0.24 * force) * (0.7 + 0.6 * random.nextDouble());
            double x = e.getX() - d.x * back - d.z * out * side, z = e.getZ() - d.z * back + d.x * out * side;
            if (water) {
                level.addParticle(ParticleTypes.SPLASH, x, t.ground + 0.1, z, -d.z * push + d.x * 0.1, 0, d.x * push + d.z * 0.1);
                if (random.nextFloat() < 0.35F * force) level.addParticle(ParticleTypes.CLOUD, x, t.ground + 0.15, z, -d.z * push * 0.5, 0.10 + 0.16 * force * random.nextDouble(), d.x * push * 0.5);
            } else {
                level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, block), x, t.ground + 0.1, z, -d.z * push, 0.12 * force, d.x * push);
            }
        }
    }

    /** How close to the ground it flies fast, 0..1. */
    public static float lowness(Player p) {
        Trace t = TRACES.get(p.getId());
        return t == null || Double.isNaN(t.ground) ? 0 : t.present * (1 - FieldFrame.smooth(1.5F, 7, (float) (p.getY() - t.ground))) * FieldFrame.smooth(0.9F, 3, (float) t.v.length());
    }

    // ------------------------------------------------------------------ once a frame

    /** True when this screen shows the world through {@code e}: the player, or the one a spectator watches. */
    private static boolean eyes(Entity e) { return e == Minecraft.getInstance().getCameraEntity(); }

    /** The line between the hands: the body as {@link FlightPose} turns it. */
    private static Vector3f right(Player p, FlyerState s, float partial) {
        boolean drawn = System.currentTimeMillis() - s.frameAt < 250;   // not in the own eyes: there the camera banks
        float yaw = (float) Math.toRadians(drawn ? Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot) : p.getViewYRot(partial));
        float pitch = drawn ? s.pitch : 0, roll = drawn ? s.roll : p == Minecraft.getInstance().player ? LocalFlight.roll() * 1.5F : 0;
        return new Vector3f((float) -Math.cos(yaw), 0, (float) -Math.sin(yaw))
            .rotate(new Quaternionf().rotateY(-yaw).rotateX((float) Math.toRadians(pitch)).rotateZ((float) Math.toRadians(roll)).rotateY(yaw));
    }

    private static Vec3 direction(Vec3 v, Entity e) { return v.lengthSqr() > 1.0E-4 ? v.normalize() : e.getViewVector(1); }

    /** All flyers of this frame, and what happened to them. */
    public static void show(FieldFrame f, float partial) {
        MOMENTS.show(f, FieldPipeline.now(partial));
        if (TRACES.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        double now = FieldPipeline.now(partial);
        TRACES.values().removeIf(t -> now - t.seen > 8);
        for (var entry : TRACES.int2ObjectEntrySet()) {
            Trace t = entry.getValue();
            Entity e = mc.level.getEntity(entry.getIntKey());
            fill(t, e, e == null ? partial : partial(e), now, mc);
            FlightField.show(f, t.look, now);
            if (t.look.own && !t.look.ownEyes && t.look.present > 0.02F)
                f.post.body((float) (t.look.x - f.eyeX), (float) (t.look.y - f.eyeY), (float) (t.look.z - f.eyeZ), 1.7F);
        }
    }

    private static void fill(Trace t, @Nullable Entity e, float partial, double now, Minecraft mc) {
        FlightLook s = t.look;
        s.wake = t.wake;
        if (e == null) {   // out of sight: what it left behind still fades
            s.own = s.ownEyes = false;
            s.present = s.gather = 0;
            return;
        }
        Vec3 at = e.getPosition(partial), v = t.wasV.lerp(t.v, partial);
        s.own = eyes(e);
        s.ownEyes = s.own && mc.options.getCameraType().isFirstPerson();
        s.x = at.x;
        s.y = at.y + e.getBbHeight() * 0.5;
        s.z = at.z;
        s.solesX = at.x;
        s.solesY = at.y;
        s.solesZ = at.z;
        s.vx = (float) v.x;
        s.vy = (float) v.y;
        s.vz = (float) v.z;
        s.speed = (float) v.length();
        s.index = Mth.lerp(partial, t.wasIndex, t.index);
        s.present = Mth.lerp(partial, t.wasPresent, t.present);
        s.hover = Mth.lerp(partial, t.wasHover, t.hover);
        s.breach = Mth.lerp(partial, t.wasBreach, t.breach);
        s.slip = Mth.lerp(partial, t.wasSlip, t.slip);
        s.brake = Mth.lerp(partial, t.wasBrake, t.brake);
        s.slam = Mth.lerp(partial, t.wasSlam, t.slam);
        s.graviton = t.graviton;
        s.ground = Double.isNaN(t.ground) || Double.isNaN(t.wasGround) ? t.ground : Mth.lerp(partial, t.wasGround, t.ground);
        s.sinceBreach = (float) (now - t.breachAt);
        s.sinceSlip = (float) (now - t.slipAt);
        s.gather = 0;
        s.coherence = 1;
        s.decoherent = 0;
        s.optics = FcsClientConfig.warpPost() ? 1 : 0;
        s.shutter = FcsClientConfig.motionBlur();
        if (!(e instanceof Player p)) return;
        s.gather = Flyers.warpGather(p, partial);
        FlyerState state = Flyers.find(p);
        if (state != null) {
            Vector3f right = right(p, state, partial);
            s.rightX = right.x;
            s.rightY = right.y;
            s.rightZ = right.z;
        }
        if (p == mc.player) {
            s.coherence = QuantumClient.sharpness();
            s.decoherent = QuantumClient.decoherent() ? 1 : 0;
        }
    }

    // ------------------------------------------------------------------ what happens once

    static void breach(Player p, Vec3 moved) {
        Vec3 at = Flyers.centre(p), d = direction(moved, p);
        Trace t = TRACES.get(p.getId());
        FlightField.breach(MOMENTS, FieldPipeline.now(), at.x, at.y, at.z, (float) d.x, (float) d.y, (float) d.z, t == null || Double.isNaN(t.ground) ? -1.0E4 : t.ground, eyes(p));
    }

    public static void takeoff(Player p) {
        FlightField.takeoff(MOMENTS, FieldPipeline.now(), p.getX(), p.getY(), p.getZ(), FrameCores.core(p.getItemBySlot(EquipmentSlot.CHEST)) == FrameCore.GRAVITON);
    }

    /** A landing on the soles, also of a jump of the boots. @param force 0..1.4 */
    public static void landing(Vec3 at, float force) { FlightField.landing(MOMENTS, FieldPipeline.now(), at.x, at.y, at.z, force); }

    /** The leap of the boots: they let go of the ground with one wave. */
    public static void leap(Vec3 at, float force) { FlightField.takeoff(MOMENTS, FieldPipeline.now(), at.x, at.y, at.z, false); }

    public static void boost(Player p) {
        Vec3 at = Flyers.centre(p), d = p.getViewVector(1);
        FlightField.boost(MOMENTS, FieldPipeline.now(), at.x, at.y, at.z, (float) d.x, (float) d.y, (float) d.z, eyes(p) && LocalFlight.firstPerson());
    }

    public static void wall(Vec3 at, Vec3 normal, float force) {
        FlightField.wall(MOMENTS, FieldPipeline.now(), at.x, at.y, at.z, (float) normal.x, (float) normal.y, (float) normal.z, force);
    }

    /** The suit leaves its owner in one stroke (Clean Slate): the light round the body lets go at once. */
    public static void cleanSlate(Vec3 at) {
        FlightField.wall(MOMENTS, FieldPipeline.now(), at.x, at.y, at.z, 0, 1, 0, 0.8F);
        FlightField.takeoff(MOMENTS, FieldPipeline.now(), at.x, at.y - 0.9, at.z, false);
    }

    /** What the server tells of a flyer up to 512 blocks away; one in sight shows its barrier and slipstream by itself. */
    static void cue(SuitPackets.PhaseTransitCue cue, Vec3 at, Vec3 axis, boolean own) {
        double now = FieldPipeline.now();
        float dx = (float) axis.x, dy = (float) axis.y, dz = (float) axis.z;
        boolean known = TRACES.containsKey(cue.entityId());
        switch (cue.kind()) {
            case ManeuverRules.CUE_PHASE_BREACH -> {
                if (!known) FlightField.breach(MOMENTS, now, at.x, at.y, at.z, dx, dy, dz, -1.0E4, false);
            }
            case ManeuverRules.CUE_SLIPSTREAM_IGNITE -> {
                if (!known) FlightField.slipIn(MOMENTS, now, at.x, at.y, at.z, dx, dy, dz, false);
            }
            case ManeuverRules.CUE_GRAVITON_SLAM -> FlightField.slam(MOMENTS, now, at.x, at.y + 0.05, at.z, 8, own);
            case ManeuverRules.CUE_DECOHERENCE_COLLAPSE -> {
                Player me = Minecraft.getInstance().player;
                if (me != null && me.distanceToSqr(at) <= QuantumPackets.DECOHERE_RANGE * QuantumPackets.DECOHERE_RANGE) return;   // so near it is told by itself
                Entity e = Minecraft.getInstance().level.getEntity(cue.entityId());
                ActionField.decohere(MOMENTS, now, () -> e == null || e.isRemoved() ? new double[]{at.x, at.y - 0.9, at.z}
                    : place(e), 1.8F, own);
            }
            default -> { }
        }
    }

    /** The soles of an entity in this frame. */
    public static double[] place(Entity e) {
        Vec3 p = e.getPosition(partial(e));
        return new double[]{p.x, p.y, p.z};
    }

    /** How far into its tick an entity is drawn: players move on while the world stands still ({@code /tick freeze}). */
    static float partial(Entity e) {
        Minecraft mc = Minecraft.getInstance();
        return mc.getTimer().getGameTimeDeltaPartialTick(mc.level != null && !mc.level.tickRateManager().isEntityFrozen(e));
    }

    // ------------------------------------------------------------------ Wingmen

    /**
     * One Wingman in a tick: the same waves as its owner's, a size smaller.
     * @param off its light fails for this moment (low power); it flies all the same
     * @param right the line between its hands
     * @param glow how much its thrusters give; {@code graviton}: a gravity core drives it, which pushes nothing away
     */
    public static void wingman(Entity w, boolean flying, boolean off, float hover, float brake, Vec3 right, float glow, boolean graviton) {
        Trace t = TRACES.get(w.getId());
        if (t == null) {
            if (!flying) return;
            TRACES.put(w.getId(), t = new Trace());
        }
        if (!flying && t.present < 0.01F && t.wake.isDark(FieldPipeline.now(), FlightField.SCAR_SECONDS)) {
            TRACES.remove(w.getId());
            return;
        }
        t.step();
        Vec3 moved = w.position().subtract(w.xo, w.yo, w.zo);
        t.graviton = graviton;
        if (!t.jumped(w.position())) t.v = t.v.lerp(moved, 0.45);
        float speed = (float) t.v.length();
        t.present += ((flying && !off ? 0.75F * glow : 0) - t.present) * 0.35F;
        t.hover += ((off ? 0 : hover) - t.hover) * 0.35F;
        boolean over = flying && ManeuverRules.breached(t.over, speed);
        if (over && !t.over) {
            Vec3 at = w.position().add(0, w.getBbHeight() * 0.5, 0), d = direction(t.v, w);
            FlightField.breach(MOMENTS, FieldPipeline.now(), at.x, at.y, at.z, (float) d.x, (float) d.y, (float) d.z, -1.0E4, false);
        }
        t.breach += ((over ? 0.8F : 0) - t.breach) * 0.5F;
        t.brake += (brake - t.brake) * 0.5F;
        t.index = (float) ManeuverRules.phaseIndex(speed);
        probe(w, t, flying);
        events(w, t, over, false);
        if (flying) stir(w, t, speed);
        t.look.rightX = (float) right.x;
        t.look.rightY = (float) right.y;
        t.look.rightZ = (float) right.z;
        Vec3 at = w.position().add(0, w.getBbHeight() * 0.5, 0);
        t.wake.push(at.x, at.y, at.z, t.look.rightX, t.look.rightY, t.look.rightZ, t.index, 0, 0.7F * light(t, speed), FieldPipeline.now(1));
        t.seen = FieldPipeline.now();
    }
}
