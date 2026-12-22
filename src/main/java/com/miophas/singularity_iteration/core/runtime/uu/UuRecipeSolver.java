// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.uu;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Works out what everything costs by the cheapest of its recipes, from what has a set price. Nothing gets a price from itself:
 * a recipe is not used for what one of its inputs is made of. A limit on the work keeps a broken recipe set from holding the
 * server; what was found until then stays right, it may only be too dear.
 */
public final class UuRecipeSolver<K> {
    /** One way to fill a slot: what is used up, and what comes back (a bucket) or null. */
    public record Choice<K>(K consumed, K returned) { }

    /** @param overhead what the recipe costs besides its inputs; {@code eu}: the EU that is a part of it (0.1.11.260) */
    public record Rule<K>(String id, K output, int outputCount, List<List<Choice<K>>> slots, double overhead, long eu) {
        public static final int MAX_CHOICES = 4096;

        public Rule(String id, K output, int outputCount, List<List<Choice<K>>> slots, double overhead) {
            this(id, output, outputCount, slots, overhead, 0);
        }
        public Rule {
            if (id == null || output == null || outputCount < 1 || outputCount > 64
                    || slots == null || slots.isEmpty() || slots.size() > 81
                    || !Double.isFinite(overhead) || overhead <= 0 || eu < 0) throw new IllegalArgumentException("Recipe bounds");
            slots = slots.stream().map(List::copyOf).toList();
            if (slots.stream().anyMatch(s -> s.isEmpty() || s.size() > MAX_CHOICES
                    || s.stream().anyMatch(c -> c.consumed() == null))) throw new IllegalArgumentException("Ingredient bounds");
        }
    }

    /** 0.1.11.260: one input of the recipe a value comes from: its choice, and what that cost (less what it gives back). */
    public record Part<K>(Choice<K> choice, double amount) { }

    /** 0.1.11.260: the recipe a value comes from. (overhead + amounts of the parts) / output count is the value. */
    public record Route<K>(Rule<K> rule, List<Part<K>> parts) {
        public Route { parts = List.copyOf(parts); }
        public double cost() {
            double total = rule.overhead();
            for (var part : parts) total += part.amount();
            return total / rule.outputCount();
        }
    }

    /** @param routes of the derived values; a fixed one has none. {@code complete}: false when the limit of the work was reached */
    public record Solution<K>(Map<K, Double> values, int derived, long work, boolean complete, Map<K, Route<K>> routes) { }

    /** The choices of a slot, by the numbers of their keys; -1 for nothing that comes back. */
    private record Slot<K>(List<Choice<K>> choices, int[] consumed, int[] returned) { }

    /** A recipe with each different slot once: {@code slotOf} tells which one each slot is. */
    private record Compiled<K>(Rule<K> rule, int output, List<Slot<K>> slots, int[] slotOf) { }

    private static final int[] NONE = {};
    /** What is made of more different things than this has no price (it would come from a chain of recipes without an end). */
    private static final int MAX_ANCESTORS = 4096;

    private final long maxWork;
    private final Map<K, Integer> numbers = new HashMap<>();
    private long work;

    /** @param maxWork how many choices are looked at in all */
    public UuRecipeSolver(long maxWork) {
        if (maxWork < 1) throw new IllegalArgumentException("Solver bounds");
        this.maxWork = maxWork;
    }

    private int number(K key) { return numbers.computeIfAbsent(key, ignored -> numbers.size()); }

    public Solution<K> solve(Map<K, Double> fixed, List<Rule<K>> rules) {
        numbers.clear();
        work = 0;
        for (var row : fixed.entrySet()) {
            if (row.getKey() == null || !valid(row.getValue())) throw new IllegalArgumentException("Set price of " + row.getKey());
            number(row.getKey());
        }
        List<Compiled<K>> recipes = compile(fixed, rules);
        int size = numbers.size();
        double[] price = new double[size];
        Arrays.fill(price, Double.NaN);
        fixed.forEach((key, value) -> price[numbers.get(key)] = value);
        // what each derived value is made of, itself included, in order; a set price is made of nothing
        int[][] madeOf = new int[size][];
        Arrays.fill(madeOf, NONE);
        int[][] users = users(recipes, size);
        Map<K, Route<K>> routes = new HashMap<>();
        // each recipe is looked at once, and again when one of its inputs got cheaper
        int[] queue = new int[recipes.size() + 1];
        boolean[] queued = new boolean[recipes.size()];
        int head = 0, tail = 0;
        for (int i = 0; i < recipes.size(); i++) { queue[tail++] = i; queued[i] = true; }
        while (head != tail && work <= maxWork) {
            int at = queue[head];
            head = (head + 1) % queue.length;
            queued[at] = false;
            var recipe = recipes.get(at);
            int out = recipe.output();
            int[] taken = new int[recipe.slots().size()];
            double[] amounts = new double[taken.length];
            boolean possible = true;
            for (int s = 0; s < taken.length && possible; s++) {
                taken[s] = cheapest(recipe.slots().get(s), out, price, madeOf);
                possible = taken[s] >= 0;
                if (possible) amounts[s] = amount(recipe.slots().get(s), taken[s], price);
            }
            if (!possible) continue;
            double total = recipe.rule().overhead();
            for (int s : recipe.slotOf()) total += amounts[s];
            double value = total / recipe.rule().outputCount();
            if (!valid(value) || value >= price[out]) continue;
            int[] parts = {out};
            for (int s = 0; s < taken.length; s++) {
                parts = union(parts, madeOf[recipe.slots().get(s).consumed()[taken[s]]]);
                int returned = recipe.slots().get(s).returned()[taken[s]];
                if (returned >= 0) parts = union(parts, madeOf[returned]);
            }
            if (parts.length > MAX_ANCESTORS) continue;
            price[out] = value;
            madeOf[out] = parts;
            List<Part<K>> route = new ArrayList<>(recipe.slotOf().length);
            for (int s : recipe.slotOf()) route.add(new Part<>(recipe.slots().get(s).choices().get(taken[s]), amounts[s]));
            routes.put(recipe.rule().output(), new Route<>(recipe.rule(), route));
            for (int user : users[out]) if (!queued[user]) {
                queued[user] = true;
                queue[tail] = user;
                tail = (tail + 1) % queue.length;
            }
        }
        Map<K, Double> values = new HashMap<>();
        numbers.forEach((key, i) -> { if (!Double.isNaN(price[i])) values.put(key, price[i]); });
        return new Solution<>(Map.copyOf(values), values.size() - fixed.size(), work, head == tail, Map.copyOf(routes));
    }

