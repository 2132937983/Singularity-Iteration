// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.armory.mind.Approach;
import com.miophas.singularity_iteration.common.armory.mind.Flier;
import com.miophas.singularity_iteration.core.runtime.state.Cooldown;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_nanosaber;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.monster.Creeper;

/** A Wingman's melee (0.1.11.422, out of WingmanEntity): the approach, strikes with a wind-up, the dive slam, the weight of a hit, and the peel-off after it. */
public final class WingmanMelee {
    private final WingmanEntity self;

    WingmanMelee(WingmanEntity self) { this.self = self; }

    private int retreatTicks;

    /** Melee: close in on the predicted position, strike, then peel off sideways and come back. */
    void engageMelee(LivingEntity enemy, ServerPlayer player) {
        self.show(WingmanEntity.DATA_AIM, (byte) 0);   // 0.1.11.303: no aim laser in melee (a ranged Wingman out of charge)
        // Emergency evade: thruster-boost clear of a fusing Creeper within 4.5 blocks
        var fusing = self.helm.boostCooldown == 0 ? WingmanTactics.fusingCreeper(self, 4.5) : null;   // 0.1.11.320: no scan while the boost cools
        if (fusing != null && !throwsOff(fusing, enemy, player)) {
            self.helm.boost(self.position().subtract(fusing.position()));
            retreatTicks = 12;
            hitPause = 0;
            return;
        }
        // 0.1.11.302: the hit-stop of the last blow: the Wingman holds still in the air (its clients freeze its pose)
        if (freeze > 0) {
            freeze--;
            self.setDeltaMovement(Vec3.ZERO);
            if (freeze == 0 && flown != null) self.setDeltaMovement(flown);   // 0.1.11.445: a run goes on where it was
            if (freeze == 0) flown = null;
            return;
        }
        Vec3 aim = enemy.position().add(0, enemy.getBbHeight() * 0.5, 0);
        self.gaze.faceSmooth(enemy.getEyePosition(), 35);
        // 0.1.11.229 (AN1 part 2): a strike winds up, then lands on its impact tick; a dive slam falls on the target
        // 0.1.11.308 (audit C17): a wind-up begun on another target (the target changed later in a tick) is dropped
        if (strike != WingmanStrikes.Action.NONE && strikeOn != enemy) strike = WingmanStrikes.Action.NONE;
        // 0.1.11.431: its turn in the relay goes before all else
        WingmanRelay.joins(self, enemy);   // 0.1.11.432
        WingmanRelay.Pass pass = WingmanRelay.mine(self, enemy);
        if (pass != null) { tickPass(pass, enemy, player); return; }
        if (strike != WingmanStrikes.Action.NONE) { tickStrike(enemy, player); return; }
        if (slamPhase > 0) { tickSlam(enemy, player); return; }
        // 0.1.11.46 (M2): after a hit the Wingman stays a moment (the follow-through of the cut), then boosts away
        if (hitPause > 0) {
            self.setDeltaMovement(self.getDeltaMovement().scale(0.45));
            if (--hitPause == 0) self.helm.boost(self.position().subtract(enemy.position()).add(self.helm.sideOf(enemy).scale(0.8)));
            return;
        }
        if (retreatTicks > 0) {                                   // peel off: sideways and up, then return
            retreatTicks--;
            Vec3 side = self.helm.sideOf(enemy).scale(3.2).add(0, self.ground() ? 0 : self.helm.riseAt(aim, 1.6), 0);   // 0.1.11.221: not into the ceiling; 0.1.11.226: along the floor on foot
            // 0.1.11.317 (T7): not always the same way off: now and then straight back and high, or aside and low under it
            if (!self.ground() && retreatStyle == RETREAT_BACK) {
                Vec3 away = self.position().subtract(enemy.position()).multiply(1, 0, 1);
                if (away.lengthSqr() > 1.0E-4) side = away.normalize().scale(3.0).add(0, self.helm.riseAt(aim, 2.4), 0);
            } else if (!self.ground() && retreatStyle == RETREAT_UNDER && WingmanSpace.floorGap(self.level(), self.position()) > 1.6) {
                side = self.helm.sideOf(enemy).scale(2.6).add(0, -0.8, 0);
            }
            self.helm.steer(aim.add(side), WingmanHelm.COMBAT, player);
            return;
        }
        // 0.1.9.1: come in from the flank / behind the target's back while far, straight in the last blocks (in flight: closeIn)
        Vec3 approach = aim.add(enemy.getDeltaMovement().scale(4));
        double far = Math.sqrt(self.distanceToSqr(enemy));
        // 0.1.11.316 (N2): the flank offset fades out between FLANK_FAR and FLANK_NEAR blocks (it was dropped at once at 4.5,
        // a kink in the course, and a target at that distance made the goal jump every tick)
        double flank = self.ground() ? Mth.clamp((far - FLANK_NEAR) / (FLANK_FAR - FLANK_NEAR), 0, 1) : 0;
        if (flank > 0) {
            Vec3 look = enemy.getViewVector(1.0F);
            if (self.duty.role == WingmanRole.VANGUARD) {
                // 0.1.11.305 (A2): the vanguard goes at it head on, from the owner's side
                Vec3 front = player.position().subtract(enemy.position()).multiply(1, 0, 1);
                if (front.lengthSqr() > 1.0E-4) approach = approach.add(front.normalize().scale(1.5 * flank));
            } else {
                // a flanker swings wide round to the back
                double back = self.duty.role == WingmanRole.FLANKER ? 3.0 : 1.5;
                approach = approach.add(new Vec3(-look.x, 0, -look.z).scale(back * flank)).add(self.helm.sideOf(enemy).scale(1.5 * flank));
            }
        }
        // 0.1.11.316 (N2): not the target's middle but a stand-off point in reach on this side of it: the Wingman stopped
        // short of nothing and flew through the mob's body before it turned back
        Vec3 reach = standOff(approach, enemy);
        approach = WingmanRelay.aside(reach, enemy, player);   // 0.1.11.431: out of the owner's line of sight
        armElectric();                                          // 0.1.10.4: switch the nanosaber on
        // 0.1.11.425: no strike slot on this mob: keep the waiting place in its ring
        if (!self.slots.mayStrike(enemy, player) | WingmanRelay.running(enemy)) { self.slots.hold(enemy, player); return; }
        double d = self.distanceTo(enemy);
        Approach.Way way = self.helm.flier.approach.way();
        // 0.1.11.229: a dive slam from above in open air, a dash stab from a few blocks off
        if (!self.ground() && way != Approach.Way.RUN && way != Approach.Way.FLANK && slamCooldown == 0 && self.combat.attackCooldown == 0 && d < SLAM_FROM && self.footing.standsOnFloor(enemy) && !WingmanSpace.of(self).kind().confined()
            && !WingmanRelay.opens(self, enemy) && squadSlamReady(player)) {   // 0.1.11.431: a relay first
            slamPhase = 1;
            slamTicks = 0;
            self.act(WingmanStrikes.Action.SLAM_RISE);   // 0.1.11.302: the clients ring the target
            // 0.1.11.317 (T4): a bell for the warning (it was the lock chirp, pitched up: a danger cue sounded like a routine lock)
            self.level().playSound(null, enemy.getX(), enemy.getY(), enemy.getZ(), SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 0.45F, 1.7F);
            tickSlam(enemy, player);
            return;
        }
        if (dashCooldown == 0 && way != Approach.Way.RUN && self.combat.attackCooldown == 0 && d > DASH_MIN && d < DASH_MAX && !spoiled(enemy, WingmanStrikes.Action.DASH.impact) && self.hasLineOfSight(enemy)
            && (!self.ground() || WingmanSpace.safeLine(self.level(), self, standOff(aim, enemy)))) {   // 0.1.11.426: on foot not across lava or fire
            self.helm.boostCooldown = 0;
            self.helm.boost(enemy.position().subtract(self.position()));
            Vec3 dash = dashSpeed(standOff(aim.add(enemy.getDeltaMovement().scale(WingmanStrikes.Action.DASH.impact)), enemy));
            self.setDeltaMovement(self.ground() ? new Vec3(dash.x, self.getDeltaMovement().y, dash.z) : dash);
            self.helm.skateTicks = 0;   // on foot the boost is a skate that only a blade's fight plays: here the dash itself moves it
            dashCooldown = DASH_COOLDOWN;
            strikeOn = enemy;
            startStrike(WingmanStrikes.Action.DASH);
            return;
        }
        if (self.ground() || approach != reach || !self.helm.straight(approach)) self.helm.steer(approach, WingmanHelm.COMBAT, player);
        else if (closeIn(enemy, player)) return;
        if (self.combat.attackCooldown == 0 && self.isWithinMeleeAttackRange(enemy) && !spoiled(enemy, WingmanStrikes.Action.MELEE_1.impact)) {
            strikeOn = enemy;
            startStrike(pickStrike(enemy, player));
        }
    }

