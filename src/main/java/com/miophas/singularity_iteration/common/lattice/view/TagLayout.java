// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.lattice.view;


import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 0.1.11.482: where the words of things go on the screen so that they do not lie on each other, on the crosshair, or outside the picture. Each has a few places round its point; it stays at the
 * one it has as long as that is free, because words that jump cannot be read. The more important ones choose first, and when there is no room the others are left out. It knows no game:
 * everything is in points of the picture.
 */
public final class TagLayout {
    /** key: the same from frame to frame; x, y: the point it belongs to; rank: smaller chooses first. */
    public record Wish(Object key, float x, float y, float wide, float high, float rank) { }

    /** The upper left corner of the words, where they want to be at last; {@code slot}: which of the places. */
    public record Place(Object key, float x, float y, int slot) { }

    /** Right above, left above, right below, left below, and far above. */
    private static final int SLOTS = 5;
    /** From the point to the words, and between two of them. */
    private static final float REACH = 14, GAP = 3;
    /** A place has to be so much better before the words move there. */
    private static final float LOYAL = 30;
    private static final float GLIDE_MS = 90;

    private static final class Known { int slot; float dx, dy; long seen; }

    private final Map<Object, Known> known = new HashMap<>();
    private long last;

    /** The places of the first {@code most} wishes that find room. {@code keep}: a free square round the crosshair, half its side; {@code now}: milliseconds. */
    public List<Place> place(List<Wish> wishes, float wide, float high, float keep, int most, long now) {
        List<Wish> order = new ArrayList<>(wishes);
        order.sort(Comparator.comparingDouble(Wish::rank));
        List<float[]> taken = new ArrayList<>();
        if (keep > 0) taken.add(new float[] {wide / 2 - keep, high / 2 - keep, wide / 2 + keep, high / 2 + keep});
        float step = last == 0 ? 1 : 1 - (float) Math.exp(-Math.max(0, now - last) / GLIDE_MS);
        last = now;
        List<Place> out = new ArrayList<>();
        for (Wish w : order) {
            if (out.size() >= most) break;
            Known k = known.get(w.key);
            int slot = -1;
            float least = Float.MAX_VALUE;
            for (int i = 0; i < SLOTS; i++) {
                float[] r = box(w, i);
                float off = outside(r, wide, high);
                if (off > .6F * Math.min(w.wide, w.high)) continue;
                push(r, wide, high);
                if (hits(r, taken)) continue;
                float cost = i * 8 + off * 2 - (k != null && k.slot == i ? LOYAL : 0);
                if (cost < least) { least = cost; slot = i; }
            }
            if (slot < 0) continue;
            float[] r = box(w, slot);
            push(r, wide, high);
            taken.add(r);
            if (k == null) known.put(w.key, k = new Known());
            boolean fresh = k.seen == 0 || now - k.seen > 400;
            k.dx = fresh ? r[0] - w.x : k.dx + (r[0] - w.x - k.dx) * step;      // they glide with their point, not after it
            k.dy = fresh ? r[1] - w.y : k.dy + (r[1] - w.y - k.dy) * step;
            k.slot = slot;
            k.seen = now;
            out.add(new Place(w.key, w.x + k.dx, w.y + k.dy, slot));
        }
        known.values().removeIf(k -> now - k.seen > 2000);
        return out;
    }

    public void forget() { known.clear(); last = 0; }

    private static float[] box(Wish w, int slot) {
        float x = slot == 0 || slot == 2 ? w.x + REACH : slot == 4 ? w.x - w.wide / 2 : w.x - REACH - w.wide;
        float y = slot < 2 ? w.y - w.high : slot < 4 ? w.y + GAP : w.y - w.high - 2 * REACH;
        return new float[] {x, y, x + w.wide, y + w.high};
    }

    private static float outside(float[] r, float wide, float high) { return Math.max(0, -r[0]) + Math.max(0, -r[1]) + Math.max(0, r[2] - wide) + Math.max(0, r[3] - high); }

    private static void push(float[] r, float wide, float high) {
        float dx = r[0] < 0 ? -r[0] : r[2] > wide ? Math.max(-r[0], wide - r[2]) : 0, dy = r[1] < 0 ? -r[1] : r[3] > high ? Math.max(-r[1], high - r[3]) : 0;
        r[0] += dx; r[2] += dx; r[1] += dy; r[3] += dy;
    }

    private static boolean hits(float[] r, List<float[]> taken) {
        for (float[] t : taken) if (r[0] < t[2] + GAP && r[2] + GAP > t[0] && r[1] < t[3] + GAP && r[3] + GAP > t[1]) return true;
        return false;
    }

    /**
     * Where the edge of the picture points to something that is not in it: x, y on the edge and the angle. {@code x, y}: where it would be, from the middle, y downwards; {@code behind}: it lies
     * behind him.
     */
    public static float[] edge(float x, float y, boolean behind, float wide, float high, float margin) {
        if (behind) { x = -x; y = -y; if (x == 0 && y == 0) y = 1; }
        float hx = wide / 2 - margin, hy = high / 2 - margin, k = Math.min(hx / Math.max(1e-3F, Math.abs(x)), hy / Math.max(1e-3F, Math.abs(y)));
        return new float[] {wide / 2 + x * k, high / 2 + y * k, (float) Math.atan2(y, x)};
    }
}
