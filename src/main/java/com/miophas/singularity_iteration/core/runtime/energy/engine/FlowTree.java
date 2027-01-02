// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy.engine;

import java.util.Arrays;

/**
 * 0.1.11.472: the cable tree of one island ({@link ConductorGraph#tree}) reduced to what a settlement looks at: the conductors
 * that an endpoint touches and the junctions between them. A long line between two junctions is one step, so a settlement
 * costs as much as there are endpoints, not as there are cables. The nodes are numbered from the leaves to the root: a node
 * comes after everything below it.
 *
 * <p>Immutable, and only valid for the island it was made for.
 */
public final class FlowTree {
    /** Per node: the next node toward the root (-1 for the last), its loss from the root, and its own loss. */
    final int[] parent;
    final long[] prefix, own;
    /** Per conductor: the node whose way to the root leads through it, or -1 where nothing can flow. */
    private final int[] below;
    /** Per node: its conductor. */
    private final int[] vertex;
    /** The longest way from the root to an endpoint. */
    public final long depth;
    public final boolean loops;

    private FlowTree(int[] parent, long[] prefix, long[] own, int[] below, int[] vertex, long depth, boolean loops) {
        this.parent = parent; this.prefix = prefix; this.own = own; this.below = below; this.vertex = vertex; this.depth = depth; this.loops = loops;
    }

    /** The tree for endpoints at the conductors {@code contacts} (-1: an endpoint that touches no cable of this island). */
    public static FlowTree of(ConductorGraph.Tree tree, int[] contacts) {
        int n = tree.parent.length;
        boolean[] kept = new boolean[n];
        long depth = 0;
        for (int contact : contacts) if (contact >= 0) { kept[contact] = true; depth = Math.max(depth, tree.prefix[contact]); }
        int[] below = new int[n], firstChild = new int[n];
        Arrays.fill(below, -1); Arrays.fill(firstChild, -1);
        int capacity = 16, count = 0;
        int[] parent = new int[capacity], vertex = new int[capacity], sibling = new int[capacity];
        for (int i = tree.order.length - 1; i >= 0; i--) {
            int v = tree.order[i], child = firstChild[v];
            boolean junction = child >= 0 && sibling[child] >= 0;
            int node = child;
            if (kept[v] || junction) {
                if (count == capacity) {
                    capacity *= 2;
                    parent = Arrays.copyOf(parent, capacity); vertex = Arrays.copyOf(vertex, capacity); sibling = Arrays.copyOf(sibling, capacity);
                }
                node = count++;
                parent[node] = -1; vertex[node] = v; sibling[node] = -1;
                for (int c = child; c >= 0; c = sibling[c]) parent[c] = node;
            }
            below[v] = node;
            int up = tree.parent[v];
            if (node >= 0 && up >= 0) { sibling[node] = firstChild[up]; firstChild[up] = node; }
        }
        long[] prefix = new long[count], own = new long[count];
        for (int i = 0; i < count; i++) { prefix[i] = tree.prefix[vertex[i]]; own[i] = tree.losses[vertex[i]]; }
        return new FlowTree(Arrays.copyOf(parent, count), prefix, own, below, Arrays.copyOf(vertex, count), depth, tree.loops);
    }

    public int nodes() { return parent.length; }
    /** The node at the conductor {@code contact} of an endpoint. */
    public int nodeAt(int contact) {
        int node = below[contact];
        if (node < 0 || vertex[node] != contact) throw new IllegalArgumentException("No endpoint at this conductor");
        return node;
    }
    /** The node whose line toward the root holds {@code conductor}, or -1. */
    public int lineOf(int conductor) { return conductor < 0 || conductor >= below.length ? -1 : below[conductor]; }
    public boolean isNode(int conductor) { int node = lineOf(conductor); return node >= 0 && vertex[node] == conductor; }

    /** The loss of the way between two nodes that meets at {@code meeting}, both ends and the meeting point counted once. */
    long between(int a, int b, int meeting) { return prefix[a] + prefix[b] - 2 * prefix[meeting] + own[meeting]; }
}
