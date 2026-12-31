// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.field;

import com.miophas.singularity_iteration.common.client.acoustics.dsp.Dsp;

/**
 * Finds the way of every machine to the ear. Sound travels the same both ways, so one search that spreads out from the ear
 * answers for all machines at once: three hundred of them cost little more than three.
 *
 * <p>The search spreads through air and, at a price, through walls. The way of a machine is then followed back and pulled tight;
 * what remains are the corners the sound really turns. One thread owns a field with all its arrays.
 */
public final class Field {
    /** The search ends at this price: 160 m, or the walls worth as much. */
    private static final int FAR = 1600;
    private static final int BUCKETS = 1024;
    /** The vibration of the floor is followed until it has lost this much, in tenths of a decibel. */
    private static final int FLOOR_FAR = 280;
    private static final double[] BEND_CAP = {5, 9, 14};

    private static final int[] STEP = new int[18], PRICE = new int[18], AXIS = new int[18];
    private static final int[][] SIDE = new int[18][];
    static {
        int n = 0;
        int[] unit = {Space.DX, Space.DY, Space.DZ};
        for (int axis = 0; axis < 3; axis++)
            for (int sign = -1; sign <= 1; sign += 2) { STEP[n] = sign * unit[axis]; PRICE[n] = 10; AXIS[n++] = axis; }
        for (int a = 0; a < 3; a++)
            for (int b = a + 1; b < 3; b++)
                for (int i = -1; i <= 1; i += 2)
                    for (int j = -1; j <= 1; j += 2) { STEP[n] = i * unit[a] + j * unit[b]; PRICE[n] = 14; SIDE[n++] = new int[] {i * unit[a], j * unit[b]}; }
    }
    private static final boolean[] EDGE = new boolean[Space.SIZE];
    static {
        for (int y = 0; y < Space.HIGH; y++)
            for (int z = 0; z < Space.WIDE; z++)
                for (int x = 0; x < Space.WIDE; x++)
                    EDGE[Space.index(x, y, z)] = x == 0 || y == 0 || z == 0 || x == Space.WIDE - 1 || z == Space.WIDE - 1 || y == Space.HIGH - 1;
    }

    /** The result of one search: the price of the way to each cell and the last step of it. */
    private static final class Search {
        final int[] cost = new int[Space.SIZE];
        final byte[] from = new byte[Space.SIZE];
    }

    /** Through everything, and through the open air only. */
    private final Search all = new Search(), air = new Search();
    private final int[] shake = new int[Space.SIZE];
    private final int[] head = new int[BUCKETS];
    private int[] cell = new int[1 << 16], next = new int[1 << 16];
    private int used;

    private Space space;
    private double ex, ey, ez;
    private int ear;
    /** The ear is under water. */
    private boolean under;
    public final Room here = new Room(), there = new Room();

    /** Spreads out from the ear at (x, y, z) and feels out its room. */
    public void listen(Space space, double x, double y, double z) {
        space.refresh();
        this.space = space;
        ex = x; ey = y; ez = z;
        ear = space.at(x, y, z);
        java.util.Arrays.fill(all.cost, Integer.MAX_VALUE);
        java.util.Arrays.fill(air.cost, Integer.MAX_VALUE);
        java.util.Arrays.fill(shake, Integer.MAX_VALUE);
        under = ear >= 0 && space.water(ear);
        if (ear < 0) return;
        spread(all, true);
        spread(air, false);
        vibrate();
        here.probe(space, x, y, z);
    }

    /**
     * The ways of all sources at once. {@code places} has three numbers for each, {@code weights} its power; a source of weight 0
     * is never the one that says how the room beyond sounds. Returns whether there is a room beyond.
     */
    public boolean survey(double[] places, float[] weights, Route[] out) {
        int beyond = -1;
        double most = 0;
        for (int i = 0; i < out.length; i++) {
            double x = places[i * 3], y = places[i * 3 + 1], z = places[i * 3 + 2];
            route(x, y, z, out[i] = new Route());
            // The room beyond the opening is the one of the machine that is loud and out of sight.
            double dx = x - ex, dy = y - ey, dz = z - ez, hidden = weights[i] * (1 - out[i].sight()) / (1 + dx * dx + dy * dy + dz * dz);
            if (hidden > most) { most = hidden; beyond = i; }
        }
        return beyond >= 0 && lookInto(places[beyond * 3], places[beyond * 3 + 1], places[beyond * 3 + 2]);
    }

