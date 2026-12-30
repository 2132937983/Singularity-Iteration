// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit.rule;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Which unit took over which (0.1.11.447). Nine single-effect units became parts of complete machines. A stored old id counts as
 * the new unit wherever it is read, so a suit in a chest or on a Wingman works before anybody touches it; {@link #migrate}
 * rewrites the list of a piece once and says which items go back to the player.
 */
public final class UnitLineage {
    private UnitLineage() {}

    private static final Map<String, String> INTO = new LinkedHashMap<>();
    static {
        INTO.put("ballistic", "smart_guidance");
        INTO.put("blast_warning", "threat_sensor");
        INTO.put("thermal_camo", "optical_camo");
        INTO.put("jammer", "emp_emitter");
        INTO.put("gecko_setae", "shock_gel");
        INTO.put("heat_sink_fins", "thermoregulator");
        INTO.put("hydrophobic", "toxin_filter");
        INTO.put("kinetic_generator", "micro_capacitor");
        INTO.put("solar_skin", "micro_capacitor");
    }

    /** Old id to new id, in the order of the table. */
    public static Map<String, String> table() { return java.util.Collections.unmodifiableMap(INTO); }

    /** The unit that {@code id} is now (itself unless it was merged). */
    public static String current(String id) {
        String into = INTO.get(id);
        return into == null ? id : into;
    }

    public static boolean merged(String id) { return INTO.containsKey(id); }

    /** The old units that {@code id} took over (empty for most). */
    public static List<String> sources(String id) {
        List<String> out = new ArrayList<>(2);
        INTO.forEach((from, into) -> { if (into.equals(id)) out.add(from); });
        return out;
    }

    /** One item that goes back: the stored id and its tier. */
    public record Refund(String id, int tier) {}

    /**
     * @param ids     the new list, in the old order
     * @param mk2     the units of it that are Mk.II
     * @param refunds the units that found their place taken, one item each
     * @param origins new id to the stored ids that ended in it (only for units that had an old id among them)
     */
    public record Result(List<String> ids, Set<String> mk2, List<Refund> refunds, Map<String, List<String>> origins) {}

    /** True when the list holds an old id. */
    public static boolean needed(List<String> ids) {
        for (int i = 0; i < ids.size(); i++) if (INTO.containsKey(ids.get(i))) return true;
        return false;
    }

    /**
     * The list of one piece in the new units. Two stored units that are the same unit now: the higher tier stays (on a tie the
     * unit that already had the new id), the other one is refunded as it was. Running it again changes nothing.
     */
    public static Result migrate(List<String> ids, Collection<String> mk2) {
        Map<String, String> kept = new LinkedHashMap<>();      // new id -> stored id that holds the place
        Map<String, List<String>> origins = new LinkedHashMap<>();
        List<Refund> refunds = new ArrayList<>();
        for (String id : ids) {
            String now = current(id);
            String holder = kept.get(now);
            origins.computeIfAbsent(now, k -> new ArrayList<>()).add(id);
            if (holder == null) { kept.put(now, id); continue; }
            int mine = tier(id, mk2), theirs = tier(holder, mk2);
            boolean take = mine > theirs || mine == theirs && id.equals(now) && !holder.equals(now);
            if (take) kept.put(now, id);
            String loser = take ? holder : id;
            refunds.add(new Refund(loser, tier(loser, mk2)));
        }
        Set<String> high = new LinkedHashSet<>();
        kept.forEach((now, stored) -> { if (tier(stored, mk2) > 1) high.add(now); });
        origins.values().removeIf(list -> list.stream().noneMatch(INTO::containsKey));
        return new Result(List.copyOf(kept.keySet()), high, refunds, origins);
    }

    private static int tier(String id, Collection<String> mk2) { return mk2.contains(id) ? 2 : 1; }
}