    /** 0.1.11.445: it strikes in passing, at full speed, and flies on ({@link Approach.Way#RUN}); its velocity while the hit-stop of such a blow holds it. */
    private boolean running;
    @Nullable private Vec3 flown;

    /** The blocks between the middles from which a blow reaches {@code enemy}. */
    private double gap(LivingEntity enemy) { return (enemy.getBbWidth() + self.getBbWidth()) / 2 + 0.5; }

    /** One tick of closing in, in flight: straight, round to its back, from above or past it at full speed. True when that is all for this tick. */
    private boolean closeIn(LivingEntity enemy, ServerPlayer player) {
        Flier.Leg leg = self.helm.close(enemy, gap(enemy), self.combat.attackCooldown <= 2, player);
        if (leg.way() != Approach.Way.RUN) return false;
        int lead = WingmanStrikes.Action.DASH.impact;
        if (leg.out() || self.combat.attackCooldown > 0 || leg.contact() > lead || spoiled(enemy, lead) || !self.hasLineOfSight(enemy)) return true;
        running = true;
        strikeOn = enemy;
        startStrike(WingmanStrikes.Action.DASH);
        return true;
    }

    /** 0.1.11.426: the fastest dash stab, blocks per tick. */
    static final double DASH_SPEED = 1.5;

