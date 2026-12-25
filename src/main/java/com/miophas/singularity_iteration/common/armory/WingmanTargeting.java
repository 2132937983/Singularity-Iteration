// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumSynergies;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.entity.projectile.ThrownPotion;

/** Whom a Wingman fights (0.1.11.422, out of WingmanEntity): what counts as a target, the owner's call, a squadmate's call for help, projectiles at the owner, and the mobs it draws to itself. */
public final class WingmanTargeting {
    private final WingmanEntity self;

    WingmanTargeting(WingmanEntity self) { this.self = self; }

    // ---- targets
    /**
     * 0.1.11.297: true every {@code n} ticks, at a different tick for each Wingman (the squad does not search at once).
     */
    boolean due(int n) {
        return Math.floorMod(self.tickCount + self.getId(), n) == 0;
    }

    boolean valid(@Nullable LivingEntity e, ServerPlayer player, double leash) { return self.level() == player.level() && WingmanSquad.valid(e, player, leash); }

    /** How near a shot must pass the owner's middle, and in how many ticks, to be stopped. */
    static final double HIT_WITHIN = 2.2, HIT_SOON = 20;

    /**
     * The shot of somebody who means the owner or the squad harm. 0.1.11.43 (G-8): of a hostile creature, one that hunts the owner, a
     * player of another team (or none), or nobody (a dispenser). Potions and ender pearls are never stopped (a healing potion thrown
     * to the owner, a teammate's pearl); before, every projectile of somebody else was destroyed. 0.1.11.445: nor the shot of a player
     * who cannot hurt the owner (PvP is off, or their team spares its own).
     */
    static boolean hostile(Projectile p, ServerPlayer player) {
        if (p instanceof ThrownPotion || p instanceof ThrownEnderpearl) return false;
        Entity shooter = p.getOwner();
        if (shooter == player || shooter instanceof WingmanEntity) return false;
        if (shooter instanceof Player other && (player.isAlliedTo(other) || !other.canHarmPlayer(player))) return false;
        if (shooter instanceof Mob mob && !(mob instanceof Enemy) && !WingmanTactics.hunts(mob, player)) return false;
        return shooter == null || shooter instanceof Player || shooter instanceof Mob;
    }

    /** The owner struck a hostile mob in the last {@code ticks} ticks. */
    boolean struckSince(ServerPlayer player, int ticks) {
        LivingEntity hit = player.getLastHurtMob();
        return hit instanceof Enemy && player.tickCount - player.getLastHurtMobTimestamp() < Math.min(ticks, 40) && valid(hit, player, WingmanBoss.leash(player));
    }

    /** 0.1.11.427: this many mobs on the owner are a crowd: each Wingman draws off those within {@link #RELIEF_RANGE} of it. */
    static final int CROWD = 3;
    static final double RELIEF_RANGE = 6;

