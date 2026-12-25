// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.armory.mind.Avoid;
import com.miophas.singularity_iteration.common.armory.mind.FlightLaw;
import com.miophas.singularity_iteration.common.armory.mind.Kit;
import com.miophas.singularity_iteration.common.armory.mind.V3;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What a Wingman has to know of the world before it fights: which creatures are enemies, which are left in peace, which its weapon does
 * nothing to; cover, a creeper about to blow up, and a free way for a short burst. Whom the squad fights and from where is the
 * business of its mind ({@link WingmanSquad}, package {@code mind}; until 0.1.11.444 each Wingman scored the targets for itself here).
 */
public final class WingmanTactics {
    private WingmanTactics() {}

    /** An owner below this health fraction is in danger. */
    static final float OWNER_LOW = 0.4F;

    /**
     * 0.1.11.307 (audit C1, decision two): a neutral creature that is not angry at the owner or one of the owner's Wingmen.
     * Zombified piglins, endermen, wolves, bees, polar bears... ({@link NeutralMob}) and piglins (they hunt players without
     * gold, which their target shows).
     */
    public static boolean calm(LivingEntity e, ServerPlayer owner) {
        if (!(e instanceof NeutralMob) && !(e instanceof Piglin)) return false;
        if (e instanceof NeutralMob n && n.isAngryAt(owner)) return false;
        return !(e instanceof Mob m && hunts(m, owner));
    }

    /** True when {@code m} goes for the owner or one of the owner's Wingmen. */
    static boolean hunts(Mob m, ServerPlayer owner) {
        LivingEntity t = m.getTarget();
        return t == owner || t instanceof WingmanEntity w && owner.getUUID().equals(w.owner());
    }

    /**
     * 0.1.11.307 (audit C13 to C15): false for a creature the squad leaves alone unless the owner called it or it fights: a Warden (only
     * when called: it shoots down the squad and its noise brings it to the owner), a creature without a will of its own to fight here
     * (a zombie villager being cured, one with a name, on a lead, in a boat or cart: farms, pets, displays).
     */
    static boolean meddles(LivingEntity e, boolean called, boolean fights) {
        if (called) return true;
        if (e instanceof Warden) return false;
        if (fights) return true;
        if (e.isInvulnerable() || e instanceof Mob m && m.isLeashed() || e.hasCustomName()) return false;
        if (e instanceof ZombieVillager z && z.isConverting()) return false;
        return !(e.isPassenger() && !(e.getVehicle() instanceof LivingEntity));
    }

    /** False for a creature the weapon of {@code w} does nothing to: an enderman steps out of the way of every shot (it tries when the owner calls), the armour of a charged Wither turns arrows. */
    static boolean fits(WingmanEntity w, LivingEntity e, boolean called) {
        if (e instanceof EnderMan) return called || w.combat.weaponKind() != WingmanCombat.WeaponKind.RANGED || w.tickCount < w.upkeep.dryUntil;
        return !(e instanceof WitherBoss wither && wither.isPowered() && w.getMainHandItem().getItem() instanceof ProjectileWeaponItem);
    }

    // ------------------------------------------------------------------ positions

    /**
     * 0.1.11.229 (decision seven A): the side a Wingman standing at {@code feet} leans out of its cover to shoot at
     * {@code target}: 0 without cover (no block at the waist a block towards the target), 1 to its left, 2 to its right (the
     * side that is open at the waist; the right when both are).
     */
    static byte coverSide(Level level, Vec3 feet, Vec3 target) {
        Vec3 d = new Vec3(target.x - feet.x, 0, target.z - feet.z);
        if (d.lengthSqr() < 1.0E-4) return 0;
        d = d.normalize();
        Vec3 waist = feet.add(0, 0.6, 0);
        if (!solid(level, waist.add(d))) return 0;
        Vec3 right = new Vec3(-d.z, 0, d.x);
        if (!solid(level, waist.add(right.scale(0.9)).add(d))) return 2;
        if (!solid(level, waist.add(right.scale(-0.9)).add(d))) return 1;
        return 0;
    }

