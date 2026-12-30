// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

import com.miophas.singularity_iteration.common.suit.nano.NanoConfig;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumActions;
import com.miophas.singularity_iteration.common.suit.rule.Discipline;
import com.miophas.singularity_iteration.common.suit.rule.Figure;
import com.miophas.singularity_iteration.common.suit.rule.LevelRules;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.EquipmentSlot;

/**
 * What the item, the station and the console say about a unit (0.1.11.447). Every number comes from {@link Figure} and the
 * config, so no text has to be written again when a figure changes.
 */
public final class ModuleText {
    private ModuleText() {}

    /** The levels that a unit can reach: its best tier, and one more in focus. */
    public static int maxLevel(SuitModuleType type) { return Math.min(LevelRules.MAX, (type.hasMk2() ? 2 : 1) + 1); }

    public static MutableComponent discipline(Discipline d) {
        return Component.translatable(d.nameKey()).withStyle(s -> s.withColor(d.color));
    }

    /** "8 blocks", "+15 %". */
    public static MutableComponent value(Figure figure, int level) {
        return Component.translatable(figure.unit.key(), Figure.plain(figure.at(level), figure.unit));
    }

    /** "8 \u2192 10 blocks": the unit is said once. */
    public static MutableComponent change(Figure figure, int from, int to) {
        return Component.translatable(figure.unit.key(), Figure.plain(figure.at(from), figure.unit) + " \u2192 " + Figure.plain(figure.at(to), figure.unit));
    }

    /** "Dash: 8 blocks". */
    public static MutableComponent line(Figure figure, int level) {
        return Component.translatable("figure.mio_icif.line", Component.translatable(figure.key()), value(figure, level));
    }

    /** The figures of a unit at {@code tier}, each with the one it has in focus when that is another one. */
    public static List<Component> figures(SuitModuleType type, int tier) {
        List<Component> out = new ArrayList<>(5);
        int focus = Math.min(tier + 1, LevelRules.MAX);
        for (Figure f : Figure.of(type.blueprint())) {
            double now = f.at(tier), then = f.byTier() ? now : f.at(focus);
            if (now == 0 && then == 0) continue;
            MutableComponent line = now == 0 ? Component.translatable("figure.mio_icif.line", Component.translatable(f.key()), Component.literal("\u2013")) : line(f, tier);
            line.withStyle(ChatFormatting.GRAY);
            if (Math.abs(then - now) > 1.0E-6) line.append(Component.literal("  \u2192 ").append(value(f, focus)).withStyle(s -> s.withColor(type.discipline().color)));
            out.add(line);
        }
        return out;
    }

    /** What an action costs and how long it rests, or null for a unit without one. */
    @org.jetbrains.annotations.Nullable
    public static Component action(SuitModuleType type) {
        var burst = NanoConfig.burst(type);
        if (burst != null) {
            Component name = Component.translatable(type.ref().nameKey() + ".action");
            return burst.sustained()
                ? Component.translatable("module.mio_icif.tooltip.burst.sustained", name, eu(NanoConfig.burstEu(burst)), burst.heat())
                : Component.translatable("module.mio_icif.tooltip.burst.single", name, eu(NanoConfig.burstEu(burst)), burst.heat(), seconds(burst.cooldownTicks()));
        }
        var kind = QuantumActions.kind(type);
        var spec = kind == null ? null : QuantumActions.spec(type.ref());
        if (spec == null) return null;
        Component name = Component.translatable(kind.nameKey());
        return spec.sustained()
            ? Component.translatable("module.mio_icif.tooltip.action.sustained", name, spec.coherenceCost(), spec.sustainPerSecond(), seconds(spec.cooldownTicks()))
            : Component.translatable("module.mio_icif.tooltip.action.single", name, spec.coherenceCost(), seconds(spec.cooldownTicks()));
    }

    /** "EU 12.5k" without a unit system of its own: 1.5M, 250k, 800. */
    public static String eu(long value) {
        if (value >= 1_000_000) return Figure.plain(value / 1.0E6, Figure.Unit.EU) + "M";
        return value >= 10_000 ? Figure.plain(value / 1.0E3, Figure.Unit.EU) + "k" : Figure.plain(value, Figure.Unit.EU);
    }

    static String seconds(int ticks) { return String.format(Locale.ROOT, "%.1f", ticks / 20F); }

    /** The slots, joined: "Helmet / Chestplate". */
    public static MutableComponent slots(UnitRef unit) {
        MutableComponent out = Component.empty();
        for (EquipmentSlot slot : unit.slots()) {
            if (!out.getSiblings().isEmpty()) out.append(" / ");
            out.append(Component.translatable("module.mio_icif.slot." + slot.getName()));
        }
        return out;
    }

    /** The couplings the unit is part of, with the other unit of each; null when it has none. */
    @org.jetbrains.annotations.Nullable
    public static MutableComponent couplings(SuitModuleType type) {
        MutableComponent out = Component.empty();
        for (Coupling c : Coupling.VALUES) {
            if (!c.has(type)) continue;
            SuitModuleType other = c.from == type ? c.to : c.from;
            if (!out.getSiblings().isEmpty()) out.append(Component.literal(", ").withStyle(ChatFormatting.DARK_GRAY));
            out.append(Component.translatable(other.nameKey()).withStyle(s -> s.withColor(c.color())));
        }
        return out.getSiblings().isEmpty() ? null : Component.translatable("module.mio_icif.tooltip.couplings", out);
    }
}
