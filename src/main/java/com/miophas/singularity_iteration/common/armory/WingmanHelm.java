// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.suit.ManeuverMode;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;

/** How a Wingman flies (0.1.11.422, out of WingmanEntity): the steer to a point by way of the navigator, the flight beside its owner, the thruster boost and skate, and the jump back when it is left behind. */
public final class WingmanHelm {
    private final WingmanEntity self;

    WingmanHelm(WingmanEntity self) {
        this.self = self;
        strafeSign = (self.getId() & 1) == 0 ? 1 : -1;
    }

    static final double CRUISE = 0.9, COMBAT = 1.15, ACCEL = 0.14;
    /**
     * Distance to the owner beyond which the Wingman jumps to its place (0.1.11.50, decision four A: 96, was 64; at high
     * speed it flies the owner's velocity and stays close, the jump is the last resort, and it lands with that velocity).
     */
    static final double CATCH_UP = 96;
    /** 0.1.11.50: farther than this from its place and not closing in for STUCK_TICKS: stuck behind terrain, it jumps. */
    static final double STUCK_DISTANCE = 16;
    static final int STUCK_TICKS = 60;
    // the circling direction (+1/-1); 0.1.11.316 (N4): half the squad circles one way, half the other (all began on the same side and came in stacked)
    int strafeSign;
    int boostCooldown;
    private static final int BOOST_COOLDOWN = 26;

    /**
     * 0.1.11.221 (G1): the velocity after a tick into a wall or a ceiling. Before, any wall hit added 0.3 upwards, and nothing
     * stopped the climb at the ceiling, so in a cave the Wingman pressed against the roof. Now it climbs a wall only when that
     * helps: under the open sky with room above, or under a ceiling where a ledge of at most 1.1 blocks can be stepped onto.
     * The upward speed never takes the head into the ceiling.
     */
    private Vec3 wallAndCeiling(Vec3 v) {
        if (self.horizontalCollision) {
            WingmanSpace.Room here = WingmanSpace.of(self);
            boolean climb;
            if (!here.kind().confined()) climb = here.headroom() > 1.0;
            else {
                Vec3 flat = new Vec3(v.x, 0, v.z);
                climb = flat.lengthSqr() > 1.0E-4 && self.level().noCollision(self, self.getBoundingBox().move(0, 1.1, 0))
                    && self.level().noCollision(self, self.getBoundingBox().move(flat.normalize().scale(0.6)).move(0, 1.1, 0));
            }
            if (climb) { v = v.add(0, 0.3, 0); WingmanNavDebug.record(self, WingmanNavDebug.Probe.WALL_CLIMB); }
        }
        if (v.y > 0) {
            double limit = WingmanSpace.upLimit(WingmanSpace.headroom(self.level(), self));
            if (v.y > limit) v = new Vec3(v.x, limit, v.z);
        }
        return v;
    }

    /** 0.1.11.221 (G1): {@code up} blocks above {@code at} for the Wingman's feet, cut so that its head stays 0.3 under the ceiling there. */
    double riseAt(Vec3 at, double up) {
        double ceiling = WingmanSpace.ceilingAbove(self.level(), at, at.y);
        if (ceiling < 0) return up;
        return Math.max(0, Math.min(up, ceiling - self.getBbHeight() - 0.3));
    }
    private int stuckTicks;
    private double stuckBest = Double.MAX_VALUE;

