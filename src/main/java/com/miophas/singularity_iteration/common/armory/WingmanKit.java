// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.armory.mind.Escort;
import com.miophas.singularity_iteration.common.armory.mind.Kit;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_rocket_launcher;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.core.FrameCore;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
import com.miophas.singularity_iteration.core.api.item.IWeaponItem;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TridentItem;

/**
 * 0.1.11.445: what a Wingman can do, read from what it wears and holds ({@link Kit}): the mind asks this and never names an item. A
 * weapon nobody knows fights as a blade when it is held as one, and as a bow when it is held as a bow ({@link WingmanHold}).
 */
final class WingmanKit {
    private WingmanKit() {}

    /** What drives the suit it wears (both sides). */
    static Kit.Core core(WingmanEntity w) {
        FrameCore back = FrameCores.core(w.getItemBySlot(EquipmentSlot.CHEST)), crown = FrameCores.core(w.getItemBySlot(EquipmentSlot.HEAD));
        return back == FrameCore.PROPULSION ? Kit.Core.PROPULSION : back == FrameCore.GRAVITON ? Kit.Core.GRAVITY
            : crown != null && crown.isSolar() || back != null && back.isSolar() ? Kit.Core.SOLAR : Kit.Core.NONE;
    }

    static Kit of(WingmanEntity w) {
        ItemStack chest = w.getItemBySlot(EquipmentSlot.CHEST);
        Kit.Core core = core(w);
        boolean quantum = SuitModules.isQuantumPiece(chest);
        Kit.Suit suit = quantum && (core == Kit.Core.PROPULSION || core == Kit.Core.GRAVITY) ? Kit.Suit.APEX : quantum ? Kit.Suit.QUANTUM
            : SuitModules.isNanoPiece(chest) ? Kit.Suit.NANO : Kit.Suit.PLAIN;
        // what the suit flies like in a fight; the propulsion core is the fast one, the gravity core stops and turns the hardest
        double top = WingmanHelm.COMBAT, thrust = Escort.PUSH, brake = 0.2, side = 0.16;
        if (core == Kit.Core.PROPULSION) { top = 1.6; thrust = 0.18; side = 0.18; }
        if (core == Kit.Core.GRAVITY) { top = 1.2; brake = 0.26; side = 0.2; }
        top *= suit == Kit.Suit.APEX ? 1.1 : suit == Kit.Suit.QUANTUM ? 1.05 : 1;
        var mods = w.modules();
        double armour = through(w) * WingmanSuitSynergy.damageMultiplier(w) * (1 - mods.dodge());
        return arm(w, Kit.PLAIN.suited(suit, core).flying(top, thrust, brake, side).standing(w.getMaxHealth() + w.getMaxAbsorption(), armour)
            .with(WingmanSuitSynergy.deflectorTier(w) >= 2, mods.stealth(), mods.scan() > 1 || mods.recon()));
    }

    /** The share of a blow of 6 that gets through the armour (the vanilla law). */
    private static double through(WingmanEntity w) {
        double a = w.getArmorValue(), t = w.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
        return 1 - Math.max(a * 0.2, Math.min(20, a - 6 / (2 + t / 4))) / 25;
    }

    private static Kit arm(WingmanEntity w, Kit k) {
        ItemStack weapon = w.getMainHandItem();
        double hurt = w.combat.weaponPower();
        if (w.combat.weaponKind() != WingmanCombat.WeaponKind.RANGED) {
            double pace = Math.max(WingmanStrikes.Action.MELEE_1.impact + 2, 20 / Math.max(0.5, w.getAttributeValue(Attributes.ATTACK_SPEED)));
            return k.armed(WingmanCombat.heftOf(weapon) == WingmanCombat.Heft.HEAVY ? Kit.Arm.HEAVY : Kit.Arm.BLADE, 0, 2.5, 0, hurt, pace, 0);
        }
        double[] band = WingmanGunnery.rangeBand(weapon);
        double rest = weapon.getItem() instanceof IWeaponItem gun ? gun.getFireRate() : weapon.getItem() instanceof CrossbowItem ? 22 : weapon.getItem() instanceof TridentItem ? 30 : 16;
        double pace = Math.max(rest * w.modules().fireRate(), WingmanGunnery.aimTicks(weapon) * w.modules().aim());
        boolean blast = WingmanGunnery.heavyGun(weapon);
        return k.armed(blast ? Kit.Arm.BLAST : Kit.Arm.SHOT, band[0], band[1], WingmanGunnery.projectileSpeed(weapon), hurt, pace,
            blast ? weapon.getItem() instanceof mio_icif_rocket_launcher ? mio_icif_rocket_launcher.EXPLOSION_POWER * 1.6 : 3 : 0);
    }
}
