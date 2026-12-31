// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.armory.mind.Approach;
import com.miophas.singularity_iteration.common.armory.mind.Contact;
import com.miophas.singularity_iteration.common.armory.mind.Deconflict;
import com.miophas.singularity_iteration.common.armory.mind.Firing;
import com.miophas.singularity_iteration.common.armory.mind.Escort;
import com.miophas.singularity_iteration.common.armory.mind.FlightLaw;
import com.miophas.singularity_iteration.common.armory.mind.Flier;
import com.miophas.singularity_iteration.common.armory.mind.Kit;
import com.miophas.singularity_iteration.common.armory.mind.Tow;
import com.miophas.singularity_iteration.common.armory.mind.Trait;
import com.miophas.singularity_iteration.common.armory.mind.V3;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.suit.ManeuverMode;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;

/** How a Wingman flies (0.1.11.422, out of WingmanEntity): the steer to a point by way of the navigator, the flight beside its owner, the thruster boost and skate, and the jump back when it is left behind. */
public final class WingmanHelm {
    private final WingmanEntity self;

    /** 0.1.11.445: the blocks as its body meets them, and the flight through them ({@link Flier}). */
    final WingmanGround land;
    final Flier flier = new Flier(WingmanSquad.BUDGET);

    WingmanHelm(WingmanEntity self) {
        this.self = self;
        land = new WingmanGround(self);
        strafeSign = (self.getId() & 1) == 0 ? 1 : -1;
    }

    static final double CRUISE = Escort.CRUISE, COMBAT = 1.15;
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

    // ---- the flight itself (0.1.11.445)

    /** What the body can do when it is to fly at {@code speed}: in a fight what its suit gives ({@link WingmanKit}), else that speed. */
    private FlightLaw.Limits limits(double speed) {
        Kit k = self.work.kit();
        boolean fight = speed >= COMBAT && self.target != null && !self.upkeep.speedStarved;
        return new FlightLaw.Limits(fight ? speed / COMBAT * k.top() : speed * self.frame.parts().top(), k.thrust(), k.brake(), k.side());
    }

    /** 0.1.11.450: to one that falls, with all it has ({@link Tow#rush}); {@code there}: where that is, for the way round what is between them. */
    void rush(FlightLaw.Goal goal, Vec3 there, ServerPlayer player) { drive(goal, Tow.rush(own()), there, player); }

    /** What it can give for a few seconds. */
    FlightLaw.Limits rushing() { return Tow.rush(own()); }

    /** 0.1.11.450: with another suit on its line ({@link Tow#limits}). */
    void tow(FlightLaw.Goal goal, Vec3 there, ServerPlayer player) { drive(goal, Tow.limits(own()), there, player); }

    private FlightLaw.Limits own() {
        Kit k = self.work.kit();
        return new FlightLaw.Limits(k.top(), k.thrust(), k.brake(), k.side());
    }

    private void drive(FlightLaw.Goal goal, FlightLaw.Limits l, Vec3 there, ServerPlayer player) {
        Vec3 aim = self.nav.aim(there);
        if (aim != there) goal = FlightLaw.Goal.through(WingmanGround.v3(aim));
        lead = WingmanGround.vec(goal.at()).subtract(self.position());
        fly(flier.go(land, feet(), vel(), goal, l, others(), WingmanTactics.upCost(self), self.level().getGameTime()), COMBAT, player);
    }

    private List<WingmanEntity> near = List.of();
    private int nearAt = -10;

    /** Who flies or walks here: every Wingman gives way by half, the players do not have to. */
    private List<Deconflict.Other> others() {
        if (self.tickCount - nearAt >= 2 || self.tickCount < nearAt) {
            nearAt = self.tickCount;
            near = self.level().getEntitiesOfClass(WingmanEntity.class, self.getBoundingBox().inflate(8), w -> w != self);
        }
        List<Deconflict.Other> out = new ArrayList<>(near.size() + 1);
        for (WingmanEntity w : near) if (!w.isRemoved() && w.state() != WingmanEntity.DOWNED) out.add(new Deconflict.Other(WingmanGround.v3(w.position()), WingmanGround.v3(w.getDeltaMovement()), Flier.RADIUS, 0.5));
        if (!self.swap.running() && !self.special.rescuing()) for (Player p : self.level().players()) {
            if (p.isSpectator() || p.distanceToSqr(self) > 8 * 8) continue;
            out.add(new Deconflict.Other(WingmanGround.v3(p.position()), p.getUUID().equals(self.owner()) ? WingmanGround.v3(self.formation.ownerVelocity) : WingmanSquad.moves(p), Flier.OWNER_RADIUS, 1));
        }
        return out;
    }

