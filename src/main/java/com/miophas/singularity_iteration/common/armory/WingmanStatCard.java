// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import org.jetbrains.annotations.Nullable;
import net.minecraft.network.chat.MutableComponent;
import com.miophas.singularity_iteration.common.armory.mind.Logbook;
import com.miophas.singularity_iteration.common.armory.mind.Frame;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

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
                if (s.getItem() instanceof ArmorItem a) defense += a.getDefense();
                if (api.isElectricArmor(s)) stored += Math.max(0, api.getElectricArmorStored(s));
            } else if (p.slot == EquipmentSlot.MAINHAND) weapon = s;
        }
        WingmanModules.Profile m = WingmanModules.of(armor);
        boolean ranged = !weapon.isEmpty() && WingmanCombat.kindOf(weapon) == WingmanCombat.WeaponKind.RANGED;
        float damage;
        if (ranged) damage = WingmanCombat.RANGED_STRIKE;
        else {
            double[] add = {1.0};
            weapon.getAttributeModifiers().forEach(EquipmentSlot.MAINHAND, (attr, mod) -> {
                if (attr.is(Attributes.ATTACK_DAMAGE) && mod.operation() == AttributeModifier.Operation.ADD_VALUE)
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
        out.add(Component.translatable("gui.mio_icif.wingman.card.body", fmt(st.health()), fmt(st.shield()), st.armor()).withStyle(ChatFormatting.GRAY));
        out.add(Component.translatable(st.ranged() ? "gui.mio_icif.wingman.card.ranged" : "gui.mio_icif.wingman.card.melee", fmt(st.damage()))
            .withStyle(ChatFormatting.GRAY));
        out.add(Component.translatable("gui.mio_icif.wingman.card.endurance", st.endurance() < 0
            ? Component.translatable("gui.mio_icif.wingman.card.free") : Component.literal(Quantity.duration(st.endurance())))
            .withStyle(ChatFormatting.GRAY));
        List<SuitModuleType> active = st.modules().active();
        if (!active.isEmpty()) {
            out.add(Component.translatable("gui.mio_icif.wingman.card.modules").withStyle(ChatFormatting.AQUA));
            for (SuitModuleType t : active)
                out.add(Component.translatable("gui.mio_icif.wingman.card.module_line", Component.translatable(t.nameKey()),
                    Component.translatable(WingmanModules.effectKey(t))).withStyle(ChatFormatting.DARK_AQUA));
        }
        int next = WingmanRank.toNext(kills);
        out.add(Component.translatable("gui.mio_icif.wingman.card.record", kills, sorties, downs).withStyle(ChatFormatting.GRAY));
        if (next > 0) out.add(Component.translatable("gui.mio_icif.wingman.card.next", next,
            Component.translatable(WingmanRank.key(rank + 1))).withStyle(ChatFormatting.DARK_GRAY));
        return out;
    }

    /** So many of the last things that happened are on the card at once. */
    private static final int SHOWN = 3;

    /**
     * 0.1.11.450: what {@code b} tells of a suit: its number, since when and how long it flies, whom it brought home, its ways, which
     * parts are still being mended (or worn, when it {@code flies} right now), and what happened last ({@code all}: as far back as it goes).
     */
    public static void service(List<Component> out, @Nullable Logbook b, boolean all, long now, boolean flies) {
        if (b == null) return;
        String k = "gui.mio_icif.wingman.log.";
        out.add(Component.translatable(k + "number", b.number(), b.day(), Quantity.duration(b.get(Logbook.Count.FLOWN))).withStyle(ChatFormatting.AQUA));
        int mates = b.get(Logbook.Count.MATES), owner = b.get(Logbook.Count.OWNER), caught = b.get(Logbook.Count.CAUGHT);
        if (mates + owner + caught > 0) out.add(Component.translatable(k + "saves", mates, owner, caught).withStyle(ChatFormatting.GRAY));
        Logbook.Rest rest = b.rest();
        if (rest != null && now > 0 && now >= rest.at()) {
            Frame parts = WingmanLog.parts(rest, now, flies);
            MutableComponent worn = null;
            for (Frame.Part p : Frame.Part.values()) if (parts.wear(p) >= 0.1) {
                Component one = Component.translatable(k + "worn_part", Component.translatable(WingmanCallouts.partKey(p)), Math.round(100 - parts.wear(p) * 100));
                worn = worn == null ? Component.empty().append(one) : worn.append(", ").append(one);
            }
            if (worn != null) out.add(Component.translatable(k + (flies ? "worn_now" : "worn"), worn).withStyle(ChatFormatting.GOLD));
        }
        int left = all ? Logbook.MARKS : SHOWN;
        for (Logbook.Mark m : b.marks()) {
            if (left-- <= 0) break;
            out.add(Component.translatable(k + "mark", m.day(), said(m)).withStyle(ChatFormatting.DARK_GRAY));
        }
        if (!all && b.marks().size() > SHOWN) out.add(Component.translatable(k + "more").withStyle(ChatFormatting.DARK_GRAY));
    }

    private static Component said(Logbook.Mark m) {
        String k = "gui.mio_icif.wingman.log.mark." + m.kind().name().toLowerCase(Locale.ROOT);
        return switch (m.kind()) {
            case RANKED -> Component.translatable(k, Component.translatable(WingmanRank.key(m.with())));
            case CAUGHT, CAUGHT_BY -> m.with() == 0 ? Component.translatable(k + ".unknown") : Component.translatable(k, m.with());
            case LIMPED_HOME -> Component.translatable(k, Component.translatable(WingmanCallouts.partKey(Frame.Part.values()[Math.min(m.with(), Frame.Part.values().length - 1)])));
            default -> Component.translatable(k);
        };
    }

    private static String fmt(float v) {
        return v == Math.round(v) ? Integer.toString(Math.round(v)) : String.format(Locale.ROOT, "%.1f", v);
    }
}
