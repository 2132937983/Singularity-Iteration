// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.bastion;

import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * 0.1.11.470 (BASTION): whether a click of the use key is free for the lattice view. Everything that the game does with that key goes first: a block in reach that answers, a thing in the hand
 * that is used. Only a click that would have come to nothing is taken.
 */
enum SightHands {
    /** The click is free. */
    FREE,
    /** What is in a hand would be used. */
    FULL,
    /** What is before one answers itself. */
    TAKEN;

    /** Whether a class of blocks or of things says what the use key does with it. What cannot be read counts as yes. */
    private static final ClassValue<Boolean> ANSWERS = new ClassValue<>() {
        @Override protected Boolean computeValue(Class<?> type) {
            try {
                for (Class<?> c = type; c != null && c != Block.class && c != BlockBehaviour.class && c != Item.class; c = c.getSuperclass())
                    for (Method m : c.getDeclaredMethods()) if (Item.class.isAssignableFrom(type) ? m.getName().equals("use") : m.getName().equals("useWithoutItem") || m.getName().equals("useItemOn")) return true;
                return false;
            } catch (LinkageError | SecurityException e) {
                return true;
            }
        }
    };

    private static boolean used(ItemStack held) { return !held.isEmpty() && (held.has(DataComponents.FOOD) || ANSWERS.get(held.getItem().getClass())); }

    static SightHands now(Minecraft mc) {
        ItemStack main = mc.player.getItemInHand(InteractionHand.MAIN_HAND), off = mc.player.getItemInHand(InteractionHand.OFF_HAND);
        HitResult hit = mc.hitResult;
        if (hit == null || hit.getType() == HitResult.Type.MISS) return used(main) || used(off) ? FULL : FREE;
        if (!(hit instanceof BlockHitResult at)) return TAKEN;
        if (ANSWERS.get(mc.level.getBlockState(at.getBlockPos()).getBlock().getClass())) return TAKEN;
        return main.isEmpty() && off.isEmpty() ? FREE : FULL;      // a block would be placed, a tool would work on what is before it
    }
}