    /** Flies {@code v} in this tick. {@code paid}: the speed up to which the upkeep pays for it. */
    private void fly(V3 v, double paid, @Nullable ServerPlayer player) {
        Vec3 d = WingmanGround.vec(v);
        // no way on and a wall in front: up along it, where there is room (0.1.11.221, G1)
        if (flier.avoid.blocked() && self.horizontalCollision) {
            WingmanSpace.Room here = WingmanSpace.of(self);
            Vec3 flat = new Vec3(d.x, 0, d.z);
            boolean climb = !here.kind().confined() ? here.headroom() > 1.0
                : flat.lengthSqr() > 1.0E-4 && self.level().noCollision(self, self.getBoundingBox().move(0, 1.1, 0))
                    && self.level().noCollision(self, self.getBoundingBox().move(flat.normalize().scale(0.6)).move(0, 1.1, 0));
            if (climb) { d = d.add(0, 0.3, 0); WingmanNavDebug.record(self, WingmanNavDebug.Probe.WALL_CLIMB); }
        } else WingmanNavDebug.record(self, flier.avoid.blocked() ? WingmanNavDebug.Probe.BLOCKED
            : flier.avoid.rounding(self.level().getGameTime()) ? WingmanNavDebug.Probe.SLIDE : WingmanNavDebug.Probe.CLEAR);
        if (d.y > 0) {
            double limit = WingmanSpace.upLimit(WingmanSpace.headroom(self.level(), self));   // never into the ceiling
            if (d.y > limit) d = new Vec3(d.x, limit, d.z);
        }
        self.setDeltaMovement(d);
        double speed = d.length();
        if (paid > 0 && speed > paid && WingmanConfig.upkeepEuPerSecond() > 0) self.upkeep.speedDue += WingmanFlight.speedCost(speed, paid) * WingmanConfig.speedCostFactor();
        self.gaze.faceFlight(d, lead, player);
    }

    /** The velocity it steers for in this tick, before what is in the way (0.1.11.445): where its head looks ({@link WingmanGaze#faceFlight}). */
    private Vec3 lead = Vec3.ZERO;

    private V3 feet() { return WingmanGround.v3(self.position()); }
    private V3 vel() { return WingmanGround.v3(self.getDeltaMovement()); }

    /** At full speed through {@code at}, without a stop there. */
    void pass(Vec3 at, ServerPlayer player) {
        if (self.ground()) { steer(at, COMBAT * 1.3, player); return; }
        FlightLaw.Limits l = limits(COMBAT).top(self.upkeep.speedStarved ? COMBAT : self.work.kit().top());
        lead = at.subtract(self.position());
        fly(flier.go(land, feet(), vel(), FlightLaw.Goal.through(WingmanGround.v3(at)), l, others(), WingmanTactics.upCost(self), self.level().getGameTime()), COMBAT, player);
    }

    /** The moment as the choice of a way to go at {@code enemy} needs it. */
    private Approach.Moment moment(LivingEntity enemy, ServerPlayer player) {
        WingmanSquad s = WingmanSquad.of(player);
        Contact c = s.mind.picture.get(enemy.getId());
        Contact.Sight t = c != null ? c.sight() : WingmanSquad.sight(enemy, player, s.call());
        WingmanSpace.Room room = WingmanSpace.of(self);
        if (self.tickCount - skyAt >= 5 || self.tickCount < skyAt) { skyAt = self.tickCount; sky = land.above(feet(), 8); }
        Trait own = self.work.trait();
        WingmanRole role = self.duty.role();
        // the vanguard goes straight at it, a flanker sees to its back
        if (role == WingmanRole.VANGUARD) own = new Trait(own.boldness() + 0.4, own.loyalty(), own.patience(), own.guile() - 0.3, own.verve());
        if (role == WingmanRole.FLANKER) own = new Trait(own.boldness(), own.loyalty(), own.patience(), own.guile() + 0.3, own.verve());
        return new Approach.Moment(self.work.kit(), own, self.distanceTo(enemy), sky, room.kind() == WingmanSpace.Kind.TUNNEL, self.ground(), t.is(Contact.Sight.FLIES),
            t.is(Contact.Sight.BOSS), enemy.getBbWidth() > WingmanAttackSlots.BIG_WIDTH, c == null ? 0.5 : c.lull(s.now()), t.prey() == self.getId(),
            t.is(Contact.Sight.FUSED) || WingmanAttackSlots.urgent(enemy, player), t.hurt(), self.getHealth() / Math.max(1, self.getMaxHealth()),
            Math.max(0, s.mind.squad().size() - 1), self.work.charge());
    }

