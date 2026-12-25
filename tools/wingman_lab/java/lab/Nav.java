package lab;

import com.miophas.singularity_iteration.common.armory.mind.V3;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Stands in for the navigator of the game ({@code WingmanNav}, which needs a Minecraft level): the same rules (26 neighbours without
 * cutting corners, 256 cells a tick, 1500 in all, the path pulled tight), so both policies find their way equally well.
 */
final class Nav {
    static final int SLICE = 256, MOST = 1500;
    private static final class Node implements Comparable<Node> {
        final int x, y, z; double g = 1e9, f; Node from; boolean shut;
        Node(int x, int y, int z) { this.x = x; this.y = y; this.z = z; }
        @Override public int compareTo(Node o) { return Double.compare(f, o.f); }
    }

    private final World w;
    private Map<Long, Node> nodes;
    private PriorityQueue<Node> open;
    private int[] goalCell;
    private int done;
    List<V3> path;
    private int index;
    private V3 pathGoal, lost;
    private long pathAt, lostAt = -1000, straightAt = -100;
    private boolean straight;
    static final java.util.concurrent.atomic.LongAdder searches = new java.util.concurrent.atomic.LongAdder(), expanded = new java.util.concurrent.atomic.LongAdder();
    static final java.util.concurrent.atomic.AtomicInteger most = new java.util.concurrent.atomic.AtomicInteger();

    Nav(World w) { this.w = w; }

    boolean lost(V3 goal, long now) { return lost != null && now - lostAt < 40 && lost.dist(goal) < 2.5; }
    double left;

    /** Where to fly now on the way to {@code goal}; {@link #left}: what is left of the way. */
    V3 aim(V3 at, V3 goal, long now) {
        left = at.dist(goal);
        if (now - straightAt >= 3 || pathGoal == null || pathGoal.dist(goal) > 1) {
            straightAt = now;
            straight = left < 32 && (left < 0.1 || w.sweep(at, goal.sub(at).unit(), left) >= left - 0.05);
            if (straight) pathGoal = goal;
        }
        if (straight) { path = null; nodes = null; return goal; }
        boolean stale = path == null || pathGoal == null || pathGoal.dist(goal) > 3 || now - pathAt > 100;
        if (stale && !lost(goal, now)) search(at, goal, now);
        if (path == null) return goal;
        double near = 1e9;
        int best = index;
        for (int i = index; i < Math.min(path.size(), index + 16); i++) { double d = path.get(i).dist2(at); if (d < near) { near = d; best = i; } }
        index = best;
        if (index < path.size() - 1 && near < 0.64) index++;
        for (int i = Math.min(path.size() - 1, index + 8); i >= index; i--) {
            V3 p = path.get(i), d = p.sub(at);
            double l = d.len();
            if (l < 0.05 || w.sweep(at, d.mul(1 / l), l) >= l - 0.05) {
                left = l;
                for (int k = i; k < path.size() - 1; k++) left += path.get(k).dist(path.get(k + 1));
                return p;
            }
        }
        // off the middle of its cell, a corner hides the next one: back to the middle first (the game's stall monitor does it there)
        V3 p = path.get(index);
        for (int i = index; i >= Math.max(0, index - 1); i--) if (path.get(i).dist(at) > 0.06 && path.get(i).dist(at) < 1.2) { left = path.get(i).dist(at); V3 q = path.get(i); if (i < index) { index = i; return q; } }
        path = null;
        return p;
    }

    List<V3> rest() { return path == null ? List.of() : path.subList(Math.min(index, path.size()), path.size()); }

    private static long key(int x, int y, int z) { return ((long) x & 0xFFFFF) << 40 | ((long) y & 0xFFFFF) << 20 | (long) z & 0xFFFFF; }
    private boolean cell(int x, int y, int z) { w.fits++; return x >= -8 && z >= -8 && x < w.sx + 8 && z < w.sz + 8 && y < w.sy + 8 && w.room(x + 0.5, y, z + 0.5, World.HALF, World.HIGH); }
    private int[] near(V3 p) {
        int x = (int) Math.floor(p.x()), y = (int) Math.floor(p.y() + 1e-3), z = (int) Math.floor(p.z());
        if (cell(x, y, z)) return new int[] {x, y, z};
        int[] best = null; double d = 1e9;
        for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) for (int k = -1; k <= 1; k++) if (cell(x + i, y + j, z + k)) {
            double q = new V3(x + i + 0.5, y + j, z + k + 0.5).dist2(p); if (q < d) { d = q; best = new int[] {x + i, y + j, z + k}; } }
        return best;
    }

    private void lose(V3 goal, long now) { lost = goal; lostAt = now; nodes = null; }

    private void search(V3 at, V3 goal, long now) {
        int[] g = near(goal);
        if (g == null) { lose(goal, now); return; }
        if (nodes == null || goalCell == null || Math.abs(goalCell[0] - g[0]) + Math.abs(goalCell[1] - g[1]) + Math.abs(goalCell[2] - g[2]) > 3) {
            int[] s = near(at);
            if (s == null) { lose(goal, now); return; }
            nodes = new HashMap<>();
            open = new PriorityQueue<>();
            goalCell = g;
            done = 0;
            searches.increment();
            Node n = new Node(s[0], s[1], s[2]);
            n.g = 0;
            n.f = 1.3 * h(n);
            nodes.put(key(n.x, n.y, n.z), n);
            open.add(n);
        }
        for (int budget = SLICE; budget > 0; budget--) {
            Node n = open.poll();
            if (n == null || done >= MOST) { most.accumulateAndGet(done, Math::max); lose(goal, now); return; }
            if (n.shut) { budget++; continue; }
            n.shut = true;
            done++;
            expanded.increment();
            if (n.x == goalCell[0] && n.y == goalCell[1] && n.z == goalCell[2]) {
                List<V3> p = new ArrayList<>();
                for (Node k = n; k != null; k = k.from) p.add(0, new V3(k.x + 0.5, k.y + 0.05, k.z + 0.5));
                path = p; index = 0; pathGoal = goal; pathAt = now; nodes = null;
                most.accumulateAndGet(done, Math::max);
                return;
            }
            for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dy == 0 && dz == 0) continue;
                int x = n.x + dx, y = n.y + dy, z = n.z + dz;
                if (y < 0 || !cell(x, y, z)) continue;
                if (dx != 0 && !cell(n.x + dx, n.y, n.z) || dy != 0 && !cell(n.x, n.y + dy, n.z) || dz != 0 && !cell(n.x, n.y, n.z + dz)) continue;
                Node o = nodes.computeIfAbsent(key(x, y, z), k -> new Node(x, y, z));
                double c = n.g + Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (o.shut || c >= o.g) continue;
                Node m = new Node(x, y, z);
                m.g = c; m.f = c + 1.3 * h(m); m.from = n;
                nodes.put(key(x, y, z), m);
                open.add(m);
                o.shut = true;
            }
        }
    }

    private double h(Node n) { double a = n.x - goalCell[0], b = n.y - goalCell[1], c = n.z - goalCell[2]; return Math.sqrt(a * a + b * b + c * c); }
}
