// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.core.FrameCore;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** The installed frame sets the shell. Charge, thrust and the switch for external mounts only affect its equipment. */
public final class SuitShell {
    private SuitShell() {}

    public static boolean apex(@Nullable LivingEntity wearer) {
        return wearer != null && apexChest(wearer.getItemBySlot(EquipmentSlot.CHEST));
    }

    public static boolean apexChest(ItemStack chest) {
        if (!SuitModules.isQuantumPiece(chest) || SuitModules.slotOf(chest) != EquipmentSlot.CHEST) return false;
        FrameCore core = FrameCores.core(chest);
        return core == FrameCore.PROPULSION || core == FrameCore.GRAVITON;
    }

    /** Only the four live quantum models take a second mesh. Both meshes sample the same piece atlas. */
    public enum Piece {
        HELMET("helmet"), CHEST("chestplate"), LEGS("leggings"), FEET("boots");

        public final String base;
        public final String apex;

        Piece(String name) {
            base = "armor_models/quantum_" + name + ".json";
            apex = "armor_models/quantum_apex_" + name + ".json";
        }

        /** Called once when constructing a model. Legacy shells, modules and arbitrary resource packs stay independent. */
        @Nullable
        public static Piece forPath(String path) {
            for (Piece piece : values()) if (piece.base.equals(path)) return piece;
            return null;
        }

        /** A chest in transit owns its core even before it arrives. Other pieces follow the target's frame. */
        public boolean useApex(boolean chestInHand, boolean wornFrame) {
            return this == CHEST ? chestInHand : wornFrame;
        }
    }
}
