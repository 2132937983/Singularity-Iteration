// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_rocket_launcher;
import com.miophas.singularity_iteration.core.api.item.IWeaponItem;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;

/** A Wingman's fight (0.1.11.422, out of WingmanEntity): the weapon in its hand decides between {@link WingmanMelee}, {@link WingmanBladework} and {@link WingmanGunnery}. */
public final class WingmanCombat {
    private final WingmanEntity self;

    WingmanCombat(WingmanEntity self) { this.self = self; }

    int attackCooldown;

    // ---- combat (0.1.8.4 rework)
    //
    // Weapon kinds: a SlashBlade: Resharped blade runs its real combos and Slash Arts
    // (SlashBladeCombat); a ranged weapon (bow, crossbow, trident, any projectile weapon, and the
    // energy guns through IWeaponItem#fireFrom) keeps a stand-off band around the target, circles
    // it and fires with a lead on the target's motion; anything else is a melee weapon used with
    // hit-and-run passes. All kinds turn smoothly, keep apart from the other Wingmen, and never
    // shoot through the owner.

    enum WeaponKind { MELEE, BLADE, RANGED }

    /** Weapon kind of the main hand. */
    WeaponKind weaponKind() {
        return kindOf(self.getMainHandItem());
    }

    /** Weapon kind of {@code w} (0.1.10.13: the ranged test is shared with the arm pose, {@link WingmanPose#ranged}). */
    static WeaponKind kindOf(ItemStack w) {
        if (SlashBladeCombat.isBlade(w)) return WeaponKind.BLADE;
        return WingmanPose.ranged(w) ? WeaponKind.RANGED : WeaponKind.MELEE;
    }
    /** 0.1.11.223 (G4): blocks from the last known place of a lost target at which the Wingman gives up looking. */
    static final double LOST_REACH = 2.0;

    void coolDown() {
        attackCooldown = Math.max(0, attackCooldown - 1);
        self.melee.dashCooldown = Math.max(0, self.melee.dashCooldown - 1);
        self.melee.kickCooldown = Math.max(0, self.melee.kickCooldown - 1);
        self.melee.slamCooldown = Math.max(0, self.melee.slamCooldown - 1);
        self.blade.artsCooldown = Math.max(0, self.blade.artsCooldown - 1);
        self.blade.rapidSlashCooldown = Math.max(0, self.blade.rapidSlashCooldown - 1);
    }

    void engage(LivingEntity enemy, ServerPlayer player) {
        if (weaponKind() != WeaponKind.RANGED) self.show(WingmanEntity.DATA_COVER, (byte) 0);   // 0.1.11.229
        self.slots.touch(enemy);   // 0.1.11.425
        // 0.1.11.223 (G4, decision four A): a target nobody sees now is hunted at its last known place; found there or not, it
        // is forgotten when the Wingman gets there without seeing it (a focus order chases its target wherever it is)
        if (self.duty.order != WingmanOrder.FOCUS) {
            self.perception.refresh();
            WingmanPerception.Contact c = self.perception.contact(enemy);
            if (c != null && self.perception.lost(enemy)) {
                self.gaze.glareTicks = 0;
                if (c.pos().distanceToSqr(self.position()) < LOST_REACH * LOST_REACH) {
                    self.perception.forget(enemy);
                    self.target = null;
                    return;
                }
                self.helm.steer(c.pos(), WingmanHelm.COMBAT, player);
                self.gaze.faceSmooth(c.pos().add(0, enemy.getBbHeight() * 0.8, 0), 20);
                return;
            }
        }
        if (self.gaze.glareTicks > 0) {
            // the stare: brake to a hover, the head (and the body after it) on the enemy's eyes
            self.gaze.glareTicks--;
            self.gaze.faceSmooth(enemy.getEyePosition(), WingmanGaze.GAZE_TURN);
            self.setDeltaMovement(self.getDeltaMovement().scale(0.6));
            return;
        }
        // 0.1.11.311 (P9): in a boss fight the ranged Wingmen take the End crystals first, and melee goes in only while it is open
        LivingEntity boss = WingmanBoss.near(player);
        if (boss != null) {
            if (weaponKind() == WeaponKind.RANGED && self.tickCount >= self.upkeep.dryUntil) {
                EndCrystal crystal = WingmanBoss.crystal(self, boss);
                if (crystal != null) { self.guns.tickCrystal(crystal, player); return; }
            } else if (enemy == boss && !WingmanBoss.open(boss)) {
                self.footing.idle(self.formation.place(player), player, false);
                return;
            }
        }
        if (WingmanRelay.hush(self, enemy, player)) {   // 0.1.11.431: the moment before the first blow
            self.gaze.faceSmooth(enemy.getEyePosition(), 30);
            self.setDeltaMovement(self.getDeltaMovement().scale(0.55));
            return;
        }
        switch (weaponKind()) {
            case RANGED -> {
                if (self.tickCount < self.upkeep.dryUntil) self.melee.engageMelee(enemy, player);   // 0.1.11.42: an empty energy weapon: melee until it may fire again
                else self.guns.engageRanged(enemy, player);
            }
            case BLADE -> self.blade.engageBlade(enemy, player);
            default -> self.melee.engageMelee(enemy, player);
        }
    }

    /** 0.1.11.61 (Q0): the weight class of a melee weapon, for its sounds. */
    public enum Heft { LIGHT, BLADE, HEAVY }