    /**
     * 0.1.11.426: the velocity of a dash stab that brings the Wingman to {@code to} on the tick the blow lands. The thruster
     * boost pushes along the ground and a little up, so a dash begun above the target (where a peel-off ends) flew over it, and on foot it did not speed up at all.
     */
    private Vec3 dashSpeed(Vec3 to) {
        Vec3 v = to.subtract(self.position()).scale(1.0 / WingmanStrikes.Action.DASH.impact);
        if (v.lengthSqr() > DASH_SPEED * DASH_SPEED) v = v.normalize().scale(DASH_SPEED);
        return WingmanTactics.avoid(self, v);
    }

    /** 0.1.11.316 (N2): blocks from the target where the flank offset is whole, and where it is gone. */
    static final double FLANK_FAR = 6.0, FLANK_NEAR = 2.5;

    /**
     * 0.1.11.316 (N2): the place in melee reach of {@code enemy} on the line from this Wingman to {@code point} (the target's
     * aim point with its lead and the flank offset): the two bodies' half widths and half a block apart, horizontally.
     */
    private Vec3 standOff(Vec3 point, LivingEntity enemy) {
        Vec3 from = self.position().subtract(point);
        Vec3 flat = new Vec3(from.x, 0, from.z);
        double gap = gap(enemy);
        if (flat.lengthSqr() < 1.0E-4) return point;
        double d = flat.length();
        if (d <= gap) return new Vec3(self.getX(), point.y, self.getZ());   // in reach already: hold there
        return point.add(flat.scale(gap / d));
    }

    // ---- 0.1.11.317 (Wingman review 3, batch 2: noise and rhythm)

    /** Ticks between two dive slams of one squad (with four Wingmen one came every second or so and the warning meant nothing). */
    static final int SQUAD_SLAM_GAP = 60;
    /** Ticks in which a second Wingman of the squad drops the body layer of its hit sound. */
    static final int SQUAD_THUD_GAP = 2;
    private static final Cooldown SQUAD_SLAM = new Cooldown(SQUAD_SLAM_GAP);
    private static final Cooldown SQUAD_THUD = new Cooldown(SQUAD_THUD_GAP);

    /** True when the squad of {@code player} may start a dive slam now; takes the turn. */
    private boolean squadSlamReady(ServerPlayer player) { return SQUAD_SLAM.take(player, self.level().getGameTime()); }

    /** True when this Wingman's hit may sound its body layer (no squadmate's in the last {@link #SQUAD_THUD_GAP} ticks). */
    private boolean squadThud() {
        ServerPlayer player = self.ownerPlayer();
        return player == null || SQUAD_THUD.take(player, self.level().getGameTime());
    }

    /** The voice of this Wingman: a fixed pitch factor by its place in the squad, so four Wingmen do not sound as one. */
    float voice() { return 0.94F + Math.floorMod(self.slot, 4) * 0.04F; }

    /** Ways to peel off after a finisher: aside and up, back and high (a flip), aside and low (under). */
    static final int RETREAT_ASIDE = 0, RETREAT_BACK = 1, RETREAT_UNDER = 2;
    private int retreatStyle;

    // ---- strikes with a wind-up (0.1.11.229, Wingman motion, AN1 part 2)

    /** Chance of a flourish after a kill with no next target; blocks of a dash stab; blocks for a slam; cooldowns. */
    static final float FLOURISH_CHANCE = 0.35F, KICK_CHANCE = 0.25F;
    /** 0.1.11.317 (T7): chance the first or second cut on a reeling mob is the cleave instead; ticks a cut of the combo may wait more. */
    static final float CLEAVE_CHANCE = 0.4F;
    static final int COMBO_JITTER = 4;
    static final double DASH_MIN = 3.2, DASH_MAX = 6.5, SLAM_FROM = 6.0, SLAM_HEIGHT = 4.0, SLAM_RADIUS = 3.0;
    static final int DASH_COOLDOWN = 60, KICK_COOLDOWN = 60, SLAM_COOLDOWN = 100, SLAM_SETUP_TICKS = 30;
    WingmanStrikes.Action strike = WingmanStrikes.Action.NONE;
    int strikeTicks, comboStep, lastStrikeAt = -1000, dashCooldown, kickCooldown, slamCooldown, slamPhase, slamTicks;
    @Nullable private Vec3 shoveFrom;
    /** 0.1.11.308 (audit C17): the mob the strike in progress was begun on. */
    @Nullable private LivingEntity strikeOn;
    /** 0.1.11.307 (audit C9): ticks between two shoves of the vanguard. */
    static final int SHOVE_GAP = 40;
    private int lastShoveAt = -SHOVE_GAP;

