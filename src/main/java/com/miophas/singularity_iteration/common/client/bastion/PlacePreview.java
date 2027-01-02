// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.bastion;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.bastion.block.BastionModuleItem;
import com.miophas.singularity_iteration.common.bastion.build.Stand;
import com.miophas.singularity_iteration.common.bastion.view.Marks;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;

/** 0.1.11.470 (BASTION): where the module in the hand will stand: its edges, and the eight corners closing on it when the place is a new one. White: it fits; red: something is in the way. */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
final class PlacePreview {
    private PlacePreview() { }

    private static final float CLOSE_MS = 180;
    private static Stand last;
    private static long since;

    @SubscribeEvent
    static void draw(RenderHighlightEvent.Block event) {
        Player player = Minecraft.getInstance().player;
        if (player == null || player.isSpectator()) return;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.isEmpty()) continue;
            if (!(stack.getItem() instanceof BastionModuleItem item)) { if (hand == InteractionHand.MAIN_HAND) continue; return; }
            BlockPlaceContext context = new BlockPlaceContext(player, hand, stack, event.getTarget());
            BastionModuleItem.Place place = item.find(context);
            long now = Util.getMillis();
            if (!place.stand().equals(last)) { last = place.stand(); since = now; }
            float closed = FcsClientConfig.latticeView() == LatticeView.OFF ? -1 : (now - since) / CLOSE_MS;
            LatticePainter.paint(Marks.stand(place.stand(), place.fits(player.level(), player, context), closed), List.of(), event.getPoseStack(), event.getMultiBufferSource(), event.getCamera());
            return;
        }
    }
}