    /**
     * 0.1.11.50 (escort and open Armory phase F1, decision three B): flies to a place that moves with the owner. The
     * Wingman flies the owner's velocity plus the correction to the place, with a speed limit and an
     * acceleration that grow with the owner's speed ({@link WingmanFlight}); the speed above cruise is charged with the next
     * upkeep. When it could not be paid, or the owner stands, this is the old flight to the place at cruise speed.
     */
    void follow(Vec3 post, ServerPlayer player) {
        if (self.ground()) {   // 0.1.11.226 (G3): on foot to the place on the floor under the formation place; runs when far
            Vec3 spot = self.footing.groundPost(post, player);
            // 0.1.11.322 (S2): it walks the owner's pace plus the way to its place, runs with hysteresis (it fell behind a
            // sprinting owner to 6 blocks, ran, walked, and fell behind again)
            double gap = spot.subtract(self.position()).horizontalDistance(), pace = self.formation.ownerVelocity.horizontalDistance();
            if (self.footing.footRunning ? gap < WingmanFooting.FOOT_WALK_AT && pace < WingmanFooting.GROUND_WALK * 0.9 : gap > WingmanFooting.FOOT_RUN_AT || pace > WingmanFooting.GROUND_WALK) self.footing.footRunning = !self.footing.footRunning;
            self.footing.footCarry = self.upkeep.speedStarved ? Vec3.ZERO : new Vec3(self.formation.ownerVelocity.x, 0, self.formation.ownerVelocity.z);
            steer(spot, self.footing.footRunning ? COMBAT : CRUISE, player);
            self.footing.footCarry = Vec3.ZERO;
            trackStuck(spot.distanceTo(self.position()), player);
            return;
        }
        Vec3 carry = self.upkeep.speedStarved ? Vec3.ZERO : self.formation.ownerAirborne ? self.formation.ownerVelocity : new Vec3(self.formation.ownerVelocity.x, 0, self.formation.ownerVelocity.z);   // 0.1.11.322 (S5)
        double ownerSpeed = carry.length();
        boolean specialAir = self.formation.ownerAirborne && ManeuverMode.isArmed(player);
        boolean inWake = specialAir && ManeuverMode.inPhaseWake(player);
        double cap = specialAir ? WingmanFlight.slipstreamCap(ownerSpeed, CRUISE, inWake) : WingmanFlight.cap(ownerSpeed, CRUISE);
        // 0.1.11.322 (S3): it brakes as hard as it flies (an owner stopping from speed left it 30 blocks past)
        double baseAccel = specialAir ? WingmanFlight.slipstreamAccel(ownerSpeed, ACCEL, inWake) : WingmanFlight.accel(ownerSpeed, ACCEL);
        double accel = specialAir ? WingmanFlight.slipstreamBrake(self.getDeltaMovement().length(), baseAccel, inWake)
                                  : WingmanFlight.brake(self.getDeltaMovement().length(), baseAccel);
        Vec3 to = post.subtract(self.position());   // with the owner's velocity flown this tick, it is at the next place
        // 0.1.11.222 (G2): a place behind a wall or round a corner is flown to along a path (at the escort speed limit)
        Vec3 aim = self.nav.aim(post);
        if (aim != post) {
            steerTo(aim, cap, player, self.nav.remaining(post));
            trackStuck(to.length(), player);
            return;
        }
        Vec3 want = WingmanTactics.avoid(self, WingmanFlight.want(to, carry, cap).add(self.formation.separation()));
        Vec3 v = WingmanFlight.accelerate(self.getDeltaMovement(), want, accel);
        v = wallAndCeiling(v);   // 0.1.11.221: climb only where it helps, never into the ceiling
        self.setDeltaMovement(v);
        if (WingmanConfig.upkeepEuPerSecond() > 0) self.upkeep.speedDue += WingmanFlight.wakeSpeedCost(v.length(), CRUISE, inWake) * WingmanConfig.speedCostFactor();
        self.gaze.faceFlight(v, player);
        trackStuck(to.length(), player);
    }

    /** Stuck behind terrain: far from the place and not closing in for STUCK_TICKS: the catch-up jump. */
    private void trackStuck(double dist, ServerPlayer player) {
        if (dist <= STUCK_DISTANCE || self.upkeep.speedStarved) { stuckTicks = 0; stuckBest = Double.MAX_VALUE; return; }
        if (dist < stuckBest - 0.5) { stuckBest = dist; stuckTicks = 0; }
        else if (++stuckTicks >= STUCK_TICKS) {
            // 0.1.11.224 (decision six A): the jump only out of the owner's sight; in sight it searches its way again
            if (!player.hasLineOfSight(self)) catchUp(player);
            else { stuckTicks = 0; stuckBest = dist; self.nav.penalize(self.blockPosition()); }
        }
    }
    int skateTicks;
    private Vec3 skateVel = Vec3.ZERO;

    /** Ground-hugging thruster skate (micro-dash across the ground with sparks and dust). */
    void groundSkate(Vec3 dir, double speed, int ticks) {
        Vec3 flat = new Vec3(dir.x, 0, dir.z);
        if (flat.lengthSqr() < 1.0E-4) flat = new Vec3(strafeSign, 0, 0);
        flat = flat.normalize();
        skateVel = new Vec3(flat.x * speed, -0.12, flat.z * speed);
        skateTicks = ticks;
        boostCooldown = Math.max(boostCooldown, 18);
        self.count(WingmanEntity.DATA_BOOSTS);
        self.sound(mio_icif_sounds.WINGMAN_BOOST.get(), 0.55F,
            1.1F + self.getRandom().nextFloat() * 0.15F);
    }

    void tickGroundSkate(ServerLevel world) {
        skateTicks--;
        Vec3 safe = WingmanTactics.avoid(self, new Vec3(skateVel.x, 0, skateVel.z));
        self.setDeltaMovement(safe.x, -0.12, safe.z);
        world.sendParticles(ParticleTypes.ELECTRIC_SPARK, self.getX(), self.getY() + 0.1, self.getZ(), 3, 0.18, 0.05, 0.18, 0.06);
        world.sendParticles(ParticleTypes.POOF, self.getX(), self.getY() + 0.05, self.getZ(), 2, 0.15, 0.02, 0.15, 0.02);
    }