    /**
     * 0.1.11.307 (audit C8): this Wingman goes in to throw the fusing creeper off its owner instead of fleeing it (it fled, and
     * came back after the blast): when the creeper is its target and within 4 blocks of the owner.
     */
    static boolean throwsOff(Creeper fusing, LivingEntity enemy, ServerPlayer player) {
        return fusing == enemy && fusing.distanceTo(player) < 4;
    }

    /**
     * The next strike: a heavy weapon swings its overhead blow; an escort shoves a mob off its owner; on foot now and then a
     * kick (never a creeper); otherwise the three-hit combo, started over after a pause of {@link WingmanStrikes#COMBO_GAP}.
     */
    private WingmanStrikes.Action pickStrike(LivingEntity enemy, ServerPlayer player) {
        // 0.1.11.307 (audit C8): the fusing creeper by the owner is shoved off the owner, whatever the weapon
        if (enemy instanceof Creeper c && throwsOff(c, enemy, player)) {
            shoveFrom = player.position();
            return WingmanStrikes.Action.SHOVE;
        }
        if (WingmanCombat.heftOf(self.getMainHandItem()) == WingmanCombat.Heft.HEAVY) return WingmanStrikes.Action.HEAVY;
        boolean near = enemy.distanceTo(player) < 3.5;
        // 0.1.11.307 (audit C9): the vanguard shoves only a mob that goes for the owner, and at most every SHOVE_GAP ticks
        // (it shoved nearly every mob it was meant to cut down, so it never chained a combo)
        boolean vanguard = self.duty.role == WingmanRole.VANGUARD && enemy instanceof Mob m && m.getTarget() == player
            && self.tickCount - lastShoveAt >= SHOVE_GAP;
        if (near && (self.mode() == WingmanMode.CLOSE || self.duty.role == WingmanRole.GUARD || vanguard)) {
            shoveFrom = player.position();
            lastShoveAt = self.tickCount;
            return WingmanStrikes.Action.SHOVE;
        }
        if (self.ground() && self.onGround() && enemy.onGround() && kickCooldown == 0 && !(enemy instanceof Creeper)
            && self.getRandom().nextFloat() < KICK_CHANCE) {
            kickCooldown = KICK_COOLDOWN;
            return WingmanStrikes.Action.KICK;
        }
        if (self.tickCount - lastStrikeAt > WingmanStrikes.COMBO_GAP) comboStep = 0;
        // 0.1.11.431: a strong mob is sent up for the next Wingman, whenever somebody can go on
        if (WingmanRelay.opens(self, enemy)) {
            comboStep = 0;
            return WingmanStrikes.Action.UPPER;
        }
        // 0.1.11.317 (T7): a reeling mob is now and then cleft at once (the combo always ran cut, cut, cleave)
        if (Math.floorMod(comboStep, 3) != 2 && WingmanImpact.staggered(enemy) && self.getRandom().nextFloat() < CLEAVE_CHANCE) {
            comboStep = 3;
            return WingmanStrikes.Action.MELEE_3;
        }
        return WingmanStrikes.combo(comboStep++);
    }

    // ---- 0.1.11.431: a pass of the relay

    /** Nothing keeps it from taking a pass. */
    boolean free() { return strike == WingmanStrikes.Action.NONE && slamPhase == 0 && freeze == 0; }

    void takePass() { hitPause = retreatTicks = 0; }

    /** 0.1.11.432: its strike when its turn comes at a boss: a thrust, then a cut, then the combo's end. */
    WingmanStrikes.Action turn() {
        if (WingmanCombat.heftOf(self.getMainHandItem()) == WingmanCombat.Heft.HEAVY) return WingmanStrikes.Action.HEAVY;
        return switch (Math.floorMod(comboStep++, 3)) {
            case 0 -> WingmanStrikes.Action.DASH;
            case 1 -> WingmanStrikes.Action.MELEE_2;
            default -> WingmanStrikes.Action.MELEE_3;
        };
    }

    /** 0.1.11.432: its hardest strike. */
    WingmanStrikes.Action hardest() { return WingmanCombat.heftOf(self.getMainHandItem()) == WingmanCombat.Heft.HEAVY ? WingmanStrikes.Action.HEAVY : WingmanStrikes.Action.MELEE_3; }

    /** It flies to where the mob will be when the blow is due, and winds up on the way. */
    private void tickPass(WingmanRelay.Pass pass, LivingEntity enemy, ServerPlayer player) {
        int left = (int) Math.max(1, pass.at() - self.level().getGameTime());
        Vec3 body = WingmanThrow.ahead(enemy, left), off = self.position().subtract(body).multiply(1, 0, 1);
        off = off.lengthSqr() < 1.0E-4 ? self.helm.sideOf(enemy) : off.normalize();
        Vec3 to = WingmanRelay.aside(body.add(off.scale((enemy.getBbWidth() + self.getBbWidth()) / 2 + 0.5)), enemy, player).add(0, WingmanImpact.unshaken(enemy) ? enemy.getBbHeight() * 0.35 : pass.last() ? 0.6 : 0, 0);
        Vec3 v = to.subtract(self.position()).scale(1.0 / left);
        if (v.lengthSqr() > PASS_SPEED * PASS_SPEED) v = v.normalize().scale(PASS_SPEED);
        self.setDeltaMovement(WingmanTactics.avoid(self, v));
        if (strike != WingmanStrikes.Action.NONE) tickStrike(enemy, player);
        else if (pass.at() - self.level().getGameTime() <= pass.action().impact) {
            strikeOn = enemy;
            startStrike(pass.action());
        }
    }