    private static boolean solid(Level level, Vec3 p) {
        BlockPos b = BlockPos.containing(p);
        return level.isLoaded(b) && !level.getBlockState(b).getCollisionShape(level, b).isEmpty();
    }

    /** Room for the Wingman's body at {@code p} (two blocks of air). */
    static boolean free(Level level, Vec3 p) {
        BlockPos feet = BlockPos.containing(p);
        if (!level.isLoaded(feet)) return false;
        return level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
            && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty();
    }

    // ------------------------------------------------------------------ evasion and avoidance

    /** Nearest hostile mob (other than the target of a melee pass) within {@code radius}, or null. */
    @Nullable
    static Mob danger(WingmanEntity self, double radius) {
        Mob best = null;
        double bestD = radius * radius;
        for (Mob mob : self.level().getEntitiesOfClass(Mob.class, self.getBoundingBox().inflate(radius),
                m -> m instanceof Enemy && m.isAlive() && !self.isAlliedTo(m))) {
            double d = mob.distanceToSqr(self);
            if (d < bestD) { bestD = d; best = mob; }
        }
        return best;
    }

    /** Nearest fusing Creeper within {@code radius} (so Wingmen can thruster-boost clear of the blast), or null. */
    @Nullable
    static Creeper fusingCreeper(WingmanEntity self, double radius) {
        Creeper best = null;
        double bestD = radius * radius;
        for (Creeper c : self.level().getEntitiesOfClass(Creeper.class, self.getBoundingBox().inflate(radius),
                cr -> cr.isAlive() && (cr.isIgnited() || cr.getSwellDir() > 0))) {
            double d = c.distanceToSqr(self);
            if (d < bestD) { bestD = d; best = c; }
        }
        return best;
    }

    /** Interest lost per unit of upward direction in a tunnel and in a room (the open sky costs nothing). */
    static final double UP_COST_TUNNEL = 0.45, UP_COST_INDOOR = 0.2;

    /** How little {@code w} likes to climb where it is. */
    static double upCost(WingmanEntity w) {
        WingmanSpace.Room room = WingmanSpace.of(w);
        return (room.kind() == WingmanSpace.Kind.TUNNEL ? UP_COST_TUNNEL : room.kind() == WingmanSpace.Kind.INDOOR ? UP_COST_INDOOR : 0) + (room.headroom() < 1 ? 0.5 : 0);
    }

    /**
     * The velocity {@code want} of a burst (a boost, a dash, a skate) as the body can fly it ({@link Avoid}): the same when the way is
     * free, else the best way beside it, slower, or a stop when there is none.
     */
    static Vec3 avoid(WingmanEntity self, Vec3 want) {
        double speed = want.length();
        if (speed < 0.01) { WingmanNavDebug.record(self, WingmanNavDebug.Probe.CLEAR); return want; }
        Avoid avoid = new Avoid(WingmanSquad.BUDGET);
        V3 w = WingmanGround.v3(want);
        Kit kit = self.work.kit();
        V3 v = avoid.steer(self.helm.land, WingmanGround.v3(self.position()), V3.ZERO, w, new FlightLaw.Limits(speed, kit.thrust(), kit.brake(), kit.side()),
            Math.max(4, speed * 4), upCost(self), self.level().getGameTime());
        double cos = v.len() < 1.0E-4 ? 0 : v.dot(w) / (v.len() * speed);
        WingmanNavDebug.record(self, avoid.blocked() ? WingmanNavDebug.Probe.BLOCKED : cos > 0.999 ? WingmanNavDebug.Probe.CLEAR
            : v.unit().y() > w.unit().y() + 0.15 ? WingmanNavDebug.Probe.CLIMB : v.unit().y() < w.unit().y() - 0.15 ? WingmanNavDebug.Probe.DUCK : WingmanNavDebug.Probe.SLIDE);
        return WingmanGround.vec(v);
    }
}
