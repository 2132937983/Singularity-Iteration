// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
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

    /**
     * 0.1.11.297: a target this Wingman had and may no longer chase: look again at once. Without one it looks every tick
     * for {@link #HUNT_TICKS} ticks after its last target, then waits for its next search ({@link #due}): {@code !valid(null)}
     * was true, so a Wingman with nothing to fight searched a 48-block box and scored every mob in it every tick.
     */
    boolean lost(@Nullable LivingEntity e, ServerPlayer player, double leash) {
        if (e != null) {
            if (valid(e, player, leash)) { hadTargetAt = self.tickCount; return false; }
            return true;
        }
        // in a fight (a target within the last HUNT_TICKS ticks) it still looks every tick; 0.1.11.298: so too in its first
        // HUNT_TICKS ticks out (just deployed or loaded)
        return self.tickCount < HUNT_TICKS || self.tickCount - hadTargetAt < HUNT_TICKS && self.tickCount >= hadTargetAt;
    }

    /** 0.1.11.297: ticks after its last target that a Wingman keeps looking every tick. */
    static final int HUNT_TICKS = 20;
    private int hadTargetAt = Integer.MIN_VALUE / 2;

    boolean valid(@Nullable LivingEntity e, ServerPlayer player, double leash) {
        return e != null && e.isAlive() && e.level() == self.level() && !e.isRemoved() && e != player
            && !(e instanceof Player) && !(e instanceof WingmanEntity) && e.distanceToSqr(player) < leash * leash
            && !player.isAlliedTo(e) && !WingmanFriendly.spares(self.owner, e);   // 0.1.11.307 (S8): others' pets, villagers too
    }

    /** 0.1.10.8: the projectile scan runs every 2nd tick; in between the last threat is kept while it still flies at the owner. */
    @Nullable private Projectile lastThreat;
    private int threatScanAt = -10;

    @Nullable
    Projectile nearestThreat(ServerPlayer player) {
        if (self.tickCount >= threatScanAt && self.tickCount - threatScanAt < 2) {
            Projectile kept = lastThreat;
            return kept != null && !kept.isRemoved() && kept.level() == self.level() && incoming(kept, player) ? kept : null;
        }
        threatScanAt = self.tickCount;
        Projectile best = null;
        double bestD = Double.MAX_VALUE;
        for (Projectile p : self.level().getEntitiesOfClass(Projectile.class, player.getBoundingBox().inflate(8))) {
            if (!incoming(p, player)) continue;
            double d = p.distanceToSqr(self);
            if (d < bestD) { bestD = d; best = p; }
        }
        lastThreat = best;
        return best;
    }

    /**
     * A hostile projectile that passes within 2.2 blocks of the owner in the next 20 ticks. 0.1.11.43 (G-8): hostile means
     * from a hostile creature, a creature that hunts the owner, a player of another team (or none), or nobody (a
     * dispenser). Potions and ender pearls are never stopped (a healing potion thrown to the owner, a teammate's pearl);
     * before, every projectile of somebody else was destroyed.
     */
    static boolean incoming(Projectile p, ServerPlayer player) {
        if (p instanceof ThrownPotion || p instanceof ThrownEnderpearl) return false;
        Entity shooter = p.getOwner();
        if (shooter == player || shooter instanceof WingmanEntity) return false;
        if (shooter instanceof Player other && player.isAlliedTo(other)) return false;
        if (shooter instanceof Mob mob && !(mob instanceof Enemy) && mob.getTarget() != player) return false;
        if (shooter != null && !(shooter instanceof Player) && !(shooter instanceof Mob)) return false;
        Vec3 c = player.getBoundingBox().getCenter();
        Vec3 v = p.getDeltaMovement();
        double v2 = v.lengthSqr();
        if (v2 < 0.01) return false;                                   // lying still (an arrow in the ground)
        Vec3 rel = c.subtract(p.position());
        double t = rel.dot(v) / v2;                                    // ticks to the closest approach
        if (t <= 0 || t > 20) return false;
        return p.position().add(v.scale(t)).distanceToSqr(c) <= 2.2 * 2.2;
    }

    /** 0.1.11.303 (A1): melee Wingmen on the owner's called target at once; the others take the threats round it. */
    static final int RELAY_BLADES = 2;
    /** 0.1.11.307 (audit C5): blocks a blade on the call counts as nearer than it is (it keeps the call). */
    static final double RELAY_MARGIN = 2;
    private int relayIdleUntil;

    /**
     * 0.1.11.303 (A1, relay focus): the owner's call no longer turns the whole squad on one mob. Ranged Wingmen all fire on it;
     * of the melee Wingmen, the {@link #RELAY_BLADES} nearest to it take it (their blows wait for its hurt time, see {@link
     * #wasted}), the rest take the next threat round the owner, and only go on the called target when there is none.
     */
    LivingEntity relayTarget(LivingEntity focus, ServerPlayer player, double leash) {
        if (self.combat.weaponKind() == WingmanCombat.WeaponKind.RANGED) return focus;
        // 0.1.11.307 (audit C5): a blade already on the call keeps it unless two others are nearer by more than RELAY_MARGIN
        // (it peels off after a blow, and the two used to swap places, restarting their wind-ups each time); Wingmen on an
        // order or busy are not counted
        double mine = Math.sqrt(self.distanceToSqr(focus)) - (self.target == focus ? RELAY_MARGIN : 0);
        int closer = 0;
        for (WingmanEntity w : WingmanService.of(player)) {
            if (w == self || w.level() != self.level() || !w.duty.attacking() || w.combat.weaponKind() == WingmanCombat.WeaponKind.RANGED
                || w.duty.role == WingmanRole.GUARD) continue;   // 0.1.11.305: the guard stays by the owner
            double d = Math.sqrt(w.distanceToSqr(focus)) - (w.target == focus ? RELAY_MARGIN : 0);
            if (d < mine || d == mine && w.getId() < self.getId()) closer++;
        }
        if (closer < RELAY_BLADES) return focus;
        if (self.target != null && self.target != focus && !due(5) && valid(self.target, player, leash)) return self.target;
        if (self.target == focus && self.tickCount < relayIdleUntil) return focus;   // nothing else near: look again in 5 ticks, not every tick
        LivingEntity other = WingmanTactics.select(self, player, player.position(), WingmanConfig.scanRange() * scanFactor(),
            self.target != focus ? self.target : null, e -> e != focus && valid(e, player, leash));
        if (other == null) relayIdleUntil = self.tickCount + 5;
        return other != null ? other : focus;
    }

    /** The mob the owner hit in the last 2 s, if it is a valid target (0.1.8.4: owner focus). */
    @Nullable
    LivingEntity ownerFocus(ServerPlayer player) {
        LivingEntity marked = player.getLastHurtMob();
        double leash = WingmanBoss.leash(player);   // 0.1.11.311 (P9): longer in a boss fight
        // 0.1.11.43 (G-7): the owner's hit calls the squad only on a hostile creature (a stray hit on a villager, a golem or a
        // friend's horse no longer turns every Wingman on it); a neutral one is a target when it fights the owner
        if (marked != null && marked instanceof Enemy && player.tickCount - player.getLastHurtMobTimestamp() < 40 && valid(marked, player, leash)) return marked;
        // 0.1.11.311 (P11): a mob the owner's landing shockwave or EMP marked
        LivingEntity shocked = WingmanLinkage.focus(player, leash);
        if (shocked != null && valid(shocked, player, leash)) return shocked;
        // 0.1.10.1 Fleet Datalink synergy: the creature in the owner's sights
        LivingEntity sighted = QuantumSynergies.mark(player);
        return sighted instanceof Enemy && valid(sighted, player, leash * 2) ? sighted : null;
    }

    /** Nearest hostile mob within {@code range} of the owner that hunts the owner. */
    @Nullable
    LivingEntity hunterOf(ServerPlayer player, double range) {
        LivingEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (Mob mob : self.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(range), m -> m instanceof Enemy && m.getTarget() == player)) {
            if (!valid(mob, player, range + 2)) continue;
            double d = mob.distanceToSqr(player);
            if (d < bestD) { bestD = d; best = mob; }
        }
        return best;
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
            if (w.mode() == WingmanMode.ESCORT || w.duty.role == WingmanRole.GUARD) continue;
            w.targeting.assist = threat;
            w.targeting.assistUntil = w.tickCount + ASSIST_TICKS;
        }
    }

    /** C3: goes for the mob that hurt a squadmate who called; true while it does. */
    boolean tickAssist(ServerPlayer player) {
        if (assist == null) return false;
        if (self.duty.holdFire || self.tickCount > assistUntil || !assist.isAlive() || self.duty.order != WingmanOrder.NONE || !valid(assist, player, WingmanBoss.leash(player))) {
            assist = null;
            return false;
        }
        self.target = assist;
        self.combat.engage(assist, player);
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
        if (self.state() != WingmanEntity.ACTIVE || self.special.pilot != null || self.mode() == WingmanMode.ESCORT || self.duty.role == WingmanRole.GUARD || self.duty.busy() || self.duty.holdFire || !WingmanConfig.drawAggro()) return;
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
