// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy.engine;

import java.util.Arrays;

/**
 * 0.1.11.472: what went through every cable of an island in one settlement of {@link IslandClearing}. Nothing is worked out
 * until somebody reads a cable; then one walk over the tree gives the energy and the highest packet of all of them. Every
 * number is the sum (or the maximum) over the deliveries whose way holds the cable.
 */
public final class IslandFlow {
    private final IslandClearing.Plan plan;
    private final IslandClearing.Result result;
    /** Per source: the packet that it pushes, 0 for one without a voltage. */
    private final double[] packet;
    /** Per node of the tree: through the conductor of the node, and along the line from it toward the root. */
    private double[] throughNode, alongLine, packetsNode, packetsLine, highestNode, highestLine;
    private int[] countNode, countLine;
    /** Per node: see {@link #net}. */
    private double[] upward;

    public IslandFlow(IslandClearing.Plan plan, IslandClearing.Result result, double[] packet) {
        this.plan = plan; this.result = result; this.packet = packet;
    }

    /** The EU that went through {@code conductor} (a number of the run). */
    public double energy(int conductor) {
        int node = plan.tree.lineOf(conductor);
        if (node < 0) return 0;
        sums();
        return Math.max(0, plan.tree.isNode(conductor) ? throughNode[node] : alongLine[node]);
    }

    /**
     * 0.1.11.478: what went from {@code conductor} to the next cable toward the root of the tree, less what came from there.
     * On its way down a delivery leaves the part of the tree below a cable or enters it, so this is what that part gave less
     * what it took.
     */
    double net(int conductor) {
        int node = plan.tree.lineOf(conductor);
        if (node < 0) return 0;
        if (upward == null) {
            double[] up = new double[plan.tree.nodes()];
            for (int d = 0; d < result.deliveries(); d++) {
                if (result.meeting(d) < 0) continue;   // two blocks that touch
                up[plan.sourceNode[result.source(d)]] += result.arrived(d);
                up[plan.receiverNode[result.receiver(d)]] -= result.arrived(d);
            }
            int[] parent = plan.tree.parent;
            for (int i = 0; i < up.length; i++) if (parent[i] >= 0) up[parent[i]] += up[i];   // the leaves come first
            upward = up;
        }
        return upward[node];
    }

    /** The highest packet that went through {@code conductor}. */
    public double highest(int conductor) {
        int node = plan.tree.lineOf(conductor);
        if (node < 0) return 0;
        peaks();
        return plan.tree.isNode(conductor) ? highestNode[node] : highestLine[node];
    }

    /** What touching {@code conductor} exposes to: for every delivery through it, its packet above {@code absorbed}. */
    public double exposure(int conductor, double absorbed) {
        int node = plan.tree.lineOf(conductor);
        if (node < 0 || highest(conductor) <= absorbed) return 0;
        sums();
        boolean own = plan.tree.isNode(conductor);
        double packets = own ? packetsNode[node] : packetsLine[node];
        int count = own ? countNode[node] : countLine[node];
        // deliveries below the absorption are rare on a run with others above it; the highest one counts at least
        return Math.max(highest(conductor) - absorbed, packets - count * absorbed);
    }

    private void sums() {
        if (throughNode != null) return;
        int nodes = plan.tree.nodes();
        double[] energy = new double[nodes], up = new double[nodes], packets = new double[nodes], packetsUp = new double[nodes];
        int[] count = new int[nodes], countUp = new int[nodes];
        int[] parent = plan.tree.parent;
        for (int d = 0; d < result.deliveries(); d++) {
            int turn = result.meeting(d);
            if (turn < 0) continue;   // two blocks that touch
            int a = plan.sourceNode[result.source(d)], b = plan.receiverNode[result.receiver(d)];
            double eu = result.arrived(d), push = packet[result.source(d)];
            energy[a] += eu; energy[b] += eu; energy[turn] -= eu;
            up[a] += eu; up[b] += eu; up[turn] -= 2 * eu;
            packets[a] += push; packets[b] += push; packets[turn] -= push;
            packetsUp[a] += push; packetsUp[b] += push; packetsUp[turn] -= 2 * push;
            count[a]++; count[b]++; count[turn]--;
            countUp[a]++; countUp[b]++; countUp[turn] -= 2;
            int above = parent[turn];
            if (above >= 0) { energy[above] -= eu; packets[above] -= push; count[above]--; }
        }
        for (int i = 0; i < nodes; i++) {   // the leaves come first
            int above = parent[i];
            if (above < 0) continue;
            energy[above] += energy[i]; packets[above] += packets[i]; count[above] += count[i];
            up[above] += up[i]; packetsUp[above] += packetsUp[i]; countUp[above] += countUp[i];
        }
        alongLine = up; packetsNode = packets; packetsLine = packetsUp; countNode = count; countLine = countUp;
        throughNode = energy;
    }

    /** The deliveries from the highest packet down: each marks the cables of its way that no higher one marked. */
    private void peaks() {
        if (highestNode != null) return;
        int nodes = plan.tree.nodes();
        double[] atNode = new double[nodes], onLine = new double[nodes];
        int[] parent = plan.tree.parent, next = new int[nodes];
        for (int i = 0; i < nodes; i++) next[i] = i;
        long[] order = new long[result.deliveries()];
        for (int d = 0; d < order.length; d++) order[d] = (long) Float.floatToIntBits((float) packet[result.source(d)]) << 32 | d;
        Arrays.sort(order);   // the bits of a float without a sign rise with it
        for (int i = order.length - 1; i >= 0; i--) {
            int d = (int) order[i], turn = result.meeting(d);
            if (turn < 0) continue;
            double push = packet[result.source(d)];
            atNode[turn] = Math.max(atNode[turn], push);
            climb(plan.sourceNode[result.source(d)], turn, push, parent, next, atNode, onLine);
            climb(plan.receiverNode[result.receiver(d)], turn, push, parent, next, atNode, onLine);
        }
        highestLine = onLine; highestNode = atNode;
    }

    private static void climb(int from, int turn, double push, int[] parent, int[] next, double[] atNode, double[] onLine) {
        for (int at = top(next, from); at != turn && at < turn; at = top(next, at)) {
            onLine[at] = push;
            atNode[at] = Math.max(atNode[at], push);
            atNode[parent[at]] = Math.max(atNode[parent[at]], push);
            next[at] = parent[at];
        }
    }

    private static int top(int[] next, int at) {
        int top = at;
        while (next[top] != top) top = next[top];
        while (next[at] != top) { int up = next[at]; next[at] = top; at = up; }
        return top;
    }
}