    /** The recipes for what has no set price. A list of choices that several slots share is looked at once. */
    private List<Compiled<K>> compile(Map<K, Double> fixed, List<Rule<K>> rules) {
        Map<List<Choice<K>>, Slot<K>> known = new IdentityHashMap<>();
        List<Compiled<K>> out = new ArrayList<>(rules.size());
        for (var rule : rules) {
            if (fixed.containsKey(rule.output())) continue;
            List<Slot<K>> slots = new ArrayList<>();
            int[] slotOf = new int[rule.slots().size()];
            for (int i = 0; i < slotOf.length; i++) {
                Slot<K> slot = known.computeIfAbsent(rule.slots().get(i), choices -> new Slot<>(choices,
                    choices.stream().mapToInt(choice -> number(choice.consumed())).toArray(),
                    choices.stream().mapToInt(choice -> choice.returned() == null ? -1 : number(choice.returned())).toArray()));
                int at = 0;
                while (at < slots.size() && slots.get(at) != slot) at++;
                if (at == slots.size()) slots.add(slot);
                slotOf[i] = at;
            }
            out.add(new Compiled<>(rule, number(rule.output()), slots, slotOf));
        }
        return out;
    }

    /** For each key, the recipes that can use it or give it back. */
    private static <K> int[][] users(List<Compiled<K>> recipes, int size) {
        int[] count = new int[size], last = new int[size];
        int[][] out = new int[size][];
        for (int pass = 0; pass < 2; pass++) {
            Arrays.fill(last, -1);
            for (int i = 0; i < recipes.size(); i++) for (var slot : recipes.get(i).slots())
                for (int[] keys : new int[][]{slot.consumed(), slot.returned()}) for (int key : keys) {
                    if (key < 0 || last[key] == i) continue;
                    last[key] = i;
                    if (pass == 1) out[key][count[key]] = i;
                    count[key]++;
                }
            if (pass == 0) for (int key = 0; key < size; key++) { out[key] = count[key] == 0 ? NONE : new int[count[key]]; count[key] = 0; }
        }
        return out;
    }

    private static double amount(Slot<?> slot, int choice, double[] price) {
        int returned = slot.returned()[choice];
        return price[slot.consumed()[choice]] - (returned < 0 ? 0 : price[returned]);
    }

    /** The cheapest choice that has a price and is not made of {@code out}, or -1. */
    private int cheapest(Slot<?> slot, int out, double[] price, int[][] madeOf) {
        int best = -1;
        double least = Double.POSITIVE_INFINITY;
        work += slot.consumed().length;
        for (int i = 0; i < slot.consumed().length; i++) {
            double amount = amount(slot, i, price);
            if (!(amount >= 0 && amount < least)) continue;   // also without a price (NaN)
            int returned = slot.returned()[i];
            if (Arrays.binarySearch(madeOf[slot.consumed()[i]], out) >= 0 || returned >= 0 && Arrays.binarySearch(madeOf[returned], out) >= 0) continue;
            least = amount;
            best = i;
        }
        return best;
    }

    /** Both ordered lists as one. */
    private static int[] union(int[] a, int[] b) {
        if (b.length == 0) return a;
        int[] out = new int[a.length + b.length];
        int i = 0, j = 0, n = 0;
        while (i < a.length || j < b.length) {
            int next = j >= b.length || i < a.length && a[i] <= b[j] ? a[i] : b[j];
            if (i < a.length && a[i] == next) i++;
            if (j < b.length && b[j] == next) j++;
            out[n++] = next;
        }
        return n == out.length ? out : Arrays.copyOf(out, n);
    }

    private static boolean valid(Double value) {
        return value != null && Double.isFinite(value) && value > 0 && value < Long.MAX_VALUE / 1000.0;
    }
}
