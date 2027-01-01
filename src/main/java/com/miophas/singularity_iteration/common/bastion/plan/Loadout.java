// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.plan;

import com.miophas.singularity_iteration.common.armory.mind.Assign;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * 0.1.11.470 (BASTION): what the player wants to have on and with him. A loadout owns nothing: it is a list of wishes, so one drill can be in ten of them.
 * {@link #fit} finds the pieces that meet all wishes together best, and says for each wish that is not met why.
 */
public record Loadout(String name, List<Want> wants) {
    public Loadout { wants = List.copyOf(wants); }

    /** How far a piece may differ from the one that was asked for. Each step allows what the one before it allows. */
    public enum Swap {
        /** This very piece. */ THIS,
        /** Another one of the same type that can do the same. */ SAME,
        /** Anything of the family that can do the same. */ LIKE
    }

    /**
     * @param piece the very piece the player put in, 0: none
     * @param needs what it must be able to do
     * @param must  without it the loadout is not ready; otherwise it is only nice to have
     */
    public record Want(long piece, String type, String family, Set<String> needs, double charge, Swap swap, boolean must) {
        public Want { needs = Set.copyOf(needs); }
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

    /** How well {@code a} meets {@code w}: higher is better, {@link #NO} not at all. The very piece beats every other one, a full one beats an empty one. */
    static double worth(Want w, Asset a) {
        boolean self = w.piece != 0 && a.id() == w.piece;
        if (!self) {
            if (w.swap == Swap.THIS || !a.traits().containsAll(w.needs)) return NO;
            if (!(a.type().equals(w.type) || w.swap == Swap.LIKE && a.family().equals(w.family))) return NO;
        }
        if (a.health() <= 0) return NO;
        double short_ = Math.max(0, w.charge - a.charge());
        return (self ? 1000 : a.type().equals(w.type) ? 100 : 40) + 20 * a.charge() + 5 * a.health() - 30 * short_ - 4 * Math.max(0, a.traits().size() - w.needs.size());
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
            out.add(a != null ? new Pick(w, a, Gap.NONE, null, a.id() != w.piece && w.piece != 0) : gap(w, all, use, can, got));
        }
        return new Fit(out);
    }

    /** A treasured piece is taken when it was asked for: by itself, or by what it can do. */
    private static boolean allowed(Want w, Asset a) { return worth(w, a) > NO && (!a.treasured() || a.id() == w.piece || !w.needs.isEmpty() && w.needs.containsAll(a.traits())); }

    /** The best reason: of all pieces that would do, the one that would do best says why it cannot be had. */
    private static Pick gap(Want w, List<Asset> all, Function<Asset, Use> use, List<Asset> can, int[] got) {
        Asset best = null, ask = null;
        double b = NO, k = NO;
        boolean broken = false;
        for (Asset a : all) {
            double v = worth(w, a);
            if (v == NO) { broken |= a.health() <= 0 && (a.id() == w.piece || a.type().equals(w.type)); continue; }
            boolean free = use.apply(a) == Use.FREE;
            if (free && !allowed(w, a) && v > k) { k = v; ask = a; }
            if (!free && v > b) { b = v; best = a; }
        }
        if (best == null && ask == null) {
            boolean taken = can.stream().anyMatch(a -> allowed(w, a));           // another wish of this loadout got the only one
            return new Pick(w, null, taken ? Gap.IN_USE : broken ? Gap.WORN_OUT : Gap.NOT_OWNED, null, false);
        }
        if (best == null) return new Pick(w, null, Gap.ASK_FIRST, ask, false);
        return new Pick(w, null, switch (use.apply(best)) { case MOVING -> Gap.ON_ITS_WAY; case ASLEEP -> Gap.OUT_OF_REACH; default -> Gap.IN_USE; }, ask, false);
    }
}
