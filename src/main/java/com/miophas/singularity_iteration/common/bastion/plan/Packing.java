// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.plan;

import com.miophas.singularity_iteration.common.bastion.plan.Loadout.Gap;
import com.miophas.singularity_iteration.common.bastion.plan.Loadout.Pick;
import com.miophas.singularity_iteration.common.bastion.plan.Loadout.Swap;
import com.miophas.singularity_iteration.common.bastion.plan.Loadout.Want;
import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.485 (LATTICE): what a suit takes along, and what one click on a thing changes in it. There is one gesture for all of it, and what it will do is said before it is done: the
 * first click is all that most people ever need, the next ones say what may come when the thing is not there, the last one takes it out again. A thing that could stand in for one
 * that is missing is asked about where it hangs, and only then.
 */
public final class Packing {
    private Packing() { }

    /** More than this nobody has in his hands during one job, and the first places of the pack stay his own. */
    public static final int MOST = 4;

    public enum Step {
        /** It comes along; of a plain one another plain one of the same type is as good. */ JOIN,
        /** When it is not there, a plain one that is good for the same comes. */ LIKE,
        /** When it is not there, an enchanted one comes that is enchanted at least as well. */ ABLE,
        /** It, or nothing. */ ONLY,
        /** It does not come along any more. */ LEAVE,
        /** It may stand in for one that is out. */ SPARE,
        /** It may not any more. */ UNSPARE,
        /** It takes the place of one that nobody has seen again. */ REPLACE,
        /** There is no room for another one. */ FULL
    }

    /** about: whose place it takes or may take; null: it is about the thing itself. */
    public record Next(Step step, @Nullable Want about) { }

    /** now: how the wishes stand that are not with the player; they know which piece only he can allow. */
    public static Next next(List<Want> kit, Asset a, List<Pick> now) {
        for (Want w : kit) if (w.piece() == a.id()) return new Next(after(w), w);
        for (Want w : kit) if (w.spares().contains(a.id())) return new Next(Step.UNSPARE, w);
        for (Pick p : now) if (p.ask() != null && p.ask().id() == a.id()) return new Next(lost(p) ? Step.REPLACE : Step.SPARE, p.want());
        if (kit.size() < MOST) return new Next(Step.JOIN, null);
        for (Pick p : now) if (lost(p)) return new Next(Step.REPLACE, p.want());
        return new Next(Step.FULL, null);
    }

    /** Nobody in the house knows where it is: no place waits for it. */
    private static boolean lost(Pick p) { return p.asset() == null && (p.gap() == Gap.NOT_OWNED || p.gap() == Gap.ASK_FIRST); }

    private static Step after(Want w) {
        if (w.needs().isEmpty()) return w.swap() == Swap.SAME ? w.family().isEmpty() ? Step.ONLY : Step.LIKE : w.swap() == Swap.THIS ? Step.LEAVE : Step.ONLY;
        return w.swap() == Swap.ABLE ? Step.LEAVE : Step.ABLE;
    }

    /** The list after that click. The order stays: the first one is the one that comes into the hand. */
    public static List<Want> done(List<Want> kit, Asset a, Next n) {
        List<Want> out = new ArrayList<>();
        for (Want w : kit) {
            boolean it = n.about != null && w.equals(n.about);
            if (!it) { out.add(w); continue; }
            switch (n.step) {
                case LIKE -> out.add(w.swap(Swap.LIKE));
                case ABLE -> out.add(w.swap(Swap.ABLE));
                case ONLY -> out.add(w.swap(Swap.THIS));
                case SPARE -> out.add(w.spare(a.id(), true));
                case UNSPARE -> out.add(w.spare(a.id(), false));
                case REPLACE -> out.add(Want.of(a).slot(w.slot()));
                case LEAVE -> { }
                case JOIN, FULL -> out.add(w);
            }
        }
        if (n.step == Step.JOIN && out.size() < MOST) out.add(Want.of(a));
        return List.copyOf(out);
    }
}
