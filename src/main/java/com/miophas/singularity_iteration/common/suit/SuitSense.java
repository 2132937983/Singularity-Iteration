// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.NetworkWalker;
import com.miophas.singularity_iteration.common.suit.nano.NanoCoreState;
import com.miophas.singularity_iteration.common.suit.rule.AutoScheme;
import com.miophas.singularity_iteration.common.suit.rule.Duty;
import com.miophas.singularity_iteration.core.api.item.IWeaponItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.MinecartTNT;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * What is around the wearer, once a second (0.1.11.447): which units have work ({@link Duty}), and what the automatic scheme
 * goes by. Only what a worn unit or a reflex asks for is looked up.
 */
public final class SuitSense {
    private SuitSense() {}

    /** Creatures farther than this give no unit work. */
    static final double RANGE = 48;

    /** The scene as a mask of {@link Duty#bit}. {@code asked}: the duties that somebody needs an answer to. */
    static int look(ServerPlayer player, SuitProfile p, int asked) {
        int scene = 0;
        boolean moved = moved(player, p);
        if (moved) scene |= Duty.MOVING.bit() | Duty.SURVEY.bit();
        int beings = Duty.CREATURES.bit() | Duty.HOSTILES.bit() | Duty.SURVEY.bit();
        if ((asked & beings) != 0) scene |= beings(player);
        if ((asked & Duty.AIMING.bit()) != 0 && (shoots(player.getMainHandItem()) || shoots(player.getOffhandItem()))) scene |= Duty.AIMING.bit();
        if ((asked & Duty.GRID.bit()) != 0 && gridNear(player)) scene |= Duty.GRID.bit();
        if ((asked & Duty.HEAT.bit()) != 0 && heat(player)) scene |= Duty.HEAT.bit();
        return scene;
    }

    private static boolean moved(ServerPlayer player, SuitProfile p) {
        double dx = player.getX() - p.lastX, dy = player.getY() - p.lastY, dz = player.getZ() - p.lastZ;
        p.lastX = player.getX();
        p.lastY = player.getY();
        p.lastZ = player.getZ();
        return Double.isNaN(dx) || dx * dx + dy * dy + dz * dz > 0.25;
    }

    private static int beings(ServerPlayer player) {
        int found = 0, all = Duty.CREATURES.bit() | Duty.HOSTILES.bit() | Duty.SURVEY.bit();
        for (var e : player.serverLevel().getEntities(player, player.getBoundingBox().inflate(RANGE),
                e -> e.isAlive() && (e instanceof LivingEntity && !(e instanceof ArmorStand) && !e.isSpectator() || e instanceof PrimedTnt || e instanceof MinecartTNT))) {
            boolean living = e instanceof LivingEntity;
            if (living) found |= Duty.CREATURES.bit() | Duty.SURVEY.bit();
            if (!living || e instanceof Enemy || e instanceof net.minecraft.world.entity.Mob mob && mob.getTarget() == player) found |= Duty.HOSTILES.bit();
            if (found == all) break;
        }
        return found;
    }

    /** A weapon whose shots the fire control can lead. */
    static boolean shoots(ItemStack stack) {
        return stack.getItem() instanceof ProjectileWeaponItem || stack.getItem() instanceof TridentItem
            || stack.getItem() instanceof IWeaponItem weapon && weapon.isRanged();
    }

    private static boolean gridNear(ServerPlayer player) {
        LevelChunk chunk = player.serverLevel().getChunkSource().getChunkNow(player.chunkPosition().x, player.chunkPosition().z);
        if (chunk == null) return false;
        int seen = 0;
        for (BlockEntity be : chunk.getBlockEntities().values()) {
            if (++seen > 512) return true;                       // a chunk this full is worth reading
            if (NetworkWalker.isConductor(be) || NetworkWalker.categorize(be) != null) return true;
        }
        return false;
    }

    private static boolean heat(ServerPlayer player) {
        NanoCoreState s = player.getExistingDataOrNull(SuitRegistry.NANO_CORE);
        return s != null && s.heat > 0 || player.isOnFire() || player.isInLava() || player.getTicksFrozen() > 0 || player.isInPowderSnow;
    }

    /** From here a hostile creature counts for the automatic scheme, when the wearer can see it; one that hunts the wearer always. */
    static final double SCENE_RANGE = 16;

    /** Something the wearer fights: a monster, a creature that hunts the wearer, or a player. */
    public static boolean hostile(LivingEntity e, Player wearer) {
        return e instanceof Enemy || e instanceof Player || e instanceof Mob mob && mob.getTarget() == wearer;
    }

    private static boolean threatened(ServerPlayer player) {
        return !player.serverLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(SCENE_RANGE),
            m -> m.isAlive() && (m.getTarget() == player || m instanceof Enemy && player.hasLineOfSight(m))).isEmpty();
    }

    /** What the automatic scheme goes by. */
    static AutoScheme.Scene scene(ServerPlayer player, SuitProfile p, long now) {
        ItemStack hand = player.getMainHandItem();
        return new AutoScheme.Scene(p.isFighting(now), player.getAbilities().flying || player.isFallFlying(), player.isShiftKeyDown(),
            threatened(player), tool(hand));
    }

    /** A tool that breaks blocks, of any mod. */
    public static boolean tool(ItemStack stack) { return stack.getItem() instanceof DiggerItem || stack.is(ItemTags.MINING_ENCHANTABLE); }
}