    private static final double PASS_SPEED = 1.6;

    private void startStrike(WingmanStrikes.Action a) {
        strike = a;
        strikeTicks = 0;
        lastStrikeAt = self.tickCount;
        self.act(a);
        windUpSound(a);
        double speed = Math.max(0.5, self.getAttributeValue(Attributes.ATTACK_SPEED));
        self.combat.attackCooldown = Math.max(a.impact + 2, Mth.ceil(20.0 / speed * self.frame.parts().slow()));   // the hits per second of the weapon stay
        // 0.1.11.317 (T7): the first two cuts of the combo do not keep a metronome beat
        if (a == WingmanStrikes.Action.MELEE_1 || a == WingmanStrikes.Action.MELEE_2) self.combat.attackCooldown += self.getRandom().nextInt(COMBO_JITTER);
    }

    /**
     * 0.1.11.302 (Wingman combat batch 1): the wind-up is heard: a quick swish before a cut, kick or shove, a low rising
     * draw before a heavy blow (11 ticks of silence before). A dash has its boost.
     */
    private void windUpSound(WingmanStrikes.Action a) {
        switch (a) {
            case MELEE_1, MELEE_2, MELEE_3 -> self.level().playSound(null, self.getX(), self.getY() + 1.2, self.getZ(), SoundEvents.TRIDENT_THROW.value(),
                SoundSource.NEUTRAL, 0.3F, (1.55F + self.getRandom().nextFloat() * 0.2F) * voice());
            case UPPER -> self.level().playSound(null, self.getX(), self.getY() + 0.6, self.getZ(), SoundEvents.TRIDENT_THROW.value(), SoundSource.NEUTRAL, 0.4F, 0.95F * voice());
            case KICK, SHOVE -> self.level().playSound(null, self.getX(), self.getY() + 0.8, self.getZ(), SoundEvents.TRIDENT_THROW.value(), SoundSource.NEUTRAL,
                0.3F, 1.2F);
            case HEAVY -> self.level().playSound(null, self.getX(), self.getY() + 1.4, self.getZ(), SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.NEUTRAL,
                0.55F, 0.75F);
            default -> { }
        }
    }

    /** One tick of a strike: the wind-up holds the Wingman on the enemy (a dash keeps its speed); the blow lands on its impact tick. */
    private void tickStrike(LivingEntity enemy, ServerPlayer player) {
        WingmanStrikes.Action a = strike;
        WingmanRelay.Pass pass = WingmanRelay.mine(self, enemy);   // 0.1.11.431
        boolean relay = pass != null, run = running && a == WingmanStrikes.Action.DASH && !relay;
        if (run && strikeTicks + 1 < a.impact) self.helm.close(enemy, gap(enemy), true, player);   // it flies on at it while it draws back
        if (a != WingmanStrikes.Action.DASH && !relay) self.setDeltaMovement(follow(enemy));
        if (++strikeTicks < a.impact) return;
        if (relay) enemy.invulnerableTime = 0;   // a shot in between does not break it
        strike = WingmanStrikes.Action.NONE;
        running = false;
        boolean reach = self.isWithinMeleeAttackRange(enemy) || self.distanceTo(enemy) < (a == WingmanStrikes.Action.DASH ? 3.6 : 3.0);
        self.swing(InteractionHand.MAIN_HAND);
        boolean crit = self.getDeltaMovement().y < -CRIT_DIVE;
        boolean hit = reach && land(enemy, relay && pass.last() ? a.damage * WingmanRelay.LAST : a.damage);
        blowSound(enemy, hit, a == WingmanStrikes.Action.SHOVE);
        Vec3 from = a == WingmanStrikes.Action.SHOVE && shoveFrom != null ? shoveFrom : self.position();
        boolean thrown = hit && impact(enemy, a, crit, from);   // 0.1.11.430
        if (hit && !thrown && a.knockback > 0) {
            Vec3 away = enemy.position().subtract(from);
            enemy.knockback(a.knockback, -away.x, -away.z);
        }
        if (!hit) WingmanRelay.done(self, enemy);
        // a creeper is thrown away from the owner
        if (hit && !thrown && enemy instanceof Creeper) {
            Vec3 away = enemy.position().subtract(player.position());
            enemy.knockback(1.6, -away.x, -away.z);
        }
        // 0.1.9.1 hit and away, 0.1.11.229: after the combo's finisher (the first two cuts chain on); none when the target is down
        // 0.1.11.426: nor after a miss (a missed dash paused and flew off again): it closes in at once
        if (run) {
            self.helm.past(enemy);
            if (freeze > 0) flown = self.getDeltaMovement();
            hitPause = retreatTicks = 0;
            self.slots.roundDone();
        } else if (!enemy.isAlive() || !a.finisher || !hit) {
            if (a == WingmanStrikes.Action.DASH && !hit) self.setDeltaMovement(self.getDeltaMovement().scale(0.4));
            hitPause = 0;
            retreatTicks = 0;
        } else {
            hitPause = HIT_PAUSE;
            retreatTicks = 6;
            self.slots.roundDone();   // 0.1.11.425: the next Wingman of the ring goes in
            self.helm.flier.approach.done(self.level().getGameTime());   // 0.1.11.445: and it may come back another way
            self.helm.strafeSign = -self.helm.strafeSign;
            float r = self.getRandom().nextFloat();   // 0.1.11.317 (T7)
            retreatStyle = r < 0.55F ? RETREAT_ASIDE : r < 0.8F ? RETREAT_BACK : RETREAT_UNDER;
        }
    }

