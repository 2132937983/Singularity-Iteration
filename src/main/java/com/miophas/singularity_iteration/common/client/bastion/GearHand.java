// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.bastion;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHandEvent;

/** 0.1.11.470 (BASTION): the own hand goes to meet what it is handed ({@link GearWallView}), and this is where it is known what it is drawn with. */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
final class GearHand {
    private GearHand() { }

    private static ItemStack drawn = ItemStack.EMPTY;
    private static float went;

    /** The hand was drawn with this in the last picture. */
    static boolean holds(ItemStack stack) { return drawn.is(stack.getItem()); }

    @SubscribeEvent(priority = EventPriority.LOW)
    static void hand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (event.getHand() == InteractionHand.MAIN_HAND) {
            drawn = event.getItemStack();
            went = drawn.isEmpty() ? GearWallView.reach(mc.player, event.getPartialTick()) : 0;
        }
        if (went <= 0) return;
        float s = (event.getHand() == InteractionHand.MAIN_HAND ? 1 : -1) * went;      // the other hand is drawn after it in the same space, and stays where it is
        event.getPoseStack().translate((mc.player.getMainArm() == HumanoidArm.RIGHT ? -.10F : .10F) * s, .10F * s, -.26F * s);
        if (event.getHand() == InteractionHand.OFF_HAND) went = 0;      // it may be drawn without the first
    }
}
