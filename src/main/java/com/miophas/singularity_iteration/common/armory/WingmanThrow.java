// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.core.runtime.state.ServerState;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.430: a blow throws the body it hits. The force follows the opponent, nobody sets it: what dies flies off, what lives is
 * thrown by the end of a combo, a heavy blow, a kick, a shove and a slam, and what cannot be shaken (a boss, 100 health and
 * more) stays where it is. A body hangs still for the hit-stop, flies, knocks over the mobs in its way, strikes walls, and lies
 * for a moment. While it does, it cannot strike.
 *
 * <p>The server only sets speeds: the flight, with its falls and collisions, is the mob's own movement. The clients see it tumble ({@link WingmanTumble}). A
 * living mob is not thrown again for {@link WingmanImpact#STAGGER_GRACE} ticks, and never towards the owner close by.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
public final class WingmanThrow {
    private WingmanThrow() {}

    /** Ticks a thrown mob lies before it can strike again; ticks after which a flight is given up; mobs one body knocks over. */
    public static final int LIES = 14;
    static final int LONGEST = 50, KNOCKS_OVER = 3;
    /** The least speed along the ground that a wall, and a mob in the way, feel; the least fall the ground feels. */
    static final double STRIKES = 0.3, FALLS = 0.3;
    private static final double KEEPS = 0.97, DRIVEN = 0.8;
    /** Blocks from the owner within which nothing is thrown their way. */
    static final double OWNER = 8;

    private static final class Flight {
        final WingmanEntity by;
        final LivingEntity body;
        final Vec3 speed;
        int hold, age, knocks;
        boolean walled;
        Vec3 last;

        Flight(WingmanEntity by, LivingEntity body, Vec3 speed, int hold, int knocks) {
            this.by = by;
            this.body = body;
            this.speed = this.last = speed;
            this.hold = hold;
            this.knocks = knocks;
        }
    }

    private static final List<Flight> FLIGHTS = ServerState.list();

    /** Blocks a tick away from the blow, up, and to the side the cut goes; null when this strike does not throw. */
    @Nullable
    static double[] force(WingmanStrikes.Action a, boolean kill) {
        double[] f = switch (a) {
            case MELEE_1 -> kill ? new double[]{0.3, 0.26, 0.3} : null;
            case MELEE_2 -> kill ? new double[]{0.3, 0.26, -0.3} : null;
            case MELEE_3 -> new double[]{0.42, 0.3, 0};
            case HEAVY -> new double[]{0.58, 0.32, 0};
            case KICK -> new double[]{0.68, 0.24, 0};
            case SHOVE -> new double[]{0.62, 0.22, 0};
            case DASH -> kill ? new double[]{0.52, 0.27, 0} : null;
            case SLAM_IMPACT -> new double[]{0.2, 0.46, 0};
            case UPPER -> new double[]{0.06, 0.62, 0};   // 0.1.11.431
            default -> null;
        };
        if (f != null && kill) for (int i = 0; i < 2; i++) f[i] *= 1.25;
        return f;
    }

    /** True for a body that a blow can throw at all. */
    public static boolean throwable(LivingEntity e) {
        return e instanceof Mob m && !m.isNoAi() && !WingmanImpact.unshaken(e) && !e.isNoGravity() && !(e instanceof FlyingMob) && !(e instanceof FlyingAnimal)
            && !e.isPassenger() && !e.isVehicle() && !e.isInWater() && !e.isInLava() && e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) < 1;
    }

    /** True while {@code e} hangs or flies. */
    public static boolean flying(LivingEntity e) {
        for (Flight f : FLIGHTS) if (f.body == e) return true;
        return false;
    }

    /** A strike of {@code w} landed on {@code victim}, which is {@link #ready}, pushing away from {@code from}: true when it is thrown (no other knockback then). */
    static boolean strike(WingmanEntity w, LivingEntity victim, WingmanStrikes.Action a, Vec3 from, int stop) {
        double[] f = force(a, !victim.isAlive());
        if (f == null) return false;
        Vec3 away = victim.position().subtract(from).multiply(1, 0, 1);
        away = away.lengthSqr() < 1.0E-4 ? w.getLookAngle().multiply(1, 0, 1).normalize() : away.normalize();
        Vec3 side = new Vec3(-away.z, 0, away.x);
        launch(w, victim, away.scale(f[0]).add(side.scale(f[2])).add(0, f[1], 0), stop, KNOCKS_OVER);
        return true;
    }

    /** A body may be thrown now: the dead always, the living not again at once. */
    static boolean ready(LivingEntity victim) {
        return WingmanConfig.stagger() && !victim.level().isClientSide && throwable(victim) && (!victim.isAlive() || WingmanImpact.fresh(victim));
    }

    /** {@code body} goes off at {@code speed} after {@code hold} ticks; a throw it is still in ends. */
    static void launch(WingmanEntity by, LivingEntity body, Vec3 speed, int hold, int knocks) {
        FLIGHTS.removeIf(f -> f.body == body);
        speed = spareOwner(by.ownerPlayer(), body, speed.scale(lightness(body)));
        body.resetFallDistance();
        Flight f = new Flight(by, body, speed, hold, knocks);
        FLIGHTS.add(f);
        if (body.isAlive()) WingmanImpact.floor(body, hold + LONGEST);
        WingmanImpact.send(by, body, WingmanImpact.THROWN, hold, speed);
        if (hold <= 0) release(f); else body.setDeltaMovement(Vec3.ZERO);
    }

    /** How much of a throw's speed {@code body} takes: 1, less for a broad one and with knockback resistance. */
    static double lightness(LivingEntity body) {
        return Mth.clamp(Math.sqrt(0.6 / body.getBbWidth()), 0.4, 1) * (1 - body.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
    }

    /** 0.1.11.431: where the feet of {@code body} are in {@code ticks}, if nothing is in its way. */
    static Vec3 ahead(LivingEntity body, int ticks) {
        Vec3 at = body.position(), v = body.getDeltaMovement();
        double keeps = 0.91;
        for (Flight f : FLIGHTS)
            if (f.body == body) {
                keeps = KEEPS;
                if (f.hold > 0) { v = f.speed; ticks -= f.hold; }
            }
        if (body.onGround() && v.y <= 0) return at;
        if (!throwable(body)) return at.add(v.scale(Math.min(ticks, 6)));   // 0.1.11.432: it walks or flies by itself
        for (int i = 0; i < ticks; i++) {
            at = at.add(v);
            v = new Vec3(v.x * keeps, (v.y - 0.08) * 0.98, v.z * keeps);
        }
        return at;
    }

    /** Without the part of {@code speed} that goes to the owner, when the owner is near. */
    static Vec3 spareOwner(@Nullable Player owner, LivingEntity body, Vec3 speed) {
        if (owner == null || owner.level() != body.level() || owner.distanceToSqr(body) > OWNER * OWNER) return speed;
        Vec3 to = owner.position().subtract(body.position()).multiply(1, 0, 1);
        if (to.lengthSqr() < 1.0E-4) return speed;
        to = to.normalize();
        double at = speed.x * to.x + speed.z * to.z;
        return at <= 0 ? speed : speed.subtract(to.scale(at * 1.2));
    }

    private static void release(Flight f) {
        f.body.setOnGround(false);
        move(f, f.speed);
    }

    private static void move(Flight f, Vec3 speed) {
        f.body.setDeltaMovement(speed);
        f.body.hasImpulse = true;
        f.body.hurtMarked = true;
        f.last = speed;
    }

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        if (FLIGHTS.isEmpty()) return;
        for (Flight f : new ArrayList<>(FLIGHTS)) if (!step(f)) FLIGHTS.remove(f);
    }

    /** One tick of a flight, after the body has moved: false when it is over. */
    private static boolean step(Flight f) {
        LivingEntity body = f.body;
        if (body.isRemoved() || body.isPassenger() || body.isInWater() || body.isInLava() || f.age > LONGEST) return false;
        if (f.hold > 0) {
            if (--f.hold == 0) release(f); else body.setDeltaMovement(Vec3.ZERO);
            return true;
        }
        f.age++;
        Vec3 was = f.last, now = body.getDeltaMovement();
        double flat = was.horizontalDistance();
        if (body.horizontalCollision && flat > STRIKES && !f.walled) {
            f.walled = true;
            Vec3 way = was.multiply(1 / flat, 0, 1 / flat), at = body.position().add(0, body.getBbHeight() * 0.5, 0).add(way.scale(body.getBbWidth() * 0.5));
            WingmanImpact.send(f.by, body, WingmanImpact.WALL, 0, at);
            sound(body, BlockPos.containing(at.add(way.scale(0.3))), 1.1F);
            move(f, new Vec3(-was.x * 0.2, Math.max(now.y, 0.04), -was.z * 0.2));
            return true;
        }
        // the air holds a walking mob back by a tenth a tick: a thrown body keeps its speed
        if (!body.onGround() && !f.walled) body.setDeltaMovement(was.x * KEEPS, now.y, was.z * KEEPS);
        if (f.knocks > 0 && flat > STRIKES) knockOver(f, was);
        if (body.onGround()) {
            if (-was.y > FALLS) {
                boolean driven = -was.y > DRIVEN;   // 0.1.11.431: the ground breaks under it
                WingmanImpact.send(f.by, body, WingmanImpact.GROUND, driven ? 1 : 0, body.position());
                sound(body, body.getOnPos(), driven ? 1.4F : 0.7F);
            }
            if (body.isAlive()) WingmanImpact.floor(body, LIES);
            return false;
        }
        f.last = body.getDeltaMovement();
        return true;
    }

    /** The mobs in the way of a body go down with it, slower; they knock nothing over themselves. */
    private static void knockOver(Flight f, Vec3 was) {
        for (Mob m : f.body.level().getEntitiesOfClass(Mob.class, f.body.getBoundingBox().inflate(0.15),
                m -> m != f.body && m instanceof Enemy && m.isAlive() && ready(m) && !flying(m) && !WingmanFriendly.spares(f.by.owner(), m))) {
            launch(f.by, m, new Vec3(was.x * 0.55, 0.2, was.z * 0.55), 0, 0);
            f.body.setDeltaMovement(f.body.getDeltaMovement().multiply(0.7, 1, 0.7));
            if (--f.knocks <= 0) return;
        }
    }

    private static void sound(LivingEntity body, BlockPos on, float volume) {
        BlockState state = body.level().getBlockState(on);
        if (state.isAir()) return;
        var type = state.getSoundType(body.level(), on, body);
        body.level().playSound(null, body.getX(), body.getY(), body.getZ(), type.getFallSound(), SoundSource.NEUTRAL, volume * type.getVolume(), 0.7F * type.getPitch());
    }
}