    /** 0.1.11.428: blocks a tick a Wingman goes after its target while it gathers a strike. */
    static final double FOLLOW = 0.35;

    /**
     * 0.1.11.428: the velocity while a strike gathers: it goes after a target that walks off (a blow gathers two ticks longer
     * than before, and would land on air), and otherwise comes to rest.
     */
    private Vec3 follow(LivingEntity enemy) {
        Vec3 rest = self.getDeltaMovement().scale(0.6), to = standOff(enemy.position().add(0, enemy.getBbHeight() * 0.5, 0), enemy).subtract(self.position());
        if (self.ground()) to = to.multiply(1, 0, 1);
        double d = to.length();
        if (d < 0.3 || self.ground() && !WingmanSpace.safeLine(self.level(), self, self.position().add(to))) return rest;
        Vec3 go = to.scale(Math.min(FOLLOW, d * 0.5) / d);
        return self.ground() ? new Vec3(go.x, rest.y, go.z) : WingmanTactics.avoid(self, go);
    }

    /** The blow of a strike with a damage factor (the finisher hits harder, a kick or a shove softer). One that reaches and does nothing tells the squad so. */
    private boolean land(LivingEntity enemy, double factor) {
        boolean open = !wasted(enemy, 0), hit = blow(enemy, factor);
        if (!hit && open) self.work.did(enemy, 0);
        return hit;
    }

