// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.lattice.view;


import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 0.1.11.482: what is far is told together: the machines of one piece of the world, 16 blocks each way, become one sign with their number and how many of them stand. The pieces lie fast in the
 * world, so a sign does not change its members while one walks. Nearer things stay by themselves, and one that stands still does so a little longer.
 */
public final class Groups {
    private Groups() { }

    /** From here on things are told together; one that stands still from farther on. */
    public static final float FAR = 32, FAR_FAULT = 44;

    /** x, y, z: its middle; kind: what it is for (any number); stands: something keeps it from working. */
    public record Thing(double x, double y, double z, int kind, boolean stands) { }

    /** x, y, z: the middle of its members; kind: of the most of them; mixed: there are others among them; members: their numbers in the list. */
    public record Group(double x, double y, double z, int kind, boolean mixed, int count, int standing, List<Integer> members) { }

    /** single: the numbers of those that stay by themselves, in their order. Groups: the largest first. */
    public record Told(List<Integer> single, List<Group> groups) { }

    public static Told of(List<Thing> things, double ex, double ey, double ez) {
        List<Integer> single = new ArrayList<>();
        Map<Long, List<Integer>> pieces = new LinkedHashMap<>();
        for (int i = 0; i < things.size(); i++) {
            Thing t = things.get(i);
            double dx = t.x - ex, dy = t.y - ey, dz = t.z - ez, far = t.stands ? FAR_FAULT : FAR;
            if (dx * dx + dy * dy + dz * dz < far * far) { single.add(i); continue; }
            long key = ((long) Math.floor(t.x / 16) & 0x3FFFFF) << 42 | ((long) Math.floor(t.z / 16) & 0x3FFFFF) << 20 | (long) Math.floor(t.y / 16) & 0xFFFFF;
            pieces.computeIfAbsent(key, k -> new ArrayList<>()).add(i);
        }
        List<Group> groups = new ArrayList<>();
        for (List<Integer> in : pieces.values()) {
            double x = 0, y = 0, z = 0;
            int standing = 0;
            Map<Integer, Integer> kinds = new LinkedHashMap<>();
            for (int i : in) {
                Thing t = things.get(i);
                x += t.x; y += t.y; z += t.z;
                if (t.stands) standing++;
                kinds.merge(t.kind, 1, Integer::sum);
            }
            int kind = kinds.entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey(), n = in.size();
            groups.add(new Group(x / n, y / n, z / n, kind, kinds.size() > 1, n, standing, List.copyOf(in)));
        }
        groups.sort(Comparator.comparingInt((Group g) -> -g.standing).thenComparingInt(g -> -g.count));
        return new Told(single, groups);
    }
}
