// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.305 (Wingman combat A2): the role of a Wingman in an attacking squad, so that Wingmen with the same weapon no longer
 * fight the same way. The roles are given out by themselves from the weapons and the squad order, among the Wingmen of one
 * owner that attack (Offensive mode, active, in one dimension):
 * <ul>
 *   <li>{@link #SUPPRESSOR}: every ranged Wingman. It prefers ranged mobs and mobs in a group, and its hits slow.</li>
 *   <li>{@link #GUARD}: with {@link #GUARD_FROM} or more attackers, the last melee Wingman (the last one if none is melee): it
 *       stays by the owner as an escort does (threats at the owner, intercepts, shoves).</li>
 *   <li>{@link #VANGUARD}: the melee Wingman with the heaviest weapon (the first in order among equals): it goes at the
 *       mobs head on, prefers the tough ones and the ones coming for the owner, shoves mobs off the owner, draws more mobs.</li>
 *   <li>{@link #FLANKER}: the other melee Wingmen: they come in from behind, join the fights of the squad, finish the
 *       wounded, and a blow in the back does {@link #BACKSTAB}.</li>
 * </ul>
 * Pure rules over {@link Fighter} views; {@link WingmanEntity} applies them.
 */
public enum WingmanRole {
    VANGUARD, FLANKER, SUPPRESSOR, GUARD;

    public static final WingmanRole[] VALUES = values();
    /** Attackers from which one stays as the guard. */
    public static final int GUARD_FROM = 4;
    /** A flanker's blow in the back of a mob; a suppressor's hit slows (ticks, Slowness I). */
    public static final float BACKSTAB = 1.25F;
    public static final int SUPPRESS_TICKS = 40;
    /** Mobs that turn on a vanguard on their own (others: {@link WingmanTargeting#AGGRO_CAP}). */
    public static final int VANGUARD_AGGRO = 5;

    public String key() { return "gui.mio_icif.wingman.role." + name().toLowerCase(Locale.ROOT); }

    @Nullable
    public static WingmanRole byId(int id) { return id >= 0 && id < VALUES.length ? VALUES[id] : null; }

    /** What the rules need of a Wingman: it fights at range; how heavy its weapon is (higher is heavier). */
    public record Fighter(boolean ranged, int heft) { }

    /** The roles of {@code squad} (the attackers, in squad order), one per Wingman. */
    public static List<WingmanRole> assign(List<Fighter> squad) {
        List<WingmanRole> out = new ArrayList<>();
        for (Fighter f : squad) out.add(f.ranged() ? SUPPRESSOR : FLANKER);
        int guard = -1;
        if (squad.size() >= GUARD_FROM) {
            for (int i = squad.size() - 1; i >= 0 && guard < 0; i--) if (!squad.get(i).ranged()) guard = i;
            if (guard < 0) guard = squad.size() - 1;
            out.set(guard, GUARD);
        }
        int vanguard = -1;
        for (int i = 0; i < squad.size(); i++) {
            if (i == guard || squad.get(i).ranged()) continue;
            if (vanguard < 0 || squad.get(i).heft() > squad.get(vanguard).heft()) vanguard = i;
        }
        if (vanguard >= 0) out.set(vanguard, VANGUARD);
        return out;
    }
}
