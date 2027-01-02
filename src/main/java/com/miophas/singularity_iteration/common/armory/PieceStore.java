// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import java.util.UUID;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** 0.1.11.470 (BASTION): a block beside the Armory from which a single piece flies to somebody, and to which it comes home: a stand or a gear wall. */
public interface PieceStore {
    @Nullable UUID owner();

    /** Puts {@code stack} where it belongs here; returns what had no place. */
    ItemStack storePiece(ArmoryPiece piece, ItemStack stack);

    /** Where {@code stack}, which was put away just now, flies to. */
    Vec3 mouth(ItemStack stack);
}