    private static final int[] BESIDE = {0, 1, 0, 1, 0, 0, -1, 0, 0, 0, 0, 1, 0, 0, -1, 0, -1, 0};

    /** The room around a machine, felt from a free place beside it. False when it is walled in. */
    public boolean lookInto(double x, double y, double z) {
        for (int i = 0; i < BESIDE.length; i += 3) {
            int at = space.at(x + BESIDE[i], y + BESIDE[i + 1], z + BESIDE[i + 2]);
            if (at < 0 || !clear(space.cells[at], space.kinds)) continue;
            there.probe(space, x + BESIDE[i], y + BESIDE[i + 1], z + BESIDE[i + 2]);
            return true;
        }
        return false;
    }

    private void begin() {
        java.util.Arrays.fill(head, -1);
        used = 0;
    }

    private void push(int at, int price) {
        if (used == cell.length) {
            cell = java.util.Arrays.copyOf(cell, used * 2);
            next = java.util.Arrays.copyOf(next, used * 2);
        }
        int bucket = price & (BUCKETS - 1);
        cell[used] = at;
        next[used] = head[bucket];
        head[bucket] = used++;
    }

    private void spread(Search search, boolean walls) {
        char[] cells = space.cells;
        Palette.Kind[] kinds = space.kinds;
        int[] cost = search.cost;
        byte[] from = search.from;
        begin();
        cost[ear] = 0;
        from[ear] = -1;
        push(ear, 0);
        for (int price = 0, idle = 0; price <= FAR && idle < BUCKETS; price++, idle++) {
            int bucket = price & (BUCKETS - 1);
            while (head[bucket] >= 0) {
                int entry = head[bucket], at = cell[entry];
                head[bucket] = next[entry];
                if (cost[at] != price || EDGE[at]) continue;
                idle = 0;
                char id = cells[at];
                boolean open = id == 0 || kinds[id].open, full = id != 0 && at != ear && kinds[id].full;
                for (int n = 0; n < 6; n++) {
                    int to = at + STEP[n];
                    if (cost[to] <= price) continue;
                    char other = cells[to];
                    int sum = price + 10;
                    if (other != 0) {
                        Palette.Kind kind = kinds[other];
                        // An open door still stands in its doorway; the free sides of it are air.
                        if (!walls && kind.toll[AXIS[n]] > 2 * Palette.TOLL) continue;
                        sum += Math.min(900, full && kind.full ? kind.deeperToll : kind.toll[AXIS[n]]);
                    }
                    if (sum < cost[to]) { cost[to] = sum; from[to] = (byte) n; push(to, sum); }
                }
                if (!open) continue;
                for (int n = 6; n < 18; n++) {   // round a corner, but not between two blocks that touch
                    int to = at + STEP[n];
                    if (cost[to] <= price + 14 || !clear(cells[to], kinds) || !clear(cells[at + SIDE[n][0]], kinds) && !clear(cells[at + SIDE[n][1]], kinds)) continue;
                    cost[to] = price + 14;
                    from[to] = (byte) n;
                    push(to, price + 14);
                }
            }
        }
    }

    private static boolean clear(char id, Palette.Kind[] kinds) { return id == 0 || kinds[id].open; }

    /** From the floor under the ear through everything solid. */
    private void vibrate() {
        char[] cells = space.cells;
        Palette.Kind[] kinds = space.kinds;
        int floor = -1;
        for (int down = 0; down <= 3 && ear - down * Space.DY >= 0; down++)
            if (kinds[cells[ear - down * Space.DY]].conduct < 50) { floor = ear - down * Space.DY; break; }
        if (floor < 0) return;
        begin();
        shake[floor] = 0;
        push(floor, 0);
        for (int price = 0; price <= FLOOR_FAR; price++) {
            int bucket = price & (BUCKETS - 1);
            while (head[bucket] >= 0) {
                int entry = head[bucket], at = cell[entry];
                head[bucket] = next[entry];
                if (shake[at] != price || EDGE[at]) continue;
                for (int n = 0; n < 6; n++) {
                    int to = at + STEP[n];
                    float conduct = kinds[cells[to]].conduct;
                    if (conduct > 50) continue;
                    int sum = price + 4 + Math.round(conduct * 10);   // 0.4 dB for the spreading in the plate
                    if (sum < shake[to]) { shake[to] = sum; push(to, sum); }
                }
            }
        }
    }

    /** What the ear under water has of a sound in the water and of one above it. */
    private static final float[] AIR = {1, 1, 1}, WATER = {1, 0.4f, 0.08f}, SURFACE = {0.1f, 0.02f, 0.002f};

