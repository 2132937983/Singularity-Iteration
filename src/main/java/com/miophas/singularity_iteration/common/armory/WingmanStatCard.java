// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

/**
 * 0.1.11.312 (Wingman audit P7, P12): the card of a suit on the console before it flies: health and shield, armour, the
 * blow, the role it would likely take, the flight time on its own charge and reserve, what its modules do on a Wingman, and
 * its service record and rank. Made from the stored pieces (client and server alike).
 */
public final class WingmanStatCard {
    private WingmanStatCard() {}

    /** Base health of a Wingman (its attribute). */
    public static final float BASE_HEALTH = 20;

    /** The numbers of the card. */
    public record Stats(float health, float shield, int armor, float damage, boolean ranged, int endurance, WingmanModules.Profile modules) {}

    /** The numbers of a suit stored as {@code row} (the pieces in {@link ArmoryPiece#COLUMNS} order). */
    public static Stats stats(List<ItemStack> row) {
        List<ItemStack> armor = new ArrayList<>(4);
        ItemStack weapon = ItemStack.EMPTY;
        int defense = 0;
        long stored = 0;
        var api = MioIcifAPI.instance().getItemAPI();
        for (int i = 0; i < row.size() && i < ArmoryPiece.COLUMNS.length; i++) {
            ItemStack s = row.get(i);
            if (s.isEmpty()) continue;
            ArmoryPiece p = ArmoryPiece.COLUMNS[i];
            if (p.isArmor()) {
                armor.add(s);
                double[] protection = {0};
                s.getAttributeModifiers().forEach(p.slot, (attribute, modifier) -> {
                    if (attribute.is(Attributes.ARMOR) && modifier.operation() == net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE)
                        protection[0] += modifier.amount();
                });
                defense += (int) Math.round(protection[0]);
                if (api.isElectricArmor(s)) stored += Math.max(0, api.getElectricArmorStored(s));
            } else if (p.slot == EquipmentSlot.MAINHAND) weapon = s;
        }
        WingmanModules.Profile m = WingmanModules.of(armor);
        boolean ranged = !weapon.isEmpty() && WingmanEntity.kindOf(weapon) == WingmanEntity.WeaponKind.RANGED;
        float damage;
        if (ranged) damage = WingmanEntity.RANGED_STRIKE;
        else {
            double[] add = {1.0};
            weapon.getAttributeModifiers().forEach(EquipmentSlot.MAINHAND, (attr, mod) -> {
                if (attr.is(Attributes.ATTACK_DAMAGE) && mod.operation() == net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE)
                    add[0] += mod.amount();
            });
            damage = (float) add[0];
        }
        damage *= m.all() * (ranged ? m.ranged() : m.melee());
        long upkeep = Math.max(1, Math.round(WingmanConfig.upkeepEuPerSecond() * m.upkeep()));
        int endurance = WingmanConfig.upkeepEuPerSecond() <= 0 ? -1
            : (int) Math.min(Integer.MAX_VALUE, (stored + Math.round(WingmanConfig.reserveEu() * m.reserve())) / upkeep);
        return new Stats(BASE_HEALTH + m.health(), m.shield(), defense, damage, ranged, endurance, m);
    }

    /** The card's lines for suit {@code name} with its record {@code kills}, {@code sorties}, {@code downs}. */
    public static List<Component> lines(String name, List<ItemStack> row, int kills, int sorties, int downs) {
        Stats st = stats(row);
        List<Component> out = new ArrayList<>();
        int rank = WingmanRank.of(kills);
        out.add(Component.literal(name).withStyle(ChatFormatting.WHITE).append(Component.literal("  "))
            .append(Component.translatable(WingmanRank.key(rank)).withStyle(ChatFormatting.GOLD)));
        out.add(Component.translatable("gui.siteration.wingman.card.body", fmt(st.health()), fmt(st.shield()), st.armor()).withStyle(ChatFormatting.GRAY));
        out.add(Component.translatable(st.ranged() ? "gui.siteration.wingman.card.ranged" : "gui.siteration.wingman.card.melee", fmt(st.damage()))
            .withStyle(ChatFormatting.GRAY));
        out.add(Component.translatable("gui.siteration.wingman.card.endurance", st.endurance() < 0
            ? Component.translatable("gui.siteration.wingman.card.free") : Component.literal(WingmanService.formatSeconds(st.endurance())))
            .withStyle(ChatFormatting.GRAY));
        List<SuitModuleType> active = st.modules().active();
        if (!active.isEmpty()) {
            out.add(Component.translatable("gui.siteration.wingman.card.modules").withStyle(ChatFormatting.AQUA));
            for (SuitModuleType t : active)
                out.add(Component.translatable("gui.siteration.wingman.card.module_line", Component.translatable(t.nameKey()),
                    Component.translatable(WingmanModules.effectKey(t))).withStyle(ChatFormatting.DARK_AQUA));
        }
        int next = WingmanRank.toNext(kills);
        out.add(Component.translatable("gui.siteration.wingman.card.record", kills, sorties, downs).withStyle(ChatFormatting.GRAY));
        if (next > 0) out.add(Component.translatable("gui.siteration.wingman.card.next", next,
            Component.translatable(WingmanRank.key(rank + 1))).withStyle(ChatFormatting.DARK_GRAY));
        return out;
    }

    private static String fmt(float v) {
        return v == Math.round(v) ? Integer.toString(Math.round(v)) : String.format(Locale.ROOT, "%.1f", v);
    }
}
