// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.view;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongPredicate;

/**
 * 0.1.11.483 (BASTION III): how bright the lamps of a base burn. They rest where nobody is, wake where somebody comes, and burn brightest where something is being done. Lamps are
 * switched in groups of 8 x 8 x 8 blocks, as those of a real hall are, and a group that was needed stays on for a while: light goes into the meshes of the walls, and a mesh is
 * only built again when its lamps really change.
 *
 * <p>This is about what one sees. The light of the game stays as it is, so nothing is born in a dark hall.
 *
 * <p>{@link #level} is asked by the threads that build meshes; all the rest belongs to the thread of the game.
 */
public final class Lamps {
    public static final float REST = .3F, ON = 1, WORK = 1.45F;
    /** Blocks at which somebody counts as being here; ticks that a group stays on after the last one left, and after the work is done. */
    public static final int NEAR = 20, STAYS = 400, AFTER = 40;
    private static final int BITS = 3;
    public static final int SIZE = 1 << BITS;
    private static final float[] LEVEL = {REST, ON, WORK};

    /** How bright the lamp itself looks: one that rests is still seen, one that works cannot be whiter than white. */
    public static float face(float level) { return Math.min(1, .25F + .75F * level); }

    private static final class Group {
        volatile int step;
        long until;
        Group(int step) { this.step = step; }
    }

    private final Map<Long, Group> groups = new ConcurrentHashMap<>();

    /** The group of a block. */
    public static long group(int x, int y, int z) { return (long) (x >> BITS & 0x7FFFFF) << 41 | (long) (z >> BITS & 0x7FFFFF) << 18 | y >> BITS & 0x3FFFF; }

    /** Its lowest corner, as blocks: 0 x, 1 y, 2 z. */
    public static int corner(long group, int axis) {
        return (int) (axis == 0 ? group >> 41 : axis == 1 ? group << 46 >> 46 : group << 23 >> 41) << BITS;
    }

    /** How bright a lamp burns. A group that nobody has asked for yet begins as it would be now, so that a base one comes to is not built twice: near: how far the eye is from it, blocks. */
    public float level(int x, int y, int z, double near) { return LEVEL[groups.computeIfAbsent(group(x, y, z), k -> new Group(near < NEAR + SIZE ? 1 : 0)).step]; }

    public int size() { return groups.size(); }
    public List<Long> groups() { return List.copyOf(groups.keySet()); }
    public void clear() { groups.clear(); }

    /** Groups out of sight are forgotten: a group that is asked for again begins anew. */
    public void forget(double x, double z, double far) {
        groups.keySet().removeIf(g -> Math.hypot(corner(g, 0) + SIZE / 2. - x, corner(g, 2) + SIZE / 2. - z) > far);
    }

    /** who: everybody that light is for, x y z each. works: something is being done in this group. The groups that burn differently from now on, those nearest to somebody first. */
    public List<Long> tick(long now, double[][] who, LongPredicate works) {
        record Change(long group, double near) { }
        List<Change> out = new ArrayList<>();
        groups.forEach((k, g) -> {
            double near = Double.MAX_VALUE;
            for (double[] p : who) near = Math.min(near, far(k, p));
            int want = works.test(k) ? 2 : near < NEAR ? 1 : 0;
            if (want < g.step && now < g.until && g.until <= now + STAYS) return;      // not at once; and not for ever when the clock was set back
            int step = Math.max(want, g.step - 1);
            g.until = now + (step == 2 ? AFTER : STAYS);
            if (step == g.step) return;
            g.step = step;
            out.add(new Change(k, near));
        });
        out.sort(Comparator.comparingDouble(Change::near));
        return out.stream().map(Change::group).toList();
    }

    /** From a place to the nearest point of a group. */
    private static double far(long group, double[] p) {
        double d = 0;
        for (int i = 0; i < 3; i++) { int c = corner(group, i); double o = Math.max(0, Math.max(c - p[i], p[i] - c - SIZE)); d += o * o; }
        return Math.sqrt(d);
    }
}
