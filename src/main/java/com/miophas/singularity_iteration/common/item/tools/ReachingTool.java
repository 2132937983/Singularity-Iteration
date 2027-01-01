// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.item.tools;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

/**
 * 0.1.11.464: a tool whose one blow or use takes more than one block. What it says here is drawn round those blocks; it has to ask the same
 * rules as the blow itself, so that the lines never promise what does not happen.
 */
public interface ReachingTool {
    /** The blocks that one blow (or use) at {@code hit} would take now, the one that is looked at among them; empty: only that one, or none. Cheap enough for a few times a second. */
    List<BlockPos> reach(Level level, Player player, ItemStack stack, BlockHitResult hit);
}
