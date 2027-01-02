// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.view;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 0.1.11.489 (BASTION IV): a base that answers to an order. Somebody calls his suit, or sends his Wingmen out: from where he stands a front runs through the base, and what it reaches gets
 * ready: lamps, the doors of the hall, the racks within reach. In a fight there is no front: all of it at once. Nothing waits for it; who has what he wanted may go.
 *
 * <p>Nothing here looks at the world, and nobody has to end it: a call is over by itself.
 */
public final class Muster {
    /** Blocks a tick of the front; how far it goes; how far from him racks open, and in a fight; how many of them at most. */
    public static final float SPEED = 1.2F;
    public static final int REACH = 32, RACKS = 12, QUICK = 6, MOST = 24;
    /** Ticks that what is ready stays so after the last thing has arrived. */
    public static final int STAYS = 60;

    /** id: of whom; at: world time; ticks: how long all of it takes; fast: in a fight; racks: as the game packs positions. */
    public record Call(long id, double x, double y, double z, long at, int ticks, boolean fast, Set<Long> racks) {
        /** Ticks since the front was there; below 0: it is not there yet. */
        public double since(double px, double py, double pz, double now) { return now - at - delay(Math.sqrt((px - x) * (px - x) + (py - y) * (py - y) + (pz - z) * (pz - z)), fast); }
        public boolean over(double now) { return now < at - 20 || now > at + ticks + STAYS; }
        /** It is ready here. */
        boolean holds(double px, double py, double pz, double now) { return !over(now) && since(px, py, pz, now) >= 0 && Math.abs(px - x) <= REACH && Math.abs(py - y) <= REACH && Math.abs(pz - z) <= REACH; }
    }

    private final List<Call> calls = new ArrayList<>();

    public static double delay(double far, boolean fast) { return fast ? 0 : far / SPEED; }

    /** How far from him racks open. */
    public static int racks(boolean fast) { return fast ? QUICK : RACKS; }

    /** A call of the same base goes on from where the first one was: a second one does not run through it again. */
    public void hear(Call c) {
        for (int i = 0; i < calls.size(); i++) {
            Call o = calls.get(i);
            if (o.id != c.id || o.over(c.at)) continue;
            Set<Long> both = new java.util.HashSet<>(o.racks);
            both.addAll(c.racks);
            calls.set(i, new Call(o.id, o.x, o.y, o.z, o.at, (int) Math.max(o.ticks, c.at + c.ticks - o.at), o.fast || c.fast, both));
            return;
        }
        calls.removeIf(o -> o.over(c.at));
        calls.add(c);
    }

    public void clear() { calls.clear(); }
    public boolean idle(double now) {
        if (!calls.isEmpty()) calls.removeIf(c -> c.over(now));
        return calls.isEmpty();
    }

    /** What is at this place is to be ready. */
    public boolean ready(double x, double y, double z, double now) {
        for (Call c : calls) if (c.holds(x, y, z, now)) return true;
        return false;
    }

    /** The same for a rack: only for those that were named. */
    public boolean rack(long pos, double x, double y, double z, double now) {
        for (Call c : calls) if (c.racks.contains(pos) && c.holds(x, y, z, now)) return true;
        return false;
    }
}
