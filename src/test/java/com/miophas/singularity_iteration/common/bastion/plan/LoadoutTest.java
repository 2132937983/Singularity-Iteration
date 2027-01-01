// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.plan;

import com.miophas.singularity_iteration.common.bastion.plan.Loadout.*;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** A loadout finds the right pieces, never takes what it must not, and says why something is missing. */
class LoadoutTest {
    static Asset a(long id, String type, String family, double charge, boolean treasured, String... traits) { return new Asset(id, type, family, Set.of(traits), charge, 1, treasured, 1); }
    static Want w(long piece, String type, String family, Swap swap, String... needs) { return new Want(piece, type, family, Set.of(needs), .5, swap, true); }

    @Test void oneDrillIsInManyLoadouts() {
        List<Asset> all = List.of(a(1, "drill", "pickaxe", 1, false), a(2, "saber", "sword", 1, false));
        for (String n : new String[]{"mine", "build", "travel"}) {
            Fit f = new Loadout(n, List.of(w(1, "drill", "pickaxe", Swap.THIS))).fit(all, x -> Use.FREE);
            assertTrue(f.complete());
            assertEquals(1, f.picks().get(0).asset().id());
        }
    }

    @Test void whatIsTreasuredIsOnlyOffered() {
        List<Asset> all = List.of(a(5, "drill", "pickaxe", 1, true, "silk_touch"));
        Pick p = new Loadout("x", List.of(w(0, "drill", "pickaxe", Swap.LIKE))).fit(all, x -> Use.FREE).picks().get(0);
        assertNull(p.asset());
        assertEquals(Gap.ASK_FIRST, p.gap());
        assertEquals(5, p.ask().id());
        assertEquals(5, new Loadout("x", List.of(w(0, "drill", "pickaxe", Swap.SAME, "silk_touch"))).fit(all, x -> Use.FREE).picks().get(0).asset().id(), "asked for by what it can do");
        assertEquals(5, new Loadout("x", List.of(w(5, "drill", "pickaxe", Swap.THIS))).fit(all, x -> Use.FREE).picks().get(0).asset().id(), "asked for by itself");
    }

    @Test void aStandInMustDoTheWork() {
        List<Asset> all = List.of(a(2, "drill", "pickaxe", 1, false), a(3, "iridium_drill", "pickaxe", 1, false, "fortune"));
        Pick p = new Loadout("x", List.of(w(1, "drill", "pickaxe", Swap.LIKE, "fortune"))).fit(all, x -> Use.FREE).picks().get(0);
        assertEquals(3, p.asset().id());
        assertTrue(p.standIn());
        assertNull(new Loadout("x", List.of(w(1, "drill", "pickaxe", Swap.SAME, "fortune"))).fit(all, x -> Use.FREE).picks().get(0).asset());
    }

    @Test void itSaysWhy() {
        Asset worn = a(1, "drill", "pickaxe", 1, false);
        Loadout l = new Loadout("x", List.of(w(1, "drill", "pickaxe", Swap.THIS)));
        assertEquals(Gap.IN_USE, l.fit(List.of(worn), x -> Use.WORN).picks().get(0).gap());
        assertEquals(Gap.ON_ITS_WAY, l.fit(List.of(worn), x -> Use.MOVING).picks().get(0).gap());
        assertEquals(Gap.OUT_OF_REACH, l.fit(List.of(worn), x -> Use.ASLEEP).picks().get(0).gap());
        assertEquals(Gap.NOT_OWNED, l.fit(List.of(), x -> Use.FREE).picks().get(0).gap());
        assertEquals(Gap.WORN_OUT, l.fit(List.of(new Asset(1, "drill", "pickaxe", Set.of(), 1, 0, false, 1)), x -> Use.FREE).picks().get(0).gap());
        Fit two = new Loadout("x", List.of(w(0, "drill", "pickaxe", Swap.SAME), w(0, "drill", "pickaxe", Swap.SAME))).fit(List.of(worn), x -> Use.FREE);
        assertEquals(1, two.missing());
        assertTrue(two.picks().stream().anyMatch(p -> p.gap() == Gap.IN_USE));
    }

    /** A thousand random cupboards: no piece twice, nothing that was not allowed, and as many wishes met as can be. */
    @Test void alwaysAsManyAsPossible() {
        Random r = new Random(4);
        String[] types = {"a", "b", "c"}, traits = {"t", "u"};
        for (int k = 0; k < 1000; k++) {
            List<Asset> all = new ArrayList<>();
            for (int i = 0, n = r.nextInt(7); i < n; i++) { String t = types[r.nextInt(3)]; all.add(new Asset(i + 1, t, t.equals("c") ? "g" : "f", r.nextBoolean() ? Set.of() : Set.of(traits[r.nextInt(2)]), r.nextDouble(), r.nextInt(5) == 0 ? 0 : 1, r.nextInt(3) == 0, 1)); }
            List<Want> wants = new ArrayList<>();
            for (int i = 0, n = 1 + r.nextInt(4); i < n; i++) { String t = types[r.nextInt(3)]; wants.add(new Want(r.nextInt(4), t, t.equals("c") ? "g" : "f", r.nextBoolean() ? Set.of() : Set.of(traits[r.nextInt(2)]), .5, Swap.values()[r.nextInt(3)], true)); }
            Map<Long, Use> use = new java.util.HashMap<>();
            for (Asset x : all) use.put(x.id(), Use.values()[r.nextInt(5)]);
            Fit f = new Loadout("x", wants).fit(all, x -> use.get(x.id()));
            Set<Long> taken = new HashSet<>();
            for (Pick p : f.picks()) {
                if (p.asset() == null) { assertNotEquals(Gap.NONE, p.gap()); continue; }
                assertTrue(taken.add(p.asset().id()), "one piece for two wishes");
                assertEquals(Use.FREE, use.get(p.asset().id()));
                assertTrue(p.asset().id() == p.want().piece() || p.asset().traits().containsAll(p.want().needs()));
                assertTrue(!p.asset().treasured() || p.asset().id() == p.want().piece() || p.want().needs().containsAll(p.asset().traits()) && !p.want().needs().isEmpty());
                assertTrue(p.asset().health() > 0);
            }
            assertEquals(most(wants, all, use, 0, new HashSet<>()), taken.size(), "round " + k);
        }
    }

    private static int most(List<Want> w, List<Asset> all, Map<Long, Use> use, int i, Set<Long> used) {
        if (i == w.size()) return 0;
        int best = most(w, all, use, i + 1, used);
        for (Asset a : all) {
            if (used.contains(a.id()) || use.get(a.id()) != Use.FREE) continue;
            Want x = w.get(i);
            if (Loadout.worth(x, a) == Double.NEGATIVE_INFINITY || a.treasured() && a.id() != x.piece() && (x.needs().isEmpty() || !x.needs().containsAll(a.traits()))) continue;
            used.add(a.id());
            best = Math.max(best, 1 + most(w, all, use, i + 1, used));
            used.remove(a.id());
        }
        return best;
    }
}
