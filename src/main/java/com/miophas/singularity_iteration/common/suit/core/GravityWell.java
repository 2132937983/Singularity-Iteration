// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit.core;

import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.nano.NanoPackets;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumActions;
import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;

/**
 * The gravity well (0.1.11.447), the core action of the graviton bulwark: for {@link CoreConfig#wellTicks()} ticks the point in
 * view draws hostile creatures, items and experience together. It does no damage. A boss feels half of it, an anchored creature
 * nothing.
 */
public final class GravityWell {
    private GravityWell() {}

    static final double REACH = 12, HOLD = 1.2;

    private record Well(ServerLevel level, Vec3 at, double radius, long until, Predicate<Entity> drawn) {}
    private static final EntityState<Well> WELLS = EntityState.kept();

    static void open(ServerPlayer player) {
        if (!CoreEvents.pay(player, FrameCore.GRAVITON, CoreConfig.wellEu(), CoreConfig.wellCooldown())) return;
        boolean pvp = CoreConfig.wellVsPlayers();
        open(player, point(player), CoreConfig.wellRadius(), CoreConfig.wellTicks(), e -> drawn(e, player, pvp));
    }

    /** The well itself, the same for a player and a Wingman; who pays and what it draws is the caller's. {@link #tick} runs it. */
    public static void open(LivingEntity by, Vec3 at, float radius, int ticks, Predicate<Entity> drawn) {
        if (!(by.level() instanceof ServerLevel level)) return;
        WELLS.put(by, new Well(level, at, radius, level.getGameTime() + ticks, drawn));
        NanoPackets.broadcast(by, new NanoPackets.Fx(by.getId(), NanoPackets.FX_WELL, (float) at.x, (float) at.y, (float) at.z,
            radius, ticks, 0, new int[0], new float[0]), 128);
        level.playSound(null, at.x, at.y, at.z, mio_icif_sounds.GRAVITY_WELL.get(), by.getSoundSource(), 1.0F, 1.0F);
    }

    /** The point in view: a creature, the face of a block, or the end of the reach. */
    private static Vec3 point(ServerPlayer player) {
        Vec3 eye = player.getEyePosition(), look = player.getViewVector(1.0F), end = eye.add(look.scale(REACH));
        var block = player.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (block.getType() != HitResult.Type.MISS) end = block.getLocation().subtract(look.scale(0.6));
        var hit = ProjectileUtil.getEntityHitResult(player.level(), player, eye, end, new AABB(eye, end).inflate(1), e -> e instanceof LivingEntity && e.isAlive(), 0.3F);
        return hit == null ? end : hit.getEntity().getBoundingBox().getCenter();
    }

    /** Server, each tick of whoever opened one. */
    public static void tick(LivingEntity by) {
        Well well = WELLS.get(by);
        if (well == null) return;
        Level level = by.level();
        if (level != well.level() || level.getGameTime() >= well.until() || !by.isAlive()) { WELLS.remove(by); return; }
        double r = well.radius();
        for (Entity e : level.getEntities(by, new AABB(well.at(), well.at()).inflate(r), e -> e.isAlive() && well.drawn().test(e))) {
            Vec3 to = well.at().subtract(e.getBoundingBox().getCenter());
            double d = to.length();
            if (d > r) continue;
            double force = e.getType().is(Tags.EntityTypes.BOSSES) ? 0.5 : 1;
            // strong at the rim, a hold in the middle, never faster than the way that is left
            Vec3 pull = d < 1.0E-3 ? Vec3.ZERO : to.scale(Math.min(d, 0.16 + 0.10 * d / r) / d * force);
            Vec3 v = e.getDeltaMovement();
            e.setDeltaMovement(d < HOLD ? v.scale(1 - 0.5 * force).add(pull.scale(0.5)) : v.scale(1 - 0.2 * force).add(pull));
            if (e instanceof LivingEntity living) living.fallDistance = 0;
            e.hurtMarked = true;
        }
    }

    private static boolean drawn(Entity e, ServerPlayer player, boolean pvp) {
        // other mods mark items that must stay where they are (on a conveyor, in a machine)
        if (e instanceof ItemEntity) return !e.getPersistentData().getBoolean("PreventRemoteMovement");
        return e instanceof ExperienceOrb || e instanceof LivingEntity living && !FrameCores.anchored(living) && QuantumActions.affects(living, player, pvp);
    }
}