    private boolean blow(LivingEntity enemy, double factor) {
        if (factor == 1.0) return self.doHurtTarget(enemy);
        var damage = self.getAttribute(Attributes.ATTACK_DAMAGE);
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(
            Singularity_Iteration.MOD_ID, "wingman_strike");
        if (damage != null) damage.addOrUpdateTransientModifier(new AttributeModifier(id, factor - 1,
            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        try {
            return self.doHurtTarget(enemy);
        } finally {
            if (damage != null) damage.removeModifier(id);
        }
    }

    /**
     * The dive slam (in open air only): up to {@link #SLAM_HEIGHT} blocks above the target, then a straight fall onto it; at the
     * bottom the blow (x1.5) and a ring of knockback on the hostiles within {@link #SLAM_RADIUS}. A setup that takes longer than
     * {@link #SLAM_SETUP_TICKS} is given up.
     */
    private void tickSlam(LivingEntity enemy, ServerPlayer player) {
        slamTicks++;
        if (slamPhase == 1) {
            Vec3 top = enemy.position().add(0, SLAM_HEIGHT, 0);
            if (slamTicks > SLAM_SETUP_TICKS || WingmanSpace.headroom(self.level(), self) < 1.0) { slamPhase = 0; slamCooldown = SLAM_COOLDOWN / 2; return; }
            if (top.distanceToSqr(self.position()) < 1.2 * 1.2 || self.getY() > enemy.getY() + SLAM_HEIGHT - 0.5 && horizontalDistanceTo(enemy) < 1.2) {
                slamPhase = 2;
                slamTicks = 0;
                self.act(WingmanStrikes.Action.SLAM_FALL);
                self.sound(SoundEvents.TRIDENT_RIPTIDE_3.value(), 0.8F, 0.65F);   // 0.1.11.302
            } else self.helm.steerTo(top, WingmanHelm.COMBAT * 1.2, player);
            return;
        }
        Vec3 to = enemy.position().subtract(self.position());
        self.setDeltaMovement(to.x * 0.3, -1.1, to.z * 0.3);
        self.gaze.faceSmooth(enemy.getEyePosition(), 45);
        if (!(self.onGround() || self.verticalCollision || self.getY() - enemy.getY() < 1.0 || slamTicks > 25)) return;
        slamPhase = 0;
        slamCooldown = SLAM_COOLDOWN;
        self.act(WingmanStrikes.Action.SLAM_IMPACT);
        self.swing(InteractionHand.MAIN_HAND);
        boolean crit = self.getDeltaMovement().y < -CRIT_DIVE;
        boolean hit = self.distanceTo(enemy) < 2.8 && land(enemy, WingmanStrikes.Action.SLAM_IMPACT.damage);
        blowSound(enemy, hit, false);
        boolean thrown = hit && impact(enemy, WingmanStrikes.Action.SLAM_IMPACT, crit, self.position());
        if (self.level() instanceof ServerLevel world) {
            self.sound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.0F, 0.9F);
            // 0.1.11.445: who stands about in peace, or behind a wall, does not fly
            for (LivingEntity e : WingmanSkills.foes(self, self.position(), SLAM_RADIUS)) {
                if (!(e instanceof Mob m)) continue;
                Vec3 away = m.position().subtract(self.position());
                if (m == enemy && thrown) continue;
                // 0.1.11.430: the ring lifts them off their feet, the nearer the higher
                double near = 1 - 0.4 * Math.min(1, away.horizontalDistance() / SLAM_RADIUS);
                if (WingmanThrow.ready(m)) WingmanThrow.launch(self, m, away.multiply(1, 0, 1).normalize().scale(0.36 * near).add(0, 0.46 * near, 0), WingmanStrikes.Action.SLAM_IMPACT.move.stop, 0);
                else m.knockback(WingmanStrikes.Action.SLAM_IMPACT.knockback, -away.x, -away.z);
                if (m != enemy) WingmanImpact.stagger(self, m, WingmanStrikes.SLAM_RING_STAGGER);   // 0.1.11.303 (A3)
            }
        }
        self.setDeltaMovement(Vec3.ZERO);
        hitPause = enemy.isAlive() ? HIT_PAUSE + 3 : 0;
        retreatTicks = enemy.isAlive() ? 8 : 0;
        self.slots.roundDone();   // 0.1.11.425
    }

    private double horizontalDistanceTo(Entity e) {
        double dx = e.getX() - self.getX(), dz = e.getZ() - self.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** 0.1.11.61 (Q0): a dive into the target (sinking faster than this, blocks per tick) is a critical hit. */
    static final double CRIT_DIVE = 0.25;

    /**
     * 0.1.11.61 (Q0, decision one A): the sound and the sparks of a melee strike. A hit: the strike (a sweep for a blade, a
     * low heavy blow for an axe or mace, a knock for the rest) under a deep thud, crit sparks and the crit sound in a dive,
     * the sweep mark for a blade; a miss: the whiff. Before, a Wingman struck in silence.
     */
    void meleeImpact(@Nullable LivingEntity enemy, boolean hit) { blowSound(enemy, hit, true); }

    // 0.1.11.434: the cuts of an owner who flies it

    private WingmanStrikes.Action pilotAct = WingmanStrikes.Action.NONE;

    /** Starts the next cut; the ticks until it lands. */
    int pilotStrike() {
        if (self.tickCount - lastStrikeAt > WingmanStrikes.COMBO_GAP) comboStep = 0;
        startStrike(pilotAct = WingmanCombat.heftOf(self.getMainHandItem()) == WingmanCombat.Heft.HEAVY ? WingmanStrikes.Action.HEAVY : WingmanStrikes.combo(comboStep++));
        strike = WingmanStrikes.Action.NONE;   // it lands by the owner's aim, not on a target of its own
        return pilotAct.impact;
    }

    /** It lands on what is in the owner's sight now. */
    void pilotBlow(@Nullable LivingEntity enemy) {
        self.swing(InteractionHand.MAIN_HAND);
        boolean hit = enemy != null && self.doHurtTarget(enemy);
        blowSound(enemy, hit, false);
        if (hit) impact(enemy, pilotAct, self.getDeltaMovement().y < -CRIT_DIVE, self.position());
        freeze = 0;   // the owner keeps the controls
    }

    /** {@code marks}: with the vanilla sweep and sparks; a strike of {@link WingmanMoves} leaves its own light (0.1.11.428). */
    private void blowSound(@Nullable LivingEntity enemy, boolean hit, boolean marks) {
        if (!(self.level() instanceof ServerLevel world)) return;
        WingmanCombat.Heft heft = WingmanCombat.heftOf(self.getMainHandItem());
        Vec3 at = enemy != null ? enemy.position().add(0, enemy.getBbHeight() * 0.6, 0) : self.getEyePosition().add(self.getLookAngle().scale(2));
        float pitch = (0.92F + self.getRandom().nextFloat() * 0.16F) * voice();   // 0.1.11.317 (T4): each Wingman its own pitch
        if (!hit) {
            self.sound(at, SoundEvents.PLAYER_ATTACK_NODAMAGE, 0.8F, pitch);
            return;
        }
        boolean crit = self.getDeltaMovement().y < -CRIT_DIVE;
        switch (heft) {
            case HEAVY -> self.sound(at, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.1F, 0.62F);
            case BLADE -> self.sound(at, SoundEvents.PLAYER_ATTACK_SWEEP, 0.9F, pitch);
            default -> self.sound(at, SoundEvents.PLAYER_ATTACK_STRONG, 0.9F, pitch);
        }
        // 0.1.11.317 (T4): the body layer is the drone's own metal knock (the player's attack sound made its hits sound like the
        // player's), and only one Wingman of the squad sounds it every SQUAD_THUD_GAP ticks (four blades piled up 12-16 sounds a second)
        if (squadThud()) self.sound(at, SoundEvents.IRON_GOLEM_ATTACK, 0.45F, 1.25F * voice());
        if (marks && heft == WingmanCombat.Heft.BLADE) world.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        if (crit) {
            self.sound(at, SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 1.0F);
            world.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 14, 0.3, 0.4, 0.3, 0.4);
        } else if (marks) {
            world.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 4, 0.2, 0.3, 0.2, 0.2);
        }
    }

