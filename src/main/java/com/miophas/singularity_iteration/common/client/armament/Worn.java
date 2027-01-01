// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armament;

import com.miophas.singularity_iteration.common.armament.ArmsModel;
import com.miophas.singularity_iteration.common.armament.Gear;
import com.miophas.singularity_iteration.common.client.advent.Fittings;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.SuitGlowLayer;
import com.miophas.singularity_iteration.common.client.suit.SuitShell;
import com.miophas.singularity_iteration.common.kinesis.Frame;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** 0.1.12 (FORGE): a piece of the three suits on whoever wears it: a player on all its bones, anybody else (an armour stand, a Wingman, a monster) on the six parts of its model. */
public final class Worn {
    private Worn() {}

    static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    /** The suit that the piece in {@code slot} shows on its wearer; null: none of the three. */
    @Nullable
    public static Arms.Suit suit(LivingEntity wearer, EquipmentSlot slot) {
        String name = Arms.wanted() ? SuitGlowLayer.modelOf(wearer.getItemBySlot(slot)) : null;
        return name == null ? null : Arms.suit(name, name.startsWith("quantum") && Fittings.eclipse(wearer, slot, SuitShell.apex(wearer)));
    }

    /** In the place of the armour layer of the game. False: it has to draw this piece itself. */
    public static boolean draw(HumanoidModel<?> parent, PoseStack pose, MultiBufferSource buffers, LivingEntity wearer, EquipmentSlot slot, int light, float partial) {
        Arms.Suit suit = suit(wearer, slot);
        if (suit == null) return false;
        if (Fittings.closing(wearer, slot, partial)) { Shells.home(suit, slot, parent, pose, buffers, wearer, light, partial); return true; }
        Stage now = Stage.of(wearer);
        boolean here = now != null && now.model == parent;
        Frame body = here ? now.frame : Stage.read(parent, new Frame());
        float[] gear = here ? now.gear : Shells.still();
        if (!here && wearer instanceof WingmanEntity w) {
            float thrust = w.anim.thrust(partial) * Math.min(1, (float) w.getDeltaMovement().length() * 2);
            gear[Gear.FLIGHT.ordinal()] = thrust;
            gear[Gear.POWER.ordinal()] = Puppet.soft((thrust - .6F) / .4F);
            gear[Gear.FOLD.ordinal()] = 1 - gear[Gear.POWER.ordinal()];
        }
        boolean hands = FcsClientConfig.handArmorThirdPerson();
        Predicate<ArmsModel.Part> what = p -> Arms.slot(p) == slot && (hands || !p.bone.startsWith("hand"));
        ItemStack stack = wearer.getItemBySlot(slot);
        pose.pushPose();
        if (parent.young) {                                                       // a small one: as the game makes its armour smaller
            float s = slot == EquipmentSlot.HEAD ? .75F : .5F;
            pose.scale(s, s, s);
            pose.translate(0, slot == EquipmentSlot.HEAD ? 1 : 1.5F, 0);
        }
        SuitGlowLayer.Lamp lamp = SuitGlowLayer.lamp(wearer, slot, partial);
        Shells.draw(suit, what, body, gear, stack, lamp, pose.last(), Frame.TO_GAME, buffers, light);
        Sockets.draw(suit, slot, body, gear, wearer, stack, lamp, pose.last(), buffers, light, partial);
        pose.popPose();
        return true;
    }

    /** The second layer of a skin stands out through plates that lie close: it is under them. */
    static void covers(HumanoidModel<?> model, Player p) {
        if (!(model instanceof PlayerModel<?> m)) return;
        for (EquipmentSlot slot : SLOTS) {
            if (suit(p, slot) == null || Fittings.closing(p, slot, 0)) continue;
            switch (slot) {
                case HEAD -> m.hat.visible = false;
                case CHEST -> m.jacket.visible = m.leftSleeve.visible = m.rightSleeve.visible = false;
                case LEGS -> m.leftPants.visible = m.rightPants.visible = false;
                default -> { }
            }
        }
    }
}