    /** Horizontal unit vector to the side of the target the Wingman circles on. */
    Vec3 sideOf(LivingEntity enemy) {
        Vec3 to = enemy.position().subtract(self.position());
        Vec3 flat = new Vec3(to.x, 0, to.z);
        if (flat.lengthSqr() < 1.0E-4) return new Vec3(strafeSign, 0, 0);
        flat = flat.normalize();
        return new Vec3(-flat.z * strafeSign, 0, flat.x * strafeSign);
    }

    /**
     * Steers the velocity to {@code goal} with a limited acceleration; climbs over obstacles. 0.1.11.222 (G2): by way of the
     * navigator: straight when the body fits along the line, else along a grid path ({@link WingmanNav}).
     */
    void steer(Vec3 goal, double speed, @Nullable ServerPlayer player) {
        Vec3 aim = self.nav.aim(goal);
        double left = aim == goal ? -1 : self.nav.remaining(goal);
        // 0.1.11.224 (G5): the stall monitor of every steer (before, only the formation flight had one)
        // 0.1.11.316 (N7): a goal of a target keeps the steps while it moves with the target
        unstick(self.stuck.track(self.position(), goal, left < 0 ? self.position().distanceTo(goal) : left, self.target != null ? self.target.getId() : WingmanStuck.NO_KEY), player);
        Vec3 back = self.stuck.backOff();
        if (back != null) { steerTo(back, speed, player); return; }
        steerTo(aim, speed, player, left);
    }

    /**
     * 0.1.11.224 (G5): the steps of a stall ({@link WingmanStuck}): search again round the place, back off, give up the
     * target (no target for 10 s) or an order whose point cannot be reached, and last (decision six A) the jump back to the
     * owner when the owner does not see this Wingman.
     */
    private void unstick(WingmanStuck.Action action, @Nullable ServerPlayer player) {
        switch (action) {
            case REPLAN -> self.nav.penalize(self.blockPosition());
            case GIVE_UP -> {
                if (self.target != null) { self.perception.ban(self.target); self.target = null; }
                else if (self.duty.order == WingmanOrder.MOVE || self.duty.order == WingmanOrder.HOLD || self.duty.order == WingmanOrder.SUPPRESS) self.duty.clearOrder();
            }
            case RECALL -> {
                if (player != null && player.level() == self.level() && !player.hasLineOfSight(self)) catchUp(player);
            }
            default -> { }
        }
    }

    void steerTo(Vec3 goal, double speed, @Nullable ServerPlayer player) { steerTo(goal, speed, player, -1); }

    /**
     * The steer to a point the body reaches (a goal or a waypoint the navigator gave). {@code left}: the distance left along
     * the path when {@code goal} is a waypoint (the Wingman brakes for the end of the path, not for each waypoint), or -1.
     */
    void steerTo(Vec3 goal, double speed, @Nullable ServerPlayer player, double left) {
        if (self.ground()) { self.footing.steerOnFoot(goal, speed, player, left); return; }   // 0.1.11.226 (G3)
        Vec3 to = goal.subtract(self.position());
        double dist = to.length();
        double brake = left > dist ? left : dist;
        double top = Math.min(speed, brake * 0.3);
        // 0.1.11.316 (N2): in a fight, no faster than it can stop in the distance left (at combat speed it overshot a target by
        // a block or two and flew through it)
        if (self.target != null) top = Math.min(top, Math.sqrt(2 * ACCEL * 0.8 * brake));
        Vec3 want = dist < 1.0E-3 ? Vec3.ZERO : to.scale(top / dist);
        want = WingmanTactics.avoid(self, want.add(self.formation.separation()));   // 0.1.9.1: look ahead, climb or slide past walls
        Vec3 v = self.getDeltaMovement();
        Vec3 dv = want.subtract(v);
        if (dv.lengthSqr() > ACCEL * ACCEL) dv = dv.normalize().scale(ACCEL);
        v = v.add(dv);
        v = wallAndCeiling(v);   // 0.1.11.221: climb only where it helps, never into the ceiling
        self.setDeltaMovement(v);
        self.gaze.faceFlight(v, player);
    }

