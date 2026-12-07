package com.miophas.singularity_iteration.common.util;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import org.jspecify.annotations.Nullable;

/** Equipment checks shared by the armor slots of machines and containers. */
public final class ArmorStacks {
    private ArmorStacks() {
    }

    public static @Nullable EquipmentSlot slot(ItemStack stack) {
        var equippable = stack.get(DataComponents.EQUIPPABLE);
        return equippable == null ? null : equippable.slot();
    }

    public static @Nullable EquipmentSlot armorSlot(ItemStack stack) {
        EquipmentSlot slot = slot(stack);
        if (slot == null || !slot.isArmor()) return null;
        ItemAttributeModifiers modifiers = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        return modifiers.modifiers().stream().anyMatch(entry -> entry.attribute().is(Attributes.ARMOR)) ? slot : null;
    }
}
