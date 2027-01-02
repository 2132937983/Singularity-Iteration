// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.lattice;

import com.miophas.singularity_iteration.common.energy.sight.GridSight;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.tuning.SiTuningValues;
import com.miophas.singularity_iteration.common.util.BlockEditPermission;
import com.miophas.singularity_iteration.core.api.lattice.LatticeCategory;
import com.miophas.singularity_iteration.core.api.lattice.LatticeRegistry;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * 0.1.11.482: who may read a block in the lattice, and who may change it from afar. A machine has no owner, so the rule for reading is that of the eyes: near, and nothing in between; what is
 * behind a wall stays there. Changing asks for more: the protection of the place, the block itself, and the suit that can reach so far. The server asks all of it again for every click.
 */
public final class LatticeAccess {
    private LatticeAccess() { }

    /** Blocks at which a machine can be read: with the eyes alone or an instrument, and with a helmet that has the receiver built in. */
    public static final double READ = 24, READ_HELMET = 48;

    /** The helmet of a nano or quantum suit reads twice as far. Both sides ask this. */
    public static double range(Player player) {
        ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
        return SuitModules.isNanoPiece(head) || SuitModules.isQuantumPiece(head) || player.isCreative() ? READ_HELMET : READ;
    }

    /** The instrument, or a helmet that has one built in: the lines between the machines, not only the machines. */
    public static boolean traces(Player player) { return GridSight.able(player); }

    /** What a player can change from where he stands: with the quantum helmet all that he can read, without it what his hand reaches. */
    public static boolean reaches(Player player, BlockPos at) {
        ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
        return SuitModules.isQuantumPiece(head) || player.isCreative() || player.canInteractWithBlock(at, 1);
    }

    /** A large structure is read from farther away: near it one sees only a wall. */
    static double reading(Player player, BlockEntity be) {
        return LatticeRegistry.category(be) == LatticeCategory.STRUCTURE ? Math.max(range(player), SiTuningValues.SIGHT_RANGE.get()) : range(player);
    }

    public static boolean mayRead(ServerPlayer player, BlockEntity be) {
        return be.getLevel() == player.level() && !player.isSpectator() && player.isAlive() && sees(player, be.getBlockPos(), reading(player, be));
    }

    /** True when the block lies before his eyes: at most {@code far} away, and nothing that one cannot see through stands between. */
    public static boolean sees(ServerPlayer player, BlockPos at, double far) {
        Vec3 eye = player.getEyePosition(), to = at.getCenter();
        if (eye.distanceToSqr(to) > far * far || !player.level().isLoaded(at)) return false;
        var hit = player.level().clip(new ClipContext(eye, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(at);
    }

    static boolean mayChange(ServerPlayer player, BlockEntity be) {
        return reaches(player, be.getBlockPos()) && BlockEditPermission.canEdit(player, player.level(), be.getBlockPos(), null, player.getMainHandItem())
            && (!(be instanceof StatefulBlockEntity machine) || machine.maySet(player));
    }
}
