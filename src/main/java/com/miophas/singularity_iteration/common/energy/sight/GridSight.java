// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.energy.sight;

import com.miophas.singularity_iteration.common.item.tools.mio_icif_eu_meter;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.tuning.SiTuningValues;
import com.miophas.singularity_iteration.core.runtime.energy.GridView;
import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.478: the grid view on the server: what a player with the eyes for it sees of the cables round him ({@link GridView}).
 * It tells what an EU meter would tell him at every cable and block, and nothing that is farther away than the configured
 * distance.
 */
public final class GridSight {
    private GridSight() { }

    private static final EntityState<GridView> VIEW = EntityState.perLife();

    /** An EU meter anywhere on him, or the helmet of a nano or quantum suit, which has one built in. Both sides ask this. */
    public static boolean able(Player player) {
        ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
        if (SuitModules.isNanoPiece(head) || SuitModules.isQuantumPiece(head) || player.isCreative()) return true;
        if (player.getOffhandItem().getItem() instanceof mio_icif_eu_meter) return true;
        for (ItemStack stack : player.getInventory().items) if (stack.getItem() instanceof mio_icif_eu_meter) return true;
        return false;
    }

    /** {@code fresh}: the client knows nothing yet. Null: nothing has changed since the last answer. */
    public static @Nullable GridView.Frame look(ServerPlayer player, boolean fresh) {
        int reach = player.isSpectator() || !able(player) ? 0 : SiTuningValues.GRID_VIEW_RANGE.get();
        return VIEW.getOrCreate(player, GridView::new).look(player.serverLevel(), player.blockPosition(), reach, fresh);
    }
}
