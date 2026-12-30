// SPDX-License-Identifier: Apache-2.0
package lab;

import com.miophas.singularity_iteration.common.suit.rule.Blueprint;
import com.miophas.singularity_iteration.common.suit.rule.Discipline;
import com.miophas.singularity_iteration.common.suit.rule.Figure;
import com.miophas.singularity_iteration.common.suit.rule.LevelRules;
import com.miophas.singularity_iteration.common.suit.rule.LoadRules;
import com.miophas.singularity_iteration.common.suit.rule.Scheme;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** One suit with what is in it, and what of that runs: the arrangement, the levels and the couplings by the rules of the game. */
final class Suit {
    static final String SLOTS = "HCLF";

    boolean nano;
    /** The Living Nano Lining, all pieces or none. */
    boolean lined;
    /** Expansion of each piece, 0..2. */
    int extra;
    int tier = 2;
    Scheme scheme = Scheme.COMBAT;
    Discipline focus, second, core;
    boolean totality;
    /** "H:unit" for a unit that is not in the piece. */
    final Set<String> out = new HashSet<>();

    static Suit of(boolean nano, boolean lined, int extra, Scheme scheme) {
        Suit s = new Suit();
        s.nano = nano;
        s.lined = lined;
        s.extra = extra;
        return s.in(scheme);
    }

    /** Units that count per piece; a second one of any other is a spare. */
    private static final Set<Blueprint> PER_PIECE = EnumSet.of(Blueprint.MICRO_CAPACITOR, Blueprint.THERMOREGULATOR);

    /**
     * A complete suit as somebody who thinks about it would build it: each unit once, in the piece where all four schemes together
     * get the most out of the bays (all places are tried).
     */
    static Suit complete(boolean nano, boolean lined, int extra, Scheme scheme) {
        Suit s = of(nano, lined, extra, scheme);
        s.out.addAll(BEST.computeIfAbsent(nano + "/" + lined + "/" + extra, k -> place(nano, lined, extra)));
        return s;
    }

    private static final Map<String, Set<String>> BEST = new java.util.HashMap<>();

    private static Set<String> place(boolean nano, boolean lined, int extra) {
        Suit s = of(nano, lined, extra, Scheme.COMBAT);
        List<Blueprint> free = new ArrayList<>();
        for (Blueprint b : Blueprint.VALUES) if (b.fits.length() > 1 && !PER_PIECE.contains(b) && (nano ? b.nano : b.quantum || lined)) free.add(b);
        int[] at = new int[free.size()];
        Set<String> best = null;
        long top = -1;
        while (true) {
            s.out.clear();
            for (int i = 0; i < at.length; i++) for (int k = 0; k < free.get(i).fits.length(); k++) if (k != at[i]) s.out.add(free.get(i).fits.charAt(k) + ":" + free.get(i).id);
            long sum = 0;
            for (Scheme scheme : Scheme.VALUES) for (Blueprint b : running(s.in(scheme).pieces())) sum += b.weight(scheme);
            if (sum > top) { top = sum; best = new HashSet<>(s.out); }
            int i = 0;
            while (i < at.length && ++at[i] == free.get(i).fits.length()) at[i++] = 0;
            if (i == at.length) return best;
        }
    }

    Suit in(Scheme to) {
        scheme = to;
        focus = to.focus;
        second = to.second;
        return this;
    }

    record Piece(char slot, LoadRules.Bay bay, List<LoadRules.Unit> units, Set<String> runs) {}

    LoadRules.Bay bay(char slot) {
        int base = Facts.BAYS.get(nano ? "nano" : "quantum")[SLOTS.indexOf(slot)];
        return nano ? new LoadRules.Bay(base + (int) Facts.number("LATTICE_STEP") * extra, 0)
            : new LoadRules.Bay(base + extra, lined ? (int) Facts.number("LIVING_LINING_LP") : 0);
    }

    List<LoadRules.Unit> units(char slot) {
        List<LoadRules.Unit> units = new ArrayList<>();
        for (Blueprint b : Blueprint.VALUES)
            if (b.fits.indexOf(slot) >= 0 && (nano ? b.nano : b.quantum || lined) && !out.contains(slot + ":" + b.id)) units.add(b.in(nano));
        return units;
    }

    Piece piece(char slot) {
        List<LoadRules.Unit> units = units(slot);
        LoadRules.Bay bay = bay(slot);
        return new Piece(slot, bay, units, LoadRules.arrange(units, bay, key -> Blueprint.byId(key).weight(scheme)));
    }

    List<Piece> pieces() {
        List<Piece> out = new ArrayList<>(4);
        for (char slot : SLOTS.toCharArray()) out.add(piece(slot));
        return out;
    }

    static Set<Blueprint> running(List<Piece> pieces) {
        Set<Blueprint> on = EnumSet.noneOf(Blueprint.class);
        for (Piece p : pieces) for (String key : p.runs()) on.add(Blueprint.byId(key));
        return on;
    }

    /** Level of each unit that runs. */
    Map<Blueprint, Integer> levels() {
        Set<Blueprint> on = running(pieces());
        Map<Blueprint, Integer> levels = new EnumMap<>(Blueprint.class);
        Discipline also = on.contains(Blueprint.COMPUTE_CORE) ? second : null;
        for (Blueprint b : on)
            levels.put(b, LevelRules.level(b.is(Blueprint.Trait.MK2) ? tier : 1, LevelRules.resonant(b.discipline, focus, also, core, totality)));
        return levels;
    }

    static List<Facts.Coupling> couplings(Map<Blueprint, Integer> levels) {
        return Facts.COUPLINGS.stream().filter(c -> levels.containsKey(Blueprint.byId(c.from())) && levels.containsKey(Blueprint.byId(c.to()))).toList();
    }

    /** EU/t when everything that runs has work. */
    static long drain(Map<Blueprint, Integer> levels) { return levels.keySet().stream().mapToLong(b -> b.drain).sum(); }

    long capacity() {
        long piece = nano ? 1_000_000L : 10_000_000L, all = 0;
        for (Piece p : pieces()) all += piece + (p.runs().contains(Blueprint.MICRO_CAPACITOR.id) ? Figure.STORAGE.i(tier) : 0);
        return all;
    }

    float heatCap() {
        float cap = 100;
        for (Piece p : pieces()) if (p.runs().contains(Blueprint.THERMOREGULATOR.id)) cap += Figure.HEAT_ROOM.f(levels().get(Blueprint.THERMOREGULATOR));
        return cap;
    }

    float coherenceMax() { return 100 + Figure.COHERENCE_ROOM.f(levels().getOrDefault(Blueprint.COHERENCE_CAPACITOR, 0)); }
}
