// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.diagnosis;

import com.miophas.singularity_iteration.common.energy.OverclockPlan;
import com.miophas.singularity_iteration.common.energy.PowerDiagnosis;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.455: what a change of the overclockers does to a machine, before it is made: "now → then" for the time, the power, the
 * energy of an operation and the output, then what would hold it back: the voltage or the supply.
 */
public final class PlanText {
    private PlanText() {}

    private static final String K = "gui.mio_icif.plan.";

    /** @param transformers the transformer upgrades that are in; {@code tier} the voltage of the machine without them. */
    public static List<Component> lines(OverclockPlan now, OverclockPlan then, int tier, int transformers, @Nullable PowerDiagnosis.Result supply) {
        var out = new ArrayList<Component>();
        out.add(row("time", time(now), time(then), then.ticks() <= now.ticks()));
        out.add(row("rate", Quantity.compact(now.perMinute()), Quantity.compact(then.perMinute()), then.perMinute() >= now.perMinute()));
        out.add(row("power", Quantity.compact(now.power()), Quantity.compact(then.power()), null));
        out.add(row("each", Quantity.compact(now.perOperation()), Quantity.compact(then.perOperation()), null));
        if (then.capped()) out.add(Component.translatable("gui.mio_icif.overclock.capped").withStyle(ChatFormatting.GOLD));
        var tiers = CableTier.allTiers();
        int need = tiers.size() - 1;
        for (int i = 0; i < tiers.size(); i++) if (tiers.get(i).powerRating >= then.power()) { need = i; break; }
        int wanted = Math.max(0, need - tier);
        out.add(Component.translatable("gui.mio_icif.overclock.voltage", tiers.get(need).getDisplayName(), wanted, transformers)
            .withStyle(transformers < wanted ? ChatFormatting.RED : ChatFormatting.GRAY));
        var says = supply(now, then, supply);
        if (says != null) out.add(says);
        return out;
    }

    /** What the grid can give against what it would take; null while nothing is known. */
    static @Nullable Component supply(OverclockPlan now, OverclockPlan then, @Nullable PowerDiagnosis.Result supply) {
        if (supply == null || supply.generators() + supply.storages() == 0 || supply.reason() == PowerDiagnosis.Reason.MEASURING) return null;
        double able = Math.max(0, supply.got() + supply.spare()), need = then.power();
        if (able >= need * 0.995) return Component.translatable(K + "supply.ok", Quantity.compact(able)).withStyle(ChatFormatting.GREEN);
        if (supply.storages() > supply.emptyStorages())
            return Component.translatable(K + "supply.stored", Quantity.compact(able), Quantity.compact(need - able)).withStyle(ChatFormatting.YELLOW);
        double before = now.perMinute(able), after = then.perMinute(able);
        return Component.translatable(K + (after < before * 0.995 ? "supply.worse" : "supply.short"), Quantity.compact(able),
            Quantity.compact(before), Quantity.compact(after)).withStyle(ChatFormatting.GOLD);
    }

    private static String time(OverclockPlan plan) {
        return plan.ticks() >= 20 ? Quantity.ticks(plan.ticks()) : Quantity.compact(Math.max(plan.ticks(), 1 / plan.operations())) + " tick";
    }

    /** "Time: 12 s → 8.4 s"; one value when nothing changes. {@code better}: null for a value that is neither good nor bad. */
    private static Component row(String key, String now, String then, @Nullable Boolean better) {
        MutableComponent value = Component.literal(then).withStyle(now.equals(then) || better == null ? ChatFormatting.WHITE : better ? ChatFormatting.GREEN : ChatFormatting.GOLD);
        if (!now.equals(then)) value = Component.literal(now + " → ").withStyle(ChatFormatting.GRAY).append(value);
        return Component.translatable(K + key, value).withStyle(ChatFormatting.GRAY);
    }
}