    /** Whether a source stands in the water: a machine has it on some side. */
    private boolean wet(double x, double y, double z) {
        int at = space.at(x, y, z);
        if (at < 0) return false;
        if (space.water(at)) return true;
        if (space.cells[at] == 0 || EDGE[at]) return false;
        for (int n = 0; n < 6; n++) if (space.water(at + STEP[n])) return true;
        return false;
    }

    private final int[] trail = new int[1024];
    private final float[] line = new float[3], sum = new float[3], alone = new float[3];
    private static final double[][] AROUND = {{0, 0}, {0.42, 0.42}, {-0.42, 0.42}, {0.42, -0.42}, {-0.42, -0.42}};

    /** The way of a source at (x, y, z) to the ear. */
    public void route(double x, double y, double z, Route out) {
        out.way.clear();
        out.air.clear();
        out.floor = 0;
        boolean wet = wet(x, y, z);
        System.arraycopy(under ? wet ? WATER : SURFACE : AIR, 0, out.medium, 0, 3);
        direct(x, y, z, out.direct);
        out.share = share(x, y, z, wet);
        int at = space.at(x, y, z);
        if (at < 0 || ear < 0 || EDGE[at] || at == ear) return;
        if (shake[at] <= FLOOR_FAR) out.floor = (float) Math.pow(10, -(FLOOR_BASE + shake[at] / 10.) / 10);
        if (out.direct[1] > 0.8f && out.share > 0.75f) return;
        trace(all, at, x, y, z, out.way);
        if (out.way.used && out.way.walls[1] < 0.7f) trace(air, at, x, y, z, out.air);
    }

    private void trace(Search search, int at, double x, double y, double z, Route.Way out) {
        int[] cost = search.cost;
        byte[] from = search.from;
        int best = -1;
        for (int n = 0; n < 6; n++) {
            int side = at + STEP[n];
            if (cost[side] != Integer.MAX_VALUE && (best < 0 || cost[side] < cost[best])) best = side;
        }
        if (best < 0) return;
        int count = 0;
        for (int c = best; c != ear && count < trail.length; c -= STEP[from[c]]) trail[count++] = c;
        if (count == trail.length) return;

        // Pull the way tight, from the ear outwards.
        double px = ex, py = ey, pz = ez, length = 0;
        double lastX = 0, lastY = 0, lastZ = 0;
        java.util.Arrays.fill(sum, 0);
        java.util.Arrays.fill(alone, 0);
        int done = count, bends = 0;
        boolean wall = under;
        while (done > 0 && bends < 12) {
            // trail[0] is beside the source, trail[done - 1] the next cell from here.
            int reach = done - 1, lo = 0, hi = done - 1;
            if (free(search, px, py, pz, 0, done, wall)) reach = 0;
            else while (lo + 1 < hi) {
                int middle = (lo + hi) >>> 1;
                if (free(search, px, py, pz, middle, done, wall)) { hi = middle; reach = middle; }
                else lo = middle;
            }
            boolean end = reach == 0;
            double qx = end ? x : px(trail[reach]), qy = end ? y : py(trail[reach]), qz = end ? z : pz(trail[reach]);
            java.util.Arrays.fill(line, 0);
            if (reach == done - 1) wall = step(from[trail[reach]], trail[reach], wall);
            else if (end) space.loss(px, py, pz, px(trail[0]), py(trail[0]), pz(trail[0]), line, wall, true);
            else wall = space.loss(px, py, pz, qx, qy, qz, line, wall, true);
            for (int b = 0; b < 3; b++) { sum[b] += line[b]; alone[b] += line[b]; }
            double dx = qx - px, dy = qy - py, dz = qz - pz, step = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (bends > 0) bend(lastX, lastY, lastZ, dx, dy, dz);
            if (!end && bends == 0) { out.x = qx; out.y = qy; out.z = qz; }
            if (bends > 0) length += step;
            lastX = dx; lastY = dy; lastZ = dz;
            px = qx; py = qy; pz = qz;
            done = reach;
            if (!end) bends++;
            else break;
        }
        out.used = true;
        out.bends = bends;
        out.rest = length;
        if (bends == 0) {   // no corner: the other room is heard where the way enters the wall, the window or the door
            int c = best;
            for (int i = count - 1; i >= 0; i--) if (!clear(space.cells[trail[i]], space.kinds)) { c = trail[i]; break; }
            out.x = px(c); out.y = py(c); out.z = pz(c);
            out.rest = Math.sqrt((x - out.x) * (x - out.x) + (y - out.y) * (y - out.y) + (z - out.z) * (z - out.z));
        }
        for (int b = 0; b < 3; b++) {
            out.power[b] = (float) Math.pow(10, -sum[b] / 10);
            out.walls[b] = (float) Math.pow(10, -alone[b] / 10);
        }
    }

