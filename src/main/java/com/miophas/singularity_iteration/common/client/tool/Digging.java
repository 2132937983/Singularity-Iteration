// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.tool;

import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** What a player digs in, as a client can tell. 0.1.11.464: taken out of {@link ToolMotor}, so that the motor that is heard and the one that is seen run by the same. */
public final class Digging {
    private Digging() {}

    /** A motor runs on this many ticks after the last moment of digging: a tunnel is one run. */
    public static final int HOLD = 8;

    /** The arm of a player at the last look, one for each who asks. */
    public static final class Arm {
        private boolean swings;
        private int time;
    }

    /** Ask once a tick. Null: the player does not dig. */
    @Nullable
    public static BlockState block(Player p, Arm arm) {
        Minecraft mc = Minecraft.getInstance();
        return p == mc.player ? own(mc) : other(p, arm);
    }

    /** What the own player digs in now. A block that breaks at once is never "being destroyed". */
    @Nullable
    private static BlockState own(Minecraft mc) {
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return null;
        BlockPos pos = hit.getBlockPos();
        BlockState state = mc.level.getBlockState(pos);
        boolean digs = mc.gameMode.isDestroying() || mc.screen == null && mc.options.keyAttack.isDown()
            && !mc.player.blockActionRestricted(mc.level, pos, mc.gameMode.getPlayerMode()) && state.getDestroyProgress(mc.player, mc.level, pos) >= 1;
        return digs ? state : null;
    }

    /** What another player digs in: the arm that swings starts again before it is through. A single blow does not. */
    @Nullable
    private static BlockState other(Player p, Arm arm) {
        boolean swings = p.swinging && p.swingingArm == InteractionHand.MAIN_HAND, again = swings && arm.swings && p.swingTime < arm.time;
        arm.swings = swings;
        arm.time = p.swingTime;
        return again && p.pick(p.blockInteractionRange(), 1, false) instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
            ? p.level().getBlockState(hit.getBlockPos()) : null;
    }
}