    private double sky;
    private int skyAt = -10;

    /** The straight way to {@code goal} is free (else it goes by a way found, {@link #steer}). */
    boolean straight(Vec3 goal) { return self.nav.aim(goal) == goal; }

    /** One tick of closing in on {@code enemy} in flight, to {@code gap} blocks between the middles; {@code ready}: it could strike now. */
    Flier.Leg close(LivingEntity enemy, double gap, boolean ready, ServerPlayer player) {
        Flier.Foe foe = new Flier.Foe(enemy.getId(), WingmanGround.v3(enemy.position()), WingmanSquad.moves(enemy), WingmanGround.v3(enemy.getViewVector(1)), enemy.getBbWidth(), enemy.getBbHeight());
        Flier.Leg leg = flier.close(land, feet(), vel(), foe, gap, ready, moment(enemy, player), limits(COMBAT), others(), WingmanGround.v3(player.position()),
            WingmanTactics.upCost(self), self.level().getGameTime());
        fly(leg.vel(), COMBAT, player);
        return leg;
    }

    /** The blow of a run at {@code enemy} is done: on past it, out and round. */
    void past(LivingEntity enemy) { flier.past(land, feet(), vel(), WingmanGround.v3(enemy.position()), limits(COMBAT), self.level().getGameTime()); }