    /** Decibels between the casing of a machine and the floor it stands on, before the profile of the machine. */
    static final double FLOOR_BASE = 13;

    private double px(int i) { return space.x0 + i % Space.WIDE + 0.5; }
    private double py(int i) { return space.y0 + i / Space.DY + 0.5; }
    private double pz(int i) { return space.z0 + i / Space.WIDE % Space.WIDE + 0.5; }

    /**
     * The loss of a single step of the search into {@code line}. A straight line between the two places may touch the block of
     * the corner that the step goes round. Returns whether the step ends in a solid wall.
     */
    private boolean step(byte by, int to, boolean wall) {
        char id = space.cells[to];
        if (id == 0 || by >= 6) return false;
        Palette.Kind kind = space.kinds[id];
        for (int b = 0; b < 3; b++) line[b] = kind.full && wall ? kind.deeper[b] : kind.loss[AXIS[by] * 3 + b];
        return kind.full;
    }

    /** Whether the straight line to a cell of the trail costs no more than the trail itself. */
    private boolean free(Search search, double px, double py, double pz, int to, int done, boolean wall) {
        int[] cost = search.cost;
        byte[] from = search.from;
        int goal = trail[to];
        java.util.Arrays.fill(line, 0);
        space.loss(px, py, pz, px(goal), py(goal), pz(goal), line, wall, true);
        double paid = 0;
        for (int i = done - 1; i >= to; i--) {
            int c = trail[i], before = i == done - 1 ? c - STEP[from[c]] : trail[i + 1];
            paid += cost[c] - cost[before] - PRICE[from[c]];
        }
        return line[1] <= paid / Palette.TOLL + 0.6;
    }

    /** Loss at an edge after Maekawa, from the detour the edge forces; soft limits keep a second corner audible. */
    private void bend(double ax, double ay, double az, double bx, double by, double bz) {
        double a = Math.sqrt(ax * ax + ay * ay + az * az), b = Math.sqrt(bx * bx + by * by + bz * bz);
        double cx = ax + bx, cy = ay + by, cz = az + bz, detour = Math.max(0, a + b - Math.sqrt(cx * cx + cy * cy + cz * cz) - 0.06);
        for (int band = 0; band < 3; band++) {
            double loss = 10 * Math.log10(1 + 20 * 2 * detour * Dsp.CENTRE_HZ[band] / 343);
            sum[band] += (float) (BEND_CAP[band] * -Math.expm1(-loss / BEND_CAP[band]));
        }
    }

    /** The part of the listener's room that is in sight of a machine; it looks from above its top when there is air. */
    private float share(double x, double y, double z, boolean wet) {
        int above = space.at(x, y + 1, z), seen = 0;
        if (above >= 0 && clear(space.cells[above], space.kinds)) y++;
        for (int i = 0; i < Room.SPOTS * 3; i += 3) {
            java.util.Arrays.fill(line, 0);
            space.loss(x, y, z, here.spots[i], here.spots[i + 1], here.spots[i + 2], line, wet, false);
            if (line[1] < 3) seen++;
        }
        return seen / (float) Room.SPOTS;
    }

    /** Five lines to the face of the machine: it appears from behind a wall little by little. */
    private void direct(double x, double y, double z, float[] out) {
        double dx = x - ex, dz = z - ez, flat = Math.sqrt(dx * dx + dz * dz), ux = flat < 0.01 ? 1 : -dz / flat, uz = flat < 0.01 ? 0 : dx / flat;
        double a = 0, b = 0, c = 0;
        for (double[] offset : AROUND) {
            java.util.Arrays.fill(line, 0);
            space.loss(ex, ey, ez, x + ux * offset[0], y + offset[1], z + uz * offset[0], line, under, false);
            a += Math.pow(10, -line[0] / 10);
            b += Math.pow(10, -line[1] / 10);
            c += Math.pow(10, -line[2] / 10);
        }
        out[0] = (float) (a / AROUND.length);
        out[1] = (float) (b / AROUND.length);
        out[2] = (float) (c / AROUND.length);
    }
}