    public static Heft heftOf(ItemStack weapon) {
        var item = weapon.getItem();
        if (item instanceof AxeItem || item instanceof MaceItem) return Heft.HEAVY;
        if (item instanceof SwordItem || item instanceof TridentItem) return Heft.BLADE;
        return Heft.LIGHT;
    }

    // ---- 0.1.11.303 (A5): the volley by the weapon

    /** The weapon damage the volley is set for (an iron sword in a Wingman's hand, or a bow's arrow). */
    public static final double VOLLEY_BASE = 6;
    /** 0.1.11.308 (audit C11): the rocket launcher's nominal damage for the volley (about a third of its blast at the centre). */
    public static final double ROCKET_POWER = 14;

    /**
     * The damage of the weapon in hand for the entangled volley: a melee weapon its attack damage (as it strikes), a gun its
     * shot, a bow 6, a crossbow 7, a trident 8.
     */
    public double weaponPower() {
        ItemStack weapon = self.getMainHandItem();
        var item = weapon.getItem();
        if (weaponKind() == WeaponKind.RANGED) {
            // 0.1.11.308 (audit C11): the rocket launcher reports 0 (its blast does the harm); its volley counts as a heavy weapon
            if (item instanceof mio_icif_rocket_launcher) return ROCKET_POWER;
            if (item instanceof IWeaponItem gun) return gun.getDamage();
            if (item instanceof CrossbowItem) return 7;
            if (item instanceof TridentItem) return 8;
            return 6;
        }
        return self.getAttributeValue(Attributes.ATTACK_DAMAGE);
    }

    /** 0.1.11.303 (A5): the volley's damage factor for this Wingman's weapon, {@link #weaponPower} over {@link #VOLLEY_BASE}, 0.5 to 2.5. */
    public double volleyFactor() { return Mth.clamp(weaponPower() / VOLLEY_BASE, 0.5, 2.5); }

    /** Publishes the target for the lock-on effect; a new lock beeps once. */
    void syncTarget(ServerLevel world) {
        int id = self.target != null && self.target.isAlive() && self.state() == WingmanEntity.ACTIVE ? self.target.getId() : -1;
        if (id == self.lockedTargetId()) return;
        boolean fresh = id >= 0 && self.tickCount - self.gaze.lastGlare >= WingmanGaze.GLARE_REST;
        // 0.1.11.58 (P6): the kill of the last target and a new lock are called
        int before = self.lockedTargetId();
        if (before >= 0 && world.getEntity(before) instanceof LivingEntity old && old.isDeadOrDying()) {
            // 0.1.11.302: the kill line is said when it dies (WingmanImpact), here only the flourish
            // 0.1.11.229: now and then a flourish; 0.1.11.317 (T7): also on the last kill of a group (the next target is far off)
            boolean lastOfGroup = id < 0 || self.target == null || self.target.distanceToSqr(old) > 8 * 8;
            if (lastOfGroup && self.getRandom().nextFloat() < WingmanMelee.FLOURISH_CHANCE) self.act(WingmanStrikes.Action.FLOURISH);
        }
        if (id >= 0 && self.target != null) WingmanCallouts.say(self, WingmanCallouts.Kind.LOCK, self.target.getName());
        self.show(WingmanEntity.DATA_TARGET, id);
        // 0.1.11.52 (P0, decision one A): a new lock starts with a stare: the Wingman stops, turns its head on the enemy and
        // holds it there for GLARE ticks before the first attack (at most once per GLARE_REST ticks, so a fight that
        // switches targets does not stall)
        // Skip the 6-tick stare for urgent threats (fusing Creeper or mob actively hurting the owner)
        boolean urgent = self.target instanceof Creeper c && (c.isIgnited() || c.getSwellDir() > 0);
        if (!urgent && self.target != null && self.owner != null) {
            ServerPlayer op = world.getServer().getPlayerList().getPlayer(self.owner);
            if (op != null && op.getLastHurtByMob() == self.target && op.tickCount - op.getLastHurtByMobTimestamp() < 40) urgent = true;
        }
        if (fresh && !urgent) { self.gaze.glareTicks = WingmanGaze.GLARE; self.gaze.lastGlare = self.tickCount; }
        if (id < 0 || urgent) self.gaze.glareTicks = 0;
        self.guns.station = null;
        self.melee.hitPause = 0;   // 0.1.11.46: a new target starts without the pause of the last hit
        self.melee.freeze = 0;     // 0.1.11.302: nor its hit-stop
        self.guns.aimTicks = 0;   // 0.1.11.303: nor its aim
        self.show(WingmanEntity.DATA_AIM, (byte) 0);
        self.melee.strike = WingmanStrikes.Action.NONE;   // 0.1.11.229: a wind-up does not carry over to the next target
        if (id < 0) self.show(WingmanEntity.DATA_COVER, (byte) 0);
        self.melee.slamPhase = 0;
        if (id >= 0) self.sound(mio_icif_sounds.WINGMAN_LOCK.get(), 0.5F, 1.0F);
    }

    /** The weight of one blow for the finisher: the melee attack damage, or {@link #RANGED_STRIKE} with a ranged weapon. */
    public float strikePower() {
        return weaponKind() == WeaponKind.RANGED ? RANGED_STRIKE : (float) Math.max(2, self.getAttributeValue(Attributes.ATTACK_DAMAGE));
    }

    public static final float RANGED_STRIKE = 6;
}
