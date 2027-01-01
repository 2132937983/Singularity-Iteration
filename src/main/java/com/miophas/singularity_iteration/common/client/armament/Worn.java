// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armament;

import com.miophas.singularity_iteration.common.armament.ArmsModel;
import com.miophas.singularity_iteration.common.armament.Gear;
import com.miophas.singularity_iteration.common.armament.Wear;
import com.miophas.singularity_iteration.common.client.advent.Fittings;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.SuitGlowLayer;
import com.miophas.singularity_iteration.common.client.suit.SuitShell;
import com.miophas.singularity_iteration.common.kinesis.Frame;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.suit.core.LegacyArmor;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.IntPredicate;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** 0.1.11.469 (FORGE): a piece of the three suits, or of {@link Wear}, on whoever wears it: a player on all its bones, anybody else (an armour stand, a Wingman, a monster) on the six parts of its model. */
public final class Worn {
    private Worn() {}

    static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private static final Map<ItemStack, ItemStack> TURNED = ClientState.perLevel(new WeakHashMap<>());

    static ItemStack worn(LivingEntity wearer, EquipmentSlot slot) { return shown(wearer.getItemBySlot(slot)); }

    /** What {@code stack} looks like. A piece that is retired (on an armour stand and in a chest it stays what it was) shows the one it becomes as soon as somebody puts it on. */
    public static ItemStack shown(ItemStack stack) {
        if (!(stack.getItem() instanceof LegacyArmor.Shell)) return stack;
        return TURNED.computeIfAbsent(stack, old -> {
            var now = LegacyArmor.convert(old);
            return now == null || SuitGlowLayer.modelOf(now.stack()) == null ? old : now.stack();
        });
    }

    /** The suit that the piece in {@code slot} shows on its wearer; null: none of the three. */
    @Nullable
    public static Arms.Suit suit(LivingEntity wearer, EquipmentSlot slot) {
        String name = SuitGlowLayer.modelOf(worn(wearer, slot));
        return name == null ? null : Arms.suit(name, name.startsWith("quantum") && Fittings.eclipse(wearer, slot, SuitShell.apex(wearer)));
    }

    /** In the place of the armour layer of the game. False: it has to draw this piece itself. */
    public static boolean draw(HumanoidModel<?> parent, PoseStack pose, MultiBufferSource buffers, LivingEntity wearer, EquipmentSlot slot, int light, float partial) {
        Arms.Suit suit = suit(wearer, slot);
        if (suit == null) return wears(parent, pose, buffers, wearer, slot, light, partial);
        IntPredicate whole = Fittings.whole(wearer, slot, partial);                  // it still closes: only what is home
        Stage now = Stage.of(wearer);
        boolean here = now != null && now.model == parent;
        Frame body = here ? now.frame : Stage.read(parent, new Frame());
        float[] gear = here ? now.gear : Shells.still();
        if (!here && wearer instanceof WingmanEntity w && FcsClientConfig.suitGimmicks()) {
            float thrust = w.anim.thrust(partial) * Math.min(1, (float) w.getDeltaMovement().length() * 2);
            gear[Gear.FLIGHT.ordinal()] = thrust;
            gear[Gear.POWER.ordinal()] = Puppet.soft((thrust - .6F) / .4F);
            gear[Gear.FOLD.ordinal()] = 1 - gear[Gear.POWER.ordinal()];
        }
        boolean hands = FcsClientConfig.handArmorThirdPerson();
        Predicate<ArmsModel.Part> what = p -> Arms.slot(p) == slot && (hands || !p.bone.startsWith("hand")) && (whole == null || whole.test(p.index));
        ItemStack stack = worn(wearer, slot);
        pose.pushPose();
        small(parent, pose, slot);
        SuitGlowLayer.Lamp lamp = SuitGlowLayer.lamp(wearer, slot, partial);
        Shells.draw(suit, what, body, gear, stack, lamp, pose.last(), Frame.TO_GAME, buffers, light);
        if (whole == null) Sockets.draw(suit, slot, body, gear, wearer, stack, lamp, pose.last(), buffers, light, partial);
        pose.popPose();
        return true;
    }

    private static void small(HumanoidModel<?> parent, PoseStack pose, EquipmentSlot slot) {
        if (!parent.young) return;                                                // as the game makes its armour smaller
        float s = slot == EquipmentSlot.HEAD ? .75F : .5F;
        pose.scale(s, s, s);
        pose.translate(0, slot == EquipmentSlot.HEAD ? 1 : 1.5F, 0);
    }

    /** What is worn in {@code slot} without being of the three suits; null: none of ours. */
    @Nullable
    public static Wear wear(LivingEntity wearer, EquipmentSlot slot) { return Arms.wear(wearer.getItemBySlot(slot)); }

    private static boolean wears(HumanoidModel<?> parent, PoseStack pose, MultiBufferSource buffers, LivingEntity wearer, EquipmentSlot slot, int light, float partial) {
        Wear wear = wear(wearer, slot);
        if (wear == null || Fittings.hides(wearer, slot, partial)) return false;
        Stage now = Stage.of(wearer);
        boolean here = now != null && now.model == parent;
        IntPredicate whole = Fittings.whole(wearer, slot, partial);
        ItemStack stack = wearer.getItemBySlot(slot);
        pose.pushPose();
        small(parent, pose, slot);
        Shells.draw(wear, p -> Arms.slot(p) == slot && (whole == null || whole.test(p.index)), here ? now.frame : Stage.read(parent, new Frame()), here ? now.gear : Shells.still(), SuitGlowLayer.charge(stack), stack.hasFoil(), pose.last(), buffers, light);
        pose.popPose();
        return true;
    }

    /** What sits on the head and is no armour for the game: it would put the picture of the item there. */
    public static boolean onHead(LivingEntity wearer) { return wear(wearer, EquipmentSlot.HEAD) != null; }

    /** The second layer of a skin stands out through plates that lie close: it is under them. */
    static void covers(HumanoidModel<?> model, Player p) {
        if (!(model instanceof PlayerModel<?> m)) return;
        for (EquipmentSlot slot : SLOTS) {
            Wear w = wear(p, slot);
            if (w == null ? suit(p, slot) == null : !w.closed) continue;
            if (Fittings.closing(p, slot, 0)) continue;
            switch (slot) {
                case HEAD -> m.hat.visible = false;
                case CHEST -> m.jacket.visible = m.leftSleeve.visible = m.rightSleeve.visible = false;
                case LEGS -> m.leftPants.visible = m.rightPants.visible = false;
                default -> { }
            }
        }
    }
}
