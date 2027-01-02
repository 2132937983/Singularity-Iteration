// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.plan;

import com.miophas.singularity_iteration.common.armory.mind.Assign;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * 0.1.11.470 (BASTION): what the player wants to have on and with him. A loadout owns nothing: it is a list of wishes, so one drill can be in ten of them.
 * {@link #fit} finds the pieces that meet all wishes together best, and says for each wish that is not met why.
 */
public record Loadout(String name, List<Want> wants) {
    public Loadout { wants = List.copyOf(wants); }

    /**
     * How far a piece may differ from the one that was asked for. Each step allows what the one before it allows. What is somebody's own ({@link Nature.Care#UNIQUE}) is beyond all of
     * them: it comes only when it was named, as the piece itself or as a {@link Want#spares spare}.
     */
    public enum Swap {
        /** This very piece, and its spares. */ THIS,
        /** A plain one of the same type. */ SAME,
        /** A plain one that is good for the same. */ LIKE,
        /** Also an enchanted one, if it is enchanted at least as well. */ ABLE
    }

    /**
     * @param piece  the very piece the player put in, 0: none
     * @param needs  what another one must be able to do, and how well
     * @param charge what it should have at least, 0 to 1
     * @param must   without it the loadout is not ready; otherwise it is only nice to have
     * @param spares pieces that the player named to stand in for it, however much they are his own
     * @param slot   the place of the quick bar that it had when it went home last, -1: none (0.1.11.485)
     */
    public record Want(long piece, String type, String family, Map<String, Integer> needs, double charge, Swap swap, boolean must, Set<Long> spares, int slot) {
        public Want { needs = Map.copyOf(needs); spares = Set.copyOf(spares); slot = slot < 0 || slot > 8 ? -1 : slot; }

        public Want(long piece, String type, String family, Map<String, Integer> needs, double charge, Swap swap, boolean must, Set<Long> spares) { this(piece, type, family, needs, charge, swap, must, spares, -1); }

        public Want(long piece, String type, String family, Set<String> needs, double charge, Swap swap, boolean must) { this(piece, type, family, Asset.once(needs), charge, swap, must, Set.of()); }

        /** This one. When it is a plain one, another plain one is as good; what somebody has made his own is not replaced by anything that he has not named. */
        public static Want of(Asset a) { return new Want(a.id(), a.type(), a.family(), a.traits(), 0, a.treasured() ? Swap.THIS : Swap.SAME, false, Set.of()); }

        public Want swap(Swap s) { return new Want(piece, type, family, needs, charge, s, must, spares, slot); }

        public Want slot(int at) { return new Want(piece, type, family, needs, charge, swap, must, spares, at); }

        /** {@code id} may stand in for it, or may not any more. */
        public Want spare(long id, boolean may) {
            Set<Long> next = new HashSet<>(spares);
            if (may) next.add(id); else next.remove(id);
            return new Want(piece, type, family, needs, charge, swap, must, next, slot);
        }
    }

    /** Why a piece cannot be had now. FREE: it can. */
    public enum Use { FREE, WORN, RESERVED, MOVING, ASLEEP }

    public enum Gap { NONE, NOT_OWNED, IN_USE, ON_ITS_WAY, OUT_OF_REACH, WORN_OUT, ASK_FIRST }

    /** asset: what was found, null: nothing. ask: a piece that would do, but only the player can say so. */
    public record Pick(Want want, Asset asset, Gap gap, Asset ask, boolean standIn) { }

    public record Fit(List<Pick> picks) {
        public boolean complete() { return picks.stream().noneMatch(p -> p.want.must && p.asset == null); }

        public int missing() { return (int) picks.stream().filter(p -> p.want.must && p.asset == null).count(); }

        /** The least charge among what must be there, 0 to 1. */
        public double charge() { return picks.stream().filter(p -> p.want.must && p.asset != null).mapToDouble(p -> p.asset.charge()).min().orElse(0); }
    }

    private static final double NO = Double.NEGATIVE_INFINITY;
    /** A stand-in that is as good as broken or empty is none. */
    private static final double LEAST = .05;

    /** How well {@code a} would do for {@code w}, whether it may be taken or not: higher is better, {@link #NO} not at all. The very piece beats every other one, a named spare comes next, a full one beats an empty one. */
    static double worth(Want w, Asset a) {
        boolean self = w.piece != 0 && a.id() == w.piece, spare = w.spares.contains(a.id());
        if (a.health() <= 0) return NO;
        if (!self) {
            if (a.health() < LEAST || a.charge() < LEAST) return NO;
            if (!spare && !(a.type().equals(w.type) || !w.family.isEmpty() && a.family().equals(w.family))) return NO;
            if (!spare) for (var n : w.needs.entrySet()) if (a.traits().getOrDefault(n.getKey(), 0) < n.getValue()) return NO;
        }
        double short_ = Math.max(0, w.charge - a.charge());
        return (self ? 1000 : spare ? 400 : a.type().equals(w.type) ? 100 : 40) + 20 * a.charge() + 5 * a.health() - 30 * short_ - 4 * Math.max(0, a.traits().size() - w.needs.size());
    }

    /** {@code use}: whether a piece can be had now. Every piece is used at most once. */
    public Fit fit(List<Asset> all, Function<Asset, Use> use) {
        int n = wants.size();
        List<Asset> can = new ArrayList<>();
        for (Asset a : all) if (use.apply(a) == Use.FREE && wants.stream().anyMatch(w -> allowed(w, a))) can.add(a);
        double[][] gain = new double[n][can.size() + n];
        for (int i = 0; i < n; i++) for (int j = 0; j < gain[i].length; j++) {
            Want w = wants.get(i);
            gain[i][j] = j >= can.size() ? 0 : allowed(w, can.get(j)) ? worth(w, can.get(j)) + (w.must ? 5000 : 0) : NO;
        }
        int[] got = Assign.best(gain);
        List<Pick> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            Want w = wants.get(i);
            Asset a = got[i] >= 0 && got[i] < can.size() ? can.get(got[i]) : null;
            out.add(a != null ? new Pick(w, a, Gap.NONE, null, a.id() != w.piece && w.piece != 0) : gap(w, all, use, can));
        }
        return new Fit(out);
    }

    /**
     * Whether the house may take {@code a} for {@code w} by itself. Of two things that can do the same, only the plain one is as good as the other: an enchantment of the same name says
     * nothing about the years that somebody has carried it. (Until 0.1.11.479 it was taken when the lost one had had the same enchantments.)
     */
    static boolean allowed(Want w, Asset a) {
        if (worth(w, a) == NO) return false;
        if (w.piece != 0 && a.id() == w.piece || w.spares.contains(a.id())) return true;
        if (!a.type().equals(w.type) && w.swap.compareTo(Swap.LIKE) < 0) return false;
        return switch (a.care()) {
            case PLAIN -> w.swap != Swap.THIS;
            case WORKED -> w.swap == Swap.ABLE;
            case UNIQUE -> false;
        };
    }

    /** Why there is nothing for it. The piece itself says so when it is known; if not, the best of those that may be taken; and beside that, one that only the player can allow. */
    private static Pick gap(Want w, List<Asset> all, Function<Asset, Use> use, List<Asset> can) {
        Asset ask = null, held = null, self = null;
        double k = NO, b = NO;
        boolean broken = false;
        for (Asset a : all) {
            if (w.piece != 0 && a.id() == w.piece) self = a;
            double v = worth(w, a);
            if (v == NO) { broken |= a.health() <= 0 && a.type().equals(w.type) && a.care() == Nature.Care.PLAIN && w.swap != Swap.THIS; continue; }
            boolean free = use.apply(a) == Use.FREE, may = allowed(w, a);
            if (free && !may && v > k) { k = v; ask = a; }
            if (!free && may && v > b) { b = v; held = a; }
        }
        Gap why;
        if (self != null && self.health() <= 0) why = Gap.WORN_OUT;
        else if (held != null) why = switch (use.apply(held)) { case MOVING -> Gap.ON_ITS_WAY; case ASLEEP -> Gap.OUT_OF_REACH; default -> Gap.IN_USE; };
        else if (can.stream().anyMatch(a -> allowed(w, a))) why = Gap.IN_USE;      // another wish of this loadout got the only one
        else why = ask != null ? Gap.ASK_FIRST : broken ? Gap.WORN_OUT : Gap.NOT_OWNED;
        return new Pick(w, null, why, ask, false);
    }
}
