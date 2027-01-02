// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.house;

import com.miophas.singularity_iteration.common.armory.ArmoryItemEnergy;
import com.miophas.singularity_iteration.common.bastion.plan.Asset;
import com.miophas.singularity_iteration.common.bastion.plan.Loadout;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.jetbrains.annotations.Nullable;

/** 0.1.11.470 (BASTION): a weapon or a tool as the plans see it ({@link Asset}), and the wish of a suit for one ({@link Loadout.Want}) as it lies on disk. */
public final class Gear {
    private Gear() { }

    public static Asset asset(ItemStack s, long number, long place) {
        Set<String> traits = new HashSet<>();
        for (var e : EnchantmentHelper.getEnchantmentsForCrafting(s).keySet()) traits.add(e.getRegisteredName());
        float charge = ArmoryItemEnergy.fraction(s), whole = s.isDamageableItem() ? 1 - (float) s.getDamageValue() / s.getMaxDamage() : 1;
        return new Asset(number, type(s), "", traits, charge < 0 ? 1 : charge, whole, !traits.isEmpty() || s.has(DataComponents.CUSTOM_NAME), place);
    }

    public static String type(ItemStack s) { return BuiltInRegistries.ITEM.getKey(s.getItem()).toString(); }

    /** This one; when it is not there, another one of its kind that can do the same. */
    public static Loadout.Want want(Asset a) { return new Loadout.Want(a.id(), a.type(), "", a.traits(), 0, Loadout.Swap.SAME, false); }

    public static CompoundTag write(Loadout.Want w) {
        CompoundTag t = new CompoundTag();
        t.putLong("Piece", w.piece());
        t.putString("Type", w.type());
        ListTag needs = new ListTag();
        for (String n : w.needs()) needs.add(StringTag.valueOf(n));
        if (!needs.isEmpty()) t.put("Needs", needs);
        return t;
    }

    /** Null: there is nothing to be made of it. */
    @Nullable
    public static Loadout.Want read(CompoundTag t) {
        if (t.getString("Type").isEmpty()) return null;
        Set<String> needs = new HashSet<>();
        for (Tag n : t.getList("Needs", Tag.TAG_STRING)) needs.add(n.getAsString());
        return new Loadout.Want(t.getLong("Piece"), t.getString("Type"), "", needs, 0, Loadout.Swap.SAME, false);
    }
}