    /** Draws mobs off an owner who is swarmed (it was what the dispersal mode was picked for), at most {@link WingmanConfig#aggroCap}. */
    void relieve(ServerPlayer player) {
        if (self.modules.stealth() || !WingmanConfig.drawAggro()) return;
        List<Mob> near = self.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(10), m -> m instanceof Enemy && m.isAlive() && m.getTarget() == player);
        if (near.size() < CROWD) return;
        int room = WingmanConfig.aggroCap();
        for (Mob m : near) {
            if (room == 0) return;
            if (m.distanceToSqr(self) > RELIEF_RANGE * RELIEF_RANGE || !m.canAttack(self)) continue;
            m.setTarget(self);
            room--;
        }
    }

    /** 0.1.11.427: it breaks off: the mobs on it turn to the nearest squadmate that fights (nobody there: they stay on it). */
    void handOver(ServerPlayer player) {
        WingmanEntity mate = null;
        for (WingmanEntity w : WingmanService.of(player))
            if (w != self && w.level() == self.level() && w.duty.attacking() && !w.duty.withdrawing() && w.distanceToSqr(self) < ASSIST_RANGE * ASSIST_RANGE
                && (mate == null || w.distanceToSqr(self) < mate.distanceToSqr(self))) mate = w;
        if (mate == null) return;
        for (Mob m : self.level().getEntitiesOfClass(Mob.class, self.getBoundingBox().inflate(16), m -> m.getTarget() == self))
            if (m.canAttack(mate)) m.setTarget(mate);
    }

    /** The mob the owner hit in the last 2 s, if it is a valid target (0.1.8.4: owner focus). */
    @Nullable
    static LivingEntity ownerFocus(ServerPlayer player) {
        LivingEntity marked = player.getLastHurtMob();
        double leash = WingmanBoss.leash(player);   // 0.1.11.311 (P9): longer in a boss fight
        // 0.1.11.43 (G-7): the owner's hit calls the squad only on a hostile creature (a stray hit on a villager, a golem or a
        // friend's horse no longer turns every Wingman on it); a neutral one is a target when it fights the owner
        if (marked instanceof Enemy && !WingmanTactics.calm(marked, player) && player.tickCount - player.getLastHurtMobTimestamp() < 40 && WingmanSquad.valid(marked, player, leash)) return marked;
        // 0.1.11.311 (P11): a mob the owner's landing shockwave or EMP marked
        LivingEntity shocked = WingmanLinkage.focus(player, leash);
        if (shocked != null && WingmanSquad.valid(shocked, player, leash)) return shocked;
        // 0.1.10.1 Fleet Datalink synergy: the creature in the owner's sights
        LivingEntity sighted = QuantumSynergies.mark(player);
        return sighted instanceof Enemy && !WingmanTactics.calm(sighted, player) && WingmanSquad.valid(sighted, player, leash * 2) ? sighted : null;
    }

    /** C3: health fraction under which a Wingman calls for help, and over which it may call again. */
    public static final float HELP_AT = 0.3F, HELP_RESET = 0.6F;
    /** C3: ticks the squadmates go for the one that hurt the caller. */
    public static final int ASSIST_TICKS = 100;
    /** C3: squadmates farther than this from the caller do not come. */
    public static final double ASSIST_RANGE = 32;
    private boolean calledHelp;
    @Nullable LivingEntity assist;
    private int assistUntil;

    /** C3 and C5: after a hit: the owner's squad card flashes; under {@link #HELP_AT} health the Wingman calls for help once. */
    void afterHit(@Nullable Entity attacker, float amount) {
        float frac = self.getHealth() / Math.max(1, self.getMaxHealth());
        ServerPlayer player = self.ownerPlayer();
        if (player != null) WingmanSquad.of(player).felt(attacker, WingmanGround.v3(self.position()), player);
        if (player != null && amount > 0) WingmanImpact.sendOwner(self, player, WingmanImpact.HURT, Math.round(frac * 100));
        if (frac > HELP_RESET) calledHelp = false;
        if (calledHelp || frac >= WingmanConfig.helpAt() || player == null) return;   // 0.1.11.308 (audit C20): configurable
        calledHelp = true;
        LivingEntity threat = attacker instanceof LivingEntity l && l != self && !self.isAlliedTo(l) ? l : null;
        // 0.1.11.307 (audit C3): the squad hunts only an enemy or a creature that goes for the owner or the squad (not an iron
        // golem, a bee or a dog some stray shot made angry), and an escort or the guard stays at the owner
        boolean hostile = threat instanceof Enemy && !WingmanTactics.calm(threat, player)
            || threat instanceof Mob m && WingmanTactics.hunts(m, player);
        if (threat != null) WingmanCallouts.say(self, WingmanCallouts.Kind.HELP, threat.getName());
        else WingmanCallouts.say(self, WingmanCallouts.Kind.HELP, Component.literal("?"));
        WingmanImpact.sendOwner(self, player, WingmanImpact.HELP, Math.round(frac * 100));
        if (threat == null || !hostile || WingmanFriendly.spares(self.owner, threat)) return;
        for (WingmanEntity w : WingmanService.of(player)) {
            if (w == self || w.level() != self.level() || w.state() != WingmanEntity.ACTIVE || w.distanceToSqr(self) > ASSIST_RANGE * ASSIST_RANGE) continue;
            if (w.mode() == WingmanMode.CLOSE || w.duty.role == WingmanRole.GUARD || w.duty.withdrawing()) continue;
            w.targeting.assist = threat;
            w.targeting.assistUntil = w.tickCount + ASSIST_TICKS;
        }
    }

    /** C3: helps a squadmate who called: true while the squad's plan has it at the mob that hurt that one. */
    boolean tickAssist(ServerLevel world, ServerPlayer player) {
        if (assist == null) return false;
        if (self.duty.holdFire || self.tickCount > assistUntil || self.duty.order != WingmanOrder.NONE || !valid(assist, player, WingmanBoss.leash(player))) {
            assist = null;
            return false;
        }
        if (WingmanSquad.of(player).think(player).ally(self).job().on() != assist.getId()) return false;
        self.work.tick(world, player);
        return true;
    }

    /** C3: the mob this Wingman goes for at a squadmate's call, or null. */
    @Nullable
    public LivingEntity assist() { return assist; }

    /** C2: at most this many mobs turn on one Wingman on their own (the ones it hits always may). */
    public static final int AGGRO_CAP = 3;
    /** C2: idle hostile mobs this close that see a Wingman turn on it. */
    public static final double AGGRO_RANGE = 8;

    /** C2 (once a second): idle hostile mobs near this Wingman that see it turn on it, as long as fewer than {@link #AGGRO_CAP} do. */
    void drawAggro() {
        if (self.modules.stealth()) return;   // 0.1.11.312 (P6): optical camouflage
        // 0.1.11.307 (audit C2): not an escort or the guard (they stay at the owner and would bring the mobs there), nor a
        // Wingman busy with an order, a swap, a rescue or the Clean Slate
        if (self.state() != WingmanEntity.ACTIVE || self.special.pilot != null || self.mode() == WingmanMode.CLOSE || self.duty.role == WingmanRole.GUARD || self.duty.withdrawing() || self.duty.busy() || self.duty.holdFire || !WingmanConfig.drawAggro()) return;
        ServerPlayer player = self.ownerPlayer();
        // 0.1.11.307 (audit C1): calm neutral creatures are not provoked
        List<Mob> near = self.level().getEntitiesOfClass(Mob.class, self.getBoundingBox().inflate(AGGRO_RANGE),
            m -> m instanceof Enemy && m.isAlive() && !m.isNoAi() && (player == null || !WingmanTactics.calm(m, player)));
        int on = 0;
        for (Mob m : near) if (m.getTarget() == self) on++;
        for (Mob m : near) {
            if (on >= WingmanConfig.aggroCap() + (self.duty.role == WingmanRole.VANGUARD ? WingmanRole.VANGUARD_AGGRO - AGGRO_CAP : 0)) return;
            if (m.getTarget() != null || !m.hasLineOfSight(self) || !m.canAttack(self)) continue;
            m.setTarget(self);
            on++;
        }
    }

    /** The search range factor: the scanners, and the ore scanner where no sky is seen. */
    double scanFactor() {
        return self.modules.scan() * (self.modules.caveScan() != 1 && !self.level().canSeeSky(self.blockPosition()) ? self.modules.caveScan() : 1);
    }
}