    /** 0.1.11.302: ticks of hit-stop left (server: the Wingman holds still). */
    int freeze;

    /** 0.1.11.302 (Wingman combat batch 1): a blow that landed: the hit-stop here and on the clients, the flash where it hit. True when it throws the target (0.1.11.430). */
    private boolean impact(LivingEntity enemy, WingmanStrikes.Action a, boolean crit, Vec3 from) {
        int stop = WingmanStrikes.hitStop(a, crit, !enemy.isAlive());
        freeze = stop;
        // 0.1.11.317 (T9): the target holds still for the hit-stop too (it walked on while the Wingman froze); not a boss, not a player
        if (stop > 0 && enemy.isAlive() && !(enemy instanceof Player) && !WingmanImpact.unshaken(enemy))
            enemy.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, stop, 9, false, false, false));
        WingmanImpact.send(self, enemy, WingmanImpact.kindOf(a), stop, WingmanImpact.hitPoint(enemy, self.position()));
        int stagger = WingmanStrikes.stagger(a);                       // 0.1.11.303 (A3)
        boolean ready = WingmanThrow.ready(enemy);                     // the stagger would end it
        if (stagger > 0 && enemy.isAlive()) WingmanImpact.stagger(self, enemy, stagger);
        return WingmanRelay.blow(self, enemy, a, stop) || ready && WingmanThrow.strike(self, enemy, a, from, stop);
    }

    /** Ticks a melee Wingman stays at its target after a hit before it boosts away (0.1.11.46; 0.1.11.428: 2, it was 3; the longer strike and hit-stop take that time). */
    static final int HIT_PAUSE = 2;
    int hitPause;

    // ---- electric weapons (0.1.10.4)

    /** Ticks without a target; the nanosaber switches off after {@link #DISARM_TICKS}. */
    private int idleTicks;
    private static final int DISARM_TICKS = 60;

    /** Switches a held nanosaber on for a fight (it needs its activation charge, as for a player). */
    private void armElectric() {
        idleTicks = 0;
        ItemStack weapon = self.getMainHandItem();
        if (weapon.getItem() instanceof mio_icif_nanosaber saber
                && !mio_icif_nanosaber.isActive(weapon)
                && saber.hasEnoughEnergy(weapon, mio_icif_nanosaber.ACTIVATE_COST)) {
            mio_icif_nanosaber.setActive(weapon, true);
            self.playSound(mio_icif_sounds.NANO_HF_SYNC.get(), 0.6F, 1.3F);
            self.upkeep.toldEmpty = false;
        } else if (weapon.getItem() instanceof mio_icif_nanosaber
                && !mio_icif_nanosaber.isActive(weapon)) {
            self.upkeep.tellEmpty(weapon);   // 0.1.11.42: a nanosaber without its activation charge fights switched off
        }
    }

    /** Server tick: a nanosaber goes off again {@link #DISARM_TICKS} ticks after the last fight. */
    void disarmIdle() {
        if (self.target != null) { idleTicks = 0; return; }
        if (++idleTicks != DISARM_TICKS) return;
        ItemStack weapon = self.getMainHandItem();
        if (weapon.getItem() instanceof mio_icif_nanosaber
                && mio_icif_nanosaber.isActive(weapon)) {
            mio_icif_nanosaber.setActive(weapon, false);
        }
    }

    /**
     * 0.1.11.303 (A1): a blow started now would land while {@code enemy} still shakes off the last one (its hurt time) and be
     * lost; the Wingman waits for it instead (two blades on one mob take turns, and a cut right after the owner's waits).
     */
    static boolean wasted(LivingEntity enemy, int impact) {
        return enemy.invulnerableTime - impact > enemy.invulnerableDuration / 2;
    }

    /** 0.1.11.428: {@link #wasted}, now or by the blow another of the ring is already swinging at it. */
    private boolean spoiled(LivingEntity enemy, int impact) { return wasted(enemy, impact) || self.slots.mateLands(enemy, impact); }

    /** The ticks until the blow it is swinging at {@code enemy} lands, or -1. */
    int landsIn(LivingEntity enemy) { return strike == WingmanStrikes.Action.NONE || strikeOn != enemy ? -1 : freeze + strike.impact - strikeTicks; }
}
