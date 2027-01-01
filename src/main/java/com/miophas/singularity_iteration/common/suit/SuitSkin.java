// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

import com.miophas.singularity_iteration.common.armory.SuitCall;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/** 0.1.11.469: the one picture that all pieces of a suit share, for whoever draws worn armour by the way of the game ({@code armament/suit_*.png}, as the model that the client gives for it). */
public final class SuitSkin {
    private SuitSkin() {}

    private static final ResourceLocation NANO = id("nano"), QUANTUM = id("quantum"), ECLIPSE = id("eclipse");

    private static ResourceLocation id(String suit) { return ResourceLocation.fromNamespaceAndPath("mio_icif", "armament/suit_" + suit + ".png"); }

    public static ResourceLocation nano() { return NANO; }

    /** The frame in the chestplate of {@code wearer} says which of the two shells it is. */
    public static ResourceLocation quantum(@Nullable Entity wearer) { return wearer instanceof LivingEntity e && SuitCall.eclipse(e.getItemBySlot(EquipmentSlot.CHEST)) ? ECLIPSE : QUANTUM; }
}
