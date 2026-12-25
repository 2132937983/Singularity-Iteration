package com.miophas.singularity_iteration.common.armory.mind;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Who stops which shot at the owner. Each shot gets one Wingman, the shot that hits first is dealt out first, and only to one that
 * can be within its reach before the shot hits; so two do not spend themselves on the same arrow while the next one comes through.
 */
public final class Screen {
    private Screen() {}

    /** A Wingman that can stop shots: within {@code reach}, {@code charges} of them, flying at {@code speed}. */
    public record Post(int id, V3 pos, double reach, double speed, int charges) { }

    /** Shot id to Wingman id. */
    public static Map<Integer, Integer> deal(List<Evade.Hit> hits, List<Post> posts) {
        Map<Integer, Integer> out = new HashMap<>();
        Map<Integer, Integer> used = new HashMap<>();
        List<Evade.Hit> order = new ArrayList<>(hits);
        order.sort(Comparator.comparingDouble(Evade.Hit::in).thenComparingInt(h -> h.shot().id()));
        for (Evade.Hit h : order) {
            Post best = null;
            double least = Double.MAX_VALUE;
            for (Post p : posts) {
                if (used.getOrDefault(p.id, 0) >= p.charges) continue;
                double late = need(p, h);
                if (late > h.in()) continue;
                late += used.getOrDefault(p.id, 0) * 2;
                if (late < least || late == least && best != null && p.id < best.id) { least = late; best = p; }
            }
            if (best == null) continue;
            out.put(h.shot().id(), best.id);
            used.merge(best.id, 1, Integer::sum);
        }
        return out;
    }

    /** Ticks until {@code p} has the shot within its reach, somewhere on the way to the hit. */
    static double need(Post p, Evade.Hit h) {
        double least = Double.MAX_VALUE;
        for (int i = 0; i <= 4; i++) {
            double t = h.in() * i / 4;
            double gap = Math.max(0, h.shot().at(t).dist(p.pos) - p.reach) / Math.max(0.1, p.speed);
            if (gap <= t + 0.5) least = Math.min(least, Math.max(t * 0.25, gap));
        }
        return least;
    }
}
