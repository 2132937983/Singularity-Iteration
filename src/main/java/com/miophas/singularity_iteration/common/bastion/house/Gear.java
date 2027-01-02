// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.house;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.armory.ArmoryItemEnergy;
import com.miophas.singularity_iteration.common.bastion.plan.Asset;
import com.miophas.singularity_iteration.common.bastion.plan.Loadout;
import com.miophas.singularity_iteration.common.bastion.plan.Nature;
import com.miophas.singularity_iteration.common.item.tools.AbstractEnergyGun;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.core.api.item.IAirCannonItem;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.jetbrains.annotations.Nullable;

/** 0.1.11.470 (BASTION): a weapon or a tool as the plans see it ({@link Asset}), and the wish of a suit for one ({@link Loadout.Want}) as it lies on disk. */
public final class Gear {
    private Gear() { }

    private static final Map<String, TagKey<Item>> FAMILIES = Map.of("pickaxe", ItemTags.PICKAXES, "axe", ItemTags.AXES, "shovel", ItemTags.SHOVELS, "hoe", ItemTags.HOES, "sword", ItemTags.SWORDS);

    public static Asset asset(ItemStack s, long number, long place) {
        Nature n = nature(s);
        float charge = ArmoryItemEnergy.fraction(s), whole = s.isDamageableItem() ? 1 - (float) s.getDamageValue() / s.getMaxDamage() : 1;
        return new Asset(number, type(s), family(s), n.traits(), charge < 0 ? 1 : charge, whole, n.care(), place);
    }

    /** What sets {@code s} apart from one that has just been made. */
    public static Nature nature(ItemStack s) {
        Map<String, Integer> traits = new HashMap<>();
        for (var e : EnchantmentHelper.getEnchantmentsForCrafting(s).entrySet()) traits.put(e.getKey().getRegisteredName(), e.getIntValue());
        Set<String> components = new HashSet<>();
        for (var e : s.getComponentsPatch().entrySet()) components.add(String.valueOf(BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(e.getKey())));
        Map<String, Boolean> data = new HashMap<>();
        CompoundTag tag = s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        for (String k : tag.getAllKeys()) data.put(k, tag.get(k) instanceof NumericTag);
        return Nature.of(components, data, traits, Singularity_Iteration.MOD_ID.equals(BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace()));
    }

    /** 0.1.11.486: what it is for: somebody is to be hit with it. */
    public static boolean weapon(ItemStack s) {
        return s.is(ItemTags.SWORDS) || s.is(ItemTags.BOW_ENCHANTABLE) || s.is(ItemTags.CROSSBOW_ENCHANTABLE) || s.is(ItemTags.TRIDENT_ENCHANTABLE) || s.is(ItemTags.MACE_ENCHANTABLE)
            || s.getItem() instanceof ProjectileWeaponItem || s.getItem() instanceof AbstractEnergyGun || s.getItem() instanceof IAirCannonItem;
    }

    /** What one hears when it is in the hand. */
    public static SoundEvent ready(ItemStack s) { return (weapon(s) ? mio_icif_sounds.HANDHELD_READY_WEAPON : mio_icif_sounds.HANDHELD_READY_TOOL).get(); }

    public static String type(ItemStack s) { return BuiltInRegistries.ITEM.getKey(s.getItem()).toString(); }

    /** What it is good for, empty: nobody has said. */
    public static String family(ItemStack s) {
        for (var f : FAMILIES.entrySet()) if (s.is(f.getValue())) return f.getKey();
        return "";
    }

    public static CompoundTag write(Loadout.Want w) {
        CompoundTag t = new CompoundTag();
        t.putLong("Piece", w.piece());
        t.putString("Type", w.type());
        if (!w.family().isEmpty()) t.putString("Family", w.family());
        ListTag needs = new ListTag();
        List<Integer> levels = new ArrayList<>();
        for (var n : w.needs().entrySet()) { needs.add(StringTag.valueOf(n.getKey())); levels.add(n.getValue()); }
        if (!needs.isEmpty()) { t.put("Needs", needs); t.putIntArray("Levels", levels); }
        t.putString("Swap", w.swap().name());
        if (!w.spares().isEmpty()) t.putLongArray("Spares", List.copyOf(w.spares()));
        if (w.slot() >= 0) t.putInt("Slot", w.slot());
        return t;
    }

    /** Null: there is nothing to be made of it. A wish of 0.1.11.479 or before says neither how well nor how far it may be replaced: an enchanted one is replaced by nothing then. */
    @Nullable
    public static Loadout.Want read(CompoundTag t) {
        if (t.getString("Type").isEmpty()) return null;
        Map<String, Integer> needs = new HashMap<>();
        int[] levels = t.getIntArray("Levels");
        ListTag names = t.getList("Needs", Tag.TAG_STRING);
        for (int i = 0; i < names.size(); i++) needs.put(names.getString(i), i < levels.length ? levels[i] : 1);
        Loadout.Swap swap = needs.isEmpty() ? Loadout.Swap.SAME : Loadout.Swap.THIS;
        for (Loadout.Swap s : Loadout.Swap.values()) if (s.name().equals(t.getString("Swap"))) swap = s;
        Set<Long> spares = new HashSet<>();
        for (long n : t.getLongArray("Spares")) spares.add(n);
        return new Loadout.Want(t.getLong("Piece"), t.getString("Type"), t.getString("Family"), needs, 0, swap, false, spares, t.contains("Slot") ? t.getInt("Slot") : -1);
    }
}
