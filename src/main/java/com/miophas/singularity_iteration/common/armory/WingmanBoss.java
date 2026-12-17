// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import java.lang.ref.WeakReference;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * 0.1.11.311 (Wingman audit P9): the squad in a boss fight. With a boss within {@link #RADIUS} of the owner the leash grows to
 * {@link #LEASH}, the ranged Wingmen circle the boss at {@link #ORBIT} and shoot the End crystals first (one crystal each), the
 * melee Wingmen go in only while the boss is open (the dragon perched, the Wither before its armour) and else stay by the
 * owner. The Warden is no boss here: the Wingmen leave it alone unless the owner names it.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
public final class WingmanBoss {
    private WingmanBoss() {}

    public static final double RADIUS = 48, LEASH = 64, ORBIT = 14, CRYSTAL_REACH = 56;
    /** Ticks between two shots at a crystal; the damage of one. */
    public static final int CRYSTAL_GAP = 30;

    /** 0.1.11.320 (review 4): the boss weakly held (a strong one kept a boss, and its whole level, after the world was left). */
    private record Seen(long at, WeakReference<LivingEntity> boss) {}

    private static final Map<UUID, Seen> NEAR = new HashMap<>();
    private static final Map<EndCrystal, WingmanEntity> CLAIMS = new WeakHashMap<>();

    /** A boss: the dragon, the Wither, an elder guardian, or a creature of the bosses tag; never the Warden. */
    public static boolean isBoss(@Nullable LivingEntity e) {
        if (e == null || e instanceof Warden) return false;
        return e instanceof EnderDragon || e instanceof WitherBoss || e instanceof ElderGuardian || e.getType().is(Tags.EntityTypes.BOSSES);
    }

    /** The boss within {@link #RADIUS} of {@code owner}, looked up once a second. */
    @Nullable
    public static LivingEntity near(@Nullable ServerPlayer owner) {
        if (owner == null) return null;
        long now = owner.serverLevel().getGameTime();
        Seen seen = NEAR.get(owner.getUUID());
        if (seen != null && now - seen.at < 20 && now >= seen.at) {
            LivingEntity b = seen.boss.get();
            return b != null && b.isAlive() && b.level() == owner.level() ? b : null;
        }
        LivingEntity best = null;
        double bestD = RADIUS * RADIUS;
        for (LivingEntity e : owner.serverLevel().getEntitiesOfClass(LivingEntity.class, owner.getBoundingBox().inflate(RADIUS), WingmanBoss::isBoss)) {
            if (!e.isAlive()) continue;
            double d = e.distanceToSqr(owner);
            if (d < bestD) { bestD = d; best = e; }
        }
        if (NEAR.size() > 256) NEAR.clear();
        NEAR.put(owner.getUUID(), new Seen(now, new WeakReference<>(best)));
        return best;
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) { NEAR.remove(event.getEntity().getUUID()); }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) { NEAR.clear(); CLAIMS.clear(); }

    /** The owner leash: {@link #LEASH} in a boss fight, else the configured one. */
    public static double leash(@Nullable ServerPlayer owner) {
        return near(owner) != null ? Math.max(LEASH, WingmanConfig.leash()) : WingmanConfig.leash();
    }

    /** True while melee Wingmen may go at {@code boss}: the dragon perched on its fountain, the Wither before its armour. */
    public static boolean open(LivingEntity boss) {
        if (boss instanceof EnderDragon d) return d.getPhaseManager().getCurrentPhase().isSitting();
        if (boss instanceof WitherBoss w) return !w.isPowered();
        return true;
    }

    /** The station of a ranged Wingman round {@code boss}: on a ring of {@link #ORBIT}, its own place by its slot, turning. */
    public static Vec3 orbit(WingmanEntity w, LivingEntity boss, int slot, int count) {
        double a = w.tickCount * 0.015 + slot * Math.PI * 2 / Math.max(1, count);
        Vec3 c = boss.position();
        return new Vec3(c.x + Math.cos(a) * ORBIT, c.y + Math.max(4, boss.getBbHeight() * 0.6), c.z + Math.sin(a) * ORBIT);
    }

    /** The crystal {@code w} shoots: its own claim, else the nearest free one within {@link #CRYSTAL_REACH}; null when none. */
    @Nullable
    static EndCrystal crystal(WingmanEntity w, LivingEntity boss) {
        if (!(boss instanceof EnderDragon)) return null;
        for (Map.Entry<EndCrystal, WingmanEntity> e : CLAIMS.entrySet())
            if (e.getValue() == w) {
                if (e.getKey().isAlive() && !e.getKey().isRemoved()) return e.getKey();
                CLAIMS.remove(e.getKey());
                break;
            }
        CLAIMS.values().removeIf(c -> !c.isAlive() || c.isRemoved());
        EndCrystal best = null;
        double bestD = CRYSTAL_REACH * CRYSTAL_REACH;
        for (EndCrystal c : w.level().getEntitiesOfClass(EndCrystal.class, w.getBoundingBox().inflate(CRYSTAL_REACH))) {
            if (!c.isAlive() || CLAIMS.containsKey(c)) continue;
            double d = c.distanceToSqr(w);
            if (d < bestD) { bestD = d; best = c; }
        }
        if (best != null) CLAIMS.put(best, w);
        return best;
    }

    /** A shot at a crystal: a line of sparks from the muzzle and the crystal's hit (one hit breaks it). */
    static void shootCrystal(WingmanEntity w, EndCrystal c) {
        if (!(w.level() instanceof ServerLevel level)) return;
        Vec3 from = w.getEyePosition(), to = c.position().add(0, 1, 0);
        Vec3 step = to.subtract(from);
        int n = (int) Math.min(40, step.length() / 1.5);
        for (int i = 1; i <= n; i++) {
            Vec3 p = from.add(step.scale(i / (double) n));
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
        level.playSound(null, w.getX(), w.getY(), w.getZ(), SoundEvents.CROSSBOW_SHOOT, SoundSource.NEUTRAL, 0.8F, 1.4F);
        c.hurt(w.damageSources().mobAttack(w), 1);
    }
}
