package com.miophas.singularity_iteration.common.armory.mind;

import java.util.List;

/**
 * The places of a squad of one to eight that follows its owner. A shape is chosen by what the moment needs: a loose guard at rest, a
 * wedge that opens with speed, the lee of the owner's wake at high speed, one behind the other in a tunnel, a fan towards a threat.
 * Which Wingman takes which place is decided for all together ({@link #ranks}), so that ways do not cross and nobody crosses the
 * whole squad because its number says so.
 */
public final class Shape {
    private Shape() {}

    public enum Form { REST, WEDGE, WAKE, COLUMN, FAN }

    /** Right, up, forward at rest (the first four are the places the squad always had). */
    private static final double[][] REST = {{-1.6, 1.2, -1.8}, {1.6, 1.2, -1.8}, {-2.9, 1.7, -0.6}, {2.9, 1.7, -0.6},
        {-3.9, 2.1, 1.0}, {3.9, 2.1, 1.0}, {-1.7, 2.7, -3.7}, {1.7, 2.7, -3.7}};
    /** At speed: a wedge, about twice as wide. */
    private static final double[][] WEDGE = {{-2.2, 1.0, -2.6}, {2.2, 1.0, -2.6}, {-4.4, 1.4, -5.2}, {4.4, 1.4, -5.2},
        {-6.6, 1.8, -7.8}, {6.6, 1.8, -7.8}, {-2.4, 2.6, -7.4}, {2.4, 2.6, -7.4}};
    /** Behind a breach of the phase the lee is narrow: pairs in line, each pair a little higher. */
    private static final double[][] WAKE = {{-1.7, 0.6, -4.0}, {1.7, 0.6, -4.0}, {-1.9, 1.8, -8.2}, {1.9, 1.8, -8.2},
        {-2.1, 0.4, -12.4}, {2.1, 0.4, -12.4}, {-2.3, 1.8, -16.6}, {2.3, 1.8, -16.6}};

    public static final int MOST = REST.length;

    /** Right, up, forward of place {@code i} at rest and in the full wedge. */
    public static double[] rest(int i) { return REST[Math.floorMod(i, MOST)]; }
    public static double[] wedge(int i) { return WEDGE[Math.floorMod(i, MOST)]; }
    public static double[] wake(int i) { return WAKE[Math.floorMod(i, MOST)]; }

    /** Owner speeds at which the wedge begins to open and is wide open. */
    static final double OPENS = 0.9, OPEN = 4.0;

    /**
     * Place {@code i} beside an owner at {@code owner} who faces (or flies) {@code forward} (level unit) at {@code speed}: the loose
     * guard, opening into the wedge with the speed; {@code tight} scales how far off it is.
     */
    public static V3 place(V3 owner, V3 forward, double speed, int i, double tight) {
        double s = Math.max(0, Math.min(1, (speed - OPENS) / (OPEN - OPENS)));
        double[] a = rest(i), b = wedge(i);
        double right = (a[0] + (b[0] - a[0]) * s) * tight, ahead = (a[2] + (b[2] - a[2]) * s) * tight;
        return owner.add(-forward.z() * right + forward.x() * ahead, a[1] + (b[1] - a[1]) * s, forward.x() * right + forward.z() * ahead);
    }

    /** The shape for the moment. */
    public static Form pick(double ownerSpeed, boolean flying, boolean tunnel, boolean wake, boolean threat) {
        if (tunnel) return Form.COLUMN;
        if (wake && ownerSpeed > 1.5) return Form.WAKE;
        if (threat && ownerSpeed < 0.5) return Form.FAN;
        return ownerSpeed > 0.9 || flying && ownerSpeed > 0.5 ? Form.WEDGE : Form.REST;
    }

    /**
     * Place {@code i} of {@code n} in the fan: on an arc between the owner at {@code owner} and the threat towards {@code to}, the
     * first in the middle; {@code r} blocks out.
     */
    public static V3 fan(V3 owner, V3 to, int i, int n, double r) {
        double middle = Math.atan2(to.z(), to.x());
        double step = Math.min(0.75, Math.PI * 1.1 / Math.max(1, n));
        double off = (i + 1) / 2 * step * (i % 2 == 0 ? -1 : 1);
        if (n % 2 == 0) off += step * 0.5;
        return owner.add(Math.cos(middle + off) * r, 1.3 + 0.25 * (i % 2), Math.sin(middle + off) * r);
    }

    /**
     * Place {@code i} of those who stand by round an enemy at {@code foe}, {@code width} wide: out of its reach, over the heads of
     * those who strike, and first between it and the owner (towards {@code owner}).
     */
    public static V3 wait(V3 foe, double width, V3 owner, int i) {
        double a = Math.atan2(owner.z(), owner.x()) + (i + 1) / 2 * 1.05 * (i % 2 == 0 ? -1 : 1), r = width / 2 + 3.4;
        return foe.add(Math.cos(a) * r, 1.6 + 0.4 * (i % 2), Math.sin(a) * r);
    }

    /** Place {@code i} on the owner's way through a tunnel: the first two blocks back, then one after the other. */
    public static V3 column(Trail trail, V3 owner, int i) { return trail.back(owner, 2.0 + 1.7 * i); }

    /**
     * Who takes which of {@code places}: the least sum of squared ways, and a new order only when it saves clearly more than the
     * change costs. {@code last}: the places they have (or null).
     */
    public static int[] ranks(List<V3> at, List<V3> places, int[] last) {
        int n = at.size();
        double[][] gain = new double[n][places.size()];
        for (int i = 0; i < n; i++)
            for (int j = 0; j < places.size(); j++) gain[i][j] = -Math.min(1.0E5, at.get(i).dist2(places.get(j)));
        int[] best = Assign.best(gain);
        if (last == null || last.length != n) return best;
        double was = 0, now = 0;
        boolean[] used = new boolean[places.size()];
        for (int i = 0; i < n; i++) {
            if (last[i] < 0 || last[i] >= places.size() || used[last[i]]) return best;
            used[last[i]] = true;
            was -= gain[i][last[i]];
            now -= gain[i][best[i]];
        }
        return now < was * 0.6 - 3.0 * n ? best : last;
    }
}
