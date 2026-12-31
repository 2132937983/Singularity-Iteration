package com.miophas.singularity_iteration.common.armory.mind;

/**
 * The way somebody went, as places half a block or more apart. In a tunnel the squad follows the owner along it, one behind the
 * other: where the owner went there is a way, through doors and round corners, and nobody has to look for one.
 */
public final class Trail {
    private static final int KEEP = 96;
    private static final double STEP = 0.5, JUMP = 8;

    private final V3[] at = new V3[KEEP];
    private int next, count;

    public void walk(V3 pos) {
        V3 last = count == 0 ? null : at[Math.floorMod(next - 1, KEEP)];
        if (last != null) {
            double d2 = last.dist2(pos);
            if (d2 < STEP * STEP) return;
            if (d2 > JUMP * JUMP) clear();                                     // a teleport: the old way does not lead here
        }
        at[next] = pos;
        next = (next + 1) % KEEP;
        count = Math.min(KEEP, count + 1);
    }

    public void clear() { next = count = 0; }

    public int size() { return count; }

    /** A body is about twice as high as wide: a block up or down a shaft keeps two less far apart than one along a tunnel. */
    private static final double UP = 0.72;

    private static double far(V3 a, V3 b) {
        double x = a.x() - b.x(), y = (a.y() - b.y()) * UP, z = a.z() - b.z();
        return Math.sqrt(x * x + y * y + z * z);
    }

    /** The place {@code back} blocks back along the way from {@code now} (heights count a little less), or null when the way is not that long. */
    public V3 back(V3 now, double back) {
        V3 from = now;
        double left = back;
        for (int i = 1; i <= count; i++) {
            V3 p = at[Math.floorMod(next - i, KEEP)];
            double d = far(from, p);
            if (d >= left) return from.lerp(p, left / Math.max(1.0E-6, d));
            left -= d;
            from = p;
        }
        return null;
    }
}
