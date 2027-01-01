// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit.rule;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/**
 * What one piece can run at the same time (0.1.11.447). Any number of units may be installed; the ones that run share the bay of
 * the piece. A quantum piece has two bays: the outer slots and, with a Living Nano Lining, an inner lattice for nano units. A
 * unit that both suits take fits in either.
 */
public final class LoadRules {
    private LoadRules() {}

    public enum Place { OUTER, INNER, EITHER }

    /**
     * One installed unit.
     * @param size       what it takes while it runs (1 for {@link Place#EITHER})
     * @param structural it is part of the piece and always runs (it changes how much the piece stores)
     */
    public record Unit(String key, int size, Place place, boolean structural) {}

    public record Bay(int outer, int inner) {}

    /** What runs, by place. */
    public record Load(int outer, int inner, int either) {
        Load with(Unit u) {
            return switch (u.place()) {
                case OUTER -> new Load(outer + u.size(), inner, either);
                case INNER -> new Load(outer, inner + u.size(), either);
                case EITHER -> new Load(outer, inner, either + u.size());
            };
        }
        public boolean in(Bay bay) {
            return outer <= bay.outer() && inner <= bay.inner() && outer + inner + either <= bay.outer() + bay.inner();
        }
        /** The filled part of the outer bay when the units of either place fill it first. */
        public int outerShown(Bay bay) { return outer + Math.max(0, Math.min(either, bay.outer() - outer)); }
        public int innerShown(Bay bay) { return outer + inner + either - outerShown(bay); }
    }

    private static final Load EMPTY = new Load(0, 0, 0);

    public static Load load(List<Unit> units, Predicate<String> running) {
        Load load = EMPTY;
        for (Unit u : units) if (u.structural() || running.test(u.key())) load = load.with(u);
        return load;
    }

    /**
     * 0.1.11.469: which unit stands in each place of the outer bay, null: a free one. In the order of installation; a unit that either bay takes stands here while there
     * is room next to those that belong here. What is in the inner bay cannot be seen from outside.
     */
    public static String[] places(List<Unit> units, Predicate<String> running, Bay bay) {
        String[] out = new String[Math.max(0, bay.outer())];
        int free = bay.outer() - load(units, running).outer(), at = 0;
        for (Unit u : units) {
            if (u.place() == Place.INNER || !u.structural() && !running.test(u.key())) continue;
            if (u.place() == Place.EITHER) {
                if (free < u.size()) continue;
                free -= u.size();
            }
            for (int i = 0; i < u.size() && at < out.length; i++) out[at++] = u.key();
        }
        return out;
    }

    /** True when everything that runs fits. */
    public static boolean fits(List<Unit> units, Predicate<String> running, Bay bay) { return load(units, running).in(bay); }

    /** True when {@code key} can start next to the units that already run. */
    public static boolean canStart(List<Unit> units, Predicate<String> running, Bay bay, String key) {
        for (Unit u : units) if (u.key().equals(key))
            return u.structural() || running.test(key) || load(units, running).with(u).in(bay);
        return false;
    }

    /**
     * The units that run when {@code weight} decides: structural units first, then by weight, the order of installation on a tie.
     * One that no longer fits is passed over (a smaller one behind it may fit), so a unit of weight 0 runs only when there is
     * room left; one with a negative weight stays stowed.
     */
    public static Set<String> arrange(List<Unit> units, Bay bay, ToIntFunction<String> weight) {
        List<Unit> order = new ArrayList<>(units);
        order.sort(Comparator.comparingInt((Unit u) -> u.structural() ? Integer.MIN_VALUE : -weight.applyAsInt(u.key())));
        Set<String> run = new LinkedHashSet<>();
        Load load = EMPTY;
        for (Unit u : order) {
            if (!u.structural() && weight.applyAsInt(u.key()) < 0) continue;
            Load next = load.with(u);
            if (!u.structural() && !next.in(bay)) continue;
            run.add(u.key());
            load = next;
        }
        return run;
    }

    /** The part of {@code wanted} that fits; what goes first is decided as in {@link #arrange}. The same set when all of it fits. */
    public static Set<String> trim(List<Unit> units, Bay bay, Predicate<String> wanted, ToIntFunction<String> weight) {
        return arrange(units, bay, key -> wanted.test(key) ? Math.max(0, weight.applyAsInt(key)) : -1);
    }

    /**
     * What runs after {@code key} was started by hand: the lightest units make room for it, and none more than has to. Null when
     * it does not fit at all.
     */
    public static Set<String> makeRoom(List<Unit> units, Bay bay, Predicate<String> running, String key, ToIntFunction<String> weight) {
        Unit wanted = null;
        List<Unit> on = new ArrayList<>();
        for (Unit u : units) {
            if (u.key().equals(key)) wanted = u;
            else if (u.structural() || running.test(u.key())) on.add(u);
        }
        if (wanted == null) return null;
        on.sort(Comparator.comparingInt((Unit u) -> u.structural() ? Integer.MIN_VALUE : -weight.applyAsInt(u.key())));
        Load load = EMPTY.with(wanted);
        for (Unit u : on) if (u.structural()) load = load.with(u);
        if (!load.in(bay)) return null;
        Set<String> run = new LinkedHashSet<>();
        for (Unit u : on) {
            Load next = u.structural() ? load : load.with(u);
            if (!next.in(bay)) continue;
            run.add(u.key());
            load = next;
        }
        run.add(key);
        return run;
    }
}
