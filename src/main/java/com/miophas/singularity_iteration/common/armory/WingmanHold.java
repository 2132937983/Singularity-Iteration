// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.item.tools.mio_icif_nano_bow;
import com.miophas.singularity_iteration.core.api.item.IWeaponItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.TridentItem;

/** What the main hand of a Wingman holds: how it is carried ({@link WingmanBearing}) and how it is fought with ({@link WingmanCombat}). */
public enum WingmanHold {
    /** RANGED: a gun in both hands; BLADE: a SlashBlade, drawn by SlashBlade itself; HELD: everything else. */
    EMPTY, HELD, RANGED, BLADE, BOW, CROSSBOW, SPEAR;

    public static WingmanHold of(ItemStack stack) {
        if (stack.isEmpty()) return EMPTY;
        if (SlashBladeCombat.isBlade(stack)) return BLADE;
        var item = stack.getItem();
        if (item instanceof mio_icif_nano_bow) return BOW;   // 0.1.11.436: fired like a gun, but a bow in the hand (it was held as a gun)
        if (item instanceof IWeaponItem gun) return gun.isRanged() || item instanceof ProjectileWeaponItem ? RANGED : HELD;
        if (item instanceof TridentItem) return SPEAR;
        if (item instanceof CrossbowItem) return CROSSBOW;
        return item instanceof ProjectileWeaponItem ? BOW : HELD;
    }

    /** It shoots or is thrown. */
    public boolean ranged() { return this == RANGED || this == BOW || this == CROSSBOW || this == SPEAR; }
}
