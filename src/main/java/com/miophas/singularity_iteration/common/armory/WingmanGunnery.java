// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_electric_plasma_gun;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_rocket_launcher;
import com.miophas.singularity_iteration.core.api.item.IWeaponItem;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;

/** A Wingman with a ranged weapon (0.1.11.422, out of WingmanEntity): the firing station, the aim with a lead, a clear line, and the shot. */
public final class WingmanGunnery {
    private final WingmanEntity self;

    WingmanGunnery(WingmanEntity self) { this.self = self; }

    private int blockedTicks, blockedReplans;
    // 0.1.9.1 tactics: firing station (re-planned every STATION_TICKS), evasion cooldown
    @Nullable Vec3 station;
    private int stationTicks;
    private static final int STATION_TICKS = 8;

    /**
     * Ranged: hold the stand-off band (from the weapon, 8 to 16 blocks for a bow), 3 to 5 blocks
     * above the target, circling it; fire with a lead when the line is clear and the owner is not
     * in it. A blocked line makes the Wingman climb and swap the circling direction.
     */
    void engageRanged(LivingEntity enemy, ServerPlayer player) {
        ItemStack weapon = self.getMainHandItem();
        double[] band = rangeBand(weapon);
        // 0.1.9.1: kiting - a hostile inside the danger radius triggers a boost away
        Mob danger = self.helm.boostCooldown == 0 ? WingmanTactics.danger(self, Math.max(3.5, band[0] * 0.55)) : null;   // 0.1.11.320
        if (danger != null) {
            self.helm.boost(self.position().subtract(danger.position()));
            station = null;
        }
        // 0.1.9.1: tactical firing station (line of fire, flank, height, owner clear), re-planned every 8 ticks
        if (station == null || --stationTicks <= 0 || blockedTicks > 10) {
            boolean replan = blockedTicks > 10;
            station = WingmanTactics.station(self, enemy, player, band, replan ? null : station,
                self.ground() ? WingmanTactics.HEIGHTS_FOOT : WingmanTactics.HEIGHTS_AIR);
            if (self.ground()) station = self.footing.groundPost(station, player);   // 0.1.11.226 (G3, decision seven A): stand on the floor
            stationTicks = STATION_TICKS;
            if (replan) {
                blockedTicks = 0;
                // 0.1.11.307 (audit C16): the second blocked re-plan in a row circles the other way (the flip below never
                // fired: this reset came first)
                if (++blockedReplans >= 2) { self.helm.strafeSign = -self.helm.strafeSign; blockedReplans = 0; }
            }
        }
        // 0.1.11.229 (decision seven A): on foot at its station, behind cover, it crouches and leans out to shoot (the clients' pose)
        byte side = self.ground() && self.onGround() && station.distanceToSqr(self.position()) < 1.5 * 1.5
            ? WingmanTactics.coverSide(self.level(), self.position(), enemy.position().add(0, enemy.getBbHeight() * 0.6, 0)) : 0;
        self.show(WingmanEntity.DATA_COVER, side);
        // drift around the station so the drone never hangs still (0.1.11.229: not when it holds a cover)
        Vec3 stand = side != 0 ? station : station.add(self.helm.sideOf(enemy).scale(0.9 * Mth.sin(self.tickCount * 0.09F)));
        if (side == 0 && !self.ground() && WingmanBoss.isBoss(enemy)) stand = WingmanBoss.orbit(self, enemy, self.slot, self.slotCount);   // 0.1.11.311 (P9)
        self.helm.steer(stand, WingmanHelm.CRUISE * 1.15, player);
        Vec3 muzzle = self.getEyePosition();
        Vec3 aim = lead(enemy, muzzle, projectileSpeed(weapon));
        // 0.1.11.316 (N8): the shot line itself must be clear (the check was eye to eye while the shot went at the body: over a
        // half wall the shots hit the wall); when only the head shows, the aim goes up to it; and no squadmate in the line
        boolean seen = self.hasLineOfSight(enemy);
        if (seen && !lineClear(muzzle, aim)) {
            Vec3 head = aim.add(0, enemy.getEyeY() - (enemy.getY() + enemy.getBbHeight() * 0.5), 0);
            if (lineClear(muzzle, head)) aim = head;
        }
        self.gaze.faceSmooth(aim, 40);
        boolean clear = seen && lineClear(muzzle, aim) && !ownerInLine(player, muzzle, aim) && !squadInLine(player, muzzle, aim);
        if (!clear) {
            aimTicks = 0;
            self.show(WingmanEntity.DATA_AIM, (byte) 0);
            ++blockedTicks;
            return;
        }
        blockedTicks = 0;
        // 0.1.11.303 (A4): a shot is aimed: the sight holds on the target for aimTicks(weapon) (on the clients, a laser from the
        // muzzle that brightens), alongside the weapon's cooldown, so only the first shot of a fight comes later
        boolean onTarget = self.gaze.facingError(aim) <= 12;
        aimTicks = onTarget ? aimTicks + 1 : Math.max(0, aimTicks - 2);
        int need = Math.round(aimTicks(weapon) * self.modules.aim()), toShot = Math.max(self.combat.attackCooldown, need - aimTicks);
        self.show(WingmanEntity.DATA_AIM, (byte) (onTarget ? Mth.clamp(toShot, 1, 100) : 0));
        if (self.combat.attackCooldown > 0 || !onTarget || aimTicks < need) return;
        if (splash(weapon) && enemy.distanceToSqr(player) < SPLASH_CLEAR * SPLASH_CLEAR) {
            // no blast next to the owner; 0.1.11.308 (audit C10): and not aiming at it forever, another target is picked
            aimTicks = 0;
            self.target = null;
            return;
        }
        aimTicks = 0;
        int cooldown = fire(weapon, aim.subtract(muzzle), enemy);
        if (cooldown >= 0) self.count(WingmanEntity.DATA_SHOTS);   // muzzle flash on the clients
        if (cooldown >= 0) {
            self.combat.attackCooldown = Math.max(2, Math.round(cooldown * self.modules.fireRate()));   // 0.1.11.312 (P6): heat sink fins
            self.show(WingmanEntity.DATA_FIRE_CD, self.combat.attackCooldown);           // 0.1.11.46: the clients time the draw and the reload by it
            self.upkeep.toldEmpty = false;
            self.upkeep.wear(weapon, EquipmentSlot.MAINHAND, 1);                // 0.1.11.42: a shot wears the weapon (arrows stay free)
        } else {
            // Try feeding EU directly from the Wingman's suit battery / sortie reserve before falling back to melee
            if (WingmanSuitSynergy.rechargeWeapon(self, 10_000L)) {
                self.combat.attackCooldown = 2;
                return;
            }
            // 0.1.11.42 (decision 2 C): could not fire (no charge): melee for 10 s, then try again; the owner is told once.
            self.combat.attackCooldown = 10;
            self.upkeep.dryUntil = self.tickCount + 200;
            self.upkeep.tellEmpty(weapon);
        }
    }

