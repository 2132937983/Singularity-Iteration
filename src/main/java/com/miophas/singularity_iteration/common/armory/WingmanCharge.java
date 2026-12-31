// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.armory.mind.Errand;
import com.miophas.singularity_iteration.common.suit.SuitEnergyPool;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 0.1.11.450: charge that goes from one suit to another. What one gets the other has lost, to the EU: Energy Saving makes a suit use
 * less, it does not make a gift larger than it was.
 */
final class WingmanCharge {
    private WingmanCharge() {}

    /** The charge of the electric armour {@code player} wears, 0 to 1 of full; 1 for one who wears none (there is nothing to fill). */
    static double share(Player player) {
        var api = MioIcifAPI.instance().getItemAPI();
        long stored = 0, most = 0;
        for (EquipmentSlot s : SuitEnergyPool.ARMOR_SLOTS) {
            ItemStack piece = player.getItemBySlot(s);
            if (piece.isEmpty() || !api.isElectricArmor(piece)) continue;
            stored += Math.max(0, api.getElectricArmorStored(piece));
            most += Math.max(0, api.getElectricArmorMaxEnergy(piece));
        }
        if (most <= 0) return 1;
        double share = Math.min(1, stored / (double) most);
        return share < Errand.OWNER_SHORT && !takes(player) ? 1 : share;
    }

    /** Some piece of {@code player} can be charged by a Wingman: one that only takes charge in a machine is none that the squad can help with. */
    private static boolean takes(Player player) {
        for (EquipmentSlot s : SuitEnergyPool.ARMOR_SLOTS) {
            ItemStack piece = player.getItemBySlot(s);
            if (electric(piece) && ArmoryItemEnergy.room(piece) > 0 && ArmoryItemEnergy.charge(piece, 1_000, true) > 0) return true;
        }
        return false;
    }

    /** The most its reserve holds. */
    static long reserveRoom(WingmanEntity w) { return Math.max(0, Math.round(WingmanConfig.reserveEu() * w.modules().reserve())); }

    /** EU {@code w} can do without: down to {@code keeps} of what it could hold, and to what its own flight needs for two minutes. */
    static long spare(WingmanEntity w, double keeps) {
        var api = MioIcifAPI.instance().getItemAPI();
        long stored = w.upkeep.reserve(), most = reserveRoom(w);
        for (EquipmentSlot s : SuitEnergyPool.ARMOR_SLOTS) {
            ItemStack piece = w.getItemBySlot(s);
            if (piece.isEmpty() || !api.isElectricArmor(piece)) continue;
            stored += Math.max(0, api.getElectricArmorStored(piece));
            most += Math.max(0, api.getElectricArmorMaxEnergy(piece));
        }
        return Math.max(0, stored - Math.max(WingmanSuitSynergy.weaponFloor(), Math.round(most * keeps)));
    }

    /** Takes up to {@code want} EU out of {@code w}, the suit first; returns what came. */
    private static long take(WingmanEntity w, long want) {
        var api = MioIcifAPI.instance().getItemAPI();
        long got = 0;
        for (EquipmentSlot s : SuitEnergyPool.ARMOR_SLOTS) {
            if (got >= want) break;
            ItemStack piece = w.getItemBySlot(s);
            if (!piece.isEmpty() && api.isElectricArmor(piece)) got += Math.max(0, api.dischargeElectricArmor(piece, want - got, false));
        }
        long rest = Math.min(w.upkeep.reserve(), want - got);
        if (rest > 0) { w.upkeep.setReserve(w.upkeep.reserve() - rest); got += rest; }
        return got;
    }

    static long toMate(WingmanEntity from, WingmanEntity to, long most, double keeps) {
        long want = Math.min(most, spare(from, keeps));
        if (want <= 0) return 0;
        long room = Math.max(0, reserveRoom(to) - to.upkeep.reserve());
        for (EquipmentSlot s : SuitEnergyPool.ARMOR_SLOTS) room += electric(to.getItemBySlot(s)) ? ArmoryItemEnergy.room(to.getItemBySlot(s)) : 0;
        long got = take(from, Math.min(want, room)), left = got;
        long reserve = Math.min(left, Math.max(0, reserveRoom(to) - to.upkeep.reserve()));
        to.upkeep.setReserve(to.upkeep.reserve() + reserve);
        left -= reserve;
        for (EquipmentSlot s : SuitEnergyPool.ARMOR_SLOTS) if (left > 0 && electric(to.getItemBySlot(s))) left -= ArmoryItemEnergy.charge(to.getItemBySlot(s), left, false);
        if (left > 0) from.upkeep.setReserve(from.upkeep.reserve() + left);
        return got - left;
    }

    static long toOwner(WingmanEntity from, Player to, long most, double keeps) {
        long want = Math.min(most, spare(from, keeps)), gave = 0;
        // the emptiest piece first: without a full set each piece pays for itself
        for (int n = 0; n < 4 && gave < want; n++) {
            ItemStack piece = ItemStack.EMPTY;
            for (EquipmentSlot s : SuitEnergyPool.ARMOR_SLOTS) {
                ItemStack p = to.getItemBySlot(s);
                if (electric(p) && ArmoryItemEnergy.room(p) > 0 && (piece.isEmpty() || ArmoryItemEnergy.fraction(p) < ArmoryItemEnergy.fraction(piece))) piece = p;
            }
            if (piece.isEmpty()) break;
            long can = ArmoryItemEnergy.charge(piece, want - gave, true);
            if (can <= 0) break;
            long got = take(from, can), in = ArmoryItemEnergy.charge(piece, got, false);
            if (in < got) from.upkeep.setReserve(from.upkeep.reserve() + got - in);
            gave += in;
            if (in <= 0) break;
        }
        return gave;
    }

    private static boolean electric(ItemStack s) { return !s.isEmpty() && MioIcifAPI.instance().getItemAPI().isElectricArmor(s); }
}
