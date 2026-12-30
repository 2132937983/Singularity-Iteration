// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

import com.miophas.singularity_iteration.common.suit.rule.LoadRules;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * What a suit piece would be with one more unit (0.1.11.447). It installs the unit into a copy with the code of the station, so
 * what a screen says before is what happens after.
 *
 * @param after     the piece with the unit (the piece itself when it cannot go in)
 * @param runs      the unit runs at once
 * @param stowed    units that ran before and do not any more
 * @param couplings keys of the couplings that begin to work within the piece and what else is running
 */
public record FitPreview(SuitModules.InstallCheck check, ItemStack after, boolean runs, List<String> stowed, List<String> couplings) {

    /** @param others keys that run elsewhere in the suit (couplings reach over pieces) */
    public static FitPreview of(ItemStack piece, UnitRef unit, int tier, Set<String> others) {
        SuitModules.InstallCheck check = SuitModules.check(piece, unit, tier);
        if (check != SuitModules.InstallCheck.OK) return new FitPreview(check, piece, false, List.of(), List.of());
        ItemStack after = piece.copy();
        SuitModules.install(after, unit, tier);
        Set<String> before = SuitModules.runningKeys(piece), now = SuitModules.runningKeys(after);
        List<String> stowed = new ArrayList<>(before);
        stowed.removeAll(now);
        Set<String> all = new LinkedHashSet<>(others);
        all.addAll(before);
        Set<String> then = new LinkedHashSet<>(others);
        then.addAll(now);
        List<String> couplings = new ArrayList<>(Couplings.of(then));
        couplings.removeAll(Couplings.of(all));
        return new FitPreview(check, after, now.contains(unit.key()), List.copyOf(stowed), List.copyOf(couplings));
    }

    /** What the running units take of the bay, and all it has. */
    public static int[] load(ItemStack piece) {
        LoadRules.Bay bay = SuitModules.bay(piece);
        boolean nano = SuitModules.isNanoPiece(piece);
        int used = 0;
        for (UnitRef u : SuitModules.installed(piece).units()) if (SuitModules.runs(piece, u.key())) used += u.load(nano).size();
        return new int[] {used, bay.outer() + bay.inner()};
    }

    /** What the running units of a piece draw, in EU per tick. */
    public static long drain(ItemStack piece) {
        long eu = 0;
        for (UnitRef u : SuitModules.installed(piece).units()) if (SuitModules.runs(piece, u.key())) eu += u.drainPerTick();
        return eu;
    }

    /** What the unit changes about itself: a stronger one takes the place of a Mk.I. */
    @Nullable
    public static Integer replaces(ItemStack piece, UnitRef unit, int tier) { return SuitModules.isUpgrade(piece, unit, tier) ? SuitModules.tier(piece, unit.key()) : null; }
}