    /** Fires the held ranged weapon along {@code dir}. Returns the cooldown, or -1. */
    int fire(ItemStack weapon, Vec3 dir, LivingEntity enemy) {
        var item = weapon.getItem();
        float spread = spread(self.distanceTo(enemy));                       // 0.1.11.303 (A4): wider the farther
        if (item instanceof IWeaponItem gun) {
            // 0.1.10.13: no arm swing per shot (see entangledShot); the clients show the recoil
            return gun.fireFrom(weapon, self, scatter(dir, spread), true);
        }
        if (item instanceof TridentItem) {
            var trident = new ThrownTrident(self.level(), self, weapon.copyWithCount(1));
            trident.shoot(dir.x, dir.y, dir.z, 2.5F, spread);
            trident.pickup = AbstractArrow.Pickup.DISALLOWED;
            self.level().addFreshEntity(trident);
            self.playSound(SoundEvents.TRIDENT_THROW.value(), 1.0F, 1.0F);
            return 30;
        }
        // bows, crossbows and other projectile weapons: an arrow from the weapon, gravity-compensated
        AbstractArrow arrow = ProjectileUtil.getMobArrow(self, new ItemStack(Items.ARROW), 1.0F, weapon);
        double flat = Math.sqrt(dir.x * dir.x + dir.z * dir.z);
        float speed = item instanceof CrossbowItem ? 3.15F : 2.4F;
        arrow.shoot(dir.x, dir.y + flat * (item instanceof CrossbowItem ? 0.05 : 0.11), dir.z, speed, spread);
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        self.level().addFreshEntity(arrow);
        self.playSound(item instanceof CrossbowItem ? SoundEvents.CROSSBOW_SHOOT : SoundEvents.ARROW_SHOOT, 1.0F,
            1.0F / (self.getRandom().nextFloat() * 0.4F + 0.8F));
        return item instanceof CrossbowItem ? 22 : 16;
    }

    private static double[] rangeBand(ItemStack weapon) {
        var item = weapon.getItem();
        if (item instanceof IWeaponItem gun) return gun.engagementRange();
        if (item instanceof CrossbowItem) return new double[]{9, 16};
        if (item instanceof TridentItem) return new double[]{6, 12};
        return new double[]{8, 16};
    }

    private static double projectileSpeed(ItemStack weapon) {
        var item = weapon.getItem();
        if (item instanceof IWeaponItem gun) return gun.projectileSpeed();
        if (item instanceof CrossbowItem) return 3.15;
        if (item instanceof TridentItem) return 2.5;
        return 2.4;
    }
    /** Blocks from the owner inside which a splash weapon does not fire. */
    public static final double SPLASH_CLEAR = 5.5;

    // ---- 0.1.11.303 (A4): aimed shots

    int aimTicks;