    /**
     * 0.1.9.1 thruster boost: an impulse along {@code dir} (flattened, a little upwards), with a
     * flare on the clients and a short burst sound. Has a cooldown.
     */
    void boost(Vec3 dir) {
        if (boostCooldown > 0) return;
        if (self.ground() && self.onGround()) { groundSkate(dir, 0.9, 6); return; }   // 0.1.11.226 (G3): on foot a thruster skate
        Vec3 flat = new Vec3(dir.x, 0, dir.z);
        if (flat.lengthSqr() < 1.0E-4) flat = new Vec3(strafeSign, 0, 0);
        // 0.1.11.221 (G1): the upward kick only as far as the room above allows (it hit the ceiling in a cave)
        WingmanSpace.Room here = WingmanSpace.of(self);
        double up = here.kind().confined() ? Math.min(0.38, Math.max(0, here.headroom() - 0.5) * 0.3) : 0.38;
        Vec3 impulse = WingmanTactics.avoid(self, flat.normalize().scale(1.1).add(0, up, 0));
        self.setDeltaMovement(self.getDeltaMovement().scale(0.3).add(impulse));
        boostCooldown = Math.round(BOOST_COOLDOWN * self.modules.boost());   // 0.1.11.312 (P6): phase jump drive
        self.count(WingmanEntity.DATA_BOOSTS);
        self.sound(mio_icif_sounds.WINGMAN_BOOST.get(), 0.7F,
            0.95F + self.getRandom().nextFloat() * 0.1F);
    }

    /** 0.1.11.316 (N5): blocks behind the owner where a catch-up jump comes out. */
    static final double CATCH_UP_BACK = 3.0;

    private void catchUpFlash(Vec3 at) {
        if (!(self.level() instanceof ServerLevel world)) return;
        world.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + self.getBbHeight() * 0.5, at.z, 14, 0.3, 0.4, 0.3, 0.15);
        world.sendParticles(ParticleTypes.FLASH, at.x, at.y + self.getBbHeight() * 0.5, at.z, 1, 0, 0, 0, 0);
        self.sound(at, mio_icif_sounds.WINGMAN_BOOST.get(), 0.5F, 1.3F);
    }
    long lastTickedAt = Long.MIN_VALUE;
    /** A Wingman that has not ticked for this many ticks while its owner is away is left behind in an unloaded place. */
    static final int LEFT_BEHIND_TICKS = 40;

    /**
     * 0.1.11.319 (R1): from the owner's side (WingmanService, every second): a following Wingman that has stopped ticking (its
     * chunk fell out of the simulation distance after a teleport, or the owner outran it) or is beyond {@link #CATCH_UP}
     * jumps back to the owner. A Wingman on an order, piloted, guarding, rescuing or in a special flight stays. True when it
     * jumped.
     */
    boolean pullUp(ServerPlayer player) {
        if (self.state() != WingmanEntity.ACTIVE || self.level() != player.level() || !player.isAlive() || player.isSpectator()) return false;
        if (self.duty.order != WingmanOrder.NONE || self.special.pilot != null || self.duty.deathGuard || self.special.rescuing() || self.special.cleanSlate >= 0 || self.swap.running()
            || self.special.finisherTicks > 0 || self.duty.fallBackTicks > 0) return false;
        long now = self.level().getGameTime();
        boolean frozen = lastTickedAt != Long.MIN_VALUE && now - lastTickedAt > LEFT_BEHIND_TICKS;
        if (!frozen && self.distanceToSqr(player) <= CATCH_UP * CATCH_UP) return false;
        catchUp(player);
        lastTickedAt = now;
        return true;
    }

    void catchUp(ServerPlayer player) {
        // 0.1.11.316 (N5): it comes in from behind the owner's back, out of sight, and flies on into its place, with a flash
        // and the thruster sound where it left and where it comes out (it popped up beside the owner without a sound)
        Vec3 back = Vec3.directionFromRotation(0, player.getYRot()).scale(-CATCH_UP_BACK);
        Vec3 at = player.position().add(back).add(0, 1.5, 0);
        boolean open = self.level().clip(new ClipContext(player.getEyePosition(), at, ClipContext.Block.COLLIDER,
            ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
        if (!open || !self.level().noCollision(self.getType().getDimensions().makeBoundingBox(at)) || !WingmanSpace.hazardFree(self.level(), player, at)) at = self.formation.place(player).add(0, 1.5, 0);
        if (!self.level().noCollision(self.getType().getDimensions().makeBoundingBox(at))) {
            Vec3 safe = WingmanService.dropInPoint(player);
            if (safe == null) return;
            at = safe;
        }
        catchUpFlash(self.position());
        self.teleportTo(at.x, at.y, at.z);
        catchUpFlash(at);
        self.nav.reset();   // 0.1.11.222: the old path starts somewhere else
        self.stuck.reset();
        self.setDeltaMovement(self.formation.ownerVelocity);   // 0.1.11.50: it arrives at the owner's speed (it stopped dead before and fell behind again)
        stuckTicks = 0;
        stuckBest = Double.MAX_VALUE;
    }
}