    /** One tick of a shooter in flight ({@link Flier#shoot}); {@code blocked}: it could not shoot from where it is. */
    void shoot(LivingEntity enemy, Firing.Scene scene, boolean blocked, ServerPlayer player) {
        FlightLaw.Limits l = limits(COMBAT);
        Flier.Leg leg = flier.shoot(land, feet(), vel(), enemy.getId(), scene, moment(enemy, player), l, others(), blocked, WingmanTactics.upCost(self), self.level().getGameTime());
        V3 spot = flier.spot();
        // the place it wants is round a corner: by the way found
        if (leg.way() == Approach.Way.STAND && spot != null && spot.dist(feet()) > 1.5) {
            Vec3 to = WingmanGround.vec(spot);
            if (!straight(to)) { steer(to, COMBAT, player); return; }
        }
        fly(leg.vel(), COMBAT, player);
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
        Vec3 carry = self.upkeep.speedStarved ? Vec3.ZERO : self.formation.pace(post);
        double ownerSpeed = self.upkeep.speedStarved ? 0 : self.formation.ownerAirborne ? self.formation.ownerVelocity.length() : carry.length();
        boolean specialAir = self.formation.ownerAirborne && ManeuverMode.isArmed(player);
        boolean inWake = specialAir && ManeuverMode.inPhaseWake(player);
        Kit k = self.work.kit();
        double speed = self.getDeltaMovement().length();
        FlightLaw.Limits l = specialAir ? WingmanFlight.slipstream(ownerSpeed, speed, k.brake(), k.side(), inWake) : Escort.limits(ownerSpeed, speed, k.brake(), k.side());
        double dist = post.distanceTo(self.position());
        // 0.1.11.222 (G2): a place behind a wall or round a corner is flown to along a path (at the escort speed limit)
        Vec3 aim = self.nav.aim(post);
        if (aim != post) {
            steerTo(aim, l.top(), player, self.nav.remaining(post));
            trackStuck(dist, player);
            return;
        }
        V3 want = FlightLaw.want(feet(), vel(), FlightLaw.Goal.with(WingmanGround.v3(post), WingmanGround.v3(carry)), l);
        lead = WingmanGround.vec(want);
        V3 v = flier.fly(land, feet(), vel(), want, l, dist + ownerSpeed * 4 + 0.3, others(), WingmanTactics.upCost(self), self.level().getGameTime());
        fly(v, 0, player);
        if (WingmanConfig.upkeepEuPerSecond() > 0) self.upkeep.speedDue += WingmanFlight.wakeSpeedCost(self.getDeltaMovement().length(), CRUISE, inWake) * WingmanConfig.speedCostFactor();
        trackStuck(dist, player);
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
                if (self.target != null && self.duty.order != WingmanOrder.FOCUS) { self.work.giveUp(self.target); self.target = null; }
                else if (self.special.pilot == null && !self.duty.withdrawing()) self.duty.noWay();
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
     * the path when {@code goal} is a waypoint (the Wingman slows for the corners ahead and the end of the path), or -1.
     */
    void steerTo(Vec3 goal, double speed, @Nullable ServerPlayer player, double left) {
        if (self.ground()) { self.footing.steerOnFoot(goal, speed, player, left); return; }   // 0.1.11.226 (G3)
        V3 at = WingmanGround.v3(goal), feet = feet(), vel = vel();
        double dist = at.dist(feet);
        FlightLaw.Limits l = limits(speed);
        V3 want;
        if (left >= 0 && self.nav.path() != null) {
            // along the way found: as fast as its corners allow
            List<Vec3> path = self.nav.path();
            List<V3> next = new ArrayList<>();
            for (int i = Math.max(0, self.nav.index()); i < path.size() && next.size() < 10; i++) next.add(WingmanGround.v3(path.get(i)));
            double v = next.isEmpty() ? l.top() * 0.5 : FlightLaw.along(next, 0, feet, l, 0.45, false);
            want = at.sub(feet).unit().mul(Math.max(0.14, v));
        } else want = FlightLaw.want(feet, vel, FlightLaw.Goal.stop(at), l);
        lead = WingmanGround.vec(want);
        fly(flier.fly(land, feet, vel, want, l, dist + 0.3, others(), WingmanTactics.upCost(self), self.level().getGameTime()), self.target != null ? COMBAT : 0, player);
    }

    /**
     * 0.1.9.1 thruster boost: an impulse along {@code dir} (flattened, a little upwards), with a
     * flare on the clients and a short burst sound. Has a cooldown.
     */
    void boost(Vec3 dir) {
        if (boostCooldown > 0) return;
        if (self.ground() && self.onGround()) { burst(dir); return; }
        Vec3 flat = new Vec3(dir.x, 0, dir.z);
        if (flat.lengthSqr() < 1.0E-4) flat = new Vec3(strafeSign, 0, 0);
        // 0.1.11.221 (G1): the upward kick only as far as the room above allows (it hit the ceiling in a cave)
        WingmanSpace.Room here = WingmanSpace.of(self);
        double up = here.kind().confined() ? Math.min(0.38, Math.max(0, here.headroom() - 0.5) * 0.3) : 0.38;
        burst(WingmanTactics.avoid(self, flat.normalize().scale(1.1).add(0, up, 0)));
    }

    /** One kick of the thrusters: {@code impulse} on top of a third of its speed; on foot a skate that way (0.1.11.226, G3). */
    void burst(Vec3 impulse) {
        if (self.ground() && self.onGround()) { groundSkate(impulse, 0.9, 6); return; }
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
        world.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + self.getBbHeight() * 0.5, at.z, 24, 0.12, 0.55, 0.12, 0.35);   // 0.1.11.434: no white plate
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
        // 0.1.11.450: not out of its bay (it was gone from the hall while the doors opened for it), nor with another on its line; and one that has just left comes flying
        if (self.passage.running() || self.tow.carries()) return false;
        long now = self.level().getGameTime();
        boolean frozen = lastTickedAt != Long.MIN_VALUE && now - lastTickedAt > LEFT_BEHIND_TICKS;
        if (!frozen && !farOff(player)) return false;
        catchUp(player);
        lastTickedAt = now;
        return true;
    }

    /** 0.1.11.450: ticks a Wingman that took off from its Armory may take for the way to its owner before it jumps. */
    static final int INBOUND = 260;
    private int inboundUntil = Integer.MIN_VALUE;

    /** It has taken off from its Armory: it flies all the way (up to 128 blocks; from 96 on it jumped the moment it was out). */
    void inbound() { inboundUntil = self.tickCount + INBOUND; }

    /** Too far from its owner to fly after them. */
    boolean farOff(ServerPlayer player) {
        double most = self.tickCount < inboundUntil ? WingmanService.LAUNCH_RANGE + 24 : CATCH_UP;
        return self.distanceToSqr(player) > most * most;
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