    /** Ticks a ranged Wingman holds its sight on the target before a shot: a crossbow 6, a bow 8, a trident 10, a gun 6, a heavy gun 12. */
    public static int aimTicks(ItemStack weapon) {
        var item = weapon.getItem();
        if (item instanceof IWeaponItem) return heavyGun(weapon) ? 12 : 6;
        if (item instanceof CrossbowItem) return 6;
        if (item instanceof TridentItem) return 10;
        return 8;
    }

    /**
     * The spread of a shot {@code distance} blocks off (the vanilla inaccuracy, 1 = a skeleton's at normal difficulty, about
     * 0.0075 x 1 rad per side): 0.6 point blank, 2.2 at 16 blocks. Before, every shot had 1, so far shots hit as often as near.
     */
    public static float spread(double distance) { return (float) (0.6 + Math.max(0, distance) * 0.1); }

    /** {@code dir} turned by a random spread as a vanilla projectile's (for guns, which take a direction). */
    private Vec3 scatter(Vec3 dir, float spread) {
        Vec3 d = dir.normalize();
        double k = 0.0172275 * spread;
        return d.add(self.getRandom().triangle(0, k), self.getRandom().triangle(0, k), self.getRandom().triangle(0, k)).scale(dir.length());
    }

    /** 0.1.11.229: a gun with a splash (its recoil animation is the heavy one). */
    public static boolean heavyGun(ItemStack weapon) { return splash(weapon); }

    /** True for a weapon whose shot explodes (rockets, the plasma gun). */
    private static boolean splash(ItemStack weapon) {
        return weapon.getItem() instanceof mio_icif_rocket_launcher
            || weapon.getItem() instanceof mio_icif_electric_plasma_gun;
    }

    /** Aim point with a lead on the target's motion (speed 0: the current position). */
    private static Vec3 lead(LivingEntity enemy, Vec3 from, double speed) {
        Vec3 at = enemy.position().add(0, enemy.getBbHeight() * 0.55, 0);
        if (speed <= 0) return at;
        Vec3 v = enemy.getDeltaMovement();
        double t = 0;
        for (int i = 0; i < 3; i++) t = at.add(v.scale(t)).distanceTo(from) / speed;   // fixed-point on the flight time
        return at.add(v.x * t, Math.max(-0.5, v.y) * t, v.z * t);
    }

    /** 0.1.11.316 (N8): no block with a collision shape between {@code from} and {@code to}. */
    private boolean lineClear(Vec3 from, Vec3 to) {
        return self.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER,
            ClipContext.Fluid.NONE, self)).getType() == HitResult.Type.MISS;
    }

    /** 0.1.11.316 (N8): true if another Wingman of the owner is near the shot line (the shot thudded into a squadmate). */
    private boolean squadInLine(ServerPlayer owner, Vec3 from, Vec3 to) {
        Vec3 seg = to.subtract(from);
        double len2 = seg.lengthSqr();
        if (len2 < 1.0E-4) return false;
        for (WingmanEntity w : WingmanService.of(owner)) {
            if (w == self || w.level() != self.level()) continue;
            Vec3 c = w.getBoundingBox().getCenter();
            double t = c.subtract(from).dot(seg) / len2;
            if (t <= 0 || t >= 1) continue;
            if (from.add(seg.scale(t)).distanceToSqr(c) < 0.8 * 0.8) return true;
        }
        return false;
    }

    /** True if the owner stands near the shot line from {@code from} to {@code to}. */
    private static boolean ownerInLine(ServerPlayer owner, Vec3 from, Vec3 to) {
        Vec3 seg = to.subtract(from);
        double len2 = seg.lengthSqr();
        if (len2 < 1.0E-4) return false;
        Vec3 c = owner.getBoundingBox().getCenter();
        double t = Mth.clamp(c.subtract(from).dot(seg) / len2, 0, 1);
        return from.add(seg.scale(t)).distanceToSqr(c) < 1.3 * 1.3;
    }

    private int crystalShotAt = -100;

    /** 0.1.11.311 (P9): flies within shot of its End crystal and shoots it every {@link WingmanBoss#CRYSTAL_GAP} ticks. */
    void tickCrystal(EndCrystal c, ServerPlayer player) {
        Vec3 at = c.position().add(0, 1, 0);
        Vec3 away = self.position().subtract(at).multiply(1, 0, 1);
        Vec3 post = at.add(away.lengthSqr() < 1.0E-4 ? new Vec3(10, 3, 0) : away.normalize().scale(10).add(0, 3, 0));
        self.helm.steer(post, WingmanHelm.COMBAT, player);
        self.gaze.faceSmooth(at, 40);
        if (self.tickCount - crystalShotAt >= WingmanBoss.CRYSTAL_GAP && self.position().distanceToSqr(at) < 24 * 24 && self.hasLineOfSight(c)) {
            crystalShotAt = self.tickCount;
            self.count(WingmanEntity.DATA_SHOTS);
            WingmanBoss.shootCrystal(self, c);
        }
    }
}
